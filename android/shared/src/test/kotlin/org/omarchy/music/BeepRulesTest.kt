package org.omarchy.music

import org.junit.Assert.*
import org.junit.Test

class BeepRulesTest {
    @Test fun lengthAndLead() {
        for (rate in listOf(44100, 48000, 96000, 192000)) {
            val s = BeepRules.samples(BeepRules.LISTENING, rate, BeepRules.LEAD_MS)
            assertEquals(400.0, s.size * 1000.0 / rate, 0.1)
            val lead = rate * BeepRules.LEAD_MS / 1000
            assertTrue((0 until lead).all { s[it] == 0f })
            assertTrue("loud enough", s.maxOf { kotlin.math.abs(it) } in 0.75f..0.8f)
        }
    }

    @Test fun rightNoteAndNoClicks() {
        val rate = 48000
        val s = BeepRules.samples(BeepRules.LISTENING, rate)
        val ups = (1 until s.size).count { s[it - 1] < 0 && s[it] >= 0 }
        assertEquals(300.0, ups.toDouble(), 2.0)   // 1200 Hz for a quarter of a second
        assertEquals(0f, s.first(), 0.001f); assertEquals(0f, s.last(), 0.001f)
        val two = BeepRules.samples(BeepRules.DONE, rate)
        val gap = rate * 110 / 1000 until rate * 160 / 1000
        assertTrue(gap.all { two[it] == 0f })
        // no step bigger than the highest note makes by itself
        assertTrue((1 until two.size).all { kotlin.math.abs(two[it] - two[it - 1]) < 0.18f })
    }

    @Test fun theSongKeepsItsPlace() {
        assertEquals(5000, BeepRules.songFrames(0, 5000, false))
        assertEquals(5000, BeepRules.songFrames(5000, 19200, true))    // the beep's own frames aren't the song's
        assertEquals(5100, BeepRules.songFrames(5000, 100, false))     // on again from where it was
    }

    @Test fun pausedMusicIsNotWaitedFor() {
        assertFalse(BeepRules.stopMixing(true, 1000)); assertTrue(BeepRules.stopMixing(true, 4020))
        assertFalse(BeepRules.stopMixing(false, 40)); assertTrue(BeepRules.stopMixing(false, 80))
    }

    @Test fun ourOwnMuteIsNotTheVolume() {
        assertFalse(BeepRules.readVolume(quieted = true, known = true))
        assertTrue(BeepRules.readVolume(quieted = true, known = false))   // never at full by mistake
        assertTrue(BeepRules.readVolume(quieted = false, known = true))
    }
}
