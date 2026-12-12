package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrancyRulesTest {
    private val R = VibrancyRules
    private fun sat(c: Int): Float { val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
        val mx = maxOf(r, g, b); return if (mx == 0) 0f else (mx - minOf(r, g, b)) / mx.toFloat() }
    private fun bright(c: Int) = maxOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    @Test fun atNothingAColourIsAsItWas() {
        for (c in listOf(0xFFA02060.toInt(), 0xFF123456.toInt(), 0x80FFFFFF.toInt())) assertEquals(c, R.boost(c, 0f))
    }
    @Test fun aColourGetsMoreColourTheFurtherTheSliderGoes() {
        val c = 0xFF9A4A6A.toInt()
        val half = R.boost(c, 0.5f); val full = R.boost(c, 1f)
        assertTrue(sat(half) > sat(c) + 0.1f); assertTrue(sat(full) > sat(half))
        assertTrue("as strong as it goes at 100%", sat(full) > 0.95f)
        assertEquals("as bright as it was", bright(c), bright(half)); assertEquals(bright(c), bright(full))
        // (the same hue: red stays the strongest, blue stays above green)
        assertTrue(((full shr 16) and 0xFF) > (full and 0xFF) && (full and 0xFF) >= ((full shr 8) and 0xFF))
    }
    @Test fun greysBlackAndWhiteStayAsTheyAre() {
        for (c in listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF808080.toInt(), 0xFF1A1A1B.toInt())) assertEquals(c, R.boost(c, 1f))
    }
    @Test fun aColourNearGreyDoesNotJumpToVivid() {
        // one step either side of where grey ends: next to no difference (it used to go from 5% colour to over 50%)
        var last = 0f
        for (i in 0..100) { val s = i / 100f; val now = R.saturation(s, 1f)
            assertTrue("no jump at $s", now - last < 0.06f); assertTrue(now >= s); last = now }
        assertTrue(R.saturation(0.07f, 1f) < 0.15f)
    }
    @Test fun whatShowsThroughStillDoes() {
        assertEquals(0x40, (R.boost(0x409A4A6A, 1f) ushr 24))
    }
    @Test fun theSliderShowsAPercent() { assertEquals(0, R.percent(0f)); assertEquals(45, R.percent(0.45f)); assertEquals(100, R.percent(3f)) }
}
