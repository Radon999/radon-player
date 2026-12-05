package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricEditRulesTest {
    private val R = LyricEditRules
    private val text = "[00:36.33] I throw this to the wind\n[00:43.56] But what if I was right?\n\n[01:03.66] The night will always win\nno time here"

    @Test fun aLinesTimeIsReadHoweverItIsWritten() {
        assertEquals(36.33, R.timeOf("[00:36.33] I throw this to the wind")!!, 1e-9)
        assertEquals(63.66, R.timeOf("[01:03.66] The night will always win")!!, 1e-9)
        assertEquals(138.0, R.timeOf("[02:18]")!!, 1e-9)
        assertEquals(5.5, R.timeOf("  [0:05.5] x")!!, 1e-9)
        assertNull(R.timeOf("just words")); assertNull(R.timeOf("")); assertNull(R.timeOf("[ar:Elbow]")); assertNull(R.timeOf("[00:75.00] bad"))
    }

    @Test fun theCursorsLineIsTheOnePlayedFrom() {
        assertEquals(0, R.lineAt(text, 0)); assertEquals(0, R.lineAt(text, 20))
        val second = text.indexOf("But what")
        assertEquals(1, R.lineAt(text, second))
        assertEquals(43.56, R.timeAtCursor(text, second)!!, 1e-9)
        assertEquals(63.66, R.timeAtCursor(text, text.indexOf("always win"))!!, 1e-9)
        assertNull("a blank line", R.timeAtCursor(text, text.indexOf("\n\n") + 1))
        assertNull("a line with no time", R.timeAtCursor(text, text.length))
    }

    @Test fun itStartsAMomentBeforeTheLineAndNeverBeforeTheSong() {
        assertEquals(43.16, R.startFor(43.56), 1e-9); assertEquals(0.0, R.startFor(0.1), 1e-9)
        assertTrue(R.timed(text)); assertFalse(R.timed("only words\nand more"))
    }

    @Test fun aLineWithNoTimeIsFoundByWhereItStandsAmongTheWords() {
        val text = "[Verse 1]\nNever expected too much\nWe just fell out of touch\n\n[Chorus]\nIt's okay, darling\nYou're just too far away for talking"
        val song = 200.0
        // the first sung line: a little into the song (6% of it); its heading goes to the same place
        assertEquals(12.0, LyricEditRules.guessTime(text, 1, song)!!, 1e-9)
        assertEquals(12.0, LyricEditRules.guessTime(text, 0, song)!!, 1e-9)
        // later lines later, in order, and none past the song's last twentieth
        val times = listOf(1, 2, 5, 6).map { LyricEditRules.guessTime(text, it, song)!! }
        assertEquals(times.sorted(), times); assertTrue(times.last() < 190.0); assertTrue(times[1] > 12.0)
        // a blank line or a heading: the next sung line's
        assertEquals(times[2], LyricEditRules.guessTime(text, 3, song)!!, 1e-9)
        assertEquals(times[2], LyricEditRules.guessTime(text, 4, song)!!, 1e-9)
        // a long song's singing starts no later than twenty seconds in
        assertEquals(20.0, LyricEditRules.guessTime(text, 1, 900.0)!!, 1e-9)
        // nothing to go by: no length (the song isn't playing), past the last line, only headings left
        assertEquals(null, LyricEditRules.guessTime(text, 1, 0.0)); assertEquals(null, LyricEditRules.guessTime(text, 9, song))
        assertEquals(null, LyricEditRules.guessTime("words\n[Outro]\n", 1, song))
    }
}
