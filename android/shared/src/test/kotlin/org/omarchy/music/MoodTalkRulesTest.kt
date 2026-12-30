package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoodTalkRulesTest {
    @Test fun everyMoodRemarkIsOne() {
        for (k in listOf("mood-week", "mood-next:a|b", "mood-month:Calm", "mood-hype", "c-moodclash:x", "c-energy:x")) assertTrue(k, MoodTalkRules.tells(k))
        for (k in listOf("c-never:x", "c-meaning:x", "hours:x", "top-artist-month", "genre-song:x")) assertFalse(k, MoodTalkRules.tells(k))
    }
    @Test fun whatASongIsAboutStaysUnlessItNamesAMood() {
        assertTrue(MoodTalkRules.namesMood("a bittersweet look back at a summer")); assertTrue(MoodTalkRules.namesMood("feeling Sad after a breakup"))
        assertFalse(MoodTalkRules.namesMood("pushing through a hard year with friends")); assertFalse(MoodTalkRules.namesMood("a crusade for the lost"))
    }
}
