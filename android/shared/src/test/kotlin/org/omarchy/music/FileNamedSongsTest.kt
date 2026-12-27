package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** (9.0.5) A song file with no title tag: named by its file, a different way on each device; and a list's songs kept
 *  up with their tags. */
class FileNamedSongsTest {
    private fun t(id: String, title: String, artist: String = "Jon Bellion", album: String = "", secs: Double = 0.0) =
        Track(id, "file", title, artist, album = album, duration = secs, file = "/named-test/$id.mp3")

    @Test fun aFileNamedTitleThenArtistIsCalledByItsTitle() {
        assertEquals("Meet You On Our Cloud", FileNameRules.title("Meet You On Our Cloud - Jon Bellion", "Jon Bellion", "Jon Bellion"))
        assertEquals("a track number first", "Big Idea", FileNameRules.title("03 Big Idea - AJR", "AJR", "AJR"))
        assertEquals("and its album last", "Big Idea", FileNameRules.title("Big Idea - AJR - Living Room", "AJR - Living Room", "AJR"))
        assertEquals("artist first: right already", "Graveyard [DEMO]", FileNameRules.title("Jon Bellion - Graveyard [DEMO]", "Graveyard [DEMO]", "Jon Bellion"))
        assertEquals("named as its artist is", "Iron Maiden", FileNameRules.title("Iron Maiden - Iron Maiden", "Iron Maiden", "Iron Maiden"))
        assertEquals("tagged: its tag", "Real Name", FileNameRules.title("Meet You - Jon Bellion", "Real Name", "Jon Bellion"))
        assertEquals("no artist known", "B", FileNameRules.title("A - B", "B", "Unknown artist"))
    }

    @Test fun aTitleWithItsArtistOnItIsTheSongItself() {
        assertEquals("Graveyard [DEMO]", FileNameRules.withoutArtist("Jon Bellion - Graveyard [DEMO]", "Jon Bellion"))
        assertEquals("Meet You", FileNameRules.withoutArtist("Meet You - Jon Bellion", "Jon Bellion"))
        assertNull(FileNameRules.withoutArtist("Pain - Live", "Jon Bellion"))
        assertNull(FileNameRules.withoutArtist("Graveyard", "Jon Bellion"))
    }

    @Test fun eachDevicesNameForOneFileFindsTheOthers() {
        val phone = listOf(t("p1", "Jon Bellion - Graveyard [Demo]", album = "unreleased", secs = 191.4),
            t("p2", "Meet You On Our Cloud - Jon Bellion", album = "unreleased", secs = 200.7), t("p3", "Human", secs = 200.5))
        val find = MusicFolderRules.copyFinder(phone)
        assertEquals("p1", find(t("c1", "Graveyard [DEMO]", secs = 191.0))?.id)
        assertEquals("the artist's name for a title: the file as long", "p2", find(t("c2", "Jon Bellion", secs = 200.0))?.id)
        assertNull("no length: can't tell", find(t("c3", "Jon Bellion")))
        assertNull("nothing of theirs that long", find(t("c4", "Jon Bellion", secs = 100.0)))
        val pc = MusicFolderRules.copyFinder(listOf(t("c1", "Graveyard [DEMO]", secs = 191.0)))
        assertEquals("and back on the PC", "c1", pc(phone[0])?.id)
        assertNull("another artist's isn't it", find(t("c5", "Graveyard [DEMO]", artist = "Halsey", secs = 191.0)))
    }

    @Test fun aSongTaggedAnewIsKnownByItsNewTagsInAList() {
        val was = t("h", "Hide (feat. Seezyn)", "Juice WRLD", "Old Album"); val same = t("s", "Same", "A", "B")
        val now = mapOf("h" to t("h", "Hide", "Juice WRLD, Seezyn", "Spider-Verse"), "s" to same)
        val got = MusicFolderRules.retagged(listOf(was, same, t("gone", "Gone"))) { now[it] }
        assertEquals(setOf("h"), got.keys)
        assertEquals("Spider-Verse", got["h"]?.album)
    }

    @Test fun aFeatCreditMakesNoDifferenceToASongsPlays() {
        assertEquals(statsKey("Hide", "Juice WRLD, Seezyn"), statsKey("Hide (feat. Seezyn)", "Juice WRLD"))
        val split = mapOf(statsKey("Hide", "Juice WRLD") to listOf(listOf("spider verse"), listOf("other")))
        fun key(title: String, artist: String) = PlaysApart.key(statsKey(title, artist), title, artist, "Spider Verse", split)
        assertEquals(key("Hide", "Juice WRLD, Seezyn"), key("Hide (feat. Seezyn)", "Juice WRLD"))
    }
}
