package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindRulesTest {
    private val R = WindRules

    @Test fun stillMostOfTheTimeThenAGust() {
        val samples = (0 until 1400).map { R.gust(it / 10f) }
        val blowing = samples.count { it > 0.01f }
        assertTrue("blowing now and then, not all the time: $blowing", blowing in 250..450)
        assertTrue(samples.max() > 0.99f)
        assertTrue(samples.all { it in 0f..1f })
    }

    @Test fun windBlownOnlyGrowsAndAWholeGustIsHalfItsLength() {
        var last = R.blown(0f)
        for (i in 1..3000) { val b = R.blown(i / 10f); assertTrue(b >= last - 1e-4f); last = b }
        assertEquals(R.GUST / 2f, R.blown(100f + R.CYCLE) - R.blown(100f), 1e-3f)
    }

    @Test fun aLeafIsCarriedOnlyByTheWindSinceItFell() {
        // between gusts, a leaf that fell after the last one hasn't been blown at all
        val still = (0 until 140).map { it / 10f }.first { R.gust(it) == 0f && R.gust(it - 0.5f) == 0f && R.gust(it - 1f) == 0f }
        assertEquals(0f, R.carried(still, 0.5f), 1e-4f)
        // one that fell before a whole gust has been carried a whole gust's worth
        assertEquals(R.GUST / 2f, R.carried(50f, R.CYCLE), 1e-3f)
    }
}
