package org.omarchy.music.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import org.omarchy.music.CoverColourRules
import org.omarchy.music.CoverSceneRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.SceneBookRules
import org.omarchy.music.Spectrum
import org.omarchy.music.Track

/** Lyrics card › The bottom visualizer (the owner's, 30 Dec 2026): the visualizer along the bottom, drawn on the card as
 *  Now playing draws it: its style, colour, strength and size. On Your look it is yours; on a preset's or a scene's card
 *  it is that preset's or scene's, in the colour it has there; on a card style with no visualizer of its own, yours. It is
 *  drawn over the card's panel and under its words, and fainter where the words are ([SEE_THROUGH]). */
class CardVis private constructor(private val style: String, private val part: Int, private val key: String, private val base: Color, private val strength: Float,
                                  /** the cover's colour, when this isn't the song playing (the "cover" colour goes by that one) */
                                  private val cover: Color?) {
    private fun palette(phase: Float): VisPalette = VisPalette.of(if (style == "slim") "bars" else style, key, base, phase).let { p ->
        if (p.key == "cover" && cover != null) VisPalette("lookglow", cover, phase * 0.05f) else p }

    /** On a card (the scope is the whole card, at a phone's density): top and bottom are where its words are. */
    fun draw(d: DrawScope, s: VisState, top: Float, bottom: Float) = d.run {
        val h = nowSize() * npVisSize()
        val tall = (MyVis.style(style)?.let { if (it.dual) it.base2 else it.base } ?: style) in RAIN_STYLES
        val high = size.height * (if (tall) 1f else if (style == "slim") (0.28f * h).coerceAtMost(1f) else (0.32f * h).coerceAtMost(1f))
        val from = size.height - high
        val canvas = drawContext.canvas
        val whole = if (style == "slim") 1f else strength
        canvas.saveLayer(Rect(0f, from, size.width, size.height), Paint().apply { alpha = whole })
        translate(top = from) { clipRect(0f, 0f, size.width, high) { withSize(size.width, high) {
            if (style == "slim") drawSlim(s.levels, base, strength / 0.5f)
            else MyVis.drawingPart(part) { drawVis(style, s, palette(s.phase), Color.White, backdrop = true) }
        } } }
        // See-through where it covers the words, as strong as on Now playing where it doesn't
        if (bottom > from) {
            val edge = 70f
            fun at(y: Float) = ((y - from) / high).coerceIn(0f, 1f)
            val thin = Color.Black.copy(alpha = SEE_THROUGH)
            drawRect(Brush.verticalGradient(0f to (if (top - edge > from) Color.Black else thin), at(top - edge) to (if (top - edge > from) Color.Black else thin), at(top) to thin,
                at(bottom) to thin, at(bottom + edge) to (if (bottom + edge < size.height) Color.Black else thin), 1f to (if (bottom + edge < size.height) Color.Black else thin),
                startY = from, endY = size.height), Offset(0f, from), Size(size.width, high), blendMode = BlendMode.DstIn)
        }
        canvas.restore()
    }

    companion object {
        /** How much of it is left where it covers the words. */
        const val SEE_THROUGH = 0.55f
        private const val NO_OWN = "auto"

        /** The one for a card in this style (null: that look has none along the bottom). */
        fun of(t: Track, art: ImageBitmap?, asked: MyCard?, nowStyle: Boolean): CardVis? = runCatching {
            val rgb = LyricsCards.coverRgbOf(t, art)
            val coverCol = if (Music.current()?.id == t.id && CoverColour.rgb != null) null else rgb?.let { Color(CoverColourRules.shown(it)) }
            val key = asked?.key.orEmpty()
            when {
                key.startsWith(LyricsCards.FROM_SCENE) -> {
                    val (s, slot) = SceneBookRules.sceneOf(key.removePrefix(LyricsCards.FROM_SCENE), SceneBook.mine()) ?: return@runCatching null
                    val below = s.below ?: return@runCatching null
                    // (as its preview draws it: the scene's colour, light enough to show)
                    val (hue, sat, light) = CoverSceneRules.hsl(SceneBook.slotRgb(slot))
                    val bright = Color(0xFF000000L or CoverSceneRules.rgb(hue, sat, light.coerceIn(0.58f, 0.8f)).toLong())
                    CardVis(below, MyVis.PART_BOTTOM.takeIf { Vis.dual(below) } ?: MyVis.PART_ALL, s.visColor.ifEmpty { "!$NO_OWN" }, bright, Vis.nowStrength(), coverCol)
                }
                key.startsWith(LyricsCards.FROM_PRESET) -> {
                    val p = MyPresets.of(key.removePrefix(LyricsCards.FROM_PRESET)) ?: return@runCatching null
                    val (style, part) = pick(p.npVis, p.dual, p.npBottom) ?: return@runCatching null
                    val own = when { style != p.npVis -> p.more?.bottom; part == MyVis.PART_BOTTOM -> p.more?.part; else -> p.more?.one }
                    val colour = when {
                        own == null -> p.visColor.ifEmpty { if (p.mine) NO_OWN else Vis.color() }
                        own.isNotEmpty() -> "!$own"
                        else -> "!" + (MyVis.style(style)?.color?.takeIf { it.isNotEmpty() } ?: p.visColor.ifEmpty { NO_OWN })
                    }
                    val look = Looks.colors(p.look)
                    val base = if (p.look == Looks.NOW_PLAYING || p.look == Looks.SIMPLISTIC) coverBars(rgb ?: look.accent.rgb())
                        else readableOn(look.accent, listOf(look.bg) + (look.grad ?: emptyList()), 3.2f)
                    CardVis(style, part, colour, base, (p.more?.strength?.div(100f) ?: Vis.nowStrength()).coerceIn(0.1f, 1f), coverCol)
                }
                else -> {
                    val (style, part) = pick(Vis.nowStyle(), Vis.nowDual(), Vis.nowBottom()) ?: return@runCatching null
                    val base = when {
                        rgb != null && (Music.lookNow == Looks.NOW_PLAYING && asked == null || nowStyle || key == LyricsCards.SIMPLE) -> coverBars(rgb)
                        asked != null && key != LyricsCards.SIMPLE -> Color(0xFF000000L or (asked.title and 0xFFFFFF))
                        else -> VIS_LOOK
                    }
                    CardVis(style, part, Vis.color(), base, Vis.nowStrength(), coverCol)
                }
            }
        }.getOrNull()

        /** Of a look's visualizers, the one that stands along the bottom: (its style, the part of it to draw). */
        private fun pick(now: String, dual: Boolean, bottom: String): Pair<String, Int>? = when {
            Vis.dual(now) -> now to MyVis.PART_BOTTOM
            Vis.isBottomStyle(now) -> now to MyVis.PART_ALL
            dual && Vis.isBottomStyle(bottom) -> bottom to MyVis.PART_ALL
            else -> null
        }
        private fun Color.rgb() = ((red * 255).toInt() shl 16) or ((green * 255).toInt() shl 8) or (blue * 255).toInt()

        /** Whether a card in this style would have one. */
        fun has(t: Track, asked: MyCard?, nowStyle: Boolean): Boolean = of(t, null, asked, nowStyle) != null
        /** Everything it is drawn from: another one, and a card is made again. */
        fun stamp(): String = listOf(Vis.nowStyle(), Vis.nowDual(), Vis.nowBottom(), Vis.color(), Prefs.text(Vis.COLOR_FOR), Vis.nowStrength(), nowSize(), npVisSize(), VIS_LOOK.hashCode()).joinToString("|")

        /** As it stands on a still card: in the middle of a steady beat, just after a kick (the same each time). */
        fun still(): VisState = VisState().also { s ->
            val target = FloatArray(Spectrum.BANDS)
            for (i in 1..155) { sampleLevels(i / 60f, target); s.step(target, false, 1f / 60f) }
        }

        /** What it does through a video: at each picture, moved on by the song's sound there (null: it couldn't be heard, so a
         *  steady beat). The pictures come in order; asked for an earlier one again, it starts over. */
        fun moving(levels: List<FloatArray>?, fps: Int): (Int) -> VisState {
            var s = VisState(); var at = -1
            // (its easing is made for 60 a second: as many steps for each picture as make that up)
            val steps = kotlin.math.round(60f / fps).toInt().coerceAtLeast(1)
            val beat = FloatArray(Spectrum.BANDS)
            fun target(i: Int): FloatArray = levels?.getOrNull(i) ?: levels?.lastOrNull() ?: beat.also { sampleLevels(i.toFloat() / fps, it) }
            return { i ->
                if (i < at || at < 0) { s = VisState(); at = -1; repeat(12) { s.step(target(0), false, 1f / 60f) } }
                while (at < i) { at++; repeat(steps) { s.step(target(at), false, 1f / fps / steps) } }
                s
            }
        }
    }
}
