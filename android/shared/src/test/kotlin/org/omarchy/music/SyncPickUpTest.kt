package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPickUpTest {
    @Test fun thePhoneTakesTheAnswerWaitsWhileThePcWorksAndGivesUpOtherwise() {
        assertEquals(SyncRules.PickUp.GOT, SyncRules.pickUp(200))
        assertEquals(SyncRules.PickUp.WAIT, SyncRules.pickUp(202))
        assertEquals(SyncRules.PickUp.GIVE_UP, SyncRules.pickUp(404))
        assertEquals(SyncRules.PickUp.GIVE_UP, SyncRules.pickUp(401))
    }

    @Test fun itSaysHowLongItHasWaited() {
        assertTrue(SyncRules.stepStillWaiting("PC", 20_000).contains("under a minute"))
        assertTrue(SyncRules.stepStillWaiting("PC", 185_000).contains("3 min"))
    }

    @Test fun thePcNotesTheStepsThatTookTime() {
        assertEquals("its own moods 41 s, the merge 2 s", SyncRules.stepsText(listOf("read" to 300L, "its own moods" to 41_200L, "the merge" to 2_000L)))
        assertEquals("no step took a second or more", SyncRules.stepsText(listOf("read" to 10L)))
    }
}
