package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.10) The owner's December lists, checked against their PC's scan (the numbers the app measured for each song). */
class MoodTuneDecTest {
    private val songs: List<Pair<String, Pair<SoundFeatures, String>>> = listOf(
        "Backdrifts" to (SoundFeatures(loud = -8.1, range = 10.0, bpm = 124.0, beat = 0.645, bright = 1289.0, onsets = 5.32, major = -0.106, vary = 1.1, sections = 2, most = -7.8, calm = 0.19, lively = 0.06) to "Energetic"),
        "All Alone" to (SoundFeatures(loud = -7.8, range = 10.5, bpm = 91.6, beat = 0.591, bright = 1924.0, onsets = 4.23, major = 0.732, vary = 1.5, sections = 2, most = -7.4, calm = 0.11, lively = 0.11) to "Energetic"),
        "Girl" to (SoundFeatures(loud = -8.4, range = 12.5, bpm = 86.0, beat = 0.437, bright = 1871.0, onsets = 4.56, major = 0.678, vary = 1.1, sections = 1, most = -8.5, calm = 0.09, lively = 0.19) to "Energetic"),
        "Bullet in a Gun" to (SoundFeatures(loud = -9.0, range = 13.5, bpm = 129.7, beat = 0.456, bright = 1715.0, onsets = 5.1, major = -0.095, vary = 5.8, sections = 2, most = -8.9, calm = 0.12, lively = 0.0) to "Energetic"),
        "Beautiful Day" to (SoundFeatures(loud = -9.1, range = 17.5, bpm = 92.1, beat = 0.712, bright = 1958.0, onsets = 3.7, major = -0.145, vary = 1.5, sections = 2, most = -8.9, calm = 0.25, lively = 0.0) to "Groovy"),
        "Listerine" to (SoundFeatures(loud = -7.1, range = 15.0, bpm = 172.5, beat = 0.395, bright = 1505.0, onsets = 4.44, major = -0.444, vary = 2.4, sections = 3, most = -7.4, calm = 0.27, lively = 0.31) to "Groovy"),
        "5" to (SoundFeatures(loud = -7.6, range = 18.5, bpm = 89.0, beat = 0.708, bright = 1946.0, onsets = 3.52, major = 0.324, vary = 3.9, sections = 4, most = -6.9, calm = 0.24, lively = 0.24) to "Groovy"),
        "Ride or Die" to (SoundFeatures(loud = -8.6, range = 14.5, bpm = 92.0, beat = 0.446, bright = 2010.0, onsets = 4.21, major = 0.543, vary = 3.6, sections = 7, most = -8.4, calm = 0.43, lively = 0.47) to "Groovy"),
        "Separator (heard whole)" to (SoundFeatures(loud = -10.0, range = 13.5, bpm = 114.4, beat = 0.533, bright = 1511.0, onsets = 5.42, major = 0.562, vary = 2.1, sections = 3, most = -9.4, calm = 0.25, lively = 0.0) to "Groovy"),
        "Summer" to (SoundFeatures(loud = -9.3, range = 11.5, bpm = 109.0, beat = 0.413, bright = 1857.0, onsets = 4.56, major = 0.552, vary = 1.0, sections = 1, most = -9.5, calm = 0.27, lively = 0.18) to "Groovy"),
        "Clocks (heard whole)" to (SoundFeatures(loud = -8.7, range = 7.0, bpm = 87.3, beat = 0.664, bright = 1591.0, onsets = 4.4, major = 0.066, vary = 3.5, sections = 6, most = -8.3, calm = 0.42, lively = 0.13) to "Groovy"),
    )

    /** A middling song that never rests is Energetic; one that rests now and then is Groovy. */
    @Test fun groovyOnlyWhenSomeOfItIsCalm() {
        val wrong = songs.filter { (_, v) -> MoodRules.axis(v.first).first != v.second }
            .map { (n, v) -> "$n: ${MoodRules.axis(v.first).first}, not ${v.second}" }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** Anxiety: the reading says happy, with a real share of bittersweet (life's struggles): Bittersweet, not Happy. */
    @Test fun happyWordsWithAPlainBitterShareAreBittersweet() {
        val f = SoundFeatures(loud = -8.0, range = 12.0, bpm = 100.0, beat = 0.5, bright = 1800.0, onsets = 4.4, major = 0.3, vary = 3.0,
            sections = 3, most = -8.0, calm = 0.3, lively = 0.3)
        val words = LyricsReading.parse("Happy;0.95;second=Energetic;valence=0.50;energy=0.50;by=ai;v=5;scores=Happy:0.60,Bittersweet:0.40,Energetic:0.50,Calm:0.40,Focus:0.30")
        val moods = MoodRules.judge(f, "", words = words).moods.map { it.first }
        assertTrue(moods.toString(), "Bittersweet" in moods)
        assertFalse(moods.toString(), "Happy" in moods)
    }

    /** A Thousand Bad Times: a dark sound that moves (Groovy), barely sad words: not Sad. */
    @Test fun aDarkSoundThatMovesIsntSad() {
        val f = SoundFeatures(loud = -5.9, range = 10.5, bpm = 79.5, beat = 0.42, bright = 1430.0, onsets = 3.71, major = 0.57, vary = 1.6,
            sections = 4, most = -5.7, calm = 0.27, lively = 0.09)
        val words = LyricsReading.parse("Energetic;0.92;valence=0.30;energy=0.85;by=ai;v=5;scores=Energetic:0.90,Romantic:0.10,Sad:0.30")
        val moods = MoodRules.judge(f, "", words = words).moods.map { it.first }
        assertFalse(moods.toString(), "Sad" in moods)
    }
}
