package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardHoldRulesTest {
    @Test fun theSongIsPausedBeforeItsEndOrItsCrossfade() {
        assertEquals(198.5, CardHoldRules.stopAt(200.0, false, 6.0)!!, 0.001)
        assertEquals("before the crossfade is got ready", 188.5, CardHoldRules.stopAt(200.0, true, 6.0)!!, 0.001)
        assertEquals("too short for a crossfade: its end", 13.5, CardHoldRules.stopAt(15.0, true, 6.0)!!, 0.001)
        assertNull(CardHoldRules.stopAt(3.0, false, 6.0))
    }
    @Test fun itPausesOnceAndAgainOnlyAfterGoingBack() {
        var r = CardHoldRules.step(100.0, 198.5, true); assertEquals(false to true, r)
        r = CardHoldRules.step(198.6, 198.5, r.second); assertEquals("paused", true to false, r)
        r = CardHoldRules.step(199.0, 198.5, r.second); assertEquals("you pressed play: it plays on", false to false, r)
        r = CardHoldRules.step(50.0, 198.5, r.second); assertEquals("gone back: set again", false to true, r)
        assertTrue(CardHoldRules.step(198.5, 198.5, r.second).first)
    }
}
