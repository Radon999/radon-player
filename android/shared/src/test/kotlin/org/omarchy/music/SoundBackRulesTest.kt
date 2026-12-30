package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.SoundBackRules.Do

/** (9.2.4, the owner's) Hands-free with the car ignored: never the car's microphone, and the sound back after. */
class SoundBackRulesTest {
    private fun next(playing: Boolean = true, told: Boolean = true, sent: Boolean = false, linked: Boolean = false, busy: Boolean = false, missed: Int = 3, step: Int = 0) =
        SoundBackRules.next(playing, told, sent, linked, busy, missed, step)

    @Test fun silentHeadphonesAreBroughtBackAStepAtATime() {
        assertEquals("a song just starting", Do.WAIT, next(missed = 1))
        assertEquals(Do.ANEW, next())
        assertEquals("still nothing", Do.LINK, next(step = 1))
        assertEquals("and said if that didn't help", Do.SAY, next(step = 2))
        assertEquals("a link still open: closing it is the first thing", Do.LINK, next(linked = true))
    }

    @Test fun nothingIsTouchedWhenItIsHeardOrCannotBeTold() {
        assertEquals(Do.DONE, next(sent = true))
        assertEquals("brought back by the first try", Do.DONE, next(sent = true, missed = 0, step = 1))
        assertEquals("paused, or on the speaker", Do.DONE, next(playing = false))
        assertEquals("a phone that never says", Do.DONE, next(told = false))
        assertEquals("a call", Do.DONE, next(busy = true))
    }

    private val ignored = setOf("Truck")
    private val may = { n: String? -> BtIgnoreRules.mayPlayOn(n, true, true, ignored) { it == "Truck" } }

    @Test fun aLinkOnTheIgnoredCarIsSeen() {
        assertTrue(MicRules.wrongLink(listOf("Truck"), 0, may))
        assertTrue("by the name you gave it", MicRules.wrongLink(listOf("CAR-MMI 21", "Truck"), 0, may))
        assertFalse("the headphones'", MicRules.wrongLink(listOf("Buds"), 0, may))
        assertFalse("none open", MicRules.wrongLink(emptyList(), 0, may))
        assertFalse("a real call in the car is left alone", MicRules.wrongLink(listOf("Truck"), 2, may))
        assertFalse(MicRules.wrongLink(listOf("Truck"), 3, may))
    }

    @Test fun theHeadphonesByAnyOfTheirNames() {
        val there = listOf(listOf("Truck"), listOf("Watch"), listOf("WF-1000XM6", "my buds"))
        assertEquals(2, MicRules.askOf(there, listOf("my buds"), may))
        assertEquals(2, MicRules.askOf(there, listOf("WF-1000XM6"), may))
        assertEquals("never the car, even asked for by its other name", -1, MicRules.askOf(listOf(listOf("CAR-MMI 21", "Truck")), listOf("CAR-MMI 21"), may))
        assertEquals(-1, MicRules.askOf(there, listOf("Speaker"), may))
    }
}
