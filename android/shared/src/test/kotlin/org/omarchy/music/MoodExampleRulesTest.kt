package org.omarchy.music

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class MoodExampleRulesTest {
    private val r = MoodExampleRules

    @Test fun aLineGoesAndComesBack() {
        val e = MoodExampleRules.Example("Banana Bread", "Cavetown", listOf("Bittersweet", "Calm"), false, listOf("Sad", "Calm"), 5)
        assertEquals(e, r.parse(r.line(e)))
        assertEquals(listOf("Bittersweet"), e.wrongOnes)
        assertEquals(listOf("Sad"), e.missing)
        val ok = MoodExampleRules.Example("The Lotto", "Ingrid Michaelson", listOf("Happy", "Groovy"), true, at = 6)
        assertEquals(ok, r.parse(r.line(ok)))
        assertTrue(ok.wrongOnes.isEmpty())
    }

    @Test fun aSongMarkedAgainKeepsTheNewest() {
        val old = MoodExampleRules.Example("Clouds", "NF", listOf("Sad"), false, listOf("Bittersweet"), 1)
        val new = MoodExampleRules.Example("Clouds", "NF", listOf("Bittersweet"), true, at = 2)
        val text = r.add(r.add("", listOf(old)), listOf(new))
        assertEquals(listOf(new), r.all(text))
        // Two devices' lines merged (Sync): the newer one counts, whichever comes first
        assertEquals(listOf(new), r.all(r.line(new) + "\n" + r.line(old)))
        assertEquals(1 to 0, r.counts(r.all(text)))
        assertEquals("", r.remove(text, new.key))
    }

    @Test fun tabsAndBrokenLinesDontBreakIt() {
        val e = MoodExampleRules.Example("A\tB", "C\nD", listOf("Calm"), true, at = 3)
        val back = r.parse(r.line(e))!!
        assertEquals("A B", back.title); assertEquals("C D", back.artist)
        assertEquals(emptyList<MoodExampleRules.Example>(), r.all("nonsense\n\tx\ty\tz\nA\tB\tCalm\tmaybe"))
    }

    @Test fun theyGoAcrossWithSync() = assertTrue(MoodExampleRules.PREF in SyncRules.LINE_SWITCHES)

    @Test fun theShippedCopyMatchesTheFile() {
        val file = java.io.File("../../docs/mood-examples.tsv").takeIf { it.exists() } ?: java.io.File("../docs/mood-examples.tsv")
        assertEquals(file.readText(), MoodExamplesShipped.TEXT)
        assertTrue(r.all(MoodExamplesShipped.TEXT).size >= 80)
    }

    @Test fun theAiReadsThemYoursFirst() {
        val shipped = r.all(MoodExamplesShipped.TEXT)
        val mine = listOf(MoodExampleRules.Example("better", "Cavetown", listOf("Sad"), true, at = 9))
        val text = r.forAi(mine, shipped)
        assertTrue("- better by Cavetown: Sad (right)" in text)
        // the shipped one for the same song gives way
        assertTrue(!text.contains("better by Cavetown: Sad (not Bittersweet)"))
        assertTrue("- Banana Bread by Cavetown: Sad (not Bittersweet)" in text)
        assertTrue("- Rocks by Imagine Dragons: not Focus" in text)
        assertEquals("", r.forAi(emptyList(), emptyList()))
        assertTrue(text.lines().count { it.startsWith("- ") } <= MoodExampleRules.AI_MAX)
        // a fetched file with fewer lines than the app's own copy (an old one) isn't used
        assertEquals(shipped.size, r.shipped("x\ty\tCalm\tright\t\t1").size)
    }
}
