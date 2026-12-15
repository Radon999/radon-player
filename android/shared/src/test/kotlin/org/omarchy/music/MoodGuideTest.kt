package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4) The ⓘ texts: every mood explained, in the moods' order, and the DJ's text names its sets. */
class MoodGuideTest {
    @Test fun everyMoodIsExplained() {
        assertEquals(MoodRules.ALL, MoodGuideRules.MOODS.map { it.first })
        val text = MoodGuideRules.moods()
        for (m in MoodRules.ALL) assertTrue(m, text.contains("$m: "))
        assertTrue(text.contains("up to four"))
        assertTrue(MoodRules.MOST == 4)
    }

    @Test fun theDjTextNamesItsSets() {
        val text = MoodGuideRules.dj()
        for (n in listOf("On repeat", "Mood sets", "Deep cuts", "On this day", "300", "pause the music with your headphones")) assertTrue(n, text.contains(n))
    }
}

/** (8.4) Check these aimed better: the songs the sound plainly says otherwise of come first. */
class MoodClashTest {
    private val upbeat = SoundFeatures(loud = -6.0, range = 8.0, bpm = 124.0, beat = 0.6, bright = 2400.0, onsets = 5.2, major = 0.5)
    private val slowSad = SoundFeatures(loud = -16.0, range = 10.0, bpm = 70.0, beat = 0.15, bright = 1350.0, onsets = 2.0, major = -0.5)

    @Test fun aHappySoundingSongInSadClashes() {
        val c = MoodRules.clash(listOf("Sad"), upbeat)
        // (8.4.3: Sad is never Energetic, and this one is plainly lively)
        assertTrue(c.toString(), c != null && c.second in setOf("it sounds Happy, not Sad", "it sounds Energetic, not Sad"))
        val calm = MoodRules.clash(listOf("Calm"), upbeat)
        assertTrue(calm.toString(), calm != null && "Energetic" in calm.second)
    }

    @Test fun aSadSoundingSongInSadDoesnt() {
        assertEquals(null, MoodRules.clash(listOf("Sad", "Calm"), slowSad))
        assertEquals(null, MoodRules.clash(listOf("Bittersweet"), upbeat))
        assertEquals(null, MoodRules.clash(listOf("Sad"), null))
    }
}

/** (8.4) Songs that build: a quiet start and a big ending. */
class SongBuildsTest {
    @Test fun aSongThatBuilds() {
        val up = listOf(20.0 to 0.1, 20.0 to 0.2, 20.0 to 0.4, 20.0 to 0.6, 20.0 to 0.8, 20.0 to 0.9)
        assertTrue(SoundMood.builds(up) >= MoodRules.BUILDS)
        assertTrue(SoundMood.builds(up.reversed()) <= -MoodRules.BUILDS)
        assertEquals(0.0, SoundMood.builds(List(6) { 20.0 to 0.5 }), 1e-9)
        assertEquals(0.0, SoundMood.builds(listOf(20.0 to 0.1)), 1e-9)
        assertTrue(MoodRules.buildsUp(SoundFeatures(build = 0.4)))
        assertTrue("it builds up" in MoodWhyRules.soundWords(SoundFeatures(bpm = 120.0, build = 0.4)))
    }
}

/** (8.4) The AI hears the sound only where the sound and the words disagree. */
class SoundWordsDisagreeTest {
    private val upbeat = SoundFeatures(loud = -6.0, range = 8.0, bpm = 124.0, beat = 0.6, bright = 2400.0, onsets = 5.2, major = 0.5)
    private val slowSad = SoundFeatures(loud = -16.0, range = 10.0, bpm = 70.0, beat = 0.15, bright = 1350.0, onsets = 2.0, major = -0.5)

    @Test fun onlyWhenTheyDisagree() {
        assertTrue(MoodRules.soundWordsDisagree(upbeat, LyricsReading(mood = "Sad", valence = -0.6, energy = 0.5)))
        assertTrue(MoodRules.soundWordsDisagree(slowSad, LyricsReading(mood = "Happy", valence = 0.6, energy = 0.5)))
        assertFalse(MoodRules.soundWordsDisagree(slowSad, LyricsReading(mood = "Sad", valence = -0.6, energy = 0.4)))
        assertFalse(MoodRules.soundWordsDisagree(upbeat, LyricsReading(mood = "Happy", valence = 0.6, energy = 0.6)))
        assertFalse(MoodRules.soundWordsDisagree(null, LyricsReading(mood = "Sad", valence = -0.6)))
        assertFalse(MoodRules.soundWordsDisagree(upbeat, LyricsReading(instrumental = true)))
    }
}

/** (8.4, the owner's) Last.fm's tags for the song are right: a mood they plainly name is added, past four too, but
 *  never Happy with Sad or Bittersweet (nor Calm with Energetic). */
class TagsAddMoodsTest {
    private val upbeat = SoundFeatures(loud = -6.0, range = 8.0, bpm = 124.0, beat = 0.6, bright = 2400.0, onsets = 5.2, major = 0.5)

    @Test fun aTaggedMoodIsAdded() {
        val j = MoodRules.judge(upbeat, "", tags = mapOf("dreamy" to 0.6, "romantic" to 0.5))
        val got = j.moods.map { it.first }
        assertTrue(got.toString(), "Dreamy" in got && "Romantic" in got)
        assertTrue(got.size <= MoodRules.MOST_TAGGED)
    }

    @Test fun neverAgainstHappySadOrBittersweet() {
        val j = MoodRules.judge(upbeat, "", tags = mapOf("sad" to 0.9))
        val got = j.moods.map { it.first }
        assertFalse(got.toString(), "Happy" in got && "Sad" in got)
        assertFalse(got.toString(), "Bittersweet" in got && ("Happy" in got || "Sad" in got))
    }

    @Test fun neverCalmAndEnergetic() {
        val soft = SoundFeatures(loud = -20.0, range = 14.0, bpm = 70.0, beat = 0.15, bright = 1200.0, onsets = 1.2, major = 0.3)
        for ((f, tag) in listOf(upbeat to "calm", upbeat to "chill", soft to "energetic", soft to "upbeat")) {
            val got = MoodRules.judge(f, "", tags = mapOf(tag to 0.9)).moods.map { it.first }
            assertFalse("$tag: $got", "Calm" in got && "Energetic" in got)
        }
    }

    @Test fun aFewTaggersDontDecide() {
        val j = MoodRules.judge(upbeat, "", tags = mapOf("dreamy" to 0.1))
        assertTrue(j.fromTags.isEmpty())
    }
}

/** (8.4.1, the owner's: after the first 8.4 scan Bittersweet, Sad, Focus, Calm and Dreamy were full of wrong songs.) */
class TwoCluesTest {
    private val uplifting = SoundFeatures(loud = -6.0, range = 9.0, bpm = 128.0, beat = 0.6, bright = 2300.0, onsets = 5.0, major = -0.3)
    private val midTempo = SoundFeatures(loud = -9.0, range = 7.0, bpm = 96.0, beat = 0.5, bright = 1900.0, onsets = 4.2, major = 0.1)
    private val ballad = SoundFeatures(loud = -12.0, range = 8.0, bpm = 72.0, beat = 0.35, bright = 1800.0, onsets = 3.0, major = 0.3)

    @Test fun anUpliftingSongInAMinorKeyIsntSad() {
        // words about getting through hard times, pushing on more than sad
        val got = MoodRules.judge(uplifting, "", lyrics = mapOf("Focus" to 0.7, "Sad" to 0.45, "Happy" to 0.3)).moods.map { it.first }
        assertFalse(got.toString(), "Sad" in got || "Bittersweet" in got)
    }

    @Test fun aMidTempoSongWithABeatIsntCalm() {
        val got = MoodRules.judge(midTempo, "", lyrics = mapOf("Romantic" to 0.6)).moods.map { it.first }
        assertFalse(got.toString(), "Calm" in got)
    }

    @Test fun aSoftBalladIsntDreamyByItsSoundAlone() {
        val got = MoodRules.judge(ballad, "", lyrics = mapOf("Romantic" to 0.8)).moods.map { it.first }
        assertFalse(got.toString(), "Dreamy" in got)
        // with dream pop as its genre, it is (its words a little dreamy too)
        assertTrue("Dreamy" in MoodRules.judge(ballad, "Dream Pop", lyrics = mapOf("Romantic" to 0.8, "Dreamy" to 0.4)).moods.map { it.first })
        // (8.4.4, the owner's Bandito) but not when the words plainly say otherwise
        assertFalse("Dreamy" in MoodRules.judge(ballad, "Dream Pop", lyrics = mapOf("Sad" to 0.7, "Focus" to 0.7, "Dreamy" to 0.3)).moods.map { it.first })
    }

    @Test fun aLoveSongIsntFocus() {
        val words = LyricsMood.read("""
            I won't let go, I won't let go of you
            Let's go, baby, get up and dance with me
            It's time to go home, hold me close tonight
        """.trimIndent())
        val got = MoodRules.judge(midTempo, "", words = words).moods.map { it.first }
        assertFalse(got.toString(), "Focus" in got)
    }

    @Test fun soundtracksArentFocusUnlessTagged() {
        val big = SoundFeatures(loud = -7.0, range = 14.0, bpm = 132.0, beat = 0.6, bright = 2300.0, onsets = 5.0, major = 0.5)
        val none = LyricsReading(instrumental = true, confidence = 1.0)
        assertFalse("Focus" in MoodRules.judge(big, "", words = none, soundtrack = true).moods.map { it.first })
        assertFalse("Focus" in MoodRules.judge(big, "", tags = mapOf("instrumental" to 1.0), words = none).moods.map { it.first })
        // (8.4.4, the owner's) a soundtrack is only Calm, Groovy or Energetic: not Focus, even tagged workout
        assertFalse("Focus" in MoodRules.judge(big, "", tags = mapOf("workout" to 0.8), words = none, soundtrack = true).moods.map { it.first })
    }

    @Test fun wordsThatPushOnAreFocus() {
        val got = MoodRules.judge(uplifting, "", lyrics = mapOf("Focus" to 0.9, "Energetic" to 0.4)).moods.map { it.first }
        assertTrue(got.toString(), "Focus" in got)
    }
}

/** (8.4.2) Real songs from the owner's library, with the numbers their scan measured. */
class OwnerSongsTest {
    @Test fun clickClickBoomIsntCalm() {
        val f = SoundFeatures(loud = -7.5, range = 5.5, bpm = 96.2, beat = 0.38, bright = 2894.0, onsets = 4.07, major = 0.033, vary = 0.6, sections = 1)
        val s = MoodRules.fromSound(f)
        assertTrue(s.toString(), (s["Energetic"] ?: 0.0) > (s["Calm"] ?: 0.0))
        assertEquals(null, MoodRules.clash(listOf("Energetic"), f))
    }

    @Test fun number1ByImagineDragonsIsntSad() {
        // the AI's reading from before 8.4 (Intense meant charged then; Focus meant study music)
        val words = LyricsReading.parse("Energetic;0.85;second=Intense;valence=0.35;energy=0.65;themes=self-reliance,resilience,isolation;" +
            "by=ai;v=2;scores=Happy:0.30,Energetic:0.60,Party:0.10,Hype:0.50,Chill:0.10,Focus:0.20,Sad:0.40,Dark:0.20,Intense:0.60;" +
            "meaning=Reclaiming personal worth despite others' betrayal and indifference.")!!
        assertEquals("Energetic", words.mood)
        val f = SoundFeatures(loud = -6.1, range = 14.0, bpm = 93.1, beat = 0.18, bright = 1877.0, onsets = 4.08, major = -0.292, vary = 7.6, sections = 3)
        val got = MoodRules.judge(f, "", words = words).moods.map { it.first }
        assertFalse(got.toString(), "Sad" in got || "Bittersweet" in got)
        assertTrue(got.toString(), "Focus" in got)
    }

    @Test fun migraineIsBittersweet() {
        // the owner's best example: plainly sad words, a bright, quick sound that isn't loud
        val words = LyricsReading.parse("Dark;0.92;second=Intense;valence=-0.65;energy=0.65;themes=mental struggle,isolation,perseverance;" +
            "by=ai;v=2;scores=Energetic:0.30,Dreamy:0.20,Focus:0.40,Sad:0.80,Dark:0.90,Intense:0.85;" +
            "meaning=A person battles internal pain and dark thoughts while seeking connection and hope.")!!
        val f = SoundFeatures(loud = -10.8, range = 16.5, bpm = 173.5, beat = 0.425, bright = 2414.0, onsets = 4.36, major = 0.204, vary = 2.3, sections = 5)
        val got = MoodRules.judge(f, "", words = words).moods.map { it.first }
        assertTrue(got.toString(), "Bittersweet" in got && "Happy" !in got)
    }

    @Test fun oldIntenseOnGloomyWordsIsStillSad() {
        val r = LyricsReading.parse("Intense;0.8;valence=-0.6;energy=0.8;themes=despair;by=ai;v=2;scores=Intense:0.8,Dark:0.6,Sad:0.3")!!
        assertEquals("Sad", r.mood); assertTrue((r.scores["Sad"] ?: 0.0) >= 0.8)
    }
}
