package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class DragOrderRulesTest {
    private val w = listOf(100f, 80f, 120f)

    @Test fun aLittleDragKeepsItsPlace() {
        assertEquals(0 to 40f, DragOrderRules.step(0, 40f, w, 10f))
        assertEquals(1 to -30f, DragOrderRules.step(1, -30f, w, 10f))
    }

    @Test fun pastHalfTheNeighbourSwaps() {
        // past half of the 80 wide one and half the gap: it moves one on, and stays under the finger
        assertEquals(1 to (50f - 90f), DragOrderRules.step(0, 50f, w, 10f))
        assertEquals(0 to (-60f + 110f), DragOrderRules.step(1, -60f, w, 10f))
    }

    @Test fun aLongDragGoesSeveralPlaces() {
        assertEquals(2, DragOrderRules.step(0, 250f, w, 10f).first)
        assertEquals(0, DragOrderRules.step(2, -300f, w, 10f).first)
        assertEquals("never past the end", 2, DragOrderRules.step(2, 999f, w, 10f).first)
    }

    @Test fun moveTakesItOutAndPutsItBack() {
        assertEquals(listOf("b", "a", "c"), DragOrderRules.move(listOf("a", "b", "c"), 0, 1))
        assertEquals(listOf("c", "a", "b"), DragOrderRules.move(listOf("a", "b", "c"), 2, 0))
        assertEquals(listOf("a", "b", "c"), DragOrderRules.move(listOf("a", "b", "c"), 1, 1))
    }
}
