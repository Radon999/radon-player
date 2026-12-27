package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.MoodExampleWarnRules as R

/** (9.1.6, the owner's) The warning that more than 50 songs aren't a mood example yet. */
class MoodExampleWarnTest {
    @Test fun itWarnsPastFiftyOnceADay() {
        assertFalse("fifty is fine", R.due(true, 50, "", "2027-01-02"))
        assertTrue(R.due(true, 51, "", "2027-01-02"))
        assertFalse("said today already", R.due(true, 60, "2027-01-02", "2027-01-02"))
        assertTrue("still too many the next day", R.due(true, 60, "2027-01-02", "2027-01-03"))
        assertFalse("off", R.due(false, 3000, "", "2027-01-02"))
    }

    @Test fun goingOverAgainIsSaidAtOnce() {
        val day = R.dayAfter(51, "", warned = true, today = "2027-01-02")
        assertEquals("2027-01-02", day)
        assertEquals("kept while there are too many", day, R.dayAfter(55, day, warned = false, today = "2027-01-02"))
        val after = R.dayAfter(50, day, warned = false, today = "2027-01-02")
        assertEquals("", after)
        assertTrue("the same day", R.due(true, 51, after, "2027-01-02"))
    }

    @Test fun theSwitchSyncsAndTheDayStaysHere() {
        assertTrue(SyncRules.prefSyncs(R.PREF))
        assertFalse(SyncRules.prefSyncs(R.DAY))
    }

    @Test fun whatItSays() {
        assertEquals("1,204 songs without a mood example", R.note(1204).first)
        assertEquals("On. 1 song isn't a mood example yet", R.line(true, 1))
        assertEquals("On. 50 songs aren't a mood example yet", R.line(true, 50))
        assertEquals("On. 51 songs aren't a mood example yet, more than 50", R.line(true, 51))
        assertEquals("On. Every song of yours is a mood example", R.line(true, 0))
        assertTrue(R.line(false, null).startsWith("Off."))
    }
}
