package org.omarchy.music

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Auto mono (Settings): mono on its own while the music plays on your chosen earbuds, off again when they go or the music moves to another output (the car). Android can't
 *  tell other apps whether one earbud or both are in (Sony's, among others, keep that to their own app), so it's by the
 *  earbuds being connected; Now playing's Mono button still turns it on or off by hand. */
object AutoMono {
    private var am: AudioManager? = null
    private var ctx: Context? = null
    private val h = Handler(Looper.getMainLooper())
    private val again = Runnable { check() }
    /** Auto mono has mono on right now (the earbuds are connected). */
    var active by mutableStateOf(false)
        private set
    /** Auto mono would have mono on, but the song playing is one excluded from it (Songs excluded from Auto mono). */
    var skipping by mutableStateOf(false)
        private set

    private val BLUETOOTH = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, 26 /* BLE headset */,
        27 /* BLE speaker */, 30 /* BLE broadcast */)

    fun start(ctx: Context) {
        val m = ctx.getSystemService(AudioManager::class.java) ?: return
        am = m
        this.ctx = ctx.applicationContext
        m.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = moved()
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = moved()
        }, h)
        check()
    }

    /** The Bluetooth earbuds and headphones connected now, by name. */
    fun connected(): List<String> = runCatching {
        am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().filter { it.type in BLUETOOTH }
            .map { it.productName?.toString().orEmpty() }.filter { it.isNotBlank() }.distinct()
    }.getOrDefault(emptyList())

    /** A device came or went: looked at now, and once more when Android has settled where the music goes. */
    private fun moved() { check(); h.removeCallbacks(again); h.postDelayed(again, 2000) }

    /** The output the music really goes to now, by name (the car, the earbuds, the speaker…). */
    private fun playingOn(): String? = runCatching { ctx?.let { Outputs.now(it).label } }.getOrNull()

    /** Look again (the switch, the earbuds picked, or a device came or went). */
    fun check() {
        val want = Prefs.text(Prefs.AUTO_MONO_DEVICE)
        // (by where the music plays, not only what is connected: the car and the earbuds can both be connected)
        val auto = MonoRules.autoOn(Prefs.on(Prefs.AUTO_MONO), want, connected(), playingOn())
        // (a song excluded from Auto mono plays in stereo; looked at again as each song starts)
        val skip = auto && runCatching { AutoMonoSkip.has(Music.current()) }.getOrDefault(false)
        skipping = skip
        active = AutoMonoSkipRules.monoFor(auto, skip)
        Music.eqProcessor.mono = Prefs.on(Prefs.MONO) || active
        runCatching { SoundSwitches.monoChanged() }   // (with bit-perfect on: set aside while mono is on, so mono is heard)
    }
}
