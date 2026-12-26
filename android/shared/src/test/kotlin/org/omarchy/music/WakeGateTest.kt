package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.57) The wake words' microphone: silence isn't given to the model, and what was said isn't cut short. */
class WakeGateTest {
    private fun quiet(mark: Float = 0f) = FloatArray(1600) { if (it == 0) mark else 0.0005f }
    private fun voice() = FloatArray(1600) { 0.05f * kotlin.math.sin(it / 5.0).toFloat() }

    @Test fun silenceIsNotHeard() {
        val g = WakeRules.Gate()
        repeat(100) { assertTrue(g.take(quiet()).isEmpty()) }
        assertFalse(g.hearing)
    }

    @Test fun aSoundComesWithTheSecondBeforeItSoHeyIsNotLost() {
        val g = WakeRules.Gate()
        val before = (1..25).map { quiet(mark = it / 1000f) }
        before.forEach { g.take(it) }
        val v = voice()
        val heard = g.take(v)
        // the last second of what came before (ten tenths), in order, then the sound itself: said once, heard once
        assertEquals(WakeRules.PRE + 1, heard.size)
        assertEquals(before.takeLast(WakeRules.PRE), heard.dropLast(1))
        assertTrue(heard.last() === v)
        assertTrue(g.hearing)
    }

    @Test fun whileThereIsSoundEachPieceIsHeardOnce() {
        val g = WakeRules.Gate()
        g.take(voice())
        repeat(50) { assertEquals(1, g.take(voice()).size) }
    }

    @Test fun threeSecondsAfterTheLastSoundItStopsHearing() {
        val g = WakeRules.Gate()
        g.take(voice())
        repeat(WakeRules.HANG) { assertEquals("still hearing: a pause between words", 1, g.take(quiet()).size) }
        assertTrue(g.take(quiet()).isEmpty())
        assertFalse(g.hearing)
    }

    @Test fun aQuietFarVoiceIsStillASound() {
        // about -46 dB: a voice across a room, well under a near one
        val far = FloatArray(1600) { 0.007f * kotlin.math.sin(it / 5.0).toFloat() }
        assertTrue(WakeRules.Gate().take(far).isNotEmpty())
    }
}
