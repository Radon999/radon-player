package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueHistoryRulesTest {
    private fun p(id: String, i: Int) = QueueHistoryRules.Played(Track(id, "local", id, "Nobody"), 100L + i, i)
    private val R = QueueHistoryRules

    @Test fun everySongPlayedInOrder() {
        var l = emptyList<QueueHistoryRules.Played>()
        for ((id, i) in listOf("a" to 0, "b" to 1, "b" to 1, "c" to 2, "a" to 0, "b" to 5)) l = R.plus(l, p(id, i))
        assertEquals("b started over is one play; going back is another", listOf("a", "b", "c", "a", "b"), l.map { it.track.id })
        repeat(R.KEEP + 20) { l = R.plus(l, p("x$it", it)) }
        assertEquals(R.KEEP, l.size)
        assertEquals("x${R.KEEP + 19}", l.last().track.id)
    }

    @Test fun theSongPlayingIsntInItsOwnHistory() {
        val l = listOf(p("a", 0), p("b", 1))
        assertEquals(listOf("a"), R.before(l, "b").map { it.track.id })
        assertEquals(listOf("a", "b"), R.before(l, "c").map { it.track.id })
        assertEquals(listOf("a", "b"), R.before(l, null).map { it.track.id })
    }

    @Test fun anotherListInTheSameQueueBeginsAnew() {
        val l = listOf(p("a", 0), p("b", 1))
        assertTrue(R.stays(l, listOf("c", "b")))
        assertFalse(R.stays(l, listOf("c", "d")))
        assertTrue(R.stays(emptyList(), listOf("c")))
    }

    @Test fun onlyTheQueuesYouHave() {
        assertEquals(setOf("one"), R.kept(mapOf("one" to listOf(p("a", 0)), "gone" to listOf(p("a", 0)), "two" to emptyList()), setOf("one", "two")).keys)
    }
}
