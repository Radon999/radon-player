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
        assertEquals(0L, GapTrimRules.startMs(null))
    }

    @Test fun cutsOnlyWhenThereIsSilenceToCut() {
        assertNull(GapTrimRules.cutAt(200.0, 0.2))                  // a fifth of a second: nothing to notice
        assertEquals(200.0 - 7.9, GapTrimRules.cutAt(200.0, 8.0)!!, 1e-9)   // the last sound, plus a tenth of a second
        assertEquals(0L, GapTrimRules.startMs(0.1))
        assertEquals(1500L, GapTrimRules.startMs(1.5))
        assertNull(GapTrimRules.cutAt(20.0, 10.0))                 // a song left too short to be one
    }

    @Test fun peakWindowsHearEveryChannel() {
        val w = PeakWindows(100, 2, 0.1)   // 10 frames of 2 channels a window
        val buf = FloatArray(40) { if (it == 25) -0.7f else 0.01f }
        w.feed(buf, 40)
        val r = w.result()
        assertEquals(2, r.size)
        assertEquals(0.01f, r[0], 1e-6f); assertEquals(0.7f, r[1], 1e-6f)
    }
}
