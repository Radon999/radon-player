package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search puts the best fits first: the song named just what was typed, then whole words, then letters inside a word. */
class SearchRankTest {
    private fun t(id: String, title: String, artist: String, album: String) = Track(id = id, title = title, artist = artist, album = album)
    private val id = "Imagine Dragons"
    // in the order they are kept: the owner's search of 5 December
    private val songs = listOf(
        t("1", "#1", id, "Mercury - Acts 1 & 2"), t("2", "9 Lives", id, "Mercury - Acts 1 & 2"), t("3", "911", id, "Mercury - Sessions"),
        t("4", "It's Time", id, "It's Time - Sessions"), t("5", "Speak To Me", id, "Speak To Me"), t("6", "I Was Me", id, "I Was Me - Single"),
        t("7", "Not Today", id, "Me Before You (Original Motion Picture Soundtrack)"), t("8", "Demons", id, "Night Visions"),
        t("9", "Me", id, "Mercury - Sessions"), t("10", "Me", "Taylor Swift", "Lover"), t("11", "Time", "Pink Floyd", "The Dark Side of the Moon"))

    @Test fun theSongNamedJustWhatWasTypedComesFirst() {
        val f = localMatches(songs, "me imagine dragons")
        assertEquals("Me by Imagine Dragons is first", "9", f.songs[0].id)
        assertEquals("and it is the best match", listOf("9"), f.best.map { it.id })
        assertTrue("Demons hasn't the letters: not found at all", f.songs.none { it.id == "8" })
        // then songs with the word Me in their name, before ones that only have the letters (Time) or are on Mercury
        assertEquals(setOf("5", "6"), f.songs.subList(1, 3).map { it.id }.toSet())
        assertTrue("It's Time (the letters, in its name) after them", f.songs.indexOfFirst { it.id == "4" } > 2)
        assertTrue("#1 (only on Mercury) after Speak To Me", f.songs.indexOfFirst { it.id == "1" } > f.songs.indexOfFirst { it.id == "5" })
    }

    @Test fun albumsWithTheWordBeforeAlbumsWithTheLetters() {
        val al = localMatches(songs, "me imagine dragons").albums.map { it.title }
        assertEquals("Me Before You (Original Motion Picture Soundtrack)", al[0])
        assertEquals(setOf("Speak To Me", "I Was Me - Single"), al.subList(1, 3).toSet())
        assertTrue("Mercury (starts with the letters) before It's Time (has them inside)",
            al.indexOf("Mercury - Acts 1 & 2") < al.indexOf("It's Time - Sessions"))
        assertTrue(al.indexOf("Mercury - Acts 1 & 2") > 2)
    }

    @Test fun whatCountsAsJustWhatWasTyped() {
        fun s(q: String, title: String, artist: String = id, album: String = "") = SearchRank.score(searchWords(q), title, artist, album)
        val x = SearchRank.EXACT
        assertEquals(x, s("me", "Me"))
        assertEquals(x, s("me imagine dragons", "Me"))
        assertEquals("the artist first", x, s("imagine dragons me", "Me"))
        assertEquals("the artist half typed", x, s("me imagine drag", "Me"))
        assertEquals("with the album", x, s("me mercury", "Me", id, "Mercury - Sessions"))
        assertEquals("symbols and capitals don't matter", x, s("ITS TIME imagine dragons", "It's Time"))
        assertEquals("a song named as its artist's first word", x, s("imagine", "Imagine", id))
        assertEquals("a bracket that isn't part of the name", x, s("me", "Me (feat. Someone)", "Taylor Swift"))
        assertTrue("another artist's Me isn't it", s("me imagine dragons", "Me", "Taylor Swift") < x)
        assertTrue("a longer name isn't it", s("me imagine dragons", "Speak To Me") < x)
        assertTrue(s("me", "Time", "Pink Floyd") < s("me", "Speak To Me"))
        assertTrue("the start of a word over the inside of one", s("me", "Mercury") > s("me", "Time"))
        assertEquals("nothing typed", 0, SearchRank.score(emptyList(), "Me", id))
    }

    @Test fun onlyOneWordTyped() {
        val f = localMatches(songs, "me")
        assertEquals("every song called Me, in the order they are kept", listOf("9", "10"), f.best.map { it.id })
        assertEquals(listOf("9", "10"), f.songs.take(2).map { it.id })
        val time = localMatches(songs, "time")
        assertEquals("Time before It's Time", listOf("11", "4"), time.songs.take(2).map { it.id })
    }

    @Test fun theSameFitKeepsItsOrderAndTheArtistTypedExactlyIsFirst() {
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9"), localMatches(songs, "imagine dragons").songs.map { it.id })
        assertTrue(localMatches(songs, "imagine dragons").best.isEmpty())
        val more = songs + t("20", "Song", "Imagine", "A") + t("21", "Other", "Imagine Dragons & JID", "B")
        assertEquals("Imagine", localMatches(more, "imagine").artists[0].title)
    }
}
