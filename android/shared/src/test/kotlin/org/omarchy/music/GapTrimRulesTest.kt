package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GapTrimRulesTest {
    private fun peaks(vararg parts: Pair<Int, Float>): FloatArray =
        parts.flatMap { (n, v) -> List(n) { v } }.toFloatArray()

    @Test fun findsTheSilenceAtBothEnds() {
        val p = peaks(150 to 0f, 2000 to 0.3f, 400 to 0.0005f)   // 1.5 s silent, 20 s of music, 4 s of near-nothing
        assertEquals(1.5, GapTrimRules.leading(p)!!, 1e-9)
        assertEquals(4.0, GapTrimRules.trailing(p)!!, 1e-9)
    }

    @Test fun aLoneClickInTheSilenceIsntTheMusic() {
        val p = peaks(100 to 0f, 1 to 0.5f, 100 to 0f, 500 to 0.2f, 200 to 0f, 2 to 0.4f, 300 to 0f)
        assertEquals(2.01, GapTrimRules.leading(p)!!, 1e-9)
        assertEquals(5.02, GapTrimRules.trailing(p)!!, 1e-9)
    }

    @Test fun silentAllThroughIsLeftAlone() {
        val p = peaks(6000 to 0f)
        assertNull(GapTrimRules.leading(p)); assertNull(GapTrimRules.trailing(p))
        assertNull(GapTrimRules.cutAt(240.0, null))
        assertNull(GapTrimRules.cutAt(240.0, GapTrimRules.Ends(null, null)))
        assertEquals(0L, GapTrimRules.startMs(null))
    }

    @Test fun cutsOnlyWhenThereIsSilenceToCut() {
        assertNull(GapTrimRules.cutAt(200.0, GapTrimRules.Ends(0.0, 0.2, 200.0)))   // a fifth of a second: nothing to notice
        assertEquals(200.0 - 7.9, GapTrimRules.cutAt(200.0, GapTrimRules.Ends(0.0, 8.0, 200.0))!!, 1e-9)   // the last sound, plus a tenth of a second
        assertEquals(0L, GapTrimRules.startMs(0.1))
        assertEquals(1500L, GapTrimRules.startMs(1.5))
        assertNull(GapTrimRules.cutAt(20.0, GapTrimRules.Ends(0.0, 10.0, 20.0)))   // a song left too short to be one
    }

    /** (8.4.20, the owner's: "if there's gaps in the middle of the song and sound comes back later… I don't want it to
     *  skip") Silence in the middle, with sound after it, is never cut: only what runs to the very end. */
    @Test fun silenceInTheMiddleIsNeverCut() {
        // 100 s of music, 20 s of silence, a 30 s outro, then 3 s of silence to the end
        val p = peaks(10_000 to 0.3f, 2000 to 0f, 3000 to 0.2f, 300 to 0f)
        val e = GapTrimRules.Ends(GapTrimRules.leading(p), GapTrimRules.trailing(p), p.size * GapTrimRules.WIN_S)
        assertEquals(3.0, e.trail!!, 1e-9)
        assertEquals("cut only after the outro's last sound", 150.1, GapTrimRules.cutAt(153.0, e)!!, 1e-9)
        // a very quiet outro (-55 dB) is music, not silence
        val quiet = peaks(10_000 to 0.3f, 3000 to 0.0018f, 100 to 0f)
        assertEquals(1.0, GapTrimRules.trailing(quiet)!!, 1e-9)
    }

    /** The player's length isn't the file's (an MP3 whose length is only guessed): nothing is cut, as the cut could land
     *  inside the song. */
    @Test fun nothingIsCutWhenThePlayersLengthIsntTheFiles() {
        val e = GapTrimRules.Ends(0.0, 8.0, 230.0)
        assertNull(GapTrimRules.cutAt(200.0, e))
        assertEquals(222.1, GapTrimRules.cutAt(231.0, e)!!, 1e-9)
    }

    @Test fun peakWindowsHearEveryChannel() {
        val w = PeakWindows(100, 2, 0.1)   // 10 frames of 2 channels a window
        val buf = FloatArray(40) { if (it == 25) -0.7f else 0.01f }
        w.feed(buf, 40)
        val r = w.result()
        assertEquals(2, r.size)
        assertEquals(0.01f, r[0], 1e-6f); assertEquals(0.7f, r[1], 1e-6f)
        assertEquals(0.2, w.seconds, 1e-9)
    }
}
