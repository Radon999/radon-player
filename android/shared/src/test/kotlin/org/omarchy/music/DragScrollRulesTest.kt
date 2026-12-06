package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DragScrollRulesTest {
    private fun s(y: Float) = DragScrollRules.speed(y, 100f, 900f, 80f)

    @Test fun theListScrollsNearItsEdgesFasterTheNearer() {
        assertEquals("in the middle: still", 0f, s(500f), 0.0001f)
        assertEquals(0f, s(180f), 0.0001f); assertEquals(0f, s(820f), 0.0001f)
        assertEquals("half way into the top edge", -0.5f, s(140f), 0.0001f)
        assertEquals("half way into the foot", 0.5f, s(860f), 0.0001f)
        assertEquals("at the edge, and past it: full speed", -1f, s(100f), 0.0001f); assertEquals(-1f, s(-50f), 0.0001f)
        assertEquals(1f, s(900f), 0.0001f); assertEquals(1f, s(2000f), 0.0001f)
        assertTrue(s(110f) < s(170f))
    }

    @Test fun theRowsPassedSlideIntoTheGap() {
        val R = DragScrollRules
        // row 2 dragged three places down: rows 3, 4 and 5 move up one; the rest stay
        assertEquals(listOf(0f, 0f, 0f, -60f, -60f, -60f, 0f), (0..6).map { R.slide(it, 2, 3, 60f) })
        // row 4 dragged two places up: rows 2 and 3 move down one
        assertEquals(listOf(0f, 0f, 60f, 60f, 0f, 0f), (0..5).map { R.slide(it, 4, -2, 60f) })
        assertEquals("nothing dragged", 0f, R.slide(3, -1, 2, 60f), 0.0001f); assertEquals("not moved a place yet", 0f, R.slide(3, 2, 0, 60f), 0.0001f)
        assertEquals(2, R.steps(110f, 60f)); assertEquals(-1, R.steps(-40f, 60f)); assertEquals(0, R.steps(25f, 60f)); assertEquals(0, R.steps(500f, 0f))
    }

    @Test fun aShortListScrollsOnlyPastItsEdges() {
        assertEquals(0f, DragScrollRules.speed(150f, 100f, 200f, 80f), 0.0001f)
        assertEquals(1f, DragScrollRules.speed(210f, 100f, 200f, 80f), 0.0001f)
        assertEquals(-1f, DragScrollRules.speed(90f, 100f, 200f, 80f), 0.0001f)
        assertEquals("not laid out yet", 0f, DragScrollRules.speed(50f, 0f, 0f, 80f), 0.0001f)
    }

    @Test fun theRowCarriedNeverLeavesTheList() {
        val R = DragScrollRules
        assertEquals("in the list: where the finger is", 400f, R.kept(400f, 100f, 900f, 30f), 0.001f)
        assertEquals("flung past the foot: held at the foot", 870f, R.kept(1500f, 100f, 900f, 30f), 0.001f)
        assertEquals("flung past the top: held at the top", 130f, R.kept(-200f, 100f, 900f, 30f), 0.001f)
        assertEquals("a list shorter than a row: its middle", 120f, R.kept(500f, 100f, 140f, 30f), 0.001f)
        assertEquals("the list's place not known yet: the finger's", 500f, R.kept(500f, 0f, 0f, 30f), 0.001f)
    }
}
