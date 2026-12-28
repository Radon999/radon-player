package org.omarchy.music

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.AppIcon
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** (9.1.8, the owner's) The PC's icon: the phone's, the same on the tray, the windows and the desktop, whatever the theme. */
class AppIconTest {
    private fun drawn(px: Int): ImageBitmap = ImageBitmap(px, px).also { b ->
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(b), Size(px.toFloat(), px.toFloat())) { with(AppIcon) { draw(size) } }
    }

    @Test fun everySizeIsTheSamePurpleTileWithAWhiteNote() {
        for (px in AppIcon.SIZES + listOf(18, 28, 36, 300)) {
            val m = drawn(px).toPixelMap()
            fun at(x: Double, y: Double) = m[(x * px).toInt(), (y * px).toInt()]
            assertEquals("$px: a corner is see-through", 0f, m[0, 0].alpha, 0.05f)
            val top = at(0.25, 0.2); assertTrue("$px: violet at the top: $top", top.alpha > 0.95f && top.blue > 0.85f && top.blue > top.green + 0.2f)
            val low = at(0.85, 0.75); assertTrue("$px: bluer at the bottom: $low", low.blue > 0.8f && low.red < 0.45f)
            var white = 0; for (y in 0 until px) for (x in 0 until px) m[x, y].let { if (it.red > 0.93f && it.green > 0.93f && it.alpha > 0.95f) white++ }
            val part = white.toDouble() / (px * px); assertTrue("$px: the note is there, on a tile (not a white circle): $part", part in 0.02..0.25)
        }
        // on the taskbar and in the tray, as Windows asks for them
        File("build").mkdirs()
        File("build/shown-app-icon.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(drawn(256).asSkiaBitmap()).encodeToData()!!.bytes)
    }

    @Test fun theInstallersIconHoldsTheSamePictures() {
        val b = ByteBuffer.wrap(File("icons/radon-player.ico").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1, b.getShort(2).toInt())
        assertEquals(AppIcon.SIZES, (0 until b.getShort(4)).map { (b.get(6 + it * 16).toInt() and 255).let { w -> if (w == 0) 256 else w } }.sorted())
        assertTrue(File("icons/radon-player.png").length() > 1000)
    }
}
