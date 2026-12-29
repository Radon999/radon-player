package org.omarchy.music

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer

/** Keep playing (Settings › Playback, on at first; see [KeepPlayingRules]): the app holds the sound for the player
 *  itself, so no other app taking it pauses the music. Another app taking it for a moment turns the music down; a call
 *  (ringing, on a call, a voice or video chat) is the only pause, and the music plays again when it's over. Off: the
 *  player handles the sound as Android's way, as before. Runs on the main thread. */
class KeepPlaying(ctx: Context, private val exo: ExoPlayer) {
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val h = Handler(Looper.getMainLooper())
    private var held = false            // the app has the sound now
    private var pausedForCall = false   // this paused the music for a call (it plays again after)
    private var watching = false        // looking at whether a call is on, once a second
    private var callOverAt = 0L         // when the call was last seen over (it plays again a moment later)
    private var applied: Boolean? = null

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
        // The app is told, and decides itself ([look]). false: Android turned the music down to a fifth by itself, for as
        // long as another app kept the sound, whether it said anything or not (and faded it out for one that took it for good)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener({ changed(it) }, h)
        .build()

    private val on get() = Prefs.on(Prefs.KEEP_PLAYING, true)
    private var claimNoted = false
    private fun inCall(): Boolean {
        val mode = am.mode
        if (mode != 3) {
            if (claimNoted) runCatching { BtRoute.callLeftOver(false) }
            claimNoted = false; return KeepPlayingRules.inCall(mode)
        }
        val live = voiceLive()
        if (KeepPlayingRules.falseClaim(mode, live)) {
            if (!claimNoted) {
                claimNoted = true
                SoundLog.note("an app says a voice call is on, but no call sound is going (it hung up and didn't say so): the music isn't paused for it")
                // (8.4.20) and the music is sent to the car's music side, not the call's, and the car told to play it
                runCatching { BtRoute.callLeftOver(true) }
                if (exo.playWhenReady) runCatching { BtRoute.nudgeSoon("the music after a call: paused and played once, for the car's sound to start again") }
            }
        } else claimNoted = false
        return KeepPlayingRules.inCall(mode, live)
    }

    /** (8.4.19) A call's sound is really going: an app is using the microphone, or playing call sound. Android says
     *  which (not whose) without any permission. If it can't be told: yes (a call is never missed). */
    private fun voiceLive(): Boolean = runCatching {
        am.activeRecordingConfigurations.any { it.clientAudioSessionId != BtMic.wakeSession } ||   // (not the app's own wake words)
            (android.os.Build.VERSION.SDK_INT >= 26 && am.activePlaybackConfigurations.any {
                it.audioAttributes.usage == android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION })
    }.getOrDefault(true)

    /** The switch as it is now: who handles the sound, the player (Android's way) or this. */
    fun apply() {
        val now = on
        if (applied == now) return
        applied = now
        BtRoute.handlesFocus(exo, !now)
        if (!now) { drop(); pausedForCall = false } else if (exo.playWhenReady) take()
    }

    /** The music started or paused (by you, the app or this). */
    fun playChanged(play: Boolean) {
        if (!on) return
        if (play) { pausedForCall = false; take(); watch() }
        else if (!pausedForCall) drop()
    }

    private fun take() {
        if (!held) held = am.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        watch()
    }

    private fun drop() {
        if (held) runCatching { am.abandonAudioFocusRequest(request) }
        held = false
        aside(false)
        // Nothing to watch for while it's paused (not for a call): told of the phone's mode again once it plays
        if (!pausedForCall && android.os.Build.VERSION.SDK_INT >= 31) {
            modes?.let { runCatching { am.removeOnModeChangedListener(it) }; modes = null }
            recs?.let { runCatching { am.unregisterAudioRecordingCallback(it) }; recs = null }
        }
    }

    private fun changed(c: Int) {
        if (!on) return
        val change = when (c) {
            AudioManager.AUDIOFOCUS_GAIN -> KeepPlayingRules.Change.GAIN
            AudioManager.AUDIOFOCUS_LOSS -> KeepPlayingRules.Change.LOSS
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> KeepPlayingRules.Change.LOSS_TRANSIENT
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> KeepPlayingRules.Change.LOSS_TRANSIENT_CAN_DUCK
            else -> return
        }
        if (change == KeepPlayingRules.Change.LOSS) held = false
        if (change == KeepPlayingRules.Change.GAIN) held = true
        when (KeepPlayingRules.act(change, inCall(), exo.playWhenReady, pausedForCall)) {
            KeepPlayingRules.Act.PLAY_ON -> { aside(false); SoundLog.note("another app took the sound: the music plays on (Keep playing)") }
            KeepPlayingRules.Act.DUCK -> aside(true)
            KeepPlayingRules.Act.UNDUCK -> aside(false)
            KeepPlayingRules.Act.PAUSE_FOR_CALL -> pauseForCall()
            KeepPlayingRules.Act.PLAY_AFTER_CALL -> if (!inCall()) playAfterCall()
            KeepPlayingRules.Act.NOTHING -> {}
        }
    }

    // ---- another app has the sound for a moment: the music down only while there's a voice (KeepPlayingRules.turnDown) ----
    private var isAside = false
    private val up = Runnable { full("the voice is over") }
    private val again = Runnable { look() }
    private val playing = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<android.media.AudioPlaybackConfiguration>?) = look()
    }
    private val recording = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<android.media.AudioRecordingConfiguration>?) = look()
    }

    private fun full(why: String) {
        h.removeCallbacks(up); h.removeCallbacks(again)
        if (Music.eqProcessor.focusTarget != 1.0) SoundLog.note("$why: the music is turned back up")
        Music.eqProcessor.focusTarget = 1.0
    }

    /** Another app took the sound for a moment (true), or it's the music's again. Told of what records and plays only
     *  in between. */
    private fun aside(now: Boolean) {
        if (now != isAside) {
            isAside = now
            runCatching { if (now) am.registerAudioPlaybackCallback(playing, h) else am.unregisterAudioPlaybackCallback(playing) }
            runCatching { if (now) am.registerAudioRecordingCallback(recording, h) else am.unregisterAudioRecordingCallback(recording) }
        }
        if (now) look() else full("the sound is the music's again")
    }

    private fun look() {
        if (!isAside) return
        val rec = runCatching { am.activeRecordingConfigurations.any { it.clientAudioSessionId != BtMic.wakeSession && !it.isClientSilenced } }.getOrDefault(false)
        val says = runCatching { am.activePlaybackConfigurations.any { it.audioAttributes.let { a -> a.usage in SPOKEN ||
            (a.contentType == android.media.AudioAttributes.CONTENT_TYPE_SPEECH && !Music.djTalking) } } }.getOrDefault(false)   // (the DJ turns the music down itself)
        h.removeCallbacks(again)
        if (KeepPlayingRules.turnDown(isAside, rec, says)) {
            h.removeCallbacks(up)
            if (Music.eqProcessor.focusTarget == 1.0) SoundLog.note("another app has the sound for a moment (${if (rec) "it's recording" else "a voice"}): the music is turned down")
            Music.eqProcessor.focusTarget = KeepPlayingRules.DUCKED
            h.postDelayed(again, 2_000)   // (in case Android doesn't say when it's over)
        } else if (Music.eqProcessor.focusTarget != 1.0 && !h.hasCallbacks(up)) h.postDelayed(up, KeepPlayingRules.UP_AFTER_MS)
    }

    private companion object {
        /** Sounds that are a voice: a direction, the assistant, a screen reader, a call. */
        val SPOKEN = setOf(android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE, android.media.AudioAttributes.USAGE_ASSISTANT,
            android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY, android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION)
    }

    private fun pauseForCall() {
        pausedForCall = true; callOverAt = 0L
        SoundLog.note("a call: the music pauses until it's over")
        exo.pause()
        watch()
    }

    private fun playAfterCall() {
        pausedForCall = false
        aside(false)
        // (the headphones put away during the call: the sound is on a device you picked to pause on)
        if (runCatching { PauseOn.holdsBack() }.getOrDefault(false)) { SoundLog.note("the call is over: the music waits for your Play here"); return }
        SoundLog.note("the call is over: the music plays again")
        exo.play()
        // (8.4.20, the owner's: after a Discord call the car stayed silent with the music playing) the car's stereo is
        // still on the call: one pause and play turns it back to the music, as when it connects
        runCatching { inCall() }   // (a call an app left behind: the music onto the car's music side)
        runCatching { BtRoute.nudgeSoon("the music after a call: paused and played once, for the car's sound to start again") }
    }

    /** A call starting pauses the music (even when another app has the sound, so nothing is told), and a second after
     *  the call ends it plays again. Android 12 on, the app is told the moment the phone's mode changes, so nothing runs
     *  in between (it used to wake the phone every second for as long as the music played); before that, and if
     *  Android won't tell it, a look once a second while the music plays or waits for a call to end. */
    private fun watch() {
        if (android.os.Build.VERSION.SDK_INT >= 31 && listenModes()) {
            h.postDelayed({ modeChanged() }, 1000)   // already in a call when it started playing: paused, as before
            return
        }
        if (watching) return
        watching = true
        fun tick() {
            if (!on || !(exo.playWhenReady || pausedForCall)) { watching = false; return }
            val call = inCall()
            if (call && exo.playWhenReady && !pausedForCall) pauseForCall()
            else if (!call && pausedForCall) {
                val now = System.currentTimeMillis()
                if (callOverAt == 0L) callOverAt = now else if (now - callOverAt >= 1000) playAfterCall()
            } else if (call) callOverAt = 0L
            h.postDelayed({ tick() }, 1000)
        }
        h.postDelayed({ tick() }, 1000)
    }

    private var modes: AudioManager.OnModeChangedListener? = null
    private var recs: AudioManager.AudioRecordingCallback? = null

    /** (Android 12 on) Told of each change of the phone's mode, from now; false if Android won't. */
    @androidx.annotation.RequiresApi(31)
    private fun listenModes(): Boolean {
        if (modes != null) return true
        val l = AudioManager.OnModeChangedListener { modeChanged() }
        if (runCatching { am.addOnModeChangedListener({ h.post(it) }, l) }.isFailure) return false
        modes = l
        // (8.4.19) a voice call's sound starting or stopping: looked at again (an app can hang up and leave the mode as it was)
        if (recs == null) runCatching {
            val r = object : AudioManager.AudioRecordingCallback() {
                override fun onRecordingConfigChanged(configs: MutableList<android.media.AudioRecordingConfiguration>?) { modeChanged() }
            }
            am.registerAudioRecordingCallback(r, h); recs = r
        }
        return true
    }

    /** The phone's mode changed (a call started or ended), or the first look after the music started. */
    private fun modeChanged() {
        if (!on) return
        val call = inCall()
        if (call && exo.playWhenReady && !pausedForCall) pauseForCall()
        else if (!call && pausedForCall) h.postDelayed({ if (on && pausedForCall && !inCall()) playAfterCall() }, 1000)
    }
}
