package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.12) The owner's 49 mood examples of 16 December: Groovy only when the song rests about as much as it moves, and
 *  energetic rap whose words weren't read is Focus. Each song's measured numbers, as the PC heard them. */
class MoodTuneExamplesTest {
    private val songs = mapOf(
        "All That" to (SoundFeatures(loud = -8.1, range = 19.5, bpm = 135.1, beat = 0.437, bright = 2044.0, onsets = 3.81, major = -0.243, vary = 1.5, sections = 3, most = -7.7, calm = 0.24, lively = 0.48, build = 0.14) to "Energetic"),
        "High Again" to (SoundFeatures(loud = -11.7, range = 16.5, bpm = 133.2, beat = 0.643, bright = 2071.0, onsets = 5.82, major = -0.048, vary = 4.9, sections = 4, most = -10.6, calm = 0.28, lively = 0.58, build = -0.08) to "Energetic"),
        "24 Hours" to (SoundFeatures(loud = -7.5, range = 17.5, bpm = 130.1, beat = 0.396, bright = 1936.0, onsets = 4.94, major = -0.055, vary = 5.2, sections = 10, most = -6.3, calm = 0.26, lively = 0.67, build = -0.16) to "Energetic"),
        "Miracles" to (SoundFeatures(loud = -6.7, range = 19.5, bpm = 97.1, beat = 0.401, bright = 1767.0, onsets = 4.12, major = 0.083, vary = 6.6, sections = 5, most = -5.9, calm = 0.21, lively = 0.43, build = -0.03) to "Energetic"),
        "Day by Day" to (SoundFeatures(loud = -9.4, range = 15.5, bpm = 90.0, beat = 0.532, bright = 1971.0, onsets = 4.69, major = 0.51, vary = 2.8, sections = 6, most = -8.9, calm = 0.26, lively = 0.37, build = 0.05) to "Groovy"),
        "Flood" to (SoundFeatures(loud = -6.7, range = 14.0, bpm = 155.3, beat = 0.351, bright = 1763.0, onsets = 4.46, major = 0.528, vary = 3.2, sections = 3, most = -6.1, calm = 0.33, lively = 0.42, build = 0.29) to "Groovy"),
    )

    @Test fun groovyOnlyWhenItRestsAsMuchAsItMoves() {
        for ((title, p) in songs) assertEquals(title, p.second, MoodRules.axis(p.first).first)
    }

    @Test fun energeticRapWithoutWordsIsFocus() {
        val f = SoundFeatures(loud = -8.9, range = 17.0, bpm = 133.8, beat = 0.369, bright = 2483.0, onsets = 5.47, major = -0.847, vary = 5.4, sections = 4, most = -10.5, calm = 0.09, lively = 0.68, build = 0.42)
        val rap = mapOf("rap" to 1.0, "hip-hop" to 0.98, "trap" to 0.64)
        val indie = mapOf("indie rock" to 1.0, "indie" to 0.74, "rock" to 0.19)
        assertTrue(MoodRules.judge(f, "Hip-Hop/Rap", artistTags = rap).moods.any { it.first == "Focus" })
        assertTrue(MoodRules.judge(f, "Alternative", artistTags = indie).moods.none { it.first == "Focus" })
    }
}
