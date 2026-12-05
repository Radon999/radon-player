package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeparatedRulesTest {
    private val R = SeparatedRules

    @Test fun aPairIsKeptAndReadBack() {
        val p = SeparatedRules.Pair2("Imagine Dragons", "Nothing Left to Say / Rocks", "Rocks", "f:1")
        assertEquals(listOf(p), R.parse(R.write(listOf(p))))
        assertEquals("the same pair once", 1, R.added(listOf(p), p.copy(id = "f:2")).size)
        assertEquals(2, R.added(listOf(p), SeparatedRules.Pair2("Coldplay", "Army of One", "X Marks the Spot")).size)
        assertTrue(R.parse("\n\nbroken line\n").isEmpty())
    }

    @Test fun theWholeSongIsKnownUnderItsOldNameAfterARename() {
        // Renamed to "Nothing Left to Say" after separating: the service's name for the two together is still yours
        val p = SeparatedRules.Pair2("Imagine Dragons", "Nothing Left to Say / Rocks", "Rocks")
        val keys = R.keys(p, now = "Nothing Left to Say")
        assertTrue(statsKey("Nothing Left To Say / Rocks", "Imagine Dragons") in keys)
        assertTrue(statsKey("Nothing Left to Say/Rocks", "Imagine Dragons") in keys)
        assertTrue(statsKey("Nothing Left to Say", "Imagine Dragons") in keys)
    }

    @Test fun aHiddenTrackNotInTheNameIsKnownWithIt() {
        // "Army of One" never named its hidden track: a service that lists the two by both names is still that song
        val p = SeparatedRules.Pair2("Coldplay", "Army of One", "X Marks the Spot")
        val keys = R.keys(p)
        assertTrue(statsKey("Army of One", "Coldplay") in keys)
        assertTrue(statsKey("Army of One / X Marks the Spot", "Coldplay") in keys)
        assertTrue(statsKey("Something else", "Coldplay") !in keys)
    }
}
