package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimplisticRulesTest {
    private val R = SimplisticRules
    private fun flat(argb: Long, side: Int = 96) = IntArray(side * side) { argb.toInt() }
    private fun contrastWithWhite(argb: Int) = (0.915 + 0.05) / (R.luminance(argb) + 0.05)

    @Test fun whiteWritingReadsOnAnyCover() {
        val covers = listOf(flat(0xFFFFFFFF), flat(0xFFFFF000), flat(0xFF00FFFF), flat(0xFF000000), flat(0xFFE04060),
            IntArray(96 * 96) { if (it % 96 < 48) 0xFFFFFFFF.toInt() else 0xFF000000.toInt() },
            IntArray(96 * 96) { if (it / 96 in 30..60 && it % 96 in 30..60) 0xFFFFFFFF.toInt() else 0xFF101010.toInt() })
        for (c in covers) for (p in R.backdrop(c, 96, 96)) assertTrue("${Integer.toHexString(p)}", contrastWithWhite(p) >= 4.5)
    }

    @Test fun keepsTheCoversOwnColours() {
        val red = R.backdrop(flat(0xFFE03030), 96, 96)[R.SIDE * 10 + 10]
        assertTrue((red shr 16 and 255) > (red shr 8 and 255) * 2)
        // two colours, side by side: each still on its own side
        val two = R.backdrop(IntArray(96 * 96) { if (it % 96 < 48) 0xFF2040E0.toInt() else 0xFFE08020.toInt() }, 96, 96)
        val l = two[R.SIDE * 20 + 2]; val r = two[R.SIDE * 20 + R.SIDE - 3]
        assertTrue((l and 255) > (l shr 16 and 255)); assertTrue((r shr 16 and 255) > (r and 255))
        // ... and no hard edge between them
        for (x in 1 until R.SIDE) { val a = two[R.SIDE * 20 + x - 1]; val b = two[R.SIDE * 20 + x]
            assertTrue(Math.abs((a shr 16 and 255) - (b shr 16 and 255)) < 24) }
    }

    @Test fun aBlackCoverIsNotPitchBlack() = assertTrue(R.luminance(R.backdrop(flat(0xFF000000), 96, 96)[0]) > 0.004)

    @Test fun deeperTowardTheBottom() {
        val b = R.backdrop(flat(0xFF808080), 96, 96)
        assertTrue(R.luminance(b[0]) > R.luminance(b[R.SIDE * R.SIDE - 1]))
    }

    @Test fun oddPicturesAreFine() {
        assertEquals(R.SIDE * R.SIDE, R.backdrop(IntArray(0), 0, 0).size)
        assertEquals(R.SIDE * R.SIDE, R.backdrop(IntArray(30 * 7) { -1 }, 30, 7).size)
        assertEquals(R.SIDE * R.SIDE, R.backdrop(IntArray(200 * 100) { -1 }, 200, 100).size)
    }

    @Test fun seeThroughStaysWithinReason() {
        assertEquals(0.65f, R.solid(35f), 0.001f); assertEquals(0.2f, R.solid(100f), 0.001f); assertEquals(0.95f, R.solid(0f), 0.001f)
    }
}
