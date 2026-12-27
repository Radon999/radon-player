package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.3, the owner's) The phone's moods against the PC's: every song that isn't the same, by name. */
class MoodCheckRulesTest {
    private fun s(title: String, vararg moods: String, album: String = "An Album", secs: Double = 200.0) =
        MoodBackupSong(title, "Check Band", album, secs, moods.toList())
    private val same = listOf(s("Alpha", "Happy", "Energetic"), s("Beta"), s("Gamma", "Calm"))

    @Test fun theSameOnBothIsSaid() {
        val f = MoodCheckRules.compare(same, same.reversed(), "pc")
        assertEquals(0, f.rows.size); assertEquals(3, f.songs)
        assertEquals("Every song has the same moods on the phone and the PC (3 songs checked).", MoodCheckRules.text(f))
        // the order a song's moods are in isn't a difference
        assertEquals(0, MoodCheckRules.compare(listOf(s("Alpha", "Energetic", "Happy")), same.take(1), "pc").rows.size)
    }

    @Test fun oneMoodMoreOnThePcIsNamedAndGivenToThePhone() {
        val phone = same + s("Delta", "Energetic"); val pc = listOf(s("Delta", "Energetic", "Groovy")) + same
        val f = MoodCheckRules.compare(phone, pc, "pc")
        assertEquals("1 song is not the same on the phone and the PC (4 checked):\n•  Delta · Check Band (An Album): Energetic on the phone, Energetic, Groovy on the PC", MoodCheckRules.text(f))
        assertEquals(1, f.fixable); assertEquals(3, f.rows[0].at); assertEquals(listOf("Energetic", "Groovy"), f.rows[0].give!!.moods)
        // the phone leads: the PC's is the one to change
        val g = MoodCheckRules.compare(phone, pc, "phone")
        assertEquals(0, g.rows[0].at); assertEquals(listOf("Energetic"), g.rows[0].give!!.moods)
        assertEquals(MoodCheckRules.text(f), MoodCheckRules.text(g))
    }

    @Test fun aSongWithNoMoodThereLosesItsHere() {
        val f = MoodCheckRules.compare(listOf(s("Beta", "Groovy")), listOf(s("Beta")), "pc")
        assertTrue(MoodCheckRules.text(f).endsWith("Groovy on the phone, no mood on the PC"))
        assertEquals(1, f.fixable); assertEquals(emptyList<String>(), f.rows[0].give!!.moods)
    }

    @Test fun songsOnOneDeviceOnlyAndThereTwiceAreNamedButNotFixed() {
        val f = MoodCheckRules.compare(same + s("Gamma", "Calm") + s("Phone Song", "Sad"), same + s("Pc Song", "Happy", album = "Other", secs = 90.0), "pc")
        val t = MoodCheckRules.text(f)
        assertTrue(t, "Phone Song · Check Band (An Album): only on the phone (Sad)" in t)
        assertTrue(t, "Pc Song · Check Band (Other): only on the PC (Happy)" in t)
        assertTrue(t, "Gamma · Check Band (An Album): there twice on the phone, so it counts twice (Calm)" in t)
        assertEquals(3, f.rows.size); assertEquals(0, f.fixable)
    }

    @Test fun itGoesAcrossAndComesBackWhole() {
        val f = MoodCheckRules.compare(listOf(s("Delta", "Sad")), listOf(s("Delta", "Happy")), "pc")
        assertEquals(f, JSON.decodeFromString(MoodCheckRules.Found.serializer(), JSON.encodeToString(MoodCheckRules.Found.serializer(), f)))
    }
}
