package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moods match: only the device that isn't the main one takes moods, and only with the switch on. */
class MoodMatchRulesTest {
    @Test fun offNothingGoesAcross() {
        assertFalse(MoodMatchRules.takes(false, "pc", "phone"))
        assertFalse(MoodMatchRules.takes(false, "phone", "phone"))
        assertFalse(MoodMatchRules.leads(false, "pc", "pc"))
    }

    @Test fun theOtherDeviceTakesTheMainOnes() {
        assertTrue("the PC leads: the phone takes", MoodMatchRules.takes(true, "pc", "phone"))
        assertFalse("the PC leads: it takes nothing", MoodMatchRules.takes(true, "pc", "pc"))
        assertTrue(MoodMatchRules.leads(true, "pc", "pc"))
        assertTrue("the phone leads: the PC takes", MoodMatchRules.takes(true, "phone", "pc"))
        assertFalse(MoodMatchRules.takes(true, "phone", "phone"))
    }

    @Test fun settingsSaysWhichWayTheyGo() {
        assertEquals("", MoodMatchRules.note(false, "pc", "phone", "phone", "PC"))
        assertTrue(MoodMatchRules.note(true, "pc", "phone", "phone", "PC").contains("put on this phone's songs"))
        assertTrue(MoodMatchRules.note(true, "pc", "pc", "PC", "phone").contains("go to the phone"))
        // (8.4.22, the owner's) Prevent auto mood scans stops scans only: a sync still brings the moods
        assertFalse(MoodMatchRules.note(true, "pc", "phone", "phone", "PC").contains("Prevent auto mood scans"))
        assertFalse("the main device isn't told about a freeze that doesn't stop it sending", MoodMatchRules.note(true, "pc", "pc", "PC", "phone").contains("Prevent"))
    }

    @Test fun whatIsSaidAfterwards() {
        assertEquals("Moods from the PC given to 1,200 songs, written into 1,150 files", MoodMatchRules.takenText(1200, 1150, "PC"))
        assertEquals("Moods from the phone given to 1 song", MoodMatchRules.takenText(1, 0, "phone"))
    }

    // (8.4.21, the owner's: the sync went through, but no moods came) every sync says what became of the moods
    @Test fun aSyncSaysWhatBecameOfTheMoods() {
        assertEquals("Moods from the PC given to 1,200 songs, written into 30 files", MoodMatchRules.outcome(1200, 30, "PC", 4000, 3900, 0, false))
        assertTrue(MoodMatchRules.outcome(800, 0, "PC", 4000, 3900, 3100, true).contains("3,100 kept their own"))
        assertEquals(MoodMatchRules.NONE_SENT, MoodMatchRules.outcome(0, 0, "PC", 0, 0, 0, false))
        assertTrue(MoodMatchRules.outcome(0, 0, "PC", 4000, 0, 0, false).contains("none of its 4,000 songs"))
        assertTrue(MoodMatchRules.outcome(0, 0, "PC", 4000, 3900, 3900, true).contains("main device"))
        assertTrue(MoodMatchRules.outcome(0, 0, "phone", 4000, 3900, 0, false).contains("3,900 songs matched"))
    }
}
