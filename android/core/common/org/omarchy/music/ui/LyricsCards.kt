package org.omarchy.music.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.omarchy.music.Music
import org.omarchy.music.Prefs

/** A lyrics card's style: its background (a fade from top to bottom), the card behind the words (its colour, how see-through,
 *  its corners), the words', the song name's, the soft text's and the "Radon Player" mark's colours, the stars and effects
 *  behind (each effect in its own colour, see [LookFx]), the type (bold or not, its size) and the cover (square or round). */
data class MyCard(val key: String, val name: String, val top: Long, val bottom: Long, val panel: Long, val panelAlpha: Float,
                  val words: Long, val title: Long, val soft: Long, val brand: Long, val fx: Set<String> = emptySet(),
                  val stars: Boolean = false, val corners: Float = 44f, val heavy: Boolean = false, val roundCover: Boolean = false,
                  val textScale: Float = 1f) {
    fun encode() = listOf(key, name.replace('|', '/'), top.toString(16), bottom.toString(16), panel.toString(16), panelAlpha,
        words.toString(16), title.toString(16), soft.toString(16), brand.toString(16), fx.joinToString(","), stars, corners, heavy,
        roundCover, textScale).joinToString("|")
}

/** Lyrics card styles: Your look (the card in the app's look, as it always was), 60 ready-made ones, and the ones you make
 *  (Settings › Personalization › Make your own › New lyrics card), kept with the app's settings so Sync and backups carry
 *  them. The Lyrics card box picks one; the last one picked stays. */
object LyricsCards {
    const val PREF = "my_lyric_cards"      // yours, one a line (see MyCard.encode)
    const val PICKED = "lyric_card_style"  // the one in use
    const val LOOK = "look"                // Your look
    const val NOW = "nowplaying"           // Now playing: as the Now playing screen looks (the cover's colours), whatever the look

    private fun p(n: Int, name: String, top: Long, bottom: Long, panel: Long, alpha: Float, words: Long, title: Long, soft: Long,
                  fx: String = "", stars: Boolean = false, corners: Float = 44f, heavy: Boolean = false, round: Boolean = false,
                  scale: Float = 1f, brand: Long = title) =
        MyCard("card-$n", name, top, bottom, panel, alpha, words, title, soft, brand,
            fx.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(), stars, corners, heavy, round, scale)

    val PRESETS: List<MyCard> = listOf(
        p(1, "Synthwave", 0xFF0F0524, 0xFF2A0845, 0xFF000000, 0.35f, 0xFFFFFFFF, 0xFFFF2FA8, 0xFFC9A7FF, "grid@ffff2fa8,sun@ffffc21a", corners = 28f),
        p(2, "Aurora night", 0xFF041B2D, 0xFF0A0F1F, 0xFF000000, 0.30f, 0xFFE8FFF8, 0xFF1FFF6E, 0xFF8FD8C8, "aurora,twinkle", stars = true),
        p(3, "Golden hour", 0xFF5A330C, 0xFF1A0E05, 0xFF000000, 0.25f, 0xFFFFF4DF, 0xFFFFC21A, 0xFFE0B878, "sunbeams@ffffd27a,embers@ffffa23a", heavy = true),
        p(4, "Cherry blossom", 0xFFFCE4EC, 0xFFF8BBD0, 0xFFFFFFFF, 0.55f, 0xFF4A1F2E, 0xFFD81B60, 0xFF8E5A6B, "petals@ffff8fb1", corners = 64f, round = true),
        p(5, "Ocean deep", 0xFF02203A, 0xFF010B16, 0xFF000000, 0.30f, 0xFFE3F4FF, 0xFF14E4FF, 0xFF7FB3D0, "sea,bubbles@ff8fe8ff,moon"),
        p(6, "Misty pines", 0xFF13261A, 0xFF07120B, 0xFF000000, 0.30f, 0xFFEAF5E6, 0xFF9BE37A, 0xFF9BB59A, "pines,fog"),
        p(7, "Desert dusk", 0xFF7A3B1E, 0xFF2B1408, 0xFF000000, 0.25f, 0xFFFFF1E3, 0xFFFF9F43, 0xFFE2B08A, "dunes,sun@ffff7a1a"),
        p(8, "Old TV", 0xFF161616, 0xFF262626, 0xFF000000, 0.45f, 0xFFD8FFD8, 0xFF1FFF6E, 0xFF7FBF7F, "crt,scanlines", corners = 8f, heavy = true),
        p(9, "Code rain", 0xFF000000, 0xFF001A08, 0xFF000000, 0.50f, 0xFFB6FFB0, 0xFF1FFF6E, 0xFF5FBF5F, "digital@ff1fff6e", corners = 4f),
        p(10, "Cotton candy", 0xFFFFD6F5, 0xFFC9E7FF, 0xFFFFFFFF, 0.60f, 0xFF3A2E4A, 0xFFA24DFF, 0xFF7A6A8E, "bubbles@ffffffff,sparkle@ffa24dff", corners = 72f, round = true),
        p(11, "Thunderstorm", 0xFF1B2330, 0xFF0B0F16, 0xFF000000, 0.35f, 0xFFEEF3FA, 0xFF8EC5FF, 0xFF9AA7BA, "rain,lightning,clouds"),
        p(12, "First snow", 0xFFDDEBF7, 0xFFAFC8DE, 0xFFFFFFFF, 0.50f, 0xFF1E2B3A, 0xFF2F7BFF, 0xFF5E7389, "snow@ffffffff", corners = 40f),
        p(13, "Galaxy", 0xFF0A0418, 0xFF1B0B33, 0xFF000000, 0.30f, 0xFFF4EEFF, 0xFFC084FC, 0xFFA99BC8, "spiral,nebula,twinkle", stars = true),
        p(14, "Lava lamp", 0xFF2A0505, 0xFF120202, 0xFF000000, 0.30f, 0xFFFFE9E2, 0xFFFF4D1A, 0xFFE09A88, "lava@ffff4d1a,embers"),
        p(15, "Notebook", 0xFFF5F2EA, 0xFFE9E3D3, 0xFFFFFFFF, 0.70f, 0xFF222222, 0xFF111111, 0xFF6B665C, "graph@ffcfc7b4,grain", corners = 12f, heavy = true),
        p(16, "Comic book", 0xFFFFE14D, 0xFFFFC21A, 0xFFFFFFFF, 0.90f, 0xFF111111, 0xFFE53935, 0xFF444444, "halftone@ffe0a800,burst@ffffffff", corners = 10f, heavy = true, scale = 1.1f),
        p(17, "Vaporwave", 0xFF3A1C71, 0xFFD76D77, 0xFF000000, 0.25f, 0xFFFFFFFF, 0xFF01CDFE, 0xFFFFB3E6, "grid@ff01cdfe,prism"),
        p(18, "Firefly meadow", 0xFF0F1F12, 0xFF050A06, 0xFF000000, 0.30f, 0xFFF4FFE8, 0xFFE6FF5C, 0xFFA8C090, "fireflies@ffe6ff5c,pines"),
        p(19, "Love letter", 0xFF3A0A1A, 0xFF1A050C, 0xFF000000, 0.30f, 0xFFFFE8EE, 0xFFFF5C8A, 0xFFD98FA3, "hearts@ffff5c8a,bokeh", corners = 60f, round = true),
        p(20, "Concert", 0xFF050505, 0xFF15051F, 0xFF000000, 0.35f, 0xFFFFFFFF, 0xFFFF2FA8, 0xFFBBBBBB, "spotlight,rays,confetti", heavy = true),
        p(21, "Circuit", 0xFF06141A, 0xFF020809, 0xFF000000, 0.40f, 0xFFD8FBFF, 0xFF14E4FF, 0xFF6FB7C2, "circuit@ff14e4ff,glitch", corners = 6f),
        p(22, "Autumn", 0xFF4A2511, 0xFF1F0E06, 0xFF000000, 0.28f, 0xFFFFF0E0, 0xFFFF8A3D, 0xFFD9A47E, "leaves"),
        p(23, "Moonlight", 0xFF0E1430, 0xFF05081A, 0xFF000000, 0.30f, 0xFFEEF1FF, 0xFFDDE3FF, 0xFF9EA6C8, "moon,clouds,twinkle", stars = true),
        p(24, "Hyperspace", 0xFF000000, 0xFF0A0A14, 0xFFFFFFFF, 0.06f, 0xFFE8E8FF, 0xFFFFFFFF, 0xFF9A9AB8, "warp,comets"),
        p(25, "Cabin plaid", 0xFF3B1414, 0xFF1E0A0A, 0xFF000000, 0.35f, 0xFFFFF3E8, 0xFFFFC97A, 0xFFD4A98A, "plaid,embers", corners = 18f),
        p(26, "Polka pop", 0xFFFFF3B0, 0xFFFFD1DC, 0xFFFFFFFF, 0.75f, 0xFF2A2A2A, 0xFFFF3D7F, 0xFF6A6A6A, "polka@ffff9ab8", heavy = true, round = true, corners = 56f),
        p(27, "Neon frame", 0xFF07070F, 0xFF0F0F1E, 0xFF000000, 0.30f, 0xFFF0F0FF, 0xFFB6FF1A, 0xFF9AA0B0, "frame@ffb6ff1a,hexagons@ff2a3a10"),
        p(28, "Contours", 0xFF1E2A22, 0xFF0E1510, 0xFF000000, 0.30f, 0xFFEAF2E6, 0xFFC9E4A3, 0xFF9AAE94, "topo@ff4d6b55", corners = 24f),
        p(29, "Meteor night", 0xFF0B0B1A, 0xFF1A0B0B, 0xFF000000, 0.30f, 0xFFFFEDE0, 0xFFFFB347, 0xFFC8A890, "meteors,constellation", stars = true),
        p(30, "Dream orbs", 0xFF1A1033, 0xFF33104A, 0xFF000000, 0.25f, 0xFFFBF4FF, 0xFFFFC2F2, 0xFFC9B4DA, "orbs,drift,sparkle", round = true, corners = 52f),
        // 4.0.14: thirty more, one for each of the new looks (its colours and its own effect behind the words)
        p(31, "Stained glass", 0xFF0F0B1E, 0xFF1E1147, 0xFF000000, 0.30f, 0xFFF3EEFF, 0xFFFFD23F, 0xFF9A8FC0, "sunbeams", corners = 16f, heavy = true),
        p(32, "Copper patina", 0xFF2A1A12, 0xFF143A34, 0xFF000000, 0.30f, 0xFFF6E9DD, 0xFF3FD0B0, 0xFFB89A84, "patina", corners = 28f),
        p(33, "Blueprint", 0xFF0F3D7A, 0xFF0A2C5C, 0xFF000000, 0.30f, 0xFFEAF2FF, 0xFFE8F1FF, 0xFF9DB9E0, "draft", corners = 8f),
        p(34, "Terrazzo", 0xFFF4EFE6, 0xFFE9E0D0, 0xFFFFFFFF, 0.60f, 0xFF2E2A26, 0xFFC8553D, 0xFF7C746A, "chips", corners = 36f, heavy = true, round = true),
        p(35, "Art deco", 0xFF0C1B1A, 0xFF14302D, 0xFF000000, 0.30f, 0xFFF5EBD0, 0xFFE8C25A, 0xFFA89F7E, "fans", corners = 6f, heavy = true, scale = 1.08f),
        p(36, "Bauhaus", 0xFFF2EDE0, 0xFFE6DFCC, 0xFFFFFFFF, 0.60f, 0xFF1A1A1A, 0xFFE63329, 0xFF6B6B6B, "shapes", corners = 6f, heavy = true),
        p(37, "Jade", 0xFF0B2A22, 0xFF14473A, 0xFF000000, 0.30f, 0xFFE8F7EE, 0xFF9FE8B8, 0xFF8DB5A2, "swirls", corners = 42f, round = true),
        p(38, "Coral reef", 0xFF06283A, 0xFF0A4458, 0xFF000000, 0.30f, 0xFFEAF8FF, 0xFFFF7A6B, 0xFF86B4C8, "coral", corners = 54f, round = true),
        p(39, "Amber", 0xFF2B1500, 0xFF5A2E00, 0xFF000000, 0.30f, 0xFFFFF3DC, 0xFFFFB000, 0xFFC9A36B, "drops", corners = 46f, heavy = true, round = true),
        p(40, "Ink wash", 0xFFF3EFE7, 0xFFE6DFD2, 0xFFFFFFFF, 0.60f, 0xFF1D1D1D, 0xFFB3261E, 0xFF77736B, "blots", corners = 10f),
        p(41, "Denim", 0xFF1E3557, 0xFF142844, 0xFF000000, 0.30f, 0xFFEDF2FA, 0xFFF2A93B, 0xFF9FB2CC, "weave", corners = 20f, heavy = true),
        p(42, "Velvet theatre", 0xFF3A0714, 0xFF5C0B22, 0xFF000000, 0.30f, 0xFFFFEFE6, 0xFFF2C14E, 0xFFC99AA0, "drapes", corners = 26f, heavy = true, scale = 1.08f),
        p(43, "Glacier cave", 0xFF061A2E, 0xFF0E3A5C, 0xFF000000, 0.30f, 0xFFEAF8FF, 0xFF7FE7FF, 0xFF8FB6CC, "icicles", corners = 12f),
        p(44, "Obsidian", 0xFF0A0A0D, 0xFF15151B, 0xFF000000, 0.30f, 0xFFEDEDF2, 0xFFFF5A3C, 0xFF8A8A96, "facets", corners = 6f, heavy = true),
        p(45, "Tropical punch", 0xFFFFF4D6, 0xFFFFE3A8, 0xFFFFFFFF, 0.60f, 0xFF3A2030, 0xFFE8336D, 0xFF8A6A70, "slices", corners = 66f, heavy = true, round = true),
        p(46, "Carnival", 0xFF1B1464, 0xFF2B1FA0, 0xFF000000, 0.30f, 0xFFFFF8E8, 0xFFFFD400, 0xFFB3ACD9, "bunting", corners = 32f, heavy = true, round = true),
        p(47, "Origami", 0xFFF7F5F0, 0xFFECE8DF, 0xFFFFFFFF, 0.60f, 0xFF26282B, 0xFFE8590C, 0xFF7B7F85, "cranes", corners = 6f),
        p(48, "Marble hall", 0xFFEEEDEA, 0xFFE0DED8, 0xFFFFFFFF, 0.60f, 0xFF222326, 0xFF8A6D1D, 0xFF7A7C82, "veins", corners = 14f),
        p(49, "Moss and stone", 0xFF22261F, 0xFF2E3329, 0xFF000000, 0.30f, 0xFFECEFE4, 0xFFB5D46A, 0xFF9AA38C, "pebbles", corners = 40f, round = true, scale = 1.08f),
        p(50, "Peacock", 0xFF0A1440, 0xFF0B3A5A, 0xFF000000, 0.30f, 0xFFEEF2FF, 0xFF2FE0C2, 0xFF97A2D6, "shimmer", corners = 50f, heavy = true, round = true),
        p(51, "Lighthouse", 0xFF0B1626, 0xFF13233A, 0xFF000000, 0.30f, 0xFFEEF3FA, 0xFFFFE28A, 0xFF8FA3BD, "lighthouse", corners = 18f),
        p(52, "Tea house", 0xFFF2EBDD, 0xFFE6DCC6, 0xFFFFFFFF, 0.60f, 0xFF2B2A22, 0xFF5E7D2B, 0xFF7C7766, "vapour", corners = 24f),
        p(53, "Crayon box", 0xFFFFFDF7, 0xFFFFF4D9, 0xFFFFFFFF, 0.60f, 0xFF222222, 0xFF2F6FED, 0xFF707070, "scribbles", corners = 44f, heavy = true, round = true),
        p(54, "Lantern festival", 0xFF140A2E, 0xFF2E1040, 0xFF000000, 0.30f, 0xFFFFF2E6, 0xFFFF9F45, 0xFFBFA6C9, "lanterns", corners = 56f, round = true),
        p(55, "Game cartridge", 0xFF2B2D3A, 0xFF20222C, 0xFF000000, 0.30f, 0xFFECECF4, 0xFF9D8CFF, 0xFFA2A5B8, "pixels", corners = 10f, heavy = true),
        p(56, "Glowshroom", 0xFF150B26, 0xFF0B2A30, 0xFF000000, 0.30f, 0xFFF0EAFF, 0xFF5CF2E0, 0xFFA596C8, "spores", corners = 62f, round = true, scale = 1.08f),
        p(57, "Opal", 0xFFF1F4F8, 0xFFE8EEF6, 0xFFFFFFFF, 0.60f, 0xFF262A36, 0xFF7A5CE0, 0xFF7C8497, "shimmer", corners = 52f, round = true),
        p(58, "Rust and steel", 0xFF1C1F22, 0xFF2A2E33, 0xFF000000, 0.30f, 0xFFE8EAEC, 0xFFFF7A2F, 0xFF949BA3, "rivets", corners = 8f, heavy = true),
        p(59, "Plum wine", 0xFF2A0A2E, 0xFF48103E, 0xFF000000, 0.30f, 0xFFFCEBFA, 0xFFFF8FB8, 0xFFC29AC6, "eddy", corners = 48f, round = true),
        p(60, "Kite sky", 0xFFDDF1FF, 0xFFC6E6FF, 0xFFFFFFFF, 0.60f, 0xFF16324A, 0xFFE8452C, 0xFF5E7C96, "kites", corners = 38f, heavy = true, round = true),
    ) + CARDS8   // 8.0: twenty-five more (Content8.kt)
    /** 8.0: the styles made for sound clips. Lyrics cards like the rest, in a section of their own in the menus. */
    val CLIPS: List<MyCard> get() = CLIPS8

    private var from = "\u0000"; private var cache: List<MyCard> = emptyList()
    /** The ones you made. */
    fun mine(): List<MyCard> {
        val text = Prefs.text(PREF)
        if (text != from) {
            cache = text.lines().mapNotNull { l -> runCatching { val f = l.split("|")
                MyCard(f[0], f[1], f[2].toLong(16), f[3].toLong(16), f[4].toLong(16), f[5].toFloat(), f[6].toLong(16), f[7].toLong(16),
                    f[8].toLong(16), f[9].toLong(16), f[10].split(",").filter { it.isNotBlank() }.toSet(), f[11].toBoolean(), f[12].toFloat(),
                    f[13].toBoolean(), f[14].toBoolean(), f[15].toFloat()) }.getOrNull() }
            from = text
        }
        return cache
    }
    fun all(): List<MyCard> = PRESETS + CLIPS + mine()
    /** (9.1) Simplistic: the card as the app looks in Simplistic mode (the cover blurred behind a frosted panel, white
     *  words, no effects), whichever mode is on. Its background is drawn from the song's cover ([Simplistic.backdropOf]). */
    const val SIMPLE = org.omarchy.music.SimplisticRules.STYLE
    val simple = MyCard(SIMPLE, org.omarchy.music.SimplisticRules.STYLE_NAME, 0xFF3A3C44, 0xFF1B1C21, 0xFFFFFFFF, 0.13f, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFD2D4DA, 0xFFFFFFFF)
    /** The style a card is drawn in: Your look and Now playing are Simplistic too while the mode is on (as the app is).
     *  With the Simple look, Your look is, with your stars and effects over it. now: the Now playing style was asked for. */
    fun drawn(style: MyCard?, now: Boolean = false): MyCard? = style ?: if (Simplistic.on) simple
        else if (Simplistic.look && !now) simple.copy(name = "Simple", fx = C.fx, stars = C.stars) else null
    /** Whether that is the Simple look as Your look: its background as strong as Vibrancy says, as the app's own is. */
    fun asSimpleLook(style: MyCard?, now: Boolean): Boolean = (style == null && !now && Simplistic.look && !Simplistic.on) || simplePreset(style)
    /** A preset's card, the preset being on the Simple look: drawn as that look is (it was plain grey), with the preset's effects. */
    fun simplePreset(style: MyCard?): Boolean = style != null && presetLook(style) == Looks.SIMPLISTIC
    private fun presetLook(style: MyCard): String? = if (style.key.startsWith(FROM_PRESET)) { lentMenu(); lentPresets[style.key]?.look } else null
    /** The colour of the effects that follow the look, on a card in this style: the cover's for Your look (as [lookColour] has
     *  it) and for a preset on a look in the cover's colours, else the style's own bright colour. */
    fun followColour(style: MyCard?, own: Boolean, plain: Color, t: org.omarchy.music.Track, art: androidx.compose.ui.graphics.ImageBitmap?): Color = when {
        style?.let { presetLook(it) } in setOf(Looks.SIMPLISTIC, Looks.NOW_PLAYING) -> coverRgbOf(t, art)?.let { Vibrancy.of(coverBars(it)) } ?: plain
        own -> lookColour(t, art)
        else -> plain
    }
    /** What a card's other effects are drawn in: with the Simple look (own), nearly white with a breath of the cover's
     *  colour, as the app draws them there; else the style's own bright colour. */
    fun fxAccent(own: Boolean, plain: Color, t: org.omarchy.music.Track, art: androidx.compose.ui.graphics.ImageBitmap?): Color =
        if (!own) plain else coverRgbOf(t, art)?.let { Vibrancy.of(Looks.glassColors(it).accent) } ?: plain
    /** The colour of a card's effects that follow the look, on Your look: with a look in the cover's colours (Simple, Now
     *  playing) this song's cover's, as Now playing's visualizers have it, else the look's. */
    fun lookColour(t: org.omarchy.music.Track, art: androidx.compose.ui.graphics.ImageBitmap?): Color {
        if (Music.lookNow != Looks.NOW_PLAYING) return C.accent
        val rgb = coverRgbOf(t, art) ?: return LookFx.lookColour()
        return Vibrancy.of(coverBars(rgb))
    }
    /** A song's cover's main colour, as the app reads it (null: no cover). */
    fun coverRgbOf(t: org.omarchy.music.Track, art: androidx.compose.ui.graphics.ImageBitmap?): Int? =
        org.omarchy.music.SceneFix.rgbOf(t) ?: Music.coverRgb?.takeIf { Music.current()?.id == t.id } ?: art?.let { Tint.artColor(small(it)) }
    /** A cover small, as its colour is read from (64 across). */
    private fun small(art: androidx.compose.ui.graphics.ImageBitmap): androidx.compose.ui.graphics.ImageBitmap {
        if (art.width <= 64 && art.height <= 64) return art
        val out = androidx.compose.ui.graphics.ImageBitmap(64, 64)
        androidx.compose.ui.graphics.Canvas(out).drawImageRect(art, dstSize = androidx.compose.ui.unit.IntSize(64, 64),
            paint = androidx.compose.ui.graphics.Paint().apply { filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium })
        return out
    }
    /** What Your look is drawn from now, for a picture of it kept to be made again when any of it changes. */
    fun lookStamp(): String = "${Music.look}|${C.accent.hashCode()}|${C.fx.hashCode()}|${C.stars}|${Vibrancy.amount}"
    fun of(key: String): MyCard? = if (key == SIMPLE) simple else if (borrowed(key)) lent(key) else (listOfNotNull(draft) + all()).firstOrNull { it.key == key }

    // ---- 8.2: any preset, scene or energy scene as a card (the Style menu's "Personalization presets", "Scenes", "Energy scenes") ----
    /** A style that is a preset ("from-preset:" and its key) or a scene ("from-scene:" and its row key) as a card: its
     *  colours, stars and effects, made afresh from the preset or scene as it is now. Nothing is kept for it. */
    const val FROM_PRESET = "from-preset:"; const val FROM_SCENE = "from-scene:"
    fun borrowed(key: String) = key.startsWith(FROM_PRESET) || key.startsWith(FROM_SCENE)
    /** What those were last worked out from (your presets, your edits of the ready-made ones, your scenes). */
    private fun stamp() = listOf(Prefs.text(MyPresets.PREF), Prefs.text(org.omarchy.music.PresetEditRules.PREF), Prefs.text(SceneBook.MINE), Prefs.text(MyLooks.PREF))
    private var lentFor: List<String> = emptyList(); private val lentCards = HashMap<String, MyCard?>()
    private fun lent(key: String): MyCard? {
        val now = stamp()
        if (now != lentFor) { lentCards.clear(); menuCache = null; lentFor = now }
        lentMenu()   // (the presets, read once for all of them)
        return lentCards.getOrPut(key) { runCatching {
            val r = if (key.startsWith(FROM_PRESET)) lentPresets[key]?.let { Convert.ofPreset(it) } else Convert.ofScene(key.removePrefix(FROM_SCENE))
            r?.let { Convert.cardOf(it, key) } }.getOrNull() }
    }
    private val lentPresets = HashMap<String, MyPresets.Preset>()
    private var menuCache: Triple<List<Pair<String, String>>, Map<String, Int>, List<String>>? = null
    /** Every preset, then every scene and energy scene (the ready-made ones and yours), as the menu lists them; and the
     *  colour or energy each scene is for. */
    private fun lentMenu(): Pair<List<Pair<String, String>>, Map<String, Int>> {
        val now = stamp()
        menuCache?.let { if (it.third == now) return it.first to it.second }
        val R = org.omarchy.music.SceneBookRules
        val slots = LinkedHashMap<String, Int>()
        val list = ArrayList<Pair<String, String>>()
        runCatching {
            lentPresets.clear()
            for (p in MyPresets.all()) if (p.key != CoverScene.PRESET && p.key != CoverScene.GLASS_PRESET) { list += (FROM_PRESET + p.key) to p.name; lentPresets[FROM_PRESET + p.key] = p }
            val mine = SceneBook.mine()
            for (slot in R.slots(false) + R.slots(true)) {
                val ready = if (R.isEnergy(slot)) org.omarchy.music.CoverScenes8.ENERGY[slot - R.ENERGY_BASE] else org.omarchy.music.CoverSceneRules.GROUPS[slot]
                for (d in ready) { val k = FROM_SCENE + R.defaultKey(d.name); if (k !in slots) { slots[k] = slot; list += k to d.name } }
                for (m in mine) if (m.slot == slot) { val k = FROM_SCENE + m.key; slots[k] = slot; list += k to m.name + if (m.edited) " (edited)" else " (yours)" }
            }
        }
        menuCache = Triple(list, slots, now)
        return list to slots
    }
    /** The colour (or energy) a scene's card is for (null: not a scene's). */
    fun sceneSlot(key: String): Int? = lentMenu().second[key]

    /** (8.3.1) What a card in this style says under the website: the preset, scene, energy scene or card style it is.
     *  own: it is Your look, on the Simple look: the preset in use, if one is (9.2.2, the owner's: it said "Card style - Default -
     *  Simple" with a preset of theirs on). */
    fun shareLabel(c: MyCard, own: Boolean = false): String? = (if (own && c.key == SIMPLE) MyPresets.shareLabel() else null) ?: runCatching {
        // (8.4.53) a scene of yours that is still a ready-made preset's copy is named as a Default one
        val copy = c.key.takeIf { it.startsWith(FROM_SCENE + "c:") }?.let { k -> SceneBook.mine().firstOrNull { FROM_SCENE + it.key == k } }
            ?.takeIf { !org.omarchy.music.ShareLabelRules.sceneIsYours(it.from) }
        org.omarchy.music.ShareLabelRules.style(if (copy != null) FROM_SCENE + copy.name else c.key, c.name,
            sceneSlot(c.key)?.let { org.omarchy.music.SceneBookRules.isEnergy(it) } == true) }.getOrNull()

    /** The Style menu: Your look, the ready-made ones, yours, then (8.2) every preset and scene as a card. */
    fun menu(): List<Pair<String, String>> = listOf(LOOK to "Your look", NOW to "Now playing", SIMPLE to simple.name) + PRESETS.map { it.key to it.name } + CLIPS.map { it.key to it.name } +
        mine().map { it.key to "${it.name} (yours)" } + lentMenu().first

    /** The style in use (Your look when the one picked is gone). */
    fun picked(): String = Prefs.text(PICKED, LOOK).takeIf { it == LOOK || it == NOW || of(it) != null } ?: LOOK
    fun pick(key: String) = Prefs.setText(PICKED, key)

    fun save(c: MyCard): MyCard {
        val keyed = if (c.key.startsWith("mycard-")) c else c.copy(key = "mycard-" + System.currentTimeMillis().toString(36))
        Prefs.setText(PREF, (mine().filter { it.key != keyed.key } + keyed).joinToString("\n") { it.encode() })
        return keyed
    }
    fun delete(key: String) {
        MadeSync.forget(key)
        Prefs.setText(PREF, mine().filter { it.key != key }.joinToString("\n") { it.encode() })
        if (Prefs.text(PICKED) == key) pick(LOOK)
    }
    /** One style's few words for its menu. */
    fun describe(key: String): String {
        if (key == LOOK) return "The card in the app's look in use: its background, colours, stars and effects"
        if (key == NOW) return "The card as the Now playing screen looks with the Now playing look: the cover's colours, with your effects"
        if (key == SIMPLE) return "As the app looks in Simplistic mode: the cover blurred behind a see-through panel, white words, no effects"
        val c = of(key) ?: return ""
        val fx = LookFx.keys(c.fx).mapNotNull { k -> LookFx.ALL.firstOrNull { it.key == k }?.name }
        return (if (fx.isEmpty()) "No effects" else fx.joinToString(", ")) + (if (c.stars) ", stars" else "") +
            (if (c.roundCover) ", round cover" else "") + (if (c.heavy) ", bold words" else "")
    }
    /** The one being made: the maker's preview draws it. */
    var draft by mutableStateOf<MyCard?>(null)
}
