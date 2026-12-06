package org.omarchy.music

/** A list scrolls by itself while a row is dragged near its top or its foot (the queue, Rearrange, the Song options
 *  menu's list): the nearer the edge, the faster; a row dragged past the edge, at full speed. */
object DragScrollRules {
    /** How many places a row dragged this far has moved (rows of rowPx). */
    fun steps(dy: Float, rowPx: Float): Int = if (rowPx <= 0f) 0 else Math.round(dy / rowPx)

    /** How far a row slides aside while another is dragged past it: the row at [index], with the one from [from]
     *  dragged [steps] places. The rows between where it was and where it is now each move one row the other way,
     *  into the gap it left; the rest, and the dragged row itself, stay. */
    fun slide(index: Int, from: Int, steps: Int, rowPx: Float): Float = when {
        from < 0 || steps == 0 || index == from -> 0f
        steps > 0 && index > from && index <= from + steps -> -rowPx
        steps < 0 && index < from && index >= from + steps -> rowPx
        else -> 0f
    }

    /** Where the dragged row is held when the finger is at y: the finger's place, but never nearer the list's top or
     *  foot than half a row (margin), so the row being carried is always in sight. A list too short for that: its middle. */
    fun kept(y: Float, top: Float, bottom: Float, margin: Float): Float =
        if (bottom <= top) y else if (bottom - top <= margin * 2f) (top + bottom) / 2f else y.coerceIn(top + margin, bottom - margin)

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
