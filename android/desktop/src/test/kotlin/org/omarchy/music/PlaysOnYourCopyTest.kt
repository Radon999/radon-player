package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.0.5, the owner's) The plays of a song deleted and downloaded again are its new copy's. */
class PlaysOnYourCopyTest {
    private fun play(title: String, artist: String, album: String, n: Int) = List(n) { SpotifyHistory.Play(1_700_000_000L + it * 400, artist, title, album) }
    private fun rows(entry: LibEntry, plays: List<SpotifyHistory.Play>): List<Triple<String, String, Int>> {
        Harness.ctx
        val split = PlaysApart.split
        Harness.ui { Music.lib.items[entry.id] = entry; Music.musicVersion++ }
        try {
            val (songs, _, apart) = Stats.combine(plays, emptyList(), emptyList())
            PlaysApart.split = apart
            return MostPlayed.songsOf(songs, Music.songIndex()).map { Triple(it.id, it.title, it.plays) }
        } finally { PlaysApart.split = split; Harness.ui { Music.lib.items.remove(entry.id); Music.musicVersion++ } }
    }
    private fun copy(title: String, artist: String, album: String) = LibEntry(id = "come-back", source = "td", title = title, artist = artist, album = album,
        file = "/music/test/come-back.mp3", format = "mp3", added = 1.0, duration = 180.0)

    /** "Joyride" is on an album whose name has no letter in it: its plays stood in Plays not in your music as well. */
    @Test fun anAlbumNamedByOnlySignsIsTheSameAlbum() {
        assertEquals(listOf(Triple("come-back", "JOYRIDE.", 12)), rows(copy("JOYRIDE.", "Kesha", ". (...)"), play("JOYRIDE.", "Kesha", ". (...)", 12)))
        assertEquals("its other edition too", listOf(Triple("come-back", "JOYRIDE.", 12)), rows(copy("JOYRIDE.", "Kesha", "."), play("JOYRIDE.", "Kesha", ". (...)", 12)))
        // (a song is in Most played once, as your copy: MostPlayedRules; the other album's plays aren't put on it)
        assertEquals("another album's plays stay its own", listOf(Triple("come-back", "JOYRIDE.", 1)), rows(copy("JOYRIDE.", "Kesha", "÷"), play("JOYRIDE.", "Kesha", ". (...)", 12) + play("JOYRIDE.", "Kesha", "÷", 1)))
    }

    /** This is a song of mine: "Ride" by Forrest, on its single, is the copy named by Forrest Frank on another album. */
    @Test fun aSongMergedIntoYourCopyGivesItItsPlays() {
        Harness.ctx
        val songs = Music.songPicks; val albums = Music.albumPicks
        val plays = play("Ride", "Forrest", "Ride - Single", 27) + play("Ride", "Forrest Frank", "Warm", 1)
        val mine = copy("Ride", "Forrest Frank", "Warm")
        try {
            assertEquals("before: two songs", setOf(27, 1), rows(mine, plays).map { it.third }.toSet())
            val (song, onto) = StrayPlayRules.merge("Ride", "Forrest", "Ride - Single", "Ride", "Forrest Frank", "Warm")
            Harness.ui { Music.songPicks = songs + listOfNotNull(song); Music.albumPicks = albums + onto }
            assertEquals(listOf(Triple("come-back", "Ride", 28)), rows(mine, plays))
        } finally { Harness.ui { Music.songPicks = songs; Music.albumPicks = albums } }
    }
}
