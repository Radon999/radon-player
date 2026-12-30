package org.omarchy.music

/** How far the music rises above its own quiet moments just now (30 Dec 2026, for the Neon frame round the cover): each
 *  band's level between the lowest and the highest it has lately been, 0 to 1. A loud song holds its low bands at the top
 *  all the time, so what followed the bass alone swelled once and stood still; this moves with every beat, loud song or
 *  quiet, and a really quiet one still moves less than a loud one. */
class LevelLift(n: Int) {
    private val lo = FloatArray(n)
    private val hi = FloatArray(n)
    /** Each band's rise now, 0 to 1. */
    val bands = FloatArray(n)
    private var allLo = 0f
    private var allHi = 0f
    /** The whole music's rise now, 0 to 1. */
    var all = 0f
        private set

    fun step(levels: FloatArray, dt: Float) {
        // how fast the lowest and the highest are forgotten: most of the way in about two seconds
        val f = 1f - Math.exp((-dt / FORGET).toDouble()).toFloat()
        var sum = 0f
        for (b in bands.indices) {
            val l = levels.getOrElse(b) { 0f }.coerceIn(0f, 1f); sum += l
            hi[b] = maxOf(l, hi[b] + (l - hi[b]) * f); lo[b] = minOf(l, lo[b] + (l - lo[b]) * f)
            bands[b] = rise(l, lo[b], hi[b], BAND_SPAN)
        }
        val m = if (bands.isEmpty()) 0f else sum / bands.size
        allHi = maxOf(m, allHi + (m - allHi) * f); allLo = minOf(m, allLo + (m - allLo) * f)
        all = rise(m, allLo, allHi, ALL_SPAN)
    }

    /** [span]: the least difference that counts as all the way, so a steady tone's tremble isn't made a leap. */
    private fun rise(l: Float, lo: Float, hi: Float, span: Float): Float =
        ((l - lo) / maxOf(hi - lo, span)).coerceIn(0f, 1f) * (0.3f + hi * 1.4f).coerceAtMost(1f)

    /** The rise at [m] along the bands (0 the bass, 1 the treble), flowing from one band to the next. */
    fun at(m: Float): Float {
        if (bands.isEmpty()) return 0f
        val x = m.coerceIn(0f, 1f) * (bands.size - 1); val c = Math.round(x)
        var s = 0f; var w = 0f
        for (b in (c - 3)..(c + 3)) { val d = (b - x) / 1.6f; val k = Math.exp((-d * d).toDouble()).toFloat()
            s += bands[Math.floorMod(b.let { if (it < 0) -it else if (it >= bands.size) 2 * (bands.size - 1) - it else it }, bands.size)] * k; w += k }
        return s / w
    }

    companion object { const val FORGET = 1.1f; const val BAND_SPAN = 0.22f; const val ALL_SPAN = 0.10f }
}
