package org.omarchy.music

/** A line drawn round the edge of the screen (Neon frame, Pulsing frame): it follows the screen's own corners, which are
 *  round on most phones, so nothing of it is cut off there and none of it leaves a gap. */
object ScreenEdgeRules {
    /** The corner a line's middle turns with, when that middle is [inset] in from the edge of a corner of radius [corner]
     *  (all in pixels): the same centre as the screen's own, so the line is as far from the edge all the way round. */
    fun radius(corner: Float, inset: Float): Float = (corner - inset).coerceAtLeast(0f)

    /** The four corners (top left, top right, bottom right, bottom left) as they can be drawn on [w] x [h]: none more than half. */
    fun corners(c: FloatArray?, w: Float, h: Float): FloatArray {
        val most = (minOf(w, h) / 2f).coerceAtLeast(0f)
        return FloatArray(4) { i -> (c?.getOrNull(i) ?: 0f).coerceIn(0f, most) }
    }

    /** Neon frame's widths, in points: the bright line on the very edge, and how far its glow reaches in from there. */
    const val LINE = 3.2f
    const val GLOW = 13f
    /** How much of that in a small picture of it (a menu's), whose shorter side is [shortDp] points: a thinner line. */
    fun small(shortDp: Float): Float = if (shortDp > 0f) (shortDp / 360f).coerceIn(0.35f, 1f) else 1f
}
