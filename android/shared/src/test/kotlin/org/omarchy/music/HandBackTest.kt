package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.10, the owner's) The car you ignore connected, pushed the headphones aside, and the music played on unheard. */
class HandBackTest {
    private val A = BtIgnoreRules.Aside.WAIT

    @Test fun headphonesAreAskedForWithAndroidAutoToo() {
        assertEquals(A, BtIgnoreRules.pushedAside(asked = true, others = false, known = true, auto = true))
        assertEquals(A, BtIgnoreRules.pushedAside(asked = true, others = false, known = true, auto = false))
    }

    @Test fun elseTheSpeakerOrLeftAsItIs() {
        val s = BtIgnoreRules.Aside.SPEAKER; val l = BtIgnoreRules.Aside.LEAVE
        assertEquals("no headphones at all", s, BtIgnoreRules.pushedAside(false, false, true, false))
        assertEquals("the phone keeps to the car", l, BtIgnoreRules.pushedAside(false, true, true, false))
        assertEquals("not known yet", l, BtIgnoreRules.pushedAside(false, false, false, false))
        for (o in listOf(true, false)) for (k in listOf(true, false)) assertEquals("never left to Android Auto", s, BtIgnoreRules.pushedAside(false, o, k, true))
    }

    @Test fun threeAMinuteThenAgainAMinuteLater() {
        val a = HandBackAsks()
        assertEquals(HandBackAsks.ASK, a.next(1_000)); assertEquals(HandBackAsks.BUSY, a.next(2_000))
        assertEquals(HandBackAsks.ASK, a.next(5_200)); assertEquals(HandBackAsks.ASK, a.next(9_400))
        val wait = a.next(13_600)
        assertTrue("$wait", wait in 40_000..61_000)
        assertEquals("looked again then, it asks", HandBackAsks.ASK, a.next(13_600 + wait))
    }

    @Test fun notForEverUntilSomethingChanges() {
        val a = HandBackAsks(); var now = 0L; var asked = 0
        repeat(200) { when (val w = a.next(now)) { HandBackAsks.ASK -> { asked++; now += 4_200 }; HandBackAsks.ENOUGH -> {}; else -> now += w.coerceAtLeast(1_000) } }
        assertEquals(HandBackAsks.MOST_ALL, asked); assertEquals(HandBackAsks.ENOUGH, a.next(now + 600_000))
        a.goOn(); assertEquals(HandBackAsks.ASK, a.next(now + 600_000))
    }

    /** Renamed on the phone: "my WF-1000XM6" in Android's Bluetooth list, "WF-1000XM6" among the outputs. */
    @Test fun aDeviceYouRenamedIsStillItself() {
        val paired = listOf("CHEVROLET1512" to "CHEVROLET1512", "WF-1000XM6" to "my WF-1000XM6", "Truck stereo" to "My truck", "" to "Nameless")
        assertEquals("WF-1000XM6", BtIgnoreRules.ownName("my WF-1000XM6 ", paired))
        assertEquals("WF-1000XM6", BtIgnoreRules.ownName("WF-1000XM6", paired))
        assertEquals("Truck stereo", BtIgnoreRules.ownName("My truck", paired))
        assertEquals("not paired, or no name of its own: as shown", listOf("Other", "Nameless"), listOf("Other", "Nameless").map { BtIgnoreRules.ownName(it, paired) })
    }

    @Test fun whyItIsOnTheSpeaker() {
        assertTrue(BtIgnoreRules.speakerText("CHEVROLET1512", "").startsWith("No headphones are connected and CHEVROLET1512 is ignored"))
        assertTrue(BtIgnoreRules.speakerText("CHEVROLET1512", "WF-1000XM6").startsWith("The phone won't play on WF-1000XM6"))
    }

    @Test fun yourPlayAsksAtOnce() {
        val a = HandBackAsks()
        for (t in listOf(0L, 4_200L, 8_400L)) assertEquals(HandBackAsks.ASK, a.next(t))
        assertTrue(a.next(12_600) > 0)
        a.fresh(13_000); assertEquals(HandBackAsks.ASK, a.next(13_000))
        a.next(17_200); a.next(21_400); a.fresh(22_000)
        assertTrue("the app's own Plays don't keep it asking", a.next(25_600) > 0)
    }
}
