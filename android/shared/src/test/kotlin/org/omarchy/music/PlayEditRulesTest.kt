package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayEditRulesTest {
    private val R = PlayEditRules

    @Test fun aSongsPlaysArePutRightAndPlaysCountedLaterStillCount() {
        // Rocks, separated before plays could come along: 3 counted, really 215
        var list = R.set(emptyList(), "Imagine Dragons", "Rocks", "Night Visions", shown = 3, want = 215)
        assertEquals(212, R.deltaOf(list, "Imagine Dragons", "Rocks", "Night Visions"))
        assertEquals("the album's other edition is the same song", 212, R.deltaOf(list, "Imagine Dragons", "rocks", "Night Visions (Deluxe)"))
        assertEquals(0, R.deltaOf(list, "Imagine Dragons", "Demons", "Night Visions"))
        // two more plays counted since (217 shown): made 220 → 215 by hand
        list = R.set(list, "Imagine Dragons", "Rocks", "Night Visions", shown = 217, want = 220)
        assertEquals(215, list.single().delta)
        // …and back to what was counted: no edit is kept
        assertTrue(R.set(list, "Imagine Dragons", "Rocks", "Night Visions", shown = 220, want = 5).isEmpty())
        assertEquals("fewer than counted", -2, R.set(emptyList(), "A", "B", "", shown = 10, want = 8).single().delta)
    }

    @Test fun editsAreKeptAndReadBack() {
        val list = listOf(PlayEditRules.Edit("Imagine Dragons", "Rocks", "Night Visions", 212), PlayEditRules.Edit("Coldplay", "X Marks the Spot", "", -1))
        assertEquals(list, R.parse(R.write(list)))
        assertEquals("of two lines for one song (both devices'), the last", 7, R.parse("A\tSong\tLP\t5\nA\tsong\tLP (Deluxe)\t7").single().delta)
        assertTrue(R.parse("broken\nA\tSong\tLP\tx\nA\tSong\tLP\t0").isEmpty())
    }

    @Test fun theNumberTypedAndWhatItSays() {
        assertEquals(1234, R.typed(" 1,234 ")); assertNull(R.typed("-3")); assertNull(R.typed("lots")); assertNull(R.typed(""))
        assertEquals("3 → 215 (+212)", R.summary(3, 215, 0))
        assertEquals("10 → 8 (−2)", R.summary(10, 8, 0))
        assertEquals("215 now, +212 of them by hand", R.summary(215, 215, 212))
        assertEquals("“Rocks”: 1 play now", R.doneText("Rocks", 1))
        assertTrue("Last.fm" in R.NOTE && "cheating" in R.HONEST)
    }
}
