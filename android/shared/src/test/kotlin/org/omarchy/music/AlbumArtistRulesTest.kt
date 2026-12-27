package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumArtistRulesTest {
    @Test fun aSongIsItsOwnArtistsBeforeItsAlbumArtists() {
        assertTrue(AlbumArtistRules.someoneElses("Atoms for Peace", "Thom Yorke"))
        assertFalse(AlbumArtistRules.someoneElses("Forrest", "Forrest Frank"))
        assertFalse(AlbumArtistRules.someoneElses("Thom Yorke, Flea", "Thom Yorke"))
        assertFalse("no artist in its tags: the album's", AlbumArtistRules.someoneElses("Unknown artist", "Thom Yorke"))
    }

    @Test fun theAlbumArtistGoesWithTheArtistItSaid() {
        assertEquals("Atoms for Peace", AlbumArtistRules.follow("Thom Yorke", "Thom Yorke", "Atoms for Peace"))
        assertEquals("the first of several", "Atoms for Peace", AlbumArtistRules.follow("Thom Yorke, Flea", "Thom Yorke", "Atoms for Peace, Flea"))
        assertNull("still on it", AlbumArtistRules.follow("Thom Yorke", "Thom Yorke", "Thom Yorke, Flea"))
        assertNull("a compilation's stays", AlbumArtistRules.follow("Thom Yorke", "Various Artists", "Atoms for Peace"))
        assertNull("none to begin with", AlbumArtistRules.follow("Thom Yorke", "", "Atoms for Peace"))
        assertNull("the artist cleared", AlbumArtistRules.follow("Thom Yorke", "Thom Yorke", ""))
    }
}
