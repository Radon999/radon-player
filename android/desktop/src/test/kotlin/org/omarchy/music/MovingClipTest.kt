package org.omarchy.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.toPixelMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.movingCard

/** A clip whose card's effects move: its pictures are the card with the effects drawn anew at each moment. */
class MovingClipTest {
    private fun blank() = ImageBitmap(1080, 1350, ImageBitmapConfig.Argb8888)
    private fun bits(b: ImageBitmap) = b.toPixelMap().let { m -> IntArray(m.width * m.height) { i -> m[i % m.width, i / m.width].hashCode() } }

    @Test fun snowFallsFromOnePictureToTheNext() {
        val f = movingCard(null, 10.0) { l -> l.set(setOf("snow"), Color.White, Color.White, Color.Black); blank() }
        assertNotNull("snow moves: the clip's pictures are drawn one by one", f)
        assertEquals("the video's size", ClipRules.WIDTH, f!!.w); assertEquals(900, f.h); assertEquals(ClipRules.MOVING_FPS, f.fps)
        val first = bits(f.frame(0)); val later = bits(f.frame(24))
        assertTrue("something is drawn", first.any { it != first[0] })
        assertTrue("a second on, the flakes are somewhere else", !first.contentEquals(later))
        assertTrue("the same moment is the same picture", first.contentEquals(bits(f.frame(0))))
    }

    @Test fun aCardWithNothingThatMovesStandsStill() {
        assertNull(movingCard(null, 10.0) { l -> l.set(emptySet(), Color.White, Color.White, Color.Black); blank() })
    }

    @Test fun aVeryLongClipStandsStill() {
        assertNull(movingCard(null, ClipRules.MOVING_MAX + 1) { l -> l.set(setOf("snow"), Color.White, Color.White, Color.Black); blank() })
    }
}
