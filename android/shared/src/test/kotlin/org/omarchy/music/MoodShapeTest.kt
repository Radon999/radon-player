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
        // (8.4.3) Sad is never Energetic
        assertEquals(listOf("Energetic", "Happy"), MoodRules.shape(listOf("Hype", "Sad", "Dark", "Intense", "Happy")))
        assertEquals(listOf("Calm"), MoodRules.shape(listOf("Chill", "Energetic")))
        assertEquals(listOf("Energetic"), MoodRules.shape(listOf("Energetic", "Calm")))
        assertEquals(listOf("Dreamy", "Sad", "Calm"), MoodRules.shape(listOf("Dreamy", "Sad", "Happy", "Calm")))
        assertEquals(listOf("Sad", "Romantic", "Focus", "Dreamy"), MoodRules.shape(listOf("Sad", "Romantic", "Happy", "Focus", "Dreamy", "Calm")))
        assertTrue(MoodRules.apart("Happy", "Intense") && MoodRules.apart("Calm", "Energetic") && !MoodRules.apart("Romantic", "Sad"))
        for (s in listOf(upbeat, slowSad, midPop)) for (words in listOf(emptyMap(), mapOf("Sad" to 0.9), mapOf("Happy" to 0.9, "Romantic" to 0.6), mapOf("Intense" to 0.9))) {
            val got = MoodRules.decide(s, "Pop", mapOf("dance" to 0.5, "sad" to 0.4, "love" to 0.3, "chill" to 0.4), lyrics = words).map { it.first }
            assertTrue(got.toString(), got.size in 1..MoodRules.MOST)
            for (a in got) for (b in got) assertFalse(got.toString(), MoodRules.apart(a, b))
        }
    }

    @Test fun aPlainlySadSlowSongIsSadAndCalm() {
        // (8.4.3, the owner's: their sad songs are calm, slow ones; until then a plainly sad song was Sad alone)
        val j = MoodRules.judge(slowSad, "", mapOf("sad" to 1.0, "heartbreak" to 0.8), lyrics = mapOf("Sad" to 0.95))
        assertEquals(listOf("Sad", "Calm"), j.moods.map { it.first })
        assertTrue((j.scores["Sad"] ?: 0.0) >= MoodRules.ONLY_SAD)
    }

    @Test fun theSoundSaysHappyOrSadNotTheWords() {
        // A plainly happy-sounding song with a sad line or two: happy, as it sounds
        val j = MoodRules.judge(upbeat, "", lyrics = mapOf("Sad" to 0.3, "Romantic" to 0.2))
        assertTrue(j.moods.toString(), "Happy" in j.moods.map { it.first } && "Sad" !in j.moods.map { it.first })
        // with plainly sad words: Bittersweet (8.4, the owner's), never Sad
        val b = MoodRules.judge(upbeat, "", lyrics = mapOf("Sad" to 0.9, "Romantic" to 0.2)).moods.map { it.first }
        assertTrue(b.toString(), "Bittersweet" in b && "Sad" !in b && "Happy" !in b)
        // A slow, quiet, minor song with a glad line or two: sad, as it sounds
        val k = MoodRules.judge(slowSad, "", lyrics = mapOf("Happy" to 0.3))
        assertEquals("Sad", k.main)
    }

    @Test fun theWordsLeadRomantic() {
        // The same middling sound: love words make it Romantic; dark or heartbreaking words Sad (8.4: Intense is Sad), not Happy
        assertTrue("Romantic" in MoodRules.judge(midPop, "", lyrics = mapOf("Romantic" to 0.9)).moods.map { it.first })
        val dark = MoodRules.judge(midPop, "", lyrics = mapOf("Dark" to 0.9, "Intense" to 0.8)).moods.map { it.first }
        assertTrue(dark.toString(), ("Sad" in dark || "Bittersweet" in dark) && "Happy" !in dark)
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
        // (8.4, the owner's, later) Soundtracks aren't Focus by being soundtracks: Focus is workout music
        assertFalse("Focus" in MoodRules.decide(null, "Soundtrack").map { it.first })
        // and soft, slow, even music isn't
        val soft = SoundFeatures(loud = -22.0, range = 3.0, bpm = 72.0, beat = 0.15, bright = 1300.0, onsets = 2.0)
        assertFalse("Focus" in MoodRules.judge(soft, "Classical").moods.map { it.first })
    }

    /** (8.4, the owner's, later) Soundtracks go by their sound: Calm, Dreamy, Energetic, Happy or, rarely, Sad; not Focus
     *  by being soundtracks (Focus is workout music). */
    @Test fun soundtracksGoByTheirSound() {
        val none = LyricsReading(instrumental = true, confidence = 1.0)
        val soft = SoundFeatures(loud = -22.0, range = 9.0, bpm = 70.0, beat = 0.15, bright = 1500.0, onsets = 2.0, major = 0.4)
        val big = SoundFeatures(loud = -7.0, range = 14.0, bpm = 132.0, beat = 0.6, bright = 2300.0, onsets = 5.0, major = 0.5)
        val floating = SoundFeatures(loud = -18.0, range = 7.0, bpm = 0.0, beat = 0.05, bright = 1200.0, onsets = 1.5, major = 0.2)
        assertTrue("Calm" in MoodRules.judge(soft, "Soundtrack", words = none).moods.map { it.first })
        assertTrue("Energetic" in MoodRules.judge(big, "Soundtrack", words = none).moods.map { it.first })
        // (8.4.4, the owner's) only Calm, Groovy or Energetic: a floating score is Calm, not Dreamy
        assertEquals(listOf("Calm"), MoodRules.judge(floating, "Soundtrack", words = none).moods.map { it.first })
        assertTrue(MoodRules.soundtrackAlbum("Interstellar (Original Motion Picture Soundtrack)") && MoodRules.soundtrackAlbum("Game OST"))
        assertFalse(MoodRules.soundtrackAlbum("Night Visions"))
        // never Sad (nor any other feeling), even with sad words; by its genre, its artist's tags, or a game's
        val dark = SoundFeatures(loud = -16.0, range = 10.0, bpm = 70.0, beat = 0.15, bright = 1300.0, onsets = 2.0, major = -0.6)
        val sad = mapOf("Sad" to 0.9)
        for (g in listOf(MoodRules.judge(dark, "Soundtrack", lyrics = sad), MoodRules.judge(dark, "Video Game", lyrics = sad),
                MoodRules.judge(dark, "", artistTags = mapOf("soundtrack" to 0.8), lyrics = sad)))
            assertTrue(g.moods.toString(), g.moods.all { it.first in MoodRules.AXIS })
        // (8.4.4, the owner's World Map) Happy when it sounds plainly glad
        val glad = SoundFeatures(loud = -7.0, range = 12.0, bpm = 128.0, beat = 0.6, bright = 2600.0, onsets = 5.0, major = 0.8)
        val w = MoodRules.judge(glad, "Soundtrack", words = none).moods.map { it.first }
        assertTrue(w.toString(), w.all { it in MoodRules.AXIS || it == "Happy" })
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

    /** (8.4, the owner's) Bittersweet: happy and sad at once. 75 to 25 stays the one; 60 to 40 is Bittersweet, and then
     *  neither Happy nor Sad. */
    @Test fun bittersweet() {
        // Happy music (loud, quick, bright, major) with plainly sad words: Bittersweet
        val upbeat = SoundFeatures(loud = -6.5, range = 8.0, bpm = 120.0, beat = 0.55, bright = 2300.0, onsets = 5.0, major = 0.4)
        val j = MoodRules.judge(upbeat, "Alternative", lyrics = mapOf("Sad" to 0.9, "Happy" to 0.2))
        val got = j.moods.map { it.first }
        assertTrue(got.toString() + j.scores, "Bittersweet" in got && "Happy" !in got && "Sad" !in got)
        // A plainly happy song with a sad line or two stays Happy
        val h = MoodRules.judge(upbeat, "Pop", lyrics = mapOf("Happy" to 0.9, "Sad" to 0.2)).moods.map { it.first }
        assertTrue(h.toString(), "Happy" in h && "Bittersweet" !in h)
        // (8.4.1) Words that go both ways on a happy sound aren't enough: Happy
        val both = MoodRules.judge(upbeat, "Pop", lyrics = mapOf("Sad" to 0.6, "Happy" to 0.5)).moods.map { it.first }
        assertTrue(both.toString(), "Bittersweet" !in both)
        // Last.fm's "bittersweet" tag says it
        assertTrue("Bittersweet" in MoodRules.judge(upbeat, "", tags = mapOf("bittersweet" to 0.6)).moods.map { it.first })
        // A genre's Happy against a tag's Sad isn't bittersweet: only the song's own sound or words make it so
        assertEquals("Sad", MoodRules.decide(null, "Pop", mapOf("sad" to 1.0, "melancholic" to 0.8)).first().first)
        assertTrue(MoodRules.apart("Bittersweet", "Happy") && MoodRules.apart("Sad", "Bittersweet"))
    }

    /** (8.4) Why this mood: each mood's points by where they came from. */
    @Test fun whyThisMood() {
        val slowSad = SoundFeatures(loud = -16.0, range = 10.0, bpm = 70.0, beat = 0.15, bright = 1350.0, onsets = 2.0, major = -0.5)
        val j = MoodRules.judge(slowSad, "", mapOf("sad" to 0.8), lyrics = mapOf("Sad" to 0.7))
        val w = j.why.getValue("Sad")
        assertTrue(w.toString(), (w["sound"] ?: 0.0) > 0 && (w["words"] ?: 0.0) > 0 && (w["tags"] ?: 0.0) > 0)
    }

    /** (8.4, the owner's) Slow alone doesn't make a song Sad; Last.fm's tags help but don't decide. */
    @Test fun slowIsntSadAndTagsDontDecide() {
        val slowBright = SoundFeatures(loud = -10.0, range = 8.0, bpm = 72.0, beat = 0.4, bright = 2300.0, onsets = 3.5, major = 0.5)
        assertFalse(MoodRules.judge(slowBright, "").moods.map { it.first }.contains("Sad"))
        // An upbeat song whose artist is tagged sad: not Sad
        val upbeat = SoundFeatures(loud = -6.0, range = 8.0, bpm = 124.0, beat = 0.6, bright = 2400.0, onsets = 5.2, major = 0.5)
        assertFalse(MoodRules.judge(upbeat, "", artistTags = mapOf("sad" to 1.0, "emo" to 0.8)).moods.map { it.first }.contains("Sad"))
    }
}
