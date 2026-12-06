package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutLengthRulesTest {
    private val R = CutLengthRules

    @Test fun theCutLengthIsShownWhileThePhoneStillSaysTheOld() {
        assertEquals("the phone still says nine minutes", 418.0, R.shown(535.0, 418.0), 0.001)
        assertEquals("the phone has read the file again", 418.3, R.shown(418.3, 418.0), 0.001)
        assertEquals("never cut", 200.0, R.shown(200.0, null), 0.001)
        assertEquals("the length read from the file, where the phone says less", 418.0, R.shown(100.0, 418.0), 0.001)
    }

    @Test fun correctingTheLengthSaysWhatItFound() {
        assertEquals("“Nothing Left to Say”: 8:55 corrected to 6:58", R.fixText("Nothing Left to Say", 535.0, 418.2))
        assertEquals("“Rocks” is 1:47 long: its length was right", R.fixText("Rocks", 107.4, 107.0))
        assertTrue("can't be read" in R.fixText("Odd", 100.0, null))
        assertTrue(R.wrong(535.0, 418.2)); assertTrue(!R.wrong(107.4, 107.0)); assertTrue(!R.wrong(100.0, null))
    }

    @Test fun lengthsAreKeptAndReadBack() {
        val m = R.added(R.added(emptyMap(), "f1", 418.04), "f2", 200.0)
        assertEquals(m, R.parse(R.write(m)))
        assertEquals("a song cut again: its newest length", mapOf("f2" to 200.0, "f1" to 300.0), R.added(m, "f1", 300.0))
        assertEquals(emptyMap<String, Double>(), R.parse("broken\n\tx"))
    }
}
