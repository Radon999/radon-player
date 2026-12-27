package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Backed-up moods matched to the songs on this device by title and artist, length and album. */
class MoodBackupTest {
    private val saved = listOf(
        MoodBackupSong("Song A", "Artist One", "Album X", 200.0, listOf("Chill", "Dreamy"), 0.7, full = true),
        MoodBackupSong("Song A", "Artist One", "Live At Y", 260.0, listOf("Energetic"), 0.6),
        MoodBackupSong("Song B (feat. Z)", "Artist Two, Z", "", 0.0, listOf("Sad"), 0.5),
        MoodBackupSong("Intro", "Artist One", "Album X", 60.0, listOf("Calm"), 0.5),
        MoodBackupSong("Intro", "Artist One", "Album Q", 61.0, listOf("Dark"), 0.5),
        MoodBackupSong("Old Song", "Band", "", 180.0, listOf("Happy"), 0.5),
        MoodBackupSong("Nothing", "Band", "", 100.0, emptyList()),
    )

    private val got = MoodBackup.match(saved, listOf(
        MoodSongHere("case", "song a", "ARTIST ONE", "Album X (Deluxe Edition)", 201.5),
        MoodSongHere("live", "Song A", "Artist One", "", 259.0),
        MoodSongHere("feat", "Song B", "Artist Two & Z", "", 190.0),
        MoodSongHere("album", "Intro", "Artist One", "Album Q", 60.5),
        MoodSongHere("longer", "Song A", "Artist One", "", 300.0),
        MoodSongHere("remaster", "Old Song (2011 Remaster)", "Band", "", 181.0),
        MoodSongHere("other", "Song C", "Artist One", "", 200.0),
        MoodSongHere("empty", "Nothing", "Band", "", 100.0),
    ))

    @Test fun sameSongTidiedNames() {
        assertEquals("Chill", got["case"]!!.moods[0])   // case, edition of the album, a second and a half apart
        assertEquals(true, got["case"]!!.full)
        assertEquals("Sad", got["feat"]!!.moods[0])     // "feat." and the other artists don't matter; no length there
    }

    @Test fun lengthPicksTheRecording() {
        assertEquals("Energetic", got["live"]!!.moods[0])
        assertFalse("longer" in got)                     // a minute and a half longer than both: another recording
    }

    @Test fun albumBreaksTies() = assertEquals("Dark", got["album"]!!.moods[0])

    @Test fun bareTitleOnlyWithTheSameLength() {
        assertEquals("Happy", got["remaster"]!!.moods[0])
        assertFalse("other" in got)
        assertFalse("empty" in got)                      // nothing to give
        assertFalse("x" in MoodBackup.match(saved, listOf(MoodSongHere("x", "Old Song (Live)", "Band", "", 250.0))))
    }

    /** (8.4.56) A sync from the main device: a song it has no moods for is matched too (so it has none here either),
     *  and one with moods goes first when two copies are otherwise alike. */
    @Test fun syncMatchesSongsWithNoMoods() {
        val sync = MoodBackup.match(saved, listOf(MoodSongHere("empty", "Nothing", "Band", "", 100.0)), withEmpty = true)
        assertEquals(emptyList<String>(), sync["empty"]!!.moods)
        val two = listOf(MoodBackupSong("Twin", "Band", "", 150.0, emptyList()), MoodBackupSong("Twin", "Band", "", 150.0, listOf("Calm")))
        assertEquals("Calm", MoodBackup.match(two, listOf(MoodSongHere("t", "Twin", "Band", "", 150.0)), withEmpty = true)["t"]!!.moods[0])
    }

    /** (9.0.2) A song that's there twice, with other moods for each copy: each copy here gets its own, not both the same. */
    @Test fun twoCopiesEachGetTheirOwn() {
        val sent = listOf(MoodBackupSong("Twin", "Band", "Album", 315.0, listOf("Energetic")), MoodBackupSong("Twin", "Band", "Album", 315.0, listOf("Calm")))
        val here = listOf(MoodSongHere("1", "Twin", "Band", "Album", 315.0), MoodSongHere("2", "Twin", "Band", "Album", 315.0))
        val m = MoodBackup.match(sent, here, withEmpty = true)
        assertEquals(setOf("Energetic", "Calm"), setOf(m["1"]!!.moods[0], m["2"]!!.moods[0]))
        // a third copy, only here: one of theirs
        assertEquals(3, MoodBackup.match(sent, here + MoodSongHere("3", "Twin", "Band", "Album", 315.0), withEmpty = true).size)
        // told apart by how the title is written
        val two = listOf(MoodBackupSong("Twin (Clean)", "Band", "Album", 200.0, listOf("Happy")), MoodBackupSong("Twin", "Band", "Album", 200.0, listOf("Sad")))
        val t = MoodBackup.match(two, listOf(MoodSongHere("x", "Twin", "Band", "Album", 200.0), MoodSongHere("c", "Twin (Clean)", "Band", "Album", 200.0)), withEmpty = true)
        assertEquals("Sad", t["x"]!!.moods[0]); assertEquals("Happy", t["c"]!!.moods[0])
    }

    /** (9.0.2) A sync: the one left on each side of a title and artist is the same song, though its length is apart. */
    @Test fun syncMatchesTheOneLeftOver() {
        val sent = listOf(MoodBackupSong("Far", "Band", "", 200.0, listOf("Happy")))
        val here = listOf(MoodSongHere("f", "Far", "Band", "", 230.0))
        assertEquals("Happy", MoodBackup.match(sent, here, withEmpty = true)["f"]!!.moods[0])
        assertFalse("f" in MoodBackup.match(sent, here))                       // a backup: another recording
        assertFalse("f" in MoodBackup.match(sent, here + MoodSongHere("g", "Far", "Band", "", 260.0), withEmpty = true))   // two here: which?
    }

    /** (9.0.2) A sync: one left on each side whose artist, or title, the two devices read otherwise. */
    @Test fun syncMatchesWhatIsReadOtherwise() {
        val sent = listOf(MoodBackupSong("Harbor Lights", "Paper Kites", "Docks", 201.0, listOf("Sad")), MoodBackupSong("Tuesday", "Ninth Floor", "Stairs", 180.0, listOf("Calm")),
            MoodBackupSong("Friday", "Ninth Floor", "Stairs", 240.0, listOf("Happy")))
        val here = listOf(MoodSongHere("a", "Harbor Lights", "Unknown artist", "Docks", 201.4), MoodSongHere("t", "Track 04", "Ninth Floor", "Stairs", 180.2),
            MoodSongHere("n", "Something Else", "Nobody", "Nowhere", 90.0))
        val m = MoodBackup.match(sent, here, withEmpty = true)
        assertEquals("Sad", m["a"]!!.moods[0]); assertEquals("Calm", m["t"]!!.moods[0])
        assertFalse("n" in m)                                                  // only here: its own moods
        assertEquals(0, MoodBackup.match(sent, here).size)                     // a backup: only surely the same song
    }
}
