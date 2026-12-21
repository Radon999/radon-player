package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelRulesTest {
    @Test fun threeChoicesCheapestFirst() {
        assertEquals(listOf("cheapest", "balanced", "best"), AiModelRules.ALL.map { it.id })
        assertEquals("claude-haiku-5-5", AiModelRules.DEFAULT.model)
        assertEquals("claude-opus-5-5", AiModelRules.of("best").model)
        assertEquals(AiModelRules.DEFAULT, AiModelRules.of("nonsense"))
        assertEquals(AiModelRules.DEFAULT, AiModelRules.of(""))
    }

    @Test fun everyChoiceSaysWhatItCosts() {
        for (c in AiModelRules.ALL) {
            val l = AiModelRules.line(c)
            assertTrue(l, "a song" in l && "for 4,000 songs" in l && c.name in l)
        }
        assertTrue(AiModelRules.fallbacks(AiModelRules.of("best")))
        assertTrue(!AiModelRules.fallbacks(AiModelRules.of("cheapest")))
    }
}
