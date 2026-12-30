package org.omarchy.music.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** 5.3.15: thirty-seven more effects, made for the second five scenes of every colour in Scenes from the cover (and free
 *  to use with any look, as every effect is). Places and living things: a horizon, an eclipse, jellyfish, koi, bamboo,
 *  balloons, candles. They are drawn in the look's colour (in a scene: the cover's), so each goes with any cover; and
 *  they keep to the edges, the top and the bottom, so the middle is left to the cover and the visualizer round it.
 *  Drawn by [drawFx4]. */
internal val SCENE_FX: List<LookFx.Fx> = listOf(
    LookFx.Fx("horizon", "Glowing horizon", "A line of light low on the screen, glowing above and mirrored below", true),
    LookFx.Fx("eclipse", "Eclipse", "A dark disc in a top corner, a ring of light blazing round it", true),
    LookFx.Fx("milkyway", "Milky Way", "A band of countless small stars slanting across the sky", true),
    LookFx.Fx("jellyfish", "Jellyfish", "Jellyfish drifting slowly upwards, their tentacles trailing", true),
    LookFx.Fx("koi", "Koi", "Koi swimming slow circles near the edges", true),
    LookFx.Fx("bamboo", "Bamboo", "Bamboo stalks and leaves down both sides"),
    LookFx.Fx("branches", "Blossom branches", "Branches in blossom reaching in from the top corners"),
    LookFx.Fx("dust", "Dust in the light", "Motes of dust floating slowly through the light", true),
    LookFx.Fx("balloons", "Hot-air balloons", "Balloons rising slowly, far away", true),
    LookFx.Fx("crystals", "Crystals", "Clusters of crystal growing from the bottom corners"),
    LookFx.Fx("vines", "Hanging vines", "Vines with leaves hanging from the top, swaying a little", true),
    LookFx.Fx("wetglass", "Rain on glass", "Drops beading on a window, a few running down", true),
    LookFx.Fx("candles", "Candles", "A row of candles along the bottom, their flames flickering", true),
    LookFx.Fx("wheat", "Wheat field", "Ears of wheat along the bottom, swaying in the wind", true),
    LookFx.Fx("arches", "Arches", "Tall pointed arches, as in a cathedral"),
    LookFx.Fx("pyramids", "Pyramids", "Pyramids on the horizon, one side lit"),
    LookFx.Fx("icebergs", "Icebergs", "Icebergs along the bottom, mirrored in the water"),
    LookFx.Fx("palms", "Palm trees", "Palm trees leaning in from the bottom corners", true),
    LookFx.Fx("birds", "Birds", "A flock of birds crossing high up", true),
    LookFx.Fx("butterflies", "Butterflies", "Butterflies wandering about", true),
    LookFx.Fx("dandelion", "Dandelion seeds", "Dandelion seeds carried off on the wind", true),
    LookFx.Fx("gears", "Gears", "Big gears turning slowly in the corners", true),
    LookFx.Fx("filmstrip", "Film strip", "Film running down both edges, sprocket holes and all", true),
    LookFx.Fx("footlights", "Footlights", "A row of stage lights along the bottom, shining up", true),
    LookFx.Fx("marquee", "Marquee lights", "Bulbs all round the edge, chasing each other", true),
    LookFx.Fx("ribbons", "Silk ribbons", "Long ribbons of silk rippling across", true),
    LookFx.Fx("frost", "Frost", "Frost growing in from the corners, like ferns on a window"),
    LookFx.Fx("snowflakes", "Snowflakes", "Big six-armed snowflakes turning as they fall", true),
    LookFx.Fx("lilypads", "Lily pads", "Lily pads on still water, rings spreading between them", true),
    LookFx.Fx("cacti", "Cacti", "Tall cacti on the skyline"),
    LookFx.Fx("web", "Cobweb", "A cobweb in a top corner, hung with dew"),
    LookFx.Fx("glitter", "Glitter", "A fine glitter flickering all over", true),
    LookFx.Fx("lightleak", "Light leak", "Warm light leaking in from the edges, as on old film", true),
    LookFx.Fx("neonrain", "Neon rain", "Long streaks of coloured light falling", true),
)

private fun a01(x: Float) = x.coerceIn(0f, 1f)

/** Draws k if it is one of [SCENE_FX] (true), else nothing (false). accent: the look's, or the effect's own colour. */
/** The effects drawn here: any other is passed by at once, before anything is worked out for it (6.0). */
private val FX4_KEYS: Set<String> = SCENE_FX.map { it.key }.toHashSet()

internal fun DrawScope.drawFx4(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String> = emptySet()): Boolean {
    if (k !in FX4_KEYS) return false
    // (9.2.2) In parts: as one it was longer than the phone (or the PC) will ever compile, so every picture was worked out the slow way
    when (k) {
        "horizon", "eclipse", "milkyway", "jellyfish", "koi", "bamboo", "branches", "cracks", "dust" -> drawFx4Part1(k, t, s, accent, fg, bg, tint, together)
        "balloons", "crystals", "vines", "wetglass", "candles", "wheat", "arches", "pyramids" -> drawFx4Part2(k, t, s, accent, fg, bg, tint, together)
        "icebergs", "palms", "birds", "butterflies", "dandelion", "gears", "filmstrip", "footlights", "marquee",
            "ribbons" -> drawFx4Part3(k, t, s, accent, fg, bg, tint, together)
        "frost", "snowflakes", "zen", "lilypads", "cacti", "web", "glitter", "lightleak", "neonrain" -> drawFx4Part4(k, t, s, accent, fg, bg, tint, together)
        else -> return false
    }
    return true
}

private fun DrawScope.drawFx4Part1(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val light = lerp(accent, Color.White, 0.55f)
    val dark = lerp(bg, Color.Black, 0.55f)
    val small = minOf(W, H)
    when (k) {
        "horizon" -> { val hz = H * 0.74f; val pulse = 0.85f + 0.15f * sin(t * 0.5f)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = a01(0.30f * pulse))), hz - H * 0.22f, hz), Offset(0f, hz - H * 0.22f), Size(W, H * 0.22f))
            drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = a01(0.22f * pulse)), Color.Transparent), hz, hz + H * 0.14f), Offset(0f, hz), Size(W, H * 0.14f))
            glowDot(light.copy(alpha = 0.45f), W * 0.42f, Offset(W / 2f, hz))
            drawLine(light.copy(alpha = 0.8f), Offset(0f, hz), Offset(W, hz), 1.4f * u)
            for (j in 0 until 14) { val p = s[j + 20]; val y = hz + (H - hz) * (0.08f + p[1] * 0.9f); val w0 = W * (0.05f + p[2] * 0.2f) * (0.4f + p[1])
                val x = W / 2f + (p[0] - 0.5f) * W * 0.6f * (0.3f + p[1]) + sin(t * 0.6f + p[3] * tau) * 5f * u
                drawLine(light.copy(alpha = a01(0.16f + 0.14f * sin(t * 1.4f + p[3] * 9f))), Offset(x - w0 / 2f, y), Offset(x + w0 / 2f, y), 1.2f * u) } }
        "eclipse" -> { val c = Offset(W * 0.78f, H * 0.17f); val r = small * 0.1f; val pulse = 1f + 0.06f * sin(t * 0.7f)
            drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.55f), accent.copy(alpha = 0.18f), Color.Transparent), c, r * 3.2f * pulse), r * 3.2f * pulse, c)
            for (j in 0 until 16) { val a = j * tau / 16f + t * 0.03f; val len = r * (1.5f + 0.9f * s[j + 30][0])
                drawLine(light.copy(alpha = 0.22f), Offset(c.x + cos(a) * r, c.y + sin(a) * r), Offset(c.x + cos(a) * (r + len), c.y + sin(a) * (r + len)), 1f * u) }
            drawCircle(Color.White.copy(alpha = 0.85f), r * 1.05f, c, style = Stroke(1.6f * u))
            drawCircle(Color.Black.copy(alpha = 0.94f), r, c) }
        "milkyway" -> { rotate(-32f, Offset(W / 2f, H * 0.4f)) {
                drawOval(Brush.radialGradient(listOf(light.copy(alpha = 0.16f), Color.Transparent), Offset(W / 2f, H * 0.4f), W * 0.8f), Offset(-W * 0.3f, H * 0.3f), Size(W * 1.6f, H * 0.2f))
                drawOval(Brush.radialGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent), Offset(W * 0.4f, H * 0.4f), W * 0.5f), Offset(-W * 0.1f, H * 0.34f), Size(W, H * 0.12f))
                for (i in 0 until 190) { val p = s[i % s.size]; val q = s[(i * 7 + 3) % s.size]
                    val spread = (q[1] - 0.5f) * (q[2] - 0.5f) * 0.9f
                    val x = -W * 0.3f + p[0] * W * 1.6f; val y = H * 0.4f + spread * H * 0.5f
                    val a = a01(0.25f + 0.6f * (0.5f + 0.5f * sin(t * (0.5f + p[2] * 1.5f) + p[3] * tau)))
                    drawCircle((if (i % 5 == 0) light else Color.White).copy(alpha = a * (0.4f + 0.6f * q[0])), (0.5f + p[2] * 1.2f) * u, Offset(x, y)) } } }
        "jellyfish" -> for (i in 0 until 6) { val p = s[i + 12]; val cyc = 70f + p[2] * 60f; val ph = ((t + p[3] * cyc) % cyc) / cyc
            val r = (14f + p[2] * 16f) * u; val beat = 1f + 0.12f * sin(t * 1.6f + p[0] * tau)
            val x = (0.08f + p[0] * 0.84f) * W + sin(t * 0.2f + p[1] * tau) * 14f * u; val y = H + r * 4f - ph * (H + r * 8f)
            val o = Offset(x, y)
            glowDot(light.copy(alpha = 0.22f), r * 2.6f, o)
            drawArc(Brush.verticalGradient(listOf(light.copy(alpha = 0.62f), accent.copy(alpha = 0.22f)), y - r, y), 180f, 180f, true,
                topLeft = Offset(x - r * beat, y - r), size = Size(r * 2f * beat, r * 1.7f))
            for (j in 0 until 5) { val tx = x + (j - 2) * r * 0.36f * beat; val path = Path(); path.moveTo(tx, y - r * 0.1f)
                for (n in 1..12) { val f = n / 12f; path.lineTo(tx + sin(f * 5f - t * 1.4f + j + p[1] * tau) * r * 0.22f * f, y - r * 0.1f + f * r * (2.2f + (j % 2) * 0.8f)) }
                drawPath(path, light.copy(alpha = 0.34f), style = Stroke(1.1f * u, cap = StrokeCap.Round)) } }
        "koi" -> for (i in 0 until 5) { val p = s[i + 44]
            val cx = if (i % 2 == 0) W * (0.14f + p[0] * 0.1f) else W * (0.76f + p[0] * 0.1f); val cy = H * (0.14f + i * 0.17f)
            val rx = W * (0.09f + p[1] * 0.05f); val ry = H * (0.05f + p[2] * 0.03f); val sp = (0.16f + p[3] * 0.1f) * (if (i % 2 == 0) 1f else -1f)
            val a = t * sp + p[2] * tau
            val x = cx + cos(a) * rx; val y = cy + sin(a) * ry
            val hd = atan2(cos(a) * ry * sp, -sin(a) * rx * sp) * 180f / PI.toFloat()
            val len = (20f + p[1] * 12f) * u; val wag = sin(t * 3f + i) * 14f
            rotate(hd, Offset(x, y)) {
                val tail = Path(); tail.moveTo(x - len * 0.42f, y); tail.lineTo(x - len * 0.95f, y - len * 0.3f + wag * 0.02f * len); tail.lineTo(x - len * 0.95f, y + len * 0.3f + wag * 0.02f * len); tail.close()
                drawPath(tail, light.copy(alpha = 0.4f))
                drawOval(light.copy(alpha = 0.62f), Offset(x - len * 0.5f, y - len * 0.17f), Size(len, len * 0.34f))
                drawOval((if (i % 2 == 0) accent else Color.White).copy(alpha = 0.7f), Offset(x - len * 0.12f, y - len * 0.14f), Size(len * 0.36f, len * 0.28f))
                drawCircle(Color.Black.copy(alpha = 0.6f), 1.1f * u, Offset(x + len * 0.36f, y - len * 0.05f)) } }
        "bamboo" -> for (i in 0 until 8) { val p = s[i + 64]; val left = i % 2 == 0
            val x = if (left) W * (0.02f + (i / 2) * 0.035f) else W * (0.98f - (i / 2) * 0.035f); val w0 = (5f + p[2] * 5f) * u
            val c = lerp(accent, Color.Black, 0.15f + p[1] * 0.35f)
            drawRect(Brush.horizontalGradient(listOf(c.copy(alpha = 0.55f), lerp(c, Color.White, 0.35f).copy(alpha = 0.55f), c.copy(alpha = 0.5f)), x - w0 / 2f, x + w0 / 2f), Offset(x - w0 / 2f, 0f), Size(w0, H))
            var y = H * p[0] * 0.12f; var n = 0
            while (y < H) { drawLine(Color.Black.copy(alpha = 0.4f), Offset(x - w0 / 2f, y), Offset(x + w0 / 2f, y), 1.4f * u)
                if (n % 3 == 1) { val dir = if (left) 1f else -1f; val o = Offset(x + dir * w0 / 2f, y)
                    for (lf in 0 until 3) rotate(dir * (22f + lf * 26f), o) {
                        drawOval(light.copy(alpha = 0.34f), Offset(if (dir > 0f) o.x else o.x - 26f * u, o.y - 3f * u), Size(26f * u, 6f * u)) } }
                y += H * (0.1f + p[3] * 0.05f); n++ } }
        // (a wide window, the PC: the branches reach in as far as they do on a phone held upright and come down as
        // steeply, not stretched flat across the whole width, 6.0)
        "branches" -> for (side in 0 until 2) { val dir = if (side == 0) 1f else -1f; val x0 = if (side == 0) 0f else W
            val bw = if (W > H) minOf(W, H * 0.9f) else W; val bh = if (W > H) H * 1.6f else H
            for (b in 0 until 3) { val p = s[b + side * 3 + 76]; val path = Path(); var x = x0; var y = H * (0.02f + b * 0.07f); path.moveTo(x, y)
                for (j in 1..7) { val q = s[(b * 7 + j + side * 31 + 90) % s.size]
                    x += dir * bw * (0.045f + q[0] * 0.03f); y += bh * (0.012f + (q[1] - 0.35f) * 0.04f); path.lineTo(x, y)
                    val bl = Offset(x + (q[2] - 0.5f) * 14f * u, y + (q[3] - 0.5f) * 14f * u); val r = (3.2f + q[2] * 3f) * u
                    for (pt in 0 until 5) { val a = pt * tau / 5f + q[0] * 3f
                        drawCircle(light.copy(alpha = 0.5f), r, Offset(bl.x + cos(a) * r, bl.y + sin(a) * r)) }
                    drawCircle(Color.White.copy(alpha = 0.7f), r * 0.45f, bl) }
                drawPath(path, lerp(dark, Color.Black, 0.4f).copy(alpha = 0.75f), style = Stroke((3.4f - b * 0.7f) * u, cap = StrokeCap.Round)) } }
        "cracks" -> for (i in 0 until 9) { val p = s[i + 100]; val path = Path(); var x = (i + 0.5f) * W / 9f + (p[0] - 0.5f) * W * 0.06f; var y = H; path.moveTo(x, y)
            val top = H * (0.56f + p[1] * 0.28f); var j = 0
            while (y > top && j < 14) { val q = s[(i * 11 + j + 5) % s.size]; x += (q[0] - 0.5f) * W * 0.07f; y -= H * (0.02f + q[1] * 0.03f); path.lineTo(x, y); j++ }
            val glow = a01(0.5f + 0.35f * sin(t * (0.6f + p[2]) + p[3] * tau))
            drawPath(path, accent.copy(alpha = 0.2f * glow), style = Stroke(7f * u, cap = StrokeCap.Round))
            drawPath(path, light.copy(alpha = 0.75f * glow), style = Stroke(1.3f * u, cap = StrokeCap.Round)) }
        "dust" -> for (i in 0 until 80) { val p = s[i + 30]; val cyc = 60f + p[2] * 80f; val ph = ((t + p[3] * cyc) % cyc) / cyc
            val x = ((p[0] + ph * 0.25f) % 1f) * W + sin(t * 0.3f + p[1] * tau) * 8f * u; val y = ((p[1] - ph + 1f) % 1f) * H
            val a = a01(0.10f + 0.28f * (0.5f + 0.5f * sin(t * 0.8f + p[3] * tau)))
            drawCircle(light.copy(alpha = a), (0.8f + p[2] * 2.2f) * u, Offset(x, y)) }
    }
}

private fun DrawScope.drawFx4Part2(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val light = lerp(accent, Color.White, 0.55f)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "balloons" -> for (i in 0 until 5) { val p = s[i + 52]; val cyc = 160f + p[2] * 120f; val ph = ((t + p[3] * cyc) % cyc) / cyc
            val r = (11f + p[2] * 13f) * u; val x = (0.06f + ((i * 0.23f + p[0] * 0.1f) % 0.88f)) * W + sin(t * 0.12f + p[1] * tau) * 10f * u
            val y = H * 0.75f - ph * (H * 0.75f + r * 4f) + r * 2f; val c = lerp(accent, if (i % 2 == 0) Color.White else Color.Black, 0.25f)
            drawCircle(Brush.radialGradient(listOf(lerp(c, Color.White, 0.5f).copy(alpha = 0.7f), c.copy(alpha = 0.55f)), Offset(x - r * 0.3f, y - r * 0.3f), r * 1.4f), r, Offset(x, y))
            for (j in -1..1) drawOval(Color.White.copy(alpha = 0.22f), Offset(x + j * r * 0.5f - r * 0.18f, y - r), Size(r * 0.36f, r * 2f), style = Stroke(0.8f * u))
            val bk = Path(); bk.moveTo(x - r * 0.62f, y + r * 0.78f); bk.lineTo(x + r * 0.62f, y + r * 0.78f); bk.lineTo(x + r * 0.2f, y + r * 1.5f); bk.lineTo(x - r * 0.2f, y + r * 1.5f); bk.close()
            drawPath(bk, c.copy(alpha = 0.5f))
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(x - r * 0.18f, y + r * 1.62f), Size(r * 0.36f, r * 0.26f)) }
        "crystals" -> for (side in 0 until 2) { val bx = if (side == 0) W * 0.1f else W * 0.9f
            for (i in 0 until 8) { val p = s[i + side * 8 + 110]; val a = (-PI.toFloat() / 2f) + (i - 3.5f) * 0.2f + (if (side == 0) 0.12f else -0.12f)
                val len = H * (0.1f + p[0] * 0.2f); val w0 = (6f + p[1] * 9f) * u; val o = Offset(bx + (i - 3.5f) * 9f * u, H + 4f * u)
                val tip = Offset(o.x + cos(a) * len, o.y + sin(a) * len); val nx = -sin(a); val ny = cos(a)
                val sh = Offset(o.x + cos(a) * len * 0.82f, o.y + sin(a) * len * 0.82f)
                val path = Path(); path.moveTo(o.x - nx * w0, o.y - ny * w0); path.lineTo(sh.x - nx * w0, sh.y - ny * w0); path.lineTo(tip.x, tip.y)
                path.lineTo(sh.x + nx * w0, sh.y + ny * w0); path.lineTo(o.x + nx * w0, o.y + ny * w0); path.close()
                drawPath(path, Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), light.copy(alpha = 0.6f)), o, tip))
                drawLine(Color.White.copy(alpha = 0.45f), o, tip, 0.9f * u)
                drawPath(path, Color.White.copy(alpha = 0.18f), style = Stroke(0.8f * u)) } }
        "vines" -> for (i in 0 until 10) { val p = s[i + 84]; val x0 = (i + 0.5f) * W / 10f + (p[0] - 0.5f) * W * 0.05f; val len = H * (0.1f + p[1] * p[1] * 0.3f)
            val path = Path(); path.moveTo(x0, 0f); val sway = sin(t * 0.5f + p[2] * tau) * 6f * u
            for (j in 1..16) { val f = j / 16f; val x = x0 + sin(f * 4f + p[3] * tau) * 7f * u + sway * f * f; val y = f * len; path.lineTo(x, y)
                if (j % 2 == 0) { val dir = if (j % 4 == 0) 1f else -1f; val o = Offset(x, y)
                    rotate(dir * 35f + 90f - dir * 90f, o) { drawOval(lerp(accent, Color.Black, 0.2f).copy(alpha = 0.5f), Offset(o.x, o.y - 3f * u), Size(11f * u, 6f * u)) } } }
            drawPath(path, lerp(accent, Color.Black, 0.45f).copy(alpha = 0.6f), style = Stroke(1.3f * u, cap = StrokeCap.Round)) }
        "wetglass" -> { for (i in 0 until 70) { val p = s[i + 10]; val r = (1.2f + p[2] * p[2] * 4.5f) * u; val o = Offset(p[0] * W, p[1] * H)
                drawCircle(light.copy(alpha = 0.16f), r, o); drawCircle(Color.White.copy(alpha = 0.34f), r, o, style = Stroke(0.7f * u))
                drawCircle(Color.White.copy(alpha = 0.6f), r * 0.28f, Offset(o.x - r * 0.35f, o.y - r * 0.35f)) }
            for (i in 0 until 7) { val p = s[i + 150]; val cyc = 9f + p[2] * 14f; val ph = ((t + p[3] * cyc) % cyc) / cyc
                val x = p[0] * W + sin(ph * 9f + p[1] * tau) * 3f * u; val y = ph * H * 1.1f; val r = (3f + p[2] * 2f) * u
                drawLine(Brush.verticalGradient(listOf(Color.Transparent, light.copy(alpha = 0.3f)), y - H * 0.16f, y), Offset(x, y - H * 0.16f), Offset(x, y), 1.6f * u, cap = StrokeCap.Round)
                drawCircle(light.copy(alpha = 0.4f), r, Offset(x, y)); drawCircle(Color.White.copy(alpha = 0.6f), r * 0.3f, Offset(x - r * 0.3f, y - r * 0.3f)) } }
        "candles" -> for (i in 0 until 8) { val p = s[i + 124]; val x = (i + 0.5f) * W / 8f + (p[0] - 0.5f) * W * 0.04f; val h0 = H * (0.05f + p[1] * 0.09f); val w0 = (7f + p[2] * 5f) * u
            val top = H - h0; val fl = 1f + 0.18f * sin(t * (7f + p[3] * 5f) + i) + 0.1f * sin(t * 13f + p[0] * 9f); val f = Offset(x + sin(t * 3f + i) * 1.2f * u, top - 8f * u * fl)
            glowDot(light.copy(alpha = a01(0.3f * fl)), 46f * u * fl, f)
            drawRoundRect(lerp(fg, accent, 0.3f).copy(alpha = 0.5f), Offset(x - w0 / 2f, top), Size(w0, h0 + 4f * u), CornerRadius(2f * u, 2f * u))
            drawLine(Color.Black.copy(alpha = 0.6f), Offset(x, top), Offset(x, top - 3f * u), 1f * u)
            drawOval(light.copy(alpha = 0.9f), Offset(f.x - 2.6f * u, f.y - 6f * u * fl), Size(5.2f * u, 12f * u * fl))
            drawOval(Color.White.copy(alpha = 0.9f), Offset(f.x - 1.2f * u, f.y - 1f * u), Size(2.4f * u, 5f * u)) }
        "wheat" -> for (i in 0 until 46) { val p = s[i + 20]; val x0 = (i + p[0]) * W / 46f; val h0 = H * (0.1f + p[1] * 0.1f)
            // With Wind on (5.3.39) each gust sweeps the field left to right and the stalks lean with it.
            val gust = if ("wind" in together) org.omarchy.music.WindRules.gust(t - x0 / W * 0.9f) else 0f
            val bend = (sin(t * 0.9f + x0 / W * 5f) * 0.5f + sin(t * 0.37f + p[2] * tau) * 0.3f) * 14f * u * (1f + gust * 0.6f) +
                gust * (h0 * 0.45f + p[1] * 10f * u)
            val tip = Offset(x0 + bend, H - h0 * (1f - gust * 0.12f)); val c = lerp(accent, Color.White, 0.2f + p[3] * 0.3f)
            drawLine(c.copy(alpha = 0.45f), Offset(x0, H), tip, 1f * u)
            for (g in 0 until 5) { val gy = tip.y + g * 4.2f * u; val gx = x0 + bend * (1f - g * 4.2f * u / h0)
                drawOval(c.copy(alpha = 0.62f), Offset(gx - 3.4f * u, gy - 2f * u), Size(3f * u, 5f * u)); drawOval(c.copy(alpha = 0.62f), Offset(gx + 0.4f * u, gy - 2f * u), Size(3f * u, 5f * u)) } }
        "arches" -> { val n = 3; val aw = W / n
            for (i in 0 until n) { val x0 = i * aw; val spring = H * 0.3f; val apex = H * 0.04f
                for (layer in 0 until 3) { val ins = layer * 7f * u; val path = Path(); path.moveTo(x0 + ins, H); path.lineTo(x0 + ins, spring)
                    for (j in 1..12) { val f = j / 12f; path.lineTo(x0 + ins + (aw / 2f - ins) * sin(f * PI.toFloat() / 2f), spring - (spring - apex - ins) * (1f - cos(f * PI.toFloat() / 2f))) }
                    for (j in 11 downTo 0) { val f = j / 12f; path.lineTo(x0 + aw - ins - (aw / 2f - ins) * sin(f * PI.toFloat() / 2f), spring - (spring - apex - ins) * (1f - cos(f * PI.toFloat() / 2f))) }
                    path.lineTo(x0 + aw - ins, H)
                    drawPath(path, (if (layer == 0) light else accent).copy(alpha = 0.3f - layer * 0.08f), style = Stroke((2.2f - layer * 0.5f) * u)) }
                drawCircle(light.copy(alpha = 0.22f), aw * 0.1f, Offset(x0 + aw / 2f, spring * 0.62f), style = Stroke(1.2f * u)) }
            drawRect(Brush.verticalGradient(listOf(light.copy(alpha = 0.14f), Color.Transparent), 0f, H * 0.5f), Offset(0f, 0f), Size(W, H * 0.5f)) }
        "pyramids" -> { val base = H * 0.86f
            drawRect(lerp(dark, accent, 0.12f).copy(alpha = 0.85f), Offset(0f, base), Size(W, H - base))
            for (i in 0 until 3) { val cx = W * (0.2f + i * 0.3f); val hw = W * (0.2f - i * 0.045f); val h0 = hw * 1.15f; val top = Offset(cx + hw * 0.1f, base - h0)
                val lit = Path(); lit.moveTo(cx - hw, base); lit.lineTo(top.x, top.y); lit.lineTo(cx + hw * 0.25f, base); lit.close()
                val shade = Path(); shade.moveTo(cx + hw * 0.25f, base); shade.lineTo(top.x, top.y); shade.lineTo(cx + hw, base); shade.close()
                drawPath(lit, lerp(dark, accent, 0.5f - i * 0.1f).copy(alpha = 0.88f)); drawPath(shade, lerp(dark, accent, 0.16f).copy(alpha = 0.92f))
                for (j in 1..5) { val f = j / 6f; drawLine(Color.Black.copy(alpha = 0.14f), Offset(cx - hw + (top.x - cx + hw) * f, base - h0 * f), Offset(cx + hw * 0.25f + (top.x - cx - hw * 0.25f) * f, base - h0 * f), 0.8f * u) } } }
    }
}

private fun DrawScope.drawFx4Part3(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val light = lerp(accent, Color.White, 0.55f)
    val dark = lerp(bg, Color.Black, 0.55f)
    val small = minOf(W, H)
    when (k) {
        "icebergs" -> { val wl = H * 0.84f
            drawRect(Brush.verticalGradient(listOf(lerp(dark, accent, 0.3f).copy(alpha = 0.7f), dark.copy(alpha = 0.9f)), wl, H), Offset(0f, wl), Size(W, H - wl))
            for (i in 0 until 4) { val p = s[i + 136]; val cx = W * (0.12f + i * 0.26f); val hw = W * (0.07f + p[0] * 0.07f); val h0 = H * (0.07f + p[1] * 0.1f)
                val path = Path(); path.moveTo(cx - hw, wl)
                for (j in 1..5) { val q = s[(i * 5 + j + 60) % s.size]; path.lineTo(cx - hw + 2f * hw * j / 6f, wl - h0 * (0.45f + q[0] * 0.55f) * (1f - abs(j - 3f) / 5f)) }
                path.lineTo(cx + hw, wl); path.close()
                drawPath(path, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), light.copy(alpha = 0.5f)), wl - h0, wl))
                val refl = Path(); refl.moveTo(cx - hw, wl); refl.lineTo(cx - hw * 0.3f, wl + h0 * 0.55f); refl.lineTo(cx + hw * 0.4f, wl + h0 * 0.4f); refl.lineTo(cx + hw, wl); refl.close()
                drawPath(refl, light.copy(alpha = 0.16f)) }
            drawLine(Color.White.copy(alpha = 0.4f), Offset(0f, wl), Offset(W, wl), 1f * u) }
        "palms" -> for (side in 0 until 2) { val dir = if (side == 0) 1f else -1f; val bx = if (side == 0) W * 0.04f else W * 0.96f
            val sway = sin(t * 0.45f + side * 2f) * 0.06f; val trunk = Path(); trunk.moveTo(bx, H); var top = Offset(bx, H)
            for (j in 1..10) { val f = j / 10f; top = Offset(bx + dir * W * 0.11f * f * f + sway * f * 30f * u, H - H * 0.36f * f); trunk.lineTo(top.x, top.y) }
            drawPath(trunk, Color.Black.copy(alpha = 0.72f), style = Stroke(7f * u, cap = StrokeCap.Round))
            for (fr in 0 until 9) { val a = -PI.toFloat() / 2f + (fr - 4) * 0.42f + sway * 2f; val len = small * (0.2f - abs(fr - 4) * 0.008f); val frond = Path(); frond.moveTo(top.x, top.y)
                for (j in 1..10) { val f = j / 10f; frond.lineTo(top.x + cos(a) * len * f, top.y + sin(a) * len * f + f * f * len * 0.55f) }
                drawPath(frond, Color.Black.copy(alpha = 0.7f), style = Stroke(3.2f * u, cap = StrokeCap.Round))
                drawPath(frond, lerp(accent, Color.Black, 0.5f).copy(alpha = 0.35f), style = Stroke(7f * u, cap = StrokeCap.Round)) } }
        "birds" -> for (i in 0 until 11) { val p = s[i + 160]; val cyc = 70f + p[2] * 30f; val ph = ((t + p[3] * 9f + 3f) % cyc) / cyc
            val x = -W * 0.1f + ph * W * 1.2f + (i % 4) * 16f * u - (i / 4) * 22f * u; val y = H * (0.07f + p[1] * 0.16f) + sin(t * 0.4f + p[0] * tau) * 5f * u + (i % 4) * 7f * u
            val sp = (5f + p[2] * 4f) * u; val flap = sin(t * 5f + p[0] * tau) * sp * 0.55f
            val path = Path(); path.moveTo(x - sp, y - flap); path.lineTo(x, y); path.lineTo(x + sp, y - flap)
            drawPath(path, fg.copy(alpha = 0.55f), style = Stroke(1.4f * u, cap = StrokeCap.Round)) }
        "butterflies" -> for (i in 0 until 9) { val p = s[i + 36]
            val x = (p[0] * 0.9f + 0.05f) * W + sin(t * 0.23f + p[2] * tau) * W * 0.07f + sin(t * 0.9f + i) * 6f * u
            val y = (p[1] * 0.86f + 0.07f) * H + cos(t * 0.19f + p[3] * tau) * H * 0.06f + cos(t * 1.1f + i) * 5f * u
            val r = (5f + p[2] * 5f) * u; val flap = 0.25f + 0.75f * abs(sin(t * 6f + p[3] * tau)); val c = lerp(accent, Color.White, p[1] * 0.6f)
            rotate((p[0] - 0.5f) * 50f + sin(t * 0.5f + i) * 12f, Offset(x, y)) {
                drawOval(c.copy(alpha = 0.62f), Offset(x - r * 1.5f * flap, y - r * 1.3f), Size(r * 1.5f * flap, r * 1.5f)); drawOval(c.copy(alpha = 0.62f), Offset(x, y - r * 1.3f), Size(r * 1.5f * flap, r * 1.5f))
                drawOval(c.copy(alpha = 0.48f), Offset(x - r * flap, y), Size(r * flap, r)); drawOval(c.copy(alpha = 0.48f), Offset(x, y), Size(r * flap, r))
                drawLine(Color.Black.copy(alpha = 0.6f), Offset(x, y - r), Offset(x, y + r * 0.8f), 1.2f * u, cap = StrokeCap.Round) } }
        "dandelion" -> for (i in 0 until 28) { val p = s[i + 60]; val cyc = 40f + p[2] * 50f; val ph = ((t + p[3] * cyc) % cyc) / cyc
            // With Wind on (5.3.39) each gust carries the seeds off sideways (light, so they go further than leaves) and lifts them a little.
            val windy = "wind" in together; val gust = if (windy) org.omarchy.music.WindRules.gust(t) else 0f
            val x = wrap(((p[0] + ph * 0.7f) % 1f) * W * 1.1f + windPush(windy, t, ph * cyc, 1.5f + p[2] * 0.6f), W * 1.1f) - W * 0.05f
            val y = ((p[1] * 1.2f - ph * 0.6f + 1f) % 1f) * H + sin(t * 0.7f + p[0] * tau) * 8f * u - gust * (10f + p[1] * 14f) * u
            val r = (4f + p[2] * 4f) * u; val o = Offset(x, y); val lean = sin(t * 0.8f + p[1] * tau) * 0.25f + gust * 0.7f
            drawLine(fg.copy(alpha = 0.3f), o, Offset(x - sin(lean) * r * 2.2f, y + cos(lean) * r * 2.2f), 0.7f * u)
            for (j in 0 until 9) { val a = -PI.toFloat() + j * PI.toFloat() / 8f + lean
                drawLine(Color.White.copy(alpha = 0.42f), o, Offset(x + cos(a) * r, y + sin(a) * r), 0.6f * u) } }
        "gears" -> for (i in 0 until 4) { val p = s[i + 144]
            val o = when (i) { 0 -> Offset(W * 0.02f, H * 0.04f); 1 -> Offset(W * 0.98f, H * 0.9f); 2 -> Offset(W * 0.96f, H * 0.1f); else -> Offset(W * 0.06f, H * 0.95f) }
            val r = small * (0.13f + p[0] * 0.1f); val teeth = 14 + i * 3; val a0 = t * (0.12f + p[1] * 0.08f) * (if (i % 2 == 0) 1f else -1f); val c = lerp(accent, fg, 0.3f)
            drawCircle(c.copy(alpha = 0.2f), r, o, style = Stroke(5f * u)); drawCircle(c.copy(alpha = 0.16f), r * 0.3f, o, style = Stroke(3f * u))
            for (j in 0 until teeth) { val a = a0 + j * tau / teeth
                drawLine(c.copy(alpha = 0.26f), Offset(o.x + cos(a) * r, o.y + sin(a) * r), Offset(o.x + cos(a) * (r + 9f * u), o.y + sin(a) * (r + 9f * u)), 6f * u) }
            for (j in 0 until 5) { val a = a0 + j * tau / 5f
                drawLine(c.copy(alpha = 0.16f), Offset(o.x + cos(a) * r * 0.3f, o.y + sin(a) * r * 0.3f), Offset(o.x + cos(a) * r, o.y + sin(a) * r), 4f * u) } }
        "filmstrip" -> { val bw = 20f * u; val step = 22f * u; val off = (t * 9f * u) % step
            for (side in 0 until 2) { val x = if (side == 0) 0f else W - bw
                drawRect(Color.Black.copy(alpha = 0.6f), Offset(x, 0f), Size(bw, H))
                drawLine(fg.copy(alpha = 0.16f), Offset(if (side == 0) bw else x, 0f), Offset(if (side == 0) bw else x, H), 1f * u)
                var y = -step + off
                while (y < H) { drawRoundRect(lerp(accent, Color.White, 0.3f).copy(alpha = 0.5f), Offset(x + bw * 0.28f, y), Size(bw * 0.44f, step * 0.5f), CornerRadius(2f * u, 2f * u)); y += step } } }
        "footlights" -> for (i in 0 until 7) { val p = s[i + 170]; val x = (i + 0.5f) * W / 7f; val o = Offset(x, H - 6f * u)
            val a = -PI.toFloat() / 2f + sin(t * (0.25f + p[0] * 0.2f) + p[1] * tau) * 0.28f; val wd = 0.11f; val r = H * 0.95f
            val on = a01(0.6f + 0.4f * sin(t * 0.6f + p[2] * tau)); val c = if (i % 2 == 0) accent else light
            val path = Path(); path.moveTo(o.x, o.y); path.lineTo(o.x + cos(a - wd) * r, o.y + sin(a - wd) * r); path.lineTo(o.x + cos(a + wd) * r, o.y + sin(a + wd) * r); path.close()
            drawPath(path, Brush.radialGradient(listOf(c.copy(alpha = 0.26f * on), Color.Transparent), o, r * 0.8f))
            drawCircle(c.copy(alpha = 0.3f * on), 12f * u, o); drawCircle(Color.White.copy(alpha = 0.85f * on), 3.4f * u, o) }
        "marquee" -> { val gap = 26f * u; val inset = 9f * u; var n = 0
            fun bulb(x: Float, y: Float) { val on = a01(0.3f + 0.7f * (0.5f + 0.5f * sin(t * 4f - n * 0.9f))); val o = Offset(x, y)
                drawCircle(light.copy(alpha = 0.22f * on), 8f * u, o); drawCircle(lerp(light, Color.White, 0.5f).copy(alpha = 0.3f + 0.6f * on), 2.6f * u, o); n++ }
            var x = inset; while (x <= W - inset) { bulb(x, inset); x += gap }
            var y = inset + gap; while (y <= H - inset) { bulb(W - inset, y); y += gap }
            x = W - inset - gap; while (x >= inset) { bulb(x, H - inset); x -= gap }
            y = H - inset - gap; while (y >= inset + gap) { bulb(inset, y); y -= gap } }
        "ribbons" -> for (i in 0 until 5) { val p = s[i + 180]; val y0 = H * (0.1f + i * 0.2f + (p[0] - 0.5f) * 0.06f); val path = Path()
            for (j in 0..40) { val f = j / 40f; val x = f * W
                val y = y0 + sin(f * (4f + p[1] * 3f) + t * (0.35f + p[2] * 0.25f) + p[3] * tau) * H * 0.05f + sin(f * 11f - t * 0.5f + i) * H * 0.012f
                if (j == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            val c = if (i % 2 == 0) accent else light
            drawPath(path, Brush.horizontalGradient(listOf(Color.Transparent, c.copy(alpha = 0.26f), c.copy(alpha = 0.12f), c.copy(alpha = 0.28f), Color.Transparent), 0f, W), style = Stroke((9f + p[2] * 12f) * u, cap = StrokeCap.Round))
            drawPath(path, Color.White.copy(alpha = 0.14f), style = Stroke(1f * u)) }
    }
}

private fun DrawScope.drawFx4Part4(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val light = lerp(accent, Color.White, 0.55f)
    val dark = lerp(bg, Color.Black, 0.55f)
    val small = minOf(W, H)
    when (k) {
        "frost" -> for (corner in 0 until 4) { val o = Offset(if (corner % 2 == 0) 0f else W, if (corner < 2) 0f else H)
            val base = when (corner) { 0 -> 0f; 1 -> PI.toFloat() / 2f; 2 -> -PI.toFloat() / 2f; else -> PI.toFloat() }
            for (i in 0 until 7) { val p = s[i + corner * 7 + 14]; val a = base + (i + 0.5f) * (PI.toFloat() / 2f) / 7f; val len = small * (0.12f + p[0] * 0.2f)
                val e = Offset(o.x + cos(a) * len, o.y + sin(a) * len)
                drawLine(Color.White.copy(alpha = 0.4f), o, e, 1f * u)
                for (j in 1..7) { val f = j / 8f; val b = Offset(o.x + cos(a) * len * f, o.y + sin(a) * len * f); val bl = len * 0.2f * (1f - f * 0.6f)
                    for (sd in 0 until 2) { val ba = a + (if (sd == 0) 0.75f else -0.75f)
                        drawLine(lerp(Color.White, light, 0.4f).copy(alpha = 0.3f), b, Offset(b.x + cos(ba) * bl, b.y + sin(ba) * bl), 0.8f * u) } } }
            glowDot(Color.White.copy(alpha = 0.16f), small * 0.34f, o) }
        "snowflakes" -> for (i in 0 until 13) { val p = s[i + 104]; val cyc = 45f + p[2] * 50f; val ph = ((t + p[3] * cyc) % cyc) / cyc
            val r = (7f + p[2] * 10f) * u; val x = p[0] * W + sin(t * 0.35f + p[1] * tau) * 16f * u; val y = -r * 2f + ph * (H + r * 4f); val o = Offset(x, y)
            val c = lerp(Color.White, light, 0.3f).copy(alpha = 0.3f + p[1] * 0.4f)
            rotate(t * (6f + p[0] * 10f) * (if (i % 2 == 0) 1f else -1f), o) {
                for (j in 0 until 6) { val a = j * tau / 6f; val e = Offset(x + cos(a) * r, y + sin(a) * r)
                    drawLine(c, o, e, 1.1f * u, cap = StrokeCap.Round)
                    for (sd in 0 until 2) { val ba = a + (if (sd == 0) 0.9f else -0.9f); val b = Offset(x + cos(a) * r * 0.6f, y + sin(a) * r * 0.6f)
                        drawLine(c, b, Offset(b.x + cos(ba) * r * 0.3f, b.y + sin(ba) * r * 0.3f), 0.9f * u, cap = StrokeCap.Round) } } } }
        "zen" -> { val top = H * 0.72f
            for (i in 0 until 12) { val y0 = top + (H - top) * i / 12f; val path = Path()
                for (j in 0..30) { val f = j / 30f; val y = y0 + sin(f * 6f + i * 0.5f) * 3f * u; if (j == 0) path.moveTo(0f, y) else path.lineTo(f * W, y) }
                drawPath(path, fg.copy(alpha = 0.13f), style = Stroke(1.1f * u)) }
            for (i in 0 until 3) { val p = s[i + 190]; val o = Offset(W * (0.16f + i * 0.34f + (p[0] - 0.5f) * 0.08f), H * (0.83f + p[1] * 0.1f)); val r = (11f + p[2] * 10f) * u
                for (ring in 1..4) drawOval(fg.copy(alpha = 0.15f), Offset(o.x - r * (1f + ring * 0.55f), o.y - r * (0.5f + ring * 0.26f)), Size(r * (2f + ring * 1.1f), r * (1f + ring * 0.52f)), style = Stroke(1f * u))
                drawOval(lerp(dark, accent, 0.3f).copy(alpha = 0.92f), Offset(o.x - r, o.y - r * 0.6f), Size(r * 2f, r * 1.2f))
                drawOval(light.copy(alpha = 0.18f), Offset(o.x - r * 0.7f, o.y - r * 0.5f), Size(r * 0.9f, r * 0.4f)) } }
        "lilypads" -> { val top = H * 0.76f
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, lerp(dark, accent, 0.2f).copy(alpha = 0.6f)), top - H * 0.06f, H), Offset(0f, top - H * 0.06f), Size(W, H - top + H * 0.06f))
            for (i in 0 until 3) { val p = s[i + 26]; val cyc = 6f + p[2] * 5f; val ph = ((t + p[3] * cyc) % cyc) / cyc; val o = Offset(W * (0.2f + i * 0.3f), top + (H - top) * (0.3f + p[1] * 0.5f))
                val rw = W * 0.12f * ph
                drawOval(light.copy(alpha = a01(0.3f * (1f - ph))), Offset(o.x - rw, o.y - rw * 0.3f), Size(rw * 2f, rw * 0.6f), style = Stroke(1f * u)) }
            for (i in 0 until 8) { val p = s[i + 66]; val r = (12f + p[2] * 14f) * u; val x = (i + 0.5f) * W / 8f + (p[0] - 0.5f) * W * 0.06f + sin(t * 0.2f + p[3] * tau) * 3f * u
                val y = top + (H - top) * (0.15f + p[1] * 0.75f); val c = lerp(accent, Color.Black, 0.3f + p[3] * 0.25f)
                drawArc(c.copy(alpha = 0.7f), 20f + p[0] * 300f, 325f, true, topLeft = Offset(x - r, y - r * 0.4f), size = Size(r * 2f, r * 0.8f))
                if (i % 3 == 0) { for (pt in 0 until 6) { val a = pt * tau / 6f
                        drawOval(lerp(light, Color.White, 0.4f).copy(alpha = 0.8f), Offset(x + cos(a) * r * 0.22f - r * 0.16f, y - r * 0.3f + sin(a) * r * 0.1f - r * 0.12f), Size(r * 0.32f, r * 0.24f)) }
                    drawCircle(Color(0xFFFFE08A).copy(alpha = 0.9f), r * 0.09f, Offset(x, y - r * 0.3f)) } } }
        "cacti" -> { val base = H * 0.9f; val c = Color.Black.copy(alpha = 0.78f)
            val ground = Path(); ground.moveTo(0f, H); ground.lineTo(0f, base)
            for (j in 1..10) { val q = s[j + 80]; ground.lineTo(W * j / 10f, base - q[0] * H * 0.025f) }
            ground.lineTo(W, H); ground.close(); drawPath(ground, c)
            for (i in 0 until 5) { val p = s[i + 118]; val x = W * (0.08f + i * 0.21f + (p[0] - 0.5f) * 0.05f); val h0 = H * (0.09f + p[1] * 0.11f); val w0 = (7f + p[2] * 4f) * u
                drawRoundRect(c, Offset(x - w0 / 2f, base - h0), Size(w0, h0 + 6f * u), CornerRadius(w0 / 2f, w0 / 2f))
                for (arm in 0 until 2) { if (arm == 1 && p[3] < 0.35f) continue; val dir = if (arm == 0) -1f else 1f; val ay = base - h0 * (0.4f + arm * 0.18f); val al = w0 * 1.7f; val ah = h0 * (0.3f + p[3] * 0.2f)
                    drawRoundRect(c, Offset(if (dir < 0f) x - al else x, ay), Size(al, w0 * 0.8f), CornerRadius(w0 * 0.4f, w0 * 0.4f))
                    drawRoundRect(c, Offset(if (dir < 0f) x - al else x + al - w0 * 0.8f, ay - ah), Size(w0 * 0.8f, ah + w0 * 0.8f), CornerRadius(w0 * 0.4f, w0 * 0.4f)) } } }
        "web" -> { val o = Offset(0f, 0f); val n = 7; val len = small * 0.5f
            for (i in 0..n) { val a = i * (PI.toFloat() / 2f) / n
                drawLine(Color.White.copy(alpha = 0.26f), o, Offset(cos(a) * len, sin(a) * len), 0.8f * u) }
            for (ring in 1..7) { val r = len * ring / 7.5f; val path = Path()
                for (i in 0..n) { val a = i * (PI.toFloat() / 2f) / n; val x = cos(a) * r; val y = sin(a) * r
                    if (i == 0) path.moveTo(x, y) else { val am = (i - 0.5f) * (PI.toFloat() / 2f) / n; path.lineTo(cos(am) * r * 0.93f, sin(am) * r * 0.93f); path.lineTo(x, y) } }
                drawPath(path, Color.White.copy(alpha = 0.22f), style = Stroke(0.7f * u)) }
            for (i in 0 until 16) { val p = s[i + 130]; val a = p[0] * PI.toFloat() / 2f; val r = len * (0.2f + p[1] * 0.75f)
                drawCircle(light.copy(alpha = 0.7f), (0.9f + p[2] * 1.4f) * u, Offset(cos(a) * r, sin(a) * r)) } }
        "glitter" -> for (i in 0 until 160) { val p = s[i % s.size]; val q = s[(i * 3 + 7) % s.size]
            val a = sin(t * (2f + p[2] * 5f) + p[3] * tau + q[0] * tau); if (a < 0.55f) continue
            val o = Offset((p[0] * 0.5f + q[1] * 0.5f + i * 0.0037f) % 1f * W, (p[1] * 0.6f + q[2] * 0.4f + i * 0.0061f) % 1f * H); val r = (0.8f + p[2] * 1.6f) * u; val al = a01((a - 0.55f) * 2.2f)
            drawCircle((if (i % 3 == 0) Color.White else light).copy(alpha = al), r, o)
            if (i % 4 == 0) { drawLine(Color.White.copy(alpha = al * 0.7f), Offset(o.x - r * 3f, o.y), Offset(o.x + r * 3f, o.y), 0.6f * u); drawLine(Color.White.copy(alpha = al * 0.7f), Offset(o.x, o.y - r * 3f), Offset(o.x, o.y + r * 3f), 0.6f * u) } }
        "lightleak" -> for (i in 0 until 5) { val p = s[i + 6]
            val o = when (i) { 0 -> Offset(-W * 0.05f, H * 0.2f); 1 -> Offset(W * 1.05f, H * 0.35f); 2 -> Offset(W * 0.3f, -H * 0.04f); 3 -> Offset(W * 1.02f, H * 0.9f); else -> Offset(-W * 0.02f, H * 0.85f) }
            val c = when (i % 3) { 0 -> light; 1 -> accent; else -> lerp(accent, Color(0xFFFFB070), 0.5f) }
            val r = small * (0.45f + p[0] * 0.3f) * (0.9f + 0.1f * sin(t * 0.25f + p[1] * tau)); val q = Offset(o.x + sin(t * 0.1f + p[2] * tau) * W * 0.05f, o.y + cos(t * 0.08f + p[3] * tau) * H * 0.04f)
            glowDot(c.copy(alpha = a01(0.26f + 0.08f * sin(t * 0.4f + i))), r, q) }
        "neonrain" -> for (i in 0 until 46) { val p = s[i + 40]; val cyc = 1.6f + p[2] * 2.6f; val ph = ((t + p[3] * cyc) % cyc) / cyc
            val x = p[0] * W; val len = H * (0.08f + p[1] * 0.16f); val y = -len + ph * (H + len * 2f)
            val c = when (i % 3) { 0 -> accent; 1 -> light; else -> lerp(accent, Color.White, 0.25f) }
            drawLine(Brush.verticalGradient(listOf(Color.Transparent, c.copy(alpha = 0.2f + p[1] * 0.45f)), y - len, y), Offset(x, y - len), Offset(x, y), (1f + p[2] * 1.4f) * u, cap = StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.5f), (0.8f + p[2]) * u, Offset(x, y)) }
    }
}
