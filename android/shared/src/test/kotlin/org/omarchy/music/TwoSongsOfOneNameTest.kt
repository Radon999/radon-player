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

    private fun <T> withStats(block: (java.io.File) -> T): T {
        val dir = java.nio.file.Files.createTempDirectory("two-songs").toFile()
        try { return block(java.io.File(dir, "skips.json")) } finally { dir.deleteRecursively() }
    }

    @Test fun skippingOneNeverCountsForTheOther() = withStats { f ->
        val stats = SongStats(f)
        repeat(3) { stats.skipped(old) }; stats.heardOut(session); stats.skipped(session)
        // the same song from a service, without its album and length: counted with the first, which stays the song it was
        stats.skipped(Track("yt", title = "Clouds", artist = "Made Up Band"))
        for (s in listOf(stats, SongStats(f))) {
            assertEquals(4 to 0, s.get(old)); assertEquals(1 to 1, s.get(session))
            assertEquals(setOf(4 to 0, 1 to 1), s.rows().map { it.second to it.third }.toSet())
        }
        assertEquals("the same recording on its single", 4 to 0, stats.get(old.copy(id = "td", album = "Clouds - Single", duration = 253.0)))
    }

    @Test fun anImportsSkipsGoToTheSongOfTheirAlbum() = withStats { f ->
        val stats = SongStats(f)
        stats.skipped(old); stats.skipped(session)
        fun told(album: String, n: Int) = SkipEntry(n, 0, 1.0, Track("sp-$album", "lastfm", "Clouds", "Made Up Band", album = album), List(n) { it + 1L })
        stats.imported = { listOf(told("First Songs EP", 5), told("Later Sessions", 2)) }
        assertEquals(6 to 0, stats.get(old)); assertEquals(3 to 0, stats.get(session))
        assertEquals(setOf(6, 3), stats.rows().map { it.second }.toSet())
    }

    @Test fun anImportFromTwoServicesIsAddedUp() = withStats { f ->
        val stats = SongStats(f)
        stats.imported = { listOf(SkipEntry(2, 0, 1.0, old, listOf(1, 2)), SkipEntry(3, 1, 1.0, old.copy(id = "am"), listOf(3, 4, 5), listOf(6))) }
        assertEquals(5 to 1, stats.get(old)); assertEquals(1, stats.rows().size)
    }

    private fun skips(vararg p: Pair<String, String>): Map<String, JsonElement> =
        mapOf("skips.json" to JSON.parseToJsonElement("{" + p.joinToString(",") { "${JSON.encodeToString(kotlinx.serialization.serializer<String>(), it.first)}:${it.second}" } + "}"))
    private fun skip(t: Track, vararg at: Int) = """{"skips":${at.size},"full":0,"last_skip":${at.last()},"track":{"id":"${t.id}","title":"${t.title}","artist":"${t.artist}","album":"${t.album}","duration":${t.duration}},"skips_at":[${at.joinToString(",")}]}"""
    private fun counts(m: Map<String, JsonElement>) = (m["skips.json"] as JsonObject).values.associate { it["track"]["album"].str to it["skips"].long }
    private fun again(m: Map<String, JsonElement>, vararg change: Pair<String, Pair<Track, IntArray>>) =
        skips(*(m["skips.json"] as JsonObject).map { (k, v) -> k to (change.firstOrNull { it.first == v["track"]["album"].str }?.second?.let { (t, at) -> skip(t, *at) } ?: v.toString()) }.toTypedArray())

    @Test fun aSyncCountsEachSongsSkipsApart() {
        // counted on two devices that never synced: each has the other song first
        val phone = skips(key to skip(old, 1, 2, 3)); val pc = skips(key to skip(session, 7))
        val a = SyncMerge.mergeAll(null, phone, pc, true); val b = SyncMerge.mergeAll(null, pc, phone, false)
        val both = mapOf(old.album to 3L, session.album to 1L)
        assertEquals(both, counts(a)); assertEquals(both, counts(b))
        assertEquals("syncing again changes nothing", both, counts(SyncMerge.mergeAll(a, a, b, true)))
        // one more skip of each, on each device
        val phone2 = again(a, old.album to (old to intArrayOf(1, 2, 3, 20))); val pc2 = again(b, session.album to (session to intArrayOf(7, 30)))
        assertEquals(mapOf(old.album to 4L, session.album to 2L), counts(SyncMerge.mergeAll(a, phone2, pc2, true)))
    }

    @Test fun theOldCountOfBothIsNeitherLostNorDoubled() {
        // until 9.0.4 both songs were one count, on both devices, each showing the one played last there
        val base = skips(key to skip(old, 1, 2, 3)); val phone = skips(key to skip(old, 1, 2, 3)); val pc = skips(key to skip(session, 1, 2, 3))
        for (b in listOf(base, null)) for ((l, r) in listOf(phone to pc, pc to phone)) {
            val m = SyncMerge.mergeAll(b, l, r, true)
            assertEquals("it stays one count, of the same song on both", mapOf(old.album to 3L), counts(m))
        }
    }

    @Test fun aNameWithOneSongIsLeftAsItWas() {
        val a = skips(key to skip(old, 1, 2)); val b = skips(key to skip(old.copy(id = "x", album = "", duration = 0.0), 2, 5))
        val m = SyncMerge.mergeAll(null, a, b, true)["skips.json"] as JsonObject
        assertEquals(setOf(key), m.keys); assertEquals(3L, m[key]["skips"].long)
    }

    @Test fun favoritesStarredAsOneOnTwoDevicesBothStay() {
        // each device had starred the other song; synced as one favorite until 9.0.4
        val base = favorites(key to fav(old, 5)); val phone = favorites(key to fav(old, 5)); val pc = favorites(key to fav(session, 5))
        assertEquals(setOf("a", "b"), ids(SyncMerge.mergeAll(base, phone, pc, true)))
        assertEquals(setOf("a", "b"), ids(SyncMerge.mergeAll(base, pc, phone, true)))
        // …but one unstarred for the other after that is what you did
        assertEquals(setOf("b"), ids(SyncMerge.mergeAll(base, favorites(key to fav(session, 9)), phone, true)))
    }
}
