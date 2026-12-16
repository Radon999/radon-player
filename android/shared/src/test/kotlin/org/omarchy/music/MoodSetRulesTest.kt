package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4) The DJ's mood rules: feelings, journeys, opposites, night drives, tempos, time of day, reading the room. */
class MoodSetRulesTest {
    private fun to(text: String) = MoodSetRules.feeling(text)?.let { it.from + ">" + it.to }

    @Test fun whatYouSayYouFeel() {
        assertEquals("Calm>Calm", to("I'm so stressed"))
        assertEquals("Sad>Happy", to("sad but I don't want to wallow"))
        assertEquals("Sad>Sad", to("let me be sad"))
        assertEquals("Energetic>Focus", to("pump me up"))
        assertEquals("Focus>Focus", to("I need to focus"))
        assertEquals("Calm>Happy", to("so tired today"))
        assertEquals("Energetic>Calm", to("I'm angry"))
        assertEquals("Dreamy>Calm", to("rainy day"))
        assertEquals("Sad>Bittersweet", to("feeling down"))
        assertEquals("Happy>Energetic", to("I'm in a good mood"))
        assertNull(to("play some Muse"))
        assertNull(to("intense metal"))   // "intense" isn't "tense"
        assertNull(to("slowcore"))        // "slow" isn't "low"
    }

    @Test fun aJourneyMovesFromOneMoodToTheOther() {
        val calm = listOf(3, 1, 2); val loud = listOf(9, 7, 8)
        assertEquals(listOf(1, 2, 3, 7, 8, 9), MoodSetRules.journey(calm, loud, { it }))
        assertEquals(listOf(9, 8, 7, 3, 2, 1), MoodSetRules.journey(loud, calm, { it }))
        // a song in both moods comes once
        assertEquals(listOf(1, 2, 3, 7, 9), MoodSetRules.journey(calm, listOf(3, 9, 7), { it }))
    }

    @Test fun opposites() {
        assertEquals("Happy", MoodSetRules.opposite("Sad")); assertEquals("Calm", MoodSetRules.opposite("Party"))
        assertEquals("Dreamy", MoodSetRules.opposite("Focus"))
    }

    @Test fun nightDriveAndTempo() {
        val cruise = SoundFeatures(bpm = 104.0, beat = 0.5)
        assertTrue(MoodSetRules.nightDrive(cruise, 5, listOf("Dreamy")))
        assertFalse(MoodSetRules.nightDrive(cruise, 9, listOf("Dreamy")))
        assertFalse(MoodSetRules.nightDrive(SoundFeatures(bpm = 150.0, beat = 0.5), 5, listOf("Dreamy")))
        assertFalse(MoodSetRules.nightDrive(cruise, 5, listOf("Happy")))
        assertTrue(MoodSetRules.tempoMatch(120.0, 123.0)); assertTrue(MoodSetRules.tempoMatch(120.0, 60.5))
        assertFalse(MoodSetRules.tempoMatch(120.0, 130.0)); assertFalse(MoodSetRules.tempoMatch(0.0, 120.0))
    }

    @Test fun theTimeOfDay() {
        assertEquals("Calm", MoodSetRules.timeMoods(8, 7)[0])        // Sunday morning
        assertEquals("Happy", MoodSetRules.timeMoods(8, 2)[0])       // a weekday morning
        assertEquals("Energetic", MoodSetRules.timeMoods(20, 5)[0])  // Friday night
        assertEquals("Calm", MoodSetRules.timeMoods(23, 3)[0])
        assertTrue(MoodSetRules.windDown(23)); assertFalse(MoodSetRules.windDown(20))
    }

    @Test fun smoothBetweenSets() {
        assertFalse(MoodSetRules.fitsAfter(9, "Calm")); assertTrue(MoodSetRules.fitsAfter(6, "Calm"))
        assertFalse(MoodSetRules.fitsAfter(2, "Energetic")); assertTrue(MoodSetRules.fitsAfter(null, "Calm"))
    }

    @Test fun readingTheRoom() {
        assertEquals("lift", MoodSetRules.readRoom(listOf(5 to false, 3 to true, 2 to true)))
        assertEquals("ease", MoodSetRules.readRoom(listOf(8 to true, 9 to true)))
        assertNull(MoodSetRules.readRoom(listOf(3 to true, 3 to false)))
        assertNull(MoodSetRules.readRoom(listOf(3 to true, 8 to true)))
        assertEquals("Sad" to 3, MoodSetRules.runAny(listOf(listOf("Happy"), listOf("Sad"), listOf("Sad"), listOf("Sad"))))
        assertNull(MoodSetRules.runAny(listOf(listOf("Sad"), listOf("Sad"))))
        // (8.4.12) a mood that isn't the songs' main one counts too: three songs in a row that are all Focus
        assertEquals("Focus" to 3, MoodSetRules.runAny(listOf(listOf("Energetic", "Focus"), listOf("Happy", "Focus"), listOf("Focus", "Energetic"))))
    }

    @Test fun anAnswerSaidBack() {
        assertEquals("yes", MoodSetRules.answer("Yeah, sure"))
        assertEquals("no", MoodSetRules.answer("no thanks"))
        assertEquals("no", MoodSetRules.answer("Keep going."))
        assertEquals("ask", MoodSetRules.answer("play some Muse"))
        assertEquals("ask", MoodSetRules.answer("nobody"))   // "no" alone, not "nobody"
    }
}

/** (8.4) The mood calendar. */
class MoodCalendarTest {
    @Test fun eachMonthsTopMoodAndTheMoodiestMonth() {
        val byMonth = mapOf(
            0 to mapOf("Happy" to 20, "Calm" to 5),
            11 to mapOf("Happy" to 8, "Calm" to 22),
            5 to mapOf("Sad" to 3),   // too few to count
        )
        assertEquals(listOf(0 to "Happy", 11 to "Calm"), MoodTally.monthMoods(byMonth))
        val (m, mood, pct) = MoodTally.moodiestMonth(byMonth)!!
        assertEquals(0, m); assertEquals("Happy", mood); assertEquals(80, pct)   // 80% Happy stands out a little more than 73% Calm
        assertNull(MoodTally.moodiestMonth(mapOf(0 to mapOf("Happy" to 30))))   // one month: nothing stands out
    }
}

/** (8.4.12, the owner's: every mood of a song counts) a mood's percent is of the plays, each once. */
class MoodTallyPlaysTest {
    @Test fun percentIsOfPlays() {
        val plays = listOf(MoodPlay(1, "Energetic", "a"), MoodPlay(1, "Focus", "a"), MoodPlay(2, "Calm", "b"))
        org.junit.Assert.assertEquals(2, MoodTally.plays(plays, 0, 10))
        org.junit.Assert.assertEquals(50, MoodTally.percent(MoodTally.counts(plays, 0, 10), "Focus", MoodTally.plays(plays, 0, 10)))
    }
}
