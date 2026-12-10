package org.omarchy.music

/** How big the effects' drawn things are (blossoms, branches, petals, leaves, sparks, line widths) for the room they are
 *  drawn in (5.3.40). They were made on a phone, where a blossom of a few points is a fair piece of the screen; in a big
 *  PC window the same few points made twigs and specks. So they grow with the room's shorter side: as they always were
 *  up to a phone's width, then in step with it, up to three times. Pure. */
object FxScaleRules {
    /** The shorter side (in dp) the sizes were made for: a phone held upright. */
    const val MADE_FOR = 420f
    const val MOST = 3f

    fun scale(widthDp: Float, heightDp: Float): Float {
        val short = minOf(widthDp, heightDp)
        if (!(short > 0f)) return 1f
        return (short / MADE_FOR).coerceIn(1f, MOST)
    }
}
