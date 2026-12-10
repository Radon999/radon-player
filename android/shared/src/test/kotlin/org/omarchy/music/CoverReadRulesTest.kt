package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverReadRulesTest {
    private val R = CoverReadRules
    private fun slot(name: String) = SceneBookRules.COLOURS.indexOfFirst { it.first == name }

    /** A cover of 100 × 100 pixels made of colours, each filling its share (rows from the top). */
    private fun cover(vararg parts: Pair<Int, Int>): IntArray {
        val px = IntArray(100 * 100); var row = 0
        for ((rgb, rows) in parts) { for (y in row until row + rows) for (x in 0 until 100) px[y * 100 + x] = 0xFF shl 24 or rgb; row += rows }
        return px
    }
    private fun read(vararg parts: Pair<Int, Int>) = R.read(cover(*parts), 100, 100)!!

    @Test fun darkRedCoverIsRed() {
        // as Sanctuary: mostly a dark red, some black, a bright red and a little pink
        val r = read(0x3A0A0C to 55, 0x050505 to 25, 0xC81E1E to 15, 0xE85A9A to 5)
        assertEquals("Red", SceneBookRules.COLOURS[r.main].first)
        assertEquals(slot("Red"), CoverSceneRules.slot(r.rgb))   // the scenes read it as Red too
        assertEquals(listOf(slot("Black and white"), slot("Pink")), r.subs)
    }

    @Test fun darkShadesAloneAreVeryDark() {
        // all dark red, no brighter red anywhere: Very dark; with some bright red: Red
        assertEquals(slot("Very dark"), read(0x2A0608 to 90, 0x101010 to 10).main)
        assertEquals(slot("Red"), read(0x2A0608 to 85, 0xC81E1E to 5, 0x101010 to 10).main)
    }

    @Test fun mostPresentFirstThenNextThenALittle() {
        val r = read(0x2E4FD0 to 50, 0xE8842A to 30, 0x2E9E3C to 3, 0xFFFFFF to 17)
        assertEquals(slot("Blue"), r.main)
        assertEquals(listOf(slot("Orange"), slot("Misty")), r.subs)
        assertTrue(r.shares[0] > r.shares[1] && r.shares[1] > r.shares[2])
    }

    @Test fun aSpeckIsNoSubColour() {
        val r = read(0x2E9E3C to 90, 0xD8201C to 9, 0x2E4FD0 to 1)
        assertEquals(slot("Green"), r.main)
        assertEquals(listOf(slot("Red")), r.subs)   // 1% blue: too little
    }

    @Test fun colourlessCoversStayColourless() {
        assertEquals(slot("Black and white"), read(0x101010 to 70, 0xF0F0F0 to 30).main)
        assertEquals(slot("Grey"), read(0x808080 to 100).main)
        assertEquals(slot("Misty"), read(0xDADADA to 100).main)
        assertEquals(slot("Very dark"), read(0x0A1030 to 100).main)
        assertEquals(slot("Very pale"), read(0xFFE0EC to 100).main)
    }

    @Test fun mainColourAlwaysReadsAsItsSlot() {
        for ((name, rgb) in SceneBookRules.COLOURS) {
            val r = read(rgb to 100)
            assertEquals(name, SceneBookRules.COLOURS[r.main].first)
            assertEquals(name, SceneBookRules.COLOURS[CoverSceneRules.slot(r.rgb)!!].first)
        }
    }

    @Test fun blackCountsHalf() {
        // 55% black, 45% teal: the black counts half, so teal is the main colour
        assertEquals(slot("Teal"), read(0x000000 to 55, 0x1FB8A8 to 45).main)
    }

    @Test fun backdropMainColourFirstAndMost() {
        assertEquals(listOf(1, 1, 1, 2, 3), R.bands(1, listOf(2, 3), true))   // the main colour: the top half and more
        assertEquals(listOf(1, 1, 2), R.bands(1, listOf(2), true))
        assertEquals(listOf(1, 1), R.bands(1, listOf(2, 3), false))           // sub-colours off: the main colour alone
        assertEquals(listOf(1, 1), R.bands(1, emptyList(), true))
    }

    @Test fun subColoursComeWithTheirOwnColour() {
        val r = read(0x2E4FD0 to 60, 0xE8842A to 30, 0x2E9E3C to 10)
        assertEquals(r.subs.size, r.subRgb.size)
        assertEquals(r.subs, r.subRgb.map { CoverSceneRules.slot(it) })
    }

    @Test fun aWhiteCoverIsMistyHoweverItWasDecoded() {
        // a white cover with a small blue bubble (what's the use): a phone and a PC decode its white a hair differently
        // (pure white, or a touch warm or cool), which the old reading took for Misty on one and Very pale on the other
        for (white in listOf(0xFFFFFF, 0xFFFEFC, 0xFCFEFF, 0xFFFDFE, 0xF8F8F8)) {
            val r = read(white to 90, 0x1E78F0 to 10)
            assertEquals("Misty", SceneBookRules.COLOURS[r.main].first)
            assertEquals(slot("Misty"), CoverSceneRules.slot(r.rgb))
            assertEquals(listOf(slot("Blue")), r.subs.map { if (it == slot("Sky blue")) slot("Blue") else it })
        }
    }

    @Test fun nothingToRead() = assertNull(R.read(IntArray(0), 0, 0))
}
