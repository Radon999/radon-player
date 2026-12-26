package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (8.4.57) The store of streamed songs: within its size, the ones used longest ago let go first. */
class StreamStoreRulesTest {
    private val mb = 1024L * 1024

    @Test fun nothingGoesWhileItFits() =
        assertEquals(emptyList<String>(), StreamStoreRules.toDrop(listOf(Triple("a", 40 * mb, 1L), Triple("b", 60 * mb, 2L)), keep = "b", limit = 100 * mb))

    @Test fun theOnesUsedLongestAgoGoFirst() {
        val songs = listOf(Triple("new", 50 * mb, 30L), Triple("old", 50 * mb, 10L), Triple("older", 50 * mb, 5L), Triple("mid", 50 * mb, 20L))
        assertEquals(listOf("older", "old"), StreamStoreRules.toDrop(songs, keep = "new", limit = 100 * mb))
    }

    @Test fun theSongJustFetchedIsNeverTheOneToGo() {
        val songs = listOf(Triple("just", 90 * mb, 1L), Triple("other", 30 * mb, 2L))
        assertEquals(listOf("other"), StreamStoreRules.toDrop(songs, keep = "just", limit = 100 * mb))
    }

    @Test fun aDozenHiResSongsFit() = assertEquals(1024 * mb, StreamStoreRules.LIMIT)
}
