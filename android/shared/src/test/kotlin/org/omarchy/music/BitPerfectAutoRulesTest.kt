package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** Bit-perfect by itself: on with a DAC, off without one. */
class BitPerfectAutoRulesTest {
    private val R = BitPerfectAutoRules

    @Test fun itFollowsTheDac() {
        // the DAC is plugged in: on; already on: left
        assertEquals(true, R.onMove(true, false, "speaker", "usb:FiiO", "usb"))
        assertEquals(null, R.onMove(true, true, "speaker", "usb:FiiO", "usb"))
        // left on, and the sound goes to Bluetooth headphones, or the DAC is unplugged: off
        assertEquals(false, R.onMove(true, true, "usb:FiiO", "bt:Buds", "bluetooth"))
        assertEquals(false, R.onMove(true, true, "speaker", "bt:Buds", "bluetooth"))
        assertEquals(false, R.onMove(true, true, "usb:FiiO", "speaker", "speaker"))
        // off already, or nothing moved: left
        assertEquals(null, R.onMove(true, false, "usb:FiiO", "speaker", "speaker"))
        assertEquals(null, R.onMove(true, true, "speaker", "speaker", "speaker"))
    }

    @Test fun theFirstLookOnlyTurnsItOn() {
        assertEquals(null, R.onMove(true, true, "", "speaker:Realtek", "speaker"))   // set by hand for the PC's sound card: stays
        assertEquals(true, R.onMove(true, false, "", "usb:FiiO", "usb"))
    }

    @Test fun byHandWhenTheSwitchIsOff() {
        assertEquals(null, R.onMove(false, true, "usb:FiiO", "bt:Buds", "bluetooth"))
        assertEquals(null, R.onMove(false, false, "speaker", "usb:FiiO", "usb"))
    }

    @Test fun turningTheSwitchOnAppliesItNow() {
        assertEquals(false, R.onSwitchedOn(true, "bluetooth")); assertEquals(true, R.onSwitchedOn(false, "usb"))
        assertEquals(null, R.onSwitchedOn(true, "usb")); assertEquals(null, R.onSwitchedOn(false, "speaker"))
    }
}
