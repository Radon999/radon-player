package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetMoreRulesTest {
    private val R = PresetMoreRules
    @Test fun whatIsWrittenIsReadBack() {
        for (m in listOf(PresetMoreRules.More(100, 45, "", "pink", null, "mycolour-a1"), PresetMoreRules.More(0, 10, "card-3", "", "gold", null), PresetMoreRules.More(clip = "")))
            assertEquals(m, R.read(R.write(m)))
    }
    @Test fun aPresetFromBeforeHoldsNone() { assertNull(R.read(emptyList())); assertNull(R.read(listOf("", "", "", ""))) }
    @Test fun onlyWhatIsHeldHasToMatch() {
        val here = PresetMoreRules.More(80, 50, "", "pink", null, "")
        assertTrue(PresetMoreRules.More().matches(here)); assertTrue(PresetMoreRules.More(vibrancy = 80, one = "pink").matches(here))
        assertFalse(PresetMoreRules.More(vibrancy = 100).matches(here)); assertFalse(PresetMoreRules.More(bottom = "gold").matches(here))
    }
    @Test fun aColourYouMadeGoesWithAShareCode() {
        val colour = ShareCodeRules.STORES.entries.first { it.key.contains("colo") }
        val key = colour.value + "abc"
        val line = (List(15) { "x" } + R.write(PresetMoreRules.More(100, 50, "", key))).joinToString("|")
        assertTrue(key in ShareCodeRules.mentions(line))
    }
    @Test fun theVideosBarsFollowTheSound() {
        val rate = 44100
        // a second of silence, then a low hum
        val l = Spectrum.levels(rate * 2, rate, 24, 2.0) { i -> if (i < rate) 0f else kotlin.math.sin(2 * Math.PI * 110 * i / rate).toFloat() * 0.8f }
        assertEquals(48, l.size)
        assertTrue("silence: nothing", l[10].all { it < 0.05f })
        assertTrue("the hum: the low bands", l[40].take(20).max() > 0.6f)
        assertTrue("and not the high ones", l[40].takeLast(15).max() < 0.3f)
    }
}
