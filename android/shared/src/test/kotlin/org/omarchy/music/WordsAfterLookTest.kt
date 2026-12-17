package org.omarchy.music

import org.junit.Test
import org.junit.Assert.assertEquals

class WordsAfterLookTest {
    private val ai = LyricsReading(mood = "Sad", confidence = 0.9, by = "ai", version = LyricsMood.AI_VERSION).tag()
    private val dev = LyricsReading(mood = "Happy", confidence = 0.6).tag()

    @Test fun aReadingInTheFileThatTheFileNoLongerShowsIsKeptAndWrittenAgain() {
        // the bug: the file didn't show its MOOD_LYRICS (couldn't be read, or another app rewrote its tags) and the AI's reading was dropped
        assertEquals(ai to false, WordsAfterLook.pick(ai, appInFile = true, fileWords = "", wiped = false))
    }

    @Test fun aReadingOnlyInTheAppIsKept() {
        assertEquals(ai to false, WordsAfterLook.pick(ai, appInFile = false, fileWords = "", wiped = false))
    }

    @Test fun theFilesReadingIsTakenWhenItIsTheSameOrBetter() {
        assertEquals(ai to true, WordsAfterLook.pick(dev, appInFile = true, fileWords = ai, wiped = false))
        assertEquals(ai to true, WordsAfterLook.pick("", appInFile = false, fileWords = ai, wiped = false))
    }

    @Test fun theAisReadingIsNeverReplacedByTheDevicesFromTheFile() {
        assertEquals(ai to false, WordsAfterLook.pick(ai, appInFile = false, fileWords = dev, wiped = false))
    }

    @Test fun onlyRemoveAllMoodsClearsIt() {
        assertEquals("" to false, WordsAfterLook.pick(ai, appInFile = true, fileWords = "", wiped = true))
    }
}
