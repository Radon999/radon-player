package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private fun play(t: Long, artist: String, title: String, ms: Long = 200_000) = SpotifyHistory.Play(t, artist, title, "", ms)

    @Test fun addsEveryScrobbleAndEveryImportedPlay() {
        val scrobbles = List(10) { play(1000L + it, "Artist", "Song") } + List(2) { play(5000L + it, "Artist", "Other") }
        // One very long play (the song looped) no longer makes the others too short to count.
        val spotify = listOf(play(1, "Artist", "Song (Remastered)", 682_000), play(2, "Artist", "Song", 234_000), play(3, "Band", "Hit"))
        val (songs, artists) = Stats.combine(scrobbles, spotify, emptyList())
        assertEquals(listOf("Song" to 12, "Other" to 2, "Hit" to 1), songs.map { it.title to it.plays })
        assertEquals(10, songs[0].lastfm)
        assertEquals(2, songs[0].spotify)
        assertEquals(listOf("Artist" to 14, "Band" to 1), artists.map { it.name to it.plays })
    }

    /** (9.0.4, the owner's) Songs time: two songs of one name each have their own, by their own length. */
    @Test fun listeningTimeIsEachSongsOwn() {
        fun song(id: String, album: String, secs: Double) = Track(id, title = "Clouds", artist = "Made Up Band", album = album, duration = secs)
        val names = NamesApart(listOf(song("a", "First Songs EP", 250.0), song("b", "Later Sessions", 100.0)), main = { it.id == "a" })
        val at = System.currentTimeMillis() / 1000 - 1000
        fun play(album: String) = SpotifyHistory.Play(at, "Made Up Band", "Clouds", album)
        val lengths = mapOf(names.key("Clouds", "Made Up Band", "First Songs EP") to 250.0, names.key("Clouds", "Made Up Band", "Later Sessions") to 100.0)
        val plays = List(2) { play("First Songs EP") } + List(3) { play("Later Sessions") }
        assertEquals(setOf("First Songs EP" to 500L, "Later Sessions" to 300L), Stats.listenTime(plays, lengths, names).getValue("all").songs.map { it.album to it.secs }.toSet())
        assertEquals("a name with one song: as ever, together", 1, Stats.listenTime(plays, emptyMap()).getValue("all").songs.size)
    }

    @Test fun everyPlayCountsForItsAlbum() {
        // Imagine Dragons' two "Yesterday"s: 30 plays on Evolve, 4 on the EP sessions', 3 with no album (the main one's)
        fun on(album: String) = SpotifyHistory.Play(1, "Imagine Dragons", "Yesterday", album, 200_000)
        val scrobbles = List(30) { on("Evolve") } + List(2) { on("Evolve (Deluxe)") } + List(4) { on("It's Time EP Sessions") } + List(3) { on("") }
        val (songs, _, apart) = Stats.combine(scrobbles, emptyList(), emptyList())
        assertEquals("an album's editions are one; no album goes with the main one",
            listOf("Evolve" to 35, "It's Time EP Sessions" to 4), songs.map { it.album to it.plays })
        assertEquals("the main one first", PlaysApart.albumKey("Evolve"), apart.values.single()[0][0])
        // and as the screens look them up
        val counts = songs.associate { PlaysApart.key(statsKey(it.title, it.artist), it.title, it.artist, it.album, apart) to it.plays }
        fun lookUp(album: String) = counts[PlaysApart.key(statsKey("Yesterday", "Imagine Dragons"), "Yesterday", "Imagine Dragons", album, apart)]
        assertEquals(35, lookUp("Evolve"))
        assertEquals(4, lookUp("It's Time EP Sessions"))
        assertEquals("a copy on an album never played from: none", null, lookUp("Greatest Hits"))
    }

    @Test fun playsOnTheSongsOwnSingleAreTheSongs() {
        // twenty one pilots' "Next Semester": played as its single (album "Next Semester"), and from the album Clancy
        fun on(album: String) = SpotifyHistory.Play(1, "twenty one pilots", "Next Semester", album, 200_000)
        val scrobbles = List(40) { on("Next Semester") } + List(5) { on("Next Semester - Single") } + List(10) { on("Clancy") }
        val (songs, _, apart) = Stats.combine(scrobbles, emptyList(), emptyList())
        assertEquals("one song, every play, under its album", listOf("Clancy" to 55), songs.map { it.album to it.plays })
        val counts = songs.associate { PlaysApart.key(statsKey(it.title, it.artist), it.title, it.artist, it.album, apart) to it.plays }
        fun lookUp(album: String) = counts[PlaysApart.key(statsKey("Next Semester", "twenty one pilots"), "Next Semester", "twenty one pilots", album, apart)]
        assertEquals("your copy on the album", 55, lookUp("Clancy"))
        assertEquals("your copy tagged as the single", 55, lookUp("Next Semester"))
        // played only as the single: still the song's, whatever album your copy is on
        val (only, _, apart2) = Stats.combine(List(7) { on("Next Semester") }, emptyList(), emptyList())
        assertEquals(listOf(7), only.map { it.plays })
        val k = PlaysApart.key(statsKey("Next Semester", "twenty one pilots"), "Next Semester", "twenty one pilots", "Clancy", apart2)
        assertEquals(7, only.associate { PlaysApart.key(statsKey(it.title, it.artist), it.title, it.artist, it.album, apart2) to it.plays }[k])
    }

    @Test fun oneArtistWrittenTwoWays() {
        val (songs, _) = Stats.combine(listOf(play(1, "K.Flay", "Blood in the Cut")), listOf(play(2, "kflay", "Blood In The Cut")), emptyList())
        assertEquals(listOf(2), songs.map { it.plays })
    }

    @Test fun withoutLastFmCountsThePlaysHere() {
        val (songs, artists) = Stats.combine(emptyList(), emptyList(),
            listOf(Track("x", title = "Here", artist = "Me, You") to 4))
        assertEquals(listOf("Here" to 4), songs.map { it.title to it.here })
        assertEquals(listOf("Me" to 4), artists.map { it.name to it.plays })
    }
}
