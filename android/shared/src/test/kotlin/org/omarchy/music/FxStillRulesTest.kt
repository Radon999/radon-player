package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class FxStillRulesTest {
    private val still = setOf("moon", "mountains", "skyline", "grid", "sun", "pines")
    private fun runs(vararg k: String, max: Int = 2) = FxStillRules.runs(k.toList(), { it in still }, max)

    @Test fun theOrderIsKept() {
        val keys = listOf("moon", "twinkle", "mountains", "skyline", "rain")
        assertEquals(keys, FxStillRules.runs(keys, { it in still }).flatMap { it.keys })
    }

    @Test fun stillOnesNextToEachOtherAreOnePicture() {
        assertEquals(listOf(FxStillRules.Run(listOf("twinkle"), false), FxStillRules.Run(listOf("mountains", "skyline"), true),
            FxStillRules.Run(listOf("rain"), false)), runs("twinkle", "mountains", "skyline", "rain"))
    }

    @Test fun atMostTwoPicturesTheBiggestRuns() {
        val r = runs("moon", "twinkle", "mountains", "skyline", "rain", "grid", "sun", "pines", "snow")
        assertEquals(listOf(listOf("mountains", "skyline"), listOf("grid", "sun", "pines")), r.filter { it.kept }.map { it.keys })
        // the one left out is drawn each frame, together with the moving one after it
        assertEquals(listOf("moon", "twinkle"), r.first().keys)
        assertEquals(false, r.first().kept)
    }

    @Test fun movingOnesAreNeverKept() {
        assertEquals(listOf(FxStillRules.Run(listOf("twinkle", "rain"), false)), runs("twinkle", "rain"))
    }

    @Test fun noPicturesWhenNoneAreAllowed() {
        assertEquals(listOf(FxStillRules.Run(listOf("moon", "twinkle", "grid"), false)), runs("moon", "twinkle", "grid", max = 0))
    }

    @Test fun nothingOnIsNothing() { assertEquals(emptyList<FxStillRules.Run>(), runs()) }
}
