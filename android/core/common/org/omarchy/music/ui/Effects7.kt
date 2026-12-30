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

/** 8.0: nights out and things to see. A fairground wheel, a mirror ball, a laser show, a crowd at a concert,
 *  fireworks, a dance floor, and quieter ones (sailing boats, a rainbow, light on a pool's floor, a castle…). Made for
 *  the energy scenes and the presets of 8.0; none of them needs the music to move. Drawn by [drawFx7]. */
internal val NIGHT_FX: List<LookFx.Fx> = listOf(
    LookFx.Fx("ferris", "Ferris wheel", "A fairground wheel turning slowly, lights along its rim and spokes", true),
    LookFx.Fx("mirrorball", "Mirror ball", "A mirror ball turning at the top, throwing spots of light that sweep the room", true),
    LookFx.Fx("lasershow", "Laser show", "Fans of thin beams sweeping up from the bottom corners", true),
    LookFx.Fx("neonsigns", "Neon signs", "Glowing signs down both sides, one of them flickering", true),
    LookFx.Fx("crowd", "Concert crowd", "The heads and raised hands of a crowd along the bottom, swaying together", true),
    LookFx.Fx("skyrockets", "Fireworks", "Rockets climbing and bursting into rings of sparks that fall and fade", true),
    LookFx.Fx("windmills", "Windmills", "Windmills on a ridge, their sails turning; faster in the wind", true),
    LookFx.Fx("sailboats", "Sailing boats", "Small boats with white sails crossing far out on the water", true),
    LookFx.Fx("caustics", "Pool light", "The net of light the sun throws on the floor of a pool, always shifting", true),
    LookFx.Fx("raindrops", "Rain rings", "Rings spreading on still water where drops fall", true),
    LookFx.Fx("rainbow", "Rainbow", "A rainbow arching over the whole window"),
    LookFx.Fx("tulips", "Tulip field", "Rows of tulips along the bottom, nodding", true),
    LookFx.Fx("moonpath", "Moonlit water", "A full moon and its light broken into a path across dark water", true),
    LookFx.Fx("castle", "Castle", "A castle on a hill against the sky, a few windows lit"),
    LookFx.Fx("pagoda", "Pagoda", "A tiered tower with upturned roofs, standing at one side"),
    LookFx.Fx("stringlights", "String lights", "Strings of warm bulbs hung in loops across the top, gently swinging", true),
    LookFx.Fx("dancefloor", "Dance floor", "A floor of squares running off into the distance, lighting up in turn", true),
)

private val FX7_KEYS: Set<String> = NIGHT_FX.map { it.key }.toHashSet()
private val PARTY = listOf(Color(0xFFFF3D7F), Color(0xFF3DE8FF), Color(0xFFFFE23D), Color(0xFF8A5CFF), Color(0xFF4DFF88), Color(0xFFFF8A3D))
private val SPECTRUM = listOf(Color(0xFFE5484D), Color(0xFFF08A3C), Color(0xFFF5D547), Color(0xFF5BC46A), Color(0xFF4A90E2), Color(0xFF6B5BD6), Color(0xFFA259D9))

/** Draws k if it is one of [NIGHT_FX] (true), else nothing (false). */
internal fun DrawScope.drawFx7(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>): Boolean {
    if (k !in FX7_KEYS) return false
    // (9.2.2) In parts: as one it was longer than the phone (or the PC) will ever compile, so every picture was worked out the slow way
    when (k) {
        "ferris", "mirrorball", "lasershow", "traffic", "neonsigns", "crowd" -> drawFx7Part1(k, t, s, accent, fg, bg, tint, together)
        "skyrockets", "windmills", "sailboats", "caustics", "raindrops", "rainbow" -> drawFx7Part2(k, t, s, accent, fg, bg, tint, together)
        "tulips", "moonpath", "castle", "pagoda", "stringlights" -> drawFx7Part3(k, t, s, accent, fg, bg, tint, together)
        "dancefloor" -> drawFx7Part4(k, t, s, accent, fg, bg, tint, together)
        else -> return false
    }
    return true
}

private fun DrawScope.drawFx7Part1(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    // The party colours: your colour and its neighbours when you gave it one, else the look's colour among the bright ones
    fun party(i: Int): Color = if (tint != null) lerp(tint, PARTY[i % PARTY.size], 0.3f) else if (i % 3 == 0) accent else lerp(PARTY[i % PARTY.size], accent, 0.25f)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "ferris" -> {
            val c = Offset(W * 0.72f, H * 0.62f); val r = m * 0.27f; val frame = lerp(dark, fg, 0.35f); val turn = t * 0.12f
            // its legs, the rim (two rings) and the spokes
            drawLine(frame, c, Offset(c.x - r * 0.5f, H), 3f * u); drawLine(frame, c, Offset(c.x + r * 0.5f, H), 3f * u)
            drawCircle(frame, r, c, style = Stroke(2.2f * u)); drawCircle(frame.copy(alpha = 0.6f), r * 0.82f, c, style = Stroke(1f * u))
            for (i in 0 until 16) { val a = turn + i / 16f * tau; val rim = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
                drawLine(frame.copy(alpha = 0.7f), c, rim, 1f * u)
                // a cabin hanging under each second spoke, always upright, and a light on every one
                if (i % 2 == 0) drawRect(party(i / 2).copy(alpha = 0.9f), Offset(rim.x - 5f * u, rim.y + 2f * u), Size(10f * u, 8f * u))
                drawCircle(party(i).copy(alpha = 0.55f + 0.45f * sin(t * 2f + i * 0.8f)), 2.2f * u, rim)
                drawCircle(party(i + 3).copy(alpha = 0.7f), 1.4f * u, Offset(c.x + cos(a) * r * 0.5f, c.y + sin(a) * r * 0.5f)) }
            glowDot(accent.copy(alpha = 0.22f), r * 1.5f, c)
            drawCircle(frame, 5f * u, c)
        }
        "mirrorball" -> {
            val c = Offset(W * 0.5f, H * 0.13f); val r = m * 0.075f
            drawLine(lerp(dark, fg, 0.4f), Offset(c.x, 0f), Offset(c.x, c.y - r), 1.4f * u)
            // the spots it throws: each a soft dot going round the room on its own ring
            for (i in 0 until 44) { val q = s[i + 20]
                val a = t * (0.22f + q[2] * 0.12f) * (if (i % 2 == 0) 1f else -1f) + q[3] * tau
                val rx = W * (0.2f + q[0] * 0.75f); val ry = H * (0.12f + q[1] * 0.8f)
                val p = Offset(c.x + cos(a) * rx, c.y + ry * 0.5f + sin(a) * ry * 0.5f)
                if (p.x < 0f || p.x > W || p.y > H) continue
                val col = party(i); val sz = (3f + q[2] * 5f) * u
                glowDot(col.copy(alpha = 0.6f), sz * 2.4f, p)
                drawCircle(lerp(col, Color.White, 0.6f).copy(alpha = 0.8f), sz * 0.45f, p) }
            // the ball: rows of little mirrors, a few flashing as it turns
            drawCircle(Brush.radialGradient(listOf(Color(0xFFEFF3F8), Color(0xFF8A94A6), Color(0xFF3A4252)), Offset(c.x - r * 0.3f, c.y - r * 0.35f), r * 1.5f), r, c)
            for (row in -4..4) { val y = c.y + row / 5f * r; val half = r * cos(row / 5f * PI.toFloat() / 2f)
                drawLine(Color.Black.copy(alpha = 0.22f), Offset(c.x - half, y), Offset(c.x + half, y), 0.7f * u)
                for (j in 0 until 7) { val ph = wrap(j / 7f + t * 0.06f + row * 0.03f, 1f); val x = c.x + cos(ph * PI.toFloat()) * half
                    val flash = sin(t * 3f + j * 2.1f + row * 1.3f)
                    if (flash > 0.86f) drawCircle(Color.White.copy(alpha = 0.95f), 2.2f * u, Offset(x, y)) } }
        }
        "lasershow" -> {
            for (side in 0..1) { val o = Offset(if (side == 0) W * 0.04f else W * 0.96f, H)
                for (i in 0 until 6) { val col = party(i + side * 3)
                    val base = if (side == 0) -PI.toFloat() * 0.42f else -PI.toFloat() * 0.58f
                    val a = base + sin(t * (0.5f + i * 0.13f) + i * 1.3f + side) * 0.48f
                    val len = (W + H)
                    val end = Offset(o.x + cos(a) * len, o.y + sin(a) * len)
                    drawLine(Brush.linearGradient(listOf(col.copy(alpha = 0.75f), col.copy(alpha = 0.12f)), o, end), o, end, 1.6f * u)
                    drawLine(Brush.linearGradient(listOf(col.copy(alpha = 0.2f), Color.Transparent), o, end), o, end, 7f * u) } }
            // haze low down for the beams to show in
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.1f)), H * 0.6f, H), Offset(0f, H * 0.6f), Size(W, H * 0.4f))
        }
        "traffic" -> {
            val road = H * 0.9f
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, dark.copy(alpha = 0.8f)), road - 24f * u, H), Offset(0f, road - 24f * u), Size(W, H - road + 24f * u))
            // two lanes: white lights going one way, red the other; each a long fading streak
            for (i in 0 until 16) { val q = s[i + 44]; val away = i % 2 == 0
                val y = road + (if (away) -9f else 7f) * u + (q[1] - 0.5f) * 7f * u
                val speed = (0.07f + q[2] * 0.09f) * (if (away) 1f else -1f)
                val x = wrap(q[0] + t * speed, 1.3f) * W - W * 0.15f; val len = (60f + q[3] * 150f) * u * (if (away) -1f else 1f)
                val col = if (away) lerp(Color(0xFFFF3B30), tint ?: Color(0xFFFF3B30), 0.5f) else Color(0xFFFFF4D6)
                drawLine(Brush.horizontalGradient(listOf(col.copy(alpha = 0.9f), Color.Transparent), x, x + len), Offset(x, y), Offset(x + len, y), (1.6f + q[2] * 1.6f) * u, cap = StrokeCap.Round)
                drawCircle(col, (1.6f + q[2]) * u, Offset(x, y)) }
        }
        "neonsigns" -> {
            for (i in 0 until 8) { val q = s[i * 7 + 3]; val left = i % 2 == 0
                val w = (W * 0.13f).coerceIn(44f * u, 130f * u) * (0.7f + q[0] * 0.6f); val h = w * (0.34f + q[1] * 0.5f)
                val x = if (left) W * 0.02f + q[2] * W * 0.03f else W - w - W * 0.02f - q[2] * W * 0.03f
                val y = H * (0.1f + (i / 2) * 0.17f) + q[3] * H * 0.04f
                val col = party(i)
                // one sign flickers like a tired tube; the rest burn steadily with a slow breath
                val on = if (i == 3) (if (sin(t * 13f) * sin(t * 3.1f) > -0.25f) 1f else 0.15f) else 0.8f + 0.2f * sin(t * 0.9f + i)
                drawRoundRect(Brush.radialGradient(listOf(col.copy(alpha = 0.3f * on), Color.Transparent), Offset(x + w / 2f, y + h / 2f), w), Offset(x - w * 0.4f, y - h * 0.8f), Size(w * 1.8f, h * 2.6f))
                drawRoundRect(col.copy(alpha = 0.9f * on), Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(h * 0.3f), style = Stroke(2.2f * u))
                // the writing on it: bars standing for letters, or a shape
                when (i % 4) {
                    0 -> for (j in 0 until 4) drawLine(lerp(col, Color.White, 0.5f).copy(alpha = on), Offset(x + w * (0.18f + j * 0.21f), y + h * 0.3f), Offset(x + w * (0.18f + j * 0.21f), y + h * 0.7f), 2.4f * u, cap = StrokeCap.Round)
                    1 -> drawCircle(lerp(col, Color.White, 0.5f).copy(alpha = on), h * 0.26f, Offset(x + w / 2f, y + h / 2f), style = Stroke(2.2f * u))
                    2 -> { val z = Path(); z.moveTo(x + w * 0.2f, y + h * 0.3f); z.lineTo(x + w * 0.8f, y + h * 0.3f); z.lineTo(x + w * 0.2f, y + h * 0.7f); z.lineTo(x + w * 0.8f, y + h * 0.7f)
                        drawPath(z, lerp(col, Color.White, 0.5f).copy(alpha = on), style = Stroke(2.2f * u, cap = StrokeCap.Round)) }
                    else -> { val a = Path(); a.moveTo(x + w * 0.2f, y + h * 0.5f); a.lineTo(x + w * 0.78f, y + h * 0.5f); a.moveTo(x + w * 0.6f, y + h * 0.28f); a.lineTo(x + w * 0.8f, y + h * 0.5f); a.lineTo(x + w * 0.6f, y + h * 0.72f)
                        drawPath(a, lerp(col, Color.White, 0.5f).copy(alpha = on), style = Stroke(2.2f * u, cap = StrokeCap.Round)) }
                } }
        }
        "crowd" -> {
            // the stage's light behind them, then two rows of heads, the nearer bigger and darker
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.25f)), H * 0.62f, H), Offset(0f, H * 0.62f), Size(W, H * 0.38f))
            for (row in 0 until 2) { val hr = (11f + row * 6f) * u; val base = H - (row == 0).let { if (it) 30f * u else 6f * u }
                val body = lerp(dark, Color.Black, 0.25f + row * 0.35f).copy(alpha = 0.92f)
                val n = (W / (hr * 2.3f)).toInt().coerceAtLeast(6)
                for (i in 0 until n) { val q = s[(i * 5 + row * 91) % 200]
                    val bob = sin(t * 3.1f + q[3] * 1.2f + row) * 3.5f * u; val x = (i + 0.5f + (q[0] - 0.5f) * 0.4f) / n * W + sin(t * 1.5f + row) * 4f * u
                    val y = base - hr * 1.3f - q[1] * 8f * u + bob
                    drawCircle(body, hr, Offset(x, y))
                    drawRoundRect(body, Offset(x - hr * 1.25f, y + hr * 0.7f), Size(hr * 2.5f, hr * 4f), androidx.compose.ui.geometry.CornerRadius(hr * 0.8f))
                    // some with an arm up, waving in time; now and then a phone's light held high
                    if (q[2] > 0.55f) { val wave = sin(t * 3.1f + q[3] * tau) * 0.3f; val hand = Offset(x + sin(wave + (q[0] - 0.5f)) * hr * 2.4f, y - hr * 2.6f + bob)
                        drawLine(body, Offset(x + (q[0] - 0.5f) * hr, y + hr * 0.9f), hand, hr * 0.5f, cap = StrokeCap.Round)
                        if (q[2] > 0.9f) drawCircle(Color.White.copy(alpha = 0.85f), 2.2f * u, hand) } } }
        }
    }
}

private fun DrawScope.drawFx7Part2(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    // The party colours: your colour and its neighbours when you gave it one, else the look's colour among the bright ones
    fun party(i: Int): Color = if (tint != null) lerp(tint, PARTY[i % PARTY.size], 0.3f) else if (i % 3 == 0) accent else lerp(PARTY[i % PARTY.size], accent, 0.25f)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "skyrockets" -> {
            for (i in 0 until 5) { val q = s[i * 9 + 14]
                val cyc = 3.6f + q[2] * 2.4f; val ph = wrap(t / cyc + q[3], 1f); val round = kotlin.math.floor(t / cyc + q[3]).toInt()
                val rq = s[((round * 7 + i * 31) % 200 + 200) % 200]
                val cx = W * (0.14f + rq[0] * 0.72f); val cy = H * (0.14f + rq[1] * 0.34f); val col = party(i + round)
                if (ph < 0.28f) { // the rocket climbing, a thin trail under it
                    val d = ph / 0.28f; val y = H - (H - cy) * (1f - (1f - d) * (1f - d))
                    drawLine(Brush.verticalGradient(listOf(lerp(col, Color.White, 0.6f), Color.Transparent), y, y + 46f * u), Offset(cx, y), Offset(cx, y + 46f * u), 1.6f * u, cap = StrokeCap.Round)
                } else { // the burst: sparks flying out, slowing, sinking and fading
                    val d = (ph - 0.28f) / 0.72f; val out = 1f - (1f - d) * (1f - d) * (1f - d); val rad = m * (0.13f + rq[2] * 0.11f) * out
                    for (j in 0 until 30) { val a = j / 30f * tau + rq[3]; val rr = rad * (0.75f + s[(j * 3 + i) % 200][2] * 0.35f)
                        val p = Offset(cx + cos(a) * rr, cy + sin(a) * rr + d * d * m * 0.09f)
                        val tail = Offset(cx + cos(a) * rr * 0.86f, cy + sin(a) * rr * 0.86f + d * d * m * 0.08f)
                        drawLine(col.copy(alpha = (1f - d) * 0.9f), tail, p, 1.7f * u, cap = StrokeCap.Round)
                        if (j % 3 == 0) drawCircle(Color.White.copy(alpha = (1f - d) * 0.9f), 1.3f * u, p) }
                    if (d < 0.15f) glowDot(Color.White.copy(alpha = 0.5f * (1f - d / 0.15f)), m * 0.2f, Offset(cx, cy)) } }
        }
        "windmills" -> {
            val land = lerp(dark, tone(Color(0xFF3F5B33), 0.2f), 0.6f); val mill = lerp(dark, fg, 0.55f)
            fun hill(x: Float) = H * 0.84f - sin(x * 3.1f + 0.6f) * H * 0.03f - sin(x * 7.7f) * H * 0.012f
            val n = (W / (200f * u)).toInt().coerceIn(2, 6)
            for (i in 0 until n) { val q = s[i * 17 + 7]
                val x = (i + 0.3f + q[0] * 0.4f) / n; val ground = hill(x); val h = m * (0.13f + q[1] * 0.07f); val hub = Offset(x * W, ground - h)
                val tower = Path(); tower.moveTo(x * W - h * 0.13f, ground + 4f * u); tower.lineTo(x * W - h * 0.06f, hub.y); tower.lineTo(x * W + h * 0.06f, hub.y); tower.lineTo(x * W + h * 0.13f, ground + 4f * u); tower.close()
                drawPath(tower, mill)
                // four sails, turning; a gust spins them up
                val a0 = t * (0.5f + q[2] * 0.3f) * (1f + g * 2.2f) + q[3] * tau; val sl = h * 0.78f
                for (b in 0 until 4) { val a = a0 + b * tau / 4f; val tip = Offset(hub.x + cos(a) * sl, hub.y + sin(a) * sl)
                    drawLine(mill, hub, tip, 1.6f * u)
                    val nx = -sin(a) * sl * 0.16f; val ny = cos(a) * sl * 0.16f
                    val sail = Path(); sail.moveTo(hub.x + cos(a) * sl * 0.25f, hub.y + sin(a) * sl * 0.25f); sail.lineTo(tip.x, tip.y); sail.lineTo(tip.x + nx, tip.y + ny); sail.lineTo(hub.x + cos(a) * sl * 0.25f + nx, hub.y + sin(a) * sl * 0.25f + ny); sail.close()
                    drawPath(sail, lerp(mill, Color.White, 0.35f).copy(alpha = 0.75f)) }
                drawCircle(mill, 3f * u, hub) }
            val p = Path(); p.moveTo(0f, H)
            for (i in 0..50) p.lineTo(i / 50f * W, hill(i / 50f))
            p.lineTo(W, H); p.close(); drawPath(p, land)
        }
        "sailboats" -> {
            val water = tone(Color(0xFF2E6C8C), 0.4f); val horizon = H * 0.74f
            drawRect(Brush.verticalGradient(listOf(lerp(water, Color.White, 0.22f).copy(alpha = 0.85f), lerp(water, Color.Black, 0.45f)), horizon, H), Offset(0f, horizon), Size(W, H - horizon))
            for (i in 0 until 5) { val q = s[i * 23 + 2]
                val d = 0.08f + q[1] * 0.5f; val y = horizon + (H - horizon) * d; val sz = m * (0.035f + d * 0.09f)
                val x = wrap(q[0] + t * (0.004f + q[2] * 0.006f) * (if (i % 2 == 0) 1f else -1f), 1.2f) * W - W * 0.1f
                val tilt = sin(t * 0.8f + q[3] * tau) * 0.06f + g * 0.18f
                val top = Offset(x + sin(tilt) * sz * 1.6f, y - cos(tilt) * sz * 1.6f)
                val hull = Path(); hull.moveTo(x - sz * 0.7f, y - sz * 0.12f); hull.lineTo(x + sz * 0.8f, y - sz * 0.12f); hull.lineTo(x + sz * 0.5f, y + sz * 0.12f); hull.lineTo(x - sz * 0.5f, y + sz * 0.12f); hull.close()
                drawPath(hull, lerp(dark, fg, 0.3f))
                val main = Path(); main.moveTo(top.x, top.y); main.lineTo(x + sz * 0.72f, y - sz * 0.2f); main.lineTo(x + sz * 0.04f, y - sz * 0.2f); main.close()
                drawPath(main, Color.White.copy(alpha = 0.92f))
                val jib = Path(); jib.moveTo(top.x, top.y + sz * 0.2f); jib.lineTo(x - sz * 0.6f, y - sz * 0.2f); jib.lineTo(x - sz * 0.04f, y - sz * 0.2f); jib.close()
                drawPath(jib, lerp(Color.White, accent, 0.35f).copy(alpha = 0.85f))
                drawLine(Color.White.copy(alpha = 0.18f), Offset(x - sz * 0.6f, y + sz * 0.3f), Offset(x + sz * 0.6f, y + sz * 0.3f), 1f * u) }
            for (i in 0 until 22) { val q = s[i + 160]
                val y = horizon + (0.06f + q[1] * 0.9f) * (H - horizon); val half = (8f + q[2] * 30f) * u; val x = wrap(q[0] * W + t * (3f + q[3] * 5f) * u, W)
                drawLine(Color.White.copy(alpha = 0.07f + q[3] * 0.1f), Offset(x - half, y), Offset(x + half, y), 1f * u, cap = StrokeCap.Round) }
        }
        "caustics" -> {
            val light = lerp(tone(Color(0xFFBFF4FF), 0.2f), Color.White, 0.3f)
            // a net of light: wavy lines one way crossed by wavy lines the other, both drifting
            val step = (m / 7f).coerceAtLeast(46f * u)
            var y = -step
            while (y < H + step) { val p = Path(); var x = -step; p.moveTo(x, y)
                while (x <= W + step) { p.lineTo(x, y + sin(x / step * 1.9f + t * 0.7f + y * 0.013f) * step * 0.32f + sin(x / step * 0.7f - t * 0.4f) * step * 0.2f); x += step / 6f }
                drawPath(p, light.copy(alpha = 0.17f), style = Stroke(2.2f * u, cap = StrokeCap.Round)); y += step }
            var x = -step
            while (x < W + step) { val p = Path(); var yy = -step; p.moveTo(x, yy)
                while (yy <= H + step) { p.lineTo(x + sin(yy / step * 1.7f - t * 0.6f + x * 0.011f) * step * 0.32f + sin(yy / step * 0.6f + t * 0.35f) * step * 0.2f, yy); yy += step / 6f }
                drawPath(p, light.copy(alpha = 0.15f), style = Stroke(2f * u, cap = StrokeCap.Round)); x += step }
        }
        "raindrops" -> {
            val c = tint ?: lerp(accent, Color.White, 0.6f)
            for (i in 0 until 16) { val q = s[i + 52]
                val cyc = 3f + q[2] * 3f; val ph = wrap(t / cyc + q[3], 1f)
                // (8.1) only where the water is: with a lake, under its shore, and never as high as the hills behind
                val from = if ("lake" in together || "frozenlake" in together) 0.74f else if ("sea" in together || "bridge" in together || "torii" in together) 0.82f else 0.62f
                val cx = q[0] * W; val cy = H * (from + q[1] * (1f - from)); val depth = 0.4f + q[1] * 0.6f
                // each ring flat, as seen across the water, and two rings from a drop
                for (ring in 0 until 2) { val d = ph - ring * 0.18f; if (d <= 0f) continue
                    val rx = d * (50f + q[2] * 50f) * u * depth
                    drawOval(c.copy(alpha = (1f - d) * 0.5f), Offset(cx - rx, cy - rx * 0.3f), Size(rx * 2f, rx * 0.6f), style = Stroke(1.3f * u)) } }
        }
        "rainbow" -> {
            val c = Offset(W * 0.5f, H * 1.02f); val r0 = maxOf(W * 0.62f, H * 0.7f); val band = m * 0.016f
            for (i in SPECTRUM.indices) { val col = if (tint != null) lerp(SPECTRUM[i], tint, 0.35f) else SPECTRUM[i]
                drawCircle(col.copy(alpha = 0.34f), r0 - i * band, c, style = Stroke(band * 1.08f)) }
            drawCircle(Brush.radialGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.08f), Color.Transparent), c, r0), r0, c)
        }
    }
}

private fun DrawScope.drawFx7Part3(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "tulips" -> {
            val leaf = lerp(Color(0xFF2F7A3C), dark, 0.25f)
            for (row in 0 until 3) { val n = (W / ((16f + row * 5f) * u)).toInt().coerceIn(14, 140); val base = H - (2 - row) * H * 0.035f
                for (i in 0 until n) { val q = s[(i * 3 + row * 71) % 200]
                    val x = (i + q[0]) / n * W; val h = (26f + q[1] * 20f + row * 12f) * u
                    val nod = sin(t * (0.8f + q[2] * 0.5f) + q[3] * tau) * 0.1f + g * (0.75f + q[2] * 0.35f)   // (8.1) the wind bends them right over
                    val head = Offset(x + sin(nod) * h, base - cos(nod) * h); val sz = (5f + row * 2.2f) * u
                    drawLine(leaf, Offset(x, base + 4f * u), head, (1.3f + row * 0.4f) * u, cap = StrokeCap.Round)
                    drawLine(leaf.copy(alpha = 0.8f), Offset(x, base + 2f * u), Offset(x + (if (i % 2 == 0) 1f else -1f) * sz, base - h * 0.4f), (2f + row * 0.5f) * u, cap = StrokeCap.Round)
                    val col = if (tint != null) lerp(tint, PARTY[(i + row) % PARTY.size], 0.25f) else lerp(listOf(Color(0xFFE5484D), Color(0xFFF5C542), Color(0xFFF07AA8), Color(0xFFF08A3C), Color(0xFFB45CD6))[(i / 3 + row) % 5], accent, 0.2f)
                    // the cup: three petals
                    val cup = Path(); cup.moveTo(head.x - sz, head.y); cup.quadraticTo(head.x - sz * 1.1f, head.y - sz * 1.5f, head.x - sz * 0.5f, head.y - sz * 1.9f)
                    cup.lineTo(head.x, head.y - sz * 1.2f); cup.lineTo(head.x + sz * 0.5f, head.y - sz * 1.9f)
                    cup.quadraticTo(head.x + sz * 1.1f, head.y - sz * 1.5f, head.x + sz, head.y); cup.quadraticTo(head.x, head.y + sz * 0.7f, head.x - sz, head.y); cup.close()
                    drawPath(cup, lerp(col, Color.Black, (2 - row) * 0.14f)) } }
        }
        "moonpath" -> {
            val moon = tone(Color(0xFFF4F1DE), 0.12f); val horizon = H * 0.68f; val c = Offset(W * 0.5f, H * 0.3f); val r = m * 0.09f
            glowDot(moon.copy(alpha = 0.3f), r * 4f, c)
            drawCircle(moon, r, c)
            for (i in 0 until 5) { val q = s[i + 33]; drawCircle(lerp(moon, Color.Black, 0.12f), r * (0.08f + q[2] * 0.14f), Offset(c.x + (q[0] - 0.5f) * r * 1.2f, c.y + (q[1] - 0.5f) * r * 1.2f)) }
            drawRect(Brush.verticalGradient(listOf(lerp(dark, accent, 0.28f).copy(alpha = 0.9f), lerp(dark, Color.Black, 0.4f)), horizon, H), Offset(0f, horizon), Size(W, H - horizon))
            for (i in 0 until 52) { val q = s[i + 70]
                val d = (i + q[1]) / 52f; val y = horizon + (H - horizon) * d
                val spread = r * 0.6f + d * W * 0.2f; val x = c.x + (q[0] - 0.5f) * 2f * spread + sin(t * (0.6f + q[3]) + i) * 4f * u
                val half = (5f + d * 26f) * u * (0.4f + q[2] * 0.6f)
                val a = (0.2f + 0.55f * (0.5f + 0.5f * sin(t * (1f + q[2] * 1.6f) + q[3] * tau))) * (1f - abs(q[0] - 0.5f) * 1.2f)
                drawLine(moon.copy(alpha = a.coerceIn(0f, 1f)), Offset(x - half, y), Offset(x + half, y), (0.9f + d * 2f) * u, cap = StrokeCap.Round) }
        }
        "castle" -> {
            val stone = lerp(dark, tone(Color(0xFF55607A), 0.3f), 0.5f); val cx = W * 0.3f; val base = H * 0.8f; val sz = m * 0.42f
            fun tower(x: Float, w: Float, h: Float, roof: Boolean) {
                drawRect(stone, Offset(x - w / 2f, base - h), Size(w, H - base + h))
                if (roof) { val r = Path(); r.moveTo(x - w * 0.65f, base - h); r.lineTo(x, base - h - w * 1.3f); r.lineTo(x + w * 0.65f, base - h); r.close(); drawPath(r, lerp(stone, accent, 0.35f)) }
                else for (j in 0 until 4) drawRect(stone, Offset(x - w / 2f + j * w / 3.5f, base - h - w * 0.16f), Size(w / 7f, w * 0.17f))
                drawRect(Color(0xFFFFD98A).copy(alpha = 0.85f), Offset(x - w * 0.08f, base - h * 0.72f), Size(w * 0.16f, w * 0.3f))
            }
            tower(cx - sz * 0.34f, sz * 0.13f, sz * 0.5f, true); tower(cx + sz * 0.34f, sz * 0.13f, sz * 0.44f, true)
            tower(cx, sz * 0.22f, sz * 0.36f, false); tower(cx, sz * 0.1f, sz * 0.66f, true)
            drawRect(stone, Offset(cx - sz * 0.34f, base - sz * 0.22f), Size(sz * 0.68f, sz * 0.22f + H - base))
            val gate = Path(); gate.moveTo(cx - sz * 0.05f, base + H * 0.02f); gate.lineTo(cx - sz * 0.05f, base - sz * 0.08f); gate.quadraticTo(cx, base - sz * 0.15f, cx + sz * 0.05f, base - sz * 0.08f); gate.lineTo(cx + sz * 0.05f, base + H * 0.02f); gate.close()
            drawPath(gate, Color.Black.copy(alpha = 0.6f))
            // the hill it stands on, drawn over its feet (8.1: the walls go down into it, so no tower hangs in the air
            // where the hill falls away)
            val hill = Path(); hill.moveTo(0f, H)
            for (i in 0..40) { val x = i / 40f * W; val d = (x - cx) / (sz * 1.5f); hill.lineTo(x, (base + H * 0.015f + d * d * (H - base)).coerceAtMost(H)) }
            hill.lineTo(W, H); hill.close()
            drawPath(hill, lerp(stone, Color.Black, 0.3f))
        }
        "pagoda" -> {
            val wood = lerp(dark, tone(Color(0xFF7A2E22), 0.3f), 0.65f); val cx = W * 0.76f; val base = H * 0.92f; val sz = m * 0.5f
            drawRect(lerp(wood, Color.Black, 0.3f), Offset(cx - sz * 0.3f, base), Size(sz * 0.6f, H - base))
            for (tier in 0 until 5) { val w = sz * (0.5f - tier * 0.075f); val y = base - tier * sz * 0.17f; val h = sz * 0.1f
                drawRect(wood, Offset(cx - w * 0.36f, y - h), Size(w * 0.72f, h))
                if (tier < 4) drawRect(Color(0xFFFFD98A).copy(alpha = 0.55f), Offset(cx - w * 0.06f, y - h * 0.8f), Size(w * 0.12f, h * 0.55f))
                // each roof wide, its corners curling up
                val roof = Path(); roof.moveTo(cx - w * 0.62f, y - h - sz * 0.025f); roof.quadraticTo(cx - w * 0.4f, y - h + sz * 0.012f, cx - w * 0.28f, y - h - sz * 0.055f)
                roof.lineTo(cx + w * 0.28f, y - h - sz * 0.055f); roof.quadraticTo(cx + w * 0.4f, y - h + sz * 0.012f, cx + w * 0.62f, y - h - sz * 0.025f)
                roof.lineTo(cx + w * 0.4f, y - h + sz * 0.02f); roof.lineTo(cx - w * 0.4f, y - h + sz * 0.02f); roof.close()
                drawPath(roof, lerp(wood, Color.Black, 0.35f)) }
            drawLine(lerp(wood, Color.Black, 0.35f), Offset(cx, base - 4f * sz * 0.17f - sz * 0.15f), Offset(cx, base - 4f * sz * 0.17f - sz * 0.3f), 2f * u)
        }
        "stringlights" -> {
            val bulb = tone(Color(0xFFFFD98A), 0.2f)
            for (row in 0 until 3) { val y0 = H * (0.05f + row * 0.055f); val spans = if (W > H) 4 else 2
                for (sp in 0 until spans) { val x0 = sp / spans.toFloat() * W; val x1 = (sp + 1) / spans.toFloat() * W
                    val sag = H * (0.05f + row * 0.012f) + sin(t * 0.7f + row + sp) * 3f * u + g * 10f * u
                    val wire = Path(); wire.moveTo(x0, y0); wire.quadraticTo((x0 + x1) / 2f + g * 14f * u, y0 + sag * 2f, x1, y0)
                    drawPath(wire, lerp(dark, fg, 0.25f), style = Stroke(1f * u))
                    for (i in 1 until 9) { val f = i / 9f
                        val bx = (1 - f) * (1 - f) * x0 + 2 * (1 - f) * f * ((x0 + x1) / 2f + g * 14f * u) + f * f * x1; val by = y0 + 2 * (1 - f) * f * sag * 2f
                        val a = 0.7f + 0.3f * sin(t * 1.3f + i * 1.7f + row * 2f + sp)
                        val p = Offset(bx, by + 4f * u)
                        glowDot(bulb.copy(alpha = 0.4f * a), 13f * u, p)
                        drawCircle(lerp(bulb, Color.White, 0.4f).copy(alpha = a), 2.6f * u, p) } } }
        }
    }
}

private fun DrawScope.drawFx7Part4(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    // The party colours: your colour and its neighbours when you gave it one, else the look's colour among the bright ones
    fun party(i: Int): Color = if (tint != null) lerp(tint, PARTY[i % PARTY.size], 0.3f) else if (i % 3 == 0) accent else lerp(PARTY[i % PARTY.size], accent, 0.25f)
    val dark = lerp(bg, Color.Black, 0.55f)
    when (k) {
        "dancefloor" -> {
            val horizon = H * 0.66f; val vx = W * 0.5f; val cols = 10; val rows = 7
            for (r in 0 until rows) { val d0 = r / rows.toFloat(); val d1 = (r + 1) / rows.toFloat()
                val y0 = horizon + (H - horizon) * d0 * d0; val y1 = horizon + (H - horizon) * d1 * d1
                for (c in 0 until cols) { val a0 = (c - cols / 2f) / (cols / 2f); val a1 = (c + 1 - cols / 2f) / (cols / 2f)
                    fun xAt(a: Float, y: Float) = vx + a * W * (0.25f + 0.95f * (y - horizon) / (H - horizon))
                    val tile = Path(); tile.moveTo(xAt(a0, y0), y0); tile.lineTo(xAt(a1, y0), y0); tile.lineTo(xAt(a1, y1), y1); tile.lineTo(xAt(a0, y1), y1); tile.close()
                    // each square has its own colour and its own turn to light: a slow chase over the floor
                    val beat = kotlin.math.floor(t * 1.6f).toInt(); val q = s[((r * 13 + c * 7 + beat * 5) % 200 + 200) % 200]
                    val lit = q[0] > 0.55f; val col = party(r * 3 + c + beat)
                    drawPath(tile, if (lit) col.copy(alpha = 0.3f + q[1] * 0.45f) else dark.copy(alpha = 0.5f))
                    drawPath(tile, Color.Black.copy(alpha = 0.5f), style = Stroke(1f * u)) } }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.12f)), horizon - H * 0.1f, horizon), Offset(0f, horizon - H * 0.1f), Size(W, H * 0.1f))
        }
    }
}
