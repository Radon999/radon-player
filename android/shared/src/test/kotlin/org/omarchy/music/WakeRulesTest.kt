package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeRulesTest {
    @Test fun bothWakeWordsAreListenedFor() {
        val text = WakeRules.keywordsText()
        assertTrue(text.contains("▁HE Y ▁ D ▁ J ▁LI S T EN @hey_dj_listen\n"))
        assertTrue(text.contains("▁HE Y ▁RA D ON @hey_radon\n"))
        assertEquals(WakeRules.PHRASES.size, text.lines().count { it.isNotBlank() })
        assertEquals(setOf("hey dj listen", "hey radon"), WakeRules.PHRASES.map { it.second }.toSet())
        // (8.4.35, the owner's) a song of theirs says "hey DJ": "Hey DJ" alone wakes nothing
        assertTrue(WakeRules.PHRASES.filter { it.second == "hey dj listen" }.all { "▁LI" in it.first })
    }

    @Test fun aSpottedKeywordIsAWakeWord() {
        assertEquals("hey dj listen", WakeRules.wakeOf("hey_dj_listen"))
        assertNull(WakeRules.wakeOf("hey_dj"))
        assertEquals("hey radon", WakeRules.wakeOf("HEY_RADON"))
        assertNull(WakeRules.wakeOf(""))
        assertNull(WakeRules.wakeOf("light_up"))
        assertNull(WakeRules.wakeOf(null))
    }

    @Test fun everyPhraseIsWordPieces() {
        // each phrase starts a word (▁) and has no letters in lower case (the model's pieces are capitals)
        for ((p, _) in WakeRules.PHRASES) {
            assertTrue(p, p.startsWith("▁"))
            assertEquals(p, p.uppercase(), p)
        }
    }
}
