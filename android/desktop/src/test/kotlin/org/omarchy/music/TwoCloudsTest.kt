package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.0.5, the owner's) Two different songs of one name: "Clouds", a demo, and "Clouds" from the Evolve sessions. Tapping
 *  the demo played the other one, every time. And the sorts of a playlist, both ways. */
class TwoCloudsTest {
    private fun with(work: (List<Track>) -> Unit) {
        val (a, b, c) = Harness.files("clouds", 3)   // (first: it waits for the folders to be read)
        val had = Music.local.files
        val evolve = a.copy(title = "Clouds", artist = "Imagine Dragons", album = "Evolve Sessions", duration = 201.0, added = 300.0)
        val demo = b.copy(title = "Clouds", artist = "Imagine Dragons", album = "Early Demos", duration = 252.0, added = 100.0)
        val other = c.copy(title = "Another Song", artist = "Two Clouds Test", album = "Else", duration = 180.0, added = 200.0)
        try {
            Harness.ui { Music.local.files = had + listOf(evolve, demo, other); Music.musicVersion++ }
            work(listOf(evolve, other, demo))
        } finally {
            Harness.ui { Music.queue = emptyList(); Music.index = -1; Music.local.files = had; Music.musicVersion++ }
        }
    }

    @Test fun theOneYouTapIsTheOneThatPlays() = with { list ->
        for (i in list.indices) Harness.ui {
            Music.playFrom(list, i, radio = false)
            assertEquals("tapped ${list[i].title} (${list[i].album})", list[i].id, Music.current()?.id)
            assertEquals("the other of its name is still to come", 3, Music.queue.size)
        }
        // (a playlist keeps its songs without a file's own details: still the right one)
        val kept = list.map { it.slim() }
        Harness.ui { Music.playFrom(kept, 2, radio = false); assertEquals(list[2].id, Music.current()?.id) }
    }

    @Test fun aPlaylistSortsByWhenYouAddedItsSongsBothWays() = with { list ->
        val kept = list.map { it.slim() }
        val id = "two-clouds-test"
        val was = Music.playlistSort
        try {
            fun ids(sort: String): List<String> {
                Harness.ui { Music.pickPlaylistSort(sort, id) }
                return Music.sortedPlaylist(kept, id, wait = true).map { it.id }
            }
            val (evolve, other, demo) = list.map { it.id }
            assertEquals(listOf(evolve, other, demo), ids("order"))
            assertEquals(listOf(demo, other, evolve), ids("order-desc"))
            assertEquals(listOf(evolve, other, demo), ids("added"))
            assertEquals(listOf(demo, other, evolve), ids("added-old"))
            assertEquals(listOf(demo, evolve, other), ids("length"))
            // Every sort there is gives every song back, whatever it has to look up
            for (k in songSorts(true)) assertEquals(k, 3, ids(k).toSet().size)
        } finally { Harness.ui { Music.pickPlaylistSort(was, null); Prefs.setText(PlaylistSortRules.PREF, ""); PlaySorts.forgetPlaylistSorts() } }
    }

    /** (9.0.5, the owner's: "I let it go entirely through, it still did not count as a play") A play counts at once, for the
     *  one of the two that was played. */
    @Test fun aPlayCountsAtOnceForTheRightOne() = with { list ->
        fun play(album: String, at: Long) = SpotifyHistory.Play(at, "Imagine Dragons", "Clouds", album)
        val before = listOf(play("Evolve Sessions", 1), play("Evolve Sessions", 2), play("Early Demos", 3))
        val (songs, artists, split) = Stats.combine(before, emptyList(), emptyList())
        fun of(l: List<Stats.Song>) = l.filter { it.title == "Clouds" }.associate { it.album to it.plays }
        assertEquals(mapOf("Evolve Sessions" to 2, "Early Demos" to 1), of(songs))
        fun live(album: String, at: Long, title: String = "Clouds") = LivePlayRules.Live(at, title, "Imagine Dragons", album)
        val got = Stats.plusPlays(songs, artists, mapOf("week" to emptyList()), split, emptyMap(), listOf(live("Early Demos", 10)), asYours = { _, _ -> null })
        assertEquals("the demo, not the other", mapOf("Evolve Sessions" to 2, "Early Demos" to 2), of(got.songs))
        assertEquals(mapOf("Early Demos" to 1), of(got.periods["week"]!!))
        assertEquals("one artist, one more play", listOf(4), got.artists.map { it.plays })
        // the same as when they're all added up again
        val again = Stats.combine(before + play("Early Demos", 10), emptyList(), emptyList())
        assertEquals(of(again.first), of(got.songs)); assertEquals(again.second.map { it.name to it.plays }, got.artists.map { it.name to it.plays })
        // a song never played before comes in
        val new = Stats.plusPlays(songs, artists, emptyMap(), split, emptyMap(), listOf(live("It's Time", 11, "Yesterday"), live("It's Time", 12, "Yesterday")), asYours = { _, _ -> null })
        assertEquals(2, new.songs.single { it.title == "Yesterday" }.plays)
        assertEquals(listOf(5), new.artists.map { it.plays })
    }

    /** (9.0.5, the owner's: one of the two was gone from a playlist) Taken for one song or not, both stay in a playlist. */
    @Test fun aPlaylistNeverLosesOneOfTheTwo() = with { list ->
        val (evolve, other, demo) = list
        val id = Harness.ui { Music.lists.create("Two clouds: both stay").id }
        try {
            Harness.ui {
                val a = evolve.slim().copy(id = "x-evolve"); val b = demo.slim().copy(id = "x-demo")
                Music.lists.add(id, listOf(a, other.slim(), b))
                Music.lists.remap({ t -> if (t.title == "Clouds") evolve.slim() else t })
                assertEquals(listOf(evolve.id, other.id, "x-demo"), Music.lists.get(id)!!.tracks.map { it.id })
                // the same song twice (another copy of it) is still kept once
                Music.lists.replaceTracks(id, listOf(evolve.slim().copy(id = "x-1"), other.slim(), evolve.slim().copy(id = "x-2")))
                Music.lists.remap({ t -> if (t.title == "Clouds") evolve.slim() else t })
                assertEquals(listOf(evolve.id, other.id), Music.lists.get(id)!!.tracks.map { it.id })
            }
        } finally { Harness.ui { Music.lists.delete(id); Music.musicVersion++ } }
    }

    /** (9.0.5, the owner's) Show › In my music, not in this playlist. */
    @Test fun whatAPlaylistLacks() = with { list ->
        val (evolve, _, demo) = list
        val mine = Playlist(id = "two-clouds-lacks", name = "Lacks", created = 0.0, updated = 0.0, tracks = listOf(evolve.slim()))
        val lacks = NotInPlaylist.now(mine).map { it.id }
        assertEquals("the demo isn't in it", true, demo.id in lacks); assertEquals(false, evolve.id in lacks)
    }
}
