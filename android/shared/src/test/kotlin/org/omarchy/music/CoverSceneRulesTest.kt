package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Now playing preset: a scene (effects and visualizers) for whatever colour a cover is. */
class CoverSceneRulesTest {
    /** The first of the colour's five: the scene that colour always had. */
    private fun name(rgb: Int) = CoverSceneRules.scenes(rgb)!![0].name

    @Test fun aSceneForEachColourRoundTheWheel() {
        assertEquals("Embers", name(0xD8201C))          // red
        assertEquals("Lantern light", name(0xE8842A))   // orange
        assertEquals("Sunrise", name(0xE6CF2E))       // yellow
        assertEquals("Forest", name(0x2E9E3C))          // green
        assertEquals("Reef", name(0x1FB8A8))            // teal
        assertEquals("Open sky", name(0x2AA0E0))        // sky blue
        assertEquals("Rain", name(0x2E4FD0))            // blue
        assertEquals("Galaxy", name(0x6A2ED0))          // violet
        assertEquals("Dream", name(0xB42ED0))           // purple
        assertEquals("Rose quartz", name(0xE02E90))         // pink
        assertEquals("a red just under 360 degrees is still red", "Embers", name(0xD81C3A))
    }

    @Test fun coversWithNoColourAndTheVeryDarkAndVeryPale() {
        assertEquals("Noir", name(0x141414))
        assertEquals("Silver", name(0x808080))
        assertEquals("Mist", name(0xE6E6E6))
        assertEquals("a dark cover with a colour to it", "Night", name(0x0A1030))
        assertEquals("a pale cover with a colour to it", "Daylight", name(0xFFE0EC))
        assertNull("no cover: no scene, the app as you set it", CoverSceneRules.scene(null))
    }

    @Test fun thereAreAlwaysFiveToPickFrom() {
        var n = 0
        for (r in 0..255 step 15) for (g in 0..255 step 15) for (b in 0..255 step 15) {
            val rgb = (r shl 16) or (g shl 8) or b
            val five = CoverSceneRules.scenes(rgb)!!
            assertTrue("fifteen to twenty for a colour (8.1: eighteen taken out)", five.size in 15..20)
            for (s in five) assertTrue(s.fx.isNotEmpty() && s.vis.isNotEmpty() && s.bottom.isNotEmpty())
            assertTrue(CoverSceneRules.scene(rgb) in five); n++
        }
        assertTrue(n > 4000)
        assertEquals("seventeen colours", 17, CoverSceneRules.GROUPS.size)
        assertEquals("322 scenes (340 less the eighteen taken out in 8.1), each with a name of its own", 322, CoverSceneRules.ALL.map { it.name }.toSet().size)
        // and no two of them the same thing under two names, but for Abyss (dark covers) and Jellyfish bloom (sea green):
        // since 5.3.39 both are the Ocean with jellyfish, by the owner's call, each in its own colour
        assertEquals("and no two of them the same thing under two names", 321, CoverSceneRules.ALL.map { Triple(it.fx, it.vis, it.bottom) }.toSet().size)
        assertEquals(listOf("Abyss", "Jellyfish bloom"), CoverSceneRules.ALL.groupBy { Triple(it.fx, it.vis, it.bottom) }.values.filter { it.size > 1 }.flatten().map { it.name })
        // every one of the twelve colours is reached
        assertEquals(12, (0 until 360 step 5).map { h -> CoverSceneRules.scenes(hslRgb(h.toFloat()))!![0].name }.toSet().size)
    }

    @Test fun oneOfTheFiveByChanceAndNeverTheOneJustOn() {
        val red = 0xD8201C
        val five = CoverSceneRules.scenes(red)!!
        assertEquals(listOf("Embers", "Volcano", "Ruby", "Fire dance", "Red planet", "Magma", "Opening night", "Blood moon", "Candlelight", "Red silk",
            "Lava flow", "Red canyon", "Shrine gate", "Red lanterns", "Poppy field", "Rock show", "Rose garden", "Hearth", "Fire festival", "Cherry cola"), five.map { it.name })
        val rnd = kotlin.random.Random(7)
        val seen = HashSet<String>()
        var last: CoverSceneRules.Scene? = null
        repeat(600) {
            val s = CoverSceneRules.scene(red, last, rnd)!!
            assertTrue("a red scene", s in five)
            assertTrue("not the one that was just on", s != last)
            seen += s.name; last = s
        }
        assertEquals("all twenty turn up", 20, seen.size)
        // the scene before was another colour's: any of the five may come
        val all = HashSet<String>(); repeat(600) { all += CoverSceneRules.scene(red, CoverSceneRules.NOIR[0], rnd)!!.name }
        assertEquals(20, all.size)
        assertNull(CoverSceneRules.scene(null, last, rnd))
    }

    @Test fun theBackdropKeepsTheCoversColoursDarkEnoughToReadOn() {
        // teal sky above, a red coat in the middle, wet navy road below
        val back = CoverSceneRules.backdrop(listOf(0x4FC4C8, 0xB03A48, 0x1B2A5C))!!
        assertEquals(3, back.size)
        val hues = back.map { CoverSceneRules.hsl(it).first }
        assertTrue("teal stays teal: " + hues[0], hues[0] in 170f..195f)
        assertTrue("red stays red: " + hues[1], hues[1] > 340f || hues[1] < 10f)
        assertTrue("navy stays navy: " + hues[2], hues[2] in 215f..240f)
        for (c in back) { val l = CoverSceneRules.hsl(c).third; assertTrue("white text reads on it: $l", l in 0.13f..0.38f) }
        assertEquals("white becomes a dark grey, not a colour", 0f, CoverSceneRules.hsl(CoverSceneRules.backdrop(listOf(0xFFFFFF, 0xFFFFFF))!![0]).second, 0.02f)
        assertNull(CoverSceneRules.backdrop(listOf(0x4FC4C8)))
    }

    /** A strong mid-bright colour of that hue. */
    private fun hslRgb(h: Float): Int {
        val c = 0.8f; val x = c * (1 - kotlin.math.abs((h / 60f) % 2 - 1)); val m = 0.1f
        val (r, g, b) = when ((h / 60f).toInt()) { 0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x); 3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x) }
        return (((r + m) * 255).toInt() shl 16) or (((g + m) * 255).toInt() shl 8) or ((b + m) * 255).toInt()
    }

    @Test fun energyScenesGoByTheSongNotTheCover() {
        assertEquals("ten steps, five each but where one was taken out (8.1)", listOf(5, 5, 5, 4, 5, 4, 3, 5, 5, 5), CoverScenes8.ENERGY.map { it.size })
        val every = CoverSceneRules.ALL + EnergySceneRules.ALL
        assertEquals("every scene of either kind has a name of its own", 368, every.map { it.name }.toSet().size)
        assertEquals("the calmest", "Quiet shore", EnergySceneRules.scenes(1)[0].name)
        assertEquals("the liveliest", "Disco inferno", EnergySceneRules.scenes(10)[0].name)
        // liveliness to a step: the Mood check's calm line is 3, its lively line 8, the ends 1 and 10
        assertEquals(1, EnergySceneRules.step(0.0)); assertEquals(3, EnergySceneRules.step(0.28)); assertEquals(8, EnergySceneRules.step(0.68)); assertEquals(10, EnergySceneRules.step(1.0))
        var last = 0
        for (i in 0..100) { val st = EnergySceneRules.step(i / 100.0); assertTrue(st in 1..10 && st >= last); last = st }
        // a song not listened to yet: by its moods, else the middle
        assertEquals(5, EnergySceneRules.step(null)); assertEquals(8, EnergySceneRules.step(null, listOf("Party", "Happy"))); assertEquals(3, EnergySceneRules.step(null, listOf("Chill")))
        assertEquals(5, EnergySceneRules.step(null, listOf("Chill", "Hype")))
        val loudFast = SoundFeatures(loud = -7.0, range = 6.0, bpm = 150.0, beat = 0.9, onsets = 6.0)
        val softSlow = SoundFeatures(loud = -28.0, range = 4.0, bpm = 70.0, beat = 0.1, onsets = 0.5)
        assertTrue("a loud fast song is near the top: " + EnergySceneRules.step(loudFast), EnergySceneRules.step(loudFast) >= 8)
        assertTrue("a soft slow one near the bottom: " + EnergySceneRules.step(softSlow), EnergySceneRules.step(softSlow) <= 3)
        assertEquals("Energy 3: Gentle", EnergySceneRules.name(3))
    }
}
