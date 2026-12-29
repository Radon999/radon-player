package org.omarchy.music

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** (9.1) Simplistic mode's background, worked out from the playing song's cover: the cover made very small and very soft,
 *  in its own colours, only as dark as white writing over it needs. Drawn big behind every screen (and on the lyrics cards,
 *  clips and Wrapped in the Simplistic look), so the blurring is done once a song, not at every frame, and it is the same on
 *  a phone too old to blur pictures. Pure. */
object SimplisticRules {
    /** Whether the mode is on (each device's own). */
    const val PREF = "simplistic"
    /** The PC: the window see-through while it is on, and by how much (percent). */
    const val SEE = "pc_simplistic_see"
    const val SEE_AMOUNT = "pc_simplistic_see_amount"
    /** The same for the Simplistic look, asked when you pick it (each its own: picking a solid window for the look leaves
     *  the mode's as it is). How see-through is one slider for both. */
    const val SEE_LOOK = "pc_simplistic_look_see"
    const val SEE_FIRST = 35f
    const val SEE_LEAST = 5f
    const val SEE_MOST = 80f
    /** The key of the Simplistic style in the menus of lyrics cards, clips and Wrapped. */
    const val STYLE = "simplistic"
    const val STYLE_NAME = "Simplistic"

    /** The background is this many squares across: soft enough to be drawn at any size. */
    const val SIDE = 48

    /** How bright (relative luminance, 0 to 1) the background is on average at most, and any one part of it. White writing
     *  has a contrast of 4.5 to 1 or more against the brightest part. */
    const val MEAN = 0.085
    const val MOST = 0.150
    /** A cover that is all black is lifted to this, so the see-through panes still show on it. */
    const val LEAST = 0.0065

    /** How much of the window is the app (1: all of it, nothing seen through). */
    fun solid(percent: Float): Float = 1f - percent.coerceIn(SEE_LEAST, SEE_MOST) / 100f

    private val LINEAR = DoubleArray(256) { val c = it / 255.0; if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4) }
    private fun byte(l: Double): Int { val v = l.coerceIn(0.0, 1.0)
        return ((if (v <= 0.0031308) v * 12.92 else 1.055 * v.pow(1 / 2.4) - 0.055) * 255).roundToInt().coerceIn(0, 255) }

    /** How bright a colour looks, 0 to 1 (as the web's guidelines measure it). */
    fun luminance(argb: Int): Double = 0.2126 * LINEAR[(argb shr 16) and 255] + 0.7152 * LINEAR[(argb shr 8) and 255] + 0.0722 * LINEAR[argb and 255]

    /** The background from a picture's pixels (0xAARRGGBB, w × h): SIDE × SIDE colours, row by row. The picture's middle
     *  square is taken, softened three times over, its colours a little fuller, and darkened as far as it takes. */
    fun backdrop(px: IntArray, w: Int, h: Int): IntArray {
        val n = SIDE
        if (w <= 0 || h <= 0 || px.size < w * h) return IntArray(n * n) { 0xFF26272B.toInt() }
        val m = min(w, h); val x0 = (w - m) / 2; val y0 = (h - m) / 2
        var ch = Array(3) { DoubleArray(n * n) }
        for (y in 0 until n) for (x in 0 until n) {
            val xa = x0 + x * m / n; val xb = max(xa + 1, x0 + (x + 1) * m / n)
            val ya = y0 + y * m / n; val yb = max(ya + 1, y0 + (y + 1) * m / n)
            var r = 0.0; var g = 0.0; var b = 0.0; var k = 0
            for (yy in ya until min(yb, h)) for (xx in xa until min(xb, w)) { val p = px[yy * w + xx]
                r += LINEAR[(p shr 16) and 255]; g += LINEAR[(p shr 8) and 255]; b += LINEAR[p and 255]; k++ }
            val i = y * n + x; if (k > 0) { ch[0][i] = r / k; ch[1][i] = g / k; ch[2][i] = b / k }
        }
        repeat(3) { ch = Array(3) { c -> soften(ch[c], n, 5) } }
        fun lum(i: Int) = 0.2126 * ch[0][i] + 0.7152 * ch[1][i] + 0.0722 * ch[2][i]
        // A little fuller: each colour pushed away from its own grey
        for (i in 0 until n * n) { val y = lum(i); for (c in 0..2) ch[c][i] = max(0.0, y + (ch[c][i] - y) * 1.25) }
        val mean = (0 until n * n).sumOf { lum(it) } / (n * n)
        val k = if (mean > MEAN) MEAN / mean else 1.0
        val lift = max(0.0, LEAST - mean)
        return IntArray(n * n) { i ->
            val down = 1.0 - 0.28 * (i / n) / (n - 1)   // deeper toward the bottom
            var f = k * down
            val y = (lum(i) + lift) * f
            if (y > MOST) f *= MOST / y
            (0xFF shl 24) or (byte((ch[0][i] + lift) * f) shl 16) or (byte((ch[1][i] + lift) * f) shl 8) or byte((ch[2][i] + lift * 1.15) * f)
        }
    }

    /** Each value the mean of those within r of it, across and then down (the edges as if they went on). */
    private fun soften(v: DoubleArray, n: Int, r: Int): DoubleArray {
        val a = DoubleArray(n * n); val b = DoubleArray(n * n); val d = 2 * r + 1
        for (y in 0 until n) for (x in 0 until n) { var s = 0.0; for (k in -r..r) s += v[y * n + (x + k).coerceIn(0, n - 1)]; a[y * n + x] = s / d }
        for (y in 0 until n) for (x in 0 until n) { var s = 0.0; for (k in -r..r) s += a[(y + k).coerceIn(0, n - 1) * n + x]; b[y * n + x] = s / d }
        return b
    }
}
