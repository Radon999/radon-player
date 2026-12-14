package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4) The ⓘ texts: every mood explained, in the moods' order, and the DJ's text names its sets. */
class MoodGuideTest {
    @Test fun everyMoodIsExplained() {
        assertEquals(MoodRules.ALL, MoodGuideRules.MOODS.map { it.first })
        val text = MoodGuideRules.moods()
        for (m in MoodRules.ALL) assertTrue(m, text.contains("$m: "))
        assertTrue(text.contains("up to four"))
        assertTrue(MoodRules.MOST == 4)
    }

    @Test fun theDjTextNamesItsSets() {
        val text = MoodGuideRules.dj()
        for (n in listOf("On repeat", "Mood sets", "Deep cuts", "On this day", "300")) assertTrue(n, text.contains(n))
    }
}
