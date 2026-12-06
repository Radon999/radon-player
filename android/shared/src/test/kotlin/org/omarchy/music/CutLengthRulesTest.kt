package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class CutLengthRulesTest {
    private val R = CutLengthRules

    @Test fun theCutLengthIsShownWhileThePhoneStillSaysTheOld() {
        assertEquals("the phone still says nine minutes", 418.0, R.shown(535.0, 418.0), 0.001)
        assertEquals("the phone has read the file again", 418.3, R.shown(418.3, 418.0), 0.001)
        assertEquals("never cut", 200.0, R.shown(200.0, null), 0.001)
        assertEquals("another, shorter file since", 100.0, R.shown(100.0, 418.0), 0.001)
    }

    @Test fun lengthsAreKeptAndReadBack() {
        val m = R.added(R.added(emptyMap(), "f1", 418.04), "f2", 200.0)
        assertEquals(m, R.parse(R.write(m)))
        assertEquals("a song cut again: its newest length", mapOf("f2" to 200.0, "f1" to 300.0), R.added(m, "f1", 300.0))
        assertEquals(emptyMap<String, Double>(), R.parse("broken\n\tx"))
    }
}
