package org.omarchy.music

/** A list scrolls by itself while a row is dragged near its top or its foot (the queue, Rearrange, the Song options
 *  menu's list): the nearer the edge, the faster; a row dragged past the edge, at full speed. */
object DragScrollRules {
    /** How fast to scroll, -1 (up, full speed) to 1 (down): y is where the finger is, top and bottom the list's edges
     *  on the screen, edge how near to one counts. 0: not near either (or a list too short to have a middle). */
    fun speed(y: Float, top: Float, bottom: Float, edge: Float): Float {
        if (edge <= 0f || bottom - top < edge * 2.5f) return if (bottom <= top) 0f else {   // (a short list: only past its edges)
            when { y < top -> -1f; y > bottom -> 1f; else -> 0f }
        }
        return when {
            y < top + edge -> -((top + edge - y) / edge).coerceIn(0f, 1f)
            y > bottom - edge -> ((y - (bottom - edge)) / edge).coerceIn(0f, 1f)
            else -> 0f
        }
    }
}
