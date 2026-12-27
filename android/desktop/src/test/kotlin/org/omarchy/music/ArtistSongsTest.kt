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

    /** (9.1.3, the owner's) A song played as "Crimson & …" by "… & The …" and named otherwise since: one card with its plays,
     *  not two of the same file; and its plays are its own everywhere once your folders are read. */
    @Test fun aSongRenamedIsOnItsArtistsPageOnce() {
        Harness.foldersRead()
        val m = Music
        val now = Harness.files("clover", 1)[0].copy(title = "Pagetest And Clover", artist = "Tomtest James", album = "Clover Album", duration = 208.0)
        val was = now.copy(title = "Pagetest & Clover", artist = "Tomtest James & The Shontests")
        val files = m.local.files; val picks = m.songPicks
        fun page() = m.artistSongs("Tomtest James").filter { "Clover" in it.title }
        fun counted(name: String) = Stats.songs.filter { it.title == name }.sumOf { it.plays }
        try {
            Harness.ui { repeat(3) { m.plays.add(was) }; m.local.files = files + now; m.musicVersion++; Stats.refresh(force = true) }
            Harness.until("the plays are added up under the old name") { counted(was.title) == 3 }
            assertEquals(listOf(Triple(now.id, now.title, 3)), page().map { Triple(it.id, it.title, it.plays) })
            assertEquals("Tomtest James", page()[0].artist)
            Harness.ui { SongMemory.formerNames() }
            Harness.until("they count for the song as it is called now") { counted(now.title) == 3 && counted(was.title) == 0 }
            assertEquals(3, m.playCounts()[PlaysApart.playKey(now)])
            assertEquals(listOf(Triple(now.id, now.title, 3)), page().map { Triple(it.id, it.title, it.plays) })
        } finally {
            Harness.ui { m.plays.items.remove(now.id); m.local.files = files; m.songPicks = picks; m.musicVersion++; Stats.refresh(force = true) }
        }
    }

    /** (9.1.3, the owner's second one) "World Map" by "Rémi Gazel & VA" when it was played and put in a playlist, by "Rémi Gazel"
     *  now: the plays are one song's already, but the page had a card for each way it is credited. Two files are two cards. */
    @Test fun aSongCreditedToOneAndAnotherIsThereOnce() {
        Harness.foldersRead()
        val m = Music
        val (a, b) = Harness.files("worldmap", 2)
        val now = a.copy(title = "Pagetest World Map", artist = "Pagérem Gazel", album = "Pagetest Soundtrack", duration = 95.0)
        val was = now.copy(artist = "Pagérem Gazel & VA")
        val other = b.copy(title = "Pagetest World Map", artist = "Pagérem Gazel & VA", album = "Pagetest Remade", duration = 240.0)
        val stream = Track("pagetest-st1", "tidal", "Pagetest Streamed", "Pagérem Gazel", "Pagetest Streams", 180.0)
        val files = m.local.files; var list = ""
        fun page() = m.artistSongs("Pagérem Gazel").filter { it.title.startsWith("Pagetest") }
        try {
            Harness.ui {
                repeat(3) { m.plays.add(was) }
                m.local.files = files + now
                list = m.lists.create("page test two").id
                m.lists.replaceTracks(list, listOf(was, stream, stream.copy(id = "pagetest-st2", artist = "Pagérem Gazel & VA")))
                m.musicVersion++; Stats.refresh(force = true)
            }
            Harness.until("the plays are added up") { Stats.songs.filter { it.title == now.title }.sumOf { it.plays } == 3 }
            assertEquals(listOf("Pagérem Gazel" to 3), page().filter { it.id == now.id }.map { it.artist to it.plays })
            assertEquals(listOf(now.title, stream.title), page().map { it.title }.sorted().reversed())
            Harness.ui { m.local.files = files + now + other; m.musicVersion++ }
            assertEquals("another song of that name, in a file of its own", setOf(now.id, other.id), page().filter { it.title == now.title }.map { it.id }.toSet())
        } finally {
            Harness.ui { m.plays.items.remove(now.id); m.local.files = files; if (list.isNotEmpty()) m.lists.delete(list); m.musicVersion++; Stats.refresh(force = true) }
        }
    }

    /** (9.1.3, the owner's) A play kept of a file that isn't here any more was under Only my music: it's a song only played. One
     *  named "Artist - Song" is your "Song" now: that card has its play, and there is no second one. */
    @Test fun aFileThatIsGoneIsntAmongYourSongs() {
        Harness.foldersRead()
        val m = Music
        val now = Harness.files("ghost", 1)[0].copy(title = "Pagetest Cloud", artist = "Jontest Bell", album = "Cloud Album", duration = 201.0)
        val old = Track("file-ghost-old", "file", "Jontest Bell - Pagetest Cloud", "Jontest Bell", "", 201.0, file = "/music/gone/old.mp3")
        val lost = Track("file-ghost-lost", "file", "Pagetest Lost", "Jontest Bell", "", 150.0, file = "/music/gone/lost.mp3")
        val files = m.local.files; val picks = m.songPicks
        fun page() = m.artistSongs("Jontest Bell")
        fun yours(t: Track) = t.isFile || t.file != null || m.lib.has(t.id)
        try {
            Harness.ui { m.plays.add(old); m.plays.add(lost); m.local.files = files + now; m.musicVersion++; Stats.refresh(force = true) }
            Harness.until("the plays are added up") { Stats.songs.any { it.title == lost.title } && Stats.songs.any { it.title == old.title } }
            assertEquals("only what is here is yours", listOf(now.id to 1), page().filter { yours(it) }.map { it.id to it.plays })
            assertEquals("the lost one is a song you played", listOf(lost.title), page().filterNot { yours(it) }.map { it.title })
            Harness.ui { SongMemory.formerNames() }
            Harness.until("its play counts for your song everywhere") { m.playCounts()[PlaysApart.playKey(now)] == 1 }
            assertEquals(listOf(now.title to 1, lost.title to 1), page().sortedBy { !yours(it) }.map { it.title to it.plays })
        } finally {
            Harness.ui { m.plays.items.remove(old.id); m.plays.items.remove(lost.id); m.local.files = files; m.songPicks = picks; m.musicVersion++; Stats.refresh(force = true) }
        }
    }
}
