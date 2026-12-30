package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.0.2) Speech recognition that gives up at once isn't started again several times a second. */
class VoiceRetryRulesTest {
    @Test fun oneThatListenedIsStartedAgainAtOnce() = assertEquals(150L, VoiceRetryRules.waitMs(ranMs = 4000, starts = 5))

    @Test fun afterTwoThatGaveUpAtOnceTheOtherKindGetsATurn() =
        assertEquals(listOf(false, false, true, false, true), (0..4).map(VoiceRetryRules::onDevice))

    @Test fun oneThatGaveUpAtOnceWaitsLongerEachTime() {
        val waits = (1..8).map { VoiceRetryRules.waitMs(ranMs = 50, starts = it) }
        assertTrue(waits.all { it >= 600 })
        assertEquals(waits.sorted(), waits)
        assertEquals(3000L, waits.last())
        // within the ten seconds to answer: a handful of starts, not dozens
        var t = 0L; var n = 0
        while (t < 10_000) { n++; t += 50 + VoiceRetryRules.waitMs(50, n) }
        assertTrue("$n starts", n <= 7)
    }
}
