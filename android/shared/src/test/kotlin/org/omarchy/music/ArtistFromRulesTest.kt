package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistFromRulesTest {
    private val R = ArtistFromRules

    @Test fun onlyMyMusicLeavesStreamingSongsOut() {
        assertTrue(R.keeps(R.MINE, yours = true)); assertFalse("a song you only streamed", R.keeps(R.MINE, yours = false))
    }

    @Test fun onlyStreamingLeavesYourOwnOut() {
        assertTrue(R.keeps(R.STREAM, yours = false)); assertFalse(R.keeps(R.STREAM, yours = true))
    }

    @Test fun everythingKeepsBoth() {
        assertTrue(R.keeps(R.ALL, true)); assertTrue(R.keeps(R.ALL, false))
    }

    @Test fun nothingChosenYetIsEverything() {
        assertEquals(R.ALL, R.of("")); assertEquals(R.ALL, R.of("rubbish")); assertEquals(R.MINE, R.of("mine"))
        assertEquals(3, R.NAMES.size)
    }
}
