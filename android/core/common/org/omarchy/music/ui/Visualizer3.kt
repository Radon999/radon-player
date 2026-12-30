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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** 8.0: twenty-five more visualizer styles (drawn by [drawVis3]). Fifteen stand on the bottom edge and grow up from
 *  it (none hangs in the air or from the top), ten sit around the middle. */
internal val VIS3_BOTTOM: List<Pair<String, String>> = listOf(
    "surf" to "Surf", "litwindows" to "Lit windows", "candlerow" to "Candles", "tuliprow" to "Tulips", "fountains" to "Fountains",
    "faders" to "Faders", "bookshelf" to "Bookshelf", "pinerow" to "Pine row", "stalagmites" to "Stalagmites", "regatta" to "Regatta",
    "cattails" to "Cattails", "speakerrow" to "Speaker stack", "neontubes" to "Neon tubes", "ridges" to "Mountain range")
internal val VIS3_CENTRED: List<Pair<String, String>> = listOf(
    "discoball" to "Mirror ball", "dreamcatcher" to "Dream catcher", "bigwheel" to "Big wheel", "halo" to "Light rings", "turbine" to "Turbine",
    "dahlia" to "Dahlia", "nautilus" to "Shell", "zodiac" to "Zodiac", "speakercone" to "Speaker cone", "ringedplanet" to "Ringed planet")

private val VIS3_KEYS: Set<String> = (VIS3_BOTTOM + VIS3_CENTRED).map { it.first }.toHashSet()

/** Draws style if it is one of the twenty-five (true), else nothing (false). */
internal fun DrawScope.drawVis3(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean): Boolean {
    if (style !in VIS3_KEYS) return false
    // (9.2.2) In parts: as one it was longer than the phone (or the PC) will ever compile, so every picture was worked out the slow way
    when (style) {
        "surf", "litwindows", "candlerow", "tuliprow", "fountains", "faders", "bookshelf", "pinerow" -> drawVis3Part1(style, s, pal, fg, backdrop)
        "stalagmites", "regatta", "cattails", "speakerrow", "neontubes", "ridges", "handsup", "discoball" -> drawVis3Part2(style, s, pal, fg, backdrop)
        "dreamcatcher", "bigwheel", "halo", "turbine", "dahlia", "nautilus", "zodiac", "speakercone" -> drawVis3Part3(style, s, pal, fg, backdrop)
        "ringedplanet" -> drawVis3Part4(style, s, pal, fg, backdrop)
        else -> return false
    }
    return true
}

private fun DrawScope.drawVis3Part1(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean) {
    val lv = s.levels; val n = lv.size
    val w = size.width; val h = size.height; val u = density
    val base = if (backdrop) h else h * 0.8f
    val tau = 2f * PI.toFloat(); val ph = s.phase
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until max(hi, lo + 1)) sum += lv[min(b, n - 1)]; return sum / max(hi - lo, 1) }
    fun part(i: Int, k: Int) = band(i * n / k, (i + 1) * n / k)
    /** The level at f along the spectrum (0..1), smooth between bands. */
    fun at(f: Float): Float { val x = f.coerceIn(0f, 1f) * (n - 1); val i = x.toInt().coerceIn(0, n - 1); val j = min(i + 1, n - 1); return lv[i] + (lv[j] - lv[i]) * (x - i) }
    when (style) {
        // ───── standing on the bottom ─────
        "surf" -> { // three sheets of water, the front one's crest following the music, foam along it
            for (layer in 0 until 3) { val p = Path(); p.moveTo(0f, base); val amp = base * (0.75f - layer * 0.2f)
                for (i in 0..60) { val f = i / 60f; val y = base - max(3f * u, at(f) * amp) - sin(f * 9f + ph * (0.8f + layer * 0.5f) + layer * 2f) * 4f * u * (layer + 1)
                    p.lineTo(f * w, min(base, y)) }
                p.lineTo(w, base); p.close()
                drawPath(p, pal.at(layer / 2f, 0.6f).copy(alpha = 0.22f + layer * 0.2f))
                if (layer == 2) { val foam = Path()
                    for (i in 0..60) { val f = i / 60f; val y = min(base, base - max(3f * u, at(f) * amp) - sin(f * 9f + ph * 1.8f + 4f) * 12f * u); if (i == 0) foam.moveTo(0f, y) else foam.lineTo(f * w, y) }
                    drawPath(foam, Color.White.copy(alpha = 0.75f), style = Stroke(2.2f * u, cap = StrokeCap.Round)) } } }
        "litwindows" -> { val k = min(n, 16); val pw = w / k // buildings of fixed heights; the music lights their windows from the ground up
            for (i in 0 until k) { val v = part(i, k); val bh = base * (0.45f + 0.5f * (((i * 37) % 11) / 10f)); val x = i * pw + pw * 0.06f; val ww = pw * 0.88f
                drawRect(Color.Black.copy(alpha = 0.55f), Offset(x, base - bh), Size(ww, bh))
                val rows = max(3, (bh / (pw * 0.42f)).toInt()); val cols = 3; val lit = (v * rows + 0.4f).toInt()
                for (r in 0 until rows) for (cc in 0 until cols) { val on = r < lit && ((i * 7 + r * 3 + cc * 5) % 5 != 0)
                    drawRect(pal.at(i / (k - 1f), (r + 1f) / rows).copy(alpha = if (on) 0.9f else 0.07f),
                        Offset(x + ww * (0.14f + cc * 0.27f), base - (r + 1) * bh / rows + bh / rows * 0.25f), Size(ww * 0.17f, bh / rows * 0.5f)) } } }
        "candlerow" -> { val k = min(n, 18); val pw = w / k
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val ch = base * (0.14f + 0.2f * (((i * 13) % 7) / 6f)); val cw = pw * 0.36f
                drawRoundRect(lerpTo(Color.White, col, 0.3f).copy(alpha = 0.75f), Offset(x - cw / 2, base - ch), Size(cw, ch), CornerRadius(cw * 0.2f, cw * 0.2f))
                drawLine(Color.Black.copy(alpha = 0.7f), Offset(x, base - ch), Offset(x, base - ch - 4f * u), 1.2f * u)
                // the flame: taller with its band, leaning a little as it flickers
                val fh = max(5f * u, v * base * 0.6f); val lean = sin(ph * 5f + i * 1.7f) * fh * 0.08f; val fw = cw * (0.45f + 0.3f * v)
                val fl = Path(); fl.moveTo(x, base - ch - 3f * u); fl.quadraticTo(x - fw, base - ch - fh * 0.35f, x + lean, base - ch - fh)
                fl.quadraticTo(x + fw, base - ch - fh * 0.35f, x, base - ch - 3f * u); fl.close()
                drawPath(fl, col.copy(alpha = 0.55f + 0.45f * v))
                drawCircle(Color.White.copy(alpha = 0.7f), fw * 0.3f, Offset(x, base - ch - min(fh * 0.25f, 9f * u) - 2f * u))
                drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.3f * v), Color.Transparent), Offset(x, base - ch - fh * 0.5f), fh * 0.8f + 1f), fh * 0.8f + 1f, Offset(x, base - ch - fh * 0.5f)) } }
        "tuliprow" -> { val k = min(n, 20); val pw = w / k
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val st = max(6f * u, v * base * 0.8f); val sway = sin(ph * 1.4f + i * 0.9f) * pw * 0.12f
                val head = Offset(x + sway, base - st); val r = pw * (0.22f + 0.1f * v)
                val stem = Path(); stem.moveTo(x, base); stem.quadraticTo(x, base - st * 0.5f, head.x, head.y)
                drawPath(stem, Color(0xFF4E9A52).copy(alpha = 0.85f), style = Stroke(max(1.5f * u, pw * 0.07f), cap = StrokeCap.Round))
                if (st > r * 3f) drawLine(Color(0xFF4E9A52).copy(alpha = 0.7f), Offset(x, base), Offset(x + (if (i % 2 == 0) r else -r) * 1.2f, base - st * 0.4f), max(2f * u, pw * 0.1f), cap = StrokeCap.Round)
                val cup = Path(); cup.moveTo(head.x - r, head.y); cup.quadraticTo(head.x - r * 1.1f, head.y - r * 1.5f, head.x - r * 0.5f, head.y - r * 1.9f)
                cup.lineTo(head.x, head.y - r * 1.2f); cup.lineTo(head.x + r * 0.5f, head.y - r * 1.9f)
                cup.quadraticTo(head.x + r * 1.1f, head.y - r * 1.5f, head.x + r, head.y); cup.quadraticTo(head.x, head.y + r * 0.7f, head.x - r, head.y); cup.close()
                drawPath(cup, col.copy(alpha = 0.6f + 0.4f * v)) } }
        "fountains" -> { val k = min(n, 12); val pw = w / k // a jet per band: up from the ground, spreading and falling back in drops
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val jh = max(5f * u, v * base * 0.88f)
                drawLine(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), col.copy(alpha = 0.5f)), base - jh, base), Offset(x, base), Offset(x, base - jh), max(1.5f * u, pw * 0.07f), cap = StrokeCap.Round)
                for (side in -1..1 step 2) { val arc = Path(); arc.moveTo(x, base - jh); arc.quadraticTo(x + side * pw * 0.28f, base - jh * 1.02f, x + side * pw * 0.4f, base - jh * 0.55f)
                    drawPath(arc, col.copy(alpha = 0.35f + 0.4f * v), style = Stroke(1.4f * u, cap = StrokeCap.Round))
                    for (d in 0 until 5) { val f = ((ph * 0.9f + d * 0.2f + i * 0.13f) % 1f); val dx = x + side * pw * (0.1f + 0.32f * f); val dy = base - jh + jh * f * f
                        drawCircle(col.copy(alpha = (1f - f) * (0.3f + 0.6f * v)), (1.2f + 1.3f * v) * u, Offset(dx, dy)) } }
                drawOval(col.copy(alpha = 0.25f + 0.3f * v), Offset(x - pw * 0.4f, base - 3f * u), Size(pw * 0.8f, 6f * u)) } }
        "faders" -> { val k = min(n, 16); val pw = w / k // a mixing desk: a slot per band, its knob riding at the level
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val top = base * 0.1f; val y = base - 8f * u - v * (base - top - 16f * u)
                drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(x - 2f * u, top), Size(4f * u, base - top), CornerRadius(2f * u, 2f * u))
                drawRoundRect(col.copy(alpha = 0.75f), Offset(x - 2f * u, y), Size(4f * u, base - y), CornerRadius(2f * u, 2f * u))
                for (m in 1..4) drawLine(fg.copy(alpha = 0.18f), Offset(x - pw * 0.3f, top + (base - top) * m / 5f), Offset(x - pw * 0.16f, top + (base - top) * m / 5f), 1f * u)
                val kw = pw * 0.56f; val kh = max(9f * u, pw * 0.3f)
                drawRoundRect(lerpTo(Color.White, col, 0.35f), Offset(x - kw / 2, y - kh / 2), Size(kw, kh), CornerRadius(3f * u, 3f * u))
                drawLine(Color.Black.copy(alpha = 0.6f), Offset(x - kw * 0.35f, y), Offset(x + kw * 0.35f, y), 1.4f * u) } }
        "bookshelf" -> { val k = min(n, 24); val pw = w / k
            drawRect(fg.copy(alpha = 0.3f), Offset(0f, base - 2f * u), Size(w, 2f * u))
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val bh = base * (0.2f + 0.14f * (((i * 29) % 9) / 8f)) + v * base * 0.5f; val x = i * pw + pw * 0.05f; val ww = pw * 0.9f
                drawRoundRect(col.copy(alpha = 0.45f + 0.5f * v), Offset(x, base - bh), Size(ww, bh), CornerRadius(2f * u, 2f * u))
                drawRect(Color.Black.copy(alpha = 0.3f), Offset(x, base - bh * 0.86f), Size(ww, 2f * u)); drawRect(Color.Black.copy(alpha = 0.3f), Offset(x, base - bh * 0.16f), Size(ww, 2f * u))
                drawRect(Color.White.copy(alpha = 0.5f), Offset(x + ww * 0.3f, base - bh * 0.7f), Size(ww * 0.4f, bh * 0.3f * (0.4f + 0.6f * (((i * 5) % 4) / 3f)))) } }
        "pinerow" -> { val k = min(n, 18); val pw = w / k
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val th = max(8f * u, base * (0.12f + 0.8f * v)); val tw = pw * (0.5f + 0.2f * v)
                drawRect(Color(0xFF5A4030).copy(alpha = 0.8f), Offset(x - pw * 0.05f, base - th * 0.14f), Size(pw * 0.1f, th * 0.14f))
                for (tier in 0 until 3) { val y0 = base - th * (0.12f + tier * 0.27f); val y1 = base - th * (0.52f + tier * 0.24f).coerceAtMost(1f); val half2 = tw * (1f - tier * 0.25f)
                    val tri = Path(); tri.moveTo(x - half2, y0); tri.lineTo(x, y1); tri.lineTo(x + half2, y0); tri.close()
                    drawPath(tri, col.copy(alpha = 0.5f + 0.16f * tier + 0.2f * v)) } } }
    }
}

private fun DrawScope.drawVis3Part2(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean) {
    val lv = s.levels; val n = lv.size
    val w = size.width; val h = size.height; val u = density
    val base = if (backdrop) h else h * 0.8f
    val c = Offset(w / 2, h / 2); val half = min(w, h) / 2
    val tau = 2f * PI.toFloat(); val ph = s.phase
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until max(hi, lo + 1)) sum += lv[min(b, n - 1)]; return sum / max(hi - lo, 1) }
    fun part(i: Int, k: Int) = band(i * n / k, (i + 1) * n / k)
    /** The level at f along the spectrum (0..1), smooth between bands. */
    fun at(f: Float): Float { val x = f.coerceIn(0f, 1f) * (n - 1); val i = x.toInt().coerceIn(0, n - 1); val j = min(i + 1, n - 1); return lv[i] + (lv[j] - lv[i]) * (x - i) }
    when (style) {
        "stalagmites" -> { val k = min(n, 22); val pw = w / k
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val sh = max(5f * u, v * base * 0.92f)
                val sp = Path(); sp.moveTo(x - pw * 0.62f, base); sp.quadraticTo(x - pw * 0.14f, base - sh * 0.4f, x, base - sh); sp.quadraticTo(x + pw * 0.14f, base - sh * 0.4f, x + pw * 0.62f, base); sp.close()
                drawPath(sp, Brush.verticalGradient(listOf(lerpTo(col, Color.White, 0.5f).copy(alpha = 0.9f), col.copy(alpha = 0.35f)), base - sh, base))
                drawLine(Color.White.copy(alpha = 0.35f), Offset(x - pw * 0.05f, base - sh * 0.85f), Offset(x - pw * 0.2f, base - sh * 0.25f), 1f * u) } }
        "regatta" -> { val k = min(n, 12); val pw = w / k // a line of boats on the water; each sail as tall as its band
            drawRect(pal.at(0.5f, 0.4f).copy(alpha = 0.22f), Offset(0f, base - 5f * u), Size(w, 5f * u))
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val bob = sin(ph * 1.6f + i * 1.1f) * 2.5f * u; val x = (i + 0.5f) * pw; val y = base - 6f * u + bob
                val sh = max(8f * u, v * base * 0.85f)
                val hull = Path(); hull.moveTo(x - pw * 0.36f, y - 5f * u); hull.lineTo(x + pw * 0.4f, y - 5f * u); hull.lineTo(x + pw * 0.26f, y + 3f * u); hull.lineTo(x - pw * 0.26f, y + 3f * u); hull.close()
                drawPath(hull, fg.copy(alpha = 0.7f))
                drawLine(fg.copy(alpha = 0.7f), Offset(x, y - 5f * u), Offset(x, y - 7f * u - sh), 1.3f * u)
                val sail = Path(); sail.moveTo(x + 2f * u, y - 7f * u - sh); sail.quadraticTo(x + pw * 0.5f, y - 7f * u - sh * 0.4f, x + pw * 0.36f, y - 8f * u); sail.lineTo(x + 2f * u, y - 8f * u); sail.close()
                drawPath(sail, col.copy(alpha = 0.6f + 0.4f * v))
                val jib = Path(); jib.moveTo(x - 2f * u, y - 7f * u - sh * 0.8f); jib.lineTo(x - pw * 0.3f, y - 8f * u); jib.lineTo(x - 2f * u, y - 8f * u); jib.close()
                drawPath(jib, Color.White.copy(alpha = 0.55f + 0.3f * v)) } }
        "cattails" -> { val k = min(n, 26); val pw = w / k
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val st = max(8f * u, base * (0.1f + 0.82f * v)); val sway = sin(ph * 1.2f + i * 0.7f) * pw * 0.35f * (0.4f + v)
                val top = Offset(x + sway, base - st)
                val stem = Path(); stem.moveTo(x, base); stem.quadraticTo(x, base - st * 0.55f, top.x, top.y)
                drawPath(stem, Color(0xFF7C9A4E).copy(alpha = 0.8f), style = Stroke(1.5f * u, cap = StrokeCap.Round))
                val leaf = Path(); leaf.moveTo(x, base); leaf.quadraticTo(x + (if (i % 2 == 0) 1 else -1) * pw * 0.5f, base - st * 0.35f, x + (if (i % 2 == 0) 1 else -1) * pw * 0.9f, base - st * 0.5f)
                drawPath(leaf, Color(0xFF7C9A4E).copy(alpha = 0.5f), style = Stroke(1.3f * u, cap = StrokeCap.Round))
                // the brown head, a little below the tip
                val hl = max(8f * u, st * 0.2f); val a = Offset(top.x - sway * 0.12f, top.y + hl * 1.25f); val b = Offset(top.x - sway * 0.02f, top.y + hl * 0.25f)
                drawLine(col.copy(alpha = 0.65f + 0.35f * v), a, b, max(3.5f * u, pw * 0.3f), cap = StrokeCap.Round) } }
        "speakerrow" -> { val k = min(n, 8); val pw = w / k; val bw = min(pw * 0.86f, base * 0.5f) // cabinets on the floor, their cones pushing out with the music
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val bh = min(base * 0.96f, bw * 1.9f)
                drawRoundRect(Color.Black.copy(alpha = 0.6f), Offset(x - bw / 2, base - bh), Size(bw, bh), CornerRadius(4f * u, 4f * u))
                drawRoundRect(col.copy(alpha = 0.5f), Offset(x - bw / 2, base - bh), Size(bw, bh), CornerRadius(4f * u, 4f * u), style = Stroke(1.2f * u))
                val big = Offset(x, base - bh * 0.34f); val r = bw * 0.36f * (0.82f + 0.26f * v)
                drawCircle(col.copy(alpha = 0.25f + 0.5f * v), r, big); drawCircle(col.copy(alpha = 0.9f), r, big, style = Stroke(1.6f * u))
                drawCircle(lerpTo(col, Color.White, 0.5f).copy(alpha = 0.6f + 0.4f * v), r * 0.36f, big)
                val small = Offset(x, base - bh * 0.78f); val r2 = bw * 0.17f * (0.85f + 0.3f * at((i + 0.5f) / k * 0.5f + 0.5f))
                drawCircle(col.copy(alpha = 0.7f), r2, small, style = Stroke(1.4f * u)); drawCircle(col.copy(alpha = 0.5f), r2 * 0.4f, small) } }
        "neontubes" -> { val k = min(n, 20); val pw = w / k
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val th = max(6f * u, v * base * 0.92f); val tw = max(3f * u, pw * 0.26f)
                drawLine(col.copy(alpha = 0.16f + 0.2f * v), Offset(x, base - tw), Offset(x, base - th), tw * 3.2f, cap = StrokeCap.Round)
                drawLine(col.copy(alpha = 0.6f + 0.4f * v), Offset(x, base - tw / 2), Offset(x, base - th), tw, cap = StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.75f), Offset(x, base - tw / 2), Offset(x, base - th), tw * 0.3f, cap = StrokeCap.Round)
                drawRect(fg.copy(alpha = 0.5f), Offset(x - tw * 0.8f, base - 3f * u), Size(tw * 1.6f, 3f * u)) } }
        "ridges" -> { // three ranges one behind another, each from its own third of the sound; snow on the nearest peaks
            for (layer in 0 until 3) { val p = Path(); p.moveTo(0f, base); val amp = base * (0.95f - layer * 0.25f); val pts = 24
                val ys = FloatArray(pts + 1) { i -> val f = i / pts.toFloat(); val jag = if (i % 2 == 0) 1f else 0.62f
                    base - max(4f * u, at((f * 0.6f + layer * 0.2f)) * amp * jag + base * 0.05f * (3 - layer)) }
                for (i in 0..pts) p.lineTo(i / pts.toFloat() * w, ys[i])
                p.lineTo(w, base); p.close()
                drawPath(p, pal.at(layer / 2f, 0.5f).copy(alpha = 0.25f + layer * 0.22f))
                if (layer == 2) for (i in 2 until pts step 2) { val x = i / pts.toFloat() * w; val y = ys[i]; val d = (base - y) * 0.16f; if (d < 4f * u) continue
                    val cap = Path(); cap.moveTo(x, y); cap.lineTo(x - w / pts * 0.42f, y + d); cap.lineTo(x, y + d * 0.6f); cap.lineTo(x + w / pts * 0.42f, y + d); cap.close()
                    drawPath(cap, Color.White.copy(alpha = 0.7f)) } } }
        "handsup" -> { val k = min(n, 22); val pw = w / k // a crowd along the bottom: every arm goes up as far as its band
            for (i in 0 until k) { val v = part(i, k); val col = pal.at(i / (k - 1f), v); val x = (i + 0.5f) * pw; val hr = pw * 0.26f; val hy = base - hr * 2.4f - (((i * 17) % 5) / 4f) * hr
                drawCircle(Color.Black.copy(alpha = 0.6f), hr, Offset(x, hy)); drawRoundRect(Color.Black.copy(alpha = 0.6f), Offset(x - hr * 1.3f, hy + hr * 0.8f), Size(hr * 2.6f, base - hy), CornerRadius(hr * 0.8f, hr * 0.8f))
                val reach = max(hr, v * (hy - base * 0.04f)); val wave = sin(ph * 4f + i * 1.3f) * hr * 0.8f * v
                for (side in -1..1 step 2) { val hand = Offset(x + side * hr * 1.5f + wave, hy + hr - reach)
                    drawLine(col.copy(alpha = 0.55f + 0.45f * v), Offset(x + side * hr * 1.1f, hy + hr * 1.3f), hand, max(2f * u, hr * 0.42f), cap = StrokeCap.Round)
                    drawCircle(lerpTo(col, Color.White, 0.4f).copy(alpha = 0.7f + 0.3f * v), max(2f * u, hr * 0.36f), hand) } } }
        // ───── around the middle ─────
        "discoball" -> { val r = half * 0.62f // a ball of mirrors: each row a ring of tiles, lit by the sound; rays leave it on the bass
            for (j in 0 until 16) { val a = j * tau / 16f + ph * 0.15f; val v = lv[(j * n / 16) % n]
                drawLine(Brush.linearGradient(listOf(pal.at(j / 15f, v).copy(alpha = 0.5f * v), Color.Transparent), Offset(c.x + cos(a) * r, c.y + sin(a) * r), Offset(c.x + cos(a) * half, c.y + sin(a) * half)),
                    Offset(c.x + cos(a) * r, c.y + sin(a) * r), Offset(c.x + cos(a) * half * (0.8f + 0.2f * v), c.y + sin(a) * half * (0.8f + 0.2f * v)), (1f + 2.5f * v) * u, cap = StrokeCap.Round) }
            drawCircle(Color.Black.copy(alpha = 0.5f), r, c)
            val rows = 9
            for (row in 0 until rows) { val lat = (row + 0.5f) / rows * PI.toFloat() - PI.toFloat() / 2f; val y = c.y + sin(lat) * r; val rr = cos(lat) * r; val tiles = max(4, (rr / r * 14f).toInt()); val th = r / rows * 1.5f
                for (j in 0 until tiles) { val f = ((j + 0.5f) / tiles + ph * 0.05f) % 1f; val x = c.x - cos(f * PI.toFloat()) * rr; val tw = rr * PI.toFloat() / tiles * sin(f * PI.toFloat()).coerceAtLeast(0.15f)
                    val v = lv[((j * 5 + row * 3) % n + n) % n]
                    drawRect(pal.at(j / (tiles - 1f), v).copy(alpha = 0.15f + 0.8f * v), Offset(x - tw * 0.45f, y - th * 0.42f), Size(tw * 0.9f, th * 0.84f)) } }
            drawCircle(Color.White.copy(alpha = 0.25f + 0.3f * s.bass), r * 0.18f, Offset(c.x - r * 0.35f, c.y - r * 0.4f)) }
    }
}

private fun DrawScope.drawVis3Part3(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean) {
    val lv = s.levels; val n = lv.size
    val w = size.width; val h = size.height; val u = density
    val c = Offset(w / 2, h / 2); val half = min(w, h) / 2
    val tau = 2f * PI.toFloat(); val ph = s.phase
    fun band(lo: Int, hi: Int): Float { var sum = 0f; for (b in lo until max(hi, lo + 1)) sum += lv[min(b, n - 1)]; return sum / max(hi - lo, 1) }
    fun part(i: Int, k: Int) = band(i * n / k, (i + 1) * n / k)
    /** The level at f along the spectrum (0..1), smooth between bands. */
    fun at(f: Float): Float { val x = f.coerceIn(0f, 1f) * (n - 1); val i = x.toInt().coerceIn(0, n - 1); val j = min(i + 1, n - 1); return lv[i] + (lv[j] - lv[i]) * (x - i) }
    when (style) {
        "dreamcatcher" -> { val r = half * 0.6f; val k = 14
            drawCircle(pal.at(0.5f, 0.6f).copy(alpha = 0.85f), r, c, style = Stroke(3.5f * u))
            // the web: loops between the hoop and smaller rings, pulled in by the sound
            for (ring in 0 until 4) { val p = Path(); val r0 = r * (1f - ring * 0.22f); val r1 = r * (0.78f - ring * 0.22f)
                for (j in 0..k) { val a = j * tau / k + ring * tau / k / 2f; val v = lv[((j % k) * n / k + ring * 3) % n]; val am = a + tau / k / 2f
                    val o = Offset(c.x + cos(a) * r0, c.y + sin(a) * r0); val mid = Offset(c.x + cos(am) * r1 * (1f - 0.25f * v), c.y + sin(am) * r1 * (1f - 0.25f * v))
                    if (j == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y); p.lineTo(mid.x, mid.y) }
                drawPath(p, pal.at(ring / 3f, 0.7f).copy(alpha = 0.45f + 0.4f * s.bass), style = Stroke(1.1f * u)) }
            drawCircle(pal.at(0f, s.bass).copy(alpha = 0.5f + 0.5f * s.bass), r * 0.07f, c)
            // three feathers hanging under it, swinging; each as long as its part of the sound
            for (j in -1..1) { val v = part(j + 1, 3); val x0 = c.x + j * r * 0.5f; val y0 = c.y + r * (if (j == 0) 1f else 0.86f); val len = min(half * 0.36f, h - y0 - 2f * u).coerceAtLeast(0f) * (0.55f + 0.45f * v); val sw = sin(ph * 1.3f + j) * len * 0.12f
                val tip = Offset(x0 + sw, y0 + len)
                drawLine(fg.copy(alpha = 0.6f), Offset(x0, y0), Offset(x0 + sw * 0.4f, y0 + len * 0.4f), 1f * u)
                val fe = Path(); fe.moveTo(x0 + sw * 0.4f, y0 + len * 0.4f); fe.quadraticTo(tip.x - len * 0.16f, y0 + len * 0.7f, tip.x, tip.y); fe.quadraticTo(tip.x + len * 0.16f, y0 + len * 0.7f, x0 + sw * 0.4f, y0 + len * 0.4f); fe.close()
                drawPath(fe, pal.at((j + 1) / 2f, v).copy(alpha = 0.5f + 0.45f * v)); drawCircle(pal.at((j + 1) / 2f, 1f), 2.5f * u, Offset(x0 + sw * 0.4f, y0 + len * 0.4f)) } }
        "bigwheel" -> { val r = half * 0.78f; val k = 16; val turn = ph * 0.2f
            drawCircle(fg.copy(alpha = 0.45f), r, c, style = Stroke(2f * u)); drawCircle(fg.copy(alpha = 0.3f), r * 0.72f, c, style = Stroke(1f * u))
            for (j in 0 until k) { val a = j * tau / k + turn; val v = lv[j * n / k]; val col = pal.at(j / (k - 1f), v); val rim = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
                drawLine(col.copy(alpha = 0.3f + 0.6f * v), Offset(c.x + cos(a) * r * 0.2f, c.y + sin(a) * r * 0.2f), rim, (1f + 2f * v) * u)
                val cw = half * (0.07f + 0.07f * v)
                drawRoundRect(col.copy(alpha = 0.6f + 0.4f * v), Offset(rim.x - cw, rim.y), Size(cw * 2, cw * 1.5f), CornerRadius(cw * 0.4f, cw * 0.4f))
                drawCircle(Color.White.copy(alpha = 0.5f + 0.5f * v), 1.8f * u, rim) }
            drawCircle(pal.at(0f, s.bass).copy(alpha = 0.5f + 0.5f * s.bass), r * (0.14f + 0.07f * s.bass), c) }
        "halo" -> { val k = 40 // arcs of light in three rings, each piece as bright and as thick as its band
            for (ring in 0 until 3) { val r = half * (0.5f + ring * 0.2f); val d = Size(r * 2, r * 2); val tl = Offset(c.x - r, c.y - r); val seg = 360f / k
                for (j in 0 until k) { val v = lv[((if (ring % 2 == 0) j else k - 1 - j) * n / k + ring * 5) % n]
                    drawArc(pal.at(j / (k - 1f), v).copy(alpha = 0.1f + 0.85f * v), j * seg + ph * (6f + ring * 5f) * (if (ring == 1) -1f else 1f), seg * 0.72f, false, tl, d, style = Stroke((2f + 9f * v) * u * (1f - ring * 0.2f), cap = StrokeCap.Round)) } }
            drawCircle(Brush.radialGradient(listOf(Color.Transparent, pal.at(0.5f, s.bass).copy(alpha = 0.25f * s.bass), Color.Transparent), c, half), half, c) }
        "turbine" -> { val k = 12; val turn = ph * (0.5f + 1.5f * s.bass) // curved blades round a hub; each as long as its band
            for (j in 0 until k) { val v = part(j, k); val a = j * tau / k + turn; val len = half * (0.3f + 0.68f * v); val col = pal.at(j / (k - 1f), v)
                val root = Offset(c.x + cos(a) * half * 0.16f, c.y + sin(a) * half * 0.16f); val tip = Offset(c.x + cos(a + 0.5f) * len, c.y + sin(a + 0.5f) * len)
                val b = Path(); b.moveTo(root.x, root.y); b.quadraticTo(c.x + cos(a - 0.1f) * len * 0.7f, c.y + sin(a - 0.1f) * len * 0.7f, tip.x, tip.y)
                b.quadraticTo(c.x + cos(a + 0.42f) * len * 0.55f, c.y + sin(a + 0.42f) * len * 0.55f, root.x, root.y); b.close()
                drawPath(b, col.copy(alpha = 0.35f + 0.6f * v)) }
            drawCircle(fg.copy(alpha = 0.8f), half * 0.16f, c, style = Stroke(2f * u)); drawCircle(pal.at(0f, s.bass).copy(alpha = 0.6f), half * 0.08f, c) }
        "dahlia" -> { // four rows of petals, the outer rows bigger; every petal opens with its band
            for (ring in 3 downTo 0) { val petals = 8 + ring * 4; val r0 = half * (0.12f + ring * 0.16f)
                for (j in 0 until petals) { val v = lv[(j * n / petals + ring * 4) % n]; val a = j * tau / petals + ring * 0.2f + ph * 0.05f * (if (ring % 2 == 0) 1 else -1); val len = half * (0.2f + 0.14f * ring * 0.5f) * (0.6f + 0.6f * v); val wd = tau / petals * 0.5f
                    val tip = Offset(c.x + cos(a) * (r0 + len), c.y + sin(a) * (r0 + len)); val rm = r0 + len * 0.5f
                    val p = Path(); p.moveTo(c.x + cos(a) * r0, c.y + sin(a) * r0); p.quadraticTo(c.x + cos(a - wd) * rm, c.y + sin(a - wd) * rm, tip.x, tip.y); p.quadraticTo(c.x + cos(a + wd) * rm, c.y + sin(a + wd) * rm, c.x + cos(a) * r0, c.y + sin(a) * r0); p.close()
                    drawPath(p, pal.at(ring / 3f, v).copy(alpha = 0.3f + 0.6f * v)); drawPath(p, Color.Black.copy(alpha = 0.25f), style = Stroke(0.8f * u)) } }
            drawCircle(pal.at(1f, s.bass).copy(alpha = 0.7f), half * 0.11f * (1f + 0.25f * s.bass), c) }
        "nautilus" -> { val chambers = 26 // a shell: chambers along a growing spiral, each lit by its band, the newest largest
            for (j in 0 until chambers) { val f = j / (chambers - 1f); val a = f * tau * 2.25f + ph * 0.12f; val rr = half * 0.1f * 9f.pow(f)
                val v = lv[j * n / chambers]; val p = Offset(c.x + cos(a) * rr * 0.92f, c.y + sin(a) * rr * 0.92f); val sz = rr * 0.3f * (0.75f + 0.5f * v)
                drawCircle(pal.at(f, v).copy(alpha = 0.2f + 0.7f * v), sz, p); drawCircle(pal.at(f, 1f).copy(alpha = 0.7f), sz, p, style = Stroke(1f * u))
                if (j > 0) { val f0 = (j - 1) / (chambers - 1f); val a0 = f0 * tau * 2.25f + ph * 0.12f; val r0 = half * 0.1f * 9f.pow(f0)
                    drawLine(fg.copy(alpha = 0.35f), Offset(c.x + cos(a0) * r0, c.y + sin(a0) * r0), Offset(c.x + cos(a) * rr, c.y + sin(a) * rr), 1.2f * u) } } }
        "zodiac" -> { val k = 12; val r = half * 0.7f // twelve stars round a ring, moved out by the sound and joined up; lines across on the bass
            val pts = List(k) { j -> val v = part(j, k); val a = j * tau / k - tau / 4f + ph * 0.06f; Offset(c.x + cos(a) * r * (0.72f + 0.38f * v), c.y + sin(a) * r * (0.72f + 0.38f * v)) }
            drawCircle(fg.copy(alpha = 0.2f), r * 0.7f, c, style = Stroke(1f * u)); drawCircle(fg.copy(alpha = 0.14f), r * 1.12f, c, style = Stroke(1f * u))
            for (j in 0 until k) { val v = part(j, k); val col = pal.at(j / (k - 1f), v)
                drawLine(col.copy(alpha = 0.5f), pts[j], pts[(j + 1) % k], 1.2f * u)
                drawLine(col.copy(alpha = 0.3f * s.bass), pts[j], pts[(j + 5) % k], 1f * u)
                drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.5f * v), Color.Transparent), pts[j], half * 0.14f), half * 0.14f, pts[j])
                drawCircle(lerpTo(col, Color.White, 0.5f), (2f + 4f * v) * u, pts[j]) } }
        "speakercone" -> { val r = half * 0.9f; val push = s.bass // one big cone seen from the front: rings that jump with the bass, the rim lit round by the spectrum
            val k = 48; val seg = 360f / k
            for (j in 0 until k) { val v = lv[(if (j < k / 2) j else k - 1 - j) * 2 * n / k % n]
                drawArc(pal.at(j / (k - 1f), v).copy(alpha = 0.15f + 0.8f * v), j * seg - 90f, seg * 0.7f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke((3f + 8f * v) * u)) }
            for (ring in 0 until 5) { val rr = r * (0.82f - ring * 0.14f) * (1f + 0.05f * push * (ring + 1))
                drawCircle(pal.at(ring / 4f, push).copy(alpha = 0.18f + 0.1f * ring + 0.3f * push), rr, c, style = Stroke((1.5f + ring * 0.5f) * u)) }
            drawCircle(Brush.radialGradient(listOf(lerpTo(pal.at(0f, push), Color.White, 0.4f).copy(alpha = 0.85f), pal.at(0f, push).copy(alpha = 0.4f)), c, r * 0.24f), r * (0.2f + 0.06f * push), c) }
    }
}

private fun DrawScope.drawVis3Part4(style: String, s: VisState, pal: VisPalette, fg: Color, backdrop: Boolean) {
    val lv = s.levels; val n = lv.size
    val w = size.width; val h = size.height; val u = density
    val c = Offset(w / 2, h / 2); val half = min(w, h) / 2
    val tau = 2f * PI.toFloat(); val ph = s.phase
    /** The level at f along the spectrum (0..1), smooth between bands. */
    fun at(f: Float): Float { val x = f.coerceIn(0f, 1f) * (n - 1); val i = x.toInt().coerceIn(0, n - 1); val j = min(i + 1, n - 1); return lv[i] + (lv[j] - lv[i]) * (x - i) }
    when (style) {
        "ringedplanet" -> { val r = half * 0.34f; val k = 60 // a planet, and round it a tilted ring made of the spectrum
            // the far half of the ring, the planet, then the near half over it
            for (pass in 0..1) {
                for (j in 0 until k) { val a = j * tau / k + ph * 0.1f; val near = sin(a) > 0f; if (near != (pass == 1)) continue
                    val v = lv[(if (j < k / 2) j else k - 1 - j) * 2 * n / k % n]; val col = pal.at(j / (k - 1f), v)
                    val rin = half * 0.5f; val rout = half * (0.6f + 0.38f * v)
                    val a1 = Offset(c.x + cos(a) * rin, c.y + sin(a) * rin * 0.32f); val b1 = Offset(c.x + cos(a) * rout, c.y + sin(a) * rout * 0.32f)
                    drawLine(col.copy(alpha = (if (near) 0.5f else 0.25f) + 0.45f * v), a1, b1, max(1.5f * u, half * 0.035f), cap = StrokeCap.Round) }
                if (pass == 0) { drawCircle(Brush.radialGradient(listOf(lerpTo(pal.at(0.2f, 0.8f), Color.White, 0.3f), pal.at(0.8f, 0.4f).copy(alpha = 0.9f)), Offset(c.x - r * 0.35f, c.y - r * 0.35f), r * 1.6f), r * (1f + 0.06f * s.bass), c)
                    for (b in -1..1) drawLine(Color.Black.copy(alpha = 0.14f), Offset(c.x - r * cos(b * 0.5f), c.y + b * r * 0.42f), Offset(c.x + r * cos(b * 0.5f), c.y + b * r * 0.42f), r * 0.1f) } } }
    }
}
