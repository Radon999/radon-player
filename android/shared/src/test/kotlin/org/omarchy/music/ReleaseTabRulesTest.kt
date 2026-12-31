package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseTabRulesTest {
    @Test fun aSongsKeyIsItsAddressWrittenOneWay() {
        assertEquals("c:/music/band/song.flac", ReleaseTabRules.key("C:\\Music\\Band\\Song.flac"))
        assertEquals(ReleaseTabRules.key("C:/Music/Band/Song.flac"), ReleaseTabRules.key("c:\\music\\band\\song.flac"))
    }

    @Test fun putByHandOnlyWhenMostOfItsSongsWere() {
        assertEquals("ep", ReleaseTabRules.byHand(listOf("ep", "ep", "single"), songs = 4))
        assertNull("half is not most", ReleaseTabRules.byHand(listOf("ep", "ep"), songs = 4))
        assertNull(ReleaseTabRules.byHand(emptyList(), songs = 3))
        assertEquals("single", ReleaseTabRules.byHand(listOf("single"), songs = 1))
    }

    @Test fun whatAnAlbumTagSays() {
        assertEquals("ep", ReleaseTabRules.ofTitle("Night Drive - EP", single = false))
        assertEquals("single", ReleaseTabRules.ofTitle("HandClap - Single", single = false))
        assertEquals("single", ReleaseTabRules.ofTitle("HandClap", single = true))
        assertNull(ReleaseTabRules.ofTitle("Night Drive", single = false))
    }

    @Test fun whatOneSongsTagSays() {
        assertEquals("ep", ReleaseTabRules.ofSong("Night Drive - EP", folder = null))
        assertEquals("single", ReleaseTabRules.ofSong("HandClap - Single", folder = "album"))
        assertEquals("no album at all, in a plain folder: a single", "single", ReleaseTabRules.ofSong("", folder = null))
        assertNull("no album, but its folder says what it is: the folder decides", ReleaseTabRules.ofSong("", folder = "ep"))
        assertNull(ReleaseTabRules.ofSong("Night Drive", folder = null))
    }

    @Test fun whatMovingSays() {
        assertEquals("Moved to EPs", ReleaseTabRules.movedText("ep"))
        assertEquals("Moved to Singles", ReleaseTabRules.movedText("single"))
        assertEquals("Back where their tags put them", ReleaseTabRules.movedText(null))
    }

    @Test fun genresMostSongsFirstAndUnknownLast() {
        val groups = listOf("Unknown genre" to listOf(1, 2, 3, 4), "Rock" to listOf(1), "Pop" to listOf(1, 2))
        assertEquals(listOf("Pop", "Rock", "Unknown genre"), ReleaseTabRules.genreOrder(groups).map { it.first })
    }

    // (9.2.8) a single has one song
    @Test fun aSingleWithSeveralSongsIsAnEp() {
        assertEquals("ep", ReleaseTabRules.bySongs("single", 2))
        assertEquals("single", ReleaseTabRules.bySongs("single", 1))
        assertEquals("album", ReleaseTabRules.bySongs("album", 9))
        assertEquals(3, ReleaseTabRules.songs(listOf("First", "Second", "Third")))
        assertEquals("versions of one song", 1, ReleaseTabRules.songs(listOf("First", "First (Acoustic)", "First - Night Remix", "first")))
    }

    @Test fun theReleaseOfItsOwnKindIsTheOneMeant() {
        assertEquals(1, ReleaseTabRules.pick(listOf("single", "ep"), "ep"))
        assertEquals("none of that kind: the first", 1, ReleaseTabRules.pick(listOf(null, "album"), "single"))
        assertEquals(0, ReleaseTabRules.pick(listOf("single", "ep"), null))
        assertEquals(-1, ReleaseTabRules.pick(listOf(null), "ep"))
        assertEquals(-1, ReleaseTabRules.pick(emptyList(), null))
    }

    @Test fun yourOwnEpIsOneOnTheArtistsPageToo() {
        assertEquals("ep", ReleaseTabRules.artistKind("Bangs", "SINGLE", "2020", own = "ep"))
        assertEquals("single", ReleaseTabRules.artistKind("Bangs", "SINGLE", "2020", own = "single"))
    }
}
