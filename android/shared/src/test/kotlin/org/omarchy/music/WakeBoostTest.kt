package org.omarchy.music

import org.junit.Test
import org.junit.Assert.assertTrue

class WakeBoostTest {
    @Test fun aQuietVoiceIsBroughtUp() {
        val b = WakeRules.Boost()
        var last = 0f
        repeat(30) {
            val f = FloatArray(1600) { i -> 0.005f * kotlin.math.sin(i * 0.3f) }
            b.apply(f)
            last = f.maxOf { kotlin.math.abs(it) }
        }
        assertTrue("quiet sound brought up: $last", last > 0.05f)
    }
    @Test fun aLoudSoundIsNotClippedHarder() {
        val b = WakeRules.Boost()
        val f = FloatArray(1600) { i -> 0.9f * kotlin.math.sin(i * 0.3f) }
        repeat(5) { b.apply(f.copyOf()) }
        val g = f.copyOf(); b.apply(g)
        assertTrue(g.all { kotlin.math.abs(it) <= 1f })
        assertTrue("a loud sound turned down, not up", g.maxOf { kotlin.math.abs(it) } < 0.5f)
    }
}
