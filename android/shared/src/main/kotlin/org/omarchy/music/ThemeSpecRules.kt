package org.omarchy.music

/** A theme you made (6.0: Personalization › Make your own › New theme): every choice a theme has, kept as one line
 *  (key|name|setting=value;…), so backups, Sync and share codes carry it like a layout of yours. The app turns it into
 *  the theme it draws with (MyThemes); here only what it holds, its line, its limits and Randomize.
 *
 *  Corners in dp (pill below 0: fully round ends). Fonts: sans, serif, mono, cursive. weight is added to every font
 *  weight. text, title, space, art and icon scale the standard sizes. cards: none, soft, glass, outline, raised.
 *  border scales the frames of chips and pills (0: none), line the lines between rows (0: none), lineWidth is their
 *  thickness in dp. quiet: how strong the quiet text (artists, times, notes) is: below 1 fainter,
 *  above 1 (6.2.1, up to 2) nearer the text's colour and bolder. tracking and titleTracking: letter spacing (in ems). */
data class ThemeSpec(
    val key: String, val name: String,
    val small: Float = 6f, val card: Float = 14f, val big: Float = 22f, val pill: Float = -1f,
    val font: String = "sans", val titleFont: String = "sans", val titleItalic: Boolean = false,
    val weight: Int = 0, val text: Float = 1f, val title: Float = 1f,
    val tracking: Float = 0f, val titleTracking: Float = 0f,
    val space: Float = 1f, val art: Float = 1f, val icon: Float = 1f,
    val cards: String = "none", val border: Float = 1f, val line: Float = 1f, val lineWidth: Float = 0.5f,
    val dashed: Boolean = false, val quiet: Float = 1f,
)

object ThemeSpecRules {
    const val PREFIX = "mytheme-"
    /** The fonts a theme can use: the device's own, then the nineteen the app brings (6.2.1), the same on the phone
     *  and the PC, so a theme looks alike on both and in a share code. */
    val FONTS = listOf("sans" to "Device font") + BundledFonts.ALL.map { it.key to it.name }
    val CARDS = listOf("none" to "None", "soft" to "Soft", "glass" to "Glass", "outline" to "Outline", "raised" to "Raised")

    /** Each number's range: (lowest, highest). */
    val RANGES: Map<String, Pair<Float, Float>> = mapOf(
        "small" to (0f to 30f), "card" to (0f to 40f), "big" to (0f to 50f), "pill" to (-1f to 30f),
        "weight" to (-300f to 300f), "text" to (0.8f to 1.3f), "title" to (0.8f to 1.5f),
        "tracking" to (-0.05f to 0.2f), "titleTracking" to (-0.05f to 0.3f),
        "space" to (0.6f to 1.8f), "art" to (0.5f to 1.4f), "icon" to (0.8f to 1.6f),
        "border" to (0f to 3f), "line" to (0f to 2.5f), "lineWidth" to (0.5f to 3f), "quiet" to (0.5f to 2f))

    /** Kept in its range, to three decimals (so a line read back is exactly what was kept). */
    private fun clamp(k: String, v: Float): Float = r3(RANGES[k]?.let { (lo, hi) -> v.coerceIn(lo, hi) } ?: v)
    private fun r3(v: Float): Float = kotlin.math.round(v * 1000f) / 1000f

    /** Every number kept in its range, fonts and cards ones there are, and the name tidy. */
    fun tidy(s: ThemeSpec): ThemeSpec = s.copy(
        name = s.name.replace('|', '/').replace('\n', ' ').replace(';', ',').trim().take(60),
        small = clamp("small", s.small), card = clamp("card", s.card), big = clamp("big", s.big),
        pill = if (s.pill < 0f) -1f else clamp("pill", s.pill),
        font = s.font.takeIf { f -> FONTS.any { it.first == f } } ?: "sans",
        titleFont = s.titleFont.takeIf { f -> FONTS.any { it.first == f } } ?: "sans",
        weight = clamp("weight", s.weight.toFloat()).toInt() / 100 * 100,
        text = clamp("text", s.text), title = clamp("title", s.title),
        tracking = clamp("tracking", s.tracking), titleTracking = clamp("titleTracking", s.titleTracking),
        space = clamp("space", s.space), art = clamp("art", s.art), icon = clamp("icon", s.icon),
        cards = s.cards.takeIf { c -> CARDS.any { it.first == c } } ?: "none",
        border = clamp("border", s.border), line = clamp("line", s.line), lineWidth = clamp("lineWidth", s.lineWidth),
        quiet = clamp("quiet", s.quiet))

    private fun n(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()

    fun encode(s0: ThemeSpec): String {
        val s = tidy(s0)
        val f = listOf("small" to n(s.small), "card" to n(s.card), "big" to n(s.big), "pill" to n(s.pill),
            "font" to s.font, "titleFont" to s.titleFont, "titleItalic" to (if (s.titleItalic) "1" else "0"),
            "weight" to s.weight.toString(), "text" to n(s.text), "title" to n(s.title),
            "tracking" to n(s.tracking), "titleTracking" to n(s.titleTracking),
            "space" to n(s.space), "art" to n(s.art), "icon" to n(s.icon),
            "cards" to s.cards, "border" to n(s.border), "line" to n(s.line), "lineWidth" to n(s.lineWidth),
            "dashed" to (if (s.dashed) "1" else "0"), "quiet" to n(s.quiet))
        return s.key + "|" + s.name + "|" + f.joinToString(";") { "${it.first}=${it.second}" }
    }

    /** A kept line back (null: not one). What it doesn't say stays as standard, so an older line still reads. */
    fun decode(line: String): ThemeSpec? {
        val p = line.trim().split("|", limit = 3)
        if (p.size < 3 || !p[0].startsWith(PREFIX)) return null
        val m = p[2].split(";").mapNotNull { kv -> kv.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
        val d = ThemeSpec(p[0].trim(), p[1].trim())
        fun f(k: String, def: Float) = m[k]?.toFloatOrNull() ?: def
        return tidy(ThemeSpec(d.key, d.name,
            small = f("small", d.small), card = f("card", d.card), big = f("big", d.big), pill = f("pill", d.pill),
            font = m["font"] ?: d.font, titleFont = m["titleFont"] ?: d.titleFont, titleItalic = m["titleItalic"] == "1",
            weight = m["weight"]?.toIntOrNull() ?: d.weight, text = f("text", d.text), title = f("title", d.title),
            tracking = f("tracking", d.tracking), titleTracking = f("titleTracking", d.titleTracking),
            space = f("space", d.space), art = f("art", d.art), icon = f("icon", d.icon),
            cards = m["cards"] ?: d.cards, border = f("border", d.border), line = f("line", d.line), lineWidth = f("lineWidth", d.lineWidth),
            dashed = m["dashed"] == "1", quiet = f("quiet", d.quiet)))
    }

    /** Randomize: every choice picked by chance, but kept to what reads well (no tiny type, no tracking and big type
     *  together beyond the ranges, quiet text never too faint). */
    fun random(key: String, name: String, r: kotlin.random.Random): ThemeSpec {
        fun pick(k: String, lo: Float? = null, hi: Float? = null): Float {
            val (a, b) = RANGES.getValue(k); val l = lo ?: a; val h = hi ?: b
            return ((l + r.nextFloat() * (h - l)) * 100f).toInt() / 100f
        }
        val round = r.nextInt(4)
        return tidy(ThemeSpec(key, name,
            small = pick("small"), card = pick("card"), big = pick("big"), pill = if (round == 0) pick("pill", 0f) else -1f,
            font = FONTS.random(r).first, titleFont = FONTS.random(r).first, titleItalic = r.nextInt(4) == 0,
            weight = (r.nextInt(-2, 4)) * 100, text = pick("text", 0.9f, 1.15f), title = pick("title", 0.9f, 1.3f),
            tracking = if (r.nextInt(3) == 0) pick("tracking", 0f, 0.08f) else 0f, titleTracking = if (r.nextInt(3) == 0) pick("titleTracking", 0f, 0.15f) else 0f,
            space = pick("space", 0.75f, 1.5f), art = pick("art", 0.7f, 1.2f), icon = pick("icon", 0.9f, 1.4f),
            cards = CARDS.random(r).first, border = pick("border"), line = pick("line"), lineWidth = pick("lineWidth", 0.5f, 2f),
            dashed = r.nextInt(4) == 0, quiet = pick("quiet", 0.65f, 1f)))
    }
}
