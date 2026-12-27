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

    /** The same with both only streamed, in a playlist: nothing downloaded. */
    @Test fun oneOfTwoStreamedSongsOfOneName() {
        Harness.ctx
        val a = Track("mood-stream-a", "td", "Streamed Name", "Mood Album Test Band", "First Songs EP", 251.0)
        val b = Track("mood-stream-b", "td", "Streamed Name", "Mood Album Test Band", "Later Sessions", 198.0)
        val name = "Two of one name test"
        val hadExamples = Prefs.text(MoodExampleRules.PREF); val hadQueue = Prefs.text(MoodQueue.PREF)
        try {
            Harness.ui { val id = Music.lists.create(name).id; Music.lists.add(id, listOf(a, b)); Music.musicVersion++ }
            assertEquals("both are in the library", listOf(a.id, b.id), StreamLibrary.songs().filter { it.title == "Streamed Name" }.map { it.id }.sorted())
            // moods set on one, then the other, as Mood is wrong and a sync do: each has its own
            for ((t, mood) in listOf(a to "Happy", b to "Sad")) {
                val e = MoodExampleRules.of(t, emptyList(), false, listOf(mood), System.currentTimeMillis())
                Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF), listOf(e)))
                assertEquals(1, Moods.takeExamples(listOf(e)))
            }
            // (without the examples: what was picked for each is its own too)
            Prefs.setText(MoodExampleRules.PREF, hadExamples)
            Harness.ui { MoodExamples.touched() }
            assertEquals(listOf("Happy"), Moods.all(a))
            assertEquals(listOf("Sad"), Moods.all(b))
            // each can be queued, and is found again
            Harness.ui { MoodQueue.add(listOf(a, b)) }
            assertEquals(listOf(a.id, b.id), MoodQueue.items().filter { it.title == "Streamed Name" }.map { MoodQueue.song(it)?.id })
            // one taken out of the library: the other stays, with its moods
            Harness.ui { StreamLibrary.remove(listOf(a)) }
            assertEquals(listOf(b.id), StreamLibrary.songs().filter { it.title == "Streamed Name" }.map { it.id })
            assertEquals(listOf("Sad"), Moods.all(b))
        } finally {
            Prefs.setText(MoodExampleRules.PREF, hadExamples); Prefs.setText(MoodQueue.PREF, hadQueue)
            Harness.ui { Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }; Music.musicVersion++ }
        }
    }
}
