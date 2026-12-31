package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.SimplisticRules

// Sample slides in a Wrapped style, for the previews and a preset's picture.

/** A Wrapped style's colours worked out for any look (not only the one in use), for a preset's picture: what WS gives
 *  for the style in use, for style with look's colours. */
private class WrapPal(val bg: Color, val fg: Color, val muted: Color, val accent: Color, val gradients: Boolean, val tintAlpha: Float,
                      val tint: Color, val glow: Color, val shadow: Shadow?, val heavy: Boolean, val scale: Float, val round: Boolean,
                      val bar: Float, val fx: Set<String>, val stars: Boolean, val simple: Boolean = false, val vivid: Boolean = false)

/** The look a sample slide is drawn in. live: the app as it is now, its effects, stars and the cover's colours too (Your
 *  look in Wrapped's Style menu came out as plain as Simplistic mode with the Simple look: 30 Dec 2026, the owner's). */
@Composable
private fun wrapLook(look: String, live: Boolean): SeenLook = seenLook(look, here = live)

/** fx: the effects a preset has, in place of the look's own (null: the look's). */
private fun wrapPal(style: String, c: Looks.LookColors, key: String = "", fx: Set<String>? = null): WrapPal {
    val fxHere = fx?.filter { LookFx.keyOf(it) != "stars" }?.toSet() ?: c.fx
    val starsHere = fx?.let { LookFx.has(it, "stars") } ?: c.stars
    val my = if (style.startsWith("mywrap-") || style.startsWith("wrap-")) MyWraps.style(style) else null
    if (my != null) return WrapPal(Color(my.bg), Color(my.fg), Color(my.muted), Color(my.accent), my.gradients, my.glow,
        Color(my.slides[0]), Color(my.slides[1 % my.slides.size]), if (my.neonText) Shadow(Color(my.accent).copy(alpha = 0.85f), blurRadius = 18f) else null,
        my.heavy, my.textScale, my.roundCovers, my.bar, my.fx, my.stars)
    // (the Simple look, not the mode: your effects and stars are over it, as WS has them)
    val simpleLook = style == "look" && key == Looks.SIMPLISTIC && !Simplistic.on
    if (style == SimplisticRules.STYLE || (style == "look" && Simplistic.on) || simpleLook) return WrapPal(SIMPLE_BG, Color(0xFFF5F5F7), if (simpleLook) c.muted else Color(0xFFC9CBD2), if (simpleLook) c.accent else Color.White,
        false, 0f, SIMPLE_TINT, SIMPLE_TINT, null, true, 1f, false, 5f,
        if (simpleLook) fxHere else emptySet(), simpleLook && starsHere, simple = true, vivid = simpleLook)
    val look = style == "look"
    val neon = if (look) null else Looks.NEON[style]?.second
    val black = !look && (style == "neon" || style == "mono" || neon != null)
    val darker = lerp(c.bg, Color.Black, if (c.bg.luminance() > 0.5f) 0.07f else 0.45f)
    val bg = if (look) c.bg else if (style == "paper") Color(0xFFF2EBDD) else if (black) Color.Black else darker
    val fg = when { look -> c.fg; style == "paper" -> Color(0xFF1F1A14); style == "mono" -> Color.White; black -> Color(0xFFF5F2F2); else -> c.fg }
    val muted = when { look -> c.muted; style == "paper" -> Color(0xFF6D6354); style == "mono" -> Color(0xFFB0B0B0)
        neon != null -> lerp(Color(0xFF9A9A9A), neon, 0.3f); else -> c.muted }
    val accent = if (look) c.accent else when (style) { "paper" -> Color(0xFFC2410C); "mono" -> Color.White; "minimal" -> c.fg
        "neon" -> CYAN; else -> neon ?: c.accent }
    val shadow = if ((look && c.glow) || (!look && (style == "neon" || neon != null))) Shadow(accent.copy(alpha = 0.85f), blurRadius = 18f) else null
    val gradients = look || style !in setOf("minimal", "paper", "mono")
    val tintAlpha = if (look) 0.35f else if (neon != null) 0.20f else if (style == "neon") 0.30f else 0.5f
    val tint = if (look) c.accent else neon ?: if (style == "neon") NEON_SLIDE[0] else c.accent
    val glow = if (look) c.accent else neon ?: if (style == "neon") NEON_GLOW[0] else MAGENTA
    return WrapPal(bg, fg, muted, accent, gradients, tintAlpha, tint, glow, shadow, true, 1f, false, 5f,
        if (look) fxHere else emptySet(), look && starsHere)
}

/** What the sample slides are drawn with: the style's colours, the sample covers' colour, and its type (its sizes, and
 *  heavy or light letters). */
private class WrapSample(val p: WrapPal, val thumb: Color) {
    fun k(v: Float) = (v * p.scale).sp
    fun wt(heavy: FontWeight, light: FontWeight) = if (p.heavy) heavy else light
}

/** A sample slide's frame: its background and glow, the simple look's, the stars and the effects, and content on them. */
@Composable
private fun WrapSampleFrame(style: String, look: String, modifier: Modifier, fx: Set<String>?, live: Boolean,
                            glow: Modifier.(p: WrapPal, w: Float, h: Float, g: Float) -> Modifier, content: @Composable WrapSample.() -> Unit) {
    val seen = wrapLook(look, live); val p = wrapPal(style, seen.c, look, fx)
    val follow = if (style == "look") seen.follow else p.accent   // (the effects set to the look's colour)
    val thumb = if (style == "look" && seen.cover && !Simplistic.on) seen.follow else p.accent   // (the sample covers: in the playing one's colour, not white)
    BoxWithConstraints(modifier.clip(RoundedCornerShape(18.dp)).background(p.bg)) {
        Box(Modifier.fillMaxSize().glow(p, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), if (p.gradients) 1f else 0f)) {
            if (p.simple) SimplisticBackdrop(picture = true, vivid = p.vivid)
            if (p.stars) Stars()
            if (p.fx.isNotEmpty()) LookEffects(p.fx, accent = p.accent, fg = p.fg, bg = p.bg, look = follow)
            WrapSample(p, thumb).content()
        }
    }
}

/** A preset's Wrapped: one slide (your top songs) in its Wrapped style and look, as a picture to swipe to. */
@Composable
fun WrapPresetSlide(style: String, look: String, modifier: Modifier, fx: Set<String>? = null, live: Boolean = false) =
    WrapSampleFrame(style, look, modifier, fx, live, { p, w, h, g -> slideGlow(w, h, p.tint, p.glow, p.bg, p.tintAlpha, g) }) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
            Text("YOUR TOP SONGS", style = T.body.copy(color = p.fg.copy(alpha = 0.72f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.SemiBold),
                letterSpacing = 2.sp, fontSize = k(10f)))
            Text("Your year in music", style = T.body.copy(color = p.fg, fontSize = k(21f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), lineHeight = k(25f)))
            Text("12,480 minutes", style = T.body.copy(color = p.fg, fontSize = k(27f), fontWeight = wt(FontWeight.Black, FontWeight.Light),
                lineHeight = k(31f), shadow = p.shadow))
            listOf(Triple("A song you love", "Its artist", 1f), Triple("Another one", "Someone else", 0.7f), Triple("And a third", "A band", 0.43f))
                .forEachIndexed { i, (song, who, part) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}", style = T.body.copy(color = p.accent, fontWeight = wt(FontWeight.Black, FontWeight.Medium), fontSize = k(14f), shadow = p.shadow))
                        Box(Modifier.size(30.dp).clip(if (p.round) CircleShape else RoundedCornerShape(6.dp))
                            .background(Brush.linearGradient(listOf(thumb, p.tint.copy(alpha = 0.6f), p.bg))))
                        Column(Modifier.weight(1f)) {
                            Text(song, style = T.body.copy(color = p.fg, fontWeight = wt(FontWeight.Bold, FontWeight.Normal), fontSize = k(12f)), maxLines = 1)
                            Text(who, style = T.body.copy(color = p.muted, fontSize = k(10f)), maxLines = 1)
                            Box(Modifier.padding(top = 3.dp).fillMaxWidth(part).height((p.bar * 0.8f).dp).clip(RoundedCornerShape(3.dp)).background(p.accent))
                        }
                    }
                }
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("214" to "artists", "38" to "day streak").forEach { (n, what) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(p.fg.copy(alpha = 0.07f)).padding(8.dp)) {
                        Text(n, style = T.body.copy(color = p.fg, fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), fontSize = k(16f), shadow = p.shadow))
                        Text(what, style = T.body.copy(color = p.muted, fontSize = k(10f)))
                    }
                }
            }
        }
    }

/** Two more sample slides in a Wrapped style, for the previews in Personalization: your top artist (a big round
 *  cover, the plays, the hours you listen at), or your year in numbers (minutes, songs, a mood, the months as bars). */
@Composable
fun WrapPresetSlide2(style: String, look: String, modifier: Modifier, artist: Boolean, fx: Set<String>? = null, live: Boolean = false) =
    WrapSampleFrame(style, look, modifier, fx, live, { p, w, h, g ->
        background(Brush.linearGradient(0f to p.glow.copy(alpha = p.tintAlpha * g), 0.62f to p.bg.copy(alpha = 0f), start = Offset(w * 0.6f, 0f), end = Offset(w * 0.2f, h)))
            .background(Brush.radialGradient(listOf(p.tint.copy(alpha = 0.28f * g), Color.Transparent), center = Offset(w * 0.1f, h * 0.12f), radius = maxOf(w, h) * 0.4f))
    }) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = if (artist) Alignment.CenterHorizontally else Alignment.Start) {
            Text(if (artist) "YOUR TOP ARTIST" else "YOUR YEAR", style = T.body.copy(color = p.fg.copy(alpha = 0.72f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.SemiBold),
                letterSpacing = 2.sp, fontSize = k(10f)))
            if (artist) {
                Box(Modifier.size(96.dp).clip(if (p.round) CircleShape else RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(thumb, p.tint.copy(alpha = 0.6f), p.bg))))
                Text("An artist", style = T.body.copy(color = p.fg, fontSize = k(24f), fontWeight = wt(FontWeight.Black, FontWeight.Light), shadow = p.shadow))
                Text("1,204 plays · 61 hours", style = T.body.copy(color = p.muted, fontSize = k(11f)))
                // the hours of the day you listen at, as bars
                Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(46.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf(0.2f, 0.12f, 0.08f, 0.3f, 0.55f, 0.4f, 0.62f, 0.8f, 1f, 0.72f, 0.5f, 0.34f).forEach { v ->
                        Box(Modifier.weight(1f).fillMaxHeight(v).clip(RoundedCornerShape((p.bar * 0.4f).dp)).background(p.accent.copy(alpha = 0.45f + 0.55f * v))) }
                }
                Text("You listen most in the evening", style = T.body.copy(color = p.fg.copy(alpha = 0.85f), fontSize = k(10.5f)))
            } else {
                Text("12,480", style = T.body.copy(color = p.fg, fontSize = k(40f), fontWeight = wt(FontWeight.Black, FontWeight.Light), lineHeight = k(44f), shadow = p.shadow))
                Text("minutes of music", style = T.body.copy(color = p.fg.copy(alpha = 0.85f), fontSize = k(13f)))
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("2,317" to "songs", "214" to "artists", "Chill" to "top mood").forEach { (n, what) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(p.fg.copy(alpha = 0.07f)).padding(8.dp)) {
                            Text(n, style = T.body.copy(color = p.accent, fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), fontSize = k(14f), shadow = p.shadow), maxLines = 1)
                            Text(what, style = T.body.copy(color = p.muted, fontSize = k(9.5f)), maxLines = 1)
                        }
                    }
                }
                Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(54.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0.5f, 0.42f, 0.6f, 0.7f, 0.55f, 0.9f, 1f, 0.8f, 0.66f, 0.74f, 0.58f, 0.85f).forEachIndexed { i, v ->
                        Box(Modifier.weight(1f).fillMaxHeight(v).clip(RoundedCornerShape((p.bar * 0.4f).dp)).background(if (i == 6) p.accent else p.tint.copy(alpha = 0.55f))) }
                }
                Text("July was your biggest month", style = T.body.copy(color = p.muted, fontSize = k(10f)))
            }
        }
    }
