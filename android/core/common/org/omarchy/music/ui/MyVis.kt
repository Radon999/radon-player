@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import org.omarchy.music.Music
import org.omarchy.music.Prefs

// Visualizer styles and colours you made.

// ───────────────────────────── Visualizers you made ─────────────────────────────

/** A style you made: one of the built-in styles (base) drawn your way. mirror: its left half mirrored onto the right;
 *  flip: upside down; reflect: a faint reflection under it; spin: turns (0 none … 1 fast); amp: how strongly it moves
 *  (0.5 calm … 2 wild); echo: a soft glow around it; color: a colour of its own ("" the one picked in the Visualizer). */
data class MyVisStyle(val key: String, val name: String, val base: String, val mirror: Boolean = false, val flip: Boolean = false,
                      val reflect: Boolean = false, val spin: Float = 0f, val amp: Float = 1f, val echo: Boolean = false, val color: String = "",
                      val full: Boolean = false, val dual: Boolean = false, val base2: String = "bars",
                      // Dual: the bottom one's own shape and colour ("" = the same colour as the middle one)
                      val mirror2: Boolean = false, val flip2: Boolean = false, val reflect2: Boolean = false, val spin2: Float = 0f,
                      val amp2: Float = 1f, val echo2: Boolean = false, val color2: String = "") {
    fun encode() = listOf(key, name.replace('|', '/'), base, mirror, flip, reflect, spin, amp, echo, color, full, dual, base2,
        mirror2, flip2, reflect2, spin2, amp2, echo2, color2).joinToString("|")
    /** A Dual one's bottom style on its own, shaped its own way. */
    fun bottom(): MyVisStyle = copy(dual = false, full = false, base = base2.takeIf { !it.startsWith("myvis-") && it !in Vis.BUILT_CENTRED } ?: "bars",
        mirror = mirror2, flip = flip2, reflect = reflect2, spin = spin2, amp = amp2, echo = echo2, color = color2)
}

/** A colour blend you made: 2 to 5 colours (0xAARRGGBB), how they spread (ALONG bass to treble, LOUD by loudness, STRIPES
 *  hard bands), and glow: the loud parts go white-hot, like the neon colours. */
data class MyVisColor(val key: String, val name: String, val stops: List<Long>, val mode: Int = 0, val glow: Boolean = false) {
    fun encode() = listOf(key, name.replace('|', '/'), mode, glow, stops.joinToString(",") { it.toString(16) }).joinToString("|")
}

/** The visualizers you made, kept with the app's settings (so backups and Sync carry them). */
object MyVis {
    const val STYLES = "my_vis_styles"
    const val COLORS = "my_vis_colors"
    const val SPREAD_ALONG = 0; const val SPREAD_LOUD = 1; const val SPREAD_STRIPES = 2
    /** Which part of a Dual one to draw next: ALL (the middle one, the bottom one in the lower part), MIDDLE or BOTTOM. */
    const val PART_ALL = 0; const val PART_MIDDLE = 1; const val PART_BOTTOM = 2
    var part: Int by PerThread(PART_ALL)
    /** Draws a Dual one's part p (Now playing: the middle over the cover, the bottom along the bottom). */
    inline fun <T> drawingPart(p: Int, block: () -> T): T { val was = part; part = p; try { return block() } finally { part = was } }

    private var stylesFrom = "\u0000"; private var stylesCache: List<MyVisStyle> = emptyList()
    private var colorsFrom = "\u0000"; private var colorsCache: List<MyVisColor> = emptyList()

    fun styles(): List<MyVisStyle> {
        val text = Prefs.text(STYLES)
        if (text != stylesFrom) {
            stylesCache = text.lines().mapNotNull { l -> runCatching { val p = l.split("|")
                MyVisStyle(p[0], p[1], p[2], p[3].toBoolean(), p[4].toBoolean(), p[5].toBoolean(), p[6].toFloat(), p[7].toFloat(),
                    p[8].toBoolean(), p.getOrElse(9) { "" }, p.getOrElse(10) { "false" }.toBoolean(),
                    p.getOrElse(11) { "false" }.toBoolean(), p.getOrElse(12) { "bars" },
                    // Before the bottom one had its own shape it took the middle one's (without the spin)
                    p.getOrElse(13) { p[3] }.toBoolean(), p.getOrElse(14) { p[4] }.toBoolean(), p.getOrElse(15) { p[5] }.toBoolean(),
                    p.getOrElse(16) { "0" }.toFloat(), p.getOrElse(17) { p[7] }.toFloat(), p.getOrElse(18) { p[8] }.toBoolean(),
                    p.getOrElse(19) { "" }) }.getOrNull() }
            stylesFrom = text
        }
        return stylesCache
    }
    fun colors(): List<MyVisColor> {
        val text = Prefs.text(COLORS)
        if (text != colorsFrom) {
            colorsCache = text.lines().mapNotNull { l -> runCatching { val p = l.split("|")
                MyVisColor(p[0], p[1], p[4].split(",").filter { it.isNotBlank() }.map { it.toLong(16) }, p[2].toInt(), p[3].toBoolean())
                    .takeIf { it.stops.size >= 2 } }.getOrNull() }
            colorsFrom = text
        }
        return colorsCache
    }
    fun style(key: String): MyVisStyle? = when {
        key == "myvis-preview" -> PreviewVis.style   // the maker's, not saved yet
        key.startsWith("myvis-") -> styles().firstOrNull { it.key == key }
        else -> null
    }
    fun color(key: String): MyVisColor? = when {
        key == "mycol-preview" -> PreviewVis.color
        key.startsWith("mycol-") -> colors().firstOrNull { it.key == key }
        else -> null
    }

    fun saveStyle(v: MyVisStyle): MyVisStyle {
        val keyed = if (v.key.startsWith("myvis-")) v else v.copy(key = "myvis-" + System.currentTimeMillis().toString(36))
        Prefs.setText(STYLES, (styles().filter { it.key != keyed.key } + keyed).joinToString("\n") { it.encode() })
        return keyed
    }
    fun deleteStyle(key: String) {
        MadeSync.forget(key)
        Prefs.setText(STYLES, styles().filter { it.key != key }.joinToString("\n") { it.encode() })
        if (Music.visPreset == key) Music.chooseVisPreset("bars")
        if (Prefs.text(Vis.NOW) == key) Prefs.setText(Vis.NOW, "slim")
    }
    fun saveColor(c: MyVisColor): MyVisColor {
        val keyed = if (c.key.startsWith("mycol-")) c else c.copy(key = "mycol-" + System.currentTimeMillis().toString(36))
        Prefs.setText(COLORS, (colors().filter { it.key != keyed.key } + keyed).joinToString("\n") { it.encode() })
        return keyed
    }
    fun deleteColor(key: String) {
        MadeSync.forget(key)
        Prefs.setText(COLORS, colors().filter { it.key != key }.joinToString("\n") { it.encode() })
        if (Prefs.text(Vis.COLOR) == key) Prefs.setText(Vis.COLOR, "auto")
    }
}

/** A blend you made, as the built-in blends are drawn (glow: a white-hot top on the loud parts). */
internal fun myGrad(key: String): VisGrad? = MyVis.color(key)?.let { c ->
    val stops = if (c.glow) c.stops + (lerp(Color(c.stops.last()), Color.White, 0.6f).toArgb().toLong() and 0xFFFFFFFFL) else c.stops
    VisGrad(if (c.glow) VisGrad.LOUD else c.mode, *stops.toLongArray())
}
