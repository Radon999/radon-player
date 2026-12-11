package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.MonoRules.State

class MonoRulesTest {
    @Test fun offWhenNotAskedFor() = assertEquals(State.OFF, MonoRules.state(false, true, 0, 60_000))
    @Test fun notJudgedWhilePausedOrJustStarted() {
        assertEquals(State.WAITING, MonoRules.state(true, false, Long.MAX_VALUE, 0))
        assertEquals(State.WAITING, MonoRules.state(true, true, Long.MAX_VALUE, 1500))
    }
    @Test fun mixingWhenItWasJustMixed() = assertEquals(State.MIXING, MonoRules.state(true, true, 300, 60_000))
    @Test fun saidWhenMusicPlaysAndNothingIsMixed() {
        assertEquals(State.NOT_MIXING, MonoRules.state(true, true, 30_000, 60_000))
        assertEquals(State.NOT_MIXING, MonoRules.state(true, true, Long.MAX_VALUE, 60_000))
    }
    @Test fun theReasonIsTheFirstThatApplies() {
        assertTrue("cast" in MonoRules.why(true, 2, true, true))
        assertTrue("DAC" in MonoRules.why(true, 2, true, false))
        assertTrue("bit-perfect" in MonoRules.why(true, 2, false, false))
        assertTrue("mono already" in MonoRules.why(false, 1, false, false))
        assertTrue("6 channels" in MonoRules.why(false, 6, false, false))
        assertTrue("isn't passing" in MonoRules.why(false, 2, false, false))
    }
    @Test fun whatSettingsSays() {
        assertEquals("", MonoRules.said(State.OFF, "x"))
        assertTrue("being mixed" in MonoRules.said(State.MIXING, "x"))
        assertTrue("NOT WORKING right now: x" in MonoRules.said(State.NOT_MIXING, "x"))
    }
    @Test fun autoMonoGoesByWhereTheMusicPlays() {
        val both = listOf("WF-1000XM5", "Chevrolet MyLink")
        // the earbuds and the car connected, the music on the car: off
        assertEquals(false, MonoRules.autoOn(true, "WF-1000XM5", both, "Chevrolet MyLink"))
        assertEquals(false, MonoRules.autoOn(true, "WF-1000XM5", both, "Chevrolet Colorado · Android Auto"))
        // the sound moves to the earbuds (or is kept on them): on
        assertEquals(true, MonoRules.autoOn(true, "WF-1000XM5", both, "WF-1000XM5 "))
        assertEquals(true, MonoRules.autoOn(true, "WF-1000XM5", listOf("WF-1000XM5"), "WF-1000XM5"))
        // not connected, switched off, or nothing picked: off
        assertEquals(false, MonoRules.autoOn(true, "WF-1000XM5", listOf("Chevrolet MyLink"), "Chevrolet MyLink"))
        assertEquals(false, MonoRules.autoOn(false, "WF-1000XM5", both, "WF-1000XM5"))
        assertEquals(false, MonoRules.autoOn(true, "", both, "WF-1000XM5"))
        // where the music plays can't be told: connected has to do
        assertEquals(true, MonoRules.autoOn(true, "WF-1000XM5", both, null))
    }
}
