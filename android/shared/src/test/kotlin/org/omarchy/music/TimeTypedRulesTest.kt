package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeTypedRulesTest {
    private val R = TimeTypedRules

    @Test fun aTimeIsReadHoweverItIsTyped() {
        assertEquals(83.0, R.parse("1:23")!!, 0.0001)
        assertEquals(83.4, R.parse(" 1:23.4 ")!!, 0.0001)
        assertEquals(83.45, R.parse("1:23,45")!!, 0.0001)
        assertEquals(83.4, R.parse("83.4")!!, 0.0001)
        assertEquals(418.0, R.parse("418")!!, 0.0001)
        assertEquals(3723.0, R.parse("1:02:03")!!, 0.0001)
        assertEquals(0.0, R.parse("0:00")!!, 0.0001)
    }

    @Test fun whatIsNoTimeIsRefused() {
        for (bad in listOf("", "abc", "1:75", "1::2", ":30", "-5", "1:2:3:4", "1:70:00", "1:-2")) assertNull(bad, R.parse(bad))
    }

    @Test fun itSaysWhatItReadOrWhyNot() {
        assertEquals("1:23.4", R.says("1:23.4", 200.0))
        assertEquals("The song is only 3:20.0 long", R.says("4:00", 200.0))
        assertTrue(R.says("x", 200.0).startsWith("That isn't a time"))
        assertTrue(R.ok("3:20", 200.0)); assertFalse(R.ok("3:21", 200.0)); assertFalse(R.ok("soon", 200.0))
        assertTrue("a song whose length isn't known yet", R.ok("9:00", 0.0))
    }
}
