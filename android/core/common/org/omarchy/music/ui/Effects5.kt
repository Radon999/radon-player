package org.omarchy.music.ui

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
import org.omarchy.music.WindRules
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 5.3.39: a tree in autumn shedding its leaves, a tree in pink blossom shedding its petals, and Wind: still air, then
 *  now and then a gust. With Wind on, the gusts carry off whatever is falling: the trees' leaves and petals, and
 *  Falling petals' and Autumn leaves' too (the owner's wish: the two together act on each other). Drawn by [drawFx5]. */
internal val SEASON_FX: List<LookFx.Fx> = listOf(
    LookFx.Fx("autumntree", "Autumn tree", "A tree in autumn colours, its leaves slowly falling and drifting away", true),
    LookFx.Fx("blossomtree", "Blossom tree", "A tree in pink blossom, its petals slowly falling and drifting away", true),
    LookFx.Fx("ocean", "Ocean", "Under the sea: deep water with rays of sunlight coming down from the surface", true),
    LookFx.Fx("wind", "Wind", "Still air, then now and then a gust sweeps across; with falling leaves or petals, it blows them away", true),
)

/** v brought round into 0 until m (a leaf carried off one side comes back in at the other). */
internal fun wrap(v: Float, m: Float) = ((v % m) + m) % m

/** How far the wind has carried something sideways that has been falling for [age] seconds (0 with Wind off). */
internal fun DrawScope.windPush(on: Boolean, t: Float, age: Float, weight: Float): Float =
    if (!on) 0f else WindRules.carried(t, age) * size.width * 0.42f * weight

private val AUTUMN = listOf(Color(0xFFE0782A), Color(0xFFC9402A), Color(0xFFE8B23A), Color(0xFFA8461F), Color(0xFFD9932E))
private val BLOSSOM = listOf(Color(0xFFF7A8CF), Color(0xFFE86FA8), Color(0xFFFFD3E6), Color(0xFFD94F92), Color(0xFFFBC2DC))

/** Draws k if it is one of [SEASON_FX] (true), else nothing (false). together: every effect on with it (Wind blows the others). */
internal fun DrawScope.drawFx5(k: String, t: Float, s: List<FloatArray>, accent: Color, tint: Color?, together: Set<String>): Boolean {
    val W = size.width; val H = size.height; val u = density
    val tau = 2f * PI.toFloat()
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    when (k) {
        "autumntree", "blossomtree" -> {
            val pink = k == "blossomtree"
            val cols = tint?.let { listOf(it, lerp(it, Color.White, 0.3f), lerp(it, Color.Black, 0.25f), lerp(it, Color.White, 0.55f), lerp(it, Color.Black, 0.1f)) }
                ?: if (pink) BLOSSOM else AUTUMN
            // The tree: in the lower left, as big as the screen's narrow side allows; it leans a little in a gust
            val r = minOf(W, H) * 0.34f
            val bx = W * 0.24f; val trunkH = r * 1.05f
            val sway = g * r * 0.07f + sin(t * 0.4f) * r * 0.006f
            val cx = bx + sway; val cy = H - trunkH - r * 0.3f
            val bark = Color(0xFF3E2A1E)
            // trunk and the main branches, thick at the foot
            val trunk = Path(); trunk.moveTo(bx - r * 0.09f, H); trunk.quadraticTo(bx - r * 0.05f, H - trunkH * 0.5f, cx - r * 0.03f, cy + r * 0.25f)
            trunk.lineTo(cx + r * 0.03f, cy + r * 0.25f); trunk.quadraticTo(bx + r * 0.05f, H - trunkH * 0.5f, bx + r * 0.09f, H); trunk.close()
            drawPath(trunk, bark.copy(alpha = 0.9f))
            for (b in 0 until 5) { val a = -PI.toFloat() / 2f + (b - 2) * 0.42f
                val from = Offset(cx + (bx - cx) * 0.3f, cy + r * 0.32f)
                val to = Offset(cx + cos(a) * r * 0.72f, cy + r * 0.1f + sin(a) * r * 0.55f)
                drawLine(bark.copy(alpha = 0.85f), from, to, (6f - kotlin.math.abs(b - 2)) * u, cap = StrokeCap.Round) }
            // the crown: many soft clusters of leaves (or blossom) in a wide dome, darker underneath
            for (i in 0 until 90) { val p = s[(i * 2) % 200]; val q = s[(i * 2 + 1) % 200]
                val ang = p[0] * tau; val rad = kotlin.math.sqrt(p[1])
                val x = cx + cos(ang) * rad * r * 1.05f + sin(t * 0.8f + p[3] * 6f) * (1.2f + g * 5f) * u
                val y = cy + sin(ang) * rad * r * 0.62f
                val under = ((y - cy) / (r * 0.62f)).coerceIn(-1f, 1f)
                val c = lerp(cols[i % cols.size], Color.Black, (0.12f + under * 0.14f).coerceIn(0f, 0.3f))
                drawCircle(c.copy(alpha = 0.55f + q[2] * 0.25f), r * (0.11f + q[0] * 0.09f), Offset(x, y)) }
            // what falls: each leaf (petal) leaves the crown, drifts down and away, and turns as it goes;
            // a gust carries it off (Wind on)
            for (i in 0 until 34) { val p = s[(i * 5 + 3) % 200]
                val cyc = 9f + p[2] * 8f; val ph = ((t / cyc + p[3]) % 1f + 1f) % 1f; val age = ph * cyc
                val ang = p[0] * tau; val sx = cx + cos(ang) * kotlin.math.sqrt(p[1]) * r; val sy = cy + sin(ang) * kotlin.math.sqrt(p[1]) * r * 0.5f
                val y = sy + ph * (H - sy + 30f * u)
                val x = sx + ph * W * (0.18f + p[1] * 0.22f) + sin(age * (1.1f + p[2]) + p[3] * 6f) * 16f * u + windPush(windy, t, age, 0.7f + p[2] * 0.6f)
                if (x > W + 20f * u) continue
                val fade = (ph / 0.06f).coerceIn(0f, 1f) * ((1f - ph) / 0.12f).coerceIn(0f, 1f)
                val c = Offset(x, y); val col = cols[i % cols.size].copy(alpha = 0.75f * fade)
                rotate(age * (60f + p[0] * 90f) * (if (i % 2 == 0) 1f else -1f) + g * 120f, c) {
                    if (pink) drawOval(col, Offset(x - 5f * u, y - 3.2f * u), Size(10f * u, 6.4f * u))
                    else { val leaf = Path(); leaf.moveTo(x, y - 7f * u); leaf.quadraticTo(x + 6f * u, y, x, y + 7f * u); leaf.quadraticTo(x - 6f * u, y, x, y - 7f * u)
                        drawPath(leaf, col); drawLine(lerp(col, Color.Black, 0.3f), Offset(x, y - 6f * u), Offset(x, y + 6f * u), 0.7f * u) }
                } }
        }
        // Under the sea (5.3.39): the water darkening with depth, the bright rippling surface at the top, rays of
        // sunlight slanting down from it (slowly swaying, brightening and dimming) and specks drifting in the water.
        // It is a backdrop: drawn before every other effect (FxLayerRules), so jellyfish, koi and coral swim in it.
        "ocean" -> {
            val sea = tint ?: Color(0xFF0B5C7A)
            drawRect(Brush.verticalGradient(listOf(lerp(sea, Color(0xFF8FE3F0), 0.35f), sea, lerp(sea, Color(0xFF01070D), 0.8f)), 0f, H))
            // the surface, seen from below: a bright wavy band
            val surf = Path(); surf.moveTo(0f, 0f); var x = 0f
            while (x <= W + 8f * u) { surf.lineTo(x, H * 0.03f + sin(x / W * 9f + t * 0.8f) * 4f * u + sin(x / W * 23f - t * 1.3f) * 2f * u); x += 8f * u }
            surf.lineTo(W + 8f * u, 0f); surf.close()
            drawPath(surf, Color.White.copy(alpha = 0.16f))
            // rippling light just under the surface
            for (j in 0 until 5) { val y0 = H * (0.05f + j * 0.035f); val path = Path(); var xx = 0f
                path.moveTo(0f, y0)
                while (xx <= W) { path.lineTo(xx, y0 + sin(xx / W * (14f + j * 3f) + t * (0.9f + j * 0.2f) + j) * 3f * u); xx += 10f * u }
                drawPath(path, Color.White.copy(alpha = 0.07f - j * 0.01f), style = Stroke(1.4f * u)) }
            // the god rays: all leaning the same way, as sunlight does, each its own width and strength
            for (i in 0 until 9) { val p = s[i + 170]
                val len = H * (0.75f + p[1] * 0.35f)
                val slant = 0.22f + (p[0] - 0.5f) * 0.1f + sin(t * (0.05f + p[2] * 0.04f) + p[3] * tau) * 0.04f
                val top = W * (-0.05f + p[0] * 1.0f) + sin(t * 0.07f + p[2] * tau) * W * 0.03f
                val w0 = W * (0.025f + p[3] * 0.05f); val w1 = w0 * 2.6f
                val shine = sin(t * (0.2f + p[2] * 0.25f) + p[3] * tau); val a = 0.06f + 0.07f * shine * shine
                val beam = Path(); beam.moveTo(top - w0 / 2f, 0f); beam.lineTo(top + w0 / 2f, 0f)
                beam.lineTo(top + slant * len + w1 / 2f, len); beam.lineTo(top + slant * len - w1 / 2f, len); beam.close()
                drawPath(beam, Brush.verticalGradient(listOf(Color.White.copy(alpha = a), Color.White.copy(alpha = a * 0.4f), Color.Transparent), 0f, len)) }
            // specks in the water, sinking slowly and swaying
            for (i in 0 until 40) { val p = s[i + 120]
                val y = wrap(p[1] * H + t * (4f + p[2] * 6f) * u, H); val xx = p[0] * W + sin(t * 0.3f + p[3] * tau) * 10f * u
                drawCircle(Color.White.copy(alpha = 0.12f + p[3] * 0.18f), (0.8f + p[2] * 1.4f) * u, Offset(xx, y)) }
        }
        "wind" -> {
            if (g < 0.01f) return true   // still air: nothing to see until the next gust
            val c = tint ?: Color.White
            // streaks of moving air sweeping across, each a long soft curve, as strong as the gust
            for (i in 0 until 18) { val p = s[(i * 7 + 11) % 200]
                val len = (80f + p[2] * 140f) * u
                val x = ((p[0] + t * (0.45f + p[2] * 0.35f)) % 1.5f - 0.25f) * W
                val y = p[1] * H + sin(t * 1.3f + p[3] * 6f) * 10f * u
                val path = Path(); path.moveTo(x, y)
                path.cubicTo(x + len * 0.3f, y - 8f * u * (p[3] - 0.5f), x + len * 0.6f, y + 10f * u * (p[3] - 0.5f), x + len, y - 4f * u)
                if (i % 4 == 0) path.quadraticTo(x + len + 14f * u, y - 14f * u, x + len + 4f * u, y - 22f * u)   // now and then a little curl at its end
                drawPath(path, Brush.horizontalGradient(listOf(Color.Transparent, c.copy(alpha = 0.32f * g), c.copy(alpha = 0.05f * g)), x, x + len),
                    style = Stroke((1.2f + p[1] * 1.4f) * u, cap = StrokeCap.Round)) }
            // and specks of dust carried along with it
            for (i in 0 until 30) { val p = s[(i * 3 + 101) % 200]
                val x = ((p[0] + t * (0.6f + p[1] * 0.4f)) % 1.2f - 0.1f) * W
                drawCircle(c.copy(alpha = 0.4f * g * p[3]), (0.8f + p[2] * 1.2f) * u, Offset(x, p[1] * H + sin(t * 2f + p[0] * 9f) * 14f * u)) }
        }
        else -> return false
    }
    return true
}
