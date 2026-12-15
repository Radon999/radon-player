package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.3) The owner's own songs (December 2026, docs/rebuild/MOOD_EXAMPLES.md), as the app measured them: each one
 *  must land where the owner hears it. */
class OwnerExamplesTest {
    private val songs: List<Pair<String, Pair<SoundFeatures, String>>> = listOf(
        "The Porch Song" to (SoundFeatures(loud = -8.7, range = 17.5, bpm = 157.3, beat = 0.484, bright = 1362.0, onsets = 4.34, major = -0.085, vary = 2.1, sections = 2) to "Calm"),
        "Decks Dark" to (SoundFeatures(loud = -8.6, range = 18.0, bpm = 139.3, beat = 0.648, bright = 1068.0, onsets = 3.27, major = -0.07, vary = 4.6, sections = 3) to "Calm"),
        "bon iver (acoustic)" to (SoundFeatures(loud = -11.5, range = 12.0, bpm = 99.9, beat = 0.385, bright = 1465.0, onsets = 4.66, major = 0.003, vary = 1.4, sections = 3) to "Calm"),
        "Drive" to (SoundFeatures(loud = -9.3, range = 16.0, bpm = 103.3, beat = 0.329, bright = 1413.0, onsets = 3.75, major = 0.442, vary = 3.8, sections = 4) to "Calm"),
        "Breakfast" to (SoundFeatures(loud = -8.9, range = 19.0, bpm = 120.0, beat = 0.4, bright = 990.0, onsets = 4.28, major = 0.096, vary = 4.1, sections = 5) to "Calm"),
        "Bubbles" to (SoundFeatures(loud = -9.5, range = 18.0, bpm = 120.0, beat = 0.646, bright = 1238.0, onsets = 5.0, major = 0.531, vary = 3.1, sections = 5) to "Calm"),
        "Turbo Killer" to (SoundFeatures(loud = -4.5, range = 12.5, bpm = 147.1, beat = 0.567, bright = 2980.0, onsets = 6.19, major = -0.009, vary = 2.6, sections = 4) to "Energetic"),
        "Alone (Marshmello)" to (SoundFeatures(loud = -5.6, range = 12.0, bpm = 142.1, beat = 0.754, bright = 2200.0, onsets = 4.43, major = 0.89, vary = 3.2, sections = 9) to "Energetic"),
        "Next Semester" to (SoundFeatures(loud = -7.1, range = 16.0, bpm = 87.6, beat = 0.429, bright = 2148.0, onsets = 5.03, major = -0.07, vary = 4.5, sections = 2) to "Energetic"),
        "Patience" to (SoundFeatures(loud = -7.5, range = 10.0, bpm = 89.0, beat = 0.636, bright = 1994.0, onsets = 4.71, major = -0.494, vary = 1.9, sections = 3) to "Energetic"),
        "Move" to (SoundFeatures(loud = -7.2, range = 10.5, bpm = 112.1, beat = 0.568, bright = 2107.0, onsets = 5.05, major = -0.314, vary = 0.7, sections = 1) to "Energetic"),
        "Separator" to (SoundFeatures(loud = -10.0, range = 13.5, bpm = 114.4, beat = 0.533, bright = 1511.0, onsets = 5.42, major = 0.562, vary = 2.1, sections = 3) to "Groovy"),
        "Cough Syrup" to (SoundFeatures(loud = -9.5, range = 10.0, bpm = 129.0, beat = 0.49, bright = 1835.0, onsets = 3.92, major = 0.7, vary = 1.9, sections = 5) to "Groovy"),
        "On Melancholy Hill" to (SoundFeatures(loud = -8.4, range = 12.5, bpm = 120.4, beat = 0.869, bright = 2181.0, onsets = 3.88, major = 0.562, vary = 7.2, sections = 2) to "Groovy"),
        "Infotain Me" to (SoundFeatures(loud = -11.5, range = 15.0, bpm = 103.0, beat = 0.5, bright = 1235.0, onsets = 6.18, major = 0.095, vary = 6.8, sections = 7) to "Groovy"),
        "Bambi" to (SoundFeatures(loud = -6.1, range = 10.0, bpm = 90.0, beat = 0.494, bright = 1644.0, onsets = 4.44, major = 0.452, vary = 1.0, sections = 1) to "Groovy"),
        "Graveyard Whistling" to (SoundFeatures(loud = -9.2, range = 19.5, bpm = 141.9, beat = 0.334, bright = 1630.0, onsets = 3.7, major = 0.364, vary = 6.0, sections = 9) to "Groovy"),
        "Dust In Your Pocket" to (SoundFeatures(loud = -9.9, range = 21.0, bpm = 120.0, beat = 0.314, bright = 1477.0, onsets = 3.96, major = -0.297, vary = 6.6, sections = 11) to "Groovy"),
        "Clocks" to (SoundFeatures(loud = -8.7, range = 7.0, bpm = 87.3, beat = 0.664, bright = 1591.0, onsets = 4.4, major = 0.066, vary = 3.5, sections = 6) to "Groovy"),
        "Your New Favorite Song" to (SoundFeatures(loud = -6.2, range = 9.5, bpm = 90.1, beat = 0.509, bright = 1544.0, onsets = 3.67, major = -0.242, vary = 1.7, sections = 3) to "Groovy"),
        "LOW KEY" to (SoundFeatures(loud = -8.1, range = 20.0, bpm = 139.9, beat = 0.461, bright = 1803.0, onsets = 5.13, major = 0.594, vary = 3.4, sections = 3) to "Groovy"),
    )

    @Test fun calmGroovyOrEnergeticAsTheOwnerHearsThem() {
        val wrong = songs.filter { (_, v) -> MoodRules.axis(v.first).first != v.second }
            .map { (n, v) -> "$n: ${MoodRules.axis(v.first).first}, not ${v.second} (energy %.2f)".format(MoodRules.liveliness(v.first)) }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun everySongHeardIsOneOfThem() {
        for ((n, v) in songs) {
            val got = MoodRules.judge(v.first, "").moods.map { it.first }
            assertEquals("$n: $got", 1, got.count { it in MoodRules.AXIS })
            assertTrue("$n: $got", v.second in got)
        }
    }

    @Test fun mostlyOneWayIsThatOne() {
        // heard whole: three quarters calm with an energetic burst (Bubbles, Bending Hectic) is Calm; three quarters
        // energetic with soft breaks (Backbone, Ghost Story) Energetic; a quarter or more of each, Groovy
        val mid = SoundFeatures(loud = -9.0, range = 12.0, bpm = 110.0, beat = 0.5, bright = 1700.0, onsets = 4.4, vary = 3.0, sections = 4)
        assertEquals("Calm", MoodRules.axis(mid.copy(calm = 0.8, lively = 0.15)).first)
        assertEquals("Energetic", MoodRules.axis(mid.copy(calm = 0.2, lively = 0.78)).first)
        assertEquals("Groovy", MoodRules.axis(mid.copy(calm = 0.45, lively = 0.4)).first)
    }

    @Test fun aTempoCountedDoubleIsHalved() {
        // The Porch Song: 157 BPM measured, really about 78; a calm, dark song that fast is put right
        val porch = songs.first { it.first == "The Porch Song" }.second.first
        assertTrue(MoodRules.pace(porch) < 80)
        // a truly fast, energetic one isn't
        val turbo = songs.first { it.first == "Turbo Killer" }.second.first
        assertEquals(turbo.bpm, MoodRules.pace(turbo), 0.01)
        // and as the song is heard: strong beats at 78 BPM with weak ones between counted at 156 are halved…
        val fps = 100.0; val n = 3000
        fun envelope(every: Double, between: Double) = DoubleArray(n) { i ->
            val t = i % every; when { t < 1 -> 1.0; kotlin.math.abs(t - every / 2) < 1 -> between; else -> 0.05 }
        }
        val slow = 60 * fps / 78.0
        assertTrue(SoundMood.halfTime(envelope(slow, 0.25), slow / 2))
        // …and even ones (every beat as strong) aren't
        assertFalse(SoundMood.halfTime(envelope(slow, 1.0), slow / 2))
    }

    @Test fun sadIsNeverEnergeticSadWordsOnItAreBittersweet() {
        val nextSemester = songs.first { it.first == "Next Semester" }.second.first
        val got = MoodRules.judge(nextSemester, "", lyrics = mapOf("Sad" to 0.8, "Happy" to 0.2)).moods.map { it.first }
        assertTrue(got.toString(), "Bittersweet" in got && "Sad" !in got && "Energetic" in got)
        // and on a calm song, sad words are Sad (Decks Dark)
        val decks = songs.first { it.first == "Decks Dark" }.second.first
        val d = MoodRules.judge(decks, "", lyrics = mapOf("Sad" to 0.8)).moods.map { it.first }
        assertTrue(d.toString(), "Sad" in d && "Calm" in d)
    }

    @Test fun aCalmHappySongIsHappyNotBittersweet() {
        // The Porch Song: glad words on a calm sound (until 8.4.3 glad words on quiet music were Bittersweet)
        val porch = songs.first { it.first == "The Porch Song" }.second.first
        val got = MoodRules.judge(porch, "", lyrics = mapOf("Happy" to 0.85, "Calm" to 0.85)).moods.map { it.first }
        assertTrue(got.toString(), "Bittersweet" !in got && "Calm" in got)
    }
}
