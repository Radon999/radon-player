package org.omarchy.music

/** (8.4.16, the owner's: the Cave and Sea cave effects' spikes "kind of floating… not a part of the cave") Where the
 *  stalactites hang from the roof of a cave's mouth and the stalagmites stand on its floor. Each one is placed by where
 *  it is across the mouth, its root follows the edge of the rock there (so no corner of it hangs in the air) and goes
 *  on up (or down) into the rock, and none is put where the edge is too steep (it would stick out sideways from a
 *  wall) or on top of another. */
object CaveSpikeRules {
    /** How far a spike's root goes on into the rock past the edge (times the effect's unit). */
    const val SINK = 14f
    /** A spike's root may climb at most this much (times its half-width) from one side to the other. */
    const val STEEPEST = 2.4f

    /** One spike: across at x, half as wide as wd at its root, len long beyond the edge, its point leaning by lean
     *  (times wd). edge: the edge's height at its left root, middle and right root. */
    class Spike(val x: Float, val wd: Float, val len: Float, val lean: Float, val left: Float, val right: Float, val inner: Float, val outer: Float)

    /** The roof (down) or the floor at x, from the points round that half of the mouth's edge: where the edge crosses
     *  x nearest the middle of the mouth (the rock seen from inside it). null: the mouth doesn't reach across to x. */
    fun edgeY(pts: List<Pair<Float, Float>>, x: Float, down: Boolean): Float? {
        var best: Float? = null
        for (i in 0 until pts.size - 1) {
            val (ax, ay) = pts[i]; val (bx, by) = pts[i + 1]
            if ((ax - x) * (bx - x) > 0f || ax == bx) continue
            val y = ay + (by - ay) * (x - ax) / (bx - ax)
            val b = best
            if (b == null || (down && y > b) || (!down && y < b)) best = y
        }
        return best
    }

    /** n spikes along the roof (down) or the floor: each from seed q (4 numbers 0 to 1: where, length, width, lean)
     *  spread across the middle span of the mouth (cx ± rx·span), moved a little to find a place that isn't too steep or
     *  taken; one with nowhere to go is left out. */
    fun place(pts: List<Pair<Float, Float>>, seeds: List<FloatArray>, down: Boolean, cx: Float, rx: Float, span: Float,
              len: ClosedFloatingPointRange<Float>, wd: ClosedFloatingPointRange<Float>, u: Float): List<Spike> {
        val out = ArrayList<Spike>()
        val n = seeds.size
        for ((i, q) in seeds.withIndex()) {
            val w = (wd.start + q[2] * (wd.endInclusive - wd.start)) * u
            for (tries in 0 until 10) {
                val f = (i + 0.5f + (q[0] - 0.5f) * 0.7f + (if (tries % 2 == 0) -1 else 1) * tries * 0.08f) / n
                val x = cx - rx * span + 2f * rx * span * f
                if (out.any { kotlin.math.abs(x - it.x) < w + it.wd + 2f * u }) continue
                val ys = listOf(-1f, -0.5f, 0f, 0.5f, 1f).map { edgeY(pts, x + w * it, down) }
                if (ys.any { it == null }) continue
                val y = ys.map { it!! }
                if (kotlin.math.abs(y.first() - y.last()) > w * STEEPEST) continue
                out += Spike(x, w, (len.start + q[1] * (len.endInclusive - len.start)) * u, (q[3] - 0.5f) * 0.5f, y.first(), y.last(),
                    if (down) y.max() else y.min(), if (down) y.min() else y.max())
                break
            }
        }
        return out
    }
}
