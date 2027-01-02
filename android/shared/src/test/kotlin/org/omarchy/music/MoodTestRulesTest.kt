package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.2.14) The latest test's numbers: every mood once, and the ten together what the ten are. */
class MoodTestRulesTest {
    private val t = MoodTestRules.LATEST

    @Test fun everyMoodOnce() {
        assertEquals(MoodRules.ALL.toSet(), t.rows.map { it.mood }.toSet()); assertEquals(MoodRules.ALL.size, t.rows.size)
        assertTrue((t.rows + t.all + t.exact).all { it.before in 0..100 && it.now in 0..100 })
    }

    @Test fun allTenIsTheirAverage() {
        assertEquals(t.rows.map { it.now }.average(), t.all.now.toDouble(), 1.0)
        assertEquals(t.rows.map { it.before }.average(), t.all.before.toDouble(), 1.0)
    }

    @Test fun theBestFirst() {
        assertEquals("Focus", t.best.first().mood); assertEquals("Bittersweet", t.best.last().mood)
        assertEquals("was 33%", MoodTestRules.was(t.best.last()))
        assertEquals("same as before", MoodTestRules.was(t.rows.first { it.mood == "Friendship" }))
    }
}
