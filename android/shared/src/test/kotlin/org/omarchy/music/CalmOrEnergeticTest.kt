package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4, the owner's) Calm or Energetic by what most of a song sounds like: a song calm for three quarters, busy with
 *  instruments but soft, with a loud breakdown at the end, is Calm; many soft instruments don't make a song energetic. */
class CalmOrEnergeticTest {
    /** 20 seconds of it, calm but busy: soft, many notes, slow, no strong beat. */
    private val calmBusy = SoundFeatures(loud = -21.0, range = 7.0, bpm = 82.0, beat = 0.2, bright = 1700.0, onsets = 5.6, major = 0.0)
    /** 20 seconds of the breakdown: loud, busy, a strong beat. */
    private val breakdown = SoundFeatures(loud = -7.0, range = 8.0, bpm = 128.0, beat = 0.6, bright = 2300.0, onsets = 6.2, major = -0.2)
    private val quietIntro = SoundFeatures(loud = -20.0, range = 5.0, bpm = 0.0, beat = 0.05, bright = 1500.0, onsets = 1.5, major = 0.1)

    private fun song(vararg parts: SoundFeatures) = SoundMood.combine(parts.map { 20.0 to it }, IntArray(SoundMood.LEVEL_BINS))!!
    private fun moods(f: SoundFeatures) = MoodRules.judge(f, "").moods.map { it.first }

    @Test fun calmForMostOfItWithALoudEndingIsCalm() {
        // 8 minutes: 6 calm, 2 of breakdown (a quarter)
        val s = song(*Array(18) { calmBusy }, *Array(6) { breakdown })
        assertEquals(0.75, s.calm, 0.01); assertEquals(0.25, s.lively, 0.01)
        assertTrue("most of it is as loud as its calm parts: ${s.most}", s.most < -18)
        assertTrue("averaged as power, the loud end lifts it: ${s.loud}", s.loud > -13)
        val got = moods(s)
        assertTrue(got.toString(), "Calm" in got && "Energetic" !in got)
        assertTrue(MoodRules.liveliness(s) < 0.5)
        // Heard before 8.4 (only its average, which the loud end lifts): it sounded livelier than it is
        val old = s.copy(most = 0.0, calm = -1.0, lively = -1.0)
        assertTrue(MoodRules.liveliness(old) > MoodRules.liveliness(s))
    }

    @Test fun livelyForMostOfItWithAQuietIntroIsEnergetic() {
        val s = song(*Array(3) { quietIntro }, *Array(12) { breakdown })
        val got = moods(s)
        assertTrue(got.toString(), "Energetic" in got && "Calm" !in got)
    }

    @Test fun manySoftInstrumentsArentEnergetic() {
        val busySoft = MoodRules.fromSound(calmBusy)
        assertTrue(busySoft.toString(), busySoft.getValue("Calm") > busySoft.getValue("Energetic"))
        assertTrue(MoodRules.liveliness(calmBusy) <= MoodRules.PART_CALM)
        assertTrue(MoodRules.liveliness(breakdown) >= MoodRules.PART_LIVELY)
    }
}
