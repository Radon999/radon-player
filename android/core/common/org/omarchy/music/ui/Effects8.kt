package org.omarchy.music.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import org.omarchy.music.WindRules
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** 8.1, the owner's list: the sun at each end of the day (a sunset, a sunrise, the dawn before it, a low evening sun),
 *  the moon and the last light over the sea, rose petals and sunflowers falling, steam, and places (a cave, a sea cave,
 *  a jungle with its waterfall, a stadium, a frozen lake, a lighthouse, the solar system, a hammock, a concert stage).
 *  Molten lava is with the ones that move to the music (Effects3.kt). Drawn by [drawFx8]. */
internal val VISTA_FX: List<LookFx.Fx> = listOf(
    LookFx.Fx("sunset", "Sunset", "The sun going down on the horizon, its orange light over everything", true),
    LookFx.Fx("sunrise", "Sunrise", "The sun coming up, its rays and yellow light spreading", true),
    LookFx.Fx("dawn", "Dawn", "The first pink and gold light along the horizon before the sun is up, the last stars fading", true),
    LookFx.Fx("eveningsun", "Evening sun", "A big golden sun low in the sky, thin clouds drifting across it", true),
    LookFx.Fx("moonsea", "Moon over the sea", "A big moon low over the sea, its light rolling in on the swell", true),
    LookFx.Fx("dusksea", "Dusk on the sea", "The last of the sun slipping under the sea, the sky gone purple and orange", true),
    LookFx.Fx("rosepetals", "Rose petals", "Red and pink rose petals falling; the wind carries them", true),
    LookFx.Fx("sunflowerfall", "Falling sunflowers", "Whole sunflowers tumbling down; the wind carries them", true),
    LookFx.Fx("vapour", "Steam", "Soft clouds of steam rising all the way to the top, thinning as they go", true),
    LookFx.Fx("frozenlake", "Frozen lake", "A lake frozen over: pale ice with cracks in it, snow at its edge, pines on the far shore", true),
    LookFx.Fx("lighthouse", "Lighthouse", "A lighthouse far out on its rock, its beam sweeping round", true),
    LookFx.Fx("solarsystem", "Solar system", "The sun and its planets, each going round on its own path", true),
    LookFx.Fx("jungle", "Jungle", "Tall trees towering behind, vines hanging, and a waterfall in front", true),
    LookFx.Fx("stadium", "Stadium", "The stands of a stadium full of people, floodlights over the pitch", true),
    LookFx.Fx("stage", "Concert stage", "A stage with its lights on a truss above, their beams moving, and speakers at both sides", true),
    LookFx.Fx("hammock", "Hammock", "A hammock strung between two palms, swinging gently", true),
    LookFx.Fx("cave", "Cave", "The inside of a cave, looking out: rock all round and the view through its mouth", true),
    LookFx.Fx("seacave", "Sea cave", "A cave by the sea, looking out, the water coming in across its floor", true),
)

private val FX8_KEYS: Set<String> = VISTA_FX.map { it.key }.toHashSet()
private val STAGE_LIGHTS = listOf(Color(0xFFFF3D7F), Color(0xFF3DE8FF), Color(0xFFFFE23D), Color(0xFF8A5CFF), Color(0xFF4DFF88), Color(0xFFFF8A3D))
private val PLANETS = listOf(Color(0xFFB8A89A), Color(0xFFE8C27A), Color(0xFF4A90E2), Color(0xFFD9603C), Color(0xFFE0B88A), Color(0xFFE8D49A), Color(0xFF8AD4E0), Color(0xFF4A6FD6))

private fun ridge8(x: Float, seed: Float, rough: Float = 1f): Float =
    (sin(x * 5.1f + seed * 9f) * 0.5f + sin(x * 11.3f + seed * 4f) * 0.27f * rough + sin(x * 23.7f + seed * 7f) * 0.12f * rough) * 0.5f + 0.5f

private fun DrawScope.fillUnder8(brush: Brush, steps: Int = 60, y: (Float) -> Float) {
    val W = size.width; val H = size.height
    val p = Path(); p.moveTo(0f, H)
    for (i in 0..steps) { val x = i / steps.toFloat(); p.lineTo(x * W, y(x)) }
    p.lineTo(W, H); p.close()
    drawPath(p, brush)
}
private fun DrawScope.fillUnder8(c: Color, steps: Int = 60, y: (Float) -> Float) = fillUnder8(androidx.compose.ui.graphics.SolidColor(c), steps, y)

/** Where the horizon is for a sun: the water's or the land's edge of the view it is drawn with (0 to 1 down the window). */
internal fun sunHorizon(together: Set<String>): Float = when {
    "beach" in together -> 0.555f
    "lavender" in together || "sunsetsea" in together || "dusksea" in together -> 0.66f
    "lake" in together || "frozenlake" in together || "pier" in together -> 0.7f
    "sea" in together || "bridge" in together || "torii" in together || "harbour" in together -> 0.78f
    else -> 0.6f
}

/** The cave effects' spikes, as last placed (for the window's size and the effect's seeds). */
@Volatile private var caveSpikes: Pair<List<Float>, List<Pair<org.omarchy.music.CaveSpikeRules.Spike, Boolean>>>? = null

/** Draws k if it is one of [VISTA_FX] (true), else nothing (false). */
internal fun DrawScope.drawFx8(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>): Boolean {
    if (k !in FX8_KEYS) return false
    // (9.2.2) In parts: as one it was longer than the phone (or the PC) will ever compile, so every picture was worked out the slow way
    when (k) {
        "sunset", "sunrise", "dawn", "eveningsun", "moonsea", "dusksea" -> drawFx8Part1(k, t, s, accent, fg, bg, tint, together)
        "rosepetals", "sunflowerfall", "vapour", "frozenlake", "lighthouse" -> drawFx8Part2(k, t, s, accent, fg, bg, tint, together)
        "solarsystem", "jungle", "stadium" -> drawFx8Part3(k, t, s, accent, fg, bg, tint, together)
        "stage", "hammock", "cave", "seacave" -> drawFx8Part4(k, t, s, accent, fg, bg, tint, together)
        else -> return true
    }
    return true
}

private fun DrawScope.drawFx8Part1(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val pi = PI.toFloat(); val tau = 2f * pi
    val m = minOf(W, H)
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val hy = H * sunHorizon(together)
    // A sun's light over the whole window, strongest round the sun itself
    fun light(c: Color, at: Offset, strength: Float) =
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.42f * strength), c.copy(alpha = 0.15f * strength), Color.Transparent), at, maxOf(W, H) * 0.9f))
    when (k) {
        "sunset" -> {
            val sun = tone(Color(0xFFFF7A2E), 0.15f); val deep = lerp(sun, Color(0xFFD9342B), 0.55f)
            val r = m * 0.13f; val c = Offset(W * 0.5f, hy - r * 0.15f)
            light(sun, c, 1f)
            // thin clouds lit from below
            for (i in 0 until 4) { val q = s[i + 60]
                val y = hy - H * (0.07f + i * 0.055f); val half = W * (0.16f + q[0] * 0.24f); val x = W * (0.2f + q[1] * 0.6f) + sin(t * 0.05f + i) * W * 0.02f
                drawLine(lerp(deep, Color.White, 0.25f).copy(alpha = 0.24f - i * 0.035f), Offset(x - half, y), Offset(x + half, y), (3f + q[2] * 4f) * u, cap = StrokeCap.Round) }
            clipRect(0f, 0f, W, hy) {
                glowDot(sun.copy(alpha = 0.55f), r * 3f, c)
                drawCircle(Brush.verticalGradient(listOf(lerp(sun, Color(0xFFFFE08A), 0.6f), sun, deep), c.y - r, c.y + r), r, c)
            }
            // the haze along the horizon
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, sun.copy(alpha = 0.5f), Color.Transparent), hy - H * 0.03f, hy + H * 0.035f), Offset(0f, hy - H * 0.03f), Size(W, H * 0.065f))
        }
        "sunrise" -> {
            val sun = tone(Color(0xFFFFE066), 0.12f); val warm = lerp(sun, Color(0xFFFFB347), 0.5f)
            val r = m * 0.11f; val c = Offset(W * 0.5f, hy - r * 0.45f)
            light(sun, c, 1f)
            clipRect(0f, 0f, W, hy) {
                // its rays, turning slowly
                for (i in 0 until 14) { val a = -pi * (i + 0.5f) / 14f + sin(t * 0.08f) * 0.12f; val len = m * (0.55f + 0.25f * sin(t * 0.3f + i * 1.7f))
                    val end = Offset(c.x + cos(a) * len, c.y + sin(a) * len)
                    drawLine(Brush.linearGradient(listOf(sun.copy(alpha = 0.26f), Color.Transparent), c, end), c, end, (10f + (i % 3) * 8f) * u, cap = StrokeCap.Round) }
                glowDot(sun.copy(alpha = 0.6f), r * 3.2f, c)
                drawCircle(Brush.verticalGradient(listOf(lerp(sun, Color.White, 0.65f), sun, warm), c.y - r, c.y + r), r, c)
            }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, lerp(sun, Color.White, 0.3f).copy(alpha = 0.5f), Color.Transparent), hy - H * 0.03f, hy + H * 0.035f), Offset(0f, hy - H * 0.03f), Size(W, H * 0.065f))
        }
        "dawn" -> {
            val pink = tone(Color(0xFFFF8FA3), 0.2f); val gold = tone(Color(0xFFFFD27A), 0.12f)
            // the last stars, going out
            for (i in 0 until 16) { val q = s[i + 20]
                drawCircle(Color.White.copy(alpha = (0.12f + 0.25f * (0.5f + 0.5f * sin(t * (0.5f + q[2]) + q[3] * tau))) * (1f - q[1])), (0.8f + q[2] * 1.1f) * u, Offset(q[0] * W, q[1] * hy * 0.55f)) }
            // bands of light: pink high up, gold on the horizon, breathing a little
            val breath = 0.85f + 0.15f * sin(t * 0.25f)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, pink.copy(alpha = 0.3f * breath), gold.copy(alpha = 0.6f * breath)), hy - H * 0.42f, hy), Offset(0f, hy - H * 0.42f), Size(W, H * 0.42f))
            drawRect(Brush.verticalGradient(listOf(gold.copy(alpha = 0.6f * breath), Color.Transparent), hy, hy + H * 0.1f), Offset(0f, hy), Size(W, H * 0.1f))
            // where the sun will come up
            val c = Offset(W * 0.5f, hy)
            clipRect(0f, 0f, W, hy) { drawCircle(Brush.radialGradient(listOf(lerp(gold, Color.White, 0.5f).copy(alpha = 0.7f * breath), gold.copy(alpha = 0.2f), Color.Transparent), c, m * 0.38f), m * 0.38f, c) }
            for (i in 0 until 3) { val q = s[i + 44]; val y = hy - H * (0.05f + i * 0.045f); val half = W * (0.14f + q[0] * 0.2f); val x = W * (0.25f + q[1] * 0.5f) + sin(t * 0.04f + i * 2f) * W * 0.02f
                drawLine(lerp(pink, Color.White, 0.35f).copy(alpha = 0.3f), Offset(x - half, y), Offset(x + half, y), (2.5f + q[2] * 3f) * u, cap = StrokeCap.Round) }
        }
        "eveningsun" -> {
            val sun = tone(Color(0xFFFFC65A), 0.12f); val r = m * 0.1f; val c = Offset(W * 0.68f, hy - m * 0.22f)
            light(sun, c, 0.85f)
            drawCircle(Brush.radialGradient(listOf(sun.copy(alpha = 0.5f), sun.copy(alpha = 0.12f), Color.Transparent), c, r * 4f), r * 4f, c)
            drawCircle(Brush.verticalGradient(listOf(lerp(sun, Color.White, 0.6f), sun, lerp(sun, Color(0xFFFF8A3D), 0.5f)), c.y - r, c.y + r), r, c)
            // thin clouds drifting across it
            for (i in 0 until 5) { val q = s[i + 96]
                val y = c.y + (q[1] - 0.5f) * r * 3.4f; val half = W * (0.1f + q[0] * 0.16f); val x = wrap(q[3] * W + t * (2f + q[2] * 3f) * u, W + half * 2f) - half
                drawLine(lerp(sun, Color.White, 0.4f).copy(alpha = 0.26f), Offset(x - half, y), Offset(x + half, y), (2.5f + q[2] * 3.5f) * u, cap = StrokeCap.Round) }
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, sun.copy(alpha = 0.3f), Color.Transparent), hy - H * 0.05f, hy + H * 0.04f), Offset(0f, hy - H * 0.05f), Size(W, H * 0.09f))
        }
        "moonsea" -> {
            val moon = tone(Color(0xFFF4F1DE), 0.1f); val sea = tone(Color(0xFF1B3550), 0.35f); val horizon = H * 0.64f
            val r = m * 0.12f; val c = Offset(W * 0.5f, horizon - r * 1.35f)
            drawCircle(Brush.radialGradient(listOf(moon.copy(alpha = 0.3f), moon.copy(alpha = 0.08f), Color.Transparent), c, r * 4.5f), r * 4.5f, c)
            drawCircle(moon, r, c)
            for (i in 0 until 6) { val q = s[i + 33]; drawCircle(lerp(moon, Color.Black, 0.11f), r * (0.07f + q[2] * 0.15f), Offset(c.x + (q[0] - 0.5f) * r * 1.3f, c.y + (q[1] - 0.5f) * r * 1.3f)) }
            drawRect(Brush.verticalGradient(listOf(lerp(sea, moon, 0.22f), sea, lerp(sea, Color.Black, 0.6f)), horizon, H), Offset(0f, horizon), Size(W, H - horizon))
            // the swell rolling in, each line lit where it crosses the moon's path
            for (j in 0 until 9) { val ph = wrap(j / 9f + t * 0.025f, 1f); val y = horizon + (H - horizon) * ph * ph
                val p = Path(); p.moveTo(0f, y); var x = 0f
                while (x <= W) { p.lineTo(x, y + sin(x / W * (8f + j) + t * 0.45f + j * 2f) * (1f + ph * 5f) * u); x += 12f * u }
                drawPath(p, moon.copy(alpha = 0.05f + ph * 0.13f), style = Stroke((0.8f + ph * 2f) * u)) }
            for (i in 0 until 56) { val q = s[i + 70]
                val d = (i + q[1]) / 56f; val y = horizon + (H - horizon) * d
                val spread = r * 0.5f + d * W * 0.24f; val x = c.x + (q[0] - 0.5f) * 2f * spread + sin(t * (0.6f + q[3]) + i) * 5f * u
                val half = (5f + d * 30f) * u * (0.4f + q[2] * 0.6f)
                val a = (0.22f + 0.6f * (0.5f + 0.5f * sin(t * (1f + q[2] * 1.6f) + q[3] * tau))) * (1f - abs(q[0] - 0.5f) * 1.2f)
                drawLine(moon.copy(alpha = a.coerceIn(0f, 1f)), Offset(x - half, y), Offset(x + half, y), (0.9f + d * 2.2f) * u, cap = StrokeCap.Round) }
        }
        "dusksea" -> {
            val sun = tone(Color(0xFFFF8A4A), 0.15f); val violet = tone(Color(0xFF7A4FB0), 0.25f); val sea = tone(Color(0xFF2A2F5A), 0.35f)
            val horizon = H * 0.66f; val r = m * 0.12f; val c = Offset(W * 0.5f, horizon + r * 0.62f)
            // the sky after the sun: violet above, rose, then orange on the horizon
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, violet.copy(alpha = 0.38f), lerp(violet, sun, 0.6f).copy(alpha = 0.5f), sun.copy(alpha = 0.7f)), horizon - H * 0.46f, horizon), Offset(0f, horizon - H * 0.46f), Size(W, H * 0.46f))
            light(sun, Offset(c.x, horizon), 0.55f)
            clipRect(0f, 0f, W, horizon) {
                glowDot(sun.copy(alpha = 0.6f), r * 2.6f, c)
                drawCircle(Brush.verticalGradient(listOf(lerp(sun, Color(0xFFFFE08A), 0.5f), lerp(sun, Color(0xFFD9342B), 0.5f)), c.y - r, c.y), r, c)
            }
            for (i in 0 until 3) { val q = s[i + 60]; val y = horizon - H * (0.06f + i * 0.06f); val half = W * (0.18f + q[0] * 0.22f); val x = W * (0.2f + q[1] * 0.6f) + sin(t * 0.04f + i) * W * 0.02f
                drawLine(lerp(violet, Color.Black, 0.35f).copy(alpha = 0.4f), Offset(x - half, y), Offset(x + half, y), (3f + q[2] * 4f) * u, cap = StrokeCap.Round) }
            drawRect(Brush.verticalGradient(listOf(lerp(sea, sun, 0.45f), sea, lerp(sea, Color.Black, 0.6f)), horizon, H), Offset(0f, horizon), Size(W, H - horizon))
            for (i in 0 until 34) { val q = s[i + 40]
                val d = (i + q[1]) / 34f; val y = horizon + (H - horizon) * d * 0.8f
                val half = (r * 0.3f + d * W * 0.16f) * (0.4f + q[2] * 0.6f); val x = c.x + (q[0] - 0.5f) * (r * 1.2f + d * W * 0.3f) + sin(t * (0.7f + q[3]) + i) * 4f * u
                val a = (0.18f + 0.4f * (0.5f + 0.5f * sin(t * (1.1f + q[2] * 1.5f) + q[3] * tau))) * (1f - d * 0.6f)
                drawLine(lerp(sun, Color.White, 0.3f).copy(alpha = a), Offset(x - half, y), Offset(x + half, y), (1f + d * 2f) * u, cap = StrokeCap.Round) }
        }
    }
}

private fun DrawScope.drawFx8Part2(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val pi = PI.toFloat(); val tau = 2f * pi
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    val hy = H * sunHorizon(together)
    // A sun's light over the whole window, strongest round the sun itself
    fun light(c: Color, at: Offset, strength: Float) =
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.42f * strength), c.copy(alpha = 0.15f * strength), Color.Transparent), at, maxOf(W, H) * 0.9f))
    when (k) {
        "rosepetals" -> for (i in 0 until 30) { val p = s[i + 12]
            val sp = 0.028f + p[2] * 0.035f; val f = (p[1] + t * sp) % 1.1f
            val y = (f - 0.05f) * H
            val x = wrap(p[0] * W + sin(t * 0.6f + p[3] * 6f) * 26f * u + windPush(windy, t, f / sp, 0.8f + p[2] * 0.5f), W + 24f * u) - 12f * u
            val c = Offset(x, y); val sz = (6f + p[3] * 6f) * u
            val col = tone(listOf(Color(0xFFD9304F), Color(0xFFE8567A), Color(0xFFB81F3E), Color(0xFFF28AA5))[i % 4], 0.12f)
            rotate(t * 46f * (p[2] - 0.5f) + p[3] * 360f, c) {
                // a petal: broad and notched at its tip, narrow where it grew, a darker fold down it
                val pt = Path(); pt.moveTo(c.x, c.y + sz)
                pt.quadraticTo(c.x - sz * 1.25f, c.y + sz * 0.1f, c.x - sz * 0.5f, c.y - sz * 0.9f)
                pt.quadraticTo(c.x, c.y - sz * 0.6f, c.x + sz * 0.5f, c.y - sz * 0.9f)
                pt.quadraticTo(c.x + sz * 1.25f, c.y + sz * 0.1f, c.x, c.y + sz); pt.close()
                drawPath(pt, col.copy(alpha = 0.88f))
                drawLine(lerp(col, Color.Black, 0.3f).copy(alpha = 0.5f), Offset(c.x, c.y + sz * 0.8f), Offset(c.x, c.y - sz * 0.5f), 0.8f * u, cap = StrokeCap.Round) } }
        "sunflowerfall" -> for (i in 0 until 12) { val p = s[i + 46]
            val sp = 0.022f + p[2] * 0.02f; val f = (p[1] + t * sp) % 1.15f
            val sz = (13f + p[3] * 11f) * u
            val y = (f - 0.08f) * H
            val x = wrap(p[0] * W + sin(t * 0.5f + p[3] * 6f) * 18f * u + windPush(windy, t, f / sp, 0.45f + p[2] * 0.3f), W + sz * 4f) - sz * 2f
            val c = Offset(x, y); val yellow = tone(Color(0xFFF7C531), 0.1f)
            rotate(t * 30f * (p[2] - 0.5f) + p[3] * 360f, c) {
                for (a in 0 until 16) { val ang = a / 16f * tau; val long = if (a % 2 == 0) 1f else 0.86f
                    drawLine(if (a % 2 == 0) yellow else lerp(yellow, Color(0xFFE8901A), 0.5f), Offset(c.x + cos(ang) * sz * 0.5f, c.y + sin(ang) * sz * 0.5f),
                        Offset(c.x + cos(ang) * sz * long, c.y + sin(ang) * sz * long), sz * 0.26f, cap = StrokeCap.Round) }
                drawCircle(Color(0xFF4A2A12), sz * 0.52f, c); drawCircle(Color(0xFF2E1808), sz * 0.3f, c)
                for (a in 0 until 8) { val ang = a / 8f * tau + 0.3f; drawCircle(Color(0xFF8A5A2A), sz * 0.045f, Offset(c.x + cos(ang) * sz * 0.4f, c.y + sin(ang) * sz * 0.4f)) } } }
        "vapour" -> {
            val white = tone(Color.White, 0.08f)
            // soft clouds of it, from under the bottom edge to over the top, growing and thinning as they climb
            for (i in 0 until 30) { val q = s[i + 8]
                val cyc = 10f + q[2] * 8f; val ph = wrap(t / cyc + q[3], 1f); val age = ph * cyc
                val x = (0.04f + q[0] * 0.92f) * W + sin(age * (0.45f + q[1] * 0.5f) + q[3] * 9f) * 34f * u * (0.3f + ph) + windPush(windy, t, age, 0.9f)
                val y = H * (1.06f - ph * 1.22f); val r = (30f + q[2] * 34f + ph * 80f) * u
                val a = (sin(ph * pi).coerceAtLeast(0f)).pow(0.7f) * (0.13f - ph * 0.05f)
                val o = Offset(x, y)
                drawCircle(Brush.radialGradient(listOf(white.copy(alpha = a), white.copy(alpha = a * 0.45f), Color.Transparent), o, r), r, o) }
            // and wisps curling up through it
            for (i in 0 until 9) { val q = s[i + 120]
                val cyc = 7f + q[2] * 6f; val ph = wrap(t / cyc + q[3], 1f); val x0 = (0.08f + q[0] * 0.84f) * W; val y0 = H * (1.02f - ph * 1.15f)
                val wisp = Path(); val len = H * 0.16f
                for (j in 0..12) { val f = j / 12f; val yy = y0 - f * len
                    val xx = x0 + sin(f * 5f + t * 0.9f + q[3] * tau) * (8f + f * 22f) * u + g * 40f * u * f
                    if (j == 0) wisp.moveTo(xx, yy) else wisp.lineTo(xx, yy) }
                drawPath(wisp, white.copy(alpha = 0.12f * sin(ph * pi).coerceAtLeast(0f)), style = Stroke((2f + q[1] * 3f) * u, cap = StrokeCap.Round)) }
        }
        "frozenlake" -> {
            val ice = tone(Color(0xFFBFE3F2), 0.2f); val trees = lerp(dark, tone(Color(0xFF1E3B2C), 0.2f), 0.7f); val shore = H * 0.7f
            // the far shore under snow, and its pines
            fillUnder8(lerp(Color.White, ice, 0.4f).copy(alpha = 0.6f), 60) { x -> shore - H * 0.04f - ridge8(x, 2.2f, 0.5f) * H * 0.12f }
            fillUnder8(trees.copy(alpha = 0.92f), 160) { x -> shore - H * 0.01f - abs(sin(x * 90f + sin(x * 13f) * 2f)) * H * (0.028f + ridge8(x, 5f) * 0.035f) }
            // the ice: pale near the shore, deeper blue towards you
            drawRect(Brush.verticalGradient(listOf(lerp(ice, Color.White, 0.5f), ice, lerp(ice, Color(0xFF2A5A7A), 0.55f)), shore, H), Offset(0f, shore), Size(W, H - shore))
            // snow blown on to it along the shore
            for (i in 0 until 9) { val q = s[i + 20]; val wd = (40f + q[2] * 90f) * u
                drawOval(Color.White.copy(alpha = 0.45f), Offset(q[0] * W - wd / 2f, shore - 3f * u + q[1] * H * 0.03f), Size(wd, (5f + q[3] * 7f) * u)) }
            // cracks: each wanders off from where it started, with a branch or two
            for (i in 0 until 8) { val q = s[i + 100]
                var x = q[0] * W; var y = shore + (0.12f + q[1] * 0.8f) * (H - shore); var a = q[2] * tau
                val p = Path(); p.moveTo(x, y)
                for (j in 0 until 6) { val w = s[(i * 11 + j * 7 + 130) % 200]; a += (w[0] - 0.5f) * 1.5f
                    val step = (14f + w[1] * 30f) * u; x += cos(a) * step; y = (y + sin(a) * step * 0.35f).coerceIn(shore + 2f * u, H)
                    p.lineTo(x, y)
                    if (w[2] > 0.6f) { p.lineTo(x + cos(a + 1.1f) * step * 0.6f, (y + sin(a + 1.1f) * step * 0.2f).coerceIn(shore + 2f * u, H)); p.moveTo(x, y) } }
                drawPath(p, Color.White.copy(alpha = 0.55f), style = Stroke(1f * u)) }
            // the light sliding over it, and the frost glinting
            for (i in 0 until 5) { val q = s[i + 150]; val x = wrap(q[0] * W * 1.4f + t * (5f + q[2] * 6f) * u, W * 1.4f) - W * 0.2f; val y = shore + q[1] * (H - shore) * 0.9f
                drawLine(Color.White.copy(alpha = 0.12f), Offset(x, y), Offset(x + (60f + q[3] * 90f) * u, y + 5f * u), (1.2f + q[2] * 2f) * u, cap = StrokeCap.Round) }
            for (i in 0 until 18) { val q = s[i + 170]
                drawCircle(Color.White.copy(alpha = (0.5f + 0.5f * sin(t * (1.2f + q[2] * 2f) + q[3] * tau)).coerceAtLeast(0f) * 0.8f), (0.8f + q[2] * 1.2f) * u, Offset(q[0] * W, shore + q[1] * (H - shore))) }
        }
        "lighthouse" -> {
            // (8.2, the owner's wish) far off to the right, small, on a rock out on the horizon: behind a pier, a bridge
            // and everything else on the land, in front of the water
            val lamp = tone(Color(0xFFFFE28A), 0.12f); val red = tone(Color(0xFFC8392B), 0.25f); val wall = lerp(Color(0xFFEDE7DA), dark, 0.18f)
            val cx = W * 0.86f; val base = hy - m * 0.004f; val top = base - m * 0.15f; val wb = m * 0.017f; val wt = m * 0.0105f
            val lampAt = Offset(cx, top - m * 0.013f)
            // the beam: two arms going round, long when they point across you, a flash when one points at you
            val turn = t * 0.55f; val side = cos(turn); val facing = (1f - abs(side)).pow(4f)
            for (dir in listOf(1f, -1f)) { val len = maxOf(W, H) * 0.62f * side * dir; val spread = m * 0.05f
                if (abs(len) > 4f * u) { val bp = Path(); bp.moveTo(lampAt.x, lampAt.y); bp.lineTo(lampAt.x + len, lampAt.y - spread); bp.lineTo(lampAt.x + len, lampAt.y + spread); bp.close()
                    drawPath(bp, Brush.linearGradient(listOf(lamp.copy(alpha = 0.36f * abs(side)), lamp.copy(alpha = 0.08f * abs(side)), Color.Transparent), lampAt, Offset(lampAt.x + len, lampAt.y))) } }
            val gr = m * (0.03f + 0.11f * facing)
            drawCircle(Brush.radialGradient(listOf(lamp.copy(alpha = 0.5f + 0.4f * facing), lamp.copy(alpha = 0.12f), Color.Transparent), lampAt, gr), gr, lampAt)
            // its rock: a low islet on the horizon
            val rw = m * 0.085f
            val rock = Path(); rock.moveTo(cx - rw, hy + 1.5f * u); rock.quadraticTo(cx - rw * 0.5f, base - m * 0.004f, cx - wb * 1.4f, base); rock.lineTo(cx + wb * 1.6f, base)
            rock.quadraticTo(cx + rw * 0.6f, base + m * 0.002f, cx + rw * 1.1f, hy + 1.5f * u); rock.close()
            drawPath(rock, lerp(dark, Color(0xFF2B2A2E), 0.5f))
            // the tower, banded red and white, narrower at the top
            fun half(y: Float) = wt + (wb - wt) * ((y - top) / (base - top))
            val bands = 5
            for (b in 0 until bands) { val y0 = top + (base - top) * b / bands; val y1 = top + (base - top) * (b + 1) / bands
                val bp = Path(); bp.moveTo(cx - half(y0), y0); bp.lineTo(cx + half(y0), y0); bp.lineTo(cx + half(y1), y1 + 0.5f); bp.lineTo(cx - half(y1), y1 + 0.5f); bp.close()
                drawPath(bp, if (b % 2 == 0) red else wall) }
            val shade = Path(); shade.moveTo(cx, top); shade.lineTo(cx + wt, top); shade.lineTo(cx + wb, base); shade.lineTo(cx, base); shade.close()
            drawPath(shade, Color.Black.copy(alpha = 0.22f))   // its shaded side
            drawRect(lerp(dark, Color.Black, 0.3f), Offset(cx - wt * 1.5f, top - 1.2f * u), Size(wt * 3f, 1.6f * u))   // the gallery
            drawRect(lamp.copy(alpha = 0.6f + 0.4f * facing), Offset(cx - wt * 0.8f, top - m * 0.022f), Size(wt * 1.6f, m * 0.022f - 1.2f * u))
            val roof = Path(); roof.moveTo(cx - wt * 1.1f, top - m * 0.022f); roof.lineTo(cx, top - m * 0.036f); roof.lineTo(cx + wt * 1.1f, top - m * 0.022f); roof.close()
            drawPath(roof, red)
        }
    }
}

private fun DrawScope.drawFx8Part3(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val pi = PI.toFloat(); val tau = 2f * pi
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    // A sun's light over the whole window, strongest round the sun itself
    fun light(c: Color, at: Offset, strength: Float) =
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.42f * strength), c.copy(alpha = 0.15f * strength), Color.Transparent), at, maxOf(W, H) * 0.9f))
    when (k) {
        "solarsystem" -> {
            val c = Offset(W * 0.5f, H * 0.36f); val sunC = tone(Color(0xFFFFD23F), 0.1f); val flat = 0.36f
            fun at(i: Int): Offset { val rx = m * (0.11f + i * 0.055f); val a = t * 0.5f / (1f + i * 0.75f) + i * 2.4f; return Offset(c.x + cos(a) * rx, c.y + sin(a) * rx * flat) }
            fun planet(i: Int) { val o = at(i); val r = m * listOf(0.008f, 0.012f, 0.013f, 0.01f, 0.026f, 0.022f, 0.016f, 0.015f)[i]; val col = tone(PLANETS[i], 0.1f)
                if (i == 5) drawOval(lerp(col, Color.White, 0.3f).copy(alpha = 0.7f), Offset(o.x - r * 2f, o.y - r * 0.5f), Size(r * 4f, r), style = Stroke(1.6f * u))
                drawCircle(Brush.linearGradient(listOf(lerp(col, Color.White, 0.3f), lerp(col, Color.Black, 0.55f)), Offset(o.x - r, o.y - r), Offset(o.x + r, o.y + r)), r, o)
                if (i == 2) drawCircle(Color(0xFFD8D8D8), r * 0.3f, Offset(o.x + cos(t * 1.6f) * r * 2.1f, o.y + sin(t * 1.6f) * r * 2.1f * flat)) }
            for (i in 0 until 8) { val rx = m * (0.11f + i * 0.055f)
                drawOval(fg.copy(alpha = 0.13f), Offset(c.x - rx, c.y - rx * flat), Size(rx * 2f, rx * 2f * flat), style = Stroke(0.8f * u)) }
            // the far half of each path first, then the sun, then the planets on the near half
            for (i in 0 until 8) if (at(i).y < c.y) planet(i)
            val sr = m * 0.04f
            drawCircle(Brush.radialGradient(listOf(sunC.copy(alpha = 0.5f), sunC.copy(alpha = 0.1f), Color.Transparent), c, sr * 4.5f), sr * 4.5f, c)
            drawCircle(Brush.radialGradient(listOf(lerp(sunC, Color.White, 0.6f), sunC, lerp(sunC, Color(0xFFFF8A1F), 0.6f)), c, sr), sr * (1f + 0.04f * sin(t * 2f)), c)
            for (i in 0 until 8) if (at(i).y >= c.y) planet(i)
        }
        "jungle" -> {
            val leaf = lerp(Color(0xFF1F5A32), dark, 0.35f); val bark = lerp(Color(0xFF3A2A1C), dark, 0.4f); val water = tone(Color(0xFFDFF3F7), 0.1f)
            // the tall trees behind, the far ones paler and thinner
            for (i in 0 until 9) { val q = s[i + 40]; val far = i % 3 == 0
                val x = (i + 0.2f + q[0] * 0.6f) / 9f * W; val wd = (if (far) 10f else 18f + q[1] * 20f) * u
                val col = if (far) lerp(bark, accent, 0.25f).copy(alpha = 0.55f) else bark.copy(alpha = 0.92f)
                val tr = Path(); tr.moveTo(x - wd * 0.7f, H); tr.quadraticTo(x - wd * 0.45f + (q[2] - 0.5f) * 20f * u, H * 0.5f, x - wd * 0.4f, 0f)
                tr.lineTo(x + wd * 0.4f, 0f); tr.quadraticTo(x + wd * 0.45f + (q[2] - 0.5f) * 20f * u, H * 0.5f, x + wd * 0.8f, H); tr.close()
                drawPath(tr, col) }
            // the roof of leaves, and vines hanging from it
            for (i in 0 until 22) { val q = s[i + 70]; val r = (34f + q[2] * 46f) * u
                drawCircle(lerp(leaf, if (i % 2 == 0) Color.Black else Color(0xFF3F8A4A), 0.25f).copy(alpha = 0.92f), r, Offset((i + q[0]) / 22f * W + sin(t * 0.5f + i) * 3f * u * (1f + g * 4f), q[1] * H * 0.09f - r * 0.25f)) }
            for (i in 0 until 10) { val q = s[i + 96]; val x = (i + q[0]) / 10f * W; val len = H * (0.14f + q[1] * 0.3f); val sway = sin(t * (0.5f + q[2] * 0.4f) + q[3] * tau) * 10f * u + g * 46f * u
                val v = Path(); v.moveTo(x, 0f); v.quadraticTo(x + sway * 0.4f, len * 0.5f, x + sway, len)
                drawPath(v, leaf.copy(alpha = 0.85f), style = Stroke((1.6f + q[2] * 1.6f) * u, cap = StrokeCap.Round))
                for (j in 1..4) { val f = j / 5f; drawCircle(leaf, (3f + q[3] * 2f) * u, Offset(x + sway * f * f, len * f)) } }
            // the waterfall in front: off a ledge of rock, into a pool
            val cx = W * 0.5f; val fw = (W * 0.2f).coerceAtMost(m * 0.34f); val ledge = H * 0.4f; val pool = H * 0.88f
            val rock = lerp(dark, Color(0xFF27302A), 0.5f)
            val cliff = Path(); cliff.moveTo(cx - fw * 1.9f, H); cliff.quadraticTo(cx - fw * 1.5f, ledge + H * 0.08f, cx - fw * 0.62f, ledge - 6f * u); cliff.lineTo(cx + fw * 0.62f, ledge - 6f * u)
            cliff.quadraticTo(cx + fw * 1.5f, ledge + H * 0.08f, cx + fw * 1.9f, H); cliff.close()
            drawPath(cliff, rock)
            drawRect(Brush.verticalGradient(listOf(water.copy(alpha = 0.9f), water.copy(alpha = 0.6f)), ledge, pool), Offset(cx - fw / 2f, ledge), Size(fw, pool - ledge))
            for (i in 0 until 30) { val q = s[i + 130]; val x = cx - fw / 2f + q[0] * fw; val ph = wrap(q[1] + t * (0.5f + q[2] * 0.5f), 1f); val y = ledge + ph * (pool - ledge); val ln = (20f + q[3] * 40f) * u
                drawLine(Color.White.copy(alpha = 0.55f), Offset(x, y), Offset(x, (y + ln).coerceAtMost(pool)), (1f + q[2] * 1.6f) * u, cap = StrokeCap.Round) }
            // moss on the ledge, mist where it lands, and the pool
            for (i in 0 until 7) { val q = s[i + 170]; drawCircle(leaf, (8f + q[1] * 9f) * u, Offset(cx - fw * 0.7f + (i / 6f) * fw * 1.4f, ledge - 4f * u)) }
            drawRect(Brush.verticalGradient(listOf(lerp(water, leaf, 0.45f).copy(alpha = 0.85f), lerp(leaf, Color.Black, 0.5f)), pool, H), Offset(0f, pool), Size(W, H - pool))
            for (i in 0 until 8) { val q = s[i + 180]; val r = (22f + q[2] * 30f) * u * (0.8f + 0.2f * sin(t * (0.8f + q[1]) + q[3] * tau)); val o = Offset(cx + (q[0] - 0.5f) * fw * 1.6f, pool - q[1] * 12f * u)
                glowDot(Color.White.copy(alpha = 0.22f), r, o) }
            for (j in 0 until 3) { val ph = wrap(t * 0.25f + j / 3f, 1f); val rx = fw * (0.5f + ph * 1.4f)
                drawOval(Color.White.copy(alpha = (1f - ph) * 0.3f), Offset(cx - rx, pool + (H - pool) * 0.3f - rx * 0.12f), Size(rx * 2f, rx * 0.24f), style = Stroke(1.2f * u)) }
            // ferns in the corners
            for (sx in listOf(0f, 1f)) for (i in 0 until 6) { val a = (if (sx == 0f) -pi * 0.08f - i * 0.22f else -pi + pi * 0.08f + i * 0.22f) + sin(t * 0.7f + i) * 0.04f + g * 0.25f
                val o = Offset(sx * W, H); val len = m * (0.2f + (i % 3) * 0.05f); val e = Offset(o.x + cos(a) * len, o.y + sin(a) * len)
                val fr = Path(); fr.moveTo(o.x, o.y); fr.quadraticTo(o.x + cos(a) * len * 0.5f, o.y + sin(a) * len * 0.5f - len * 0.2f, e.x, e.y)
                drawPath(fr, lerp(leaf, Color(0xFF3F8A4A), 0.4f), style = Stroke(4f * u, cap = StrokeCap.Round)) }
        }
        "stadium" -> {
            val concrete = lerp(dark, Color(0xFF2A2F3A), 0.5f); val lamp = tone(Color(0xFFF4F8FF), 0.08f); val grass = tone(Color(0xFF2F8A3C), 0.15f)
            fun top(x: Float) = H * (0.5f + 0.1f * sin(x * pi))
            // the floodlights behind the stands: towers, their banks of lamps and the glare
            for ((n, fx) in listOf(0.1f, 0.36f, 0.64f, 0.9f).withIndex()) { val x = fx * W; val y1 = top(fx); val y0 = y1 - H * 0.17f
                drawLine(concrete, Offset(x, y1 + 4f * u), Offset(x, y0), 3f * u)
                val bw = m * 0.07f; val bh = m * 0.035f
                val gl = m * (0.3f + 0.02f * sin(t * 1.3f + n))
                drawCircle(Brush.radialGradient(listOf(lamp.copy(alpha = 0.5f), lamp.copy(alpha = 0.1f), Color.Transparent), Offset(x, y0), gl), gl, Offset(x, y0))
                drawRect(concrete, Offset(x - bw / 2f, y0 - bh / 2f), Size(bw, bh))
                for (r in 0 until 2) for (cI in 0 until 4) drawCircle(lamp, bh * 0.17f, Offset(x - bw / 2f + (cI + 0.5f) * bw / 4f, y0 - bh / 2f + (r + 0.5f) * bh / 2f))
                // its light falling on the pitch
                val bp = Path(); bp.moveTo(x, y0); bp.lineTo(W * 0.5f - W * 0.3f, H); bp.lineTo(W * 0.5f + W * 0.3f, H); bp.close()
                drawPath(bp, Brush.verticalGradient(listOf(lamp.copy(alpha = 0.09f), Color.Transparent), y0, H)) }
            // the stands, higher at the sides, and the people in them: rows of dots, a camera flash here and there
            fillUnder8(concrete.copy(alpha = 0.96f), 60) { x -> top(x) }
            val rowH = H * 0.03f
            for (row in 0 until 9) { val n = (W / (7f * u)).toInt().coerceIn(30, 260)
                for (i in 0 until n) { val q = s[(i * 7 + row * 37) % 200]; val xf = (i + q[0] * 0.6f) / n
                    val y = top(xf) + (row + 0.6f) * rowH + q[1] * 3f * u
                    val flash = sin(t * (0.9f + q[2] * 1.4f) + q[3] * tau + i * 0.37f + row) > 0.992f
                    val col = if (flash) Color.White else lerp(listOf(Color(0xFFE5E5E5), accent, Color(0xFFE5484D), Color(0xFF4A90E2), Color(0xFFF5D547))[(i * 3 + row + (q[2] * 5f).toInt()) % 5], concrete, 0.35f)
                    drawCircle(col.copy(alpha = if (flash) 1f else 0.5f + q[3] * 0.3f), (if (flash) 2.6f else 1.5f) * u, Offset(xf * W, y)) } }
            val rim = Path(); for (i in 0..60) { val x = i / 60f; if (i == 0) rim.moveTo(0f, top(0f)) else rim.lineTo(x * W, top(x)) }
            drawPath(rim, lerp(concrete, fg, 0.45f), style = Stroke(2.5f * u))
            // the pitch: mown in stripes, a white line round it
            val py = H * 0.8f
            clipRect(0f, py - H * 0.02f, W, H) {
                drawOval(grass, Offset(-W * 0.25f, py), Size(W * 1.5f, H * 0.6f))
                for (i in 0 until 9) if (i % 2 == 0) { val st = Path(); val x0 = W * 0.5f + (i - 4.5f) * W * 0.2f; val x1 = W * 0.5f + (i - 3.5f) * W * 0.2f
                    st.moveTo(W * 0.5f + (x0 - W * 0.5f) * 0.55f, py); st.lineTo(W * 0.5f + (x1 - W * 0.5f) * 0.55f, py); st.lineTo(x1, H); st.lineTo(x0, H); st.close()
                    drawPath(st, Color.White.copy(alpha = 0.06f)) }
                drawOval(Color.White.copy(alpha = 0.55f), Offset(-W * 0.2f, py + H * 0.025f), Size(W * 1.4f, H * 0.55f), style = Stroke(1.6f * u))
                drawOval(Color.White.copy(alpha = 0.45f), Offset(W * 0.5f - m * 0.13f, py + H * 0.09f), Size(m * 0.26f, m * 0.08f), style = Stroke(1.4f * u))
            }
        }
    }
}

private fun DrawScope.drawFx8Part4(k: String, t: Float, s: List<FloatArray>, accent: Color, fg: Color, bg: Color, tint: Color?, together: Set<String>) {
    val W = size.width; val H = size.height; val u = fxUnit()
    val pi = PI.toFloat(); val tau = 2f * pi
    val m = minOf(W, H)
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    fun tone(natural: Color, lean: Float = 0.35f): Color = if (tint != null) lerp(natural, tint, 0.65f) else lerp(natural, accent, lean)
    val dark = lerp(bg, Color.Black, 0.55f)
    // A sun's light over the whole window, strongest round the sun itself
    fun light(c: Color, at: Offset, strength: Float) =
        drawRect(Brush.radialGradient(listOf(c.copy(alpha = 0.42f * strength), c.copy(alpha = 0.15f * strength), Color.Transparent), at, maxOf(W, H) * 0.9f))
    // The mouth of a cave: a ragged ring round (cx, cy)
    fun mouth(cx: Float, cy: Float, rx: Float, ry: Float, a: Float): Offset {
        val k2 = 1f + 0.10f * sin(3f * a + 1f) + 0.06f * sin(7f * a + 2f) + 0.035f * sin(13f * a + 0.5f)
        return Offset(cx + cos(a) * rx * k2, cy + sin(a) * ry * k2)
    }
    fun cave(cx: Float, cy: Float, rx: Float, ry: Float, rock: Color) {
        val p = Path(); p.fillType = PathFillType.EvenOdd
        p.addRect(Rect(-2f, -2f, W + 2f, H + 2f))
        val edge = Path()
        for (i in 0..96) { val o = mouth(cx, cy, rx, ry, i / 96f * tau)
            if (i == 0) { p.moveTo(o.x, o.y); edge.moveTo(o.x, o.y) } else { p.lineTo(o.x, o.y); edge.lineTo(o.x, o.y) } }
        p.close(); edge.close()
        val stone = Brush.radialGradient(listOf(lerp(rock, fg, 0.2f), rock, lerp(rock, Color.Black, 0.65f)), Offset(cx, cy), maxOf(W, H) * 0.8f)
        drawPath(p, stone)
        drawPath(edge, lerp(rock, fg, 0.45f).copy(alpha = 0.35f), style = Stroke(2f * u))   // (under the spikes: it runs on down them)
        // (8.4.16, the owner's: the spikes looked like they were floating, "like the castle not fully in the ground") the
        // stalactites and stalagmites grow out of the rock: each one's root runs along the mouth's own edge and on into
        // the rock (in the rock's own stone, so that part isn't seen and no corner hangs in the air), it hangs (or stands)
        // straight, tapering to its point on curved sides, with a lit side and a shadow side; none on a steep wall.
        val rim = lerp(rock, fg, 0.45f).copy(alpha = 0.35f)
        // (where each goes: CaveSpikeRules, by the edge of the roof and the floor)
        // (worked out once for the window's size, not each frame)
        val key = listOf(cx, cy, rx, ry, u, System.identityHashCode(s).toFloat())
        val spikes = caveSpikes?.takeIf { it.first == key }?.second ?: run {
            val roof = (0..400).map { val o = mouth(cx, cy, rx, ry, pi + pi * it / 400f); o.x to o.y }
            val floor = (0..400).map { val o = mouth(cx, cy, rx, ry, pi * it / 400f); o.x to o.y }
            (org.omarchy.music.CaveSpikeRules.place(roof, (0 until 11).map { s[it + 60] }, true, cx, rx, 0.85f, 22f..82f, 8f..18f, u).map { it to true } +
                org.omarchy.music.CaveSpikeRules.place(floor, (0 until 7).map { s[it + 80] }, false, cx, rx, 0.8f, 16f..54f, 9f..21f, u).map { it to false })
                .also { caveSpikes = key to it }
        }
        val looks = ArrayList<Triple<Path, Path, Path>>()   // each one's shadow side, lit edge and far edge
        for ((sp, down) in spikes) {
            val dir = if (down) 1f else -1f; val sink = org.omarchy.music.CaveSpikeRules.SINK * u
            val x = sp.x; val w = sp.wd
            val tip = Offset(x + sp.lean * w, sp.inner + dir * sp.len)
            val l0 = Offset(x - w, sp.left); val r0 = Offset(x + w, sp.right)
            val cl = Offset(x - w * 0.55f + sp.lean * w * 0.3f, sp.inner + dir * sp.len * 0.45f)
            val cr = Offset(x + w * 0.55f + sp.lean * w * 0.3f, sp.inner + dir * sp.len * 0.45f)
            val rootY = sp.outer - dir * sink   // (inside the rock, in the rock's own stone: not seen)
            val body = Path(); body.moveTo(x - w, rootY); body.lineTo(l0.x, l0.y); body.quadraticTo(cl.x, cl.y, tip.x, tip.y)
            body.quadraticTo(cr.x, cr.y, r0.x, r0.y); body.lineTo(x + w, rootY); body.close()
            drawPath(body, stone)
            val shade = Path(); shade.moveTo(x + sp.lean * w * 0.2f, rootY); shade.lineTo(x, sp.inner)
            shade.quadraticTo((x + tip.x) / 2f + w * 0.08f, (sp.inner + tip.y) / 2f, tip.x, tip.y)
            shade.quadraticTo(cr.x, cr.y, r0.x, r0.y); shade.lineTo(x + w, rootY); shade.close()
            val lit = Path(); lit.moveTo(l0.x, l0.y); lit.quadraticTo(cl.x, cl.y, tip.x, tip.y)
            val far = Path(); far.moveTo(tip.x, tip.y); far.quadraticTo(cr.x, cr.y, r0.x, r0.y)
            looks += Triple(shade, lit, far)
        }
        // their shading only where they hang in the opening (inside the rock they are the rock)
        clipPath(edge) {
            for ((shade, lit, far) in looks) {
                drawPath(shade, Color.Black.copy(alpha = 0.2f))
                drawPath(lit, rim, style = Stroke(1.6f * u, cap = StrokeCap.Round))
                drawPath(far, rim.copy(alpha = rim.alpha * 0.4f), style = Stroke(1.2f * u, cap = StrokeCap.Round))
            }
        }
    }
    when (k) {
        "stage" -> {
            val metal = lerp(dark, fg, 0.3f); val floor = lerp(dark, Color.Black, 0.35f); val stageY = H * 0.8f
            fun lightCol(i: Int): Color = if (tint != null) lerp(tint, STAGE_LIGHTS[i % STAGE_LIGHTS.size], 0.3f) else if (i % 3 == 0) accent else lerp(STAGE_LIGHTS[i % STAGE_LIGHTS.size], accent, 0.25f)
            // the glow of the back wall
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.2f), Color.Transparent), H * 0.3f, stageY), Offset(0f, H * 0.3f), Size(W, stageY - H * 0.3f))
            // the truss across the top, and the lamps hung from it, each throwing a beam that swings
            val ty0 = H * 0.085f; val ty1 = H * 0.115f
            val lamps = 7
            for (i in 0 until lamps) { val x = W * (0.1f + i * 0.8f / (lamps - 1)); val o = Offset(x, ty1 + 9f * u)
                val a = pi / 2f + sin(t * (0.5f + (i % 3) * 0.17f) + i * 1.3f) * 0.42f; val len = stageY - o.y + 10f * u
                val end = Offset(o.x + cos(a) * len, o.y + sin(a) * len); val sp = m * 0.07f
                val bp = Path(); bp.moveTo(o.x - 3f * u, o.y); bp.lineTo(o.x + 3f * u, o.y); bp.lineTo(end.x + sp, end.y); bp.lineTo(end.x - sp, end.y); bp.close()
                drawPath(bp, Brush.linearGradient(listOf(lightCol(i).copy(alpha = 0.4f), lightCol(i).copy(alpha = 0.06f)), o, end))
                drawOval(lightCol(i).copy(alpha = 0.22f), Offset(end.x - sp * 1.2f, stageY - 3f * u), Size(sp * 2.4f, 10f * u)) }
            drawLine(metal, Offset(0f, ty0), Offset(W, ty0), 2.2f * u); drawLine(metal, Offset(0f, ty1), Offset(W, ty1), 2.2f * u)
            var zx = 0f; var zi = 0; val zs = (ty1 - ty0) * 1.2f
            while (zx < W) { drawLine(metal.copy(alpha = 0.8f), Offset(zx, if (zi % 2 == 0) ty0 else ty1), Offset(zx + zs, if (zi % 2 == 0) ty1 else ty0), 1.2f * u); zx += zs; zi++ }
            for (i in 0 until lamps) { val x = W * (0.1f + i * 0.8f / (lamps - 1))
                drawRect(metal, Offset(x - 5f * u, ty1), Size(10f * u, 9f * u)); drawCircle(lightCol(i), 3.4f * u, Offset(x, ty1 + 9f * u)) }
            // the stage itself, its front edge lit, and the speakers stacked at both sides
            drawRect(floor, Offset(0f, stageY), Size(W, H - stageY))
            drawLine(lerp(metal, accent, 0.5f), Offset(0f, stageY), Offset(W, stageY), 2.5f * u)
            val sw = m * 0.12f; val sh = (stageY - H * 0.5f)
            for (sx in listOf(W * 0.02f, W * 0.98f - sw)) {
                drawRoundRect(lerp(dark, Color.Black, 0.5f), Offset(sx, stageY - sh), Size(sw, sh), androidx.compose.ui.geometry.CornerRadius(4f * u))
                for (j in 0 until 3) { val o = Offset(sx + sw / 2f, stageY - sh + (j + 0.5f) * sh / 3f); val r = minOf(sw, sh / 3f) * 0.36f * (1f + 0.04f * sin(t * 9f + j))
                    drawCircle(lerp(dark, fg, 0.22f), r, o); drawCircle(lerp(dark, Color.Black, 0.6f), r * 0.45f, o); drawCircle(metal.copy(alpha = 0.6f), r, o, style = Stroke(1f * u)) } }
            // a drum riser and a microphone waiting in the middle
            drawRect(lerp(dark, Color.Black, 0.2f), Offset(W * 0.5f - m * 0.1f, stageY - m * 0.03f), Size(m * 0.2f, m * 0.03f))
            drawCircle(lerp(dark, fg, 0.25f), m * 0.03f, Offset(W * 0.5f, stageY - m * 0.065f), style = Stroke(2f * u))
            drawLine(metal, Offset(W * 0.38f, stageY), Offset(W * 0.38f, stageY - m * 0.13f), 1.4f * u); drawCircle(metal, 2.6f * u, Offset(W * 0.38f, stageY - m * 0.13f))
        }
        "hammock" -> {
            val bark = lerp(Color(0xFF4A3524), dark, 0.35f); val leaf = lerp(Color(0xFF2F7A3C), dark, 0.3f); val cloth = tone(Color(0xFFEADBB8), 0.18f)
            fun bez(p0: Offset, p1: Offset, p2: Offset, f: Float) = Offset((1 - f) * (1 - f) * p0.x + 2 * (1 - f) * f * p1.x + f * f * p2.x, (1 - f) * (1 - f) * p0.y + 2 * (1 - f) * f * p1.y + f * f * p2.y)
            val swing = sin(t * 0.7f) * W * 0.012f + g * W * 0.025f
            val hooks = ArrayList<Offset>()
            for (sx in listOf(-1f, 1f)) { val mid = W * 0.5f
                val p0 = Offset(mid + sx * W * 0.46f, H); val p1 = Offset(mid + sx * W * 0.3f, H * 0.72f); val p2 = Offset(mid + sx * W * 0.34f + g * 8f * u, H * 0.36f)
                val tr = Path(); tr.moveTo(p0.x, p0.y); tr.quadraticTo(p1.x, p1.y, p2.x, p2.y)
                drawPath(tr, bark, style = Stroke(11f * u, cap = StrokeCap.Round))
                for (j in 1..7) { val o = bez(p0, p1, p2, j / 8f); drawLine(lerp(bark, Color.Black, 0.3f), Offset(o.x - 5f * u, o.y), Offset(o.x + 5f * u, o.y - 2f * u), 1f * u) }
                // its fronds, drooping, lifting in the wind
                for (j in 0 until 8) { val a = -pi * (0.02f + j / 7f * 0.96f); val len = m * (0.2f + (j % 3) * 0.03f)
                    val lift = sin(t * 0.8f + j + sx) * 0.05f + g * 0.3f
                    val e = Offset(p2.x + cos(a) * len, p2.y + sin(a) * len * 0.55f + len * (0.42f - lift))
                    val fr = Path(); fr.moveTo(p2.x, p2.y); fr.quadraticTo(p2.x + cos(a) * len * 0.55f, p2.y + sin(a) * len * 0.6f - len * 0.12f, e.x, e.y)
                    drawPath(fr, lerp(leaf, if (j % 2 == 0) Color.Black else Color(0xFF4F9A4A), 0.2f), style = Stroke(4.5f * u, cap = StrokeCap.Round)) }
                hooks.add(bez(p0, p1, p2, 0.52f)) }
            // the hammock: ropes to each palm, and the cloth hanging between, striped
            val l = hooks[0]; val r = hooks[1]; val span = r.x - l.x
            val a0 = Offset(l.x + span * 0.14f, l.y + H * 0.035f); val b0 = Offset(r.x - span * 0.14f, r.y + H * 0.035f)
            val sag = H * 0.1f; val low = Offset((a0.x + b0.x) / 2f + swing, (a0.y + b0.y) / 2f + sag)
            drawLine(lerp(cloth, dark, 0.4f), l, a0, 1.6f * u); drawLine(lerp(cloth, dark, 0.4f), r, b0, 1.6f * u)
            val bed = Path(); bed.moveTo(a0.x, a0.y); bed.quadraticTo(low.x, low.y + sag * 0.25f, b0.x, b0.y); bed.quadraticTo(low.x, low.y + sag * 1.5f, a0.x, a0.y); bed.close()
            drawPath(bed, cloth)
            for (j in 1..5) { val f = j / 6f; val c1 = Offset(low.x, low.y + sag * (0.25f + 1.25f * f))
                val st = Path(); st.moveTo(a0.x, a0.y); st.quadraticTo(c1.x, c1.y, b0.x, b0.y)
                drawPath(st, (if (j % 2 == 0) tone(Color(0xFFD9603C), 0.2f) else lerp(cloth, dark, 0.25f)).copy(alpha = 0.7f), style = Stroke(1.6f * u)) }
        }
        "cave" -> cave(W * 0.5f, H * 0.5f, W * 0.4f, H * 0.36f, lerp(dark, Color(0xFF2A2420), 0.55f))
        "seacave" -> {
            val rock = lerp(dark, Color(0xFF1F2A30), 0.55f); val sea = tone(Color(0xFF1F8FA8), 0.35f); val cx = W * 0.5f; val cy = H * 0.44f
            cave(cx, cy, W * 0.42f, H * 0.33f, rock)
            // the sea coming in across the floor: it rises and draws back, foam at its edge
            val line = H * (0.76f + 0.012f * sin(t * 0.5f))
            fun front(x: Float) = line + sin(x * 11f + t * 0.7f) * 3f * u + sin(x * 29f - t * 0.4f) * 1.5f * u
            fillUnder8(Brush.verticalGradient(listOf(lerp(sea, Color.White, 0.3f).copy(alpha = 0.7f), sea.copy(alpha = 0.85f), lerp(sea, Color.Black, 0.6f).copy(alpha = 0.95f)), line, H), 48) { x -> front(x) }
            val foam = Path(); for (i in 0..48) { val x = i / 48f; if (i == 0) foam.moveTo(0f, front(0f)) else foam.lineTo(x * W, front(x)) }
            drawPath(foam, Color.White.copy(alpha = 0.6f), style = Stroke(2f * u, cap = StrokeCap.Round))
            for (j in 0 until 6) { val d = (j + 1) / 7f; val y = line + (H - line) * d
                val p = Path(); p.moveTo(0f, y); var x = 0f
                while (x <= W) { p.lineTo(x, y + sin(x / W * (9f + j) + t * 0.6f + j * 2f) * (1.5f + d * 3f) * u); x += 12f * u }
                drawPath(p, Color.White.copy(alpha = 0.06f + d * 0.08f), style = Stroke((0.8f + d * 1.4f) * u)) }
            // the water's light wavering on the roof
            for (i in 0 until 7) { val q = s[i + 150]; val a = pi * (1.2f + (i + q[0]) / 7f * 0.6f); val o = mouth(cx, cy, W * 0.42f, H * 0.33f, a)
                val y = o.y - (10f + q[1] * 26f) * u; val half = (16f + q[2] * 26f) * u
                val p = Path(); p.moveTo(o.x - half, y)
                for (j in 1..8) { val f = j / 8f; p.lineTo(o.x - half + f * half * 2f, y + sin(f * 9f + t * (1.2f + q[3]) + i) * 2.5f * u) }
                drawPath(p, lerp(sea, Color.White, 0.6f).copy(alpha = 0.1f + 0.14f * (0.5f + 0.5f * sin(t * (0.9f + q[2]) + q[3] * tau))), style = Stroke(1.4f * u, cap = StrokeCap.Round)) }
        }
    }
}
