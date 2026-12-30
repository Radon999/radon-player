package org.omarchy.music.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import org.omarchy.music.WindRules
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** 8.0: places. Each is a whole view along the bottom of the window (a beach with the waves coming up it, a city at
 *  night, a waterfall, a harbour…), made for the presets and scenes of 8.0. They take their colours from the look
 *  (so a scene from a cover colours them), or the colour you give them. Drawn by [drawFx6]. */
internal val PLACE_FX: List<LookFx.Fx> = listOf(
    LookFx.Fx("beach", "Beach", "A sandy beach along the bottom, the waves running up it and drawing back, leaving wet sand and foam", true),
    LookFx.Fx("sunsetsea", "Sunset over the sea", "The sun low over the water, its light a long shimmering path towards you", true),
    LookFx.Fx("metropolis", "City at night", "Rows of towers one behind the other, their windows lit and lights blinking on the tallest", true),
    LookFx.Fx("mesas", "Desert mesas", "Flat-topped rocks standing in the desert, layer behind layer"),
    LookFx.Fx("waterfall", "Waterfall", "Water falling down a cliff at one side into mist", true),
    LookFx.Fx("lake", "Mountain lake", "Still water along the bottom with the far shore's trees mirrored in it", true),
    LookFx.Fx("campfire", "Campfire", "A fire burning at the bottom, its sparks rising into the dark", true),
    LookFx.Fx("volcano", "Volcano", "A volcano glowing at its top, embers thrown up and lava running down its side", true),
    LookFx.Fx("meadow", "Rolling meadow", "Soft hills with long grass that sways, and bends over in the wind", true),
    LookFx.Fx("snowpeaks", "Snowy peaks", "Sharp mountains with snow on their tops, one range behind another"),
    LookFx.Fx("canyon", "Canyon", "Walls of layered rock rising at both sides, a river far below"),
    LookFx.Fx("harbour", "Harbour", "Boats at their moorings, their masts rocking on the water", true),
    LookFx.Fx("savanna", "Savanna", "A wide plain at dusk with flat-topped trees against a big low sun"),
    LookFx.Fx("bridge", "Suspension bridge", "A great bridge across the bottom, its cables strung with lights", true),
    LookFx.Fx("lavender", "Lavender fields", "Rows of flowers running off to the horizon, swaying a little", true),
    LookFx.Fx("torii", "Shrine gate", "A gate standing in still water, its reflection under it", true),
    LookFx.Fx("pier", "Pier", "A wooden pier running out over the water to a lamp at its end", true),
    LookFx.Fx("reeds", "Reeds", "Reeds and cattails along the bottom, swaying, and leaning in the wind", true),
)

private val FX6_KEYS: Set<String> = PLACE_FX.map { it.key }.toHashSet()

/** A ridge across the window: its height at x (0 to 1 across), from a few waves; the same every time for a seed. */
private fun ridge(x: Float, seed: Float, rough: Float = 1f): Float =
    (sin(x * 5.1f + seed * 9f) * 0.5f + sin(x * 11.3f + seed * 4f) * 0.27f * rough + sin(x * 23.7f + seed * 7f) * 0.12f * rough) * 0.5f + 0.5f

/** Everything under a line across the window filled: y(x) for x from 0 to 1. */
private fun DrawScope.fillUnder(brush: Brush, steps: Int = 60, y: (Float) -> Float) {
    val W = size.width; val H = size.height
    val p = Path(); p.moveTo(0f, H)
    for (i in 0..steps) { val x = i / steps.toFloat(); p.lineTo(x * W, y(x)) }
    p.lineTo(W, H); p.close()
    drawPath(p, brush)
}
private fun DrawScope.fillUnder(c: Color, steps: Int = 60, y: (Float) -> Float) = fillUnder(androidx.compose.ui.graphics.SolidColor(c), steps, y)

/** Draws k if it is one of [PLACE_FX] (true), else nothing (false). */
internal fun DrawScope.drawFx6(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>): Boolean {
    if (k !in FX6_KEYS) return false
    // (9.2.2) In parts: as one it was longer than the phone (or the PC) will ever compile, so every picture was worked out the slow way
    when (k) {
        "beach", "sunsetsea", "metropolis", "mesas", "waterfall" -> drawFx6Part1(k, t, s, accent, fg, bg, tint, together)
        "lake", "campfire", "volcano", "meadow", "snowpeaks", "canyon" -> drawFx6Part2(k, t, s, accent, fg, bg, tint, together)
        "harbour", "savanna", "bridge", "lavender", "torii" -> drawFx6Part3(k, t, s, accent, fg, bg, tint, together)
        "pier", "reeds" -> drawFx6Part4(k, t, s, accent, fg, bg, tint, together)
        else -> return false
    }
    return true
}

private fun DrawScope.drawFx6Part1(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    // A place's own colours leaning to the look's (a scene's cover colour), or mostly to the colour you gave it
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        // The owner's beach (8.0): the sea above, the sand below, and the waves running up the sand one after the
        // other and drawing back, each leaving the sand wet and a line of foam where it reached.
        "beach" -> {
            val sand = tone(Color(0xFFE2C79A), 0.18f); val wet = lerp(sand, Color(0xFF6B5A44), 0.45f)
            val sea = tone(Color(0xFF1F8FB0), 0.4f); val deep = lerp(sea, Color(0xFF062C44), 0.6f)
            val horizon = H * 0.56f; val shore = H * 0.8f
            // the sea, darker far out, with lines of swell coming in
            drawRect(Brush.verticalGradient(listOf(deep.copy(alpha = 0f), deep.copy(alpha = 0.85f), sea), horizon - H * 0.05f, shore), Offset(0f, horizon - H * 0.05f), Size(W, shore - horizon + H * 0.05f))
            for (j in 0 until 7) { val ph = wrap(j / 7f + t * 0.03f, 1f); val y = horizon + (shore - horizon) * ph * ph
                val p = Path(); p.moveTo(0f, y); var x = 0f
                while (x <= W) { p.lineTo(x, y + sin(x / W * (9f + j) + t * 0.5f + j * 2f) * (1f + ph * 4f) * u); x += 12f * u }
                drawPath(p, Color.White.copy(alpha = 0.05f + ph * 0.16f), style = Stroke((0.8f + ph * 1.8f) * u)) }
            // the sand: a gentle slope, lower at one side
            fun sandY(x: Float) = shore + (x - 0.5f) * H * 0.035f + sin(x * 7f) * 2f * u
            fillUnder(Brush.verticalGradient(listOf(lerp(sand, wet, 0.35f), sand), shore - H * 0.03f, H)) { sandY(it) - H * 0.012f }
            // three waves, each on its own beat: up the sand, a pause, and back
            for (j in 0 until 3) { val cyc = 7.5f + j * 1.7f; val ph = wrap(t / cyc + j * 0.37f, 1f)
                val reach = if (ph < 0.42f) sin(ph / 0.42f * PI.toFloat() / 2f) else cos((ph - 0.42f) / 0.58f * PI.toFloat() / 2f)
                val up = reach * H * (0.075f + j * 0.022f)
                fun front(x: Float) = sandY(x) + up + sin(x * 13f + j * 3f + t * 0.6f) * 3f * u + sin(x * 31f + j) * 1.5f * u
                // the wet sand it leaves as it draws back
                if (ph >= 0.42f) { val most = H * (0.075f + j * 0.022f) + 5f * u
                    val band = Path(); band.moveTo(0f, sandY(0f) - H * 0.012f)
                    for (i in 1..24) { val x = i / 24f; band.lineTo(x * W, sandY(x) - H * 0.012f) }
                    for (i in 24 downTo 0) { val x = i / 24f; band.lineTo(x * W, sandY(x) + most + sin(x * 13f + j * 3f) * 3f * u) }
                    band.close(); drawPath(band, wet.copy(alpha = 0.55f * (1f - (ph - 0.42f) / 0.58f * 0.7f))) }
                // the water itself, thin and clear at its edge
                val water = Path(); water.moveTo(0f, sandY(0f) - H * 0.02f)
                for (i in 0..48) { val x = i / 48f; water.lineTo(x * W, front(x)) }
                water.lineTo(W, sandY(1f) - H * 0.02f); water.close()
                drawPath(water, Brush.verticalGradient(listOf(sea.copy(alpha = 0.75f), lerp(sea, Color.White, 0.35f).copy(alpha = 0.4f)), shore - H * 0.02f, shore + up + 4f * u))
                // its foam: a bright ragged line at the front, and bubbles breaking up behind it
                val foam = Path(); foam.moveTo(0f, front(0f))
                for (i in 1..48) { val x = i / 48f; foam.lineTo(x * W, front(x)) }
                drawPath(foam, Color.White.copy(alpha = 0.55f + 0.35f * reach), style = Stroke((2.2f + reach * 2.4f) * u, cap = StrokeCap.Round))
                for (i in 0 until 26) { val q = s[(i * 5 + j * 41) % 200]
                    val x = q[0]; val back = q[1] * H * 0.03f * (0.3f + reach)
                    drawCircle(Color.White.copy(alpha = (0.5f - q[1] * 0.4f) * (0.4f + reach * 0.6f)), (0.9f + q[2] * 1.8f) * u, Offset(x * W, front(x) + back)) }
            }
            // shells and pebbles on the dry sand
            for (i in 0 until 14) { val q = s[i + 150]
                val x = q[0] * W; val y = sandY(q[0]) + H * (0.12f + q[1] * 0.07f)
                if (y < H) drawOval(lerp(sand, if (i % 3 == 0) Color.White else Color(0xFF7A6248), 0.5f).copy(alpha = 0.7f), Offset(x, y), Size((3f + q[2] * 4f) * u, (2f + q[3] * 2f) * u)) }
        }
        "sunsetsea" -> {
            val sun = tone(Color(0xFFFFB347), 0.25f); val sea = tone(Color(0xFF27506B), 0.4f)
            val horizon = H * 0.66f; val cx = W * 0.5f; val r = m * 0.16f
            val sunY = horizon - r * 0.35f
            // the glow round it, then the sun itself, half under the horizon
            drawCircle(Brush.radialGradient(listOf(sun.copy(alpha = 0.45f), sun.copy(alpha = 0.12f), Color.Transparent), Offset(cx, sunY), r * 4.2f), r * 4.2f, Offset(cx, sunY))
            drawCircle(Brush.verticalGradient(listOf(lerp(sun, Color.White, 0.5f), sun, lerp(sun, Color(0xFFE0522D), 0.5f)), sunY - r, sunY + r), r, Offset(cx, sunY))
            // the sea over its lower half
            drawRect(Brush.verticalGradient(listOf(lerp(sea, sun, 0.35f), sea, lerp(sea, Color.Black, 0.55f)), horizon, H), Offset(0f, horizon), Size(W, H - horizon))
            // the path of light on the water: short bright strokes, wider towards you, each flickering
            for (i in 0 until 46) { val q = s[i + 40]
                val d = (i + q[1]) / 46f; val y = horizon + (H - horizon) * d
                val half = (r * 0.35f + d * W * 0.2f) * (0.4f + q[2] * 0.6f)
                val x = cx + (q[0] - 0.5f) * (r * 0.9f + d * W * 0.34f) + sin(t * (0.7f + q[3]) + i) * 4f * u
                val a = (0.22f + 0.5f * (0.5f + 0.5f * sin(t * (1.1f + q[2] * 1.5f) + q[3] * tau))) * (1f - d * 0.35f)
                drawLine(lerp(sun, Color.White, 0.45f).copy(alpha = a), Offset(x - half, y), Offset(x + half, y), (1f + d * 2.2f) * u, cap = StrokeCap.Round) }
        }
        "metropolis" -> {
            val glow = tone(Color(0xFFFFD27A), 0.3f)
            // three rows of towers, the far ones paler and lower; the same city every time
            for (row in 0 until 3) { val base = H * (0.6f + row * 0.06f); val body = lerp(dark, accent, 0.22f - row * 0.07f).copy(alpha = 0.72f + row * 0.13f)
                var x = -W * 0.02f; var i = 0
                while (x < W) { val q = s[(row * 53 + i * 3) % 200]
                    val bw = (W * 0.045f + q[0] * W * 0.07f).coerceAtLeast(26f * u); val top = base - H * (0.06f + q[1] * (0.3f - row * 0.06f))
                    drawRect(body, Offset(x, top), Size(bw, H - top))
                    // a mast with a blinking light on the tall ones
                    if (q[1] > 0.72f) { drawLine(body, Offset(x + bw / 2f, top), Offset(x + bw / 2f, top - 16f * u), 1.5f * u)
                        if (sin(t * 2.2f + q[3] * tau) > 0.2f) drawCircle(Color(0xFFFF4D4D), 2f * u, Offset(x + bw / 2f, top - 16f * u)) }
                    // its windows: most dark, some lit, a few switching on and off slowly
                    val cw = (bw / 5f).coerceAtLeast(5f * u); val ch = cw * 1.25f
                    var wy = top + ch * 0.6f; var r = 0
                    while (wy < H - ch) { var wx = x + cw * 0.5f; var c = 0
                        while (wx < x + bw - cw * 0.6f) { val wq = s[(i * 17 + r * 7 + c * 13 + row * 29) % 200]
                            val lit = wq[2] > 0.56f && (wq[3] < 0.85f || sin(t * 0.25f + wq[0] * tau) > 0f)
                            if (lit) drawRect(glow.copy(alpha = (0.35f + wq[1] * 0.5f) * (0.55f + row * 0.2f)), Offset(wx, wy), Size(cw * 0.5f, ch * 0.5f))
                            wx += cw; c++ }
                        wy += ch; r++ }
                    x += bw + q[2] * 6f * u; i++ }
            }
            // the glow of the streets along the bottom
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, glow.copy(alpha = 0.22f)), H * 0.82f, H), Offset(0f, H * 0.82f), Size(W, H * 0.18f))
        }
        "mesas" -> {
            val rock = tone(Color(0xFFC0623A), 0.3f)
            for (row in 0 until 3) { val c = lerp(lerp(rock, Color(0xFFF0C9A0), 0.45f - row * 0.2f), Color.Black, row * 0.16f).copy(alpha = 0.6f + row * 0.18f)
                val base = H * (0.72f + row * 0.07f)
                // flat tops with steep sides: a ridge squared off into steps
                fillUnder(c, 90) { x -> val h = ridge(x + row * 0.31f, row + 1.3f, 0.4f)
                    val step = if (h > 0.62f) 1f else if (h > 0.45f) 0.45f else 0.08f
                    base - step * H * (0.2f - row * 0.04f) - h * H * 0.015f }
            }
            // strata: faint lines across the nearest rock
            for (j in 0 until 5) drawLine(Color.Black.copy(alpha = 0.08f), Offset(0f, H * (0.84f + j * 0.03f)), Offset(W, H * (0.84f + j * 0.03f)), 1f * u)
        }
        "waterfall" -> {
            val water = tone(Color(0xFFBEE6F2), 0.25f); val rock = lerp(dark, accent, 0.12f)
            val left = W * 0.06f; val fw = (W * 0.2f).coerceAtLeast(60f * u); val top = H * 0.16f; val pool = H * 0.86f
            // the cliff it falls from, and the rock beside it
            drawRect(rock.copy(alpha = 0.85f), Offset(0f, top - 10f * u), Size(left + fw + W * 0.05f, H))
            fillUnder(rock.copy(alpha = 0.9f), 40) { x -> if (x < (left + fw) / W + 0.06f) top - 10f * u else pool + sin(x * 14f) * 5f * u }
            // the falling water: streaks sliding down, some brighter
            drawRect(Brush.verticalGradient(listOf(water.copy(alpha = 0.75f), water.copy(alpha = 0.5f)), top, pool), Offset(left, top), Size(fw, pool - top))
            for (i in 0 until 34) { val q = s[i + 60]
                val x = left + q[0] * fw; val len = (pool - top) * (0.12f + q[2] * 0.25f)
                val y = top + wrap(q[1] * (pool - top) + t * (150f + q[3] * 170f) * u, pool - top)
                drawLine(Color.White.copy(alpha = 0.25f + q[3] * 0.4f), Offset(x, y), Offset(x, (y + len).coerceAtMost(pool)), (1f + q[2] * 2f) * u, cap = StrokeCap.Round) }
            // the mist where it lands, rolling out over the pool
            for (i in 0 until 12) { val q = s[i + 100]
                val x = left + fw * 0.5f + (q[0] - 0.3f) * fw * 2.2f + sin(t * 0.4f + q[3] * tau) * 12f * u
                val r = (26f + q[2] * 44f) * u * (0.8f + 0.2f * sin(t * 0.7f + q[1] * tau))
                glowDot(Color.White.copy(alpha = 0.22f), r, Offset(x, pool)) }
            drawRect(Brush.verticalGradient(listOf(water.copy(alpha = 0.45f), lerp(water, Color.Black, 0.5f).copy(alpha = 0.6f)), pool, H), Offset(0f, pool), Size(W, H - pool))
        }
    }
}

private fun DrawScope.drawFx6Part2(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    // A place's own colours leaning to the look's (a scene's cover colour), or mostly to the colour you gave it
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "lake" -> {
            val water = tone(Color(0xFF3C6E8A), 0.4f); val trees = lerp(dark, tone(Color(0xFF1E3B2C), 0.25f), 0.7f)
            val shore = H * 0.7f
            // the far shore: hills, then a line of pointed trees along the water
            fillUnder(lerp(trees, accent, 0.25f).copy(alpha = 0.55f), 60) { x -> shore - H * 0.05f - ridge(x, 2.2f, 0.5f) * H * 0.13f }
            fillUnder(trees.copy(alpha = 0.92f), 160) { x -> shore - H * 0.012f - abs(sin(x * 90f + sin(x * 13f) * 2f)) * H * (0.03f + ridge(x, 5f) * 0.035f) }
            // the water, and the shore mirrored in it, broken by ripples
            drawRect(Brush.verticalGradient(listOf(lerp(water, Color.White, 0.18f), water, lerp(water, Color.Black, 0.5f)), shore, H), Offset(0f, shore), Size(W, H - shore))
            for (j in 0 until 16) { val d = j / 16f; val y = shore + (H - shore) * d * 0.55f
                val p = Path(); p.moveTo(0f, y); var x = 0f
                while (x <= W) { val xx = x / W
                    val h = abs(sin(xx * 90f + sin(xx * 13f) * 2f)) * H * (0.03f + ridge(xx, 5f) * 0.035f) * (1f - d)
                    p.lineTo(x + sin(t * 0.8f + j * 1.3f + xx * 20f) * 3f * u * (0.4f + d), y + h * 0.15f); x += 10f * u }
                drawPath(p, trees.copy(alpha = 0.32f * (1f - d)), style = Stroke(H * 0.012f)) }
            for (i in 0 until 22) { val q = s[i + 20]
                val y = shore + (0.08f + q[1] * 0.9f) * (H - shore); val half = (10f + q[2] * 40f) * u
                val x = wrap(q[0] * W + t * (3f + q[3] * 5f) * u, W)
                drawLine(Color.White.copy(alpha = 0.06f + q[3] * 0.12f), Offset(x - half, y), Offset(x + half, y), 1f * u, cap = StrokeCap.Round) }
        }
        "campfire" -> {
            val fire = tone(Color(0xFFFF8A2A), 0.25f); val cx = W * 0.5f; val ground = H * 0.93f; val fw = m * 0.16f
            // its light on the ground and in the air round it
            val flick = 0.85f + 0.15f * sin(t * 9f) * sin(t * 5.3f)
            drawCircle(Brush.radialGradient(listOf(fire.copy(alpha = 0.34f * flick), fire.copy(alpha = 0.08f), Color.Transparent), Offset(cx, ground - fw * 0.5f), m * 0.75f), m * 0.75f, Offset(cx, ground - fw * 0.5f))
            fillUnder(dark.copy(alpha = 0.9f), 40) { x -> ground + sin(x * 9f) * 3f * u }
            // the logs, crossed
            drawLine(Color(0xFF3B2416), Offset(cx - fw * 0.75f, ground + 3f * u), Offset(cx + fw * 0.6f, ground - fw * 0.16f), fw * 0.15f, cap = StrokeCap.Round)
            drawLine(Color(0xFF4A2D1B), Offset(cx + fw * 0.75f, ground + 3f * u), Offset(cx - fw * 0.6f, ground - fw * 0.16f), fw * 0.15f, cap = StrokeCap.Round)
            // the flames: tongues that lick up and lean, the inner ones brighter
            for (layer in 0 until 3) { val col = when (layer) { 0 -> lerp(fire, Color(0xFFC0281A), 0.5f); 1 -> fire; else -> lerp(fire, Color(0xFFFFF3B0), 0.7f) }
                val wd = fw * (0.9f - layer * 0.24f); val ht = fw * (1.9f - layer * 0.5f)
                for (i in 0 until 5) { val q = s[i + layer * 9 + 30]
                    val bx = cx + (i - 2f) / 2f * wd * 0.5f; val hh = ht * (0.55f + 0.45f * abs(sin(t * (2.2f + q[2] * 2.5f) + q[3] * tau))) * (1f - abs(i - 2f) * 0.2f)
                    val sway = sin(t * (3f + q[1] * 2f) + q[0] * tau) * wd * 0.16f + g * wd * 0.7f
                    val p = Path(); p.moveTo(bx - wd * 0.22f, ground - fw * 0.1f)
                    p.quadraticTo(bx - wd * 0.26f + sway * 0.4f, ground - hh * 0.55f, bx + sway, ground - hh)
                    p.quadraticTo(bx + wd * 0.26f + sway * 0.4f, ground - hh * 0.55f, bx + wd * 0.22f, ground - fw * 0.1f); p.close()
                    drawPath(p, col.copy(alpha = 0.6f + layer * 0.12f)) } }
            // sparks carried up, winking out
            for (i in 0 until 26) { val q = s[i + 110]
                val cyc = 3.5f + q[2] * 4f; val ph = wrap(t / cyc + q[3], 1f); val age = ph * cyc
                val x = cx + (q[0] - 0.5f) * fw * 1.2f + sin(age * (1.5f + q[1] * 2f) + q[3] * 9f) * 16f * u * ph + windPush(windy, t, age, 0.5f)
                val y = ground - fw * 0.6f - ph * H * (0.3f + q[1] * 0.35f)
                drawCircle(lerp(fire, Color(0xFFFFE9A8), q[2]).copy(alpha = (1f - ph) * 0.9f), (1f + q[2] * 1.4f) * u, Offset(x, y)) }
        }
        "volcano" -> {
            val lava = tone(Color(0xFFFF5A1F), 0.25f); val cx = W * 0.56f; val peak = H * 0.5f; val base = H * 0.96f
            val half = (W * 0.46f).coerceAtLeast(m * 0.5f); val crater = half * 0.13f
            glowDot(lava.copy(alpha = 0.4f + 0.1f * sin(t * 1.7f)), m * 0.45f, Offset(cx, peak))
            val cone = Path(); cone.moveTo(cx - half, H); cone.quadraticTo(cx - half * 0.4f, base - (base - peak) * 0.62f, cx - crater, peak)
            cone.quadraticTo(cx, peak + crater * 0.5f, cx + crater, peak)
            cone.quadraticTo(cx + half * 0.4f, base - (base - peak) * 0.62f, cx + half, H); cone.close()
            drawPath(cone, Brush.verticalGradient(listOf(lerp(dark, lava, 0.25f), dark), peak, H))
            // lava running down from the lip, a slow bright thread that pulses
            for (j in 0 until 3) { val q = s[j + 12]; val dir = if (j == 1) -1f else 1f
                val p = Path(); p.moveTo(cx + dir * crater * (0.3f + q[0] * 0.5f), peak + crater * 0.3f)
                for (i in 1..10) { val d = i / 10f
                    p.lineTo(cx + dir * (crater * 0.5f + d * half * (0.3f + q[1] * 0.35f)) + sin(d * 9f + q[3] * 9f) * 5f * u, peak + crater * 0.3f + d * (base - peak) * (0.5f + q[2] * 0.4f)) }
                drawPath(p, Brush.verticalGradient(listOf(lerp(lava, Color(0xFFFFE08A), 0.6f), lava.copy(alpha = 0.5f + 0.3f * sin(t * 0.9f + j)), Color.Transparent), peak, base),
                    style = Stroke((3f - j * 0.6f) * u, cap = StrokeCap.Round)) }
            // embers thrown up out of the crater, falling back in an arc
            for (i in 0 until 30) { val q = s[i + 70]
                val cyc = 2.6f + q[2] * 2.8f; val ph = wrap(t / cyc + q[3], 1f)
                val vx = (q[0] - 0.5f) * half * 1.1f; val up = m * (0.22f + q[1] * 0.3f)
                val x = cx + vx * ph + windPush(windy, t, ph * cyc, 0.3f); val y = peak - up * (4f * ph * (1f - ph)) + ph * ph * m * 0.12f
                drawCircle(lerp(lava, Color(0xFFFFE08A), q[2]).copy(alpha = (1f - ph) * 0.95f), (1.2f + q[2] * 1.6f) * u, Offset(x, y)) }
        }
        "meadow" -> {
            val grass = tone(Color(0xFF5FA34A), 0.3f)
            for (row in 0 until 3) { val c = lerp(lerp(grass, Color.White, 0.3f - row * 0.13f), Color.Black, row * 0.1f)
                val base = H * (0.76f + row * 0.07f)
                fun hill(x: Float) = base - ridge(x + row * 0.4f, row + 0.7f, 0.25f) * H * 0.09f
                fillUnder(c.copy(alpha = 0.7f + row * 0.13f), 60) { hill(it) }
                // the long grass on each hill's crest: blades that sway, and lie over in a gust
                val n = (W / (7f * u)).toInt().coerceIn(40, 260)
                for (i in 0 until n) { val q = s[(i * 7 + row * 67) % 200]; val x = (i + q[0]) / n
                    val bl = (9f + q[1] * 14f) * u * (0.7f + row * 0.3f)
                    val lean = sin(t * (0.9f + q[2] * 0.6f) + x * 16f + row) * 0.25f + g * (0.9f + q[3] * 0.5f)
                    drawLine(lerp(c, if (i % 9 == 0) Color(0xFFFFF0A0) else Color.White, 0.18f + q[3] * 0.2f).copy(alpha = 0.85f),
                        Offset(x * W, hill(x) + 2f * u), Offset(x * W + sin(lean) * bl, hill(x) - cos(lean) * bl), (1f + row * 0.3f) * u, cap = StrokeCap.Round) }
            }
        }
        "snowpeaks" -> {
            val rock = tone(Color(0xFF51607A), 0.35f)
            for (row in 0 until 3) { val base = H * (0.68f + row * 0.1f); val c = lerp(lerp(rock, Color.White, 0.45f - row * 0.2f), Color.Black, row * 0.12f)
                // sharp peaks: a zigzag whose points are the summits
                fun y(x: Float): Float { val z = (x * (4.5f + row * 1.5f) + row * 0.37f); val f = abs(z - kotlin.math.floor(z) - 0.5f) * 2f
                    return base - (1f - f) * H * (0.26f - row * 0.06f) * (0.55f + 0.45f * ridge(kotlin.math.floor(z) * 0.21f, row + 3f)) }
                fillUnder(c.copy(alpha = 0.72f + row * 0.13f), 180) { y(it) }
                // the snow on each: everything above a line partway down, drawn as a paler cap with a ragged lower edge
                val cap = Path(); var started = false
                for (i in 0..180) { val x = i / 180f; val yy = y(x); val line = base - H * (0.26f - row * 0.06f) * 0.55f + sin(x * 70f) * 5f * u
                    if (yy < line) { if (!started) { cap.moveTo(x * W, yy); started = true } else cap.lineTo(x * W, yy) }
                    else if (started) started = false }
                if (row < 2) drawPath(cap, Color.White.copy(alpha = 0.5f - row * 0.18f), style = Stroke(H * 0.02f, cap = StrokeCap.Round))
            }
        }
        "canyon" -> {
            val rock = tone(Color(0xFFB5532E), 0.3f)
            // the two walls, in bands of rock lighter and darker, stepping in towards the bottom
            for (side in 0..1) for (band in 0 until 7) { val d = band / 7f
                val wIn = W * (0.34f - d * 0.2f) + sin(band * 2.3f + side) * W * 0.02f
                val y0 = H * (0.3f + d * 0.6f); val c = lerp(lerp(rock, Color(0xFFF2C79A), if (band % 2 == 0) 0.3f else 0.08f), Color.Black, 0.1f + d * 0.25f)
                val p = Path()
                if (side == 0) { p.moveTo(0f, y0 - H * 0.1f); p.lineTo(wIn, y0); p.lineTo(wIn * 0.9f, H); p.lineTo(0f, H) }
                else { p.moveTo(W, y0 - H * 0.1f); p.lineTo(W - wIn, y0); p.lineTo(W - wIn * 0.9f, H); p.lineTo(W, H) }
                p.close(); drawPath(p, c.copy(alpha = 0.88f)) }
            // the river far below, a thread of light
            val river = Path(); river.moveTo(W * 0.5f, H * 0.9f)
            for (i in 1..12) river.lineTo(W * (0.5f + sin(i * 1.1f) * 0.05f), H * 0.9f + i / 12f * H * 0.1f)
            drawPath(river, lerp(accent, Color.White, 0.6f).copy(alpha = 0.5f), style = Stroke(3f * u, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawFx6Part3(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    // A place's own colours leaning to the look's (a scene's cover colour), or mostly to the colour you gave it
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "harbour" -> {
            val water = tone(Color(0xFF244C63), 0.4f); val line = H * 0.84f
            drawRect(Brush.verticalGradient(listOf(lerp(water, Color.White, 0.14f), lerp(water, Color.Black, 0.5f)), line, H), Offset(0f, line), Size(W, H - line))
            val n = (W / (110f * u)).toInt().coerceIn(3, 9)
            for (i in 0 until n) { val q = s[i * 11 + 5]
                val x = (i + 0.2f + q[0] * 0.6f) / n * W; val bob = sin(t * (0.7f + q[1] * 0.5f) + q[3] * tau)
                val y = line + bob * 2.5f * u; val hw = (18f + q[2] * 20f) * u; val lean = bob * 0.05f + g * 0.07f
                val hull = Path(); hull.moveTo(x - hw, y - 5f * u); hull.lineTo(x + hw * 1.15f, y - 5f * u); hull.lineTo(x + hw * 0.8f, y + 4f * u); hull.lineTo(x - hw * 0.8f, y + 4f * u); hull.close()
                drawPath(hull, lerp(dark, if (i % 2 == 0) accent else fg, 0.3f))
                val mh = hw * (2.4f + q[3] * 1.4f); val tip = Offset(x + sin(lean) * mh, y - 5f * u - cos(lean) * mh)
                drawLine(lerp(dark, fg, 0.45f), Offset(x, y - 5f * u), tip, 1.6f * u)
                drawLine(lerp(dark, fg, 0.3f), tip, Offset(x - hw * 0.9f, y - 6f * u), 0.8f * u); drawLine(lerp(dark, fg, 0.3f), tip, Offset(x + hw, y - 6f * u), 0.8f * u)
                if (i % 3 == 0) drawCircle(Color(0xFFFFE08A).copy(alpha = 0.6f + 0.4f * sin(t * 1.3f + i)), 2f * u, tip)
                // the mast mirrored in the water, in pieces
                for (j in 0 until 5) drawLine(lerp(dark, fg, 0.4f).copy(alpha = 0.3f - j * 0.05f), Offset(x + sin(t * 1.4f + j + i) * 3f * u, y + (8f + j * 9f) * u), Offset(x + sin(t * 1.4f + j + i) * 3f * u, y + (13f + j * 9f) * u), 1.4f * u) }
            for (i in 0 until 20) { val q = s[i + 130]
                val y = line + (0.1f + q[1] * 0.9f) * (H - line); val half = (8f + q[2] * 26f) * u; val x = wrap(q[0] * W + t * (4f + q[3] * 4f) * u, W)
                drawLine(Color.White.copy(alpha = 0.07f + q[3] * 0.1f), Offset(x - half, y), Offset(x + half, y), 1f * u, cap = StrokeCap.Round) }
        }
        "savanna" -> {
            val sun = tone(Color(0xFFFFA23A), 0.25f); val land = lerp(dark, tone(Color(0xFF4A2A14), 0.2f), 0.6f); val ground = H * 0.82f
            val sc = Offset(W * 0.5f, ground - m * 0.05f); val r = m * 0.24f
            glowDot(sun.copy(alpha = 0.4f), r * 2.6f, sc)
            drawCircle(Brush.verticalGradient(listOf(lerp(sun, Color.White, 0.35f), sun, lerp(sun, Color(0xFFD9442A), 0.6f)), sc.y - r, sc.y + r), r, sc)
            fillUnder(land, 50) { x -> ground + sin(x * 6f) * 4f * u }
            // acacias: a thin leaning trunk, a few branches, and a wide flat crown
            val n = (W / (190f * u)).toInt().coerceIn(2, 6)
            for (i in 0 until n) { val q = s[i * 13 + 9]
                val x = (i + 0.25f + q[0] * 0.5f) / n * W; val th = m * (0.14f + q[1] * 0.1f); val lean = (q[2] - 0.5f) * th * 0.3f
                drawLine(land, Offset(x, ground + 3f * u), Offset(x + lean, ground - th), th * 0.06f, cap = StrokeCap.Round)
                for (b in -1..1) drawLine(land, Offset(x + lean * 0.7f, ground - th * 0.7f), Offset(x + lean + b * th * 0.36f, ground - th * 1.02f), th * 0.03f, cap = StrokeCap.Round)
                drawOval(land, Offset(x + lean - th * 0.62f, ground - th * 1.16f), Size(th * 1.24f, th * 0.22f))
                drawOval(land, Offset(x + lean - th * 0.4f, ground - th * 1.24f), Size(th * 0.8f, th * 0.16f)) }
        }
        "bridge" -> {
            val steel = lerp(dark, tone(Color(0xFFB43C2E), 0.35f), 0.75f); val light = Color(0xFFFFE6A0)
            val deck = H * 0.8f; val towerTop = H * 0.5f; val t1 = W * 0.26f; val t2 = W * 0.74f
            // the water under it
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, lerp(dark, accent, 0.2f).copy(alpha = 0.7f)), deck, H), Offset(0f, deck), Size(W, H - deck))
            // the main cables: one sweep from end to end over the two towers, and the hangers down from it
            fun cable(x: Float): Float { val a = x / W
                return when { a < 0.26f -> { val d = a / 0.26f; deck - (deck - towerTop) * d * d }
                    a > 0.74f -> { val d = (1f - a) / 0.26f; deck - (deck - towerTop) * d * d }
                    else -> { val d = (a - 0.5f) / 0.24f; deck - H * 0.04f - (deck - H * 0.04f - towerTop) * d * d } } }
            val p = Path(); p.moveTo(0f, cable(0f)); var x = 0f
            while (x <= W) { p.lineTo(x, cable(x)); x += 6f * u }
            drawPath(p, steel, style = Stroke(2.6f * u))
            x = 0f; var i = 0
            while (x <= W) { drawLine(steel.copy(alpha = 0.7f), Offset(x, cable(x)), Offset(x, deck), 0.9f * u)
                // a light on each hanger, coming on one after the other along the bridge
                val a = 0.45f + 0.55f * (0.5f + 0.5f * sin(t * 1.4f - i * 0.35f))
                drawCircle(light.copy(alpha = a), 1.7f * u, Offset(x, cable(x)))
                x += 16f * u; i++ }
            for (tx in listOf(t1, t2)) { drawRect(steel, Offset(tx - 5f * u, towerTop - 8f * u), Size(10f * u, H - towerTop + 8f * u))
                drawCircle(Color(0xFFFF4D4D).copy(alpha = if (sin(t * 2f) > 0f) 0.95f else 0.25f), 2.4f * u, Offset(tx, towerTop - 11f * u)) }
            drawRect(steel, Offset(0f, deck), Size(W, 5f * u))
            // the lights mirrored in the water
            for (j in 0 until 24) { val q = s[j + 80]
                val xx = q[0] * W; val y = deck + 10f * u + q[1] * (H - deck - 12f * u)
                drawLine(light.copy(alpha = 0.1f + 0.14f * (0.5f + 0.5f * sin(t * (1f + q[2]) + q[3] * tau))), Offset(xx - 7f * u, y), Offset(xx + 7f * u, y), 1.1f * u, cap = StrokeCap.Round) }
        }
        "lavender" -> {
            val flower = tone(Color(0xFF8E6BD1), 0.4f); val leaf = lerp(Color(0xFF2E5B3A), dark, 0.3f); val horizon = H * 0.66f
            fillUnder(lerp(leaf, Color.Black, 0.2f).copy(alpha = 0.9f), 30) { horizon }
            // the rows: wedges running from the bottom edge to one point on the horizon, flowers thick on each
            val rows = 11; val vx = W * 0.5f
            for (r in 0 until rows) { val a = (r - (rows - 1) / 2f) / (rows / 2f)
                val x0 = vx + a * W * 0.9f; val x1 = vx + (a + 2f / rows * 0.7f) * W * 0.9f
                val wedge = Path(); wedge.moveTo(vx, horizon); wedge.lineTo(x0, H); wedge.lineTo(x1, H); wedge.close()
                drawPath(wedge, Brush.verticalGradient(listOf(lerp(flower, Color.White, 0.2f).copy(alpha = 0.55f), flower), horizon, H))
                for (i in 0 until 26) { val q = s[(r * 19 + i * 3) % 200]; val d = (i + q[1]) / 26f; val dd = d * d
                    val cx = vx + (((x0 + x1) / 2f) - vx) * dd + (q[0] - 0.5f) * (x1 - x0) * dd
                    val y = horizon + (H - horizon) * dd; val sz = (1.5f + dd * 7f) * u
                    val sway = sin(t * (0.8f + q[2] * 0.6f) + q[3] * tau + d * 6f) * sz * 0.4f + g * sz * (2.6f + q[2] * 0.8f)   // (8.1) the wind lays the rows over
                    drawLine(lerp(flower, Color.White, 0.25f + q[3] * 0.3f), Offset(cx, y), Offset(cx + sway, y - sz * 2.2f), sz * 0.55f, cap = StrokeCap.Round) } }
        }
        "torii" -> {
            val red = tone(Color(0xFFD23A2A), 0.3f); val water = lerp(dark, accent, 0.25f); val line = H * 0.8f
            val cx = W * 0.5f; val gw = m * 0.34f; val gh = m * 0.32f; val post = gw * 0.085f
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, water.copy(alpha = 0.8f)), line - H * 0.02f, H), Offset(0f, line - H * 0.02f), Size(W, H - line + H * 0.02f))
            fun gate(yBase: Float, dir: Float, alpha: Float) {
                val c = red.copy(alpha = alpha); val top = yBase - dir * gh
                for (sx in listOf(-1f, 1f)) drawLine(c, Offset(cx + sx * gw * 0.36f, yBase), Offset(cx + sx * gw * 0.32f, top + dir * gh * 0.06f), post, cap = StrokeCap.Butt)
                // the two beams: the upper one long, lifting at its ends
                val beam = Path(); beam.moveTo(cx - gw * 0.62f, top - dir * gh * 0.05f); beam.quadraticTo(cx, top + dir * gh * 0.07f, cx + gw * 0.62f, top - dir * gh * 0.05f)
                drawPath(beam, c, style = Stroke(post * 1.25f, cap = StrokeCap.Butt))
                drawLine(c, Offset(cx - gw * 0.46f, top + dir * gh * 0.24f), Offset(cx + gw * 0.46f, top + dir * gh * 0.24f), post * 0.8f)
                drawLine(c, Offset(cx, top + dir * gh * 0.05f), Offset(cx, top + dir * gh * 0.24f), post * 0.7f)
            }
            gate(line, 1f, 0.95f)
            // its reflection: the same gate downwards, fainter, trembling
            gate(line + 2f * u + sin(t * 1.1f) * 1.5f * u, -0.82f, 0.28f)
            for (i in 0 until 18) { val q = s[i + 90]
                val y = line + (0.08f + q[1] * 0.9f) * (H - line); val half = (10f + q[2] * 30f) * u; val x = wrap(q[0] * W + t * (3f + q[3] * 4f) * u, W)
                drawLine(Color.White.copy(alpha = 0.06f + q[3] * 0.1f), Offset(x - half, y), Offset(x + half, y), 1f * u, cap = StrokeCap.Round) }
        }
    }
}

private fun DrawScope.drawFx6Part4(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    // A place's own colours leaning to the look's (a scene's cover colour), or mostly to the colour you gave it
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "pier" -> {
            val wood = lerp(dark, tone(Color(0xFF8A6238), 0.2f), 0.7f); val water = tone(Color(0xFF2B5A75), 0.4f); val horizon = H * 0.7f
            drawRect(Brush.verticalGradient(listOf(lerp(water, Color.White, 0.2f).copy(alpha = 0.8f), lerp(water, Color.Black, 0.5f)), horizon, H), Offset(0f, horizon), Size(W, H - horizon))
            // the deck, seen from its near end: wide at the bottom, narrowing to its end out on the water
            val endX = W * 0.5f; val endY = horizon + (H - horizon) * 0.12f; val nearHalf = (W * 0.3f).coerceAtMost(m * 0.5f); val endHalf = nearHalf * 0.12f
            val deck = Path(); deck.moveTo(endX - endHalf, endY); deck.lineTo(endX + endHalf, endY); deck.lineTo(endX + nearHalf, H); deck.lineTo(endX - nearHalf, H); deck.close()
            drawPath(deck, Brush.verticalGradient(listOf(lerp(wood, Color.White, 0.12f), wood), endY, H))
            // its planks, closer together the further off, and the posts along both sides
            for (i in 1..14) { val d = (i / 14f); val dd = d * d; val y = endY + (H - endY) * dd; val half = endHalf + (nearHalf - endHalf) * dd
                drawLine(Color.Black.copy(alpha = 0.22f), Offset(endX - half, y), Offset(endX + half, y), (0.6f + dd * 1.6f) * u)
                if (i % 3 == 0) for (sx in listOf(-1f, 1f)) drawLine(lerp(wood, Color.Black, 0.3f), Offset(endX + sx * half, y), Offset(endX + sx * half, y - (6f + dd * 34f) * u), (1.2f + dd * 4f) * u, cap = StrokeCap.Round) }
            // the lamp at the end, and its light on the water
            val lamp = Offset(endX, endY - 20f * u); val a = 0.8f + 0.2f * sin(t * 1.6f)
            drawLine(lerp(wood, Color.Black, 0.3f), Offset(endX, endY), lamp, 1.6f * u)
            glowDot(Color(0xFFFFE9A8).copy(alpha = 0.55f * a), 46f * u, lamp)
            drawCircle(Color(0xFFFFF3C4), 2.6f * u, lamp)
            for (i in 0 until 20) { val q = s[i + 140]
                val y = horizon + (0.05f + q[1] * 0.9f) * (H - horizon); val half = (8f + q[2] * 30f) * u; val x = wrap(q[0] * W + t * (3f + q[3] * 4f) * u, W)
                if (abs(x - endX) > nearHalf * ((y - endY) / (H - endY)).coerceIn(0f, 1f) + half) drawLine(Color.White.copy(alpha = 0.07f + q[3] * 0.11f), Offset(x - half, y), Offset(x + half, y), 1f * u, cap = StrokeCap.Round) }
        }
        "reeds" -> {
            val reed = lerp(dark, tone(Color(0xFF6B8A3A), 0.25f), 0.65f)
            val n = (W / (11f * u)).toInt().coerceIn(30, 170)
            for (i in 0 until n) { val q = s[(i * 3 + 17) % 200]
                val x = (i + q[0]) / n * W; val h = H * (0.1f + q[1] * 0.2f)
                val lean = sin(t * (0.6f + q[2] * 0.5f) + q[3] * tau + x / W * 5f) * 0.12f + g * (0.5f + q[3] * 0.4f)
                val tip = Offset(x + sin(lean) * h, H - cos(lean) * h); val mid = Offset(x + sin(lean) * h * 0.25f, H - h * 0.55f)
                val p = Path(); p.moveTo(x, H); p.quadraticTo(mid.x, mid.y, tip.x, tip.y)
                drawPath(p, reed.copy(alpha = 0.75f + q[2] * 0.25f), style = Stroke((1.3f + q[1] * 1.3f) * u, cap = StrokeCap.Round))
                // every fourth one a cattail: a brown head near its tip
                if (i % 4 == 0) drawLine(lerp(Color(0xFF5A3A22), dark, 0.2f), Offset(lerpF(mid.x, tip.x, 0.55f), lerpF(mid.y, tip.y, 0.55f)), Offset(lerpF(mid.x, tip.x, 0.9f), lerpF(mid.y, tip.y, 0.9f)), 4.2f * u, cap = StrokeCap.Round) }
        }
    }
}

internal fun lerpF(a: Float, b: Float, f: Float) = a + (b - a) * f
