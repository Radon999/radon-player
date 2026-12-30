package org.omarchy.music

import android.media.AudioDeviceInfo
import android.media.AudioTrack
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap

/** (9.2.5) The device the music really comes out of: Android says it of the sound output that's playing (its AudioTrack), and
 *  tells when that changes. The player keeps its output to itself, so it is read from it by name; where it can't be, [Outputs]
 *  works it out from what is connected, as before. The rules: [SoundPlaceRules]. */
object SoundPlace {
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private val field = runCatching { DefaultAudioSink::class.java.getDeclaredField("audioTrack").apply { isAccessible = true } }
        .onFailure { SoundLog.note("the player's sound output can't be asked where it plays: ${it.javaClass.simpleName}") }.getOrNull()
    private val sinks = Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap<DefaultAudioSink, Boolean>()))
    private var heard = WeakReference<AudioTrack>(null)
    /** The output was moved to another device (main thread): set by watchOutputs. */
    var moved: (() -> Unit)? = null

    fun of(sink: DefaultAudioSink) { sinks += sink }

    /** Whether an output is playing now, and the device it names (null: none). */
    fun now(): Pair<Boolean, AudioDeviceInfo?> {
        var playing = false
        for (s in synchronized(sinks) { sinks.toList() }) runCatching {
            val t = field?.get(s) as? AudioTrack ?: return@runCatching
            if (t.playState != AudioTrack.PLAYSTATE_PLAYING) return@runCatching
            playing = true
            if (heard.get() !== t) {
                heard = WeakReference(t)
                t.addOnRoutingChangedListener(android.media.AudioRouting.OnRoutingChangedListener { moved?.invoke() }, h)
            }
            t.routedDevice?.let { return true to it }
        }
        return playing to null
    }
}
