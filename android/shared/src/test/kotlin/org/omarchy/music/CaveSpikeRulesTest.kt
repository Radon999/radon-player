package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** (8.4.16, the owner's: the cave's spikes were floating) Each spike grows out of the rock: rooted on the mouth's own edge. */
class CaveSpikeRulesTest {
    // the Cave effect's mouth on a phone (1080 × 2340), as Effects8 draws it
    private val cx = 540f; private val cy = 1170f; private val rx = 432f; private val ry = 842f
    private fun mouth(a: Double): Pair<Float, Float> {
        val k = 1 + 0.10 * sin(3 * a + 1) + 0.06 * sin(7 * a + 2) + 0.035 * sin(13 * a + 0.5)
        return (cx + cos(a) * rx * k).toFloat() to (cy + sin(a) * ry * k).toFloat()
    }
    private val roof = (0..400).map { mouth(PI + PI * it / 400) }
    private val floor = (0..400).map { mouth(PI * it / 400) }
    private val seeds = (0 until 11).map { i -> floatArrayOf((i * 37 % 11) / 11f, (i * 5 % 7) / 7f, (i * 3 % 5) / 5f, (i * 7 % 9) / 9f) }

    @Test fun theRoofIsTheEdgeNearestTheMiddle() {
        val y = CaveSpikeRules.edgeY(roof, cx, down = true)
        assertNotNull(y); assertTrue("above the middle", y!! < cy)
        assertNull("past the mouth's sides", CaveSpikeRules.edgeY(roof, cx + rx * 2, down = true))
    }

    @Test fun everySpikeIsRootedOnTheEdgeAndNoneOverlap() {
        for ((pts, down) in listOf(roof to true, floor to false)) {
            val got = CaveSpikeRules.place(pts, seeds, down, cx, rx, 0.85f, 22f..82f, 8f..18f, 3f)
            assertTrue("most find a place (${got.size})", got.size >= 6)
            for (s in got) {
                // its two roots are on the edge itself, where it meets the rock
                assertEquals(CaveSpikeRules.edgeY(pts, s.x - s.wd, down)!!, s.left, 0.01f)
                assertEquals(CaveSpikeRules.edgeY(pts, s.x + s.wd, down)!!, s.right, 0.01f)
                assertTrue("not on a steep wall", abs(s.left - s.right) <= s.wd * CaveSpikeRules.STEEPEST)
                assertTrue("it reaches out past the edge into the opening", if (down) s.inner >= s.outer else s.inner <= s.outer)
            }
            for (a in got) for (b in got) if (a !== b) assertTrue("apart", abs(a.x - b.x) >= a.wd + b.wd)
        }
    }
}
