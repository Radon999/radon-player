package org.omarchy.music

/** A cover's colours as you see them (5.3.40): every pixel is put in one of the seventeen colours
 *  ([SceneBookRules.COLOURS]) and the colours are ranked by how much of the cover they fill. The main colour is the one
 *  there is most of, the first sub-colour the next, the second a colour there is a little of (less than the other two).
 *  A dark red is Red when the cover shows red brighter somewhere too (the old reading averaged a cover and called a
 *  dark red one Very dark); a cover only of dark shades is Very dark, one with next to no colour Black and white,
 *  Grey or Misty. Pure. */
object CoverReadRules {
    const val BLACK = 0; const val GREY = 1; const val MISTY = 2; const val DARK = 3; const val PALE = 4; const val HUES = 5
    /** How much of the cover a colour must fill to be a sub-colour: the first, and the second ("a little"). */
    const val SUB1 = 0.04f
    const val SUB2 = 0.015f

    /** What a cover was read as: its main colour and sub-colours (places in the seventeen), how much of the cover each
     *  fills (0..1, main first), and a colour for the main one taken from the cover itself (0xRRGGBB) that the scenes
     *  read as that same colour. */
    data class Reading(val main: Int, val subs: List<Int>, val shares: List<Float>, val rgb: Int, val subRgb: List<Int> = emptyList())

    /** A scene's backdrop, top to bottom (0xRRGGBB): the main colour comes first and fills the top half, as it matters most,
     *  then the sub-colours; with sub-colours off (Personalization, beside Scenes from the cover), or none, the main colour
     *  alone. The sub-colours are still read and kept either way. */
    fun bands(main: Int, subs: List<Int>, useSubs: Boolean): List<Int> =
        if (!useSubs || subs.isEmpty()) listOf(main, main) else listOf(main) + List(subs.size) { main } + subs

    /** Which of the seventeen colours one pixel (0xRRGGBB) is. */
    fun slotOf(p: Int): Int {
        val r = (p shr 16 and 255) / 255f; val g = (p shr 8 and 255) / 255f; val b = (p and 255) / 255f
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val c = mx - mn; val l = (mx + mn) / 2f
        val tinted = c >= 0.035f && c / mx.coerceAtLeast(1e-3f) >= 0.3f
        if (c < 0.07f) return when {
            l < 0.25f -> if (tinted) DARK else BLACK
            l > 0.72f -> if (tinted) PALE else MISTY
            else -> GREY
        }
        if (l > 0.88f) return PALE
        val h = CoverSceneRules.hsl(p).first
        return HUES + (((h + 15f) % 360f) / 30f).toInt().coerceIn(0, 11)
    }

    /** How much of the cover a colour must fill, brighter than a dark shade, for its dark shades to count as it. */
    const val SHOWN = 0.03f
    /** A dark shade of a colour: coloured, but darker than the scenes take for that colour. */
    fun isShade(p: Int): Boolean { val l = CoverSceneRules.hsl(p).third; return l < 0.14f }

    /** How much a pixel counts: all the same, but black next to nothing (borders and shadows count half). */
    private fun weight(p: Int): Float = if (maxOf(p shr 16 and 255, p shr 8 and 255, p and 255) < 13) 0.5f else 1f

    /** A cover's colours from its pixels (ARGB or RGB, w across): up to grid × grid of them are looked at. null: none. */
    fun read(px: IntArray, w: Int, h: Int, grid: Int = 48): Reading? {
        if (w <= 0 || h <= 0 || px.size < w * h) return null
        val n = SceneBookRules.COLOURS.size
        val wt = FloatArray(n); val sum = Array(n) { DoubleArray(3) }
        // a dark shade of a colour (l under 0.14): that colour when the cover shows it brighter too, else Very dark
        val shadeWt = FloatArray(n); val shadeSum = Array(n) { DoubleArray(3) }
        fun add(w: FloatArray, s: Array<DoubleArray>, i: Int, p: Int, k: Float) {
            w[i] += k; s[i][0] += (p shr 16 and 255) * k.toDouble(); s[i][1] += (p shr 8 and 255) * k.toDouble(); s[i][2] += (p and 255) * k.toDouble()
        }
        val gx = minOf(grid, w); val gy = minOf(grid, h)
        for (y in 0 until gy) for (x in 0 until gx) {
            val p = px[(y * h / gy) * w + x * w / gx] and 0xFFFFFF
            val s = slotOf(p); val k = weight(p)
            if (s >= HUES && isShade(p)) add(shadeWt, shadeSum, s, p, k) else add(wt, sum, s, p, k)
        }
        val total = wt.sum() + shadeWt.sum(); if (total <= 0f) return null
        for (i in HUES until n) if (shadeWt[i] > 0f) {
            val to = if (wt[i] / total >= SHOWN) i else DARK
            wt[to] += shadeWt[i]; for (c in 0..2) sum[to][c] += shadeSum[i][c]
        }
        val ranked = (0 until n).sortedByDescending { wt[it] }
        val main = ranked[0]
        val subs = ArrayList<Int>()
        ranked.getOrNull(1)?.takeIf { wt[it] / total >= SUB1 }?.let { subs += it }
        if (subs.size == 1) ranked.getOrNull(2)?.takeIf { wt[it] / total >= SUB2 && wt[it] < wt[subs[0]] }?.let { subs += it }
        val avg = sum[main].let { a -> rgbOf((a[0] / wt[main]).toInt(), (a[1] / wt[main]).toInt(), (a[2] / wt[main]).toInt()) }
        fun avgOf(i: Int) = sum[i].let { a -> rgbOf((a[0] / wt[i]).toInt(), (a[1] / wt[i]).toInt(), (a[2] / wt[i]).toInt()) }
        return Reading(main, subs, (listOf(main) + subs).map { wt[it] / total }, colourFor(main, avg), subs.map { colourFor(it, avgOf(it)) })
    }

    /** A colour for slot made from the cover's own (avg): as it is when the scenes read it as slot, else nudged until
     *  they do (a dark red made a little lighter), else the slot's own colour. */
    fun colourFor(slot: Int, avg: Int): Int {
        if (CoverSceneRules.slot(avg) == slot) return avg
        if (slot >= HUES) {
            val (h, s, l) = CoverSceneRules.hsl(avg)
            val nudged = CoverSceneRules.rgb(h, s.coerceAtLeast(0.3f), l.coerceIn(0.2f, 0.75f))
            if (CoverSceneRules.slot(nudged) == slot) return nudged
        }
        return SceneBookRules.COLOURS[slot].second
    }

    private fun rgbOf(r: Int, g: Int, b: Int) = (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
}
