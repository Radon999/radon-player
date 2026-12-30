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
    /** (30 Dec 2026, the owner's: "I want these to be a part of presets as well") The sizes, the phone's and the PC's apart. */
    @Test fun theSizesAreHeldForEachDeviceApart() {
        val phone = PresetMoreRules.Sizes(110, 100, 150, 80); val pc = PresetMoreRules.Sizes(125, 90, 100, 100)
        for (m in listOf(PresetMoreRules.More(100, 45, "", phone = phone), PresetMoreRules.More(1, 2, pc = pc), PresetMoreRules.More(phone = phone, pc = pc))) assertEquals(m, R.read(R.write(m)))
        assertEquals("one without sizes is written as it always was", 6, R.write(PresetMoreRules.More(100)).size)
        val onPhone = PresetMoreRules.More(80, phone = phone)
        assertEquals(phone, onPhone.sizes(true)); assertNull("nothing for the PC: it leaves the PC's", onPhone.sizes(false))
        // saved over on the PC: the phone's stay in it; and again on the phone: the PC's do
        val both = PresetMoreRules.More(60, pc = pc).over(onPhone); assertEquals(PresetMoreRules.More(60, phone = phone, pc = pc), both)
        assertEquals(PresetMoreRules.More(5, phone = pc, pc = pc), PresetMoreRules.More(5, phone = pc).over(both)); assertEquals(onPhone, onPhone.over(null))
        // the one in use: by this device's sizes only
        assertTrue(both.matches(PresetMoreRules.More(60, phone = phone))); assertTrue(both.matches(PresetMoreRules.More(60, pc = pc)))
        assertFalse(both.matches(PresetMoreRules.More(60, phone = PresetMoreRules.Sizes())))
        assertNull(PresetMoreRules.Sizes.read("110,100")); assertNull(PresetMoreRules.Sizes.read("a,b,c,d")); assertNull(PresetMoreRules.Sizes.read(null))
        assertEquals("nonsense is kept within what each can be", PresetMoreRules.Sizes(250, 50, 200, 30), PresetMoreRules.Sizes.read("900,1,999,3"))
        // a share code has none of them, and all the rest
        val line = (List(R.AT) { "x$it" } + R.write(both)).joinToString("|")
        val shared = R.read(R.withoutSizes(line).split("|").drop(R.AT)); assertEquals(PresetMoreRules.More(60), shared)
        assertEquals("one with nothing to take out", "a|b|c", R.withoutSizes("a|b|c"))
    }
    @Test fun theShuffleCanLeaveTheSizes() { assertEquals(setOf("size"), PresetShuffleRules.read("size")); assertEquals("Left as you set them: Size", PresetShuffleRules.note(setOf("size"))) }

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
