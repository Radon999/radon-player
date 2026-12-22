package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every mood that fits a song, the sound and the words weighed against each other, and the nudge from your fixes. */
class MoodRulesTest {
    // (Loud and busy as records really measure: -11 dB and 3.6 notes a second, as this had, is a quiet, sparse song
    // on the scale the rules read since November 2026.)
    private val upbeat = SoundFeatures(loud = -6.5, range = 8.0, bpm = 124.0, beat = 0.58, bright = 2700.0, onsets = 5.2, major = 0.6)
    private val slowMinor = SoundFeatures(loud = -21.0, range = 12.0, bpm = 70.0, beat = 0.15, bright = 1300.0, onsets = 1.4, major = -0.6)
    private val pop = SoundFeatures(loud = -12.0, range = 8.0, bpm = 105.0, beat = 0.4, bright = 2200.0, onsets = 3.0, major = 0.3)

    @Test fun everyMoodThatFits() {
        val j = MoodRules.judge(pop, "Pop", mapOf("dance" to 1.0, "summer" to 0.5, "love" to 0.4))
        assertTrue(j.moods.size in 1..MoodRules.MOST_TAGGED)
        // (8.4) one mood of its own at most, and Energetic beside it; then the ones its tags name ("love": Romantic)
        // (8.4.3) and one of Calm, Groovy and Energetic, always, which the sound gives
        val own = j.moods.filter { (it.first !in j.fromTags || it.first == j.moods.first().first) && it.first !in MoodRules.AXIS }
        assertTrue(own.count { it.first != "Energetic" } <= 1)
        assertEquals(1, j.moods.count { it.first in MoodRules.AXIS })
        assertTrue(j.moods.any { it.first == "Romantic" })
        assertEquals(own.sortedByDescending { it.second }, own)
        val top = j.moods.first().second
        assertTrue(own.drop(1).all { it.second >= MoodRules.FITS_HEARD && it.second >= MoodRules.NEAR_TOP_HEARD * top })   // heard: the looser line
        // Every mood has a score, the ones that fit and the ones that don't.
        assertTrue(j.scores.keys.containsAll(j.moods.map { it.first }))
        assertTrue(j.scores.values.all { it in 0.0..1.0 })
        assertEquals(j.moods, MoodRules.decide(pop, "Pop", mapOf("dance" to 1.0, "summer" to 0.5, "love" to 0.4)))
    }

    /** The sound is read on the scale records really have (docs/rebuild/MOOD_SCAN_REVIEW.md): a quiet, slow, sparse
     *  record of today (-12.5 dB) sounds calm, not energetic, and a loud, fast, busy one the other way round. On the
     *  scale before, both were "as loud as it gets", and nearly every song came out Energetic. */
    @Test fun loudnessIsReadOnTheScaleRecordsHave() {
        val quiet = MoodRules.fromSound(SoundFeatures(loud = -12.5, range = 12.0, bpm = 88.0, beat = 0.25, bright = 1500.0, onsets = 3.6, major = 0.1))
        val loud = MoodRules.fromSound(SoundFeatures(loud = -6.0, range = 8.0, bpm = 140.0, beat = 0.6, bright = 2500.0, onsets = 5.8, major = 0.1))
        assertTrue(quiet.getValue("Calm") > quiet.getValue("Energetic") + 0.5)
        assertTrue(loud.getValue("Energetic") > loud.getValue("Calm") + 0.5)
        assertTrue(loud.getValue("Energetic") - quiet.getValue("Energetic") > 0.5)
        // And a song is in four moods at most, each close to its top one
        assertTrue(MoodRules.MOST <= 4 && MoodRules.NEAR_TOP_HEARD >= 0.7)
    }

    @Test fun oneClearMoodIsNotSpreadThin() {
        // Only a genre: one mood, not a handful of weak ones.
        assertEquals(listOf("Energetic"), MoodRules.decide(null, "Death Metal").map { it.first }.take(1))   // (8.4: Intense is Sad, metal Energetic)
        assertTrue(MoodRules.decide(null, "Pop").size <= 2)
    }

    @Test fun anUpbeatSoundIsntMadeSadByAHint() {
        val hint = mapOf("Sad" to 0.4, "Happy" to 0.3)
        assertFalse("Sad" in MoodRules.decide(upbeat, "", lyrics = hint).map { it.first })
        // (8.4, the owner's rule) The sound leads Happy and Sad: plainly sad words over a plainly upbeat sound don't make
        // it sad, and it is never both.
        val plain = MoodRules.decide(upbeat, "", lyrics = mapOf("Sad" to 0.95)).map { it.first }
        assertFalse("Sad" in plain)
        assertFalse(plain.containsAll(listOf("Happy", "Sad")))
    }

    @Test fun theSoundAndTheWordsBothAlwaysCount() {
        // A hint of sad words in an upbeat song (Last.fm calls it sad too) counts for less, but not for nothing.
        // (8.4: a middling pop sound: over a plainly upbeat one the sound now leads Sad, and it comes to nothing)
        val without = MoodRules.judge(pop, "", mapOf("sad" to 0.6), lyrics = mapOf("Happy" to 0.3)).scores["Sad"] ?: 0.0
        val with = MoodRules.judge(pop, "", mapOf("sad" to 0.6), lyrics = mapOf("Happy" to 0.3, "Sad" to 0.4)).scores["Sad"] ?: 0.0
        assertTrue(with > without)
        // Every mood weighs both (8.4, the owner's wish): the words more for Romantic (8.4: Intense is Sad), the sound more for
        // Happy, Sad, Energetic, Calm and Dreamy, and neither is ever 0. Not heard yet, the words count the same for all.
        for (m in listOf("Romantic")) assertTrue(MoodRules.wordsWeight(m) > 1.0 && MoodRules.soundWeight(m) < 1.0)
        for (m in listOf("Happy", "Sad", "Energetic", "Calm", "Dreamy")) assertTrue(MoodRules.soundWeight(m) > 1.0 && MoodRules.wordsWeight(m) < MoodRules.wordsWeight("Romantic"))
        // Focus (inspirational workout music) goes by both alike
        assertTrue(MoodRules.soundWeight("Focus") == 1.0 && MoodRules.wordsWeight("Focus") in 1.0..1.3)
        for (m in MoodRules.ALL) assertTrue(MoodRules.wordsWeight(m) > 0.25 && MoodRules.soundWeight(m) > 0.25 && MoodRules.wordsWeight(m, heard = false) == 1.0)
    }

    @Test fun aSlowMinorSoundIsntMadeHappyByAHint() {
        assertFalse("Happy" in MoodRules.decide(slowMinor, "", lyrics = mapOf("Happy" to 0.4, "Sad" to 0.5)).map { it.first })
        assertEquals("Sad", MoodRules.decide(slowMinor, "", lyrics = mapOf("Happy" to 0.4, "Sad" to 0.5)).first().first)
    }

    @Test fun agreeingIsSurerThanDisagreeing() {
        val sadWords = LyricsReading.fromScores(mapOf("Sad" to 0.9, "Calm" to 0.5), -0.7, 0.25, emptyList(), "words", 0.8)
        val gladWords = LyricsReading.fromScores(mapOf("Happy" to 0.9, "Party" to 0.6), 0.8, 0.75, emptyList(), "words", 0.8)
        val agree = MoodRules.judge(slowMinor, "", words = sadWords)
        val clash = MoodRules.judge(slowMinor, "", words = gladWords)
        assertTrue(agree.confidence > clash.confidence)
        assertTrue(clash.conflict >= 0.5)
        assertTrue(agree.conflict < 0.2)
    }

    @Test fun oppositesOnlyWhenBothArePlain() {
        // Sad tags on a pop song: Sad, and not Happy from the genre too.
        val got = MoodRules.decide(null, "Pop", mapOf("sad" to 1.0, "melancholic" to 0.8)).map { it.first }
        assertEquals("Sad", got.first())
        assertFalse("Happy" in got)
    }

    @Test fun aNudgeTipsButNeverDecides() {
        val base = MoodRules.judge(pop, "Pop", mapOf("love" to 0.4))
        val before = base.scores["Romantic"] ?: 0.0
        assertTrue(before > 0)
        val nudged = MoodRules.judge(pop, "Pop", mapOf("love" to 0.4), bias = mapOf("Romantic" to MoodLearn.CAP, "Party" to -MoodLearn.CAP))
        assertEquals(before + MoodLearn.CAP, nudged.scores["Romantic"] ?: 0.0, 0.011)
        // A mood the song says nothing of isn't nudged in.
        assertEquals(MoodRules.judge(pop, "Pop").scores["Intense"], MoodRules.judge(pop, "Pop", bias = mapOf("Intense" to MoodLearn.CAP)).scores["Intense"])
        // No clues of its own: a nudge alone gives no mood.
        assertTrue(MoodRules.judge(null, "", bias = mapOf("Sad" to MoodLearn.CAP)).moods.isEmpty())
        // A mood the song plainly is stays (a nudge down counts for little there).
        val metal = MoodRules.judge(null, "Death Metal", mapOf("aggressive" to 1.0), bias = mapOf("Energetic" to -MoodLearn.CAP))
        assertEquals("Energetic", metal.main)
        // Near the line: a nudge up brings a mood in.
        val near = MoodRules.judge(null, "", mapOf("chill" to 0.19, "happy" to 1.0))
        val chill = near.scores["Calm"] ?: 0.0
        assertTrue(chill < MoodRules.FITS && chill + MoodLearn.CAP >= MoodRules.FITS)
        assertTrue((MoodRules.judge(null, "", mapOf("chill" to 0.19, "happy" to 1.0), bias = mapOf("Calm" to MoodLearn.CAP)).scores["Calm"] ?: 0.0) >= MoodRules.FITS)
    }

    // (8.4.22, the owner's: Scan moods went through the whole library again) the scan says what it will do first
    @Test fun scanSaysItDoesOnlyNewSongs() {
        assertEquals("12 new songs to hear, 12 songs' words to read", MoodRules.scanPlanText(12, 12, 12))
        assertEquals("1 new song to hear, 1 song's words to read, 30 files to write the moods into (nothing heard again)", MoodRules.scanPlanText(1, 1, 31))
        assertEquals("nothing to do", MoodRules.scanPlanText(0, 0, 0))
    }

    /** (8.4.42, the owner's) The DJ never says which part of a song is happy and which is sad. */
    @Test fun neverWhichPartIsHappyOrSad() {
        assertTrue(MoodRules.splitsHappySad("An upbeat tune hiding sad lyrics about leaving home."))
        assertTrue(MoodRules.splitsHappySad("Happy words over a sad sound."))
        assertTrue(MoodRules.splitsHappySad("The cheerful melody belies a story of loss."))
        assertTrue(MoodRules.splitsHappySad("Sad lyrics, but a hopeful sound."))
        assertFalse(MoodRules.splitsHappySad("Missing someone you grew up with, and being glad you knew them."))
        assertFalse(MoodRules.splitsHappySad("A love song about a long drive home at night."))
        assertFalse(MoodRules.splitsHappySad("Finding your way after a breakup, sad but hopeful."))
    }
}
