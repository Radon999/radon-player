package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class FxLayerRulesTest {
    private val sky = setOf("stars", "moon", "lightning")

    @Test fun lightningGoesBehindTheScenery() {
        val o = FxLayerRules.order(listOf("mountains", "stars", "lightning", "pines", "beat-bolt", "moon"), { it in sky })
        assertEquals(listOf("stars", "moon", "lightning", "beat-bolt", "mountains", "pines"), o)
    }

    @Test fun theOceanIsBehindEverything() {
        val o = FxLayerRules.order(listOf("jellyfish", "coral", "stars", "ocean", "bubbles"), { it in sky })
        assertEquals(listOf("ocean", "stars", "jellyfish", "coral", "bubbles"), o)
    }

    @Test fun nothingLostOrAdded() {
        val keys = listOf("rain", "lightning", "wheat", "autumntree")
        assertEquals(keys.toSet(), FxLayerRules.order(keys, { it in sky }).toSet())
        assertEquals(keys.size, FxLayerRules.order(keys, { it in sky }).size)
    }

    @Test fun withoutLightningTheOrderStays() {
        val keys = listOf("mountains", "stars", "pines", "moon")
        assertEquals(listOf("stars", "moon", "mountains", "pines"), FxLayerRules.order(keys, { it in sky }))
    }
}
