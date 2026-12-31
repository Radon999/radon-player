@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.min
import kotlinx.coroutines.flow.first
import org.omarchy.music.CoverColourRules
import org.omarchy.music.CoverReadRules
import org.omarchy.music.Remote
import org.omarchy.music.SceneFix
import org.omarchy.music.SceneFixRules
import org.omarchy.music.Track

// The visualizer's colours: the built-in ones, blends and yours.

/** 4.0.14: thirty more blends, one in the colours of each of the new looks. */
private val MORE_VIS_COLORS: List<Pair<String, String>> = listOf("stainedglass" to "Stained glass", "patina" to "Copper patina", "blueprint" to "Blueprint", "terrazzo" to "Terrazzo", "artdeco" to "Art deco", "bauhaus" to "Bauhaus", "jade" to "Jade", "coralreef" to "Coral reef", "amber" to "Amber", "inkwash" to "Ink wash", "denim" to "Denim", "velvet" to "Velvet theatre", "glacier" to "Glacier cave", "obsidian" to "Obsidian", "tropical" to "Tropical punch", "carnival" to "Carnival", "origami" to "Origami", "marble" to "Marble hall", "moss" to "Moss and stone", "peacock" to "Peacock", "lighthouse" to "Lighthouse", "teahouse" to "Tea house", "crayon" to "Crayon box", "lanternfest" to "Lantern festival", "cartridge" to "Game cartridge", "glowshroom" to "Glowshroom", "opal" to "Opal", "foundry" to "Rust and steel", "plumwine" to "Plum wine", "kitesky" to "Kite sky")
/** The colours, for any style: the look's own (its accent; on Now playing the cover's), the blends, then plain ones
 *  (the colours that used to be styles of their own). The blends' keys never clash with the plain ones (Looks.NEON). */
private val BUILT_VIS_COLORS: List<Pair<String, String>> = listOf("auto" to "Look's colour", "cover" to "Album cover's colour", "rainbow" to "Rainbow", "twilight" to "Twilight",
    "fire" to "Fire", "ice" to "Ice", "ocean" to "Ocean", "sunset" to "Sunset", "aurora" to "Aurora", "neonpop" to "Neon pop",
    "forest" to "Forest", "magma" to "Magma", "candy" to "Candy", "goldleaf" to "Gold leaf", "synthwave" to "Synthwave",
    "mint" to "Mint", "galaxy" to "Galaxy", "pastel" to "Pastel", "bloodmoon" to "Blood moon", "acid" to "Acid",
    "silver" to "Silver") + MORE_VIS_COLORS + BLENDS8.map { it.key to it.name } + PLAIN8.map { it.first to it.second } + Looks.NEON.map { (k, v) -> k to v.first } + Looks.NEON_LOOKS.map { it.first to it.second }
/** Every colour: the built-in ones, then the blends you made. */
val VIS_COLORS: List<Pair<String, String>> get() = BUILT_VIS_COLORS + numbered(MyColours.all().map { it.key to it.name } + MyVis.colors().map { it.key to it.name }).map { (k, n) -> k to "$n (yours)" }
/** The ready-made ones alone (the colour library sorts them into Colours and Blends). */
internal val BUILT_VIS_COLOR_KEYS: List<Pair<String, String>> get() = BUILT_VIS_COLORS

/** The neon looks' colours (Neon Tokyo nights…): each look's neon, blended from its second hue (its background's,
 *  made bright) through the neon to a white-hot top on the loud parts. */
private val NEON_LOOK_GRADS: Map<String, VisGrad> by lazy {
    Looks.NEON_LOOKS.associate { (k, _, c) ->
        val (neon, shade) = c
        val hsl = FloatArray(3); colorToHsl(shade.toArgb(), hsl)
        val second = Color(hslToColor(hsl[0], 0.9f, 0.55f))
        k to VisGrad(VisGrad.LOUD, second.toArgb().toLong() and 0xFFFFFFFFL, neon.toArgb().toLong() and 0xFFFFFFFFL,
            lerp(neon, Color.White, 0.55f).toArgb().toLong() and 0xFFFFFFFFL)
    }
}

/** The colour of the cover of what's playing, for anything drawn in "Album cover's colour" whatever the look is (a
 *  visualizer in the cover's colour under any look; the look in the cover's colours is the Now playing look). Kept
 *  up to date by Main as songs change; null when there's no cover (then the look's colour stands in). */
object CoverColour {
    var rgb by mutableStateOf<Int?>(null)
    /** Its colour at its top, middle and bottom (Follows the cover's backdrop); null with no cover. */
    var bands by mutableStateOf<List<Int>?>(null)
    /** Both of the song playing's cover (null: none), or as you corrected them. */
    suspend fun read(cur: Track?) {
        // (the cover's main colour and sub-colours, read off it once: CoverReadRules)
        val read = if (cur == null) null else runCatching { Tint.readingOf(if (Remote.active) Remote.artModel(cur) else artModel(cur)) }.getOrNull()
        val fix = cur?.let { SceneFix.of(it) }
        rgb = if (cur == null) null else fix?.let { SceneFixRules.rgb(it.primary) } ?: read?.rgb?.let { it or (0xFF shl 24) }
        // ... and the scene's backdrop, top to bottom: the main colour first and most, then the sub-colours (the ones you gave
        // it in Scene colour correction, when you did), or the main colour alone with Sub-colours off
        val useSubs = CoverScene.subsOn()
        bands = if (fix != null) CoverReadRules.bands(SceneFixRules.rgb(fix.primary), fix.subs.map { SceneFixRules.rgb(it) }, useSubs)
            else read?.let { CoverReadRules.bands(it.rgb, it.subRgb, useSubs) }
    }
    /** As it's drawn: bright enough to see ([CoverColourRules]). */
    val color: Color? get() = rgb?.let { Color(CoverColourRules.shown(it)) }
}

private val RAINBOW = Array(64) { Color(hslToColor(it * 360f / 64f, 0.85f, 0.62f)) }
private val TW_A = Color(0xFF7DCFFF); private val TW_B = Color(0xFFBB9AF7)
private val FIRE_LOW = Color(0xFFE0261A); private val FIRE_HIGH = Color(0xFFFFE04A)
private val ICE_LOW = Color(0xFF2F6BFF); private val ICE_HIGH = Color(0xFFCFF8FF)
private val PASTEL = Array(64) { Color(hslToColor(it * 360f / 64f, 0.75f, 0.8f)) }

/** A blend of a few colours. mode: ALONG (bass to treble), LOUD (mostly by how loud, a little along), STRIPES (hard
 *  bands of each colour along the spectrum, no blending). */
internal class VisGrad(val mode: Int, vararg stops: Long) {
    private val c = Array(stops.size) { Color(stops[it]) }
    fun at(t: Float, lv: Float): Color {
        if (mode == STRIPES) return c[(((t.coerceIn(0f, 1f) * 9.99f).toInt()) % c.size)]
        val x = (if (mode == LOUD) lv * 0.65f + t * 0.35f else t).coerceIn(0f, 1f) * (c.size - 1)
        val i = min(x.toInt(), c.size - 2)
        return lerp(c[i], c[i + 1], x - i)
    }
    companion object { const val ALONG = 0; const val LOUD = 1; const val STRIPES = 2 }
}

/** The thirty blends of 8.0 (Content8.kt), as the others are drawn. */
private val BLEND8_GRADS: Map<String, VisGrad> by lazy { BLENDS8.associate { it.key to VisGrad(it.mode, *it.stops.toLongArray()) } }

/** The blends added in 3.0 (Rainbow, Twilight, Fire, Ice and Pastel are worked out in VisPalette itself). */
private val VIS_GRADS: Map<String, VisGrad> = mapOf(
    "ocean" to VisGrad(VisGrad.LOUD, 0xFF0B3D91, 0xFF0096C7, 0xFF48CAE4, 0xFFCAF0F8),
    "sunset" to VisGrad(VisGrad.ALONG, 0xFF6A2C91, 0xFFF0547A, 0xFFFF9F43, 0xFFFFE066),
    "aurora" to VisGrad(VisGrad.ALONG, 0xFF2BFF88, 0xFF1FD1C1, 0xFF4F7BFF, 0xFF9B5CFF),
    "neonpop" to VisGrad(VisGrad.ALONG, 0xFFFF2FD6, 0xFFB45CFF, 0xFF19F0FF),
    "forest" to VisGrad(VisGrad.LOUD, 0xFF1B5E20, 0xFF43A047, 0xFF9CCC65, 0xFFE6EE9C),
    "magma" to VisGrad(VisGrad.LOUD, 0xFF3B0F70, 0xFFB63679, 0xFFFB8861, 0xFFFCFDBF),
    "candy" to VisGrad(VisGrad.STRIPES, 0xFFFF8FC8, 0xFF8FFFD6, 0xFFFFF38F, 0xFFC59BFF),
    "goldleaf" to VisGrad(VisGrad.LOUD, 0xFF7A4E00, 0xFFD4A017, 0xFFFFD45A, 0xFFFFF6D0),
    "synthwave" to VisGrad(VisGrad.ALONG, 0xFFFFC857, 0xFFFF2A6D, 0xFFB026FF, 0xFF05D9E8),
    "mint" to VisGrad(VisGrad.LOUD, 0xFF0F9D8A, 0xFF3EE0B0, 0xFFB5FFE4, 0xFFF0FFF9),
    "galaxy" to VisGrad(VisGrad.LOUD, 0xFF2B1B6B, 0xFF7C4DFF, 0xFFFF6EC7, 0xFFFFF0FA),
    "bloodmoon" to VisGrad(VisGrad.LOUD, 0xFF3A0008, 0xFFB3001B, 0xFFFF5A36, 0xFFFFE3D3),
    "acid" to VisGrad(VisGrad.ALONG, 0xFF9B00FF, 0xFF00C2FF, 0xFF39FF14, 0xFFEFFF00),
    "silver" to VisGrad(VisGrad.LOUD, 0xFF4B515C, 0xFF8E95A1, 0xFFC8CDD6, 0xFFFFFFFF),
    // 4.0.14: thirty more
    "stainedglass" to VisGrad(VisGrad.STRIPES, 0xFFE23D5A, 0xFFFFD23F, 0xFF2F8FFF, 0xFF37D67A),
    "patina" to VisGrad(VisGrad.LOUD, 0xFFC97B4A, 0xFF3FD0B0, 0xFF7FE3CF, 0xFFF2D0A9),
    "blueprint" to VisGrad(VisGrad.LOUD, 0xFF7FB2FF, 0xFFE8F1FF, 0xFFFFFFFF, 0xFFBFD9FF),
    "terrazzo" to VisGrad(VisGrad.STRIPES, 0xFF3D7A8A, 0xFFC8553D, 0xFFE2A53B, 0xFF8C6BB1),
    "artdeco" to VisGrad(VisGrad.ALONG, 0xFF1F8A7A, 0xFFE8C25A, 0xFFF5EBD0, 0xFFB8862B),
    "bauhaus" to VisGrad(VisGrad.STRIPES, 0xFF1F5FBF, 0xFFE63329, 0xFFF5C518, 0xFF1A1A1A),
    "jade" to VisGrad(VisGrad.LOUD, 0xFF3FBF8A, 0xFF9FE8B8, 0xFFD7F5E3, 0xFF1E8F6A),
    "coralreef" to VisGrad(VisGrad.ALONG, 0xFFFFC857, 0xFFFF7A6B, 0xFF2EC4B6, 0xFFFF4F79),
    "amber" to VisGrad(VisGrad.LOUD, 0xFFFF7A00, 0xFFFFB000, 0xFFFFE08A, 0xFFC85A00),
    "inkwash" to VisGrad(VisGrad.LOUD, 0xFF1D1D1D, 0xFFB3261E, 0xFF6B6B6B, 0xFFB3261E),
    "denim" to VisGrad(VisGrad.ALONG, 0xFF6FA8FF, 0xFFF2A93B, 0xFFFFFFFF, 0xFFF2A93B),
    "velvet" to VisGrad(VisGrad.LOUD, 0xFFC8102E, 0xFFF2C14E, 0xFFFFD98A, 0xFF8A1030),
    "glacier" to VisGrad(VisGrad.LOUD, 0xFF3FA9F5, 0xFF7FE7FF, 0xFFE6FBFF, 0xFF2B6CB0),
    "obsidian" to VisGrad(VisGrad.LOUD, 0xFF8A8A96, 0xFFFF5A3C, 0xFFFFB199, 0xFFB01E0A),
    "tropical" to VisGrad(VisGrad.STRIPES, 0xFFFF9F1C, 0xFFE8336D, 0xFF2EC4B6, 0xFF8AC926),
    "carnival" to VisGrad(VisGrad.STRIPES, 0xFFFF3B6B, 0xFFFFD400, 0xFF2ED1FF, 0xFF5BE36A),
    "origami" to VisGrad(VisGrad.ALONG, 0xFF2B6CB0, 0xFFE8590C, 0xFFF2B705, 0xFF26282B),
    "marble" to VisGrad(VisGrad.LOUD, 0xFF6C7078, 0xFF8A6D1D, 0xFFC9A44A, 0xFF222326),
    "moss" to VisGrad(VisGrad.LOUD, 0xFF7FA650, 0xFFB5D46A, 0xFFD9E4B8, 0xFF8A8F7C),
    "peacock" to VisGrad(VisGrad.ALONG, 0xFF1E6BFF, 0xFF2FE0C2, 0xFFB58CFF, 0xFFFFD166),
    "lighthouse" to VisGrad(VisGrad.LOUD, 0xFFFF6B5A, 0xFFFFE28A, 0xFFFFFFFF, 0xFF5FA8D3),
    "teahouse" to VisGrad(VisGrad.LOUD, 0xFFA3B86C, 0xFF5E7D2B, 0xFFC46A3C, 0xFF2B2A22),
    "crayon" to VisGrad(VisGrad.STRIPES, 0xFFF23B3B, 0xFF2F6FED, 0xFFF7C325, 0xFF27AE60),
    "lanternfest" to VisGrad(VisGrad.LOUD, 0xFFFF5C8A, 0xFFFF9F45, 0xFFFFD27A, 0xFFB26BFF),
    "cartridge" to VisGrad(VisGrad.STRIPES, 0xFFE94F64, 0xFF9D8CFF, 0xFF53D8A8, 0xFFF2C94C),
    "glowshroom" to VisGrad(VisGrad.ALONG, 0xFFB46BFF, 0xFF5CF2E0, 0xFF9CFF6B, 0xFFFF7AD9),
    "opal" to VisGrad(VisGrad.ALONG, 0xFF5CC8D6, 0xFF7A5CE0, 0xFFF08FC0, 0xFFF2C879),
    "foundry" to VisGrad(VisGrad.LOUD, 0xFFB0B6BD, 0xFFFF7A2F, 0xFFFFC08A, 0xFF8A4B1E),
    "plumwine" to VisGrad(VisGrad.LOUD, 0xFFB03A8C, 0xFFFF8FB8, 0xFFFFD1E3, 0xFF7A1F6A),
    "kitesky" to VisGrad(VisGrad.STRIPES, 0xFF2F80ED, 0xFFE8452C, 0xFFF2C94C, 0xFF27AE60))

/** A colour for a spot in the picture: t is where along the spectrum (0 the bass … 1 the treble), lv how loud. */
class VisPalette(val key: String, private val base: Color, private val shift: Float) {
    private val neon = Looks.NEON[key]?.second ?: PLAIN8_BY_KEY[key] ?: MyColours.plain(key)
    private val grad = VIS_GRADS[key] ?: BLEND8_GRADS[key] ?: NEON_LOOK_GRADS[key] ?: myGrad(key)
    /** One colour all over (the look's own or a plain one), not a blend. */
    val single = neon != null || (grad == null && key !in setOf("rainbow", "twilight", "fire", "ice", "pastel", "lookglow", "cover"))

    /** (as strong as Personalization › Vibrancy says) */
    fun at(t: Float, lv: Float): Color = vib.let { a -> if (a <= 0f) plain(t, lv) else Vibrancy.of(plain(t, lv), a) }
    // (read once for the palette, not once for every bar and dot of every frame: a palette is made afresh each frame)
    private val vib = Vibrancy.amount
    // (and so are the two ends of the ones that go from a deeper shade to a bright one)
    private val from = if (key == "cover") CoverColour.color ?: base else base
    private val deep = if (key == "cover" || key == "lookglow") lerp(from, Color.Black, 0.2f) else from
    private val bright = if (key == "cover" || key == "lookglow") lerp(from, Color.White, 0.5f) else from
    private fun plain(t: Float, lv: Float): Color = when (key) {
        "rainbow" -> { val f = ((t * 0.85f + shift) % 1f + 1f) % 1f; RAINBOW[(f * RAINBOW.size).toInt().coerceIn(0, RAINBOW.size - 1)] }
        "pastel" -> { val f = ((t * 0.85f + shift) % 1f + 1f) % 1f; PASTEL[(f * PASTEL.size).toInt().coerceIn(0, PASTEL.size - 1)] }
        "twilight" -> lerp(TW_A, TW_B, t.coerceIn(0f, 1f))
        // Glow on the look's colour: the look's accent, from a deeper shade of it to a bright one; and the album cover's
        // colour, whatever the look (the look's colour while there's no cover to take it from)
        "lookglow", "cover" -> lerp(deep, bright, (t * 0.7f + lv * 0.3f).coerceIn(0f, 1f))
        "fire" -> lerp(FIRE_LOW, FIRE_HIGH, (lv * 0.8f + (1f - t) * 0.2f).coerceIn(0f, 1f))
        "ice" -> lerp(ICE_LOW, ICE_HIGH, (lv * 0.7f + t * 0.3f).coerceIn(0f, 1f))
        else -> grad?.at(t, lv) ?: neon ?: base
    }
    val main: Color get() = at(0.5f, 0.6f)
    /** The same, in another colour (a Dual one's bottom style in its own). */
    fun withKey(k: String) = VisPalette(k, base, shift)
    /** A preview's colour (see [of]): a Dual one's bottom part takes it too, not the colour set for it. */
    var forced = false
    /** Left to right across the spectrum's colours. */
    fun brush(alpha: Float): Brush = Brush.horizontalGradient(List(7) { at(it / 6f, 0.6f).copy(alpha = alpha) })

    companion object {
        /** Glow on the look's colour: shades of the look's accent (it used to be a fixed blue-to-violet). */
        fun of(style: String, key: String, base: Color, phase: Float): VisPalette {
            // "!" in front: this colour, whatever is set for the style (Colours' previews show the colour looked at)
            if (key.startsWith("!")) { val k = key.drop(1)
                return VisPalette(if ((MyVis.style(style)?.base ?: style) == "glow" && k == "auto") "lookglow" else k, base, phase * 0.05f).also { it.forced = true } }
            // The colour you set for it (Settings › Colours) first; then a style you made keeps the colour it was made
            // with; one made from Glow keeps Glow's look on the look's colour
            val own = MyVis.style(style)
            val k = Vis.colorFor(style) ?: own?.color?.takeIf { it.isNotEmpty() } ?: key
            val from = own?.base ?: style
            return VisPalette(if (from == "glow" && k == "auto") "lookglow" else k, base, phase * 0.05f)
        }
    }
}
