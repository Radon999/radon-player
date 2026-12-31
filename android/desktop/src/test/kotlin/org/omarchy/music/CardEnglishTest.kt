package org.omarchy.music

import androidx.compose.ui.graphics.toAwtImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.omarchy.music.ui.LyricsCards
import org.omarchy.music.ui.lyricsCard

/** (8.4.52) A lyrics card with each line's English under it, smaller: drawn for real (made-up lines), in the look's
 *  card and in a card style, and kept as pictures for the checks to show (build/card-english-*.png). */
class CardEnglishTest {
    @Test fun theEnglishGoesUnderEachLine() {
        Harness.ctx
        val song = Track("test-card", "ytm", "A made-up song", "Nobody")
        val lines = listOf("Asa no hikari ga mado ni sasu", "Never give up!", "Sora wa mada aoi")
        val under = listOf("The morning light shines through the window", null, "The sky is still blue")
        val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        Harness.ui {
            for ((name, style) in listOf("look" to null, "style" to LyricsCards.of(LyricsCards.picked()))) {
                val plain = lyricsCard(lines, song, style, style == null, under = null)
                val withEnglish = lyricsCard(lines, song, style, style == null, under = under)
                assertEquals(1080, withEnglish.width); assertEquals(1920, withEnglish.height)
                val a = plain.toAwtImage(); val b = withEnglish.toAwtImage()
                var differ = 0
                for (y in 0 until 1920 step 8) for (x in 0 until 1080 step 8) if (a.getRGB(x, y) != b.getRGB(x, y)) differ++
                assertNotEquals("the English changes the card ($name)", 0, differ)
                javax.imageio.ImageIO.write(b, "png", File(out, "card-english-$name.png"))
            }
        }
    }
}
