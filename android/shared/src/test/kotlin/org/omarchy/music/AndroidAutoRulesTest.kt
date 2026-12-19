package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.24, the owner's) Android Auto not listing the app: the steps are said, once, only when it plainly doesn't. */
class AndroidAutoRulesTest {
    @Test fun toldOnlyWhenAndroidAutoNeverReachedThePlayingApp() {
        assertTrue(AndroidAutoRules.shouldTell(projecting = true, playing = true, reached = false, toldThisTime = false))
        assertFalse("it reached the app", AndroidAutoRules.shouldTell(true, true, true, false))
        assertFalse("no music playing: Android Auto needn't reach it", AndroidAutoRules.shouldTell(true, false, false, false))
        assertFalse("not in the car", AndroidAutoRules.shouldTell(false, true, false, false))
        assertFalse("said once a drive", AndroidAutoRules.shouldTell(true, true, false, true))
    }

    @Test fun theStepsNameUnknownSources() {
        assertTrue(AndroidAutoRules.STEPS.contains("Unknown sources"))
        assertTrue(AndroidAutoRules.STEPS.contains("Version"))
    }
}
