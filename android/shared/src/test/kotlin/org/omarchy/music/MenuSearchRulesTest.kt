package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuSearchRulesTest {
    private val R = MenuSearchRules
    private val fx = listOf("Peacock feathers" to "A fan of peacock feathers rising from the bottom", "★ Blossom branches" to "Branches in blossom along the top",
        "Dandelion seeds" to "Seeds drifting by", "Café lights" to "Warm lights, like feathers of light")

    @Test fun everyWordAnyOrderAnyCapitals() {
        assertTrue(R.matches("PEACOCK", "Peacock feathers"))
        assertTrue(R.matches("feath pea", "Peacock feathers"))
        assertFalse(R.matches("peacock rain", "Peacock feathers"))
        assertTrue(R.matches("  ", "anything")); assertTrue(R.matches("", null))
    }

    @Test fun accentsAndStarsDontMatter() {
        assertTrue(R.matches("cafe", "Café lights"))
        assertTrue(R.matches("blossom br", "★ Blossom branches"))
    }

    @Test fun descriptionAndSectionAreSearchedNameFirst() {
        val found = R.found("feathers", fx, { it.first }, { it.second })
        assertEquals(listOf("Peacock feathers", "Café lights"), found.map { it.first })
        assertEquals(listOf("Dandelion seeds"), R.found("drifting", fx, { it.first }, { it.second }).map { it.first })
        assertEquals(fx, R.found(" ", fx, { it.first }, { it.second }))
        assertEquals(emptyList<Pair<String, String>>(), R.found("zzz", fx, { it.first }, { it.second }))
    }
}
