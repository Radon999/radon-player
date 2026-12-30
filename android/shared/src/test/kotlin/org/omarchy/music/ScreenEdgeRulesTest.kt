package org.omarchy.music

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenEdgeRulesTest {
    private val R = ScreenEdgeRules
    @Test fun theLineTurnsAroundTheScreensOwnCorner() {
        assertEquals("its middle 5 in from an edge that turns at 100", 95f, R.radius(100f, 5f), 0f)
        assertEquals("further in than the corner: a square turn", 0f, R.radius(4f, 9f), 0f); assertEquals(0f, R.radius(0f, 2f), 0f)
    }
    @Test fun cornersFitWhatTheyAreDrawnOn() {
        assertArrayEquals(FloatArray(4), R.corners(null, 100f, 200f), 0f)
        assertArrayEquals(floatArrayOf(10f, 50f, 0f, 0f), R.corners(floatArrayOf(10f, 90f, -3f), 100f, 200f), 0f)
    }
    @Test fun aSmallPictureHasAThinnerOne() {
        assertEquals(1f, R.small(411f), 0f); assertEquals(0.5f, R.small(180f), 0f); assertEquals(0.35f, R.small(40f), 0f); assertEquals(1f, R.small(0f), 0f)
    }
}
