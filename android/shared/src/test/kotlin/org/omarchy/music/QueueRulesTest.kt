package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The queue's rules: what comes after a song, what Previous does, how your other queues are kept. */
class QueueRulesTest {
    private fun song(n: Int) = Track("s$n", "file", "Song $n", "Band")
    private fun q(id: String, name: String, songs: Int, at: Int) = SavedQueue(id, name, (1..songs).map { song(it) }, at)

    @Test fun whatComesAfterASong() {
        assertEquals(QueueRules.After.NEXT_SONG, QueueRules.after(0, 3, djOn = false, repeat = "off", anotherQueue = false))
        assertEquals(QueueRules.After.NEXT_SONG, QueueRules.after(1, 3, djOn = true, repeat = "all", anotherQueue = true))   // whatever else is on
        // The last song
        assertEquals(QueueRules.After.END, QueueRules.after(2, 3, djOn = false, repeat = "off", anotherQueue = false))
        assertEquals(QueueRules.After.ROUND_AGAIN, QueueRules.after(2, 3, djOn = false, repeat = "all", anotherQueue = true))   // Repeat all before another queue
        assertEquals(QueueRules.After.NEXT_QUEUE, QueueRules.after(2, 3, djOn = false, repeat = "off", anotherQueue = true))
        assertEquals(QueueRules.After.END, QueueRules.after(2, 3, djOn = false, repeat = "one", anotherQueue = true))   // Next on Repeat one, at the end
        // With the DJ: always its next set
        assertEquals(QueueRules.After.DJ_SET, QueueRules.after(2, 3, djOn = true, repeat = "all", anotherQueue = true))
        assertEquals(QueueRules.After.DJ_SET, QueueRules.after(-1, 0, djOn = true, repeat = "off", anotherQueue = false))
        // Nothing queued
        assertEquals(QueueRules.After.END, QueueRules.after(-1, 0, djOn = false, repeat = "all", anotherQueue = false))
    }

    @Test fun previousStartsTheSongAgainUnlessItsOnlyJustBegun() {
        assertTrue(QueueRules.previousRestarts(10.0, 3))
        assertTrue(QueueRules.previousRestarts(125.0, 3))
        assertFalse(QueueRules.previousRestarts(9.9, 3))
        assertTrue("the first song has none before it", QueueRules.previousRestarts(2.0, 0))
    }

    @Test fun theNextOfYourOtherQueues() {
        val done = q("a", "Done", 3, 2); val mid = q("b", "Mid", 3, 0); val later = q("c", "Later", 5, 1)
        assertEquals("b", QueueRules.next(listOf(done, mid, later), "x")?.id)   // the first with songs still to play
        assertEquals("c", QueueRules.next(listOf(done, mid, later), "b")?.id)   // never the one you're in
        assertNull(QueueRules.next(listOf(done), "x"))
        assertNull(QueueRules.next(emptyList(), "x"))
    }

    @Test fun theQueueYouLeaveIsPutFirstAndOnlySoManyAreKept() {
        val a = q("a", "A", 3, 1); val b = q("b", "B", 3, 0); val c = q("c", "C", 3, 0)
        assertEquals(listOf("c", "a", "b"), QueueRules.putAside(listOf(a, b), c, 5).map { it.id })
        // An older copy of itself (the same id, or the same name) is replaced
        assertEquals(listOf("a", "b"), QueueRules.putAside(listOf(a, b), a.copy(index = 2), 5).map { it.id })
        assertEquals(2, QueueRules.putAside(listOf(a, b), a.copy(index = 2), 5)[0].index)
        assertEquals(listOf("z", "b"), QueueRules.putAside(listOf(a, b), q("z", "A", 2, 0), 5).map { it.id })
        assertEquals(listOf("c", "a"), QueueRules.putAside(listOf(a, b), c, 2).map { it.id })
    }

    @Test fun goingBackToAQueuePutsTheOneYouLeaveInItsPlace() {
        val a = q("a", "A", 3, 1); val b = q("b", "B", 3, 0); val c = q("c", "C", 3, 0); val now = q("n", "Now", 3, 2)
        assertEquals(listOf("a", "n", "c"), QueueRules.swap(listOf(a, b, c), now, "b").map { it.id })
        assertEquals(listOf("a", "b", "c"), QueueRules.swap(listOf(a, b, c), now, "zzz").map { it.id })   // (no such queue: nothing changes)
    }

    @Test fun `a song dragged among the ones you queued becomes one of them, and one dragged out is the list's again`() {
        // playing: p; queued by hand: a, b; the list: x, y, z
        val q = listOf(song(0), song(1).copy(queued = true), song(2).copy(queued = true), song(3), song(4), song(5))
        fun show(l: List<Track>) = l.joinToString(" ") { it.id + if (it.queued) "*" else "" }
        // y (4) dragged up between a and b: one of yours
        assertEquals("s0 s1* s4* s2* s3 s5", show(QueueRules.moved(q, 0, 4, 2)))
        // z (5) dragged to the very front: yours
        assertEquals("s0 s5* s1* s2* s3 s4", show(QueueRules.moved(q, 0, 5, 1)))
        // a (1) dragged down past x: the list's again
        assertEquals("s0 s2* s3 s1 s4 s5", show(QueueRules.moved(q, 0, 1, 3)))
        // a dragged to the end of your queue: still yours
        assertEquals("s0 s2* s1* s3 s4 s5", show(QueueRules.moved(q, 0, 1, 2)))
        // z dragged to the top of the list (right behind your queue): still the list's
        assertEquals("s0 s1* s2* s5 s3 s4", show(QueueRules.moved(q, 0, 5, 3)))
        // within the list: nothing but the order changes
        assertEquals("s0 s1* s2* s4 s3 s5", show(QueueRules.moved(q, 0, 3, 4)))
        // the song playing, or one already played, isn't moved
        assertEquals(show(q), show(QueueRules.moved(q, 2, 1, 4)))
        // nothing queued: a song dragged to the front stays the list's
        val plain = listOf(song(0), song(1), song(2), song(3))
        assertEquals("s0 s3 s1 s2", show(QueueRules.moved(plain, 0, 3, 1)))
    }

    @Test fun skipForwardEndsRepeatOne() {
        assertEquals("all", QueueRules.repeatAfterSkip("one", dj = false))
        assertEquals("off", QueueRules.repeatAfterSkip("one", dj = true))
        assertEquals("all", QueueRules.repeatAfterSkip("all", dj = false))
        assertEquals("off", QueueRules.repeatAfterSkip("off", dj = false))
    }

    // ---- (9.2.5) undo hands-free queue ----
    private fun ids(l: List<Track>) = l.joinToString(" ") { it.id.drop(1) }
    private fun asked(n: Int) = song(n).copy(queued = true, handsFree = true)

    @Test fun theHandsFreeSongsGoAndTheRestStays() {
        val q = listOf(song(1), song(2), asked(20), asked(21), song(9).copy(queued = true), song(3), asked(22), song(4))
        assertEquals("1 2 9 3 4", ids(QueueRules.withoutHandsFree(q, 1)))
        assertEquals("the one playing finishes, and what has played stays", "1 2 20 9 3 4", ids(QueueRules.withoutHandsFree(q, 2)))
        assertEquals("none of them: as it is", "1 2 3", ids(QueueRules.withoutHandsFree((1..3).map { song(it) }, 0)))
    }

    /** With Move, don't duplicate, a song of the list asked for left its place: it's back there after. */
    @Test fun aSongMovedUpGoesBackToItsPlace() {
        val list = (1..8).map { song(it) }
        val add = listOf(asked(4), asked(5), asked(8))
        val going = add.map { it.id }.toSet()
        val aside = QueueRules.setAside(list, 0) { it.id in going }
        val with = QueueRules.enqueued(list, 0, add, next = true, move = true)
        assertEquals("1 4 5 8 2 3 6 7", ids(with))
        assertEquals("1 2 3 4 5 6 7 8", ids(QueueRules.withoutHandsFree(with, 0, aside)))
        assertEquals("heard already: not again", "1 4 2 3 5 6 7 8", ids(QueueRules.withoutHandsFree(with, 1, aside)))
    }

    /** The DJ's next songs, which gave way to a set asked for, are back after what you queued by hand. */
    @Test fun theDjsSongsComeBack() {
        val was = listOf(song(1).copy(dj = 1), song(9).copy(queued = true), song(2).copy(dj = 1), song(3).copy(dj = 1), song(4).copy(dj = 2))
        val aside = QueueRules.setAside(was, 0) { !it.queued }
        val with = was.take(2) + listOf(asked(20).copy(queued = false, dj = 3), asked(21).copy(queued = false, dj = 3))
        assertEquals("1 9 2 3 4", ids(QueueRules.withoutHandsFree(with, 0, aside)))
        assertEquals("1 9 20 2 3 4", ids(QueueRules.withoutHandsFree(with, 2, aside)))
    }
}
