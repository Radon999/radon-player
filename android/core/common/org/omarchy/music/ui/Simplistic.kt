package org.omarchy.music.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.Remote
import org.omarchy.music.SimplisticRules

/** (9.1) Simplistic mode (Settings › Personalization): one plain look for the whole app. The playing song's cover, blurred,
 *  in its own colours, is behind every screen, and everything sits over it on see-through panes with white writing. No
 *  effects, scenes or visualizers behind the screens. The theme (how things are drawn) and the layout stay your choice.
 *  Nothing of yours is overwritten: your look, effects, scenes and visualizers are only not used while it is on, and are
 *  back as they were the moment it is turned off. */
object Simplistic {
    const val PREF = SimplisticRules.PREF
    val on: Boolean get() = Prefs.on(PREF)
    /** The PC's window can be see-through here (Windows and macOS); turning it on or off opens the window anew. */
    var canSeeThrough = false
    /** The window about to be opened anew is on the same screen as this one. */
    private fun samePlace() { if (canSeeThrough) Ui.kept = Ui.current }
    fun set(v: Boolean) { if (seeThrough) samePlace(); Prefs.set(PREF, v); Music.applyLook(); MyPresets.applied++ }

    /** The PC (Windows and macOS): the window see-through too, so the desktop shows faintly behind the app. */
    val seeThrough: Boolean get() = Prefs.on(SimplisticRules.SEE, true)
    fun setSeeThrough(v: Boolean) { if (on) samePlace(); Prefs.set(SimplisticRules.SEE, v) }
    val seeAmount: Float get() = Prefs.num(SimplisticRules.SEE_AMOUNT, SimplisticRules.SEE_FIRST).coerceIn(SimplisticRules.SEE_LEAST, SimplisticRules.SEE_MOST)
    fun setSeeAmount(v: Float) = Prefs.setNum(SimplisticRules.SEE_AMOUNT, v)

    // ---- the background ----

    /** The one shown now, and the one before it, which it fades in over. */
    internal var now by mutableStateOf<ImageBitmap?>(null)
        private set
    internal var before by mutableStateOf<ImageBitmap?>(null)
        private set
    internal val fade = Animatable(1f)
    private var madeFor: String? = null

    /** The background made from a cover (null: none, a quiet grey), to be drawn at any size. */
    fun backdropOf(art: ImageBitmap?): ImageBitmap = runCatching {
        val (px, w, h) = art?.let { pixelsOf(it) } ?: Triple(IntArray(0), 0, 0)
        picture(SimplisticRules.backdrop(px, w, h))
    }.getOrElse { picture(SimplisticRules.backdrop(IntArray(0), 0, 0)) }

    private fun picture(colours: IntArray): ImageBitmap {
        val n = SimplisticRules.SIDE
        val img = ImageBitmap(n, n); val canvas = androidx.compose.ui.graphics.Canvas(img)
        val paint = Paint().apply { isAntiAlias = false }
        for (i in colours.indices) { paint.color = Color(colours[i]); val x = (i % n).toFloat(); val y = (i / n).toFloat(); canvas.drawRect(Rect(x, y, x + 1f, y + 1f), paint) }
        return img
    }

    /** The playing song's: made once a song, off the screen's thread. */
    internal suspend fun load(key: String, model: Any?) {
        if (key == madeFor && now != null) return
        val made = withContext(Dispatchers.Default) { backdropOf(runCatching { loadImage(model, 96) }.getOrNull()) }
        madeFor = key
        before = now; now = made
        if (before != null) { fade.snapTo(0f); fade.animateTo(1f, tween(700)) }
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
 *  menu's). picture: it is part of a picture (a Wrapped slide, a preview), so never see-through. In a see-through window it takes the place of what is under it, so pages over pages stay clear to read. */
@Composable
fun SimplisticBackdrop(modifier: Modifier = Modifier.fillMaxSize(), deeper: Float = 0f, picture: Boolean = false) {
    val t = if (Remote.active) Remote.status.track else Music.current()
    val key = t?.let { "${it.id}|${it.album}|${Music.savedVersion}|${Remote.active}" } ?: "none"
    LaunchedEffect(key) { Simplistic.load(key, t?.let { if (Remote.active) Remote.artModel(it) else artModel(it, 96) }) }
    val solid = if (picture) 1f else LocalSolid.current
    val above = if (picture) 0f else LocalGlassTop.current; val below = if (picture) 0f else LocalGlassBelow.current
    Canvas(modifier.clipToBounds()) {
        if (solid < 1f) drawRect(Color.Black, blendMode = BlendMode.Clear)
        val img = Simplistic.now
        if (img == null) drawRect(C.darker.copy(alpha = solid))
        else {
            val f = Simplistic.fade.value
            if (f < 1f) Simplistic.before?.let { fillWith(it, solid, above, below) }
            fillWith(img, solid * f, above, below)
        }
        if (deeper > 0f) drawRect(Color.Black.copy(alpha = deeper))
    }
}

/** A lyrics card's or clip's background and frosted panel in the Simplistic look (sizes in the picture's pixels). */
internal fun Painter.simplisticBack(art: ImageBitmap?) = draw { fillWith(Simplistic.backdropOf(art)) }
internal fun Painter.frosted(x: Float, y: Float, w: Float, h: Float, corners: Float) = draw {
    val r = androidx.compose.ui.geometry.CornerRadius(corners)
    drawRoundRect(Color.White.copy(alpha = 0.13f), Offset(x, y), Size(w, h), r)
    drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.10f)), y, y + h),
        Offset(x + 1f, y + 1f), Size(w - 2f, h - 2f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f))
}
