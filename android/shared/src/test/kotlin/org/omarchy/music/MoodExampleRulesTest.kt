package org.omarchy.music

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
        val file = File("../../docs/mood-examples.tsv").takeIf { it.exists() } ?: File("../docs/mood-examples.tsv")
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

    @Test fun sixteenForEachOfTenMoods() {
        val moods = listOf("Happy", "Sad", "Energetic", "Calm", "Bittersweet", "Groovy", "Dreamy", "Focus", "Romantic", "Friendship")
        val all = moods.flatMap { m -> (1..30).map { MoodExampleRules.Example("$m $it", "Artist $it", listOf(m), true, at = it.toLong(), words = "$m theme number$it") } }
        val lines = r.forAi(emptyList(), all).lines().filter { it.startsWith("- ") }
        assertEquals(160, lines.size)
        for (m in moods) assertEquals(m, 16, lines.count { it.startsWith("- $m ") })
    }

    @Test fun aMoodsSongsAreAboutDifferentThings() {
        val moods = listOf("Happy", "Sad", "Energetic", "Calm", "Bittersweet", "Groovy", "Dreamy", "Focus", "Romantic", "Friendship")
        val others = moods.drop(1).flatMap { m -> (1..20).map { MoodExampleRules.Example("$m $it", "X$it", listOf(m), true, at = it.toLong()) } }
        // the 20 newest Happy ones all about living at your own pace; 10 older ones each about something else
        val same = (1..20).map { MoodExampleRules.Example("Pace $it", "Surfaces", listOf("Happy"), true, at = 1000L + it, words = "Living at your own pace.") }
        val themes = listOf("Summer road trip with friends", "Dancing all night at a party", "Falling in love on a sunny day",
            "Getting past hard times and feeling fine", "Being yourself whatever people say", "A lazy Sunday morning",
            "Hope and faith after a breakup", "Cruising downtown keeping your shine", "Campfire where problems disappear",
            "Celebrating a big win with family")
        val varied = themes.mapIndexed { i, w -> MoodExampleRules.Example("Varied $i", "Band $i", listOf("Happy"), true, at = 100L + i, words = w) }
        val lines = r.forAi(emptyList(), others + same + varied).lines().filter { it.startsWith("- ") }
        val happy = lines.filter { it.startsWith("- Pace ") || it.startsWith("- Varied ") }
        assertEquals(16, happy.size)
        // every song about something else is in, and only a few of the ones all about the same thing
        assertEquals(10, happy.count { it.startsWith("- Varied ") })
        assertEquals(6, happy.count { it.startsWith("- Pace ") })
    }

    @Test fun songsMostLikeThisOne() {
        val ex = listOf(
            MoodExampleRules.Example("Sunday Best", "Surfaces", listOf("Happy"), true, at = 1, words = "Feeling good and leaving worries behind on a sunny day."),
            MoodExampleRules.Example("Good Day", "Surfaces", listOf("Happy"), true, at = 2, words = "A lazy sunny day outside with someone you love."),
            MoodExampleRules.Example("Shine On Top", "Surfaces", listOf("Happy", "Energetic"), true, at = 3, words = "Cruising and keeping your shine."),
            MoodExampleRules.Example("Exhausted", "Someone", listOf("Sad"), true, at = 4, words = "Tired of fighting, worn down by grief and loneliness."),
            MoodExampleRules.Example("Heat Waves", "Glass Animals", listOf("Bittersweet"), true, at = 5, words = "Missing someone who is gone, summer heat and memories."),
            MoodExampleRules.Example("The Porch Song", "Surfaces", listOf("Happy", "Calm"), true, at = 6, words = "Living at your own pace."))
        val lyrics = "I miss you since you're gone, summer heat, all these memories, sunny day without you, worn down and lonely"
        val got = r.closest("The Porch Song", "Surfaces", lyrics, ex)
        // never the song itself; theme matches first; at most 2 by the same artist
        assertTrue(got.none { it.title == "The Porch Song" })
        assertEquals("Heat Waves", got.first().title)
        assertTrue(got.any { it.title == "Exhausted" })
        assertTrue(got.count { it.artist == "Surfaces" } <= MoodExampleRules.CLOSE_SAME_ARTIST)
        assertTrue(got.size <= MoodExampleRules.CLOSE_MAX)
        // nothing alike and no artist in common: nothing added
        assertEquals(emptyList<MoodExampleRules.Example>(), r.closest("X", "Nobody", "la la la", ex))
        assertEquals("", r.closeText(emptyList()))
        assertTrue(r.closeText(got).contains("NOT necessarily in mood"))
    }

    /** (9.1.2) Examples moved between the phone and the PC: both devices' kept, the newest of a song on both. */
    @Test fun movedToTheOtherDevice() {
        val pcOnly = MoodExampleRules.Example("One", "A", listOf("Sad"), true, at = 1)
        val older = MoodExampleRules.Example("Two", "B", listOf("Sad"), true, at = 2)
        val newer = MoodExampleRules.Example("Two", "B", listOf("Sad"), false, listOf("Calm"), 5)
        val phoneOnly = MoodExampleRules.Example("Three", "C", listOf("Happy"), true, at = 4)
        val pc = r.add("", listOf(pcOnly, older)); val phone = r.add("", listOf(newer, phoneOnly))
        val after = r.together(pc, phone)
        assertEquals(listOf(newer, phoneOnly, pcOnly), r.all(after))
        assertEquals(setOf(newer, phoneOnly), r.came(pc, after).toSet())
        assertEquals("the same whichever way", r.all(after), r.all(r.together(phone, pc)))
        // moved again: nothing new; and an older one never goes over a newer one
        assertTrue(r.came(after, r.together(after, phone)).isEmpty())
        assertTrue(r.came(phone, r.together(phone, r.line(older))).isEmpty())
        assertEquals(pc.lines().toSet(), r.together(pc, "").lines().toSet())
        assertEquals("2 mood examples moved to the PC (69 examples there now). They're kept here too", r.moved(2, 69, "the PC"))
        assertEquals("the PC already had all of these mood examples (1 example there now)", r.moved(0, 1, "the PC"))
    }
}
