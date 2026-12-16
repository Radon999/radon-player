package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.10) A scan writes a file's moods only when they'd really change. */
class MoodWriteTest {
    @Test fun theSameMoodsInAnotherOrderAreTheSame() {
        assertTrue(MoodRules.sameMoods("Happy;Energetic;Romantic", "Happy;Romantic;Energetic"))
        assertFalse(MoodRules.sameMoods("Happy;Energetic", "Energetic;Happy"))   // another main mood
        assertFalse(MoodRules.sameMoods("Happy;Energetic", "Happy"))
    }

    @Test fun nothingIsWrittenWhenNothingChanges() {
        assertFalse(MoodRules.shouldWrite(false, false, "Sad;Dreamy", "Sad;Dreamy"))
        assertTrue(MoodRules.shouldWrite(false, false, "Sad;Dreamy", "Calm"))
        assertFalse(MoodRules.shouldWrite(false, false, "", "Calm"))
    }

    @Test fun aDeviceFollowingTheOthersMoodsLeavesThemInTheFile() {
        assertFalse(MoodRules.shouldWrite(true, true, "Happy", "Sad"))
        assertTrue(MoodRules.shouldWrite(true, false, "Happy", "Sad"))
    }
}
