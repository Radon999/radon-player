package org.omarchy.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pause on these devices (Settings › Playback, beside Keep playing): the music pauses as the sound moves to an output
 *  you picked, and plays there once you press Play (PauseOnRules). Looked at each time the outputs change, on the
 *  phone and the PC. As it starts: the phone's own speaker on the phone, nothing on the PC. Main thread. */
object PauseOn {
    private val watch = PauseOnRules.Watch()
    private val phone get() = platformName == "android"
    val speakerName: String get() = if (phone) "This phone's speaker" else "This computer's speakers"

    fun picked(): Set<String> = PauseOnRules.parse(Prefs.text(Prefs.PAUSE_ON), if (phone) setOf(PauseOnRules.SPEAKER) else emptySet())
    fun pick(name: String, on: Boolean) =
        Prefs.setText(Prefs.PAUSE_ON, PauseOnRules.join(if (on) picked() + name else picked() - name))

    /** To pick from: the speaker, then the Bluetooth devices seen (and any picked before). */
    fun choices(): List<Pair<String, String>> =
        (listOf(PauseOnRules.SPEAKER) + IgnoreBt.seen() + picked()).distinct().map { it to if (it == PauseOnRules.SPEAKER) speakerName else it }

    private fun now() = System.nanoTime() / 1_000_000
    private var lookAgain = false

    /** Where the sound is now: paused, or on again, if it moved. */
    fun look(second: Boolean = false) {
        // (bit-perfect taking the USB DAC from Android looks like the DAC going, for a moment: looked at after it)
        if (BtRoute.settling()) {
            if (!second && !lookAgain) { lookAgain = true; Music.scope.launch(Dispatchers.Main) { delay(9_000); lookAgain = false; look(second = true) } }
            return
        }
        look(Outputs.now(Music.ctx))
    }

    internal fun look(out: Outputs.Out) {
        val p = Music.player
        val here = p != null && Music.cast == null            // (cast: the sound isn't this device's)
        val playing = here && (p.playWhenReady || Music.djTalking) && Music.current() != null
        when (watch.look(PauseOnRules.place(out.key, out.kind), picked(), playing, now()) { IgnoreBt.likelyCar(it) }) {
            PauseOnRules.Act.PAUSE -> {
                SoundLog.note("the sound moved to ${out.label}: paused there (Pause on these devices)")
                if (Music.djTalking) Music.djHush()
                p?.pause()
                Music.toast("Paused: the sound moved to ${if (out.kind == "speaker") speakerName.replaceFirstChar { it.lowercase() } else out.label}")
            }
            PauseOnRules.Act.PLAY -> if (here) {
                SoundLog.note("the sound moved on to ${out.label}: the music goes on")
                Music.sessionPlay()
            }
            PauseOnRules.Act.NOTHING -> {}
        }
    }

    /** The music plays again: by you, so here it plays. */
    fun played() = watch.played()

    /** Whether the music must wait for you, asked by whatever would start it by itself. */
    fun holdsBack(): Boolean { look(); return watch.holdsBack(now()) }

    /** A Play from outside the app that is the device's own, sent as it connected. */
    fun ownPlay(): Boolean { look(); return watch.ownPlay(now()) }
}
