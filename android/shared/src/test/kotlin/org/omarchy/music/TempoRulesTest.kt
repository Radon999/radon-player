package org.omarchy.music

import org.junit.Test
import org.junit.Assert.assertEquals

class TempoRulesTest {
    @Test fun doubledIsHalved() = assertEquals(78.0, TempoRules.fix(157.0, 78.0), 0.001)
    @Test fun halvedIsDoubled() = assertEquals(140.0, TempoRules.fix(69.5, 140.0), 0.001)
    @Test fun aboutTheSameStays() = assertEquals(121.0, TempoRules.fix(121.0, 120.0), 0.001)
    @Test fun farApartStays() = assertEquals(100.0, TempoRules.fix(100.0, 130.0), 0.001)
    @Test fun noBeatStays() = assertEquals(0.0, TempoRules.fix(0.0, 90.0), 0.001)
    @Test fun unbelievableTidalIgnored() {
        assertEquals(160.0, TempoRules.fix(160.0, 0.0), 0.001)
        assertEquals(160.0, TempoRules.fix(160.0, 320.0), 0.001)
    }
    @Test fun threeAgainstTwoStays() = assertEquals(135.0, TempoRules.fix(135.0, 90.0), 0.001)
}
