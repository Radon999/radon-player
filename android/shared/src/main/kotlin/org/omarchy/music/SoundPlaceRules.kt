package org.omarchy.music

/** (9.2.5, the owner's: "whatever device has the sound should always be the one that gets the equalizer", when the music had
 *  gone from the car to the headphones and it wasn't clear whose equalizer was on) Where the music really comes out (the
 *  phone): asked of the sound output itself while it plays, not worked out from what is connected. */
object SoundPlaceRules {
    enum class Kind { BLUETOOTH, CAR, USB, WIRED, SPEAKER, OTHER }

    /** Whether what the output says is the place to go by. With Android Auto on ([auto]) the car takes the music through
     *  Android Auto, which the output names as nothing known (OTHER), as the car's own Bluetooth or as the phone's
     *  speaker: that is the car, as Android Auto has it. Headphones it names have the music, Android Auto or not. */
    fun goBy(kind: Kind, auto: Boolean): Boolean = when (kind) {
        Kind.OTHER -> false
        Kind.CAR, Kind.SPEAKER -> !auto
        else -> true
    }

    /** What was last heard from the output, for while it can't say (paused, or a song just starting): it holds as long as
     *  nothing connected has changed. Else the equalizer would jump to another device's and back between two songs. */
    class Memory<T : Any> {
        private var last: T? = null
        private var setup = ""
        private var blankAt = -1L

        /** real: the place it named (what's worked out, [meant], when it isn't one to [goBy]); null: it named none. playing:
         *  it is playing all the same (then, after [BLANK_MS] of it, what's worked out). */
        @Synchronized fun next(real: T?, playing: Boolean, setup: String, meant: T, now: Long): T {
            if (real != null) { last = real; this.setup = setup; blankAt = -1; return real }
            if (!playing) blankAt = -1 else if (blankAt < 0) blankAt = now
            if (blankAt >= 0 && now - blankAt >= BLANK_MS) last = null
            return last?.takeIf { this.setup == setup } ?: meant
        }
    }
    const val BLANK_MS = 3_000L
}
