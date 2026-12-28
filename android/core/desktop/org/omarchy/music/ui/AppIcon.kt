package org.omarchy.music.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** (9.1.8, the owner's) The app's icon on the PC (the tray's, the windows', the taskbar's): the phone app's, always the
 *  same, whatever the theme or preset. Its pictures (resources/app-icon) and the installers' (desktop/icons) are made from
 *  the phone's own drawing by desktop/icons/make-icon.js. */
object AppIcon : Painter() {
    val SIZES = listOf(16, 20, 24, 32, 40, 48, 64, 128, 256)
    private val pictures = java.util.concurrent.ConcurrentHashMap<Int, ImageBitmap>()

    /** The picture made for that many pixels, or the next larger one. */
    fun picture(px: Int): ImageBitmap = (SIZES.firstOrNull { it >= px } ?: SIZES.last()).let { s -> pictures.getOrPut(s) {
        org.jetbrains.skia.Image.makeFromEncoded(AppIcon::class.java.getResourceAsStream("/app-icon/$s.png")!!.use { it.readBytes() }).toComposeImageBitmap()
    } }

    override val intrinsicSize = Size(64f, 64f)
    override fun DrawScope.onDraw() {
        val side = size.minDimension.roundToInt().coerceAtLeast(1)
        drawImage(picture(side), dstSize = IntSize(side, side), filterQuality = FilterQuality.High)
    }
}
