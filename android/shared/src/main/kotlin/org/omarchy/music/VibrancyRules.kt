package org.omarchy.music

/** Vibrancy (Settings › Personalization): the app's own colours made stronger, from 0 (as they are) to 1 (as strong as
 *  they go). A colour keeps its hue and its brightness; only how much colour is in it grows. Greys, black and white
 *  have no colour to strengthen and stay as they are (a grey look stays grey). Pure. */
object VibrancyRules {
    const val PREF = "vibrancy"
    /** At 100% a colour has this many times its colour (up to pure colour), and half the way to pure is added on top:
     *  a soft colour gets clearly richer, a strong one becomes pure. */
    private const val TIMES = 1.6f
    private const val GREY = 0.05f
    private const val FULL_FROM = 0.25f

    /** The percent the slider shows for a kept amount (0..1). */
    fun percent(amount: Float): Int = Math.round(amount.coerceIn(0f, 1f) * 100)

    /** How much colour (0..1, HSV's saturation) a colour of that much has at this amount. */
    fun saturation(s: Float, amount: Float): Float {
        val a = amount.coerceIn(0f, 1f)
        if (a <= 0f || s < GREY) return s
        val more = (s * (1f + TIMES * a)).coerceAtMost(1f)
        val full = (more + (1f - more) * 0.5f * a).coerceIn(0f, 1f)
        // Eased in from grey (6.2.2): an almost-grey colour gets only a little, so a colour that hovers around grey
        // (a visualizer on a grey album cover, its shade moving with the music) no longer jumps between grey and vivid
        val in_ = ((s - GREY) / (FULL_FROM - GREY)).coerceIn(0f, 1f)
        return s + (full - s) * in_
    }

    /** rgb (its alpha kept) at this amount. */
    fun boost(argb: Int, amount: Float): Int {
        if (amount <= 0f) return argb
        val r = ((argb shr 16) and 0xFF) / 255f; val g = ((argb shr 8) and 0xFF) / 255f; val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b); val min = minOf(r, g, b)
        if (max <= 0f) return argb
        val s = (max - min) / max
        val s2 = saturation(s, amount)
        if (s2 == s || s <= 0f) return argb
        // (each channel as far from the brightest as the new amount of colour says: hue and brightness kept)
        val k = s2 / s
        fun ch(v: Float) = Math.round((max - (max - v) * k).coerceIn(0f, 1f) * 255f)
        return (argb and 0xFF000000.toInt()) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}
