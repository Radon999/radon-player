package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.0.4, the owner's: marking one "Clouds" by Imagine Dragons marked the other too) In the app itself: Mood is right on
 *  one of two songs of one name leaves the other alone, and a sync gives an example only to the song it's about. */
class MoodExamplesByAlbumAppTest {
    private val old = Track("mood-album-a", "file", "Same Name", "Mood Album Test Band", "First Songs EP", 251.0, file = "/mood-album-test/a.flac")
    private val session = Track("mood-album-b", "file", "Same Name", "Mood Album Test Band", "Later Sessions", 198.0, file = "/mood-album-test/b.flac")

    @Test fun oneOfTwoSongsOfOneName() {
        Harness.ctx
        val had = Music.local.files
        val hadExamples = Prefs.text(MoodExampleRules.PREF)
        try {
            Harness.ui { Music.local.files = had + listOf(old, session); Music.musicVersion++ }
            Harness.ui { MoodExamples.markRight(listOf(old)) }
            assertEquals(MoodExamples.RIGHT, MoodExamples.markOf(old))
            assertEquals("the other one isn't marked", MoodExamples.NOT_MARKED, MoodExamples.markOf(session))
            assertEquals(null, MoodExamples.of(session))
            // a sync's example for one of them: given to that one only
            val came = MoodExampleRules.of(session, listOf("Sad"), false, listOf("Happy"), System.currentTimeMillis())
            Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF), listOf(came)))
            assertEquals(1, Moods.takeExamples(listOf(came)))
            assertEquals(listOf("Happy"), MoodExamples.moodsOf(session))
            assertEquals(MoodExamples.CHANGED, MoodExamples.markOf(session))
            assertEquals(MoodExamples.RIGHT, MoodExamples.markOf(old))
        } finally {
            Prefs.setText(MoodExampleRules.PREF, hadExamples)
            Harness.ui { Music.local.files = had; Music.musicVersion++ }
        }
    }
}
