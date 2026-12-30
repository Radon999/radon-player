package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.2.4, the owner's: "the DJ never rewinds… unless the user rewinds") */
class DjRewindRulesTest {
    @Test fun theDjGoesOnAfterTheLastSongPlayed() {
        assertEquals("sent back to the first set", 24, DjRewindRules.goesOnAt(true, false, 0, 23))
        assertNull("the next song", DjRewindRules.goesOnAt(true, false, 24, 23))
        assertNull("the same song again (Repeat one, one that didn't load)", DjRewindRules.goesOnAt(true, false, 23, 23))
        assertNull("nothing played yet in this queue", DjRewindRules.goesOnAt(true, false, 0, null))
    }

    @Test fun goingBackYourselfIsNeverStopped() {
        assertNull(DjRewindRules.goesOnAt(true, true, 0, 23))
        assertNull("not the DJ", DjRewindRules.goesOnAt(false, false, 0, 23))
    }

    @Test fun theCarsLastPickAskedAgain() {
        val far = 10 * 60_000L
        assertTrue("just after the DJ listened", DjRewindRules.carRepeats(true, 0, 23, 5_000, far))
        assertTrue("as the car connects", DjRewindRules.carRepeats(true, 3, 23, far, 2_000))
        assertTrue("the song that's on, started again", DjRewindRules.carRepeats(true, 23, 23, 5_000, far))
        assertFalse("a pick of yours", DjRewindRules.carRepeats(true, 0, 23, far, far))
        assertFalse("further on", DjRewindRules.carRepeats(true, 25, 23, 5_000, 2_000))
        assertFalse("not the DJ", DjRewindRules.carRepeats(false, 0, 23, 5_000, 2_000))
        assertFalse("never listened, never connected", DjRewindRules.carRepeats(true, 0, 23, -1, -1))
    }

    @Test fun aSongAskedForDoesntMakeItAnotherQueue() {
        assertTrue(DjRewindRules.djsQueue(listOf(1, 1, 0), 2))
        assertTrue(DjRewindRules.djsQueue(listOf(1, 1, 0), 0))
        assertFalse(DjRewindRules.djsQueue(listOf(0, 0, 1), 1))
        assertFalse(DjRewindRules.djsQueue(emptyList(), -1))
    }
}
