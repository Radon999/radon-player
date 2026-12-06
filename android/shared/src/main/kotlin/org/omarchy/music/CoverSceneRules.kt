package org.omarchy.music

/** The Now playing preset ("Follows the cover"): with it on, not only the colours come from the cover of the song
 *  playing (the Now playing look does that) but a whole scene chosen to go with them: effects behind everything and two
 *  visualizers (one round the cover, one along the bottom), all drawn in the cover's colour. So every song changes the
 *  app, and there are scenes ready for any cover: twelve colours, three kinds of cover with no colour to speak of
 *  (black-and-white, grey, misty), very dark covers and very pale ones. Each of those seventeen has five scenes
 *  (5.3.11; one each before), and one of the five is picked by chance each time a cover of that colour comes along. */
object CoverSceneRules {
    data class Scene(val name: String, val fx: List<String>, val vis: String, val bottom: String, val stars: Boolean = false)

    private fun five(vararg s: Scene): List<Scene> = s.toList().also { require(it.size == PER_COLOUR) }
    /** How many scenes each colour has to pick from. */
    const val PER_COLOUR = 5

    /** No colour to speak of and dark: black-and-white covers. The first of each five is the one there always was. */
    val NOIR = five(
        Scene("Noir", listOf("grain", "vignette", "spotlight"), "lissajous", "echoes"),
        Scene("Silent film", listOf("crt", "grain"), "vinyl", "pianokeys"),
        Scene("Ink", listOf("blots", "vignette"), "enso", "inkstrokes"),
        Scene("Obsidian", listOf("facets", "sheen"), "gem", "shards"),
        Scene("Newsprint", listOf("halftone", "grain"), "polygons", "blocks"))
    /** No colour and neither dark nor pale: grey. */
    val SILVER = five(
        Scene("Silver", listOf("scanlines", "sheen"), "clockwork", "dotbars"),
        Scene("Steel", listOf("rivets", "sheen"), "polygons", "needles"),
        Scene("Graphite", listOf("topo", "vignette"), "orbits", "scope"),
        Scene("Marble", listOf("veins", "sheen"), "rosewindow", "pipes"),
        Scene("Static", listOf("halftone", "glitch"), "tunnel", "chunky"))
    /** No colour and pale. */
    val MIST = five(
        Scene("Mist", listOf("fog", "clouds"), "ripples", "curtain"),
        Scene("First snow", listOf("snow", "bokeh"), "particles", "glow"),
        Scene("Pearl", listOf("orbs", "sheen"), "iris", "mirror"),
        Scene("Steam", listOf("steam", "bokeh"), "ring", "capsules"),
        Scene("Linen", listOf("stripes", "vignette"), "spiral", "needles"))
    /** A colour, but very dark. */
    val NIGHT = five(
        Scene("Night", listOf("twinkle", "constellation", "moon"), "starfield", "echoes", stars = true),
        Scene("Meteor shower", listOf("meteors", "twinkle"), "nova", "outlines", stars = true),
        Scene("Night sea", listOf("sea", "moon"), "beacon", "tides"),
        Scene("Deep space", listOf("planet", "comets", "twinkle"), "orbits", "dots", stars = true),
        Scene("Northern lights", listOf("aurora", "mountains", "twinkle"), "lightrays", "aurora", stars = true))
    /** A colour, but very pale. */
    val DAYLIGHT = five(
        Scene("Daylight", listOf("bokeh", "sunbeams"), "flower", "ribbon"),
        Scene("Porcelain", listOf("sheen", "topo"), "mandala", "dotbars"),
        Scene("Morning haze", listOf("fog", "drift"), "iris", "curtain"),
        Scene("Prism", listOf("prism", "shimmer"), "kaleido", "glasstiles"),
        Scene("Picnic", listOf("plaid", "polka"), "sunflower", "bounce"))

    /** By colour, round the wheel from red: each a slice of 30 degrees (red is the slice either side of 0), five scenes each. */
    val BY_HUE: List<List<Scene>> = listOf(
        five(Scene("Embers", listOf("embers", "lava"), "vortex", "flames"),                    // red
            Scene("Volcano", listOf("mountains", "beat-blobs"), "nova", "ziggurat"),
            Scene("Ruby", listOf("sheen", "vignette"), "kaleido", "led"),
            Scene("Fire dance", listOf("beat-sparks", "beat-glow"), "sunburst", "flames"),
            Scene("Red planet", listOf("planet", "dunes"), "radar", "terrain")),
        five(Scene("Lantern light", listOf("lanterns", "sunbeams"), "sunburst", "hills"),      // orange
            Scene("Desert", listOf("dunes", "sun"), "compass", "terrain"),
            Scene("Autumn", listOf("leaves", "sunbeams"), "mandala", "grass"),
            Scene("Foundry", listOf("rivets", "embers"), "clockwork", "pipes"),
            Scene("Sunset drive", listOf("sun", "grid"), "tunnel", "skyline")),
        five(Scene("Sunrise", listOf("sun", "mountains"), "lightrays", "glow"),           // yellow
            Scene("Honey", listOf("hexagons", "drops"), "honeycomb", "capsules"),
            Scene("Amber", listOf("orbs", "vignette"), "vinyl", "mirror"),
            // (5.3.15, the owner's call: nineteen scenes that didn't look right were replaced, here and in other colours.
            // Gold, with its fans behind an Art Deco fan, was taken out in 5.3.15: the two drew over each other. The owner's call.)
            Scene("Lemonade", listOf("bokeh", "shimmer"), "ripples", "dotbars"),
            Scene("Sunny day", listOf("sunbeams", "slices"), "sunburst", "bounce")),
        five(Scene("Citrus", listOf("bokeh", "stripes"), "sunburst", "capsules"),              // yellow-green
            Scene("Glow worms", listOf("beat-fireflies", "fog"), "ring", "grass"),
            Scene("Greenhouse", listOf("sunbeams", "topo"), "mandala", "wave"),
            Scene("Spring", listOf("petals", "sunbeams"), "sunflower", "ribbon"),
            Scene("Neon lime", listOf("frame", "halftone"), "atom", "led")),
        five(Scene("Forest", listOf("pines", "fog"), "mandala", "coralbars"),                  // green
            Scene("Emerald", listOf("facets", "shimmer"), "gem", "shards"),
            Scene("Fern gully", listOf("leaves", "rain"), "spiral", "grass"),
            Scene("Code", listOf("digital", "circuit"), "radar", "matrix"),
            Scene("Northern forest", listOf("pines", "aurora"), "lightrays", "aurora")),
        five(Scene("Jungle pool", listOf("leaves", "waves"), "iris", "tides"),                 // sea green
            Scene("Jade", listOf("veins", "shimmer"), "gem", "glasstiles"),
            Scene("Seaglass", listOf("orbs", "sheen"), "polygons", "mirror"),
            Scene("Lagoon", listOf("waves", "bokeh"), "whirlpool", "wave"),
            Scene("Mint", listOf("polka", "bubbles"), "lotus", "capsules")),
        five(Scene("Reef", listOf("coral", "bubbles"), "anemone", "tides"),                    // teal
            Scene("Whirlpool", listOf("eddy", "bubbles"), "whirlpool", "bubbles"),
            Scene("Patina", listOf("patina", "rivets"), "clockwork", "pipes"),
            Scene("Glacier", listOf("icicles", "fog"), "crystal", "stalactites"),
            Scene("Deep water", listOf("sea", "beat-bubbles"), "ripples", "echoes")),
        five(Scene("Open sky", listOf("clouds", "kites"), "kite", "ribbon"),                   // sky blue
            Scene("Lighthouse", listOf("beam", "sea"), "beacon", "tides"),
            Scene("Snow day", listOf("snow", "mountains"), "crystal", "hills"),
            Scene("Sound waves", listOf("beat-wave", "beat-ripples"), "ripples", "wave"),
            Scene("Regatta", listOf("bunting", "waves"), "compass", "pennants")),
        five(Scene("Rain", listOf("rain", "clouds"), "pulse", "rain"),                         // blue
            Scene("Thunderstorm", listOf("lightning", "rain", "clouds"), "vortex", "rain"),
            Scene("City night", listOf("skyline", "twinkle"), "tunnel", "skyline"),
            Scene("Denim", listOf("weave", "stripes"), "stringart", "stitches"),
            Scene("Arcade", listOf("pixels", "crt"), "polygons", "chunky")),
        five(Scene("Galaxy", listOf("nebula", "spiral", "twinkle"), "galaxy", "echoes", stars = true),   // violet
            Scene("Warp", listOf("warp", "comets"), "tunnel", "outlines", stars = true),
            Scene("Stained glass", listOf("mosaic", "rays"), "rosewindow", "glasstiles"),
            Scene("Laser show", listOf("beat-lasers", "beat-fog"), "atom", "neon"),
            Scene("Shooting stars", listOf("shooting", "constellation", "planet"), "starfield", "dots", stars = true)),
        five(Scene("Dream", listOf("orbs", "drift", "sparkle"), "orbits", "bubbles"),          // purple
            Scene("Synthwave", listOf("grid", "sun", "scanlines"), "lissajous", "skyline"),
            Scene("Disco", listOf("beat-disco", "beat-spots"), "kaleido", "led"),
            Scene("Opal", listOf("shimmer", "prism"), "gem", "glow"),
            Scene("Plum wine", listOf("drapes", "bokeh"), "vinyl", "drapefolds")),
        five(Scene("Rose quartz", listOf("orbs", "sheen"), "iris", "glow"),                  // pink
            Scene("Valentine", listOf("hearts", "beat-heart"), "heart", "ecg"),
            Scene("Flamingo", listOf("bokeh", "drift"), "ring", "ribbon"),
            Scene("Candy floss", listOf("clouds", "breathe"), "particles", "capsules"),
            Scene("Neon pink", listOf("frame", "scanlines"), "lissajous", "neon")))

    /** Every colour's five: Noir, Silver, Mist, Night, Daylight, then the twelve round the wheel. */
    val GROUPS: List<List<Scene>> = listOf(NOIR, SILVER, MIST, NIGHT, DAYLIGHT) + BY_HUE
    val ALL: List<Scene> = GROUPS.flatten()

    /** A colour's hue (0 to 360), saturation and lightness (0 to 1). */
    fun hsl(rgb: Int): Triple<Float, Float, Float> {
        val r = ((rgb shr 16) and 0xFF) / 255f; val g = ((rgb shr 8) and 0xFF) / 255f; val b = (rgb and 0xFF) / 255f
        val max = maxOf(r, g, b); val min = minOf(r, g, b); val d = max - min; val l = (max + min) / 2f
        if (d < 0.0001f) return Triple(0f, 0f, l)
        val s = d / (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(0.0001f)
        val h = when (max) { r -> 60f * (((g - b) / d) % 6f); g -> 60f * ((b - r) / d + 2f); else -> 60f * ((r - g) / d + 4f) }
        return Triple(if (h < 0) h + 360f else h, s.coerceIn(0f, 1f), l)
    }

    /** A colour from hue (0 to 360), saturation and lightness (0 to 1), as 0xRRGGBB. */
    fun rgb(h: Float, s: Float, l: Float): Int {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s; val hh = ((h % 360f) + 360f) % 360f / 60f
        val x = c * (1f - kotlin.math.abs(hh % 2f - 1f)); val m = l - c / 2f
        val (r, g, b) = when (hh.toInt()) { 0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x); 3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x) }
        fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** The whole app's background with this preset: the cover as if blurred right out behind everything, its own
     *  colours running down the window (bands: the cover's colour at its top, middle and bottom). Each keeps its hue,
     *  with its brightness brought into the range white text reads on and its colour calmed a little, so a cover that
     *  is teal above, red in the middle and navy below gives a window that is too. Fewer than two bands: null. */
    fun backdrop(bands: List<Int>): List<Int>? {
        if (bands.size < 2) return null
        return bands.map { val (h, s, l) = hsl(it); rgb(h, s.coerceAtMost(0.7f), l.coerceIn(0.15f, 0.36f)) }
    }

    /** The five scenes for a cover's main colour (0xRRGGBB). null (no cover, nothing playing): none, the app as you set it. */
    fun scenes(rgb: Int?): List<Scene>? {
        if (rgb == null) return null
        val (h, s, l) = hsl(rgb)
        return when {
            s < 0.12f -> if (l < 0.25f) NOIR else if (l > 0.72f) MIST else SILVER
            l < 0.14f -> NIGHT
            l > 0.82f -> DAYLIGHT
            else -> BY_HUE[(((h + 15f) % 360f) / 30f).toInt().coerceIn(0, 11)]
        }
    }

    /** Which of the seventeen colours a cover is: its place in [GROUPS] (null: no cover). */
    fun slot(rgb: Int?): Int? = scenes(rgb)?.let { five -> GROUPS.indexOfFirst { it === five } }

    /** One of the five for this colour, by chance. Never [last] (the scene that was just on), so two albums of the same
     *  colour one after the other don't look alike. */
    fun scene(rgb: Int?, last: Scene? = null, rnd: kotlin.random.Random = kotlin.random.Random.Default): Scene? {
        val five = scenes(rgb) ?: return null
        return five.filter { it != last }.random(rnd)
    }
}
