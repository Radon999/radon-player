package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepReadyRulesTest {
    private val hour = 60 * 60 * 1000L
    private fun fg(pausedFor: Long?, always: Boolean, hasSong: Boolean = true) = KeepReadyRules.foreground(false, hasSong, false, pausedFor, always)

    @Test fun offItLetsGoAfterTenMinutesAsBefore() {
        assertTrue(fg(9 * 60_000L, false))
        assertFalse(fg(11 * 60_000L, false))
        assertFalse("never paused yet", fg(null, false))
    }

    @Test fun onItStaysHoweverLongItsPaused() {
        assertTrue(fg(11 * 60_000L, true))
        assertTrue(fg(12 * hour, true))
        assertTrue(fg(null, true))
        assertFalse("no song: nothing to show", fg(hour, true, hasSong = false))
    }

    @Test fun playingIsAlwaysInTheForeground() = assertTrue(KeepReadyRules.foreground(true, true, true, null, false))

    @Test fun theButtons() {
        assertEquals("resume", KeepReadyRules.button(126)); assertEquals("resume", KeepReadyRules.button(85)); assertEquals("resume", KeepReadyRules.button(79))
        assertEquals("next", KeepReadyRules.button(87)); assertEquals("prev", KeepReadyRules.button(88))
        assertEquals("Pause starts nothing", null, KeepReadyRules.button(127))
    }
}
