package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundAlikeTest {
    @Test fun namesHeardTheWayTheySound() {
        assertTrue(SoundAlike.close("hooks", "Hoax"))
        assertTrue(SoundAlike.close("radio head", "Radiohead"))
        assertTrue(SoundAlike.close("hippo campus", "Hippo Campus"))
        assertTrue(SoundAlike.close("seperator", "Separator"))
        assertTrue(SoundAlike.close("maroon five", "Maroon 5"))
        assertFalse(SoundAlike.close("hoax", "Radiohead"))
        assertFalse(SoundAlike.close("drew", "Creep"))
    }

    @Test fun theBestOfSeveral() {
        val artists = listOf("Radiohead", "Hoax", "Hippo Campus", "Hozier")
        assertEquals(1, SoundAlike.best("hooks", artists))
        assertEquals(0, SoundAlike.best("radio head", artists))
        assertNull(SoundAlike.best("taylor swift", artists))
    }
}
