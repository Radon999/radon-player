package org.omarchy.music.ui

/** The Personalization menus hold a lot (Looks alone are over ninety), so each is shown in a few sections that fold
 *  open and shut: only the section the one in use is in starts open. This says which section each choice is in. The
 *  choices themselves are all still there; nothing is taken out. Your favourites and the ones you made get sections
 *  of their own (★ Favourites is put together by the menu itself). */
object MenuGroups {
    const val YOURS = "Yours"
    private fun yours(k: String) = k.startsWith("my") || k.startsWith("mine-")

    /** The thirty looks (and their blends, Wrapped styles and so on) added in 4.0.14. */
    val NEW = setOf("stainedglass", "patina", "blueprint", "terrazzo", "artdeco", "bauhaus", "jade", "coralreef", "amber", "inkwash",
        "denim", "velvet", "glacier", "obsidian", "tropical", "carnival", "origami", "marble", "moss", "peacock", "lighthouse", "teahouse",
        "crayon", "lanternfest", "cartridge", "glowshroom", "opal", "foundry", "plumwine", "kitesky")

    fun look(k: String): String = when {
        yours(k) -> YOURS
        k == "apple" || k == "apple-dark" || k == Looks.NOW_PLAYING -> "Basics"
        k.startsWith("neon-") -> "Neon"
        k.startsWith("scene-") -> "Music scenes"
        k in Looks.PLACES8 -> if (Looks.isLight(k)) "Places and moments: light" else "Places and moments: dark"
        k in NEW -> if (Looks.isLight(k)) "Materials and places: light" else "Materials and places: dark"
        Looks.isLight(k) -> "Light"
        else -> "Dark"
    }

    fun theme(k: String): String {
        if (yours(k)) return YOURS
        val s = Themes.ALL[k] ?: return "Lines, corners and weight"
        val sans = androidx.compose.ui.text.font.FontFamily.SansSerif
        return when {
            s.font != sans || s.titleFont != sans -> "Serif and monospace type"
            s.cards != CardStyle.NONE -> "Cards, glass and outlines"
            s.space != 1f || s.textScale != 1f || s.art != 1f || s.icon != 1f -> "Size and spacing"
            else -> "Lines, corners and weight"
        }
    }

    fun layout(k: String): String = if (yours(k)) YOURS else UiLayouts.all().firstOrNull { it.key == k }?.nav?.label ?: "☰ menu only"

    private val SKY = setOf("lightning", "sunset", "sunrise", "dawn", "eveningsun", "solarsystem", "stars", "twinkle", "shooting", "aurora", "nebula", "constellation", "comets", "meteors", "moon", "planet", "spiral", "warp", "eclipse", "milkyway", "horizon")
    private val NATURE = setOf("rain", "snow", "fireflies", "bubbles", "waves", "mountains", "petals", "leaves", "embers", "clouds", "fog",
        "sea", "dunes", "pines", "coral", "pebbles", "feathers", "spores", "swirls", "steam", "icicles",
        "jellyfish", "koi", "bamboo", "branches", "vines", "wetglass", "wheat", "icebergs", "palms", "birds", "butterflies", "dandelion", "frost", "snowflakes",
        "lilypads", "cacti", "ocean", "autumntree", "blossomtree", "wind", "rosepetals", "sunflowerfall", "vapour")
    private val PATTERNS = setOf("grid", "halftone", "stripes", "hexagons", "graph", "polka", "checker", "plaid", "circuit", "topo", "weave", "chips",
        "mosaic", "facets", "veins", "rivets", "draft", "shapes", "fans", "web", "crystals", "cracks")
    private val THINGS = setOf("skyline", "confetti", "hearts", "notes", "drops", "blots", "drapes", "slices", "bunting", "cranes", "scribbles",
        "lanterns", "pixels", "kites", "balloons", "candles", "arches", "pyramids", "gears", "filmstrip", "footlights", "marquee", "ribbons", "zen")
    /** Whole views along the bottom (8.0): a beach, a city, a waterfall… */
    private val PLACES: Set<String> by lazy { PLACE_FX.map { it.key }.toSet() + setOf("moonsea", "dusksea", "frozenlake", "lighthouse", "jungle", "stadium", "stage", "hammock", "cave", "seacave") }
    /** A fairground wheel, a mirror ball, fireworks, a castle (8.0). */
    private val NIGHTS: Set<String> by lazy { NIGHT_FX.map { it.key }.toSet() }
    /** Sky and space: drawn first, behind lightning (FxLayerRules). */
    fun sky(k: String) = k in SKY
    fun effect(k: String): String = when {
        k.startsWith("beat-") -> "Moves to the music"
        else -> effectKind(k)
    }
    private fun effectKind(k: String): String = when (k) {
        in SKY -> "Sky and space"
        in PLACES -> "Places"
        in NIGHTS -> "Nights out and sights"
        in NATURE -> "Weather and nature"
        in PATTERNS -> "Patterns and textures"
        in THINGS -> "Things"
        else -> "Light and screen"
    }

    private val NEW_BOTTOM = MORE_VIS_BOTTOM.map { it.first }.toSet()
    private val NEW_CENTRED = MORE_VIS_CENTRED.map { it.first }.toSet()
    private val VIS3_B = VIS3_BOTTOM.map { it.first }.toSet()
    private val VIS3_C = VIS3_CENTRED.map { it.first }.toSet()
    fun vis(k: String): String = when {
        yours(k) -> YOURS
        k == "slim" || k == "off" || k == "" || k == org.omarchy.music.CoverSceneRules.NONE -> "Basics"
        k in VIS3_B -> "Along the bottom: places and nights"
        k in VIS3_C -> "Around the middle: wheels and flowers"
        k in NEW_BOTTOM -> "Along the bottom: things"
        k in NEW_CENTRED -> "Around the middle: things"
        k in Vis.BUILT_CENTRED -> "Around the middle"
        else -> "Along the bottom"
    }

    /** 8.0: Basics, Colours (the plain ones), Blends (every blend, folded once more by where it came from) and Custom (yours). */
    fun visColour(k: String): String = when {
        yours(k) -> "Custom"
        k == "auto" || k == "cover" || k == "" -> "Basics"
        k in Looks.NEON || k.startsWith("c-") -> "Colours"
        else -> "Blends"
    }

    fun wrapped(k: String): String = when {
        yours(k) -> YOURS
        k.startsWith("wrap-") && k.removePrefix("wrap-") in Looks.PLACES8 -> "Places and moments"
        k.startsWith("wrap-") -> "Materials and places"
        k in Looks.NEON -> "Neon"
        else -> "Basics"
    }

    /** Lyrics cards and presets: the first thirty are scenes (Midnight drive, Thunderstorm…), the next thirty are
     *  materials and places (Stained glass, Tea house…). */
    private fun numbered(k: String, prefix: String, places: Int): String? = k.removePrefix(prefix).takeIf { it != k }?.toIntOrNull()?.let {
        when { it <= 30 -> "Scenes"; it <= 60 -> "Materials and places"; it <= places -> if (prefix == "preset-") "Music scenes" else "Places and moments"
            it <= 140 -> "Places and moments"; else -> "Places on the looks you know" } }
    fun card(k: String): String = if (yours(k)) YOURS else if (k.startsWith("clip-")) "Sound clips" else numbered(k, "card-", 85) ?: "Basics"
    fun preset(k: String): String = if (yours(k)) YOURS else numbered(k, "preset-", 90) ?: "Basics"
    /** Inside Blends, a second fold (8.0: every blend is under Blends; the plain colours under Colours). */
    fun visColourFold(k: String): String = when {
        k.startsWith("mycol-") -> "Your colours"
        yours(k) -> "Your blends"
        k in Looks.NEON -> "Bright"
        k.startsWith("c-") -> "Soft and deep"
        k.startsWith("b-") -> "Places and moments"
        k.startsWith("neon-") || k in Looks.PLACES8 -> "Neon looks"
        k in NEW -> "Materials and places"
        k == "auto" || k == "cover" || k == "" -> ""
        else -> "Classic"
    }
}
