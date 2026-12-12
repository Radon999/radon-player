package org.omarchy.music

/** Still effects kept as a picture (6.2.4). A look's effects are drawn back to front, one after the other. The ones
 *  that never move (mountains, a skyline, a grid, a moon…) look the same in every frame, so while something else on
 *  screen is moving they are drawn once into a picture and that picture is shown each frame, in their place in the
 *  order: what is in front of them and behind them stays in front and behind. The moving ones are drawn each frame, as
 *  ever. A picture is as big as the screen, so at most [MAX] are kept: the runs with the most effects in them. */
object FxStillRules {
    const val MAX = 2
    /** How long a run's size and colours must have stayed the same before its picture is made: while they change
     *  (colours fading to the next song's, a window being resized) it is drawn each frame, as before. */
    const val SETTLE_MS = 350L

    /** keys that follow one another and are all still (kept: drawn once, shown as a picture) or not (drawn each frame). */
    data class Run(val keys: List<String>, val kept: Boolean)

    fun runs(keys: List<String>, still: (String) -> Boolean, max: Int = MAX): List<Run> {
        val runs = ArrayList<Run>()
        for (k in keys) {
            val s = still(k)
            val last = runs.lastOrNull()
            if (last != null && last.kept == s) runs[runs.size - 1] = Run(last.keys + k, s) else runs += Run(listOf(k), s)
        }
        // Only the biggest still runs are kept as pictures; the others are drawn each frame like the moving ones
        val keep = runs.withIndex().filter { it.value.kept }.sortedByDescending { it.value.keys.size }.take(max.coerceAtLeast(0)).map { it.index }.toSet()
        val out = ArrayList<Run>()
        for ((i, r) in runs.withIndex()) {
            val kept = i in keep
            val last = out.lastOrNull()
            if (!kept && last != null && !last.kept) out[out.size - 1] = Run(last.keys + r.keys, false) else out += Run(r.keys, kept)
        }
        return out
    }
}
