package org.omarchy.music

/** (9.2.4, the owner's: "Immediately after doing this, I lost audio entirely… it wouldn't give me sound back until I got
 *  close to the car and it connected and disconnected again") After hands-free has listened over Bluetooth, and on your
 *  Play, whether the phone really sends the music to the headphones: a player can play on, its bar moving, with
 *  Android holding the headphones' music back. What to do about it, a step at a time. Pure. */
object SoundBackRules {
    enum class Do {
        /** Looked at again in a moment. */
        WAIT,
        /** Heard, or nothing to be heard now: over. */
        DONE,
        /** The app's sound output made anew, and asked onto the headphones again. */
        ANEW,
        /** Their call link opened and closed once: as it closes, Android lets the music through again. */
        LINK,
        /** Nothing helped: said, with what does. */
        SAY }

    /** This long after the music is on again before it is looked at, and between looks (ms). */
    const val FIRST_MS = 2_500L
    const val EVERY_MS = 1_200L
    /** How many looks in a row must find nothing: a song just starting isn't there yet. */
    const val LOOKS = 3

    /** playing: the app's music is on, and meant for these headphones; told: this phone has said "playing" for them
     *  before, so its "not playing" is worth something (some phones never say); sent: it says so now; linked: a call link is open
     *  (nothing can be heard until it closes: the music is meant to wait); busy: a call, or another app's; missed: looks in
     *  a row with nothing; step: how many things were tried. */
    fun next(playing: Boolean, told: Boolean, sent: Boolean, linked: Boolean, busy: Boolean, missed: Int, step: Int): Do = when {
        !playing || !told || sent || busy -> Do.DONE
        missed < LOOKS -> Do.WAIT
        step == 0 && !linked -> Do.ANEW
        step <= 1 -> Do.LINK
        else -> Do.SAY
    }
}
