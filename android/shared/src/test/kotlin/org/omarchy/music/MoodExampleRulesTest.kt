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
        // every mood gets its share: each mood the shipped ones teach is there
        val lines = text.lines().filter { it.startsWith("- ") }
        val taught = shipped.flatMap { r.moodsTaught(it) }.toSet()
        for (m in taught) assertTrue("$m missing", shipped.any { e -> m in r.moodsTaught(e) && r.aiLine(e) in lines })
        assertTrue(text.contains("(right)") && text.contains("(not "))
        assertEquals("", r.forAi(emptyList(), emptyList()))
        assertTrue(text.lines().count { it.startsWith("- ") } <= MoodExampleRules.AI_MAX)
        // a fetched file with fewer lines than the app's own copy (an old one) isn't used
        assertEquals(shipped.size, r.shipped("x\ty\tCalm\tright\t\t1").size)
    }

    @Test fun yoursPutInTheBaseAppMoveThere() {
        val mine = MoodExampleRules.Example("Fog", "Radiohead", listOf("Happy"), false, listOf("Bittersweet"), 1_800_000_000_123)
        val other = MoodExampleRules.Example("Bubbly", "Colbie Caillat", listOf("Happy"), true, at = 1_800_000_000_456)
        // the same song in the base app, but from another moment (someone else's, or an older one): still yours
        val base = listOf(mine.copy(at = 1_700_000_000_000))
        assertEquals(listOf(mine, other), r.yours(listOf(mine, other), base))
        // put in the base app as it was (the owner's own, sent in): it moves out of yours
        val base2 = listOf(mine)
        assertEquals(listOf(other), r.yours(listOf(mine, other), base2))
        // through the file's lines too
        assertEquals(listOf(other), r.yours(listOf(mine, other), r.all(r.line(mine))))
    }

    @Test fun theCreatorMovesThemByHand() {
        assertTrue(!r.isCreator("")); assertTrue(!r.isCreator("password"))
        val mine = MoodExampleRules.Example("Fog", "Radiohead", listOf("Happy"), false, listOf("Bittersweet"), 1_800_000_000_123)
        val shipped = r.all(MoodExamplesShipped.TEXT)
        val other = MoodExampleRules.Example("Some New Song", "Someone", listOf("Calm"), true, at = 1_800_000_000_789)
        // Fog is in the shipped ones already (marked at another moment): moved by hand, it still leaves yours
        val base = r.baseWith(shipped, r.add("", listOf(mine, other)))
        assertEquals(shipped.size + 2, base.size)
        assertEquals(emptyList<MoodExampleRules.Example>(), r.yours(listOf(mine, other), base))
        // moved again (twice pressed): counted once
        assertEquals(base.size, r.baseWith(shipped, r.add(r.add("", listOf(mine, other)), listOf(mine, other))).size)
        assertTrue(MoodExampleRules.MOVED in SyncRules.LINE_SWITCHES)
    }

    @Test fun anExampleCarriesWhatItsWordsAreAbout() {
        val e = MoodExampleRules.Example("The Porch Song", "Surfaces", listOf("Happy", "Calm"), true, at = 5, words = "Living at your own pace.")
        assertEquals(e, r.parse(r.line(e)))
        assertEquals("- The Porch Song by Surfaces: Happy, Calm (right). Words: Living at your own pace.", r.aiLine(e))
        // without words: the line as before (6 columns), read by older apps the same
        val bare = e.copy(words = "")
        assertEquals(5, r.line(bare).count { it == '\t' })
        assertEquals("- The Porch Song by Surfaces: Happy, Calm (right)", r.aiLine(bare))
        // yours get theirs from the app's reading; ones with words keep them
        val got = r.withWords(listOf(bare, e.copy(title = "Sunday Best", words = "Feeling good."))) { "From the app." }
        assertEquals(listOf("From the app.", "Feeling good."), got.map { it.words })
        // the base app's carry theirs
        assertTrue(r.all(MoodExamplesShipped.TEXT).count { it.words.isNotBlank() } >= 300)
    }

    @Test fun theNewestAllOneMoodDontCrowdOutTheRest() {
        val happy = (1..300).map { MoodExampleRules.Example("Happy $it", "A", listOf("Happy"), true, at = 1000L + it) }
        val sad = (1..20).map { MoodExampleRules.Example("Sad $it", "B", listOf("Sad"), true, at = it.toLong()) }
        val calm = (1..20).map { MoodExampleRules.Example("Calm $it", "C", listOf("Calm"), true, at = it.toLong()) }
        val lines = r.forAi(emptyList(), happy + sad + calm).lines().filter { it.startsWith("- ") }
        assertEquals(MoodExampleRules.AI_MAX, lines.size)
        assertEquals(20, lines.count { it.startsWith("- Sad ") })
        assertEquals(20, lines.count { it.startsWith("- Calm ") })
        // the newest Happy ones first
        assertTrue("- Happy 300 by A: Happy (right)" in lines)
        // each song once, even with two moods
        val both = MoodExampleRules.Example("Both", "D", listOf("Happy", "Calm"), true, at = 5000)
        assertEquals(1, r.forAi(emptyList(), listOf(both)).lines().count { it.startsWith("- Both") })
    }
}
