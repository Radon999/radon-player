package org.omarchy.music

import org.junit.Assert.*
import org.junit.Test
import org.omarchy.music.PauseOnRules.Act.*
import org.omarchy.music.PauseOnRules.SPEAKER

/** Pause on these devices: the phone's speaker (and any Bluetooth device picked) pauses the music, the rest play on. */
class PauseOnRulesTest {
    private val isCar = { n: String -> n == "My Car" }
    private val spk = setOf(SPEAKER)
    private fun PauseOnRules.Watch.to(p: String, on: Set<String>, playing: Boolean, t: Long) = look(p, on, playing, t, isCar)

    @Test fun theListIsKept() {
        assertEquals(spk, PauseOnRules.parse("", spk))
        assertEquals(emptySet<String>(), PauseOnRules.parse(PauseOnRules.join(emptyList()), spk))
        assertEquals(setOf(SPEAKER, "Beach Box"), PauseOnRules.parse(PauseOnRules.join(listOf(SPEAKER, "Beach Box")), emptySet()))
    }

    @Test fun placesByTheirKeys() {
        assertEquals("Buds", PauseOnRules.place("bt:Buds", "bluetooth"))
        assertEquals(BtIgnoreRules.AUTO, PauseOnRules.place("car:Truck", "car"))
        assertEquals(SPEAKER, PauseOnRules.place("out:Monitor:hdmi", "speaker"))
        assertEquals("usb:DAC", PauseOnRules.place("usb:DAC", "usb"))
    }

    @Test fun headphonesPutAwayPausesOnTheSpeaker() {
        val w = PauseOnRules.Watch()
        assertEquals(NOTHING, w.to("Buds", spk, true, 0))
        assertEquals(PAUSE, w.to(SPEAKER, spk, true, 1_000))
        assertTrue(w.holdsBack(2_000))
        w.played()                                            // you pressed Play: it plays on the speaker
        assertFalse(w.holdsBack(3_000))
        assertEquals(NOTHING, w.to(SPEAKER, spk, true, 4_000))
    }

    @Test fun carToHeadphonesPlaysOn() {
        val w = PauseOnRules.Watch()
        w.to("My Car", spk, true, 0)
        assertEquals(NOTHING, w.to("Buds", spk, true, 1_000))
        assertEquals(NOTHING, w.to("My Car", spk, true, 2_000))
        // through the speaker for a moment: paused there, and on again by itself
        assertEquals(PAUSE, w.to(SPEAKER, spk, true, 3_000))
        assertEquals(PLAY, w.to("Buds", spk, false, 9_000))
    }

    @Test fun headphonesMuchLaterDontStartIt() {
        val w = PauseOnRules.Watch()
        w.to("My Car", spk, true, 0)
        w.to(SPEAKER, spk, true, 1_000)
        assertEquals(NOTHING, w.to("Buds", spk, false, 1_000 + PauseOnRules.AGAIN_MS))
        assertFalse(w.waiting)
    }

    @Test fun pausedByYouStaysPaused() {
        val w = PauseOnRules.Watch()
        w.to("My Car", spk, true, 0)
        assertEquals(NOTHING, w.to(SPEAKER, spk, false, 1_000))   // you had paused it
        assertEquals(NOTHING, w.to("Buds", spk, false, 2_000))
    }

    @Test fun nothingPickedPlaysOnEverywhere() {
        val w = PauseOnRules.Watch()
        w.to("Buds", emptySet(), true, 0)
        assertEquals(NOTHING, w.to(SPEAKER, emptySet(), true, 1_000))
        assertFalse(w.holdsBack(1_000))
    }

    @Test fun aPickedBluetoothDeviceWaitsForYourPlay() {
        val on = setOf("Beach Box"); val w = PauseOnRules.Watch()
        w.to("Buds", on, true, 0)
        assertEquals(PAUSE, w.to("Beach Box", on, true, 1_000))
        assertTrue(w.ownPlay(2_000))                          // its own Play, as it connects
        assertFalse(w.ownPlay(1_000 + PauseOnRules.OWN_PLAY_MS))   // yours, later
        // the speaker sends no Play of its own
        val s = PauseOnRules.Watch(); s.to("Buds", spk, true, 0); s.to(SPEAKER, spk, true, 1_000)
        assertFalse(s.ownPlay(1_100))
    }

    @Test fun oneDevicePickedToAnotherKeepsThePause() {
        val on = setOf(SPEAKER, "Beach Box"); val w = PauseOnRules.Watch()
        w.to("Buds", on, true, 0)
        assertEquals(PAUSE, w.to(SPEAKER, on, true, 1_000))
        assertEquals(NOTHING, w.to("Beach Box", on, false, 2_000))
        assertEquals(PLAY, w.to("Buds", on, false, 3_000))
    }

    @Test fun theCarAndAndroidAutoAreOne() {
        val on = setOf("My Car"); val w = PauseOnRules.Watch()
        w.to("Buds", on, true, 0)
        assertEquals(PAUSE, w.to("My Car", on, true, 1_000))
        w.played()
        assertEquals(NOTHING, w.to(BtIgnoreRules.AUTO, on, true, 5_000))   // Android Auto starting on it: no second pause
        assertTrue(PauseOnRules.picked(BtIgnoreRules.AUTO, on, isCar))
        assertTrue(PauseOnRules.picked("My Car", setOf(BtIgnoreRules.AUTO), isCar))
        assertFalse(PauseOnRules.picked("Buds", setOf(BtIgnoreRules.AUTO), isCar))
    }
}
