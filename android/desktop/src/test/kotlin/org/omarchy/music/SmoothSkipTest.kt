package org.omarchy.music

import androidx.compose.ui.ImageComposeScene
import java.awt.image.BufferedImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.SongLook

/** (9.2.2, the owner's: "completely smooth when switching songs, even if you skip really fast") The covers of the songs around the one
 *  playing are ready, stay ready when a song starts or something is saved, and are read again only when they've changed. */
class SmoothSkipTest {
    private fun waitFor(what: String, ok: () -> Boolean) { val end = System.currentTimeMillis() + 8000; while (!ok()) { assertTrue(what, System.currentTimeMillis() < end); Thread.sleep(15) } }

    @Test fun theNextSongsCoversStayReady() {
        Harness.ctx
        val dir = kotlin.io.path.createTempDirectory("smoothskip").toFile()
        val songs = (0 until 9).map { i ->
            val img = BufferedImage(900, 900, BufferedImage.TYPE_INT_RGB)
            img.createGraphics().also { it.color = java.awt.Color(40 + i * 20, 90, 200 - i * 20); it.fillRect(0, 0, 900, 900); it.dispose() }
            val f = File(dir, "$i.png"); javax.imageio.ImageIO.write(img, "png", f)
            Track("test-skip-$i", "ytm", "Skip $i", "Painter $i", album = "Skip $i", thumb = f.path)
        }
        val was = Music.queue to Music.index
        Harness.ui { Music.queue = songs; Music.index = 2 }
        val scene = Harness.ui { ImageComposeScene(40, 40) { SongLook.ReadAhead() } }
        var at = 0L
        fun turn() = Harness.ui { at += 16_000_000; scene.render(at) }
        try {
            waitFor("two back to five on are ready") { turn(); Harness.ui { (0..7).all { SongLook.ready(songs[it]) } } }
            Harness.ui { Music.savedVersion++ }; turn()
            assertTrue("still ready after something was saved", Harness.ui { (0..7).all { SongLook.ready(songs[it]) } })
            for (i in 3..6) { Harness.ui { Music.index = i }; assertTrue("song $i's cover there the moment it's skipped to", Harness.ui { SongLook.ready(songs[i]) }); turn() }
            // …and one whose picture changes is another cover
            val f = File(songs[6].thumb); f.setLastModified(f.lastModified() + 60_000)
            assertFalse("a changed picture isn't shown as it was", Harness.ui { SongLook.ready(songs[6]) })
        } finally { Harness.ui { scene.close(); Music.queue = was.first; Music.index = was.second } }
    }

    @Test fun aFilesCoverHasANewEditionOnceTheFileIsWritten() {
        Harness.ctx
        val f = File.createTempFile("edition", ".flac").path
        val was = CoverStamp.of(f); CoverStamp.changed(f)
        assertEquals(was + 1, CoverStamp.of(f))
    }
}
