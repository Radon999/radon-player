package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.10, the owner's) A song's energy, 1 to 10: its moods set the part of the scale, how fast it moves where on it. */
class EnergyByMoodTest {
    private val still = SoundFeatures(loud = -9.0, bpm = 70.0, beat = 0.1, bright = 1500.0, onsets = 2.0)
    private val flatOut = SoundFeatures(loud = -9.0, bpm = 149.0, beat = 0.8, bright = 1500.0, onsets = 7.0)
    private fun step(f: SoundFeatures, vararg m: String) = EnergySceneRules.step(f, m.toList())

    /** The owner's "pretty calm with a little bit of energy throughout": mastered loud and bright, it was a 10. */
    @Test fun dopeLittleBoyIsNoTen() {
        val f = SoundFeatures(loud = -8.3, range = 27.5, bpm = 89.9, beat = 0.315, bright = 2432.0, onsets = 4.22, major = -0.408,
            vary = 4.8, sections = 3, most = -7.7, calm = 0.13, lively = 0.75, build = 0.03)
        assertEquals(4, step(f, "Happy", "Groovy"))
    }

    @Test fun theMoodsSetThePartOfTheScale() {
        assertEquals(1 to 4, step(still, "Calm", "Sad") to step(flatOut, "Calm"))
        assertEquals(4 to 7, step(still, "Groovy") to step(flatOut, "Groovy", "Happy"))
        assertEquals(7 to 10, step(still, "Energetic") to step(flatOut, "Energetic"))
        assertEquals("with none of the three, never an end", 3 to 8, step(still, "Happy") to step(flatOut, "Sad"))
        assertEquals("Dreamy says nothing beside Groovy", 4 to 7, step(still, "Groovy", "Dreamy") to step(flatOut, "Groovy", "Dreamy"))
    }

    @Test fun loudAndBrightCountForNothing() {
        for (m in listOf("Calm", "Groovy", "Energetic")) for (f in listOf(still, flatOut))
            assertEquals(step(f, m), step(f.copy(loud = -25.0, most = -26.0, bright = 4000.0, calm = 1.0, lively = 0.0), m))
    }

    @Test fun fasterBusierAndStrongerAreNeverLess() {
        val f = SoundFeatures(loud = -9.0, bpm = 100.0, beat = 0.4, onsets = 4.5)
        val d = EnergySceneRules.drive(f)
        assertTrue(EnergySceneRules.drive(f.copy(bpm = 120.0)) > d)
        assertTrue(EnergySceneRules.drive(f.copy(beat = 0.6)) > d)
        assertTrue(EnergySceneRules.drive(f.copy(onsets = 5.5)) > d)
        assertEquals("a tempo counted double", EnergySceneRules.drive(f.copy(bpm = 80.0)), EnergySceneRules.drive(f.copy(bpm = 160.0)), 1e-9)
    }

    @Test fun notHeardYetByTheMoodsAlone() {
        assertEquals(listOf(5, 8, 3, 5), listOf(listOf(), listOf("Energetic"), listOf("Calm"), listOf("Groovy", "Dreamy")).map { EnergySceneRules.step(null, it) })
    }
}
