package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoodWhyTest {
    @Test fun eachMoodSaysWhatPutItThere() {
        val lines = MoodWhyRules.lines(listOf("Sad", "Calm"), mapOf("Sad" to mapOf("sound" to 0.6, "words" to 0.3, "tags" to 0.1, "genre" to -0.2),
            "Calm" to mapOf("sound" to 0.5)))
        assertEquals("Sad: the sound 60%, the words 30%, Last.fm's tags 10%", lines[0])
        assertEquals("Calm: the sound 100%", lines[1])
    }

    @Test fun theSoundInPlainWords() {
        val w = MoodWhyRules.soundWords(SoundFeatures(loud = -16.0, range = 10.0, bpm = 72.0, beat = 0.15, bright = 1350.0, onsets = 2.0, major = -0.5))
        assertEquals("slow (72 BPM), quiet, warm and dark, minor key (a guess), a soft beat", w)
        assertEquals("Energy 7 of 10", MoodWhyRules.energy(7))
        val whole = SoundFeatures(loud = -12.0, bpm = 120.0, beat = 0.6, bright = 2400.0, major = 0.4, most = -9.0, calm = 0.25, lively = 0.5)
        assertTrue(MoodWhyRules.soundWords(whole), MoodWhyRules.soundWords(whole).endsWith("calm for 25% of it, lively for 50%"))
    }
}
