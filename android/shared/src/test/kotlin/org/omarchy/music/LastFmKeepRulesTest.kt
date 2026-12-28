package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.LastFmKeepRules as R

class LastFmKeepRulesTest {
    @Test fun outOfReachOnlyForAWhile() {
        assertFalse("never failed", R.away(0, 0, 1000))
        assertTrue(R.away(1000, 0, 1000)); assertTrue(R.away(1000, 900, 1119))
        assertFalse("asked again after two minutes", R.away(1000, 900, 1120))
        assertFalse("it answered since", R.away(1000, 1005, 1010))
        assertFalse("the clock was set back", R.away(1000, 0, 500))
    }

    @Test fun answersAreKeptAMonthAndNothingADay() {
        assertTrue(R.fresh(1000, 1000 + 29 * 86_400L, empty = false)); assertFalse(R.fresh(1000, 1000 + 30 * 86_400L, empty = false))
        assertTrue(R.fresh(1000, 1000 + 86_399L, empty = true)); assertFalse(R.fresh(1000, 1000 + 86_400L, empty = true))
        assertFalse(R.fresh(0, 10, empty = false))
    }

    @Test fun aKeptYearsFile() {
        assertEquals(2024, R.yearOf("me-2024.json", "me")); assertEquals(null, R.yearOf("me-profile.json", "me"))
        assertEquals(null, R.yearOf("me-2-2024.json", "me")); assertEquals(null, R.yearOf("you-2024.json", "me")); assertEquals(null, R.yearOf("tags.json", "me"))
    }
}
