package org.omarchy.music

/** Mono, checked rather than assumed (6.1.1). The Mono button only says mono was asked for; whether the two sides are
 *  really being mixed is measured where the mixing happens (the phone's sound processing notes each time it mixes a
 *  piece of music), and Settings › Playback › Mono says which it is. */
object MonoRules {
    enum class State { OFF, WAITING, MIXING, NOT_MIXING }

    /** [wanted]: mono is on (by hand or Auto mono). [playing]: music is sounding. [mixedAgoMs]: how long ago the two
     *  sides were last mixed (a huge number: never). [playingForMs]: how long the music has been sounding. */
    fun state(wanted: Boolean, playing: Boolean, mixedAgoMs: Long, playingForMs: Long): State = when {
        !wanted -> State.OFF
        !playing -> State.WAITING
        mixedAgoMs < FRESH_MS -> State.MIXING
        playingForMs < FRESH_MS -> State.WAITING   // (just started: the first piece hasn't gone through yet)
        else -> State.NOT_MIXING
    }

    const val FRESH_MS = 4000L

    /** Why the two sides aren't being mixed, in plain words. */
    fun why(bypass: Boolean, channels: Int, straightToDac: Boolean, cast: Boolean): String = when {
        cast -> "the music is playing on another device (cast), which mixes its own sound"
        straightToDac -> "the music is going straight to the USB DAC, around the app's sound processing"
        bypass -> "the app's sound processing is switched off (bit-perfect)"
        channels == 1 -> "this song is mono already (one channel)"
        channels != 2 -> "this song has $channels channels, and mono only mixes two"
        else -> "the music isn't passing through the app's sound processing"
    }

    fun said(s: State, why: String): String = when (s) {
        State.OFF -> ""
        State.WAITING -> "Checked while music plays. "
        State.MIXING -> "Checked just now: the two sides are being mixed, so each ear gets the same sound. "
        State.NOT_MIXING -> "NOT WORKING right now: $why. This is noted in Settings › Problems. "
    }
}
