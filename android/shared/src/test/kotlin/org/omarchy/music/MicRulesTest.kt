package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MicRulesTest {
    private val car = { n: String -> n == "Truck" }
    private fun may(ignored: Set<String>, on: Boolean = true) = { n: String? -> BtIgnoreRules.mayPlayOn(n, true, on, ignored, car) }
    private fun pick(there: List<String>, on: List<String>, ignored: Set<String>, ignoring: Boolean = true) = MicRules.pick(there, { it }, on, may(ignored, ignoring))

    @Test fun neverTheIgnoredCarsMicrophone() {
        assertNull("only the car's: the phone's own instead", pick(listOf("Truck"), listOf("Buds"), setOf("Truck")))
        assertEquals("Buds", pick(listOf("Truck", "Buds"), listOf("Buds"), setOf("Truck")))
        assertNull("Android Auto ignored: the car's Bluetooth too", pick(listOf("Truck"), emptyList(), setOf(BtIgnoreRules.AUTO)))
    }

    @Test fun notIgnoringTheCarsAsBefore() {
        assertEquals("Truck", pick(listOf("Truck"), emptyList(), setOf("Truck"), ignoring = false))
        assertEquals("the one the music is on", "Buds", pick(listOf("Truck", "Buds"), listOf("Buds"), emptySet(), ignoring = false))
    }

    @Test fun theHeadphonesAreAskedForAndNotAWatch() {
        val may = may(setOf("Truck"))
        fun ask(connected: List<String>, on: String) = MicRules.askOf(connected.map { listOf(it) }, listOf(on), may)
        assertEquals(2, ask(listOf("Truck", "Watch", "Buds"), "Buds"))
        assertEquals(-1, ask(listOf("Truck", "Watch"), "Buds"))
        assertEquals(-1, ask(listOf("Truck"), "Truck"))
    }

    @Test fun onThePc() {
        val mics = listOf("Primary Sound Capture Driver", "Headset (Truck Hands-Free AG Audio)", "Headset (WF-1000XM6)", "Microphone (Realtek Audio)")
        val bt = listOf("Headphones (Truck Stereo)", "Headphones (WF-1000XM6)")
        assertEquals("Headset (WF-1000XM6)", MicRules.pcPick(mics, true, bt.take(1), bt, "Headphones (WF-1000XM6)"))
        assertEquals("Microphone (Realtek Audio)", MicRules.pcPick(mics, true, bt.take(1), bt, "Speakers (Something)"))
        assertNull("not ignoring", MicRules.pcPick(mics, false, bt.take(1), bt, "x"))
        assertNull("the ignored one isn't here", MicRules.pcPick(mics - mics[1], true, bt.take(1), bt, "x"))
    }
}
