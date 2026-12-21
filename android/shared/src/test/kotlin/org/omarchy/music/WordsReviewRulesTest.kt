package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordsReviewRulesTest {
    private val r = WordsReviewRules
    private val c = WordsReviewRules.Change("C:/m/a.flac", "The Porch Song", "Surfaces", "Happy;0.9;by=ai", "Happy;Energetic", "Happy;Calm")

    @Test fun keptAndReadBack() {
        assertEquals(listOf(c), r.parse(r.text(listOf(c))))
        assertEquals(emptyList<WordsReviewRules.Change>(), r.parse(""))
        assertEquals(emptyList<WordsReviewRules.Change>(), r.parse("not json"))
    }
    @Test fun aNewerReadingTakesTheSongsPlace() {
        val again = c.copy(now = "Sad;Calm")
        assertEquals(listOf(again), r.add(listOf(c), again))
    }
    @Test fun onlyRealDifferencesCount() {
        assertTrue(!r.differs("Happy;Calm", "Calm;Happy"))
        assertTrue(r.differs("Happy;Energetic", "Happy;Calm"))
    }
    @Test fun saidPlainly() {
        assertEquals("Happy, Energetic → Happy, Calm", r.line(c))
        assertEquals("no mood → Sad", r.line(c.copy(was = "", now = "Sad")))
        assertTrue(r.ask(120, "Claude Haiku 5.5", "about 3¢").startsWith("Read the words of 120 songs again with Claude Haiku 5.5"))
    }
    @Test fun theCostBeforeItStarts() {
        val opus = AiModelRules.ALL.first { it.id == "best" }
        assertEquals("about \$52.00", AiModelRules.cost(opus, 4000))
        assertEquals("about 13¢", AiModelRules.cost(opus, 10))
        assertEquals("under 1¢", AiModelRules.cost(AiModelRules.DEFAULT, 10))
    }
}
