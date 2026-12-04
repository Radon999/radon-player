package org.omarchy.music

/** Ticking lines for a lyrics card: one at a time, each tap ticking or unticking just that line. With two or more
 *  ticked and lines left unticked between the first and the last of them, Select all between ticks those too, so a
 *  whole verse is still its first line, its last one and one tap. (Before 5.3.9 the second tick took everything between
 *  by itself, which made a card of a few lines picked from here and there awkward to make.) */
object LineRangeRules {
    /** picked: the lines ticked, in the song's order. */
    data class State(val picked: List<Int> = emptyList())

    /** Line i tapped: ticked, or unticked if it was; with at most max lines ticked at once. */
    fun tap(s: State, i: Int, max: Int): State = when {
        i in s.picked -> State(s.picked - i)
        s.picked.size >= max -> s
        else -> State((s.picked + i).sorted())
    }

    /** How many lines between the first and the last ticked aren't ticked (0: nothing to fill, or fewer than two ticked). */
    fun between(s: State): Int {
        if (s.picked.size < 2) return 0
        return (s.picked.last() - s.picked.first() + 1) - s.picked.size
    }

    /** Select all between: every line from the first ticked to the last, from the first on as far as there is room. */
    fun fill(s: State, max: Int): State {
        if (between(s) == 0) return s
        val room = max - s.picked.size
        val added = (s.picked.first()..s.picked.last()).filter { it !in s.picked }.take(room.coerceAtLeast(0))
        return State((s.picked + added).sorted())
    }
}
