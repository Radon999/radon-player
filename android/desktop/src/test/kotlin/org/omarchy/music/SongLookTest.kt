package org.omarchy.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.LocalSolid
import org.omarchy.music.ui.SimplisticBackdrop
import org.omarchy.music.ui.SongCover
import org.omarchy.music.ui.SongLook

/** (9.1.1, the owner's) Switching songs in Simplistic mode: every picture drawn is one song's or the other's, as it will
 *  stay: the window never more or less see-through than the slider says, the cover never blank, both at the same moment. */
class SongLookTest {
    @Test fun aSwitchIsOneStep() {
        Harness.ctx
        val dir = kotlin.io.path.createTempDirectory("songlook").toFile()
        val songs = listOf(0xC02020, 0x2040C0, 0x20A040, 0xC0A020, 0xA020A0, 0x20A0A0).mapIndexed { i, rgb ->
            val img = BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB)
            img.createGraphics().also { it.color = java.awt.Color(rgb); it.fillRect(0, 0, 300, 300); it.dispose() }
            val f = java.io.File(dir, "$i.png"); javax.imageio.ImageIO.write(img, "png", f)
            Track("test-look-$i", "ytm", "Look $i", "Painter $i", album = "Look $i", thumb = f.path)
        }
        val was = Music.queue to Music.index
        Harness.ui { Music.queue = songs; Music.index = 0 }
        val scene = Harness.ui { ImageComposeScene(120, 120) {
            SongLook.ReadAhead()
            CompositionLocalProvider(LocalSolid provides 0.6f) {
                Box(Modifier.fillMaxSize()) {
                    // (two of them, as the see-through window's title bar and the app under it)
                    SimplisticBackdrop(); Box(Modifier.size(10.dp)) { SimplisticBackdrop() }
                    Box(Modifier.size(40.dp)) { SongCover(Music.current(), Modifier.fillMaxSize()) }
                }
            }
        } }
        var at = 0L
        fun shot(): Pair<Int, Int> { val p = Harness.ui { at += 16_000_000; scene.render(at).toComposeImageBitmap().toAwtImage().let { it.getRGB(20, 20) to it.getRGB(100, 100) } }; Thread.sleep(8); return p }
        fun near(a: Int, b: Int) = listOf(24, 16, 8, 0).all { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) <= 4 }
        try {
            fun settled(cover: Int): Pair<Int, Int> { var p = shot(); val end = System.currentTimeMillis() + 5000
                while (!near(p.first, cover or (0xFF shl 24)) && System.currentTimeMillis() < end) p = shot(); assertTrue("cover ${Integer.toHexString(p.first)}", near(p.first, cover or (0xFF shl 24))); return p }
            var old = settled(0xC02020)
            repeat(40) { shot() }   // (the next ones read meanwhile)
            for ((i, rgb) in listOf(1 to 0x2040C0, 2 to 0x20A040, 5 to 0x20A0A0)) {   // the next, the next, and one not read ahead
                Harness.ui { Music.index = i }
                val seen = (1..60).map { shot() }; val new = seen.last()
                assertTrue("the new cover", near(new.first, rgb or (0xFF shl 24))); assertEquals("as solid as the slider says", 153.0, (new.second ushr 24).toDouble(), 3.0)
                seen.forEachIndexed { n, p -> assertTrue("picture $n after switching to $i: ${Integer.toHexString(p.first)} ${Integer.toHexString(p.second)}",
                    (near(p.first, old.first) && near(p.second, old.second)) || (near(p.first, new.first) && near(p.second, new.second))) }
                if (i < 3) assertTrue("read ahead, so there at once", near(seen[2].first, new.first))
                old = new; repeat(10) { shot() }
            }
        } finally { Harness.ui { scene.close(); Music.queue = was.first; Music.index = was.second } }
    }
}
