package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NowTopRulesTest {
    @Test fun theTopButtonsFitANarrowScreen() {
        val R = NowTopRules
        assertEquals("room enough: as ever", 10f, R.side(440f, 270f, 6), 0f)
        for (w in listOf(340f, 360f, 384f, 411f)) for (n in 5..8) {
            val fixed = 120f + 24f * n
            val s = R.side(w, fixed, n)
            assertTrue("$n icons on $w: $s", s in 1f..10f && (fixed + 2 * n * s <= w + 0.01f))
        }
        assertEquals("never on top of each other", 1f, R.side(200f, 300f, 8), 0f)
    }
}
