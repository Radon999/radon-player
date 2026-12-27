package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.0.5, the owner's) Two different songs of one name: "Clouds", a demo, and "Clouds" from the Evolve sessions. Tapping
 *  the demo played the other one, every time. And the sorts of a playlist, both ways. */
class TwoCloudsTest {
    private fun with(work: (List<Track>) -> Unit) {
        Harness.ctx
        val had = Music.local.files
        val (a, b, c) = Harness.files("clouds", 3)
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
}
