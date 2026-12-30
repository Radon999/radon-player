package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.SoundPlaceRules.Kind.*

/** The equalizer goes by where the music really comes out. */
class SoundPlaceRulesTest {
    @Test fun headphonesWithTheMusicCountWithAndroidAutoOnToo() {
        assertTrue(SoundPlaceRules.goBy(BLUETOOTH, auto = true))
        assertTrue(SoundPlaceRules.goBy(WIRED, auto = true))
        for (k in listOf(OTHER, CAR, SPEAKER)) assertFalse("$k", SoundPlaceRules.goBy(k, auto = true))
        for (k in listOf(BLUETOOTH, CAR, USB, WIRED, SPEAKER)) assertTrue("$k", SoundPlaceRules.goBy(k, auto = false))
        assertFalse(SoundPlaceRules.goBy(OTHER, auto = false))
    }

    @Test fun betweenTwoSongsItStaysWhereItWas() {
        val m = SoundPlaceRules.Memory<String>()
        assertEquals("nothing heard yet", "car", m.next(null, false, "a", "car", 0))
        assertEquals("buds", m.next("buds", true, "a", "car", 100))
        assertEquals("a song starting", "buds", m.next(null, true, "a", "car", 200))
        assertEquals("paused", "buds", m.next(null, false, "a", "car", 60_000))
        assertEquals("something connected or left: worked out afresh", "car", m.next(null, false, "b", "car", 61_000))
    }

    @Test fun anOutputThatWontSayIsNotRememberedForLong() {
        val m = SoundPlaceRules.Memory<String>()
        m.next("buds", true, "a", "car", 0)
        assertEquals("buds", m.next(null, true, "a", "car", 1_000))
        assertEquals("car", m.next(null, true, "a", "car", 4_100))
        assertEquals("car", m.next(null, false, "a", "car", 5_000))
    }

    @Test fun theCarTakingItBackIsTheCarAgain() {
        val m = SoundPlaceRules.Memory<String>()
        m.next("buds", true, "a", "car", 0)
        assertEquals("car", m.next("car", true, "a", "car", 10))
        assertEquals("car", m.next(null, true, "a", "car", 20))
    }
}
