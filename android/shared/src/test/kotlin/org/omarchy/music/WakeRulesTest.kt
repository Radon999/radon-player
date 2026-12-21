package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeRulesTest {
    @Test fun onlyHeyDjListenIsListenedFor() {
        val text = WakeRules.keywordsText()
        assertTrue(text.contains("▁HE Y ▁ D ▁ J ▁LI S T EN @hey_dj_listen\n"))
        assertFalse(text.contains("hey_radon"))   // (8.4.36, the owner's) it once woke by itself
        assertEquals(WakeRules.PHRASES.size, text.lines().count { it.isNotBlank() })
        assertEquals(setOf("hey dj listen"), WakeRules.PHRASES.map { it.second }.toSet())
        // (8.4.35, the owner's) a song of theirs says "hey DJ": "Hey DJ" alone wakes nothing
        assertTrue(WakeRules.PHRASES.filter { it.second == "hey dj listen" }.all { "▁LI" in it.first })
    }

    @Test fun aSpottedKeywordIsAWakeWord() {
        assertEquals("hey dj listen", WakeRules.wakeOf("hey_dj_listen"))
        assertNull(WakeRules.wakeOf("hey_dj"))
        assertNull(WakeRules.wakeOf("HEY_RADON"))   // (8.4.36) no longer a wake word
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
