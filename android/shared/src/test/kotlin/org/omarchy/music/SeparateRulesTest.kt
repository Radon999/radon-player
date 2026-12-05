package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeparateRulesTest {
    private val R = SeparateRules

    @Test fun thePartsStayInsideTheSongAndInOrder() {
        assertEquals(100.0 to 120.0, R.bounds(100.0, 120.0, 300.0))
        assertEquals("the first can't end after the second starts: the second gives way", 150.0 to 150.0, R.bounds(150.0, 120.0, 300.0, "first"))
        assertEquals("or the first does, when the second was moved", 120.0 to 120.0, R.bounds(150.0, 120.0, 300.0, "second"))
        assertEquals("each part at least five seconds", 5.0 to 295.0, R.bounds(0.0, 300.0, 300.0))
        assertTrue(R.can(10.0)); assertTrue(!R.can(9.0))
    }

    @Test fun theSilenceBetweenTwoSongsIsFound() {
        val rate = 1000
        // 1 s quiet, 60 s of sound, 30 s of silence, 40 s of sound with a half-second pause in it, 2 s quiet
        val s = FloatArray(133 * rate)
        fun sound(from: Int, to: Int) { for (i in from * rate until to * rate) s[i] = if (i % 2 == 0) 0.3f else -0.3f }
        sound(1, 61); sound(91, 133 - 2)
        for (i in 100 * rate until 100 * rate + rate / 2) s[i] = 0f
        val (a, b) = R.gap(s, rate)!!
        assertEquals("a second after the first song's last sound", 62.0, a, 0.11)
        assertEquals("a quarter of a second before the second's first", 90.75, b, 0.11)
        assertNull("no silence between: nothing found", R.gap(FloatArray(60 * rate) { 0.3f }, rate))
        assertNull("a short pause isn't two songs", R.gap(FloatArray(60 * rate) { if (it in 30 * rate until 31 * rate) 0f else 0.3f }, rate))
        assertNull(R.gap(FloatArray(0), rate))
    }

    @Test fun whatItSays() {
        assertEquals("“Army of One” keeps its first 3:20.0 and its plays. The last 2:10.0 become a new song. The 45.0 seconds between them are thrown away.",
            R.summary("Army of One", 200.0, 245.0, 375.0, true))
        assertEquals("“Army of One” keeps its last 2:10.0 and its plays. The first 3:20.0 become a new song.",
            R.summary("Army of One", 200.0, 200.0, 330.0, false))
        assertEquals("Army of One (hidden track)", R.firstName("Army of One ", true))
        assertTrue(R.CONFIRM.contains("permanent"))
    }

    @Test fun theNewSongNeedsANameOfItsOwn() {
        assertEquals("", R.nameProblem("X Marks the Spot", "Army of One"))
        assertTrue(R.nameProblem("  ", "Army of One").isNotEmpty())
        assertTrue("the same name, however it is typed, would share the plays", R.nameProblem("army of one", "Army of One").isNotEmpty())
    }

    @Test fun theNewFilesName() {
        assertEquals("07 X Marks the Spot.flac", R.fileName("07 Army of One.flac", "X Marks the Spot", emptySet()))
        assertEquals("X Marks the Spot.mp3", R.fileName("Army of One.mp3", "X Marks the Spot", emptySet()))
        assertEquals("letters a file's name can't have are left out", "1-07 What Why.m4a", R.fileName("1-07 Song.m4a", "What? / Why:", emptySet()))
        assertEquals("one that isn't there already", "07 X (2).flac", R.fileName("07 A.flac", "X", setOf("07 x.FLAC")))
        assertEquals("Separated song.flac", R.fileName("a.flac", "???", emptySet()))
    }
}
