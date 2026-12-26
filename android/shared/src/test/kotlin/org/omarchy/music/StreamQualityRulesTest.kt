package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.57) A stream quality for Wi-Fi and one for mobile data, each picked by you. */
class StreamQualityRulesTest {
    @Test fun nothingChangesUntilTheMobileOneIsPicked() {
        assertEquals("flac24", StreamQualityRules.now("flac24", "", metered = true))
        assertEquals("flac16", StreamQualityRules.now("flac16", "", metered = true))
    }

    @Test fun eachNetworkHasItsOwn() {
        assertEquals("aac", StreamQualityRules.now("flac24", "aac", metered = true))
        assertEquals("flac24", StreamQualityRules.now("flac24", "aac", metered = false))
        assertEquals("hi-res on mobile data too, if that's what you pick", "flac24", StreamQualityRules.now("flac16", "flac24", metered = true))
    }

    @Test fun aKeptCopyAtLeastAsGoodIsPlayed() {
        assertTrue(StreamQualityRules.goodEnough(had = "flac24", want = "aac"))
        assertTrue(StreamQualityRules.goodEnough("flac16", "flac16"))
        assertFalse(StreamQualityRules.goodEnough(had = "aac", want = "flac24"))
        assertTrue("kept before this was noted", StreamQualityRules.goodEnough("", "flac24"))
    }
}
