@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package org.omarchy.music.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// The first visualizer styles' drawing (in parts: one long function is never compiled by the phone or the PC, so it's slow).

/** Draws a style. backdrop: behind Now playing (no solid backgrounds or faint unlit parts, everything to the bottom edge). */
fun DrawScope.drawVis(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean) {
    MyVis.style(style)?.let { drawMyVis(it, s, pal, fg, backdrop); return }
    if (drawVis2(style, s, pal, fg, backdrop)) return   // one of the thirty added in 4.0.14
    if (drawVis3(style, s, pal, fg, backdrop)) return   // one of the twenty-five added in 8.0
    // (9.2.2) In parts: as one, it was longer than Android will ever compile (21,376 instructions; its limit is 10,000), so on the
    // phone every picture of these styles was worked out the slow way
    if (drawVisPart1(style, s, pal, fg, backdrop) || drawVisPart2(style, s, pal, fg, backdrop) || drawVisPart3(style, s, pal, fg, backdrop) || drawVisPart4(style, s, pal, fg, backdrop) || drawVisPart5(style, s, pal, fg, backdrop) ||
        drawVisPart6(style, s, pal, fg, backdrop) || drawVisPart7(style, s, pal, fg, backdrop) || drawVisPart8(style, s, pal, fg, backdrop) || drawVisPart9(style, s, pal, fg, backdrop) || drawVisPart10(style, s, pal, fg, backdrop)) return
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val gap = w / n * 0.25f
    val bw = w / n - gap
    val base = if (backdrop) h else h * 0.8f
    fun t(b: Int) = b / (n - 1f)
    for (b in 0 until n) {   // Bars: the one it had from the start
        val v = lv[b]
        val bh = max(2f, v * base * 0.95f)
        val x = b * (bw + gap)
        val col = pal.at(t(b), v)
        drawRect(col.copy(alpha = 0.35f + 0.65f * v), Offset(x, base - bh), Size(bw, bh))
        if (!backdrop) drawRect(col.copy(alpha = 0.12f * (0.4f + v)), Offset(x, base + 3f), Size(bw, bh * 0.25f))
    }
}

private fun DrawScope.drawVisPart1(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val gap = w / n * 0.25f
    val bw = w / n - gap
    val base = if (backdrop) h else h * 0.8f
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "mirror" -> {
            val mid = h / 2
            for (b in 0 until n) {
                val v = lv[b]; val bh = max(1f, v * mid * 0.9f)
                drawRect(pal.at(t(b), v).copy(alpha = 0.3f + 0.7f * v), Offset(b * (bw + gap), mid - bh), Size(bw, bh * 2))
            }
        }
        "wave" -> {
            val path = Path()
            val xs = FloatArray(n) { it * w / (n - 1) }
            val ys = FloatArray(n) { base - lv[it] * base * 0.85f }
            path.moveTo(0f, base); path.lineTo(xs[0], ys[0])
            for (i in 1 until n) { val mx = (xs[i - 1] + xs[i]) / 2; path.cubicTo(mx, ys[i - 1], mx, ys[i], xs[i], ys[i]) }
            path.lineTo(w, base); path.close()
            if (pal.single) drawPath(path, Brush.verticalGradient(listOf(pal.main.copy(alpha = 0.75f), pal.main.copy(alpha = 0.1f)),
                startY = base * 0.15f, endY = base))
            else drawPath(path, pal.brush(0.45f))
            drawPath(path, pal.brush(1f), style = Stroke(width = 5f))
        }
        "circle" -> {
            val bass = band(0, max(1, n / 6))
            val r0 = min(w, h) * (0.16f + 0.05f * bass)
            val reach = min(w, h) * 0.3f
            for (side in intArrayOf(1, -1)) for (b in 0 until n) {
                val v = lv[b]
                val ang = (-PI / 2 + side * (b + 0.5) / n * PI).toFloat()
                val dir = Offset(cos(ang), sin(ang))
                drawLine(pal.at(t(b), v).copy(alpha = 0.35f + 0.65f * v), c + dir * r0, c + dir * (r0 + 3f + v * reach),
                    strokeWidth = max(3f, (2 * PI * r0 / (n * 2) * 0.7).toFloat()), cap = StrokeCap.Round)
            }
            drawCircle(pal.main.copy(alpha = 0.18f + 0.4f * bass), r0 * 0.85f, c)
        }
        "led" -> {
            val rows = 18; val cell = base / rows; val hot = Color(0xFFF7768E)
            for (b in 0 until n) {
                val lit = (lv[b] * rows).roundToInt(); val x = b * (bw + gap)
                for (r in 0 until rows) {
                    val col = when {
                        r < lit -> (if (r >= rows * 0.8f) hot else pal.at(t(b), r / (rows - 1f))).copy(alpha = 0.95f)
                        backdrop -> continue
                        else -> fg.copy(alpha = 0.06f)
                    }
                    drawRect(col, Offset(x, base - (r + 1) * cell + 2f), Size(bw, cell - 4f))
                }
            }
        }
        "glow" -> for (b in 0 until n) {
            val v = lv[b]; val bh = max(2f, v * base * 0.95f); val x = b * (bw + gap)
            val col = pal.at(t(b), v)
            drawRect(col.copy(alpha = 0.10f + 0.25f * v), Offset(x - gap, base - bh - 6f), Size(bw + 2 * gap, bh + 6f))
            drawRect(Brush.verticalGradient(listOf(col, col.copy(alpha = 0.25f)), startY = base - bh, endY = base), Offset(x, base - bh), Size(bw, bh))
        }
        "neon" -> {   // black, the bars glowing, a hot top on the loud ones
            if (!backdrop) {
                drawRect(Color.Black, Offset.Zero, size)
                drawRect(pal.main.copy(alpha = 0.35f), Offset(0f, base + 1f), Size(w, 1.5f))
            }
            for (b in 0 until n) {
                val v = lv[b]; val bh = max(2f, v * base * 0.92f); val x = b * (bw + gap)
                val neon = pal.at(t(b), v)
                for ((spread, a) in NEON_HALO)
                    drawRect(neon.copy(alpha = a * (0.5f + v)), Offset(x - spread, base - bh - spread), Size(bw + 2 * spread, bh + spread))
                val hotTop = lerp(neon, Color.White, 0.45f + 0.4f * v)
                drawRect(Brush.verticalGradient(0f to hotTop, 0.25f to neon, 1f to lerp(neon, Color.Black, 0.5f),
                    startY = base - bh, endY = base), Offset(x, base - bh), Size(bw, bh))
                if (!backdrop) drawRect(neon.copy(alpha = 0.16f * (0.4f + v)), Offset(x, base + 4f), Size(bw, bh * 0.22f))
            }
        }
        "ring" -> {   // a slowly turning shape around a ring, pushed out by the music, with ticks inside it
            val r0 = half * (0.42f + 0.06f * s.bass)
            val reach = half * 0.45f
            val m = n * 2
            val rot = s.phase * 0.2f
            val path = Path()
            for (i in 0 until m) {
                val idx = if (i < n) i else m - 1 - i
                val a = rot + i * 2f * PI.toFloat() / m
                val r = r0 + lv[idx] * reach
                val x = c.x + cos(a) * r; val y = c.y + sin(a) * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val sweep = Brush.sweepGradient(List(8) { pal.at((it % 7) / 6f, 0.6f) }, c)
            drawPath(path, pal.main.copy(alpha = 0.16f))
            drawPath(path, sweep, style = Stroke(width = 2.5f * u, join = StrokeJoin.Round))
            drawCircle(pal.main.copy(alpha = 0.35f), r0, c, style = Stroke(width = 1.5f * u))
            for (i in 0 until m) {
                val idx = if (i < n) i else m - 1 - i
                val v = lv[idx]
                val a = rot + i * 2f * PI.toFloat() / m
                val dir = Offset(cos(a), sin(a))
                val inner = r0 * 0.9f
                drawLine(pal.at(t(idx), v).copy(alpha = 0.35f + 0.65f * v), c + dir * inner, c + dir * (inner - 2f * u - v * half * 0.2f),
                    strokeWidth = 2f * u, cap = StrokeCap.Round)
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart2(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val base = if (backdrop) h else h * 0.8f
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "particles" -> {   // sparks thrown out from the middle on each beat of the bass
            drawCircle(pal.main.copy(alpha = 0.12f + 0.35f * s.bass), half * (0.10f + 0.12f * s.bass), c)
            drawCircle(pal.main.copy(alpha = 0.06f + 0.12f * s.bass), half * (0.22f + 0.2f * s.bass), c)
            for (i in 0 until VisState.MAXP) {
                val l = s.life[i]
                if (l <= 0f) continue
                drawCircle(pal.at(s.ph[i], l).copy(alpha = l.coerceIn(0f, 1f)), (1.5f + 3.5f * s.pr[i]) * u * (0.6f + 0.4f * l),
                    Offset(c.x + s.px[i] * half, c.y + s.py[i] * half))
            }
        }
        "scope" -> {   // an oscilloscope's glowing line, made of the bands as waves
            val mid = if (backdrop) h * 0.55f else h * 0.45f
            val amp = h * 0.38f
            if (!backdrop) {
                val grid = fg.copy(alpha = 0.06f)
                for (i in 1..3) drawLine(grid, Offset(0f, mid + (i - 2) * amp * 0.6f), Offset(w, mid + (i - 2) * amp * 0.6f), 1f)
                for (i in 1..7) drawLine(grid, Offset(w * i / 8f, mid - amp), Offset(w * i / 8f, mid + amp), 1f)
            }
            val groups = 8; val per = n / groups
            val ga = FloatArray(groups) { g -> band(g * per, (g + 1) * per) }
            val pts = 140
            val path = Path()
            for (i in 0..pts) {
                val x = i / pts.toFloat()
                var y = 0f
                for (g in 0 until groups) y += ga[g] * sin(2f * PI.toFloat() * (g + 1) * 1.6f * x + s.phase * (3f + g * 1.7f) + g)
                y = (y / 2f).coerceIn(-1f, 1f)
                val env = 0.25f + 0.75f * sin(PI.toFloat() * x)
                val py = mid - y * amp * env
                if (i == 0) path.moveTo(0f, py) else path.lineTo(x * w, py)
            }
            drawPath(path, pal.brush(0.15f), style = Stroke(width = 10f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, pal.brush(0.35f), style = Stroke(width = 5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, pal.brush(1f), style = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "terrain" -> {   // the last moments as lines going back into the distance, like mountains
            val rows = 22; val every = 2
            val top = if (backdrop) 0f else h * 0.06f
            val depth = base - top
            for (r in rows - 1 downTo 0) {
                val z = r / (rows - 1f)
                val row = s.row(r * every)
                val y0 = base - z * depth * 0.6f
                val ws = 1f - z * 0.45f
                val lift = depth * 0.4f * (1f - z * 0.5f)
                val path = Path()
                for (i in 0 until n) {
                    val x = w / 2 + (t(i) - 0.5f) * w * ws
                    val y = y0 - row[i] * lift
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, pal.at(1f - z, 0.6f).copy(alpha = 0.12f + 0.88f * (1f - z)),
                    style = Stroke(width = (1f + 1.5f * (1f - z)) * u, join = StrokeJoin.Round))
            }
        }
        "dots" -> {   // a grid of dots lit out from the middle line, up and down
            val cols = n / 2; val rows = 15; val mid = rows / 2
            val cw = w / cols
            val ch = (if (backdrop) h else h * 0.9f) / rows
            val cy = if (backdrop) h / 2 else h * 0.45f
            val r0 = min(cw, ch) * 0.34f
            for (cI in 0 until cols) {
                val v = (lv[cI * 2] + lv[cI * 2 + 1]) / 2
                val reach = v * (mid + 0.6f)
                val col = pal.at(cI / (cols - 1f), v)
                for (r in 0 until rows) {
                    val d = abs(r - mid)
                    val at = Offset(cI * cw + cw / 2, cy + (r - mid) * ch)
                    if (d < reach) drawCircle(col.copy(alpha = 1f - 0.5f * d / (mid + 1f)), r0 * (1f - 0.25f * d / (mid + 1f)), at)
                    else if (!backdrop) drawCircle(fg.copy(alpha = 0.06f), r0 * 0.55f, at)
                }
            }
        }
        "spectrogram" -> {   // the spectrum over time, scrolling left: the bass at the bottom, louder brighter
            val rows = n / 2; val cols = VisState.HIST
            val cw = w / (cols - 1)
            val area = if (backdrop) h else h * 0.92f
            val ch = area / rows
            val shift = s.histFrac * cw
            for (j in 0 until cols) {
                val row = s.row(cols - 1 - j)
                val x = j * cw - shift
                for (f in 0 until rows) {
                    val v = max(row[f * 2], row[f * 2 + 1])
                    if (v < 0.04f) continue
                    drawRect(pal.at(f / (rows - 1f), v).copy(alpha = (0.15f + v).coerceAtMost(1f)),
                        Offset(x, area - (f + 1) * ch), Size(cw + 0.5f, ch + 0.5f))
                }
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart3(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val base = if (backdrop) h else h * 0.8f
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "pulse" -> {   // rings sent out on the bass, around a heart that beats with it
            for (i in 0 until VisState.MAXR) {
                val a = s.ringA[i]
                if (a <= 0f) continue
                drawCircle(pal.at(i / (VisState.MAXR - 1f), a).copy(alpha = (a * 0.8f).coerceIn(0f, 1f)), half * s.ringR[i], c,
                    style = Stroke(width = (1.5f + 5f * a) * u))
            }
            val mids = band(n / 6, n / 2); val highs = band(n / 2, n)
            drawCircle(pal.at(0f, s.bass).copy(alpha = 0.25f + 0.5f * s.bass), half * (0.10f + 0.14f * s.bass), c)
            drawCircle(pal.at(0.5f, mids).copy(alpha = 0.4f + 0.6f * mids), half * (0.27f + 0.12f * mids), c, style = Stroke(width = 3f * u))
            drawCircle(pal.at(1f, highs).copy(alpha = 0.25f + 0.6f * highs), half * (0.40f + 0.10f * highs), c, style = Stroke(width = 1.5f * u))
        }
        "blocks" -> {   // a hi-fi's equaliser: wide columns of blocks, a cap that falls slowly from each peak
            val groups = 16; val per = n / groups; val segs = 12
            val gw = w / groups; val bwid = gw * 0.8f; val sh = base * 0.94f / segs
            for (g in 0 until groups) {
                var v = 0f; var pk = 0f
                for (b in g * per until (g + 1) * per) { v = max(v, lv[b]); pk = max(pk, s.peaks[b]) }
                val lit = (v * segs).roundToInt()
                val x = g * gw + (gw - bwid) / 2
                val tg = g / (groups - 1f)
                for (sg in 0 until segs) {
                    val y = base - (sg + 1) * sh
                    val f = (sg + 1f) / segs
                    if (sg < lit) drawRoundRect(pal.at(tg, f).copy(alpha = 0.55f + 0.45f * f), Offset(x, y + sh * 0.12f), Size(bwid, sh * 0.76f), CornerRadius(3f * u))
                    else if (!backdrop) drawRoundRect(fg.copy(alpha = 0.05f), Offset(x, y + sh * 0.12f), Size(bwid, sh * 0.76f), CornerRadius(3f * u))
                }
                if (pk * segs > 0.3f) drawRoundRect(lerp(pal.at(tg, 1f), Color.White, 0.5f), Offset(x, base - pk * segs * sh - sh * 0.3f),
                    Size(bwid, sh * 0.28f), CornerRadius(2f * u))
            }
        }
        "starfield" -> {   // stars rushing out from the middle, faster on each beat of the bass
            val reach = hypot(w, h) / 2 * starReach   // Now playing's full screen: out to the screen's farthest corner
            val streak = (0.03f + s.warp * 0.1f).coerceAtMost(0.3f)
            for (i in 0 until VisState.STARS) {
                val d = s.sd[i]
                val dir = Offset(cos(s.sa[i]), sin(s.sa[i]))
                val r0 = max(0f, d - streak * (0.15f + d)) * reach
                val bright = (d * 1.6f).coerceIn(0f, 1f)
                drawLine(pal.at(s.st[i], 0.4f + 0.6f * bright).copy(alpha = bright), c + dir * r0, c + dir * (d * reach),
                    strokeWidth = (0.6f + 2.2f * d) * u, cap = StrokeCap.Round)
            }
            if (!backdrop) drawCircle(pal.main.copy(alpha = 0.06f + 0.2f * s.bass), half * (0.05f + 0.1f * s.bass), c)
        }
        "sunburst" -> {   // a ring of rays made of arcs, a round equaliser turning slowly, a cap on each peak
            val sectors = 24; val segs = 8; val per = max(1, n / sectors)
            val r0 = half * (0.2f + 0.05f * s.bass); val r1 = half * 0.96f
            val th = (r1 - r0) / segs
            val seg = Stroke(width = th * 0.72f)
            val capStroke = Stroke(width = max(1.5f * u, th * 0.22f))
            val sweep = 360f / sectors
            val rot = s.spin * 10f
            for (sI in 0 until sectors) {
                var v = 0f; var pk = 0f
                for (b in sI * per until min(n, (sI + 1) * per)) { v = max(v, lv[b]); pk = max(pk, s.peaks[b]) }
                val lit = (v * segs).roundToInt()
                val start = rot + sI * sweep - 90f + sweep * 0.1f
                val tg = sI / (sectors - 1f)
                for (g in 0 until segs) {
                    val rad = r0 + (g + 0.5f) * th
                    val f = (g + 1f) / segs
                    val col = when {
                        g < lit -> pal.at(tg, f).copy(alpha = 0.5f + 0.5f * f)
                        backdrop -> continue
                        else -> fg.copy(alpha = 0.05f)
                    }
                    drawArc(col, start, sweep * 0.8f, false, Offset(c.x - rad, c.y - rad), Size(rad * 2, rad * 2), style = seg)
                }
                if (pk * segs > 0.3f) {
                    val rad = r0 + pk.coerceAtMost(1f) * (r1 - r0)
                    drawArc(lerp(pal.at(tg, 1f), Color.White, 0.5f), start, sweep * 0.8f, false, Offset(c.x - rad, c.y - rad),
                        Size(rad * 2, rad * 2), style = capStroke)
                }
            }
        }
        "galaxy" -> {   // three spiral arms of stars turning round a bright core, each star a band, brighter the louder
            val arms = 3
            drawCircle(pal.main.copy(alpha = 0.05f + 0.1f * s.bass), half * (0.22f + 0.15f * s.bass), c)
            drawCircle(pal.at(0f, s.bass).copy(alpha = 0.18f + 0.45f * s.bass), half * (0.07f + 0.08f * s.bass), c)
            for (a in 0 until arms) for (b in 0 until n) {
                val tt = t(b); val v = lv[b]
                val jit = sin(b * 12.9898f + a * 78.233f)   // a fixed scatter for each star
                val ang = s.spin * 0.6f + a * VIS_TAU / arms + tt * 3.4f + jit * 0.18f
                val r = half * (0.1f + 0.82f * tt) * (1f + 0.06f * jit) + v * half * 0.06f
                drawCircle(pal.at(tt, v).copy(alpha = 0.25f + 0.75f * v), (0.8f + 3.2f * v) * u * (0.7f + 0.5f * (1f - tt)),
                    Offset(c.x + cos(ang) * r, c.y + sin(ang) * r))
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart4(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "flower" -> {   // a flower: eight outer petals from the low half of the spectrum, six inner ones from the high half
            val pts = 144
            for (layer in 0..1) {
                val petals = if (layer == 0) 8 else 6
                val from = if (layer == 0) 0 else n / 2
                val span = n / 2
                val rIn = half * (if (layer == 0) 0.2f else 0.1f)
                val amp = half * (if (layer == 0) 0.74f else 0.42f)
                val rot = if (layer == 0) s.spin * 0.3f else -s.spin * 0.45f
                val path = Path()
                var sum = 0f
                for (i in 0 until pts) {
                    val th = i * VIS_TAU / pts
                    val pf = i * petals / pts.toFloat()
                    val p = min(pf.toInt(), petals - 1)
                    val lo = from + p * span / petals
                    val v = band(lo, max(lo + 1, from + (p + 1) * span / petals))
                    sum += v
                    val sh = sin((pf - p) * PI.toFloat())   // 0 between petals, 1 at a tip
                    val r = rIn + amp * (0.15f + 0.85f * v) * sh * sh
                    val x = c.x + cos(th + rot) * r; val y = c.y + sin(th + rot) * r
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                val avg = sum / pts
                val col = pal.at(if (layer == 0) 0.2f else 0.8f, avg)
                drawPath(path, col.copy(alpha = 0.18f + 0.3f * avg))
                drawPath(path, col.copy(alpha = 0.6f + 0.4f * avg), style = Stroke(width = 1.8f * u, join = StrokeJoin.Round))
            }
            drawCircle(pal.at(1f, s.bass).copy(alpha = 0.5f + 0.5f * s.bass), half * (0.05f + 0.04f * s.bass), c)
        }
        "fireworks" -> {   // a burst of sparks for each kick of the bass, falling and fading
            val area = if (backdrop) h else h * 0.95f
            val unit = min(w, area)
            for (i in 0 until VisState.MAXF) {
                val l = s.fl[i]
                if (l <= 0f) continue
                val p = Offset(s.fox[i] * w + s.fdx[i] * unit, s.foy[i] * area + s.fdy[i] * unit)
                val col = pal.at(s.fc[i], l)
                val a = l.coerceIn(0f, 1f)
                drawLine(col.copy(alpha = a * 0.45f), p - Offset(s.fvx[i], s.fvy[i]) * (unit * 0.07f), p,
                    strokeWidth = 1.4f * u, cap = StrokeCap.Round)
                drawCircle(lerp(col, Color.White, 0.3f * a).copy(alpha = a), (0.8f + 1.6f * l) * u, p)
            }
        }
        "towers" -> {   // blocks in 3D standing on a floor, lit on top, shaded on the side, mirrored under the floor
            val groups = 12; val per = n / groups
            val floor = if (backdrop) h else h * 0.72f
            val gw = w / groups; val fw = gw * 0.6f; val dx = gw * 0.24f; val dy = min(gw * 0.18f, h * 0.08f)
            val room = floor - dy - h * 0.03f
            for (g in 0 until groups) {
                var v = 0f
                for (b in g * per until (g + 1) * per) v = max(v, lv[b])
                val th = max(2f * u, v * room)
                val x = g * gw + (gw - fw - dx) / 2
                val y = floor - th
                val col = pal.at(g / (groups - 1f), v)
                if (!backdrop) drawRect(Brush.verticalGradient(listOf(col.copy(alpha = 0.25f * (0.4f + v)), Color.Transparent),
                    startY = floor, endY = floor + th * 0.5f), Offset(x, floor), Size(fw, th * 0.5f))
                val side = Path()
                side.moveTo(x + fw, y); side.lineTo(x + fw + dx, y - dy); side.lineTo(x + fw + dx, floor - dy); side.lineTo(x + fw, floor); side.close()
                drawPath(side, lerp(col, Color.Black, 0.45f))
                val top = Path()
                top.moveTo(x, y); top.lineTo(x + dx, y - dy); top.lineTo(x + fw + dx, y - dy); top.lineTo(x + fw, y); top.close()
                drawPath(top, lerp(col, Color.White, 0.35f))
                drawRect(Brush.verticalGradient(listOf(col, lerp(col, Color.Black, 0.3f)), startY = y, endY = floor), Offset(x, y), Size(fw, th))
            }
            if (!backdrop) drawLine(fg.copy(alpha = 0.12f), Offset(0f, floor), Offset(w, floor), 1f)
        }
        "vinyl" -> {   // a record turning, its grooves lit by the music (the bass outside), the label beating with the bass
            val rr = half * 0.94f
            val rot = s.spin * 2.2f
            drawCircle(Color(0xFF0D0D10).copy(alpha = if (backdrop) 0.45f else 1f), rr, c)
            val grooves = 16; val per = n / grooves
            val dull = Color(0xFF34343C)
            for (g in 0 until grooves) {
                val v = band(g * per, (g + 1) * per)
                val rad = rr * (0.38f + 0.58f * (grooves - 1 - g) / (grooves - 1f))
                drawCircle(lerp(dull, pal.at(g / (grooves - 1f), v), (v * 1.4f).coerceAtMost(1f)).copy(alpha = 0.45f + 0.55f * v), rad, c,
                    style = Stroke(width = (0.8f + 2.2f * v) * u))
            }
            val deg = rot * 180f / PI.toFloat()
            for (k in 0..1) drawArc(Color.White.copy(alpha = 0.07f), deg + k * 180f, 28f, true, Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2))
            drawCircle(pal.main.copy(alpha = 0.9f), rr * (0.3f + 0.03f * s.bass), c)
            drawCircle(lerp(pal.main, Color.White, 0.6f), rr * 0.035f, c + Offset(cos(rot), sin(rot)) * (rr * 0.2f))
            drawCircle(Color.Black, rr * 0.025f, c)
            if (!backdrop) {   // the tone arm
                val pivot = Offset(c.x + rr * 1.02f, c.y - rr * 0.9f)
                val head = Offset(c.x + rr * 0.5f, c.y - rr * 0.12f)
                drawLine(fg.copy(alpha = 0.55f), pivot, head, strokeWidth = 3f * u, cap = StrokeCap.Round)
                drawCircle(fg.copy(alpha = 0.7f), 6f * u, pivot)
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart5(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "lissajous" -> {   // an XY scope: a figure traced by two waves, the bass, mids and highs bending it
            val lo = band(0, max(1, n / 6)); val mi = band(n / 6, n / 2); val hi = band(n / 2, n)
            val rad = half * 0.82f
            if (!backdrop) {
                val grid = fg.copy(alpha = 0.06f)
                drawCircle(grid, rad, c, style = Stroke(width = 1f))
                drawLine(grid, Offset(c.x - rad, c.y), Offset(c.x + rad, c.y), 1f)
                drawLine(grid, Offset(c.x, c.y - rad), Offset(c.x, c.y + rad), 1f)
            }
            val pts = 220
            val path = Path()
            for (i in 0..pts) {
                val a = i * VIS_TAU / pts
                val x = sin(3f * a + s.spin) * (0.45f + 0.45f * lo) + 0.22f * mi * sin(7f * a + s.phase * 2f)
                val y = sin(2f * a) * (0.45f + 0.45f * mi) + 0.22f * hi * cos(11f * a - s.phase * 3f)
                val px = c.x + x.coerceIn(-1f, 1f) * rad; val py = c.y + y.coerceIn(-1f, 1f) * rad
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, pal.brush(0.15f), style = Stroke(width = 9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, pal.brush(0.35f), style = Stroke(width = 4.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, pal.brush(1f), style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "rain" -> {   // drops falling where the spectrum is loud, splashing on the ground
            val ground = if (backdrop) h - 2f * u else h * 0.85f
            if (!backdrop) drawLine(pal.brush(0.35f), Offset(0f, ground), Offset(w, ground), 1.5f * u)
            val len = ground * 0.05f
            val splash = Stroke(width = 1.2f * u)
            for (i in 0 until VisState.MAXD) {
                if (s.rl[i] <= 0f) continue
                val x = s.rx[i] * w
                val col = pal.at(s.rt[i], 0.7f)
                if (s.rs[i] > 0f) {
                    val k = 1f - s.rs[i] / VisState.SPLASH
                    val rw = min(w, h) * 0.035f * (0.3f + k) + 2f * u
                    drawOval(col.copy(alpha = (1f - k) * 0.8f), Offset(x - rw, ground - rw * 0.3f), Size(rw * 2, rw * 0.6f), style = splash)
                } else {
                    val y = s.ry[i] * ground
                    drawLine(col.copy(alpha = 0.85f), Offset(x, y - len * (0.5f + s.rv[i] * 0.5f)), Offset(x, y),
                        strokeWidth = 1.6f * u, cap = StrokeCap.Round)
                }
            }
        }
        "kaleido" -> {   // a kaleidoscope: a slice of the spectrum mirrored twelve times round the middle, in three layers
            val wedges = 12; val k = 12; val wa = VIS_TAU / wedges
            val inner = floatArrayOf(0.35f, 0.22f, 0.1f); val reach = floatArrayOf(0.6f, 0.4f, 0.25f)
            for (layer in 0..2) {
                val from = layer * n / 3; val span = n / 3
                val rot = s.spin * (if (layer == 1) -0.5f else 0.35f) + layer * wa / 2
                val path = Path()
                var sum = 0f
                for (wI in 0 until wedges) for (j in 0 until k) {
                    val m = if (wI % 2 == 0) j else k - j   // every other slice mirrored, so they meet edge to edge
                    val v = lv[from + m * (span - 1) / k]
                    sum += v
                    val ang = rot + wI * wa + j * wa / k
                    val r = half * (inner[layer] + reach[layer] * v)
                    val x = c.x + cos(ang) * r; val y = c.y + sin(ang) * r
                    if (wI == 0 && j == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                val avg = sum / (wedges * k)
                val col = pal.at(layer / 2f, avg)
                drawPath(path, col.copy(alpha = 0.16f + 0.3f * avg))
                drawPath(path, col.copy(alpha = 0.55f + 0.45f * avg), style = Stroke(width = 1.5f * u, join = StrokeJoin.Round))
            }
        }
        "aurora" -> {   // soft curtains of light waving across the sky, each a part of the spectrum, taller the louder
            val ribbons = 4; val per = n / ribbons; val pts = 32
            val bottom = if (backdrop) h else h * 0.92f
            for (r in 0 until ribbons) {
                val v = band(r * per, (r + 1) * per)
                val edgeY = bottom * (0.55f + 0.11f * r)
                val curtain = bottom * (0.15f + 0.4f * v)
                val sway = bottom * 0.06f * (0.5f + v)
                val col = pal.at(r / (ribbons - 1f), 0.4f + 0.6f * v)
                fun edge(i: Int): Float {
                    val fx = i / pts.toFloat()
                    return edgeY + sin(fx * 5f + s.phase * (0.6f + 0.25f * r) + r * 1.7f) * sway +
                        sin(fx * 11f - s.phase * 0.9f + r) * sway * 0.35f
                }
                val line = Path(); val glow = Path()
                for (i in 0..pts) {
                    val x = w * i / pts; val y = edge(i)
                    if (i == 0) { line.moveTo(x, y); glow.moveTo(x, y) } else { line.lineTo(x, y); glow.lineTo(x, y) }
                }
                for (i in pts downTo 0) glow.lineTo(w * i / pts, edge(i) - curtain * (0.75f + 0.25f * sin(i * 0.9f + s.phase * 2f)))
                glow.close()
                drawPath(glow, Brush.verticalGradient(0f to Color.Transparent, 0.7f to col.copy(alpha = 0.3f * (0.35f + 0.65f * v)),
                    1f to col.copy(alpha = 0.55f * (0.35f + 0.65f * v)), startY = edgeY - sway - curtain, endY = edgeY + sway))
                drawPath(line, col.copy(alpha = 0.45f + 0.45f * v), style = Stroke(width = 1.5f * u, join = StrokeJoin.Round))
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart6(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val gap = w / n * 0.25f
    val c = Offset(w / 2, h / 2)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "ecg" -> {   // a heart monitor: a beat for each kick of the bass, the trace sweeping across
            val mid = if (backdrop) h * 0.6f else h * 0.5f
            val amp = if (backdrop) h * 0.5f else h * 0.38f
            if (!backdrop) {
                val grid = fg.copy(alpha = 0.05f)
                val step = max(8f * u, h / 8f)
                var gy = mid % step
                while (gy < h) { drawLine(grid, Offset(0f, gy), Offset(w, gy), 1f); gy += step }
                var gx = 0f
                while (gx < w) { drawLine(grid, Offset(gx, 0f), Offset(gx, h), 1f); gx += step }
            }
            val m = VisState.ECG
            val dxs = w / (m - 1)
            val head = s.ecgHead
            for (i in 1 until m) {
                val age = ((head - i) % m + m) % m   // how many samples ago this one was written
                if (age > m - 8) continue             // the gap just ahead of the sweep
                val a = 1f - age / m.toFloat()
                val col = pal.at(i / (m - 1f), 0.5f + 0.5f * abs(s.ecg[i]))
                drawLine(col.copy(alpha = a), Offset((i - 1) * dxs, mid - s.ecg[i - 1] * amp), Offset(i * dxs, mid - s.ecg[i] * amp),
                    strokeWidth = 2f * u, cap = StrokeCap.Round)
            }
            val hp = Offset(head * dxs, mid - s.ecg[head] * amp)
            val hc = pal.at(head / (m - 1f), 1f)
            drawCircle(hc.copy(alpha = 0.25f), 7f * u, hp)
            drawCircle(lerp(hc, Color.White, 0.5f), 3f * u, hp)
        }
        "bubbles" -> {   // bubbles rising from the bottom, more and bigger where the spectrum is loud, popping at the top
            val area = if (backdrop) h else h * 0.92f
            val unit = min(w, h)
            val ring = Stroke(width = 1.3f * u)
            for (i in 0 until VisState.MAXB) {
                val l = s.bl[i]
                if (l <= 0f) continue
                val r = (2f * u + s.br[i] * unit * 0.06f) * (1f + (1f - l) * 0.6f)
                val p = Offset(s.bx[i] * w + sin(s.phase * 2.2f + i * 1.7f) * r * 0.7f, s.by[i] * area)
                val col = pal.at(s.bt[i], 0.5f + 0.5f * s.br[i])
                drawCircle(col.copy(alpha = 0.1f * l), r, p)
                drawCircle(col.copy(alpha = 0.75f * l), r, p, style = ring)
                drawCircle(Color.White.copy(alpha = 0.55f * l), r * 0.22f, p + Offset(-r * 0.35f, -r * 0.35f))
            }
        }
        "matrix" -> {   // columns of little glyphs raining down, each column a band, faster and longer the louder
            val cols = VisState.MCOLS; val per = n / cols
            val cw = w / cols
            val area = if (backdrop) h else h * 0.95f
            val rows = max(4, (area / cw).toInt())
            val ch = area / rows
            val tick = (s.phase * 8f).toInt()
            for (cI in 0 until cols) {
                var v = 0f
                for (b in cI * per until (cI + 1) * per) v = max(v, lv[b])
                val trail = 0.12f + 0.75f * v
                val headY = s.mHead[cI]
                val col = pal.at(cI / (cols - 1f), v)
                for (r in 0 until rows) {
                    val d = headY - (r + 0.5f) / rows
                    if (d < 0f || d > trail) continue
                    val fade = 1f - d / trail
                    // A glyph: two strokes picked by a hash, a few of them changing as it runs.
                    val hsh = ((cI * 73856093) xor (r * 19349663) xor (if ((cI + r) % 4 == 0) tick * 83492791 else 0)) and 0x7fffffff
                    val x = cI * cw + cw * 0.2f; val y = r * ch + ch * 0.12f
                    val gw = cw * 0.6f; val gh = ch * 0.76f
                    val c0 = if (d < 1f / rows) lerp(col, Color.White, 0.75f) else col.copy(alpha = 0.15f + 0.85f * fade)
                    val vx = x + gw * ((hsh and 3) / 3f) * 0.8f
                    drawRect(c0, Offset(vx, y), Size(max(1f, gw * 0.2f), gh * (0.5f + 0.5f * ((hsh shr 2) and 1))))
                    val hy = y + gh * (((hsh shr 3) and 3) / 3f) * 0.8f
                    drawRect(c0, Offset(x, hy), Size(gw * (0.5f + 0.5f * ((hsh shr 5) and 1)), max(1f, gh * 0.16f)))
                }
            }
        }
        "tunnel" -> {   // squares flying out of the middle, twisting as they come, faster with the bass, bent by the bands
            val rings = 12; val perEdge = 6
            val far = hypot(w, h) / 2 * 1.1f
            for (i in 0 until rings) {
                val z = (s.travel + i / rings.toFloat()) % 1f
                val rad = far * (0.02f + z * z)
                val rot = s.spin * 0.4f + z * 1.6f
                val fade = min(1f, z * 3f) * (if (z > 0.85f) (1f - z) / 0.15f else 1f)
                val path = Path()
                var sum = 0f
                for (e in 0 until 4) {
                    val a0 = rot + e * VIS_TAU / 4; val a1 = a0 + VIS_TAU / 4
                    val p0 = Offset(cos(a0), sin(a0)); val p1 = Offset(cos(a1), sin(a1))
                    for (q in 0 until perEdge) {
                        val j = e * perEdge + q
                        val v = lv[(j * n / (4 * perEdge)).coerceAtMost(n - 1)]
                        sum += v
                        val f = q / perEdge.toFloat()
                        val p = c + (p0 + (p1 - p0) * f) * (rad * (1f + 0.18f * v))
                        if (j == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                }
                path.close()
                val avg = sum / (4 * perEdge)
                drawPath(path, pal.at(z, avg).copy(alpha = (fade * (0.35f + 0.65f * avg)).coerceIn(0f, 1f)),
                    style = Stroke(width = (0.8f + 3f * z * z) * u, join = StrokeJoin.Round))
            }
        }
        // ───── 15 more along the bottom ─────
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart7(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val gap = w / n * 0.25f
    val bw = w / n - gap
    val base = if (backdrop) h else h * 0.8f
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "skyline" -> {   // a city at night: buildings as tall as the bands, their windows lit by the music
            val groups = 24; val per = max(1, n / groups); val gw = w / groups
            for (g in 0 until groups) {
                var v = 0f; for (b in g * per until min(n, (g + 1) * per)) v = max(v, lv[b])
                val bh = max(base * 0.06f, v * base * 0.9f); val x = g * gw + gw * 0.08f; val bwid = gw * 0.84f
                drawRect(pal.at(g / (groups - 1f), v).copy(alpha = 0.25f + 0.35f * v), Offset(x, base - bh), Size(bwid, bh))
                // (in a small picture of it, a preview, the buildings are narrow: the windows shrink with them, so it
                // still shows lit windows there and not plain bars, 6.2.2)
                // …and on a big window they grow with them (6.2.3): a wide building had hundreds of tiny windows, thousands
                // of little squares a frame on a PC screen against a few hundred on a phone
                val k = u * (bwid / (14f * u)).coerceIn(0.3f, 4f)
                var y = base - bh + 6f * k
                while (y < base - 6f * k) {
                    var xx = x + 4f * k
                    while (xx < x + bwid - 6f * k) {
                        if (((xx * 13 + y * 7).toInt() % 3) < (1 + (v * 2).roundToInt())) drawRect(Color(0xFFFFE08A).copy(alpha = 0.35f + 0.6f * v), Offset(xx, y), Size(3f * k, 3f * k))
                        xx += 7f * k
                    }
                    y += 8f * k
                }
            }
        }
        "capsules" -> {   // round-ended pills standing on the floor, a dot of light on each peak
            for (b in 0 until n step 2) {
                val v = max(lv[b], lv[min(n - 1, b + 1)]); val bh = max(bw * 2, v * base * 0.92f)
                val x = b * (bw + gap); val wid = bw * 2 + gap * 0.5f
                drawRoundRect(pal.at(t(b), v).copy(alpha = 0.4f + 0.6f * v), Offset(x, base - bh), Size(wid, bh), CornerRadius(wid / 2))
                drawCircle(Color.White.copy(alpha = 0.5f * s.peaks[b]), wid * 0.32f, Offset(x + wid / 2, base - s.peaks[b] * base * 0.92f - wid * 0.6f))
            }
        }
        "hills" -> {   // rolling hills, three layers from the bass to the treble, the nearest the loudest
            for (layer in 0 until 3) {
                val path = Path(); path.moveTo(0f, base)
                val steps = 48
                for (i in 0..steps) {
                    val b = (i * (n - 1) / steps).coerceIn(0, n - 1)
                    val v = lv[(b + layer * n / 6) % n]
                    val y = base - (0.12f + 0.25f * layer + 0.55f * v) * base * (1f - layer * 0.22f)
                    path.lineTo(i * w / steps, y)
                }
                path.lineTo(w, base); path.close()
                drawPath(path, pal.at(layer / 2f, 0.6f).copy(alpha = 0.22f + 0.2f * (2 - layer)))
            }
        }
        "steps" -> {   // a staircase traced along the spectrum, each step a band, glowing on its edge
            val path = Path(); path.moveTo(0f, base)
            for (b in 0 until n) { val y = base - lv[b] * base * 0.9f; val x0 = b * w / n; path.lineTo(x0, y); path.lineTo(x0 + w / n, y) }
            path.lineTo(w, base)
            drawPath(path, pal.brush(0.9f), style = Stroke(width = 3f * u, join = StrokeJoin.Miter))
            path.close(); drawPath(path, pal.brush(0.18f))
        }
        "needles" -> {   // fine needles, a bright bead riding on each tip
            for (b in 0 until n) {
                val v = lv[b]; val x = b * (bw + gap) + bw / 2; val y = base - v * base * 0.92f
                drawLine(pal.at(t(b), v).copy(alpha = 0.3f + 0.6f * v), Offset(x, base), Offset(x, y), strokeWidth = 1.6f * u)
                drawCircle(lerp(pal.at(t(b), v), Color.White, 0.4f).copy(alpha = 0.5f + 0.5f * v), (2f + 3f * v) * u, Offset(x, y))
            }
        }
        "ribbon" -> {   // a ribbon of the spectrum mirrored above and below a line, softly twisting
            val mid = if (backdrop) base * 0.7f else h / 2
            val top = Path(); val bot = Path()
            for (i in 0 until n) {
                val x = i * w / (n - 1); val a = lv[i] * mid * 0.8f * (0.75f + 0.25f * sin(s.phase * 1.3f + i * 0.2f))
                if (i == 0) { top.moveTo(x, mid - a); bot.moveTo(x, mid + a) } else { top.lineTo(x, mid - a); bot.lineTo(x, mid + a) }
            }
            val shape = Path().apply { addPath(top); for (i in n - 1 downTo 0) { val x = i * w / (n - 1); val a = lv[i] * mid * 0.8f * (0.75f + 0.25f * sin(s.phase * 1.3f + i * 0.2f)); lineTo(x, mid + a) }; close() }
            drawPath(shape, pal.brush(0.35f))
            drawPath(top, pal.brush(1f), style = Stroke(width = 2.5f * u)); drawPath(bot, pal.brush(0.7f), style = Stroke(width = 1.5f * u))
        }
        "dotbars" -> {   // columns of round dots, lit from the floor up
            val rows = 16; val cell = base / rows
            for (b in 0 until n step 2) {
                val lit = (lv[b] * rows).roundToInt(); val x = b * (bw + gap) + bw
                for (r in 0 until lit) drawCircle(pal.at(t(b), r / (rows - 1f)).copy(alpha = 0.5f + 0.5f * r / rows), cell * 0.36f, Offset(x, base - (r + 0.5f) * cell))
            }
        }
        "flames" -> {   // flames licking up from the floor, taller and brighter where it's loud, flickering
            for (b in 0 until n step 2) {
                val v = lv[b]; val x = b * (bw + gap) + bw; val fh = (0.08f + v * 0.85f) * base * (0.9f + 0.1f * sin(s.phase * 9f + b))
                val wid = bw * 2.6f
                val p = Path().apply {
                    moveTo(x - wid / 2, base)
                    cubicTo(x - wid / 2, base - fh * 0.5f, x - wid * 0.1f, base - fh * 0.7f, x + wid * 0.08f * sin(s.phase * 6f + b), base - fh)
                    cubicTo(x + wid * 0.1f, base - fh * 0.7f, x + wid / 2, base - fh * 0.5f, x + wid / 2, base); close()
                }
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFF3B0).copy(alpha = 0.9f), pal.at(t(b), v).copy(alpha = 0.8f), Color(0xFFB81F3D).copy(alpha = 0.2f)), base - fh, base))
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart8(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val gap = w / n * 0.25f
    val bw = w / n - gap
    val base = if (backdrop) h else h * 0.8f
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "tides" -> {   // three tides rolling in, the music of the last moment in each
            for (k in 2 downTo 0) {
                val row = s.row(k * 8); val path = Path(); path.moveTo(0f, base)
                for (i in 0 until n) { val x = i * w / (n - 1); val y = base - (0.15f + 0.22f * k + row[i] * 0.55f) * base * 0.8f + sin(s.phase * 1.5f + i * 0.3f + k) * 6f * u; path.lineTo(x, y) }
                path.lineTo(w, base); path.close()
                drawPath(path, pal.at(k / 2f, 0.6f).copy(alpha = 0.18f + 0.14f * (2 - k)))
            }
        }
        "chunky" -> {   // 8-bit: big square pixels stacked like an old game's meter
            val cols = 16; val per = max(1, n / cols); val cw = w / cols; val px = cw * 0.86f; val rows = (base / cw).toInt().coerceAtLeast(4)
            for (g in 0 until cols) {
                var v = 0f; for (b in g * per until min(n, (g + 1) * per)) v = max(v, lv[b])
                val lit = (v * rows).roundToInt()
                for (r in 0 until lit) drawRect(pal.at(g / (cols - 1f), r / (rows - 1f)), Offset(g * cw + (cw - px) / 2, base - (r + 1) * cw + (cw - px) / 2), Size(px, px))
            }
        }
        "bounce" -> {   // balls bouncing on the floor, each as high as its part of the spectrum
            val balls = 20; val per = max(1, n / balls); val gw = w / balls
            for (g in 0 until balls) {
                var v = 0f; for (b in g * per until min(n, (g + 1) * per)) v = max(v, lv[b])
                val r = gw * 0.3f; val y = base - r - v * (base - 2 * r) * 0.9f
                drawCircle(pal.at(g / (balls - 1f), v).copy(alpha = 0.6f + 0.4f * v), r, Offset(g * gw + gw / 2, y))
                drawOval(Color.Black.copy(alpha = 0.25f * (1f - v)), Offset(g * gw + gw / 2 - r, base - r * 0.2f), Size(r * 2, r * 0.4f))
            }
        }
        "grass" -> {   // a meadow: blades of grass growing with the music, swaying in its breeze
            val blades = 90
            for (i in 0 until blades) {
                val b = (i * n / blades).coerceIn(0, n - 1); val v = lv[b]; val x = i * w / blades + (i % 3) * 2f
                val hgt = (0.1f + v * 0.8f) * base * (0.7f + 0.3f * ((i * 37) % 10) / 10f)
                val sway = sin(s.phase * 2f + i * 0.5f) * 10f * u * (0.3f + v)
                val p = Path().apply { moveTo(x - 2f * u, base); quadraticTo(x + sway * 0.5f, base - hgt * 0.6f, x + sway, base - hgt); quadraticTo(x + sway * 0.5f + 1f, base - hgt * 0.6f, x + 2f * u, base); close() }
                drawPath(p, pal.at(t(b), v).copy(alpha = 0.5f + 0.5f * v))
            }
        }
        "outlines" -> {   // bars drawn as outlines, a solid cap held at each peak
            for (b in 0 until n) {
                val v = lv[b]; val bh = max(2f, v * base * 0.92f); val x = b * (bw + gap); val col = pal.at(t(b), v)
                drawRect(col.copy(alpha = 0.4f + 0.6f * v), Offset(x, base - bh), Size(bw, bh), style = Stroke(width = 1.4f * u))
                drawRect(col, Offset(x, base - s.peaks[b] * base * 0.92f - 3f * u), Size(bw, 3f * u))
            }
        }
        "curtain" -> {   // a curtain of light: smooth columns with no gaps, fading up from the floor
            val cw = w / n
            for (b in 0 until n) {
                val v = lv[b]; val top = base - v * base * 0.95f
                drawRect(Brush.verticalGradient(listOf(pal.at(t(b), v).copy(alpha = 0f), pal.at(t(b), v).copy(alpha = 0.85f)), top, base), Offset(b * cw, top), Size(cw + 1f, base - top))
            }
        }
        "echoes" -> {   // the last moments as lines rising up and fading, the newest at the floor
            for (k in 0 until 14) {
                val row = s.row(k * 3); val path = Path()
                val lift = k * base * 0.045f
                for (i in 0 until n) { val x = i * w / (n - 1); val y = base - lift - row[i] * base * 0.35f; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                drawPath(path, pal.at(k / 13f, 0.7f).copy(alpha = (1f - k / 14f) * 0.9f), style = Stroke(width = (2.5f - k * 0.12f).coerceAtLeast(0.6f) * u))
            }
        }
        // ───── 15 more around the middle (on Now playing, out of the cover's centre) ─────
        "orbits" -> {   // planets on rings round a sun, each ring a part of the spectrum, swinging out when it's loud
            drawCircle(pal.at(0f, s.bass).copy(alpha = 0.6f + 0.4f * s.bass), half * (0.08f + 0.06f * s.bass), c)
            for (k in 0 until 7) {
                val v = band(k * n / 7, (k + 1) * n / 7); val r = half * (0.2f + k * 0.11f) * (1f + 0.08f * v)
                drawCircle(pal.at(k / 6f, 0.4f).copy(alpha = 0.15f), r, c, style = Stroke(width = 1f * u))
                val a = s.phase * (0.9f - k * 0.09f) + k * 1.7f
                drawCircle(pal.at(k / 6f, v).copy(alpha = 0.5f + 0.5f * v), (2.5f + 7f * v) * u, c + Offset(cos(a), sin(a)) * r)
            }
        }
        "spiral" -> {   // a spiral of dots unwinding from the middle, each dot a band, turning
            for (i in 0 until n * 2) {
                val b = i % n; val v = lv[b]; val f = i / (n * 2f)
                val a = f * 6f * PI.toFloat() + s.phase * 0.6f; val r = half * (0.06f + 0.9f * f)
                drawCircle(pal.at(t(b), v).copy(alpha = 0.3f + 0.7f * v), (1.5f + 5f * v) * u, c + Offset(cos(a), sin(a)) * r)
            }
        }
        "polygons" -> {   // nested polygons turning against each other, pushed out by the music
            for (k in 0 until 6) {
                val sides = 3 + k; val v = band(k * n / 6, (k + 1) * n / 6)
                val r = half * (0.18f + k * 0.13f) * (1f + 0.15f * v); val rot = s.phase * (if (k % 2 == 0) 0.4f else -0.3f)
                val p = Path()
                for (j in 0..sides) { val a = rot + j * 2f * PI.toFloat() / sides; val q = c + Offset(cos(a), sin(a)) * r; if (j == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }
                drawPath(p, pal.at(k / 5f, v).copy(alpha = 0.35f + 0.65f * v), style = Stroke(width = (1.5f + 3f * v) * u, join = StrokeJoin.Round))
            }
        }
        "radar" -> {   // a radar sweeping round, blips where the spectrum is loud
            for (k in 1..4) drawCircle(pal.main.copy(alpha = 0.15f), half * 0.24f * k, c, style = Stroke(width = 1f * u))
            val sweep = s.phase * 1.6f
            drawArc(Brush.sweepGradient(listOf(Color.Transparent, pal.main.copy(alpha = 0.35f)), c), sweep * 180f / PI.toFloat() - 60f, 60f, true, c - Offset(half * 0.96f, half * 0.96f), Size(half * 1.92f, half * 1.92f))
            for (b in 0 until n step 2) {
                val v = lv[b]; if (v < 0.2f) continue
                val a = b * 2f * PI.toFloat() / n; val r = half * (0.2f + 0.75f * (1f - v))
                drawCircle(pal.at(t(b), v).copy(alpha = v), (2f + 4f * v) * u, c + Offset(cos(a), sin(a)) * r)
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart9(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "lightrays" -> {   // beams of light fanning out from the middle, long and bright where it's loud
            for (b in 0 until n) {
                val v = lv[b]; val a = b * 2f * PI.toFloat() / n + s.phase * 0.15f
                val dir = Offset(cos(a), sin(a)); val r0 = half * 0.12f; val r1 = r0 + half * (0.15f + 0.85f * v)
                drawLine(Brush.linearGradient(listOf(pal.at(t(b), v).copy(alpha = 0.8f * v + 0.1f), Color.Transparent), c + dir * r0, c + dir * r1), c + dir * r0, c + dir * r1, strokeWidth = (2f + 4f * v) * u, cap = StrokeCap.Round)
            }
        }
        "atom" -> {   // an atom: three tilted orbits, electrons racing round with the music, a nucleus beating with the bass
            drawCircle(pal.at(0f, s.bass), half * (0.07f + 0.07f * s.bass), c)
            for (k in 0 until 3) {
                val v = band(k * n / 3, (k + 1) * n / 3); val tilt = k * 60f + s.phase * 8f
                val rx = half * 0.85f; val ry = half * (0.25f + 0.1f * v)
                rotateIf(tilt, c) {
                    drawOval(pal.at(k / 2f, 0.5f).copy(alpha = 0.35f), c - Offset(rx, ry), Size(rx * 2, ry * 2), style = Stroke(width = (1.2f + 2f * v) * u))
                    val a = s.phase * (2f + k) + k
                    drawCircle(pal.at(k / 2f, v), (3f + 6f * v) * u, c + Offset(cos(a) * rx, sin(a) * ry))
                }
            }
        }
        "mandala" -> {   // a mandala: petals in rings, mirrored all round, opening with the music
            for (ringI in 0 until 3) {
                val petals = 8 + ringI * 4; val v = band(ringI * n / 3, (ringI + 1) * n / 3)
                val r = half * (0.25f + ringI * 0.25f); val len = half * (0.12f + 0.2f * v)
                for (j in 0 until petals) {
                    val a = j * 2f * PI.toFloat() / petals + s.phase * 0.1f * (if (ringI % 2 == 0) 1 else -1)
                    val dir = Offset(cos(a), sin(a)); val side = Offset(-dir.y, dir.x)
                    val p = Path().apply { val b0 = c + dir * (r - len); moveTo(b0.x, b0.y); val m = c + dir * r; val t0 = c + dir * (r + len)
                        quadraticTo(m.x + side.x * len * 0.5f, m.y + side.y * len * 0.5f, t0.x, t0.y); quadraticTo(m.x - side.x * len * 0.5f, m.y - side.y * len * 0.5f, b0.x, b0.y); close() }
                    drawPath(p, pal.at(ringI / 2f, v).copy(alpha = 0.3f + 0.6f * v))
                }
            }
        }
        "ripples" -> {   // rings on water, each one bent by its part of the spectrum
            for (k in 0 until 8) {
                val p = Path(); val base0 = half * (0.12f + k * 0.11f) * (1f + 0.05f * ((s.phase * 0.5f + k * 0.13f) % 1f))
                val steps = 72
                for (j in 0..steps) {
                    val a = j * 2f * PI.toFloat() / steps; val b = (j * n / steps).coerceIn(0, n - 1)
                    val r = base0 + lv[(b + k * 4) % n] * half * 0.06f
                    val q = c + Offset(cos(a), sin(a)) * r; if (j == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y)
                }
                drawPath(p, pal.at(k / 7f, 0.6f).copy(alpha = 0.6f - k * 0.06f), style = Stroke(width = 1.6f * u))
            }
        }
        "nova" -> {   // a supernova: each moment's spectrum flung out as a ring, the newest in the middle
            for (k in 0 until 16) {
                val row = s.row(k * 2); val r = half * (0.08f + k * 0.058f)
                for (b in 0 until n step 3) {
                    val v = row[b]; if (v < 0.15f) continue
                    val a = b * 2f * PI.toFloat() / n
                    drawCircle(pal.at(t(b), v).copy(alpha = v * (1f - k / 16f)), (1f + 3f * v) * u, c + Offset(cos(a), sin(a)) * r)
                }
            }
        }
        "honeycomb" -> {   // a honeycomb round the middle, its cells lighting up with the bands
            val cell = half * 0.12f; val hh = cell * sqrt3
            var i = 0
            for (q in -4..4) for (r in -4..4) {
                if (abs(q + r) > 4) continue
                val x = c.x + cell * 1.5f * q; val y = c.y + hh * (r + q / 2f)
                if (hypot(x - c.x, y - c.y) > half * 0.98f) continue
                val v = lv[(i * 7) % n]; i++
                val p = Path(); for (j in 0..6) { val a = j * PI.toFloat() / 3; val px = x + cell * 0.92f * cos(a); val py = y + cell * 0.92f * sin(a); if (j == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                drawPath(p, pal.at(t((i * 7) % n), v).copy(alpha = 0.08f + 0.8f * v))
            }
        }
        "heart" -> {   // a heart beating with the bass, an outline per part of the spectrum
            for (k in 0 until 5) {
                val v = if (k == 0) s.bass else band(k * n / 5, (k + 1) * n / 5)
                val sc = half * (0.18f + k * 0.14f) * (1f + 0.12f * v)
                val p = Path()
                for (j in 0..80) {
                    val tt = j * 2f * PI.toFloat() / 80
                    val x = 16f * sin(tt).pow(3); val y = -(13f * cos(tt) - 5f * cos(2 * tt) - 2f * cos(3 * tt) - cos(4 * tt))
                    val q = c + Offset(x, y) * (sc / 17f); if (j == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y)
                }
                if (k == 0) drawPath(p, pal.at(0f, v).copy(alpha = 0.5f + 0.5f * v)) else drawPath(p, pal.at(k / 4f, v).copy(alpha = 0.25f + 0.6f * v), style = Stroke(width = (1.5f + 2f * v) * u))
            }
        }
        "sunflower" -> {   // seeds of a sunflower on the golden angle, each glowing with a band
            val seeds = 220
            for (i in 0 until seeds) {
                val a = i * 2.39996f + s.phase * 0.05f; val r = half * 0.93f * kotlin.math.sqrt(i / seeds.toFloat())
                val b = (i * n / seeds).coerceIn(0, n - 1); val v = lv[b]
                drawCircle(pal.at(t(b), v).copy(alpha = 0.25f + 0.75f * v), (1.5f + 4f * v) * u, c + Offset(cos(a), sin(a)) * r)
            }
        }
        else -> return false
    }
    return true
}

private fun DrawScope.drawVisPart10(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    val lv = s.levels
    val n = lv.size
    val w = size.width
    val h = size.height
    val u = density
    val c = Offset(w / 2, h / 2)
    val half = min(w, h) / 2
    fun t(b: Int) = b / (n - 1f)
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until hi) sum += lv[b]; return sum / (hi - lo) }
    when (style) {
        "vortex" -> {   // arms swirling into the middle, longer and brighter where it's loud
            val arms = 12
            for (k in 0 until arms) {
                val v = band(k * n / arms, (k + 1) * n / arms); val p = Path()
                for (j in 0..30) {
                    val f = j / 30f; val a = k * 2f * PI.toFloat() / arms + f * 3f + s.phase * 0.8f
                    val r = half * (0.05f + 0.9f * f * (0.5f + 0.5f * v))
                    val q = c + Offset(cos(a), sin(a)) * r; if (j == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y)
                }
                drawPath(p, pal.at(k / (arms - 1f), v).copy(alpha = 0.3f + 0.7f * v), style = Stroke(width = (1.2f + 3f * v) * u, cap = StrokeCap.Round))
            }
        }
        "iris" -> {   // an eye's iris: fine fibres round a pupil that opens and closes with the bass
            val pupil = half * (0.12f + 0.08f * (1f - s.bass)); val outer = half * 0.9f
            for (b in 0 until n * 2) {
                val bb = b % n; val v = lv[bb]; val a = b * PI.toFloat() / n
                val dir = Offset(cos(a), sin(a))
                drawLine(pal.at(t(bb), v).copy(alpha = 0.3f + 0.6f * v), c + dir * (pupil * 1.15f), c + dir * (pupil * 1.15f + (outer - pupil) * (0.5f + 0.5f * v)), strokeWidth = 1.5f * u)
            }
            drawCircle(Color.Black.copy(alpha = 0.85f), pupil, c)
            drawCircle(pal.main.copy(alpha = 0.5f), outer, c, style = Stroke(width = 2f * u))
        }
        "clockwork" -> {   // gears of ticks turning at different speeds, each ring a part of the spectrum
            for (k in 0 until 5) {
                val ticks = 24 + k * 12; val v = band(k * n / 5, (k + 1) * n / 5)
                val r = half * (0.2f + k * 0.17f); val rot = s.phase * (0.6f - k * 0.1f) * (if (k % 2 == 0) 1 else -1)
                for (j in 0 until ticks) {
                    val a = rot + j * 2f * PI.toFloat() / ticks; val dir = Offset(cos(a), sin(a))
                    val len = half * (0.03f + 0.06f * v * (if (j % 4 == 0) 1.6f else 1f))
                    drawLine(pal.at(k / 4f, v).copy(alpha = 0.3f + 0.7f * v), c + dir * r, c + dir * (r + len), strokeWidth = 1.6f * u)
                }
            }
        }
        else -> return false
    }
    return true
}

/** A whole turn, in radians. */
internal val VIS_TAU = (2 * PI).toFloat()

private val NEON_HALO = listOf(7f to 0.06f, 4f to 0.10f, 2f to 0.18f)

/** A style you made: its base style drawn with your changes. The levels are scaled for amp while it's drawn, then put back. */
private fun DrawScope.drawMyVis(d: MyVisStyle, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean) {
    if (d.base.startsWith("myvis-")) return   // made from one of yours: not allowed (it could go round in circles)
    if (d.dual) {
        // Two at once, each shaped and coloured its own way: the bottom one (in its own colour, if it has one) and the middle one
        val b = d.bottom()
        val c2 = if (pal.forced) pal.key else Vis.colorFor(d.key + "#bottom") ?: d.color2   // the colour you set for its bottom part, else the one it was made with
        val pal2 = if (c2.isNotEmpty()) pal.withKey(c2) else pal
        val middle = d.copy(dual = false)
        when (MyVis.part) {
            MyVis.PART_MIDDLE -> drawMyVis(middle, s, pal, fg, backdrop)
            MyVis.PART_BOTTOM -> drawMyVis(b, s, pal2, fg, backdrop)
            else -> {
                val h = if (b.base == "rain" || b.base == "matrix") size.height else size.height * 0.4f   // rain falls all the way down
                translate(top = size.height - h) { clipRect(0f, 0f, size.width, h) { withSize(size.width, h) { drawMyVis(b, s, pal2, fg, backdrop) } } }
                drawMyVis(middle, s, pal, fg, backdrop)
            }
        }
        return
    }
    val lv = s.levels
    val keep = lv.copyOf()
    if (d.amp != 1f) for (i in lv.indices) lv[i] = (lv[i] * d.amp).coerceIn(0f, 1f)
    val mid = Offset(size.width / 2, size.height / 2)
    fun faint(alpha: Float, block: DrawScope.() -> Unit) {
        val paint = androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha }
        drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), paint)
        block()
        drawContext.canvas.restore()
    }
    fun DrawScope.plain(b: String, turns: Boolean) {
        val m = Offset(size.width / 2, size.height / 2)
        val turn = if (turns && d.spin > 0f) s.phase * 90f * d.spin else 0f
        rotateIf(turn, m) { if (d.flip) scaleY(-1f, m) { drawVis(b, s, pal, fg, backdrop) } else drawVis(b, s, pal, fg, backdrop) }
    }
    fun DrawScope.shaped(b: String, turns: Boolean) {
        val m = Offset(size.width / 2, size.height / 2)
        if (d.mirror) {
            clipRect(right = size.width / 2) { plain(b, turns) }
            scaleX(-1f, m) { clipRect(right = size.width / 2) { plain(b, turns) } }
        } else plain(b, turns)
    }
    fun DrawScope.whole(b: String, turns: Boolean) {
        val m = Offset(size.width / 2, size.height / 2)
        if (d.echo) faint(0.35f) { scaleBoth(1.05f, m) { shaped(b, turns) } }
        shaped(b, turns)
        if (d.reflect) faint(0.28f) { scaleY(-1f, m) { shaped(b, turns) } }
    }
    try {
        whole(d.base, true)
    } finally {
        keep.copyInto(lv)
    }
}

private val sqrt3 = kotlin.math.sqrt(3f)

private inline fun DrawScope.rotateIf(deg: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    if (deg == 0f) block() else { drawContext.transform.rotate(deg, pivot); block(); drawContext.transform.rotate(-deg, pivot) }
}
private inline fun DrawScope.scaleY(k: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    drawContext.transform.scale(1f, k, pivot); block(); drawContext.transform.scale(1f, 1f / k, pivot)
}
private inline fun DrawScope.scaleX(k: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    drawContext.transform.scale(k, 1f, pivot); block(); drawContext.transform.scale(1f / k, 1f, pivot)
}
private inline fun DrawScope.scaleBoth(k: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    drawContext.transform.scale(k, k, pivot); block(); drawContext.transform.scale(1f / k, 1f / k, pivot)
}
