package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.0.5, the owner's) Plays that count at once, songs that stay in a playlist, the songs a playlist lacks, and deleting
 *  from the other device. */
class PlaylistsAndPlays905Test {
    private fun t(id: String, title: String, album: String = "", secs: Double = 0.0, artist: String = "Imagine Dragons") = Track(id, "ytm", title, artist, album, secs)

    @Test fun aPlayWaitsOnlyUntilLastFmHasIt() {
        val now = 1_000_000_000L
        fun live(at: Long) = LivePlayRules.Live(at, "Clouds", "Imagine Dragons", "Evolve Sessions")
        val all = listOf(live(now - 600), live(now - 300), live(now - 300), live(now - 20 * 86_400))
        assertEquals(listOf(now - 600, now - 300), LivePlayRules.waiting(all, emptySet(), now).map { it.t })
        assertEquals("Last.fm lists the first now: not counted twice", listOf(now - 300), LivePlayRules.waiting(all, setOf(now - 600), now).map { it.t })
    }

    @Test fun aSongWithNoAlbumIsTheOneAsLongAsItIs() {
        fun c(album: String, secs: Double) = StreamLibraryRules.Copy(album, secs)
        val two = listOf(c("Evolve Sessions", 201.0), c("Speak to Me", 252.0))
        assertEquals(1, StreamLibraryRules.which(c("", 251.0), two))
        assertEquals(0, StreamLibraryRules.which(c("", 0.0), two))
        assertEquals("its album first, whatever its length", 0, StreamLibraryRules.which(c("Evolve Sessions", 252.0), two))
        assertEquals("surely neither", -1, StreamLibraryRules.which(c("Night Visions", 100.0), two))
    }

    @Test fun twoPlaylistsJoinedKeepBothSongsOfOneName() {
        fun list(id: String, at: Int, songs: String) = """{"id":"$id","name":"Gym","synced":true,"created":$at,"updated":$at,"tracks":[$songs]}"""
        fun song(id: String, album: String, secs: Int) = """{"id":"$id","title":"Clouds","artist":"Imagine Dragons","album":"$album","duration":$secs}"""
        val a = list("a", 1, song("1", "Evolve Sessions", 201)); val b = list("b", 2, song("2", "Speak to Me", 252) + "," + song("3", "Evolve Sessions", 201))
        val out = SyncPlaylists.oneOfEach(listOf(a, b).map { JSON.parseToJsonElement(it) as kotlinx.serialization.json.JsonObject })
        assertEquals(1, out.size)
        assertEquals(listOf("1", "2"), (out[0]["tracks"] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonObject)["id"].str })
    }

    @Test fun theSongsAPlaylistLacks() {
        val evolve = t("1", "Clouds", "Evolve Sessions", 201.0); val demo = t("2", "Clouds", "Speak to Me", 252.0)
        val hide = t("3", "Hide", "x", 180.0, "Jon Bellion"); val hideAgain = t("4", "Hide", "x (Deluxe)", 180.0, "Jon Bellion")
        val list = listOf(evolve.copy(id = "9", source = "tidal"), hideAgain)
        assertEquals("only the demo: the rest are in it, from another service or edition", listOf("2"), FavShownRules.outside(listOf(evolve, demo, hide), list).map { it.id })
        assertEquals("each once", listOf("3"), FavShownRules.outside(listOf(hide, hideAgain), emptyList()).map { it.id })
        val same = listOf("a")
        assertSame("shown as given", same, FavShownRules.only(same, FavShownRules.OUTSIDE) { _, _ -> false })
        assertTrue(FavShownRules.OUTSIDE !in FavShownRules.MODES)
        assertTrue("not in this playlist" in FavShownRules.name(FavShownRules.OUTSIDE) && FavShownRules.none(FavShownRules.OUTSIDE).isNotEmpty())
    }

    @Test fun onlyTheSongThatWasMeantIsDeletedThere() {
        val a = SongDeleteRules.Ask("/music/on tour.mp3", "On Tour", "Someone")
        val mine = Track("f", "file", "On Tour", "Someone", file = a.ref)
        assertNull(SongDeleteRules.refused(a, mine))
        assertNotNull("not this device's music", SongDeleteRules.refused(a, null))
        assertNotNull("another song now", SongDeleteRules.refused(a, mine.copy(title = "Hide")))
        assertNotNull(SongDeleteRules.refused(a.copy(ref = "/music/../secret.mp3"), mine))
        val both = SongDeleteRules.add(listOf(a), listOf(a.copy(everywhere = true), a.copy(ref = "/b.mp3")))
        assertEquals(listOf(true, false), both.map { it.everywhere })
    }

    @Test fun whatItSays() {
        assertEquals("Deleted 2 songs from your phone. 1 couldn't be deleted: it isn't in the music there any more",
            SongDeleteRules.summary(2, 0, 1, "it isn't in the music there any more", "your phone"))
        assertEquals("Song deleted" to "“Clouds” is deleted from this phone.", DeleteLaterRules.goneNote(listOf("Clouds"), "phone"))
        assertEquals("2 songs deleted" to "“A”, “B” are deleted from this PC.", DeleteLaterRules.goneNote(listOf("A", "B"), "PC"))
        val why = MoodMatchRules.whyApart(listOf(MoodMatchRules.Apart("Hide · Jon Bellion", listOf("Sad"), null), MoodMatchRules.Apart("X · Y", listOf("Calm"), listOf())), "PC")
        assertTrue(why, "Hide · Jon Bellion: here Sad; on the PC not in the music there" in why && "X · Y: here Calm; on the PC none" in why)
    }
}
