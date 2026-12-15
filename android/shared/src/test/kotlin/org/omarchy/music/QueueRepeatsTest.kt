package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (8.4.9) Each song once in a list's queue: a song in a playlist twice no longer comes round again early. */
class QueueRepeatsTest {
    private fun song(id: String, title: String, artist: String = "Surfaces", queued: Boolean = false) =
        Track(id, "file", title, artist).copy(queued = queued)

    @Test fun theSameSongTwiceIsKeptOnce() {
        val a = song("f1", "Contact Lenses"); val b = song("tidal:9", "Contact Lenses"); val c = song("f2", "Sunday Best")
        assertEquals(listOf("f1", "f2"), QueueRules.oneEach(listOf(a, c, b)).map { it.id })
    }

    @Test fun versionsAreSongsOfTheirOwn() {
        val ts = listOf(song("1", "bon iver"), song("2", "bon iver (acoustic)", "mxmtoon"), song("3", "bon iver (Acoustic)", "mxmtoon"))
        assertEquals(listOf("1", "2"), QueueRules.oneEach(ts).map { it.id })
    }

    @Test fun aKeptQueueLosesWhatAlreadyPlayed() {
        val q = listOf(song("1", "A"), song("2", "Contact Lenses"), song("3", "B"), song("4", "Contact Lenses"), song("5", "B"), song("6", "C"))
        assertEquals(listOf("1", "2", "3", "6"), QueueRules.withoutRepeats(q, 2).map { it.id })
    }

    @Test fun songsQueuedByHandStay() {
        val q = listOf(song("1", "A"), song("2", "A", queued = true), song("3", "B"))
        assertEquals(listOf("1", "2", "3"), QueueRules.withoutRepeats(q, 0).map { it.id })
    }

    @Test fun reshuffleHasEachSongOnce() {
        val q = listOf(song("1", "A"), song("2", "B"), song("3", "A"), song("4", "C"), song("5", "B"))
        val r = QueueRules.reshuffled(q, 1) { it.reversed() }
        assertEquals("2", r[0].id)
        assertEquals(3, r.size)
        assertEquals(r.size, r.map { it.title }.toSet().size)
    }
}
