package org.omarchy.music

/** Pause on these devices (9.1.12, the owner's: headphones put away, the music played on out of the phone's speaker,
 *  turned right down, counting plays nobody heard): which outputs the music pauses for as the sound moves to them,
 *  instead of playing on. Anywhere else it plays on, as it always did, from the car to the headphones and back. */
object PauseOnRules {
    /** The device's own speaker in the list (a Bluetooth device can't be called this). */
    const val SPEAKER = "*speaker"
    private const val NONE = "-"          // nothing picked, said (nothing written at all: as it starts)

    /** The sound moved on to a device not picked within this long of the pause: the music goes on by itself (the car
     *  switched off, the headphones put on; or the moment through the speaker between two Bluetooth devices). */
    const val AGAIN_MS = 60_000L
    /** How long after the sound came to a Bluetooth device picked here a Play from outside the app is taken for that
     *  device's own: cars and some speakers send one each time they connect. */
    const val OWN_PLAY_MS = 8_000L

    fun parse(s: String, first: Set<String>): Set<String> = when (s.trim()) {
        "" -> first
        NONE -> emptySet()
        else -> BtIgnoreRules.parse(s).toSet()
    }

    fun join(picked: Collection<String>): String = BtIgnoreRules.join(picked).ifEmpty { NONE }

    /** An output (its key and kind, as Outputs names them) as the list has it. */
    fun place(key: String, kind: String): String = when {
        key.startsWith("bt:") -> key.removePrefix("bt:").trim()
        key.startsWith("car:") -> BtIgnoreRules.AUTO
        kind == "speaker" -> SPEAKER
        else -> key          // wired or USB: not in the list, always played on
    }

    /** The car's Bluetooth and Android Auto are one place: Android Auto starts a few seconds after the car connects. */
    private fun car(place: String, isCar: (String) -> Boolean) =
        place == BtIgnoreRules.AUTO || (place != SPEAKER && isCar(place))

    fun picked(place: String, picked: Set<String>, isCar: (String) -> Boolean): Boolean =
        place in picked || (place == BtIgnoreRules.AUTO && picked.any { it != SPEAKER && isCar(it) }) ||
            (BtIgnoreRules.AUTO in picked && car(place, isCar))

    enum class Act { NOTHING, PAUSE, PLAY }

    /** Where the sound is, and whether the music waits there for you to press Play. */
    class Watch {
        private var at: String? = null
        private var cameAt = 0L
        private var pausedAt = 0L         // when it was paused here (0: it wasn't playing, or that's done with)
        /** The sound came to a device picked, and Play hasn't been pressed since: nothing starts by itself. */
        var waiting = false
            private set

        /** The sound is at [place] now. [playing]: the music was going (or about to). */
        fun look(place: String, picked: Set<String>, playing: Boolean, now: Long, isCar: (String) -> Boolean = { false }): Act {
            val was = at
            if (was == null) { at = place; return Act.NOTHING }         // the first look: only noted
            if (was == place) return Act.NOTHING
            at = place
            if (PauseOnRules.picked(place, picked, isCar)) {
                if (car(was, isCar) && car(place, isCar)) return Act.NOTHING   // the car, by its other way in
                cameAt = now; waiting = true
                if (!playing) return Act.NOTHING                        // (paused on the last one picked too: that pause still counts)
                pausedAt = now
                return Act.PAUSE
            }
            val again = waiting && pausedAt > 0 && now - pausedAt < AGAIN_MS && !playing
            waiting = false; pausedAt = 0L
            return if (again) Act.PLAY else Act.NOTHING
        }

        /** Playing again: you pressed Play, so it plays here until the sound moves again. */
        fun played() { waiting = false; pausedAt = 0L }

        /** Something of the app's own (a call that ended, a device that stirred) would start the music now: not while
         *  it waits for you. Counted as paused here, so headphones put on soon after bring it back. */
        fun holdsBack(now: Long): Boolean { if (waiting) pausedAt = now; return waiting }

        /** A Play from outside the app that is the device's own, sent as it connects. */
        fun ownPlay(now: Long): Boolean = waiting && at != SPEAKER && now - cameAt < OWN_PLAY_MS
    }

    /** What the setting says under its name. */
    fun said(names: List<String>): String = when (names.size) {
        0 -> "Nothing picked: the music plays on wherever the sound goes"
        else -> "Pauses when the sound moves to " + (if (names.size == 1) names[0] else names.dropLast(1).joinToString(", ") + " or " + names.last())
    }
}
