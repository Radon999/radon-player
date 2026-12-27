package org.omarchy.music

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.0.4, the owner's: two songs called "Clouds" by Imagine Dragons, files that aren't on any service) Starring one
 *  leaves the other alone, on both devices after a sync too; and one is never taken for the other. Made-up songs. */
class TwoSongsOfOneNameTest {
    private val old = Track("a", source = "file", title = "Clouds", artist = "Made Up Band", album = "First Songs EP", duration = 251.0, file = "/m/a.flac")
    private val session = Track("b", source = "file", title = "Clouds", artist = "Made Up Band", album = "Later Sessions", duration = 198.0, file = "/m/b.flac")

    private fun <T> withFavorites(block: (java.io.File) -> T): T {
        val f = java.io.File.createTempFile("favorites", ".json"); f.delete()
        try { return block(f) } finally { f.delete() }
    }

    @Test fun starringOneLeavesTheOther() = withFavorites { f ->
        val favs = Favorites(f)
        favs.set(listOf(old), true)
        assertTrue(favs.has(old)); assertFalse("the other isn't starred", favs.has(session))
        favs.set(listOf(session), true)
        assertEquals(setOf("a", "b"), favs.tracks().map { it.id }.toSet())
        // read back as it was, and one taken off leaves the other: whichever was starred first
        for (gone in listOf(old, session)) {
            val again = Favorites(f)
            assertTrue(again.has(old) && again.has(session))
            again.set(listOf(gone), false)
            assertFalse(again.has(gone)); assertTrue(again.has(if (gone == old) session else old))
            again.set(listOf(gone), true)
            assertEquals(2, again.size)
        }
    }

    @Test fun oneSongFromAnyServiceIsStillOneFavorite() = withFavorites { f ->
        val favs = Favorites(f)
        favs.set(listOf(old), true)
        assertTrue("no album or length said", favs.has(Track("yt", title = "Clouds", artist = "Made Up Band")))
        assertTrue("the same recording on its single", favs.has(old.copy(id = "td", album = "Clouds - Single", duration = 253.0)))
        assertTrue("the deluxe edition", favs.has(old.copy(id = "td2", album = "First Songs EP (Deluxe)", duration = 262.0)))
        favs.set(listOf(old.copy(id = "td", album = "Clouds - Single", duration = 253.0)), true)
        assertEquals(1, favs.size)
    }

    private fun fav(t: Track, added: Int) = """{"track":{"id":"${t.id}","title":"${t.title}","artist":"${t.artist}","album":"${t.album}","duration":${t.duration}},"added":$added}"""
    private fun favorites(vararg p: Pair<String, String>): Map<String, JsonElement> =
        mapOf("favorites.json" to JSON.parseToJsonElement("{" + p.joinToString(",") { "\"${it.first}\":${it.second}" } + "}"))
    private fun ids(m: Map<String, JsonElement>) = (m["favorites.json"] as JsonObject).values.map { it["track"]["id"].str }.toSet()
    private val key = "clouds|made up band"

    @Test fun eachStarredOnAnotherDeviceAreBothStarredOnBoth() {
        val phone = favorites(key to fav(old, 20)); val pc = favorites(key to fav(session, 10))
        val onPhone = SyncMerge.mergeAll(null, phone, pc, true); val onPc = SyncMerge.mergeAll(null, pc, phone, false)
        assertEquals(setOf("a", "b"), ids(onPhone)); assertEquals(setOf("a", "b"), ids(onPc))
        assertEquals("under the same keys on both", (onPhone["favorites.json"] as JsonObject).keys, (onPc["favorites.json"] as JsonObject).keys)
        // the star taken off one of them on the phone goes on the PC too, and the other stays
        val less = favorites(*(onPhone["favorites.json"] as JsonObject).filter { it.value["track"]["id"].str != "b" }.map { it.key to it.value.toString() }.toTypedArray())
        assertEquals(setOf("a"), ids(SyncMerge.mergeAll(onPhone, less, onPc, true)))
        assertEquals(setOf("a"), ids(SyncMerge.mergeAll(onPhone, onPc, less, false)))
    }

    @Test fun aFavoriteEveryoneHasIsNotTouched() {
        val a = favorites(key to fav(old, 5)); val b = favorites(key to fav(old.copy(id = "other", album = "", duration = 0.0), 5))
        assertEquals(setOf(key), (SyncMerge.mergeAll(a, a, b, true)["favorites.json"] as JsonObject).keys)
    }

    @Test fun aPlaylistKeepsBothAfterASync() {
        fun lists(vararg t: Track): Map<String, JsonElement> = mapOf("playlists.json" to JSON.parseToJsonElement("""[{"id":"p","name":"Mix","updated":1,"tracks":[""" +
            t.joinToString(",") { """{"id":"${it.id}","title":"${it.title}","artist":"${it.artist}","album":"${it.album}","duration":${it.duration}}""" } + "]}]"))
        fun tracks(m: Map<String, JsonElement>) = (((m["playlists.json"] as JsonArray)[0])["tracks"] as JsonArray).map { it["id"].str }
        // one put in on each device
        assertEquals(setOf("a", "b"), tracks(SyncMerge.mergeAll(lists(), lists(old), lists(session), true)).toSet())
        // the first one taken out on one device: that one goes, not the other
        val both = lists(old, session)
        assertEquals(listOf("b"), tracks(SyncMerge.mergeAll(both, lists(session), both, true)))
        // the same song named by another service is one
        assertEquals(1, tracks(SyncMerge.mergeAll(lists(), lists(old), lists(old.copy(id = "td", album = "", duration = 0.0)), true)).size)
    }

    @Test fun aDeletedFilesPlaceIsNeverTakenByTheOther() {
        assertNull(MusicFolderRules.copyFinder(listOf(session))(old))
        assertEquals("another copy of the very song is", "a2", MusicFolderRules.copyFinder(listOf(session, old.copy(id = "a2", file = "/m/a2.mp3")))(old)?.id)
        assertEquals("a file retagged with another album too: the same length", "a3",
            MusicFolderRules.copyFinder(listOf(session, old.copy(id = "a3", album = "Best Of", file = "/m/a3.mp3")))(old)?.id)
    }
}
