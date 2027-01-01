package org.omarchy.music

/** The row of buttons at the top of Now playing. */
object NowTopRules {
    const val SIDE = 10f
    const val LEAST = 1f

    /** The room on each side of an icon, for the row to fit: [SIDE] where there's enough, less on a narrow screen, never
     *  under [LEAST]. width: the screen's; fixed: what the icons and words take themselves; icons: how many. */
    fun side(width: Float, fixed: Float, icons: Int): Float =
        if (icons <= 0) SIDE else ((width - fixed) / (2 * icons)).coerceIn(LEAST, SIDE)
}
