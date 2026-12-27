package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.25, the owner's) Friendship: songs about friends and family, which the words made Romantic before. */
class FriendshipMoodTest {
    @Test fun friendshipIsAMood() {
        assertTrue("Friendship" in MoodRules.ALL)
        assertTrue(MoodRules.apart("Friendship", "Romantic"))
        assertEquals(listOf("Friendship"), MoodRules.shape(listOf("Friendship", "Romantic")))
        assertTrue(MoodGuideRules.SHORT.containsKey("Friendship"))
        assertTrue(MoodGuideRules.MOODS.any { it.first == "Friendship" })
    }

    /** (9.1.5, the owner's) A song that fits both, picked by hand: both stay; the scan still gives one of them. */
    @Test fun bothWhenPickedByHand() {
        val both = listOf("Romantic", "Friendship", "Calm")
        assertFalse(MoodRules.apartByHand("Friendship", "Romantic")); assertFalse(MoodRules.apartByHand("Romantic", "Friendship"))
        assertEquals(both, MoodRules.shapeKept(both))
        assertEquals(listOf("Romantic", "Calm"), MoodRules.shape(both))
        // every other pair is as it was
        for (a in MoodRules.ALL) for (b in MoodRules.ALL) if (setOf(a, b) != setOf("Friendship", "Romantic"))
            assertEquals("$a $b", MoodRules.apart(a, b), MoodRules.apartByHand(a, b))
        assertEquals(listOf("Happy"), MoodRules.shapeKept(listOf("Happy", "Sad")))
        // as an example: kept, read back, and told to the AI with both
        val e = MoodExampleRules.Example("Both Ways", "Test Band", listOf("Romantic", "Calm"), false, both, 5)
        val back = MoodExampleRules.parse(MoodExampleRules.line(e))!!
        assertEquals(both, MoodExampleRules.moodsOf(back))
        assertTrue(MoodExampleRules.aiLine(back).contains("Romantic, Friendship, Calm"))
        // the scan: words that say both plainly still give one
        val got = MoodRules.judge(null, "", lyrics = mapOf("Friendship" to 0.8, "Romantic" to 0.8)).moods.map { it.first }
        assertEquals(got.toString(), 1, got.count { it == "Friendship" || it == "Romantic" })
    }

    @Test fun wordsAboutAFriendReadAsFriendship() {
        val r = LyricsMood.read("""
            When the lights go out, I'll go with you
            You're my blood, you're my brother
            I got your back, my best friend
            When the lights go out, I'll go with you
            You're my blood, you're my brother
        """.trimIndent())
        val f = r.scores["Friendship"] ?: 0.0
        assertTrue("friendship $f", f >= 0.5)
        assertTrue(f > (r.scores["Romantic"] ?: 0.0))
    }

    @Test fun aLoveSongStaysRomantic() {
        val r = LyricsMood.read("""
            I fell in love with you, darling
            Hold me close, kiss me tonight
            You're my lover, my sweetheart
            I fell in love with you, darling
        """.trimIndent())
        assertTrue((r.scores["Romantic"] ?: 0.0) > (r.scores["Friendship"] ?: 0.0))
        val got = MoodRules.judge(null, "", words = r).moods.map { it.first }
        assertTrue("Romantic" in got); assertFalse("Friendship" in got)
    }

    @Test fun friendshipWordsTakeTheSongFromRomantic() {
        val got = MoodRules.judge(null, "", lyrics = mapOf("Friendship" to 0.7, "Romantic" to 0.5, "Happy" to 0.3)).moods.map { it.first }
        assertTrue(got.toString(), "Friendship" in got); assertFalse("Romantic" in got)
        // a love song with a friend mentioned in passing stays a love song
        val love = MoodRules.judge(null, "", lyrics = mapOf("Romantic" to 0.8, "Friendship" to 0.2)).moods.map { it.first }
        assertTrue("Romantic" in love); assertFalse("Friendship" in love)
    }

    @Test fun aFriendshipTagCounts() {
        val got = MoodRules.judge(null, "", tags = mapOf("friendship" to 1.0, "indie" to 0.5)).moods.map { it.first }
        assertTrue(got.toString(), "Friendship" in got)
    }

    @Test fun songsReadBeforeGetItFromTheirThemes() {
        val old = LyricsReading.fromScores(mapOf("Romantic" to 0.5, "Happy" to 0.4), 0.5, 0.5, listOf("friendship", "loyalty"), "ai", 0.8)
        assertTrue((old.points()["Friendship"] ?: 0.0) >= 0.5)
        val girlfriend = LyricsReading.fromScores(mapOf("Romantic" to 0.8), 0.5, 0.5, listOf("girlfriend"), "ai", 0.8)
        assertFalse("Friendship" in girlfriend.points())
        // kept in the tag and read back
        val back = LyricsReading.parse(LyricsReading.fromScores(mapOf("Friendship" to 0.7), 0.5, 0.5, emptyList(), "words", 0.7).tag())
        assertEquals(0.7, back!!.scores["Friendship"]!!, 0.001)
    }

    @Test fun theDjHearsFriends() {
        assertEquals("Friendship", MoodSetRules.feeling("put on something for me and my friends")?.from)
    }
}
