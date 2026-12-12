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

    @Test fun theNewSongCanBeGivenThePlays() {
        val a = SeparatedRules.Pair2("Imagine Dragons", "Nothing Left to Say / Rocks", "Rocks", "f:1", carried = 212)
        val b = SeparatedRules.Pair2("Coldplay", "Army of One", "X Marks the Spot")
        assertEquals(listOf(a, b), R.parse(R.write(listOf(a, b))))
        assertEquals(mapOf(statsKey("Rocks", "Imagine Dragons") to 212), R.carried(listOf(a, b)))
        assertEquals("a line written before plays could be given", 0, R.parse("A\tOld\tNew\tf:9").single().carried)
        assertTrue("212 plays" in R.carryText(212)); assertTrue("1 play " in R.carryText(1))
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

    @Test fun theWholeSongsPlaysAreNeverTheNewSongs() {
        val w = R.wholes(listOf(SeparatedRules.Pair2("Imagine Dragons", "Nothing Left To Say / Rocks", "Rocks", "x", 0)))
        val rocks = statsKey("Rocks", "Imagine Dragons").first
        assertEquals(rocks, w[statsKey("Nothing Left To Say / Rocks", "Imagine Dragons")])
        assertEquals("the part that stayed, as it is likely called", rocks, w[statsKey("Nothing Left To Say", "Imagine Dragons")])
        assertTrue("the new song's own plays are its own", statsKey("Rocks", "Imagine Dragons") !in w)
    }

    /** The owner's "Nothing Left To Say": cut on the phone from "Nothing Left To Say - Rocks (Medley)". The PC hasn't the
     *  phone's song id, so it goes by the name: the whole song's plays, under every name it was played as, are the song's
     *  there too (the PC said 2 plays, the phone 66). */
    @Test fun theOtherDeviceFindsTheSongThatStayedByItsName() {
        val p = SeparatedRules.Pair2("Imagine Dragons", "Nothing Left To Say - Rocks (Medley)", "Rocks", "fb1a41f17", 0)
        assertEquals("Nothing Left To Say", SeparatedRules.stayedGuess(p))
        val own = setOf(statsKey("Nothing Left To Say", "Imagine Dragons"), statsKey("Rocks", "Imagine Dragons"))
        val picks = SeparatedRules.picks(listOf(p), { null }, { it in own })
        for (name in listOf("Nothing Left To Say / Rocks", "Nothing Left To Say / Rocks - Medley", "Nothing Left To Say - Rocks (Medley)", "Nothing Left To Say / Rocks (Medley)")) {
            val k = statsKey(name, "Imagine Dragons")
            assertEquals(name, "Nothing Left To Say\u0000Imagine Dragons", picks["${k.first}|${k.second}"])
        }
        // and with the id found (the phone), the same names
        val there = SeparatedRules.picks(listOf(p), { "Nothing Left To Say" to "Imagine Dragons" }, { it in own })
        assertEquals(there.keys, picks.keys)
    }
}
