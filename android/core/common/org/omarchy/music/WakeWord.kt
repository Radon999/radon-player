package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/** (8.4.33, the owner's) Hands-free: "Hey DJ, listen" (8.4.36: "Hey Radon" no more), anywhere in the app (the DJ, My Music, a playlist, any
 *  queue), even with another app in front. The microphone stays on while it's switched on (DJ tab › Hands-free; off at
 *  first), heard by a small model on the device itself (WakeRules: nothing is sent anywhere, nothing is kept). On a wake
 *  word: the music turned down, a beep, a few seconds to say what you want (as the DJ's questions are answered), and
 *  VoiceCommands does it and says so in the DJ's voice.
 *
 *  The platforms' own part is WakeListen (the microphone, and unpacking the model). */
object WakeWord {
    val on get() = Prefs.on(WakeRules.PREF, false)
    /** (9.0) Hands-free by the buttons only (DJ tab): the microphone isn't listened to for the wake words. */
    val buttonsOnly get() = Prefs.on(WakeRules.BUTTONS_ONLY, false)
    /** Whether the microphone is listened to for the wake words now. */
    val listens get() = WakeRules.listens(on, buttonsOnly)
    const val BUTTONS_STATUS = "Wake word listening is off: pause, then press Next, and the DJ listens"

    /** (9.0) The wake word's listening on or off (the DJ tab's switch under Hands-free). */
    fun chooseButtonsOnly(only: Boolean) {
        Prefs.set(WakeRules.BUTTONS_ONLY, only)
        sync()
    }
    /** What it's doing, for the DJ tab ("Getting the wake word model… 40%", "Listening for Hey DJ…"); "" when off. */
    var status by mutableStateOf("")

    fun home(): java.io.File = java.io.File(appCtx(Music.ctx).filesDir, "wake-words")
    fun modelDir(): java.io.File = java.io.File(home(), WakeRules.DIR)
    fun ready(): Boolean = listOf(WakeRules.ENCODER, WakeRules.DECODER, WakeRules.JOINER, WakeRules.TOKENS).all { java.io.File(modelDir(), it).isFile }

    /** Hands-free on or off (the DJ tab's switch). */
    fun choose(on: Boolean) {
        Prefs.set(WakeRules.PREF, on)
        sync()
    }

    @Volatile private var running: Thread? = null
    /** (9.0.1, the owner's: "it beeps twice… as if it is listening for two different systems") Which listener is the
     *  one: each has its own number and goes on only while it is the newest, so there is never a second one hearing
     *  the same words (a listener switched off and on again quickly used to be left running beside the new one). */
    private val turn = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var fetching = false
    /** The DJ's own listening (an answer, a command after the beep): the microphone is let go meanwhile. */
    private val holds = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var lastWake = 0L

    /** While the DJ listens (Voice.answer): the wake words' microphone let go (the phone can't share it). */
    fun hold(on: Boolean) { listenedAt = System.currentTimeMillis(); if (on) holds.incrementAndGet() else if (holds.decrementAndGet() < 0) holds.set(0) }
    /** (8.4.33) When the DJ last listened (an answer, a command). In a car, the microphone is the car's: its Bluetooth
     *  can drop and come back, and the car then asks to play what was last picked on its screen (Car.play). */
    @Volatile var listenedAt = 0L

    /** Listening when it should be (switched on, the model here, the microphone allowed), stopped when not. Called at
     *  the start, when the app comes to the front and when the switch changes. */
    fun sync() {
        runCatching { DjDirector.djMicSync() }   // (the phone: the microphone's notification kept, or let go)
        if (!on || Remote.active) { stop(); status = ""; return }
        if (!listens) { stop(); status = BUTTONS_STATUS; return }   // (by the buttons only: nothing is heard until one is pressed)
        if (!WakeListen.allowed()) { stop(); status = "Hands-free needs the microphone: allow it, then switch Hands-free on again"; return }
        if (!ready()) { fetch(); return }
        if (running?.isAlive == true) return
        val mine = turn.incrementAndGet()
        val dir = modelDir()
        val words = java.io.File(home(), WakeRules.KEYWORDS_FILE).apply { writeText(WakeRules.keywordsText()) }
        status = "Listening for “Hey DJ, listen”"
        running = Thread({
            try {
                WakeListen.run(dir, words, stop = { turn.get() != mine || !listens }, paused = { holds.get() > 0 || DjDirector.djTalking || DjDirector.hearing > 0 }) { keyword ->
                    if (WakeRules.wakeOf(keyword) != null && turn.get() == mine && listens)
                        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { woke() }
                }
            } catch (e: Throwable) {
                Crashes.caught(e)
                status = "Hands-free couldn't use the microphone: ${e.message?.take(80) ?: "it isn't there"}"
            } finally { if (running == Thread.currentThread()) running = null }
        }, "wake-words").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1; start() }
    }

    fun stop() { turn.incrementAndGet(); running = null }

    /** (8.4.34, the owner's) Pause then Next (headphones, the car, the lock screen): as if "Hey DJ" was said (only
     *  with Hands-free on: PlayButtons). The music, paused for it, plays again once you've spoken (unless you said to pause). */
    fun wokeByButton() {
        if (DjDirector.hearing > 0) return   // (9.0.1) it is listening already: one listening at a time
        PlaybackCore.step("hands-free: pause then Next")
        if (!runCatching { WakeListen.allowed() }.getOrDefault(false)) {
            Music.toast("To talk to the DJ, allow the microphone: DJ tab › Hands-free"); return
        }
        DjDirector.voiceListen(resume = true) { heard -> VoiceCommands.heard(heard) }
    }

    /** A wake word: a beep, the command heard, done. */
    private fun woke() {
        // (9.0.1) on the main thread, so one at a time: not while it is listening already, nor just after
        val now = System.currentTimeMillis()
        if (!listens || DjDirector.hearing > 0 || holds.get() > 0 || now - lastWake <= WakeRules.QUIET_MS) return
        lastWake = now
        PlaybackCore.step("hands-free: a wake word")
        DjDirector.voiceListen { heard -> VoiceCommands.heard(heard) }
    }

    /** (8.4.36, the owner's) "…and keep listening", and multi-queue: another beep, and the DJ listens again. */
    fun listenAgain() {
        PlaybackCore.step("hands-free: listening again")
        DjDirector.voiceListen { heard -> VoiceCommands.heard(heard) }
    }

    /** The model fetched (about 18 MB, once) and unpacked, then listening. */
    private fun fetch() {
        if (fetching) return
        fetching = true
        status = "Getting the wake word model (${WakeRules.SIZE}, once)…"
        Thread({
            try {
                val home = home().apply { mkdirs() }
                val zip = java.io.File(home, "model.tar.bz2")
                LyricHearing.fetch(zip, { !on }, { status = it }, WakeRules.URL, "the wake word model")
                status = "Unpacking the wake word model…"
                modelDir().deleteRecursively()
                try { WakeListen.unpack(zip, home) } finally { zip.delete() }
                if (!ready()) error("the model didn't unpack")
                fetching = false
                Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { sync() }
            } catch (e: Throwable) {
                fetching = false
                status = if (on) "Couldn't get the wake word model: ${e.message?.take(80)}. Switch Hands-free off and on to try again." else ""
            }
        }, "wake-model").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }
}
