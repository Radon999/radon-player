package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BitPerfectMarkRulesTest {
    private val R = BitPerfectMarkRules
    @Test fun saidOnlyWhileTheSongGoesOutBitPerfect() {
        assertEquals("Bit-perfect - FiiO KA13", R.mark(true, true, "Bit-perfect: 24-bit/48 kHz straight to FiiO KA13", "FiiO KA13"))
        assertEquals("Bit-perfect - FiiO KA13", R.mark(true, true, "Bit-perfect, straight to FiiO KA13 (around Android): 24-bit", " FiiO KA13 "))
        assertNull("off", R.mark(false, true, "Bit-perfect: 24-bit/48 kHz straight to FiiO KA13", "FiiO KA13"))
        assertNull(R.mark(true, true, "Not bit-perfect for this song: FiiO KA13 takes 44.1, the song is 48 kHz", "FiiO KA13"))
        assertNull(R.mark(true, true, "FiiO KA13 turned bit-perfect down for this song", "FiiO KA13"))
        assertNull(R.mark(true, true, "Straight to FiiO KA13, but it takes 16-bit at most: ", "FiiO KA13"))
        assertNull(R.mark(true, true, "Bit-perfect straight to the DAC stopped: each time", "FiiO KA13"))
        assertNull("not known yet", R.mark(true, true, "", "FiiO KA13"))
    }
    @Test fun thePcSaysItWhileBitPerfectIsOn() {
        assertEquals("Bit-perfect - Speakers (USB DAC)", R.mark(true, false, "", "Speakers (USB DAC)"))
        assertEquals("Bit-perfect", R.mark(true, false, "", ""))
        assertNull(R.mark(false, false, "", "Speakers (USB DAC)"))
    }
}
