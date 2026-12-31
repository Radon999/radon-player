package org.omarchy.music.ui

import org.omarchy.music.CopiedRules
import org.omarchy.music.CoverSceneRules
import org.omarchy.music.SceneBookRules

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

    const val COPIED = CopiedRules.SECTION
    /** (8.2) One of yours: under Yours when you made it, under Copied from other sources when it is a copy of another kind (Copy to…). */
    private fun yoursOr(k: String) = if (Copied.of(k) != null) COPIED else YOURS

    /** (8.2, the owner's wish) Only Light and Dark: every ready-made look under the one it is. (9.1.12, the owner's:
     *  Simple (the look of Simplistic mode) "would be in the basic area of looks"; and Now Playing, 29 Dec 2026: it's
     *  neither Dark nor Light, it takes the cover's colours) */
    fun look(k: String): String = when {
        yours(k) -> yoursOr(k)
        k == Looks.SIMPLISTIC || k == Looks.NOW_PLAYING -> "Basics"
        k == "apple" || k == "light" || Looks.isLight(k) -> "Light"
        else -> "Dark"
    }

    /** (8.2, the owner's wish) One section with every theme. */
    const val THEMES = "Themes"
    fun theme(k: String): String = if (yours(k)) YOURS else THEMES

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
        k == "beat-bubbles" -> "Weather and nature"   // (8.2.1: Bubbles no longer pops on the beat, so it is with the other bubbles)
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
        k == "slim" || k == "off" || k == "" || k == CoverSceneRules.NONE -> "Basics"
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
        yours(k) -> yoursOr(k)
        k.startsWith("wrap-") && k.removePrefix("wrap-") in Looks.PLACES8 -> "Places and moments"
        k.startsWith("wrap-") -> "Materials and places"
        k in Looks.NEON -> "Neon"
        else -> "Basics"
    }

    const val PLACES_MOMENTS = "Places and moments"
    const val SCENE_PRESETS = "Scenes copied to presets"
    const val CARD_PRESETS = "Personalization presets"; const val CARD_SCENES = "Scenes"; const val CARD_ENERGY = "Energy scenes"
    private fun number(k: String, prefix: String): Int? = k.removePrefix(prefix).takeIf { it != k }?.toIntOrNull()

    /** Lyrics cards (8.2, the owner's wish): Basics (Your look, Now playing and the first thirty), Places and moments (the
     *  rest of the ready-made ones), Sound clips, and every preset, scene and energy scene as a card. */
    fun card(k: String): String = when {
        k.startsWith(LyricsCards.FROM_PRESET) -> CARD_PRESETS
        k.startsWith(LyricsCards.FROM_SCENE) -> if (LyricsCards.sceneSlot(k)?.let { SceneBookRules.isEnergy(it) } == true) CARD_ENERGY else CARD_SCENES
        yours(k) -> yoursOr(k)
        k.startsWith("clip-") -> "Sound clips"
        else -> number(k, "card-")?.let { if (it <= 30) "Basics" else PLACES_MOMENTS } ?: "Basics"
    }
    /** Inside Scenes and Energy scenes: the colour (or the energy) each is for. */
    fun cardFold(k: String): String = if (!k.startsWith(LyricsCards.FROM_SCENE)) "" else LyricsCards.sceneSlot(k)?.let { SceneBookRules.slotName(it) }.orEmpty()

    /** Presets (8.2, the owner's wish): Basics (the two that follow the cover, the first thirty and the music scenes),
     *  Places and moments (every other ready-made one), the scenes you copied to presets, your other copies, and yours. */
    fun preset(k: String): String = when {
        yours(k) -> if (Copied.of(k) == Copied.SCENE || MyPresets.followsScene(k)) SCENE_PRESETS else yoursOr(k)
        else -> number(k, "preset-")?.let { if (it <= 30 || it in 61..90) "Basics" else PLACES_MOMENTS } ?: "Basics"
    }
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
