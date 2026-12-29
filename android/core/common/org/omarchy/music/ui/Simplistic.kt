package org.omarchy.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.Remote
import org.omarchy.music.SimplisticRules

/** (9.1) Simplistic mode (Settings › Personalization): one plain look for the whole app. The playing song's cover, blurred,
 *  in its own colours, is behind every screen, and everything sits over it on see-through panes with white writing. No
 *  effects, scenes or visualizers behind the screens. The theme (how things are drawn) and the layout stay your choice.
 *  Nothing of yours is overwritten: your look, effects, scenes and visualizers are only not used while it is on, and are
 *  back as they were the moment it is turned off.
 *  (9.1.12, the owner's) The same is a look too ([Looks.SIMPLISTIC]), outside the mode: there your effects, visualizers and
 *  vibrancy are over it, as over any look. */
object Simplistic {
    const val PREF = SimplisticRules.PREF
    val on: Boolean get() = Prefs.on(PREF)
    /** The PC's window can be see-through here (Windows and macOS); turning it on or off opens the window anew. */
    var canSeeThrough = false
    /** The window about to be opened anew is on the same screen as this one. */
    private fun samePlace() { if (canSeeThrough) Ui.kept = Ui.current }
    /** The Simple look is the one picked (it shows while the mode is off). */
    val look: Boolean get() = Music.look == Looks.SIMPLISTIC
    /** The blurred cover is behind the screens: by the mode, or by the look. */
    val shown: Boolean get() = on || look
    /** The main window is see-through now. */
    val glassy: Boolean get() = canSeeThrough && shown && seeThrough
    /** Something changed that the window may have to be opened anew for: if so, on the same screen. */
    fun reopening(change: () -> Unit) { val was = glassy; change(); if (glassy != was) samePlace() }
    fun set(v: Boolean) { reopening { Prefs.set(PREF, v) }; Music.applyLook(); MyPresets.applied++ }
    /** The look put on, with a see-through window or a solid one (asked on the PC as you pick it). */
    fun choose(see: Boolean) { setSees(false, see); Music.chooseLook(Looks.SIMPLISTIC) }

    /** The PC (Windows and macOS): the window see-through too, so the desktop shows faintly behind the app. */
    val seeThrough: Boolean get() = sees(on)
    /** The mode's own switch for it (true), or the look's. */
    fun sees(mode: Boolean): Boolean = Prefs.on(if (mode) SimplisticRules.SEE else SimplisticRules.SEE_LOOK, true)
    fun setSees(mode: Boolean, v: Boolean) = reopening { Prefs.set(if (mode) SimplisticRules.SEE else SimplisticRules.SEE_LOOK, v) }
    val seeAmount: Float get() = Prefs.num(SimplisticRules.SEE_AMOUNT, SimplisticRules.SEE_FIRST).coerceIn(SimplisticRules.SEE_LEAST, SimplisticRules.SEE_MOST)
    fun setSeeAmount(v: Float) = Prefs.setNum(SimplisticRules.SEE_AMOUNT, v)

    // ---- the background ----

    /** The background made from a cover (null: none, a quiet grey), to be drawn at any size. */
    fun backdropOf(art: ImageBitmap?): ImageBitmap = runCatching {
        val (px, w, h) = art?.let { pixelsOf(it) } ?: Triple(IntArray(0), 0, 0)
        picture(SimplisticRules.backdrop(px, w, h))
    }.getOrElse { picture(SimplisticRules.backdrop(IntArray(0), 0, 0)) }

    /** The background with its colours as strong as Vibrancy says (the look only: the mode takes no vibrancy). */
    fun vivid(img: ImageBitmap, amount: Float): ImageBitmap = runCatching {
        val (px, _, _) = pixelsOf(img)
        picture(IntArray(px.size) { org.omarchy.music.VibrancyRules.boost(px[it], amount) })
    }.getOrDefault(img)

    private fun picture(colours: IntArray): ImageBitmap {
        val n = SimplisticRules.SIDE
        val img = ImageBitmap(n, n); val canvas = androidx.compose.ui.graphics.Canvas(img)
        val paint = Paint().apply { isAntiAlias = false }
        for (i in colours.indices) { paint.color = Color(colours[i]); val x = (i % n).toFloat(); val y = (i / n).toFloat(); canvas.drawRect(Rect(x, y, x + 1f, y + 1f), paint) }
        return img
    }
}

/** How solid the window's own background is: 1 everywhere, less in the PC's main window while it is see-through. */
val LocalSolid = compositionLocalOf { 1f }
/** The PC's own title bar above the app in that window (pixels): the background goes on from it without a seam. */
val LocalGlassTop = compositionLocalOf { 0f }
/** The same for that title bar: how much of the window is below it. */
val LocalGlassBelow = compositionLocalOf { 0f }

/** A square picture filling the area, its middle kept. above and below: that much of the area is over
 *  and under this one, drawn elsewhere. */
fun DrawScope.fillWith(img: ImageBitmap, alpha: Float = 1f, above: Float = 0f, below: Float = 0f) {
    val w = size.width; val h = size.height + above + below
    if (w <= 0f || h <= 0f) return
    val sw: Int; val sh: Int
    if (w > h) { sw = img.width; sh = (img.height * h / w).toInt().coerceIn(1, img.height) } else { sh = img.height; sw = (img.width * w / h).toInt().coerceIn(1, img.width) }
    drawImage(img, IntOffset((img.width - sw) / 2, (img.height - sh) / 2), IntSize(sw, sh), IntOffset(0, -above.toInt()),
        IntSize(kotlin.math.ceil(w).toInt(), kotlin.math.ceil(h).toInt()), alpha = alpha, filterQuality = FilterQuality.High)
}

/** Simplistic mode's background: the playing song's cover, blurred, in its own colours. deeper: that much darker (the ☰
 *  menu's). picture: it is part of a picture (a Wrapped slide, a preview), so never see-through; vivid: with Vibrancy. In a see-through window it takes the place of what is under it, so pages over pages stay clear to read. */
@Composable
fun SimplisticBackdrop(modifier: Modifier = Modifier.fillMaxSize(), deeper: Float = 0f, picture: Boolean = false, vivid: Boolean = !picture) {
    val t = if (Remote.active) Remote.status.track else Music.current()
    val plain = SongLook.of(t)?.back
    val strong = if (!vivid || Simplistic.on) 0f else Vibrancy.amount
    val img = remember(plain, strong) { if (plain == null || strong <= 0f) plain else Simplistic.vivid(plain, strong) }   // (always the whole of it at the slider's level: no fade, see SongLook)
    val solid = if (picture) 1f else LocalSolid.current
    val above = if (picture) 0f else LocalGlassTop.current; val below = if (picture) 0f else LocalGlassBelow.current
    Canvas(modifier.clipToBounds()) {
        if (solid < 1f) drawRect(Color.Black, blendMode = BlendMode.Clear)
        if (img == null) drawRect(C.darker.copy(alpha = solid)) else fillWith(img, solid, above, below)
        if (deeper > 0f) drawRect(Color.Black.copy(alpha = deeper))
    }
}

/** A lyrics card's or clip's background and frosted panel in the Simplistic style (sizes in the picture's pixels).
 *  strong: Vibrancy, on Your look with the Simple look (as the app's own background has it). */
internal fun Painter.simplisticBack(art: ImageBitmap?, strong: Float = 0f) = draw { fillWith(Simplistic.backdropOf(art).let { if (strong > 0f) Simplistic.vivid(it, strong) else it }) }
internal fun Painter.frosted(x: Float, y: Float, w: Float, h: Float, corners: Float) = draw {
    val r = androidx.compose.ui.geometry.CornerRadius(corners)
    drawRoundRect(Color.White.copy(alpha = 0.13f), Offset(x, y), Size(w, h), r)
    drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.10f)), y, y + h),
        Offset(x + 1f, y + 1f), Size(w - 2f, h - 2f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f))
}
