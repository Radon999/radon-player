package org.omarchy.music

/** The Now playing preset ("Follows the cover"): with it on, not only the colours come from the cover of the song
 *  playing (the Now playing look does that) but a whole scene chosen to go with them: effects behind everything and two
 *  visualizers (one round the cover, one along the bottom), all drawn in the cover's colour. So every song changes the
 *  app, and there are scenes ready for any cover: twelve colours, three kinds of cover with no colour to speak of
 *  (black-and-white, grey, misty), very dark covers and very pale ones. Each of those seventeen has five scenes
 *  (5.3.11; one each before), and one of the five is picked by chance each time a cover of that colour comes along. */
object CoverSceneRules {
    data class Scene(val name: String, val fx: List<String>, val vis: String, val bottom: String, val stars: Boolean = false,
                     /** 8.0, scenes of your own: the visualizers' colour ("": the cover's), and an energy scene's own
                      *  background, top to bottom as 0xRRGGBB (none: the cover's colours, as ever). */
                     val visColor: String = "", val bg: List<Int> = emptyList()) {
        /** The visualizer round the cover, or null: a scene of your own made with None there. */
        val middle: String? get() = vis.takeIf { it.isNotBlank() && it != NONE && !it.startsWith(AROUND) }
        /** (8.2) A visualizer drawn round the cover's own edge (one of the "Around the cover" styles) in place of the
         *  middle one: a preset that has one keeps it when it is copied to a scene. null: none. */
        val around: String? get() = vis.takeIf { it.startsWith(AROUND) }
        /** The visualizer along the bottom, or null: a scene of your own made with None there. */
        val below: String? get() = bottom.takeIf { it.isNotBlank() && it != NONE }
    }
    /** A scene of your own with no visualizer in a place (round the cover, or along the bottom): what is kept for it.
     *  (Blank is a scene not finished: no choice made yet.) */
    const val NONE = "none"
    /** What every "Around the cover" style's key starts with. */
    const val AROUND = "ar-"

    private fun five(vararg s: Scene): List<Scene> = s.toList().also { require(it.isNotEmpty()) }

    /** No colour to speak of and dark: black-and-white covers. The first of each five is the one there always was. */
    val NOIR = five(
        Scene("Noir", listOf("grain", "vignette", "spotlight"), "lissajous", "echoes"),
        Scene("Silent film", listOf("crt", "grain"), "vinyl", "pianokeys"),
        Scene("Ink", listOf("blots", "vignette"), "enso", "inkstrokes"),
        Scene("Obsidian", listOf("facets", "sheen"), "gem", "shards"),
        Scene("Newsprint", listOf("halftone", "grain"), "polygons", "blocks")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Eclipse", listOf("eclipse", "dust"), "ring", "echoes"),
                Scene("Film reel", listOf("filmstrip", "grain", "lightleak"), "vinyl", "pianokeys"),
                Scene("Cathedral", listOf("arches", "dust", "vignette"), "rosewindow", "pipes"),
                Scene("Cobweb", listOf("web", "fog", "vignette"), "spiral", "needles"),
                Scene("Marquee", listOf("marquee", "glitter"), "sunburst", "led")) + CoverScenes8.NOIR
    /** No colour and neither dark nor pale: grey. */
    val SILVER = five(
        Scene("Silver", listOf("scanlines", "sheen"), "clockwork", "dotbars"),
        Scene("Steel", listOf("rivets", "sheen"), "polygons", "needles"),
        Scene("Graphite", listOf("topo", "vignette"), "orbits", "scope"),
        Scene("Marble", listOf("veins", "sheen"), "rosewindow", "pipes"),
        Scene("Static", listOf("halftone", "glitch"), "tunnel", "chunky")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Clockworks", listOf("gears", "vignette"), "clockwork", "steps"),
                Scene("Rainy window", listOf("wetglass", "fog"), "ripples", "rain"),
                Scene("Dust motes", listOf("dust", "lightleak"), "particles", "glow"),
                Scene("Monuments", listOf("pyramids", "fog", "twinkle"), "polygons", "towers"),
                Scene("Mercury", listOf("ribbons", "sheen"), "lissajous", "mirror")) + CoverScenes8.SILVER
    /** No colour and pale. */
    val MIST = five(
        Scene("Mist", listOf("fog", "clouds"), "ripples", "curtain"),
        Scene("First snow", listOf("snow", "bokeh"), "particles", "glow"),
        Scene("Pearl", listOf("orbs", "sheen"), "iris", "mirror"),
        Scene("Steam", listOf("vapour", "bokeh"), "ring", "capsules"),
        Scene("Linen", listOf("stripes", "vignette"), "spiral", "needles")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Frosted glass", listOf("frost", "bokeh"), "crystal", "glow"),
                Scene("Blizzard", listOf("snowflakes", "snow", "fog"), "ring", "hills"),
                Scene("Polar", listOf("icebergs", "snow"), "lightrays", "tides"),
                Scene("Dandelion clock", listOf("dandelion", "clouds"), "flower", "grass"),
                Scene("Gossamer", listOf("dust"), "iris", "curtain")) + CoverScenes8.MIST
    /** A colour, but very dark. */
    val NIGHT = five(
        Scene("Night", listOf("twinkle", "constellation", "moon"), "starfield", "echoes", stars = true),
        Scene("Meteor shower", listOf("meteors", "twinkle", "moon"), "nova", "outlines", stars = true),
        Scene("Night sea", listOf("sea", "moon"), "beacon", "tides", stars = true),
        Scene("Deep space", listOf("planet", "comets", "twinkle", "moon"), "orbits", "dots", stars = true),
        Scene("Northern lights", listOf("aurora", "mountains", "twinkle"), "lightrays", "aurora", stars = true)) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Milky Way", listOf("milkyway", "mountains", "shooting", "moon"), NONE, "hills", stars = true),
                Scene("Corona", listOf("eclipse", "twinkle", "comets"), NONE, "echoes", stars = true),
                Scene("Moonlit pond", listOf("moon", "lilypads", "fireflies", "lake"), "ripples", NONE, stars = true),
                Scene("Abyss", listOf("ocean", "jellyfish"), "anemone", NONE),
                Scene("Oasis night", listOf("palms", "moon", "twinkle", "beach"), NONE, NONE, stars = true)) + CoverScenes8.NIGHT
    /** A colour, but very pale. */
    val DAYLIGHT = five(
        Scene("Daylight", listOf("bokeh", "sunbeams"), "flower", "ribbon"),
        Scene("Porcelain", listOf("sheen", "topo"), "mandala", "dotbars"),
        Scene("Morning haze", listOf("drift"), "iris", "curtain"),
        Scene("Prism", listOf("prism", "shimmer"), "kaleido", "glasstiles"),
        Scene("Picnic", listOf("plaid", "polka"), "sunflower", "bounce")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Balloon fiesta", listOf("balloons", "clouds"), "sunburst", "hills"),
                Scene("Butterfly garden", listOf("butterflies", "sunbeams", "petals", "wind"), "flower", "grass"),
                Scene("Summer field", listOf("wheat", "sunbeams", "birds", "wind"), "sunflower", NONE),
                Scene("Silk", listOf("ribbons", "glitter"), "iris", "wave"),
                Scene("Seaside", listOf("palms", "birds", "waves", "beach", "sunset"), "ring", NONE)) + CoverScenes8.DAYLIGHT

    /** By colour, round the wheel from red: each a slice of 30 degrees (red is the slice either side of 0), five scenes each. */
    val BY_HUE: List<List<Scene>> = listOf<List<Scene>>(
        five(Scene("Embers", listOf("embers", "lava"), "vortex", "flames"),                    // red
            Scene("Volcano", listOf("mountains", "beat-blobs", "volcano", "beat-lava"), NONE, NONE),
            Scene("Ruby", listOf("sheen", "vignette"), "kaleido", "led"),
            Scene("Fire dance", listOf("beat-sparks", "beat-glow"), "sunburst", "flames"),
            Scene("Red planet", listOf("planet", "dunes"), NONE, "terrain")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Magma", listOf("lava", "beat-lava"), "pulse", NONE),
                Scene("Opening night", listOf("footlights", "glitter"), "rosewindow", "pianokeys"),
                Scene("Blood moon", listOf("moon", "mountains", "embers"), NONE, "hills", stars = true),
                Scene("Candlelight", listOf("candles", "bokeh", "vignette"), "mandala", NONE),
                Scene("Red silk", listOf("ribbons", "lightleak"), "kaleido", "curtain")),
        five(Scene("Lantern light", listOf("lanterns", "sunbeams"), NONE, NONE),      // orange
            Scene("Desert", listOf("dunes", "sun"), NONE, "terrain"),
            Scene("Autumn", listOf("leaves", "sunbeams", "wind", "autumntree"), "mandala", "grass"),
            Scene("Foundry", listOf("rivets", "embers"), "clockwork", "pipes"),
            Scene("Sunset drive", listOf("sun", "grid"), NONE, "skyline")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Savanna", listOf("birds", "wheat", "wind", "mesas"), NONE, NONE),
                Scene("Giza", listOf("pyramids", "birds"), "lightrays", NONE),
                Scene("Monarchs", listOf("butterflies", "sunbeams", "leaves", "wind", "autumntree"), "flower", "ribbon"),
                Scene("Campfire", listOf("embers", "pines", "twinkle", "campfire"), "vortex", NONE, stars = true),
                Scene("Golden hour", listOf("lightleak", "palms", "birds", "beach", "sunset"), NONE, NONE)),
        five(Scene("Sunrise", listOf("mountains", "sunrise"), "lightrays", "glow"),           // yellow
            Scene("Honey", listOf("hexagons", "drops"), "honeycomb", "capsules"),
            Scene("Amber", listOf("orbs", "vignette"), "vinyl", "mirror"),
            // (5.3.15, the owner's call: nineteen scenes that didn't look right were replaced, here and in other colours.
            // Gold, with its fans behind an Art Deco fan, was taken out in 5.3.15: the two drew over each other. The owner's call.)
            Scene("Lemonade", listOf("bokeh", "shimmer"), "ripples", "dotbars"),
            Scene("Sunny day", listOf("sunbeams", "slices"), "sunburst", "bounce")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Harvest", listOf("wheat", "sunbeams", "dandelion", "wind"), "sunflower", NONE),
                Scene("Vigil", listOf("dust", "vignette"), "ring", "glow"),
                Scene("Gold dust", listOf("glitter", "lightleak"), "kaleido", "dotbars"),
                Scene("High noon", listOf("cacti", "dust", "sunrise"), NONE, "terrain"),
                Scene("Balloon race", listOf("balloons", "clouds", "sunbeams"), "flower", "hills")),
        five(Scene("Citrus", listOf("bokeh", "stripes"), "sunburst", "capsules"),              // yellow-green
            Scene("Glow worms", listOf("beat-fireflies", "fog"), "ring", "grass"),
            Scene("Greenhouse", listOf("sunbeams", "topo"), "mandala", "wave"),
            Scene("Spring", listOf("petals", "sunbeams", "wind"), "sunflower", "ribbon"),
            Scene("Neon lime", listOf("frame", "halftone"), "atom", "led")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Bamboo grove", listOf("bamboo", "dust", "sunbeams"), "enso", "grass"),
                Scene("Firefly field", listOf("fireflies", "wheat", "twinkle", "wind"), "ring", "grass"),
                Scene("Hanging garden", listOf("vines", "butterflies", "sunbeams"), "flower", "ribbon"),
                Scene("Lily pond", listOf("lilypads", "dandelion", "sunbeams", "wind", "sunsetsea"), "lotus", NONE),
                Scene("Neon jungle", listOf("vines", "neonrain", "frame"), NONE, "neon")),
        five(Scene("Forest", listOf("pines", "fog"), NONE, NONE),                  // green
            Scene("Emerald", listOf("facets", "shimmer"), "gem", "shards"),
            Scene("Fern gully", listOf("leaves", "rain", "wind"), "spiral", "grass"),
            Scene("Code", listOf("digital", "circuit"), "radar", "matrix"),
            Scene("Northern forest", listOf("pines", "aurora"), "lightrays", "aurora")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Rainforest", listOf("vines", "wetglass", "fog"), "iris", "rain"),
                Scene("Koi pond", listOf("ocean", "koi", "bokeh"), "ripples", NONE),
                Scene("Emerald city", listOf("twinkle", "metropolis"), "lightrays", NONE),
                Scene("Greenwood", listOf("pines", "birds", "sunbeams"), "ring", "hills"),
                Scene("Crystal cave", listOf("crystals", "dust", "glitter", "cave"), "polygons", "shards")),
        five(   // sea green
            Scene("Jade", listOf("veins", "shimmer"), "gem", "glasstiles"),
            Scene("Seaglass", listOf("orbs", "sheen"), "polygons", "mirror"),
            Scene("Lagoon", listOf("waves", "bokeh"), NONE, "wave"),
            Scene("Mint", listOf("polka", "bubbles"), "lotus", "capsules")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Jellyfish bloom", listOf("ocean", "jellyfish"), "anemone", NONE),
                Scene("Mangrove", listOf("vines", "lilypads", "fog"), "ripples", NONE),
                Scene("Sea cave", listOf("crystals", "sea", "dust", "seacave"), NONE, NONE),
                Scene("Aurora bay", listOf("aurora", "icebergs", "twinkle"), "lightrays", "aurora", stars = true)),
        five(Scene("Reef", listOf("ocean", "coral", "jellyfish", "koi"), "anemone", NONE),                    // teal
            Scene("Whirlpool", listOf("ocean", "eddy", "bubbles"), NONE, "bubbles"),
            Scene("Patina", listOf("patina", "rivets"), "clockwork", "pipes"),
            Scene("Glacier", listOf("icicles", "fog"), "crystal", "shards"),
            Scene("Deep water", listOf("ocean", "beat-bubbles", "jellyfish", "koi"), "ripples", "echoes")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Glow tide", listOf("horizon", "glitter", "twinkle", "sunrise"), "ripples", NONE),
                Scene("Tea garden", listOf("bamboo", "dust"), "lotus", "wave"),
                Scene("Sunken city", listOf("ocean", "bubbles", "metropolis", "jellyfish", "koi"), NONE, "pipes"),
                Scene("Kelp forest", listOf("ocean", "vines", "jellyfish", "bubbles"), "anemone", "coralbars")),
        five(Scene("Open sky", listOf("clouds", "kites"), "kite", "ribbon"),                   // sky blue
            Scene("Lighthouse", listOf("sea", "lighthouse"), "beacon", NONE),
            Scene("Snow day", listOf("snow", "mountains", "snowflakes"), "crystal", NONE),
            Scene("Sound waves", listOf("beat-wave", "beat-ripples"), "ripples", NONE)) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Balloon morning", listOf("balloons", "clouds", "birds", "pier", "sunset"), NONE, NONE),
                Scene("Fjord", listOf("icebergs", "birds", "clouds"), NONE, NONE),
                Scene("Blue hour", listOf("horizon", "twinkle", "moonsea"), NONE, "skyline"),
                Scene("Windswept", listOf("dandelion", "clouds", "ribbons", "wind"), "flower", "ribbon"),
                Scene("Snow globe", listOf("snowflakes", "glitter", "pines", "snow"), "crystal", NONE)),
        five(Scene("Rain", listOf("rain", "clouds"), "pulse", "rain"),                         // blue
            Scene("Thunderstorm", listOf("lightning", "rain", "clouds"), "vortex", "rain"),
            Scene("City night", listOf("skyline", "twinkle", "metropolis", "moon", "bridge"), NONE, "skyline"),
            Scene("Denim", listOf("weave", "stripes"), "stringart", "stitches"),
            Scene("Arcade", listOf("pixels", "crt"), "polygons", "chunky")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Neon rain", listOf("neonrain"), NONE, "neon"),
                Scene("Night window", listOf("wetglass", "bokeh", "vignette"), "ripples", "rain"),
                Scene("The deep", listOf("ocean", "jellyfish", "bubbles"), "ripples", "bubbles"),
                Scene("Polar night", listOf("snowflakes", "aurora", "mountains", "moon"), NONE, "aurora", stars = true)),
        five(Scene("Galaxy", listOf("nebula", "spiral", "twinkle", "milkyway", "solarsystem"), "galaxy", "echoes", stars = true),   // violet
            Scene("Warp", listOf("warp", "comets", "eclipse", "solarsystem"), NONE, "outlines", stars = true),
            Scene("Stained glass", listOf("rays"), "rosewindow", "glasstiles"),
            Scene("Laser show", listOf("beat-lasers", "beat-fog"), "atom", "neon"),
            Scene("Shooting stars", listOf("shooting", "constellation", "eclipse", "solarsystem"), "starfield", "dots", stars = true)) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Event horizon", listOf("eclipse", "milkyway", "comets"), "vortex", "echoes", stars = true),
                Scene("Cosmic dust", listOf("milkyway", "nebula", "glitter", "solarsystem"), "orbits", "dots", stars = true),
                Scene("Amethyst", listOf("crystals", "glitter"), "gem", "glasstiles"),
                Scene("Neon alley", listOf("neonrain", "frame", "metropolis"), "polygons", "led"),
                Scene("Twilight temple", listOf("arches", "twinkle"), "mandala", "pipes", stars = true)),
        five(Scene("Dream", listOf("orbs", "drift", "sparkle"), "orbits", "bubbles"),          // purple
            Scene("Synthwave", listOf("grid", "sun", "scanlines"), "lissajous", "skyline"),
            Scene("Disco", listOf("beat-disco", "beat-spots", "mirrorball"), "kaleido", "led"),
            Scene("Opal", listOf("shimmer", "prism"), "gem", "glow"),
            Scene("Plum wine", listOf("drapes", "bokeh"), "vinyl", "pipes")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Wisteria", listOf("vines", "petals", "bokeh", "wind", "blossomtree"), "flower", "grass"),
                Scene("Masquerade", listOf("marquee", "glitter", "ribbons"), "iris", "curtain"),
                Scene("Lavender field", listOf("wheat", "horizon", "dandelion", "wind", "sunset"), NONE, "grass"),
                Scene("Moon jellies", listOf("jellyfish", "orbs", "glitter"), "anemone", "glow"),
                Scene("Encore", listOf("footlights", "beat-fog", "glitter"), "sunburst", "pianokeys")),
        five(Scene("Rose quartz", listOf("orbs", "sheen"), "iris", "glow"),                  // pink
            Scene("Valentine", listOf("hearts", "beat-heart"), "heart", "ecg"),
            Scene("Flamingo", listOf("bokeh", "drift"), "ring", "ribbon"),
            Scene("Candy floss", listOf("clouds", "breathe"), "particles", "capsules"),
            Scene("Neon pink", listOf("frame", "scanlines"), "lissajous", "neon")) +
            // 5.3.15: five more, with the effects made for them (Effects4.kt)
            five(Scene("Sakura", listOf("branches", "petals", "bokeh", "wind"), "lotus", "wave"),
                Scene("Butterfly ball", listOf("butterflies", "glitter", "bokeh"), "kaleido", "dotbars"),
                Scene("Pink dawn", listOf("horizon", "clouds", "birds", "dawn"), "lightrays", NONE),
                Scene("Ballet", listOf("ribbons", "glitter", "lightleak"), "spiral", "curtain"),
                Scene("Carousel", listOf("marquee", "balloons", "glitter"), "sunburst", "led"))).mapIndexed { i, own -> own + CoverScenes8.BY_HUE[i] }   // 8.0: ten more each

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
