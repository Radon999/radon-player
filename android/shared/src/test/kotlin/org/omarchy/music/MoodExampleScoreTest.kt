package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.2.13, the owner's) How much the app had right by itself before the examples. */
class MoodExampleScoreTest {
    private fun e(n: String, had: String, right: Boolean, should: String = "") =
        MoodExampleRules.Example(n, "Ambervane", had.split(";").filter { it.isNotEmpty() }, right, should.split(";").filter { it.isNotEmpty() }, 5)

    @Test fun theRatio() {
        val s = MoodExampleRules.score(listOf(e("a", "Happy;Groovy", true), e("b", "Happy;Energetic", false, "Sad;Energetic"),
            e("c", "Calm", false, "Energetic"), e("d", "Dreamy", false)))
        assertEquals(4, s.all); assertEquals(1, s.right); assertEquals(3, s.changed); assertEquals(25, s.percent)
        assertEquals("b kept one of its moods", 1, s.partly)
        assertEquals("3 of the 6 moods it gave", 50, s.moodPercent)
        assertEquals(0, MoodExampleRules.score(emptyList()).percent)
    }

    @Test fun hundredOnlyWhenAllAre() {
        assertEquals(99, MoodExampleRules.percentOf(999, 1000)); assertEquals(1, MoodExampleRules.percentOf(1, 1000))
        assertEquals(100, MoodExampleRules.percentOf(7, 7)); assertEquals(0, MoodExampleRules.percentOf(0, 7))
    }

    @Test fun whatEachSays() {
        assertEquals("Right already: Happy, Groovy", MoodExampleRules.verdictLine(e("a", "Happy;Groovy", true)))
        assertEquals("The app said Calm → changed to Energetic", MoodExampleRules.verdictLine(e("c", "Calm", false, "Energetic")))
        assertEquals("The app said Dreamy → marked wrong", MoodExampleRules.verdictLine(e("d", "Dreamy", false)))
    }

    private val song = Track("score-a", "file", "Marrow Lane", "Ambervane", "Low Tide", 200.0)

    @Test fun aSongYouChangedIsNeverTheAppsOwn() {
        val first = MoodExampleRules.marked(song, null, listOf("Calm"), listOf("Sad"), 1)
        assertFalse(first.right); assertEquals(listOf("Calm"), first.had)
        val later = MoodExampleRules.marked(song, first, listOf("Sad"), listOf("Sad"), 2)
        assertFalse("marked right with your own moods on it", later.right)
        assertEquals(listOf("Calm"), later.had); assertEquals(listOf("Sad"), later.should); assertEquals(2L, later.at)
        assertEquals("changed again: what the app first said", listOf("Calm"), MoodExampleRules.marked(song, later, listOf("Sad"), listOf("Happy"), 3).had)
        assertTrue("put back to what the app said", MoodExampleRules.marked(song, later, listOf("Sad"), listOf("Calm"), 3).right)
    }

    @Test fun otherwiseAsItIsNow() {
        assertTrue(MoodExampleRules.marked(song, null, listOf("Calm"), listOf("Calm"), 1).right)
        val scannedAgain = e("x", "Calm", false, "Sad")
        assertEquals("its moods are the app's own again", listOf("Happy"), MoodExampleRules.marked(song, scannedAgain, listOf("Happy"), listOf("Happy"), 2).had)
    }

    /** The examples that come with the app: every one says what the app had, so the ratio is of all of them. */
    @Test fun theBaseApps() {
        val l = MoodExampleRules.shipped(""); val s = MoodExampleRules.score(l)
        println("BASE $s ${s.percent}% moods ${s.moodPercent}%")
        assertTrue(l.size > 1000 && l.none { it.had.isEmpty() }); assertTrue(s.percent in 20..70)
    }
}
