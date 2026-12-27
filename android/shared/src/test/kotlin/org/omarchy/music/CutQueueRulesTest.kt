package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutQueueRulesTest {
    private val R = CutQueueRules
    private fun i(t: String, a: String = "A") = LyricsQueueRules.Item(t, a, "id-$t", "file", "Album")

    @Test fun songsGoOnOnceAndTheListIsKeptAsText() {
        val (now, new) = R.added(emptyList(), listOf(i("One"), i("Two"), i("One")))
        assertEquals(2, new)
        val (again, more) = R.added(now, listOf(i("Two"), i("Three")))
        assertEquals(1, more)
        assertEquals(listOf("One", "Two", "Three"), again.map { it.title })
        assertEquals(again, R.parse(R.write(again)))
        assertTrue(R.parse("").isEmpty())
        assertTrue("its own setting, apart from the lyrics list", R.PREF != LyricsQueueRules.PREF)
    }

    @Test fun whatIsSaidWhenSongsArePutOn() {
        assertEquals("1 song put in Queued song cuts (Utilities)", R.addedText(1, 0))
        assertEquals("3 songs put in Queued song cuts (Utilities)", R.addedText(3, 0))
        assertEquals("Already in Queued song cuts", R.addedText(0, 0))
        assertEquals("Only files of yours can be cut: this one is streamed", R.addedText(0, 1))
        assertEquals("Only files of yours can be cut: these are streamed", R.addedText(0, 4))
        assertEquals("2 songs put in Queued song cuts (Utilities) (1 left out: only files of yours can be cut)", R.addedText(2, 1))
    }

    @Test fun cutsAndSeparatesAreToldApart() {
        assertEquals("This song can't be cut: the file is read-only", R.addedText(0, 0, files = 1, why = "the file is read-only"))
        assertEquals("None of these can be cut: ${R.KIND}; the rest are streamed", R.addedText(0, 2, files = 1, why = R.KIND))
        assertEquals("1 song put in Queued song cuts (Utilities) (1 left out: ${R.KIND})", R.addedText(1, 0, files = 1, why = R.KIND))
        assertEquals("2 songs put in Queued song cuts (Utilities), to separate", R.addedText(2, 0, separate = true))
        assertTrue(R.shows("all", true) && R.shows("all", false))
        assertTrue(R.shows("cut", false) && !R.shows("cut", true))
        assertTrue(R.shows("separate", true) && !R.shows("separate", false))
        assertTrue(R.ask(1).startsWith("Queue this song to cut")); assertTrue(R.ask(3).startsWith("Queue these 3 songs"))
        assertTrue(R.SEPARATE != R.PREF)
    }

    @Test fun aRowSaysHowLongOrWhyNot() {
        assertEquals("Noah Kahan · 3:25 long · to cut", R.rowText("Noah Kahan", 205.4, canCut = true, yours = true))
        assertEquals("Coldplay · 6:16 long · to separate", R.rowText("Coldplay", 376.0, canCut = true, yours = true, separate = true))
        assertEquals("A · this kind of file can't be cut on this device", R.rowText("A", 200.0, canCut = false, yours = true))
        assertEquals("A · not among your songs on this device", R.rowText("A", 0.0, canCut = false, yours = false))
    }
}
