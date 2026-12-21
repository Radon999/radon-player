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
    @Test fun theOtherDevicesTempoIsTaken() {
        assertEquals(true, TempoRules.takeOther(0, 0.0, 100, 78.0))     // not asked here yet
        assertEquals(true, TempoRules.takeOther(0, 0.0, 100, 0.0))      // asked there, Tidal didn't know it: no need to ask here
        assertEquals(true, TempoRules.takeOther(50, 0.0, 100, 78.0))    // Tidal didn't know it here, did there
        assertEquals(false, TempoRules.takeOther(50, 80.0, 100, 78.0))  // known here already
        assertEquals(false, TempoRules.takeOther(0, 0.0, 0, 0.0))       // not asked there either
    }
    @Test fun threeAgainstTwoStays() = assertEquals(135.0, TempoRules.fix(135.0, 90.0), 0.001)
}
