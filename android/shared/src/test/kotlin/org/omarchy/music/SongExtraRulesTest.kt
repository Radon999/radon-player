package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class SongExtraRulesTest {
    private val R = SongExtraRules

    @Test fun aTracksNumberIsReadHoweverItIsWritten() {
        assertEquals(3, R.number("3")); assertEquals(3, R.number("03/12")); assertEquals(3, R.number(" 3 "))
        assertEquals(0, R.number("")); assertEquals(0, R.number(null)); assertEquals(0, R.number("A1"))
    }

    @Test fun androidsOneNumberIsTrackAndDisc() {
        assertEquals(7 to 0, R.fromAndroid(7))
        assertEquals(7 to 2, R.fromAndroid(2007))
        assertEquals(0 to 0, R.fromAndroid(0))
    }

    @Test fun aCompilationIsOneAlbumUnderItsAlbumArtist() {
        assertEquals("Various Artists", R.albumOwner("Various Artists", "Dua Lipa"))
        assertEquals("Various Artists", R.albumOwner(" Various Artists ", "The Weeknd, Daft Punk"))
        assertEquals("The Weeknd", R.albumOwner("", "The Weeknd, Daft Punk"))
        assertEquals("The Weeknd", R.albumOwner(null, "The Weeknd"))
    }

    @Test fun aSongWithAGuestStaysOnItsAlbum() {
        val album = listOf("Band" to 9, "Band feat. Guest" to 1, "Guest & Band" to 1, "Band x Other" to 1, "Stranger" to 1)
        assertEquals("Band", R.albumOwner(null, "Band feat. Guest", album))
        assertEquals("Band", R.albumOwner("", "Guest & Band", album))
        assertEquals("Band", R.albumOwner(null, "Band x Other", album))
        assertEquals("Band", R.albumOwner(null, "Band", album))
        assertEquals("another artist's album by the same name stays its own", "Stranger", R.albumOwner(null, "Stranger", album))
        assertEquals("the file's own word wins", "Various Artists", R.albumOwner("Various Artists", "Band feat. Guest", album))
        assertEquals("an album all by the two is theirs", "Band feat. Guest", R.albumOwner(null, "Band feat. Guest", listOf("Band feat. Guest" to 8)))
        assertEquals("one song each: the one alone", "Band", R.albumOwner(null, "Band feat. Guest", listOf("Band" to 1, "Band feat. Guest" to 1)))
        assertEquals("Band", R.albumOwner(null, "Band", listOf("Band" to 1, "Band feat. Guest" to 1)))
    }
}
