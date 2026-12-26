package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.57) The DJ's look-ups are kept for three days. */
class KeptLookupRulesTest {
    private val day = 86_400L
    private val now = 1_000 * day

    @Test fun goodForThreeDays() {
        assertTrue(KeptLookupRules.fresh(now - 2 * day, now))
        assertFalse(KeptLookupRules.fresh(now - 3 * day, now))
        assertFalse("never got", KeptLookupRules.fresh(0, now))
        assertFalse("a clock set back: asked again", KeptLookupRules.fresh(now + day, now))
    }

    @Test fun theOldOnesAndThoseOverTheMostGo() {
        assertEquals(setOf("a", "b"), KeptLookupRules.keep(listOf("a" to now - day, "b" to now - 10, "old" to now - 5 * day), now))
        val many = (1..KeptLookupRules.MOST + 50).map { "k$it" to now - it }
        val kept = KeptLookupRules.keep(many, now)
        assertEquals(KeptLookupRules.MOST, kept.size)
        assertTrue("k1" in kept); assertFalse("k${KeptLookupRules.MOST + 50}" in kept)
    }
}
