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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.omarchy.music.WindRules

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

/** The trees' own fixed randomness (more than the effects' shared 200): where each cluster, leaf and falling one is. */
private val TREE: List<FloatArray> by lazy { java.util.Random(23).let { r -> List(740) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } } }

private val AUTUMN = listOf(Color(0xFFE0782A), Color(0xFFC9402A), Color(0xFFE8B23A), Color(0xFFA8461F), Color(0xFFD9932E))
private val BLOSSOM = listOf(Color(0xFFF7A8CF), Color(0xFFE86FA8), Color(0xFFFFD3E6), Color(0xFFD94F92), Color(0xFFFBC2DC))

/** A tree's branches (x, y, x1, y1, width for each) and its crown's and leaves' colours, as worked out for one room. */
private class TreeShape(val segs: FloatArray, val crown: LongArray, val leaves: LongArray)
private val treeShapes = java.util.concurrent.ConcurrentHashMap<String, TreeShape>()   // (a card's video is drawn beside the screen)

/** The effects drawn here: any other is passed by at once, before anything is worked out for it (6.0). */
private val FX5_KEYS: Set<String> = SEASON_FX.map { it.key }.toHashSet()

/** Draws k if it is one of [SEASON_FX] (true), else nothing (false). together: every effect on with it (Wind blows the others). */
internal fun DrawScope.drawFx5(k: String, t: Float, s: List<FloatArray>, accent: Color, tint: Color?, together: Set<String>): Boolean {
    if (k !in FX5_KEYS) return false
    val W = size.width; val H = size.height; val u = fxUnit()
    val tau = 2f * PI.toFloat()
    val windy = "wind" in together
    val g = if (windy) WindRules.gust(t) else 0f
    when (k) {
        "autumntree", "blossomtree" -> {
            val pink = k == "blossomtree"
            val cols = tint?.let { listOf(it, lerp(it, Color.White, 0.3f), lerp(it, Color.Black, 0.25f), lerp(it, Color.White, 0.55f), lerp(it, Color.Black, 0.1f)) }
                ?: if (pink) BLOSSOM else AUTUMN
            // The tree (6.0, redrawn after the owner's photo): a big trunk standing in the middle of the bottom, its
            // branches spreading up and out, and the crown filling only the top of the screen, past its edges, lit
            // from behind. The leaves (petals) fall from the crown all the way down, and lie on the ground at the foot.
            val m = minOf(W, H)
            val bark = if (pink) Color(0xFF5A3A48) else Color(0xFF5A3C28)
            // in a gust the crown and the branches lean, the higher the more; the trunk stands
            val lean = g * m * 0.05f + sin(t * 0.4f) * m * 0.004f
            val forkY = H * 0.52f; val foot = W * 0.5f
            fun bend(x: Float, y: Float) = x + lean * ((forkY + H * 0.1f - y) / (forkY + H * 0.1f)).coerceIn(0f, 1f)
            // the sun behind it, a soft warm glow in the middle of the crown
            val glowAt = Offset(foot, H * 0.4f); val glowR = m * 0.75f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1C8).copy(alpha = 0.5f), Color(0xFFFFE2A0).copy(alpha = 0.18f), Color.Transparent), glowAt, glowR), glowR, glowAt)
            // the trunk: wide at the foot with a flare of roots, narrowing to where it forks
            val tw0 = m * 0.1f; val tw1 = m * 0.048f
            val trunk = Path(); trunk.moveTo(foot - tw0 * 1.6f, H)
            trunk.quadraticTo(foot - tw0 * 0.7f, H - m * 0.04f, foot - tw0 * 0.62f, H - m * 0.12f)
            trunk.quadraticTo(foot - tw1 * 1.2f, (H + forkY) / 2f, bend(foot - tw1, forkY), forkY)
            trunk.lineTo(bend(foot + tw1, forkY), forkY)
            trunk.quadraticTo(foot + tw1 * 1.1f, (H + forkY) / 2f, foot + tw0 * 0.6f, H - m * 0.12f)
            trunk.quadraticTo(foot + tw0 * 0.75f, H - m * 0.04f, foot + tw0 * 1.7f, H); trunk.close()
            drawPath(trunk, bark)
            // the branches: grown the same way every time, four from the fork, each splitting again up into the crown
            // (the branches and the crown's colours don't change from one frame to the next: worked out once for this tree
            // in this room and kept, 6.0, where every frame grew the branches again and blended some 1,900 colours)
            val crx = W * 0.74f; val cry = H * 0.32f; val ccy = H * 0.04f
            val shapeKey = k + "|" + (tint?.value ?: 0UL) + "|" + W + "|" + H
            val shape = treeShapes[shapeKey] ?: run {
            val segs = ArrayList<Float>()
            val rnd = java.util.Random(31)
            val kx = (W / H * 1.6f).coerceIn(0.8f, 2.5f)   // wider on a wide screen, so the crown spans it
            fun grow(x: Float, y: Float, a: Float, len: Float, w: Float, depth: Int) {
                val x1 = x + cos(a) * len * kx; val y1 = y + sin(a) * len
                segs.add(x); segs.add(y); segs.add(x1); segs.add(y1); segs.add(w)
                // (no "return" here: this is inside run { }, and the phone's packaging can't take one there)
                val n = if (depth >= 4 || y1 < 0f) 0 else if (depth == 0) 4 else if (rnd.nextFloat() < 0.4f) 3 else 2
                for (i in 0 until n) { val spread = (i - (n - 1) / 2f) * 0.5f
                    // (kept pointing upward, so no branch pokes out sideways under the crown)
                    val na = (a + spread + (rnd.nextFloat() - 0.5f) * 0.3f).coerceIn(-PI.toFloat() + 0.45f, -0.45f)
                    grow(x1, y1, na, len * (0.6f + rnd.nextFloat() * 0.15f), w * 0.62f, depth + 1) }
            }
            for (i in 0 until 4) grow(foot + (i - 1.5f) * tw1 * 0.5f, forkY + m * 0.01f, -PI.toFloat() / 2f + (i - 1.5f) * 0.5f, H * 0.17f, tw1 * 1.3f, 1)
            // the crown's clusters: lighter where the sun comes through the middle and darker along its underside
            val crown = LongArray(260) { i -> val p = TREE[i]
                val ang = p[0] * tau; val rad = kotlin.math.sqrt(p[1])
                val y = ccy + sin(ang) * rad * cry; val x = foot + cos(ang) * rad * crx
                val under = ((y - ccy) / cry).coerceIn(-1f, 1f)
                val sun = (1f - kotlin.math.hypot((x - glowAt.x) / crx, (y - glowAt.y) / cry)).coerceIn(0f, 1f)
                lerp(lerp(cols[i % cols.size], Color.Black, (0.1f + under * 0.2f).coerceIn(0f, 0.32f)), Color(0xFFFFF1C8), sun * 0.28f)
                    .copy(alpha = 0.55f + p[2] * 0.3f).value.toLong() }
            val leaves = LongArray(380) { i -> lerp(cols[(i + 2) % cols.size], Color.White, TREE[260 + i][3] * 0.2f).copy(alpha = 0.7f).value.toLong() }
            if (treeShapes.size > 6) treeShapes.clear()
            TreeShape(segs.toFloatArray(), crown, leaves).also { treeShapes[shapeKey] = it }
            }
            run { val sg = shape.segs; var i = 0
                while (i + 4 < sg.size) { drawLine(bark, Offset(bend(sg[i], sg[i + 1]), sg[i + 1]), Offset(bend(sg[i + 2], sg[i + 3]), sg[i + 3]), sg[i + 4], cap = StrokeCap.Round); i += 5 } }
            // the crown: soft clusters across the top, out past both sides and the top edge
            for (i in 0 until 260) { val p = TREE[i]
                val ang = p[0] * tau; val rad = kotlin.math.sqrt(p[1])
                val y = ccy + sin(ang) * rad * cry; if (y < -m * 0.12f) continue
                val x = bend(foot + cos(ang) * rad * crx, y) + sin(t * 0.8f + p[3] * 6f) * (1.2f + g * 6f) * u
                drawCircle(Color(shape.crown[i].toULong()), m * (0.035f + p[3] * 0.04f), Offset(x, y)) }
            // single leaves over the clusters, for its texture, and a ragged edge along its underside
            for (i in 0 until 380) { val p = TREE[260 + i]
                val ang = p[0] * tau; val rad = kotlin.math.sqrt(p[1]) * 1.04f
                val y = ccy + sin(ang) * rad * cry; if (y < -m * 0.03f) continue
                val x = bend(foot + cos(ang) * rad * crx, y) + sin(t * 1.1f + p[2] * 6f) * (1f + g * 7f) * u
                drawOval(Color(shape.leaves[i].toULong()), Offset(x - m * 0.012f, y - m * 0.008f), Size(m * 0.024f, m * 0.016f)) }
            // fallen ones lying on the ground round the foot
            for (i in 0 until 60) { val p = TREE[640 + i]
                val x = p[0] * W; val y = H - p[1] * m * 0.06f
                drawOval(cols[i % cols.size].copy(alpha = 0.55f + p[2] * 0.3f), Offset(x - m * 0.011f, y - m * 0.006f), Size(m * 0.022f, m * 0.012f)) }
            // what falls: each leaf (petal) leaves the crown's underside, drifts down to the ground and turns as it goes;
            // a gust carries it off (Wind on)
            val leaf = (m * 0.02f).coerceAtLeast(7f * u)
            for (i in 0 until 40) { val p = TREE[700 + i]
                val cyc = 10f + p[2] * 9f; val ph = ((t / cyc + p[3]) % 1f + 1f) % 1f; val age = ph * cyc
                val sx = W * (0.04f + p[0] * 0.92f); val sy = H * (0.16f + p[1] * 0.2f)
                val y = sy + ph * (H - sy)
                val x = bend(sx, sy) + ph * W * (p[1] - 0.3f) * 0.3f + sin(age * (1.1f + p[2]) + p[3] * 6f) * 18f * u + windPush(windy, t, age, 0.7f + p[2] * 0.6f)
                if (x > W + 20f * u || x < -20f * u) continue
                val fade = (ph / 0.05f).coerceIn(0f, 1f) * ((1f - ph) / 0.08f).coerceIn(0f, 1f)
                val c = Offset(x, y); val col = cols[i % cols.size].copy(alpha = 0.85f * fade)
                rotate(age * (60f + p[0] * 90f) * (if (i % 2 == 0) 1f else -1f) + g * 120f, c) {
                    if (pink) drawOval(col, Offset(x - leaf * 0.7f, y - leaf * 0.45f), Size(leaf * 1.4f, leaf * 0.9f))
                    else { val lf = Path(); lf.moveTo(x, y - leaf); lf.quadraticTo(x + leaf * 0.85f, y, x, y + leaf); lf.quadraticTo(x - leaf * 0.85f, y, x, y - leaf)
                        drawPath(lf, col); drawLine(lerp(col, Color.Black, 0.3f), Offset(x, y - leaf * 0.85f), Offset(x, y + leaf * 0.85f), 0.7f * u) }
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
