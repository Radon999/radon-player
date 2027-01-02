package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.2.14) The latest test of the mood scan: its numbers are worked out from its songs, and are the ones it gave. */
class MoodTestRulesTest {
    private val t = MoodTestRules.latest
    private fun of(m: String) = t.moods.first { it.mood == m }

    @Test fun theNumbersOfThe30December() {
        assertEquals(1194, t.songs.size)
        assertEquals(mapOf("Happy" to (71 to 79), "Bittersweet" to (33 to 62), "Energetic" to (80 to 83), "Calm" to (71 to 73), "Groovy" to (48 to 69),
            "Dreamy" to (75 to 74), "Focus" to (86 to 87), "Romantic" to (80 to 82), "Friendship" to (76 to 76), "Sad" to (75 to 79)),
            t.moods.associate { it.mood to (MoodTestRules.whole(it.before.score) to MoodTestRules.whole(it.now.score)) })
        assertEquals(76, MoodTestRules.whole(t.score)); assertEquals(70, MoodTestRules.whole(t.scoreBefore))
        assertEquals(564, t.exact); assertEquals(42, t.none); assertEquals(588, t.some)
        assertEquals(38, MoodExampleRules.percentOf(t.exactBefore, t.songs.size))
        assertEquals("Focus", t.moods.first().mood); assertEquals("Bittersweet", t.moods.last().mood)
    }

    /** Only the base app's own examples were tested: none of its songs is anything else's. */
    @Test fun onlySongsWithAnExample() {
        val base = MoodExampleRules.shipped("").map { it.song }.toSet()
        assertEquals(emptyList<String>(), t.songs.filter { statsKey(it.title, it.artist) !in base }.map { it.title })
        assertTrue(t.songs.all { it.right.isNotEmpty() && MoodRules.ALL.containsAll(it.right + it.said + it.before) })
    }

    @Test fun whatItSays() {
        assertEquals("Found 231 of the 287 Happy songs (80%). Said Happy 301 times, right 231 (77%).", MoodTestRules.line(of("Happy")))
        assertEquals("was 33%", MoodTestRules.was(33, 62)); assertEquals("same as before", MoodTestRules.was(76, 76))
        val (a, b) = MoodTestRules.parse("A\tX\t\tHappy;Calm\tCalm;Happy\tSad\nB\tX\tLow Tide\tSad\t\tSad\nnot a song\n")
        assertEquals("All right: Happy, Calm", MoodTestRules.line(a)); assertTrue(a.allRight)
        assertEquals("The scan said no moods. The right moods: Sad", MoodTestRules.line(b)); assertTrue(b.noneRight)
    }
}
