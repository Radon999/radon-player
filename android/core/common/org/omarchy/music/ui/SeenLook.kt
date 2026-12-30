package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import org.omarchy.music.Music
import org.omarchy.music.Remote

/** (30 Dec 2026, the owner's: "When previewing simplistic mode, it tends to not really show you the color of what the
 *  current song is") How a look looks in the app right now, with the song that's playing: what every preview is drawn
 *  from. The looks in the cover's colours (Simple, Now playing) were shown in a made-up cover's, whatever was playing.
 *  vis: what Now playing's visualizers are drawn in; follow: the effects set to the look's colour; words: the song's
 *  name and buttons; glass: the blurred cover is its background; cover: it takes the cover's colours. */
class SeenLook(val c: Looks.LookColors, val vis: Color, val follow: Color, val words: Color, val glass: Boolean, val cover: Boolean)

/** The cover's bright shade while there is no cover to take it from, as Now playing has it. */
internal val NO_COVER_BARS = Color(0xFFDADAE0)

/** What Now playing's visualizers are drawn in, in the look in use. */
internal val VIS_NOW: Color get() = if (Music.lookNow == Looks.NOW_PLAYING) (Music.coverRgb?.let { coverBars(it) } ?: NO_COVER_BARS) else VIS_LOOK

private fun playing() = if (Remote.active) Remote.status.track else Music.current()

/** here: the app exactly as it is now, whatever [key] is (Simplistic mode is over every look). */
@Composable
fun seenLook(key: String, here: Boolean = false): SeenLook {
    if (here || (key == Music.look && !Simplistic.on)) {
        val cover = Music.lookNow == Looks.NOW_PLAYING
        return SeenLook(Looks.LookColors(C.bg, if (C.glass) C.card else C.light, C.fg, C.muted, C.accent, C.gradient, C.stars, C.glow, C.fx),
            VIS_NOW, LookFx.lookColour(), if (cover) Color.White else LOOK_ACCENT, C.glass, cover)
    }
    val rgb = if (playing() == null) null else CoverColour.rgb ?: Music.coverRgb
    val strong = Vibrancy.amount
    return remember(key, rgb, strong, if (key.startsWith("mylook-")) Looks.colors(key) else null) { SeenLooks.of(key, rgb, strong) }
}

object SeenLooks {
    /** The two colours beside a look's name in the menu: Simple's and Now playing's from the playing song's cover. */
    fun swatch(key: String): Pair<Color, Color> {
        val rgb = CoverColour.rgb.takeIf { key == Looks.SIMPLISTIC || key == Looks.NOW_PLAYING } ?: return Looks.swatch(key)
        return (Looks.coverColors(rgb).grad?.firstOrNull() ?: Looks.coverColors(rgb).bg) to coverBars(rgb)
    }

    /** A look that isn't the one in use, as it would be with this cover's main colour (null: nothing playing, so a sample). */
    fun of(key: String, rgb: Int?, strong: Float): SeenLook {
        val cover = key == Looks.SIMPLISTIC || key == Looks.NOW_PLAYING
        val glass = key == Looks.SIMPLISTIC && rgb != null
        val plain = if (rgb == null || !cover) Looks.colors(key) else if (glass) Looks.glassColors(rgb) else Looks.coverColors(rgb)
        fun v(c: Color) = Vibrancy.of(c, strong)
        val c = if (strong <= 0f) plain else Looks.LookColors(v(plain.bg), if (glass) plain.card else v(plain.card), plain.fg, plain.muted, v(plain.accent),
            plain.grad?.map { v(it) }, plain.stars, plain.glow, plain.fx)
        val backs = listOf(c.bg) + (c.grad ?: emptyList())
        val bars = if (cover) (rgb?.let { coverBars(it) } ?: readableOn(c.accent, backs, 3.2f)) else null
        return SeenLook(c, bars ?: readableOn(c.accent, backs, 3.2f), if (cover && rgb != null) v(coverBars(rgb)) else c.accent,
            if (cover) Color.White else readableOn(c.accent, backs, 3.2f), glass, cover)
    }
}

/** That look's background, as the app's window draws it. */
@Composable
internal fun SeenBack(s: SeenLook, now: Boolean = false) {
    if (s.glass) SimplisticBackdrop(picture = true, vivid = true)
    else Box(Modifier.fillMaxSize().background(s.c.grad?.takeIf { it.size > 1 }?.let { Brush.linearGradient(it) } ?: Brush.linearGradient(listOf(s.c.bg, s.c.bg))))
    if (now && CoverScene.glassNow) CoverGlassBackdrop()
}

/** A preview's cover: the playing song's own in a look that takes its colours, else a sample in the look's. */
@Composable
internal fun SeenCover(s: SeenLook, modifier: Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(s.c.accent, s.c.card, s.c.accent.copy(alpha = 0.5f))))) {
        val t = playing()
        if (s.cover && t != null) SongCover(t, Modifier.fillMaxSize())
    }
}
