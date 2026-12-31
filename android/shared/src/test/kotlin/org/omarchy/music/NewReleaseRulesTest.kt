package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** New releases, and the wake-up timer. */
class NewReleaseRulesTest {
    @Test fun theWakeUpTimerGoesOffOnceInItsMinutes() {
        assertEquals(450, WakeUpRules.minutes("7:30")); assertEquals(450, WakeUpRules.minutes(" 07.30 "))
        assertNull(WakeUpRules.minutes("25:00")); assertNull(WakeUpRules.minutes("seven"))
        assertTrue(WakeUpRules.due(true, 450, 450, 322, 321))
        assertTrue("the app was busy for two minutes", WakeUpRules.due(true, 450, 452, 322, 321))
        assertFalse("already went off today", WakeUpRules.due(true, 450, 451, 322, 322))
        assertFalse("too early", WakeUpRules.due(true, 450, 449, 322, 321))
        assertFalse("the app was opened long after: not then", WakeUpRules.due(true, 450, 470, 322, 321))
        assertFalse(WakeUpRules.due(false, 450, 450, 322, 321))
        assertEquals("7:05", WakeUpRules.shown(425))
    }

    @Test fun whyANewReleaseCantPlay() {
        val R = NewReleaseRules
        assertEquals("Couldn't play “Hollow” by June: it's listed on Deezer, where new releases are found, but isn't on YouTube Music yet. Signing in to Tidal (Settings) may find it",
            R.whyNot("Hollow", "June", listOf("YouTube Music"), emptyList(), tidalOff = true))
        assertEquals("Couldn't play “Hollow” by June: it's listed on Deezer, where new releases are found, but isn't on Tidal or YouTube Music yet",
            R.whyNot("Hollow", "June", listOf("Tidal", "YouTube Music"), emptyList(), tidalOff = false))
        assertEquals("Couldn't play “Hollow” by June: couldn't reach Tidal (timeout). Check your internet and try again",
            R.whyNot("Hollow", "June", emptyList(), listOf("Tidal (timeout)"), tidalOff = false))
    }

    @Test fun eachReleaseSaysWhereItPlaysFrom() {
        assertEquals("Tidal", NewReleaseRules.whereLabel("tidal"))
        assertEquals("YouTube Music", NewReleaseRules.whereLabel("ytm"))
        assertEquals("Deezer only: can't play yet", NewReleaseRules.whereLabel("none"))
        assertEquals("not looked up yet: nothing said", "", NewReleaseRules.whereLabel(null))
    }

    @Test fun whatTheBellHeldStaysOnTheTabs() {
        // (key, date) of the last month: one in both, one only the bell had, one too old for the tabs and one with no date
        val found = listOf("a" to "2026-12-20", "b" to "2026-12-05")
        val bell = listOf("c" to "2026-12-22", "a" to "2026-12-20", "d" to "2026-10-01", "e" to "")
        fun go(f: List<Pair<String, String>>, b: List<Pair<String, String>>) = NewReleaseRules.withBell(f, b, { it.first }, { it.second }, "2026-12-01").map { it.first }
        assertEquals(listOf("c", "a", "b"), go(found, bell))
        assertEquals(listOf("a", "b"), go(found, emptyList()))
    }
}
