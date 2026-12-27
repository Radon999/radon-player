package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is an artist's among your music, and the order of an artist playlist. */
class ArtistSongsTest {
    private fun song(id: String, title: String, artist: String, album: String = "") = Track("as-$id", "file", title, artist).copy(album = album)

    @Test fun aSongIsTheArtistsWhenTheyAreCreditedOrFeatured() {
        assertTrue(ArtistSongs.credits(song("a", "Alpha", "Artist Test Band"), "Artist Test Band", emptyMap()))
        assertTrue("written another way", ArtistSongs.credits(song("b", "Beta", "Artist-Test Band"), "artist test band", emptyMap()))
        assertTrue("one of two", ArtistSongs.credits(song("c", "Gamma", "Somebody Else, Artist Test Band"), "Artist Test Band", emptyMap()))
        assertTrue("featured, said in the title", ArtistSongs.credits(song("d", "Delta (feat. Artist Test Band)", "Somebody Else"), "Artist Test Band", emptyMap()))
        assertFalse(ArtistSongs.credits(song("e", "Epsilon", "Somebody Else"), "Artist Test Band", emptyMap()))
        assertFalse("no name asked for", ArtistSongs.credits(song("a", "Alpha", "Artist Test Band"), "  ", emptyMap()))
    }

    @Test fun anArtistMergedIntoAnotherIsThatArtists() {
        val picks = mapOf(pairKey("Old Name") to "Artist Test Band")
        assertTrue(ArtistSongs.credits(song("a", "Alpha", "Old Name"), "Artist Test Band", picks))
        assertFalse("without the merge it isn't", ArtistSongs.credits(song("a", "Alpha", "Old Name"), "Artist Test Band", emptyMap()))
    }

    @Test fun anAlbumIsTheirsWhenBilledToThemOrMostlyTheirs() {
        val theirs = listOf(song("a", "Alpha", "Artist Test Band"), song("b", "Beta", "Artist Test Band"), song("c", "Gamma", "A Guest"))
        assertTrue("billed to them", ArtistSongs.isTheirs(Album("x", "Record", "Artist Test Band"), emptyList(), "Artist Test Band", emptyMap()))
        assertTrue("two of three songs theirs", ArtistSongs.isTheirs(Album("x", "Various", "Various Artists"), theirs, "Artist Test Band", emptyMap()))
        assertFalse("one of three isn't most", ArtistSongs.isTheirs(Album("x", "Various", "Various Artists"), theirs, "A Guest", emptyMap()))
    }

    @Test fun anArtistPlaylistGoesAlbumByAlbumInTrackOrder() {
        val list = listOf(
            song("s", "Loose Single", "Artist Test Band") to 9999,
            song("b2", "Second", "Artist Test Band", "Beta Album") to 2,
            song("a2", "Zulu", "Artist Test Band", "Alpha Album") to 2,
            song("b1", "First", "Artist Test Band", "Beta Album") to 1,
            song("a1", "Yankee", "Artist Test Band", "Alpha Album") to 1,
            song("a0", "No Number", "Artist Test Band", "Alpha Album") to 9999,
            song("a1", "Yankee", "Artist Test Band", "Alpha Album") to 1)   // the same song twice: once
        assertEquals("albums by name, each in track order, unnumbered after, songs with no album last",
            listOf("as-a1", "as-a2", "as-a0", "as-b1", "as-b2", "as-s"), ArtistSongs.inOrder(list).map { it.id })
    }

    @Test fun whatMakingItSays() {
        assertEquals("Made the playlist Artist Test Band (1 song)", ArtistSongs.madeText("Artist Test Band", 1, updated = false, unreachable = false))
        assertEquals("Updated the playlist Artist Test Band (12 songs): only yours, the services couldn't be reached",
            ArtistSongs.madeText("Artist Test Band", 12, updated = true, unreachable = true))
    }

    /** (9.0.5) Ride: its album is Forrest Frank's, its artist Forrest. Forrest Frank is an artist of yours, with a page. */
    @Test fun whoAnAlbumIsBilledToIsAnArtistToo() {
        val ride = song("r", "Ride", "Forrest", "Ride"); val warm = song("w", "Warm", "Forrest", "Warm"); val mix = song("m", "Mix", "Somebody", "Hits")
        val billed = { t: Track -> when (t.id) { "as-r" -> listOf("Forrest Frank"); "as-w" -> listOf("forrest."); else -> emptyList() } }
        assertEquals(listOf("Forrest", "Somebody", "Forrest Frank"), ArtistSongs.others(listOf(ride, warm, mix), emptySet(), emptyMap(), billed))
        assertEquals("the ones listed already aren't again", listOf("Somebody"), ArtistSongs.others(listOf(ride, warm, mix), setOf("forrest", "forrest frank"), emptyMap(), billed))
        assertEquals("merged: under the one it was merged into", listOf("Forrest", "Somebody"),
            ArtistSongs.others(listOf(ride, warm, mix), emptySet(), mapOf(pairKey("Forrest Frank") to "Forrest"), billed))
        assertTrue(ArtistSongs.credits(ride, "Forrest Frank", emptyMap(), listOf("Forrest Frank")))
        assertFalse(ArtistSongs.credits(warm, "Forrest Frank", emptyMap(), listOf("forrest.")))
    }

    /** (9.1.1, the owner's) Songs set to Atoms for Peace whose files still name Thom Yorke as the album artist, and that a
     *  playlist still has under the old name: they are Atoms for Peace's, on that page and not on the other. */
    @Test fun aSongSetToAnotherArtistLeavesTheOldOnesPage() {
        Harness.ctx
        val m = Music
        val files = Harness.files("page", 6)
        val own = files[0].copy(title = "Page Own Song", artist = "Page Yorke", album = "Page Own")
        val moved = files.subList(1, 4).mapIndexed { i, t -> t.copy(title = "Page Moved $i", artist = "Atoms of Page", album = "Page Amok") }
        val duo = files[4].copy(title = "Page Duo Song", artist = "Rapper of Page", album = "Page Duo")
        val short = files[5].copy(title = "Page Short", artist = "Page", album = "Page Long")
        val had = m.local.files to m.local.extras; val picks = m.artistPicks
        fun titles(name: String) = m.artistSongs(name).map { it.title }.toSet()
        fun albums(name: String) = m.artistOwnAlbums(name).map { it.first.title }.toSet()
        var list = ""
        try {
            Harness.ui {
                m.local.files = had.first + own + moved + duo + short
                m.local.extras = had.second + (moved.map { it.file!! to SongExtra("Page Yorke") }) + (own.file!! to SongExtra("Page Yorke")) +
                    (duo.file!! to SongExtra("Ghosts of Page")) + (short.file!! to SongExtra("Page Frank"))
                list = m.lists.create("page test").id
                m.lists.replaceTracks(list, listOf(own, moved[0].copy(artist = "Page Yorke")))
                m.musicVersion++
            }
            assertEquals(setOf("Page Own Song"), titles("Page Yorke"))
            assertEquals(moved.map { it.title }.toSet(), titles("Atoms of Page"))
            assertEquals(setOf("Page Own"), albums("Page Yorke"))
            assertEquals(setOf("Page Amok"), albums("Atoms of Page"))
            assertEquals("an artist only an album is billed to keeps its songs", setOf("Page Duo Song"), titles("Ghosts of Page"))
            assertEquals(setOf("Page Duo"), albums("Ghosts of Page"))
            assertEquals("a longer name of the same artist", setOf("Page Short"), titles("Page Frank"))
            val by = ArtistSongs.byArtist(streams = false)
            assertEquals(listOf("Page Own Song"), by[norm("Page Yorke")].orEmpty().map { it.title })
            // The Tagger: the album artist goes along, unless more of that album stays with the old artist
            val have = mapOf("artist" to "Page Yorke", "albumartist" to "Page Yorke"); val typed = mapOf("artist" to "Atoms of Page")
            assertEquals(typed + ("albumartist" to "Atoms of Page"), TagEdits.withAlbumArtist(moved, typed, have))
            assertEquals("typed by hand: as typed", typed + ("albumartist" to "X"), TagEdits.withAlbumArtist(moved, typed + ("albumartist" to "X"), have))
            Harness.ui { m.local.files = m.local.files.map { if (it.id == moved[2].id) it.copy(artist = "Page Yorke") else it }; m.musicVersion++ }
            assertEquals("one of its songs stays the old artist's", typed, TagEdits.withAlbumArtist(moved.take(2), typed, have))
            Harness.ui { m.local.files = m.local.files.map { if (it.id == moved[2].id) moved[2] else it }; m.artistPicks = picks + (pairKey("Atoms of Page") to "Page Yorke"); m.musicVersion++ }
            assertTrue("merged into them on purpose: theirs", ArtistSongs.onPage(moved[0], "Page Yorke"))
        } finally {
            Harness.ui { m.local.files = had.first; m.local.extras = had.second; m.artistPicks = picks
                if (list.isNotEmpty()) m.lists.delete(list); m.musicVersion++ }
        }
    }
}
