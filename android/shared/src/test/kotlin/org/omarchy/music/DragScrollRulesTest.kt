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

    @Test fun aShortListScrollsOnlyPastItsEdges() {
        assertEquals(0f, DragScrollRules.speed(150f, 100f, 200f, 80f), 0.0001f)
        assertEquals(1f, DragScrollRules.speed(210f, 100f, 200f, 80f), 0.0001f)
        assertEquals(-1f, DragScrollRules.speed(90f, 100f, 200f, 80f), 0.0001f)
        assertEquals("not laid out yet", 0f, DragScrollRules.speed(50f, 0f, 0f, 80f), 0.0001f)
    }
}
