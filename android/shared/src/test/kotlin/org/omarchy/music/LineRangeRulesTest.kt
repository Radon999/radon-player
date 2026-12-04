package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** A lyrics card's lines: ticked one at a time, with Select all between for a run. */
class LineRangeRulesTest {
    private val R = LineRangeRules
    private fun taps(vararg at: Int, max: Int = 25) = at.fold(LineRangeRules.State()) { s, i -> R.tap(s, i, max) }

    @Test fun eachTapTicksOrUnticksJustThatLine() {
        assertEquals(listOf(4), taps(4).picked)
        assertEquals("the lines between are left alone", listOf(4, 9), taps(4, 9).picked)
        assertEquals("in the song's order, whatever the order ticked", listOf(2, 4, 9), taps(9, 2, 4).picked)
        assertEquals(listOf(4), taps(4, 9, 9).picked)
    }

    @Test fun selectAllBetweenTicksTheRunFromTheFirstToTheLast() {
        val two = taps(4, 9)
        assertEquals(4, R.between(two))
        assertEquals(listOf(4, 5, 6, 7, 8, 9), R.fill(two, 25).picked)
        // …and a line in the middle can be taken out again afterwards
        assertEquals(listOf(4, 5, 7, 8, 9), R.tap(R.fill(two, 25), 6, 25).picked)
    }

    @Test fun thereIsNothingToFillWithOneLineOrARunAlreadyWhole() {
        assertEquals(0, R.between(taps())); assertEquals(0, R.between(taps(3))); assertEquals(0, R.between(taps(3, 4, 5)))
        assertEquals(taps(3, 4, 5), R.fill(taps(3, 4, 5), 25))
        assertEquals(1, R.between(taps(3, 5)))
    }

    @Test fun neverMoreThanThereIsRoomFor() {
        val full = taps(0, 1, 2, max = 3)
        assertEquals("no room: a tap on another line does nothing", full, R.tap(full, 9, 3))
        val s = R.fill(taps(0, 40), 25)
        assertEquals(25, s.picked.size)
        assertEquals("from the first on, and the last one ticked stays", (0..23).toList() + 40, s.picked)
    }
}
