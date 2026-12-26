package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.57) Reading your scrobbles again: two weeks back once a day, a day back in between. */
class ScrobbleReadRulesTest {
    private val day = 86_400L
    private val start = 1_000_000L
    private val now = start + 100 * day

    @Test fun theFirstReadTakesThePeriodFromItsStart() {
        assertTrue(ScrobbleReadRules.deep(until = 0, deep = 0, end = now))
        assertEquals(start, ScrobbleReadRules.from(start, until = 0, deep = 0, end = now))
    }

    @Test fun tenMinutesLaterOnlyTheLastDayIsAskedFor() {
        val until = now - 600
        assertFalse(ScrobbleReadRules.deep(until, deep = now - 3_600, end = now))
        assertEquals(until - day, ScrobbleReadRules.from(start, until, deep = now - 3_600, end = now))
    }

    @Test fun onceADayTheTwoWeeksAreReadAgain() {
        val until = now - 600
        assertTrue(ScrobbleReadRules.deep(until, deep = now - day, end = now))
        assertEquals(until - 14 * day, ScrobbleReadRules.from(start, until, deep = now - day, end = now))
        // files kept from before this version (no full read noted): a full read the first time
        assertEquals(until - 14 * day, ScrobbleReadRules.from(start, until, deep = 0, end = now))
    }

    @Test fun neverBeforeThePeriodsStart() = assertEquals(start, ScrobbleReadRules.from(start, until = start + 3_600, deep = 0, end = start + 7_200))
}
