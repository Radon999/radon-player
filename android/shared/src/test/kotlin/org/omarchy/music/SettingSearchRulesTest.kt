package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingSearchRulesTest {
    private val R = SettingSearchRules

    @Test fun findsByName() {
        assertTrue(R.matches("queue", "Multiple queues"))
        assertTrue(R.matches("MULTI que", "Multiple queues"))
        assertFalse(R.matches("lyrics", "Multiple queues"))
    }

    @Test fun findsBySection() {
        assertTrue(R.matches("sync", "Tags", "Remote & sync › Sync"))
        assertTrue(R.matches("size now", "Size of Now playing", "General › Size"))
    }

    @Test fun findsByWhatItsInfoSays() {
        assertTrue(R.matches("120", "Smoothest screen (120 Hz)"))
        assertTrue(R.matches("refresh", "Smoothest screen", "Playback", "Asks the screen for its highest refresh rate"))
        // a short word is only looked for in the name and the section
        assertFalse(R.matches("hi", "Smoothest screen", "Playback", "Asks the screen for its highest refresh rate"))
    }

    @Test fun everyWordHasToBeFound() {
        assertFalse(R.matches("queue lyrics", "Multiple queues", "Your music"))
        assertTrue(R.matches("queue music", "Multiple queues", "Your music"))
    }

    @Test fun nothingTypedFindsNothing() {
        assertFalse(R.matches("", "Multiple queues"))
        assertFalse(R.matches("   ", "Multiple queues"))
    }

    @Test fun accentsDoNotMatter() { assertTrue(R.matches("cafe", "Café mode")) }
}
