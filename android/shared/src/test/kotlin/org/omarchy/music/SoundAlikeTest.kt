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

    @Test fun aSongOfTheTitleSaidByTheArtistItSoundsLike() {
        // (the owner's: "play 5 by Hopes") the artists who have a song called 5
        assertEquals(0, SoundAlike.bestLoose("hopes", listOf("Hoax", "Maroon 5", "Kanye West")))
        assertEquals(0, SoundAlike.bestLoose("oaks", listOf("Hoax", "Taylor Swift")))
        assertEquals(0, SoundAlike.bestLoose("hokes", listOf("Hoax")))
        assertNull(SoundAlike.bestLoose("taylor swift", listOf("Hoax", "Radiohead")))
    }
}
