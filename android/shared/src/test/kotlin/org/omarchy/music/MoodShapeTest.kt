package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 8.4, the owner's rules: Party and Hype are Energetic, Chill is Calm, Dark and Intense are Sad; a Sad song is never
 *  Happy, a Calm one never Energetic; Romantic, Dreamy and Focus go with any; a plainly sad song is Sad alone; the
 *  sound leads Happy, Sad, Energetic, Calm and Dreamy, the words Romantic, and Focus goes by both. */
class MoodShapeTest {
    private val upbeat = SoundFeatures(loud = -6.0, range = 8.0, bpm = 124.0, beat = 0.6, bright = 2400.0, onsets = 5.2, major = 0.5)
    private val slowSad = SoundFeatures(loud = -16.0, range = 10.0, bpm = 70.0, beat = 0.15, bright = 1350.0, onsets = 2.0, major = -0.5)
    /** A pop song of middling pace (100 BPM: not "fast"), major and bright: before 8.4, sad words made songs like it Sad. */
    private val midPop = SoundFeatures(loud = -7.5, range = 8.0, bpm = 100.0, beat = 0.55, bright = 2200.0, onsets = 4.6, major = 0.4)

    @Test fun partyAndHypeAreEnergetic() {
        for (m in listOf("Party", "Hype", "Chill", "Dark", "Intense")) assertFalse(m in MoodRules.ALL)
        assertEquals("Energetic", MoodRules.canon("Party")); assertEquals("Energetic", MoodRules.canon("hype")); assertEquals("Sad", MoodRules.canon("Sad"))
        assertEquals("Calm", MoodRules.canon("Chill")); assertEquals("Sad", MoodRules.canon("dark")); assertEquals("Sad", MoodRules.canon("Intense"))
        assertEquals(listOf("Energetic", "Happy"), MoodRules.canonAll(listOf("Party", "Hype", "Energetic", "Happy")))
        assertEquals(mapOf("Energetic" to 0.8, "Sad" to 0.2), MoodRules.fold(mapOf("Party" to 0.8, "Hype" to 0.5, "Sad" to 0.2)))
        assertEquals("Energetic", MoodRules.decide(null, "House").first().first)
        assertEquals("mood:Energetic", SetRules.canon("mood:Energetic+Party+Hype"))
    }

    @Test fun moodsThatCantGoTogether() {
        assertEquals(listOf("Happy", "Energetic", "Romantic"), MoodRules.shape(listOf("Happy", "Sad", "Party", "Romantic")))
        assertEquals(listOf("Energetic", "Sad"), MoodRules.shape(listOf("Hype", "Sad", "Dark", "Intense", "Happy")))
        assertEquals(listOf("Calm"), MoodRules.shape(listOf("Chill", "Energetic")))
        assertEquals(listOf("Energetic"), MoodRules.shape(listOf("Energetic", "Calm")))
        assertEquals(listOf("Dreamy", "Sad", "Calm"), MoodRules.shape(listOf("Dreamy", "Sad", "Happy", "Calm")))
        assertEquals(listOf("Sad", "Romantic", "Focus"), MoodRules.shape(listOf("Sad", "Romantic", "Happy", "Focus", "Dreamy")))
        assertTrue(MoodRules.apart("Happy", "Intense") && MoodRules.apart("Calm", "Energetic") && !MoodRules.apart("Romantic", "Sad"))
        for (s in listOf(upbeat, slowSad, midPop)) for (words in listOf(emptyMap(), mapOf("Sad" to 0.9), mapOf("Happy" to 0.9, "Romantic" to 0.6), mapOf("Intense" to 0.9))) {
            val got = MoodRules.decide(s, "Pop", mapOf("dance" to 0.5, "sad" to 0.4, "love" to 0.3, "chill" to 0.4), lyrics = words).map { it.first }
            assertTrue(got.toString(), got.size in 1..MoodRules.MOST)
            for (a in got) for (b in got) assertFalse(got.toString(), MoodRules.apart(a, b))
        }
    }

    @Test fun aPlainlySadSongIsSadAlone() {
        val j = MoodRules.judge(slowSad, "", mapOf("sad" to 1.0, "heartbreak" to 0.8), lyrics = mapOf("Sad" to 0.95))
        assertEquals(listOf("Sad"), j.moods.map { it.first })
        assertTrue((j.scores["Sad"] ?: 0.0) >= MoodRules.ONLY_SAD)
    }

    @Test fun theSoundSaysHappyOrSadNotTheWords() {
        // A plainly happy-sounding song (loud, quick, bright, major) with sad words: happy, as it sounds
        val j = MoodRules.judge(upbeat, "", lyrics = mapOf("Sad" to 0.9, "Romantic" to 0.2))
        assertFalse(j.moods.toString(), "Sad" in j.moods.map { it.first } || "Intense" in j.moods.map { it.first })
        assertTrue(j.moods.toString(), "Happy" in j.moods.map { it.first })
        // A slow, quiet, minor song with glad words: sad, as it sounds
        val k = MoodRules.judge(slowSad, "", lyrics = mapOf("Happy" to 0.8))
        assertEquals("Sad", k.main)
    }

    @Test fun theWordsLeadRomantic() {
        // The same middling sound: love words make it Romantic; dark or heartbreaking words Sad (8.4: Intense is Sad), not Happy
        assertTrue("Romantic" in MoodRules.judge(midPop, "", lyrics = mapOf("Romantic" to 0.9)).moods.map { it.first })
        val dark = MoodRules.judge(midPop, "", lyrics = mapOf("Dark" to 0.9, "Intense" to 0.8)).moods.map { it.first }
        assertTrue(dark.toString(), dark == listOf("Sad"))
    }

    @Test fun oldReadingsAndTagsWithPartyOrHype() {
        val r = LyricsReading.parse("Party;0.80;second=Hype;valence=0.70;energy=0.90;by=ai;v=2;scores=Party:0.80,Hype:0.60,Happy:0.40")!!
        assertEquals("Energetic", r.mood); assertEquals("", r.second)
        assertEquals(0.8, r.scores["Energetic"]!!, 0.001); assertFalse("Party" in r.scores)
        assertEquals("Energetic;Happy", MoodTag.pickAll("Party; Hype; Happy"))
    }

    /** (8.4) Focus, the owner's: inspirational workout music, songs to work hard and keep moving to. */
    @Test fun focusIsInspirationalWorkoutMusic() {
        val push = LyricsMood.read("""
            I fell down but I get back up
            Never give up, keep pushing on
            They said I'd break but I'm stronger now
            Nothing can stop me, I was born for this
            I'll prove them wrong, one more round
        """.trimIndent())
        assertEquals(push.scores.toString(), "Focus", push.mood)
        // A loud, driving song with those words: Focus, Energetic beside it
        val loud = SoundFeatures(loud = -6.0, range = 12.0, bpm = 125.0, beat = 0.65, bright = 2100.0, onsets = 4.8, major = -0.3)
        val got = MoodRules.judge(loud, "Pop Rock", words = push).moods.map { it.first }
        assertTrue(got.toString(), "Focus" in got && "Energetic" in got)
        // The same sound with love words isn't Focus: the words count as much as the sound
        val love = MoodRules.judge(loud, "Pop Rock", lyrics = mapOf("Romantic" to 0.9)).moods.map { it.first }
        assertFalse(love.toString(), "Focus" in love)
        assertEquals("Focus", MoodRules.decide(null, "", mapOf("workout" to 1.0, "motivational" to 0.8)).first().first)
        // Soundtracks are fantastic for Focus (the owner's)
        assertEquals("Focus", MoodRules.decide(null, "Soundtrack").first().first)
        assertEquals("Focus", MoodRules.decide(null, "", mapOf("soundtrack" to 1.0, "epic" to 0.6)).first().first)
        // and soft, slow, even music isn't
        val soft = SoundFeatures(loud = -22.0, range = 3.0, bpm = 72.0, beat = 0.15, bright = 1300.0, onsets = 2.0)
        assertFalse("Focus" in MoodRules.judge(soft, "Classical").moods.map { it.first })
    }

    /** (8.4, the owner's) Soundtracks: Focus when they have no words, never Intense, rarely Sad; Calm, Energetic or Happy
     *  beside Focus as they sound. Songs with no words lean Focus. */
    @Test fun soundtracksAndSongsWithNoWords() {
        val none = LyricsReading(instrumental = true, confidence = 1.0)
        val soft = SoundFeatures(loud = -22.0, range = 9.0, bpm = 70.0, beat = 0.15, bright = 1500.0, onsets = 2.0, major = 0.4)
        val big = SoundFeatures(loud = -7.0, range = 14.0, bpm = 132.0, beat = 0.6, bright = 2300.0, onsets = 5.0, major = 0.5)
        val dark = SoundFeatures(loud = -9.0, range = 12.0, bpm = 90.0, beat = 0.4, bright = 1200.0, onsets = 4.5, major = -0.7)
        for (s in listOf(soft, big, dark)) {
            val j = MoodRules.judge(s, "Soundtrack", words = none).moods.map { it.first }
            assertTrue(j.toString(), "Focus" in j && "Intense" !in j && j.size <= MoodRules.MOST)
        }
        assertTrue("Calm" in MoodRules.judge(soft, "Soundtrack", words = none).moods.map { it.first })
        MoodRules.judge(big, "Soundtrack", words = none).let { assertTrue(it.moods.toString() + it.scores, "Energetic" in it.moods.map { m -> m.first }) }
        // and Dreamy: a floating one, no beat to speak of, sparse and warm
        val floating = SoundFeatures(loud = -18.0, range = 7.0, bpm = 0.0, beat = 0.05, bright = 1200.0, onsets = 1.5, major = 0.2)
        MoodRules.judge(floating, "Soundtrack", words = none).let { assertTrue(it.moods.toString() + it.scores, "Dreamy" in it.moods.map { m -> m.first } && "Focus" in it.moods.map { m -> m.first }) }
        // By the album's name or Last.fm's tags too
        assertTrue(MoodRules.soundtrackAlbum("Interstellar (Original Motion Picture Soundtrack)") && MoodRules.soundtrackAlbum("Game OST"))
        assertFalse(MoodRules.soundtrackAlbum("Night Visions")); assertFalse(MoodRules.soundtrack("Rock", mapOf("score" to 0.1)))
        val byAlbum = MoodRules.judge(dark, "", words = none, soundtrack = true).moods.map { it.first }
        assertTrue(byAlbum.toString(), "Focus" in byAlbum && "Intense" !in byAlbum)
        // Sad counts for less (heavy words: Intense is Sad now)
        val heavy = MoodRules.judge(dark, "Soundtrack", lyrics = mapOf("Intense" to 1.0, "Sad" to 0.6))
        assertFalse(heavy.moods.toString(), "Intense" in heavy.scores)
        assertTrue((heavy.scores["Sad"] ?: 0.0) < (MoodRules.judge(dark, "", lyrics = mapOf("Intense" to 1.0, "Sad" to 0.6)).scores["Sad"] ?: 0.0))
        // A song with no words, not a soundtrack, leans Focus: more than with words saying nothing of it
        val mid = SoundFeatures(loud = -12.0, range = 8.0, bpm = 110.0, beat = 0.45, bright = 1900.0, onsets = 4.0)
        assertTrue((MoodRules.judge(mid, "Electronic", words = none).scores["Focus"] ?: 0.0) > (MoodRules.judge(mid, "Electronic").scores["Focus"] ?: 0.0))
    }

    /** (8.4, the owner's) Happy and Sad still use the words, but the sound comes first: a song that sounds in between
     *  goes by its words. */
    @Test fun happyAndSadUseTheWordsWhenTheSoundIsInBetween() {
        val between = SoundFeatures(loud = -9.0, range = 8.0, bpm = 110.0, beat = 0.45, bright = 1950.0, onsets = 4.0, major = 0.1)
        val sad = MoodRules.judge(between, "", lyrics = mapOf("Sad" to 0.9)).moods.map { it.first }
        val happy = MoodRules.judge(between, "", lyrics = mapOf("Happy" to 0.9)).moods.map { it.first }
        assertTrue(sad.toString(), sad.first() == "Sad" && "Happy" !in sad)
        assertTrue(happy.toString(), "Happy" in happy && "Sad" !in happy)
    }

    /** (8.4, the owner's) Focus words go far past a few examples; study and focus tags count for Focus too. */
    @Test fun moreFocusWordsAndStudyTags() {
        for (line in listOf("whatever it takes, we go the distance", "I'll get back up again and again", "eyes on the prize every night",
                "no days off, we work harder", "rising from the ashes", "this is my time, now or never", "I'm unbreakable",
                "come back stronger than ever", "one step at a time, don't stop believing", "nothing can hold me back",
                "prove them wrong", "fire in my eyes and in my heart", "relentless, resilient, undefeated")) {
            val r = LyricsMood.read(line + "\n" + line)
            assertTrue(line + ": " + r.scores, r.scores.maxByOrNull { it.value }?.key == "Focus" && (r.scores["Focus"] ?: 0.0) >= 0.2)
        }
        assertEquals("Focus", MoodRules.decide(null, "", mapOf("study" to 1.0)).first().first)
        assertEquals("Focus", MoodRules.decide(null, "", mapOf("concentration" to 1.0, "instrumental" to 0.5)).first().first)
    }
}
