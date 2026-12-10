package org.omarchy.music

/** Dragging one of a row of buttons sideways to reorder them (5.3.40: the layout maker's bar, in place of ‹ ›).
 *  A dragged button changes places with its neighbour once it has gone past half of that neighbour (and the gap). */
object DragOrderRules {
    /** Where a button dragged [offset] pixels from its place ends up: its new index, and how far it now is from that
     *  new place (so it stays under the finger). [widths]: each button's width in the row's order; [gap] between them. */
    fun step(index: Int, offset: Float, widths: List<Float>, gap: Float): Pair<Int, Float> {
        val w = widths.toMutableList(); var i = index; var off = offset
        while (i < w.size - 1 && off > (w[i + 1] + gap) / 2f) {
            off -= w[i + 1] + gap; val x = w[i]; w[i] = w[i + 1]; w[i + 1] = x; i++
        }
        while (i > 0 && off < -(w[i - 1] + gap) / 2f) {
            off += w[i - 1] + gap; val x = w[i]; w[i] = w[i - 1]; w[i - 1] = x; i--
        }
        return i to off
    }

    /** The list with the item at [from] moved to [to]. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from == to || from !in list.indices) return list
        val m = list.toMutableList(); val x = m.removeAt(from); m.add(to.coerceIn(0, m.size), x); return m
    }
}
