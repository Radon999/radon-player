package org.omarchy.music.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** Still effects drawn once into a picture ([org.omarchy.music.FxStillRules]). Marked as never changing once drawn,
 *  so the graphics card keeps it and it isn't copied again each frame. */
internal fun fxPicture(w: Int, h: Int, density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
    val bmp = ImageBitmap(w, h)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bmp), Size(w.toFloat(), h.toFloat()), draw)
    bmp.asSkiaBitmap().setImmutable()
    return bmp
}
