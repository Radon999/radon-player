package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsQueueRulesTest {
    private val R = LyricsQueueRules

    @Test fun aSongGoesOnTheListOnceAndKeepsItsPlace() {
        val a = LyricsQueueRules.Item("High and Dry", "Radiohead", "t1", "tidal", "The Bends")
        val (one, n1) = R.added(emptyList(), listOf(a))
        assertEquals(1, n1)
        val (two, n2) = R.added(one, listOf(LyricsQueueRules.Item("High And Dry", "Radiohead"), LyricsQueueRules.Item("Creep", "Radiohead")))
        assertEquals("the one there already isn't added again", 1, n2)
        assertEquals(listOf("High and Dry", "Creep"), two.map { it.title })
    }

    @Test fun theListIsKeptAsTextAndReadBack() {
        val list = listOf(LyricsQueueRules.Item("A\tB", "X", "id1", "file", "Al"), LyricsQueueRules.Item("C", "Y"))
        val back = R.parse(R.write(list))
        assertEquals(listOf("A B", "C"), back.map { it.title })
        assertEquals("id1", back[0].id); assertEquals("file", back[0].source); assertEquals("Al", back[0].album)
        assertEquals(emptyList<LyricsQueueRules.Item>(), R.parse(""))
    }

    @Test fun itSaysWhatWasAddedAndWhatASongHas() {
        assertEquals("Already in Queued lyrics edits", R.addedText(0))
        assertEquals("1 song put in Queued lyrics edits (Utilities)", R.addedText(1))
        assertEquals("12 songs put in Queued lyrics edits (Utilities)", R.addedText(12))
        assertEquals("timed lyrics (LRCLIB)", R.has(true, true, "LRCLIB"))
        assertEquals("words, not timed (you)", R.has(false, true, "you"))
        assertEquals("no lyrics", R.has(false, false, ""))
    }
}
