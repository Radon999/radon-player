package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The songs your other device has that this one hasn't, found by comparing the two libraries. */
class LibraryMatchRulesTest {
    private fun t(title: String, artist: String = "HOAX") = title to artist
    private fun missing(theirs: List<Pair<String, String>>, mine: List<Pair<String, String>>, leftOut: Set<String> = emptySet()) =
        LibraryMatchRules.missing(theirs, mine, leftOut, { it.first }, { it.second }).map { it.first }

    private data class S(val t: String, val a: String, val secs: Double)
    private fun missingTimed(theirs: List<S>, mine: List<S>) = LibraryMatchRules.missing(theirs, mine, emptySet(), { it.t }, { it.a }, { it.secs }).map { it.t }
    @Test fun theSameRecordingUnderANameWithNotesOnIt() {
        val plain = S("Take My Heart Away", "Jon Bellion", 201.4)
        for (other in listOf("Take My Heart Away (Demo) [Lyrics]", "Take My Heart Away demo lyrics", "Take My Heart Away - Demo (Lyrics)", "take_my_heart_away [DEMO]")) {
            assertTrue(other, missingTimed(listOf(plain), listOf(S(other, "Jon Bellion", 200.9))).isEmpty())
            assertTrue("the other way round: $other", missingTimed(listOf(S(other, "Jon Bellion", 200.9)), listOf(plain)).isEmpty())
            assertTrue("with no artist on one of them", missingTimed(listOf(plain), listOf(S(other, "", 201.0))).isEmpty())
        }
        // a demo of another length is another recording, and so is one whose length isn't known, or by someone else
        assertEquals(listOf("Take My Heart Away"), missingTimed(listOf(plain), listOf(S("Take My Heart Away (Demo)", "Jon Bellion", 188.0))))
        assertEquals(listOf("Take My Heart Away"), missingTimed(listOf(plain), listOf(S("Take My Heart Away (Demo)", "Jon Bellion", 0.0))))
        assertEquals(listOf("Take My Heart Away"), missingTimed(listOf(plain), listOf(S("Take My Heart Away (Demo)", "Someone Else", 201.4))))
        // …and a song of another name that happens to run as long
        assertEquals(listOf("Take My Heart Away"), missingTimed(listOf(plain), listOf(S("Take My Breath Away", "Jon Bellion", 201.4))))
    }
    @Test fun whatTheOtherHasAndThisOneHasnt() {
        val pc = listOf(t("drew"), t("soju"), t("Moon Moon Baby"), t("TV"))
        val phone = listOf(t("Drew"), t("TV"))
        assertEquals(listOf("soju", "Moon Moon Baby"), missing(pc, phone))
        assertTrue("the other way round: the phone has nothing the PC lacks", missing(phone, pc).isEmpty())
    }

    @Test fun theSameSongHoweverEachDeviceTagsIt() {
        val phone = listOf(t("Just Don't Give a F**k", "Eminem"), t("Bad Bitch (feat. Someone)", "X"), t("TV (Single Version)"), t("Drew", "HOAX, Someone"))
        val pc = listOf(t("Just Don't Give A Fuck", "Eminem"), t("Bad B*tch", "X"), t("TV"), t("drew", "Hoax"))
        assertTrue(missing(pc, phone).isEmpty())
        assertTrue(missing(phone, pc).isEmpty())
    }

    @Test fun aSoundtrackNoteInTheNameIsStillTheSameSong() {
        // the PC's copy has the film in its title, the phone's not (or the other way round)
        val pc = listOf(t("Lose Yourself (From \"8 Mile\")", "Eminem"), t("Song - From the Motion Picture \"Film\"", "X"))
        val phone = listOf(t("Lose Yourself", "Eminem"), t("Song", "X"))
        assertTrue(missing(pc, phone).isEmpty())
        assertTrue(missing(phone, pc).isEmpty())
        // another song of the same film is still missing
        assertEquals(listOf("Rabbit Run (From \"8 Mile\")"), missing(listOf(t("Rabbit Run (From \"8 Mile\")", "Eminem")), phone))
    }

    @Test fun aFileWithNoTagsIsTheSameSongHoweverEachDeviceNamesIt() {
        // the phone reads the whole file name as the title; the PC takes the artist out of it, or out of the folder
        val phone = listOf(t("Jon Bellion - Graveyard [DEMO]", "Jon Bellion"), t("Die To Live", ""), t("High_Tide", "Unknown artist"), t("Brainwash - Cal Scruby", ""), t("lonely_road_(v2)", "Juice WRLD"))
        val pc = listOf(t("Graveyard [DEMO]", "Jon Bellion"), t("Die To Live", "Juice WRLD"), t("High Tide", "Juice WRLD"), t("Brainwash", "Cal Scruby"), t("Lonely Road (v2)", "Juice WRLD"))
        assertEquals(emptyList<String>(), missing(pc, phone))
        assertEquals(emptyList<String>(), missing(phone, pc))
    }

    @Test fun aFileNamedWithItsTrackNumberAndADollarForAnS() {
        val phone = listOf(t("11 Ruby", "Unknown artist"), t("13 unconditional", "HOAX"), t("1000 Blunts", "Suicideboys"), t("24 Hours", "Juice WRLD"))
        val pc = listOf(t("Ruby", "twenty one pilots"), t("unconditional", "HOAX"), t("1000 Blunts", "\$uicideboy\$"), t("24 Hours", "Juice WRLD"))
        assertEquals(emptyList<String>(), missing(pc, phone))
        assertEquals(emptyList<String>(), missing(phone, pc))
        assertEquals("a number that is part of a long number stays", "1000 Blunts", withoutTrackNumber("1000 Blunts"))
        assertEquals("Ruby", withoutTrackNumber("11 Ruby")); assertEquals("Intro", withoutTrackNumber("03 - Intro")); assertEquals("1999", withoutTrackNumber("1999"))
    }

    @Test fun aSongTheOtherReallyHasIsStillFound() {
        val phone = listOf(t("Everybody's Changing", "Keane"), t("Die To Live", ""))
        val pc = listOf(t("Everybody Talks", "Neon Trees"), t("Die To Live", "Juice WRLD"), t("Changing", "Someone Else"))
        assertEquals(listOf("Everybody's Changing"), missing(phone, pc))
        assertEquals("another artist's song of the same name is not yours", listOf("Drew"), missing(listOf(t("Drew", "Somebody")), listOf(t("Drew", "HOAX"))))
    }

    @Test fun aLiveVersionIsAnotherSong() {
        assertEquals(listOf("Drew (Live)"), missing(listOf(t("Drew"), t("Drew (Live)")), listOf(t("Drew"))))
    }

    @Test fun eachOnceAndNotTheOnesYouLeftOut() {
        val pc = listOf(t("soju"), t("Soju"), t("Clouds"), t(""), t("Sway"))
        assertEquals(listOf("soju", "Clouds", "Sway"), missing(pc, emptyList()))
        assertEquals("left out: not offered again", listOf("soju", "Sway"), missing(pc, emptyList(), setOf(LibraryMatchRules.key("clouds", "hoax"))))
    }

    @Test fun whatItSays() {
        assertEquals("Nothing missing: this device has every song the PC has", LibraryMatchRules.heading(0, "the PC"))
        assertEquals("42 songs on the PC that this device doesn't have", LibraryMatchRules.heading(42, "the PC"))
        assertEquals("1 song on the PC that this device doesn't have", LibraryMatchRules.heading(1, "the PC"))
        assertEquals("", LibraryMatchRules.afterSync(0, "the PC"))
        assertEquals("42 songs on the PC aren't on this device: Settings › Remote & sync › Other device's songs", LibraryMatchRules.afterSync(42, "the PC"))
        assertEquals("1 song on the PC isn't on this device: Settings › Remote & sync › Other device's songs", LibraryMatchRules.afterSync(1, "the PC"))
    }

    @Test fun theCountsDifferWhenASongIsThereTwice() {
        val here = listOf("Ruby" to "Twenty One Pilots", "Ruby" to "Twenty One Pilots", "Heavydirtysoul" to "Twenty One Pilots")
        val there = listOf("Ruby" to "Twenty One Pilots", "Heavydirtysoul" to "Twenty One Pilots")
        val t = LibraryMatchRules.tally(there, here, { it.first }, { it.second })
        assertEquals(LibraryMatchRules.Tally(3, 2, 2, 2, 2, listOf("Ruby · Twenty One Pilots (2 copies)"), emptyList()), t)
        val text = LibraryMatchRules.tallyText(t, "phone", "The PC", 3, 0)
        assertTrue(text.contains("1 is a second copy")); assertTrue(text.contains("no song is there twice")); assertTrue(text.contains("2 different songs are on both"))
        assertTrue(text.contains("•  Ruby · Twenty One Pilots (2 copies)"))
        assertEquals("This phone lists 3 songs and The PC 2. Second copies of a song (the same song in another album, single or file): 1 here, 0 on The PC. Songs here twice… plays them.",
            LibraryMatchRules.tallyShort(t, "phone", "The PC"))
    }
}
