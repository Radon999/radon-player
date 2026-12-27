package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.1.5, the owner's: a song that fits both friendship and romantic) In the app itself: Mood is wrong with both ticked
 *  gives the song both and keeps them as its example, and a sync's example gives both too. */
class FriendshipAndRomanticTest {
    private val both = setOf("Friendship", "Romantic", "Calm")

    @Test fun bothStayOnASongPickedByHand() {
        Harness.ctx
        val a = Track("mood-both-a", "td", "Both Of Them", "Mood Both Test Band", "One Album", 201.0)
        val b = Track("mood-both-b", "td", "Both Of Them Too", "Mood Both Test Band", "One Album", 245.0)
        val name = "Friendship and Romantic test"
        val hadExamples = Prefs.text(MoodExampleRules.PREF)
        try {
            Harness.ui { val id = Music.lists.create(name).id; Music.lists.add(id, listOf(a, b)); Music.musicVersion++ }
            // Mood is wrong, on this device
            Harness.ui { MoodExamples.markWrong(listOf(a to both.toList()), forGood = true) }
            assertEquals(both, MoodExamples.moodsOf(a)?.toSet())
            assertEquals(both, Moods.all(a).toSet())
            // one that came with a sync, then without the example: what was picked for the song has both by itself
            val came = MoodExampleRules.of(b, listOf("Romantic"), false, both.toList(), System.currentTimeMillis())
            Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF), listOf(came)))
            assertEquals(1, Moods.takeExamples(listOf(came)))
            assertEquals(both, Moods.all(b).toSet())
            Prefs.setText(MoodExampleRules.PREF, hadExamples)
            Harness.ui { MoodExamples.touched() }
            assertEquals(both, Moods.all(b).toSet())
        } finally {
            Prefs.setText(MoodExampleRules.PREF, hadExamples)
            Harness.ui { MoodExamples.touched(); Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }; Music.musicVersion++ }
        }
    }
}
