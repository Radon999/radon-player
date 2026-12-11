package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSpecRulesTest {
    private val R = ThemeSpecRules

    @Test fun aThemeComesBackAsItWasKept() {
        val s = ThemeSpec("mytheme-a1", "Cosy", small = 12f, card = 22f, big = 30f, pill = 8f, font = "serif", titleFont = "cursive",
            titleItalic = true, weight = 100, text = 1.05f, title = 1.2f, tracking = 0.02f, titleTracking = 0.1f, space = 1.3f,
            art = 0.9f, icon = 1.2f, cards = "glass", border = 1.5f, line = 0f, lineWidth = 1f, dashed = true, quiet = 0.8f)
        assertEquals(s, R.decode(R.encode(s)))
    }

    @Test fun standardIsTheStartingPoint() {
        val s = R.decode("mytheme-b|Plain|")!!
        assertEquals(ThemeSpec("mytheme-b", "Plain"), s)
        assertEquals("an older line, missing what came later, still reads", 1.3f, R.decode("mytheme-c|Old|space=1.3")!!.space)
    }

    @Test fun notOneOfOurs() {
        assertNull(R.decode("mine-xyz|A layout|whatever"))
        assertNull(R.decode("rubbish"))
    }

    @Test fun keptInRange() {
        val s = R.decode("mytheme-d|Wild|small=999;weight=750;text=9;font=comic;cards=bubbles;quiet=0.1;pill=-5")!!
        assertEquals(30f, s.small); assertEquals(300, s.weight); assertEquals(1.3f, s.text)
        assertEquals("sans", s.font); assertEquals("none", s.cards); assertEquals(0.5f, s.quiet); assertEquals(-1f, s.pill)
    }

    @Test fun aNameCantBreakTheLine() {
        val s = R.decode(R.encode(ThemeSpec("mytheme-e", "A|B;C\nD")))!!
        assertEquals("A/B,C D", s.name)
    }

    @Test fun randomizeStaysReadable() {
        val r = kotlin.random.Random(5)
        repeat(200) {
            val s = R.random("mytheme-r", "Random", r)
            assertEquals(s, R.tidy(s))
            assertTrue(s.text in 0.9f..1.15f && s.quiet >= 0.65f)
            assertEquals(s, R.decode(R.encode(s)))
        }
    }

    @Test fun smallTextCanBeStrongerAsWellAsFainter() {
        val s = R.decode(R.encode(ThemeSpec("mytheme-q", "Strong", quiet = 1.6f)))!!
        assertEquals(1.6f, s.quiet)
        assertEquals(2f, R.decode("mytheme-q|Too much|quiet=9")!!.quiet)
        assertEquals(1f, R.decode("mytheme-q|Older|small=4")!!.quiet)   // a theme made before says nothing: as it was
    }
}
