package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelLiftTest {
    /** Two seconds in, a beat every half second: the least and the most [LevelLift.all] gets to. */
    private fun swing(level: (band: Int, beat: Float) -> Float): Pair<Float, Float> {
        val l = LevelLift(32); var lo = 1f; var hi = 0f
        for (i in 0 until 360) { val t = i / 60f; val beat = Math.exp(-((t % 0.5f) / 0.12f).toDouble()).toFloat()
            l.step(FloatArray(32) { level(it, beat) }, 1f / 60f); if (t > 2f) { lo = minOf(lo, l.all); hi = maxOf(hi, l.all) } }
        return lo to hi
    }
    @Test fun aLoudSongWithItsBassAtTheTopStillMoves() {
        val (lo, hi) = swing { b, beat -> if (b < 12) 1f else 0.45f + 0.3f * beat }
        assertTrue("between beats it goes back in ($lo)", lo < 0.25f); assertTrue("on each it leaps ($hi)", hi > 0.85f)
    }
    @Test fun aQuietOneMovesLess() {
        val (_, loud) = swing { _, beat -> 0.4f + 0.5f * beat }; val (_, quiet) = swing { _, beat -> 0.03f + 0.06f * beat }
        assertTrue("$quiet and $loud", quiet > 0.1f && quiet < loud * 0.5f)
    }
    @Test fun silenceAndASteadyToneStandStill() {
        val (_, none) = swing { _, _ -> 0f }; assertEquals(0f, none, 0f)
        val (_, tone) = swing { b, _ -> if (b == 5) 0.8f else 0f }; assertTrue("$tone", tone < 0.05f)
    }
    @Test fun eachPartMovesWithItsOwnBand() {
        val l = LevelLift(32); repeat(600) { l.step(FloatArray(32) { 0.3f }, 1f / 60f) }
        l.step(FloatArray(32) { if (it in 14..18) 0.9f else 0.3f }, 1f / 60f)
        assertTrue(l.at(0.5f) > 0.8f); assertTrue(l.at(0.05f) < 0.05f); assertTrue(l.at(0.95f) < 0.05f)
        assertTrue("flowing, no step", Math.abs(l.at(0.500f) - l.at(0.505f)) < 0.05f); l.at(0f); l.at(1f)
        assertEquals(0f, LevelLift(0).also { it.step(FloatArray(0), 0.1f) }.at(0.5f), 0f)
    }
}
