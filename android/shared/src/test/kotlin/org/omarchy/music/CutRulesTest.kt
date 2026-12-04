package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cut: what the screen lets you set, what it says, where the silence is, and timed lyrics after a cut. */
class CutRulesTest {
    @Test fun theQuestionIsAskedInTheOwnersWords() {
        assertEquals("Are you sure you want to cut this track? It is permanent. You will not be able to get the time cut back. " +
            "Make sure to only cut parts of the song out that are silent or unwanted in the track.", CutRules.CONFIRM)
    }

    @Test fun thePartKeptStaysInsideTheSongAndIsNeverNothing() {
        assertEquals(0.0 to 130.0, CutRules.bounds(0.0, 130.0, 180.0))
        assertEquals(0.0 to 180.0, CutRules.bounds(-3.0, 500.0, 180.0))
        // the end pulled before the start: five seconds stay
        assertEquals(60.0 to 65.0, CutRules.bounds(60.0, 20.0, 180.0, "end"))
        assertEquals(15.0 to 20.0, CutRules.bounds(60.0, 20.0, 180.0, "start"))
        assertEquals(175.0 to 180.0, CutRules.bounds(178.0, 179.0, 180.0, "end"))
        assertEquals(0.0 to 5.0, CutRules.bounds(1.0, 2.0, 180.0, "start"))
        assertEquals(0.0 to 3.0, CutRules.bounds(1.0, 2.0, 3.0))   // a song shorter than that: all of it
        assertEquals(0.0 to 0.0, CutRules.bounds(1.0, 2.0, 0.0))
    }

    @Test fun whatItWouldDoInWords() {
        assertTrue(!CutRules.cuts(0.0, 180.0, 180.0)); assertTrue(!CutRules.cuts(0.05, 179.95, 180.0))
        assertTrue(CutRules.summary(0.0, 180.0, 180.0).startsWith("Nothing is cut yet"))
        assertEquals("Takes 50.0 seconds off the end. The song will be 2:10 long.", CutRules.summary(0.0, 130.0, 180.0))
        assertEquals("Takes 2.5 seconds off the start and 1:30 off the end. The song will be 27.5 seconds long.", CutRules.summary(2.5, 30.0, 120.0))
        assertEquals("2:10.0", CutRules.clock(130.0)); assertEquals("0:07.4", CutRules.clock(7.44)); assertEquals("0:00.0", CutRules.clock(-1.0))
    }

    @Test fun theSilenceAtEachEndIsFound() {
        val rate = 1000
        // half a second of nothing, eight seconds of sound, fifty of nothing (with a hiss far too quiet to hear)
        val s = FloatArray(58_500) { i -> if (i in 500 until 8500) (if (i % 2 == 0) 0.3f else -0.3f) else if (i % 3 == 0) 0.0005f else 0f }
        val (a, b) = CutRules.silence(s, rate)
        assertEquals(0.25, a, 0.051)    // a quarter of a second before the first sound
        assertEquals(9.5, b, 0.051)     // a second after the last
        // sound from end to end: nothing to cut
        assertEquals(0.0 to 10.0, CutRules.silence(FloatArray(10_000) { 0.5f }, rate))
        // silent all through: left whole
        assertEquals(0.0 to 10.0, CutRules.silence(FloatArray(10_000), rate))
        assertEquals(0.0 to 0.0, CutRules.silence(FloatArray(0), rate))
    }

    @Test fun timedLyricsMoveWithTheSong() {
        val text = "[ar:Someone]\n[00:12.50] First line\n[01:05.00]<01:05.00> Second <01:06.20> line\nJust words\n[00:01] early"
        assertEquals("[ar:Someone]\n[00:10.00] First line\n[01:02.50]<01:02.50> Second <01:03.70> line\nJust words\n[00:00.00] early",
            CutRules.shiftLyrics(text, 2.5))
        assertEquals(text, CutRules.shiftLyrics(text, 0.0))
    }
}
