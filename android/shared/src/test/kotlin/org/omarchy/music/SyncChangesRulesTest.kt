package org.omarchy.music

import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a sync changed here, in words. */
class SyncChangesRulesTest {
    private fun j(s: String): JsonElement = JSON.parseToJsonElement(s)

    @Test fun playlistsFavoritesAndTheRest() {
        val before = mapOf("playlists.json" to j("""[{"id":"a","name":"Gym","synced":true,"tracks":[{"id":"1"},{"id":"2"}]},{"id":"b","name":"Old","synced":true,"tracks":[]},{"id":"m","name":"Mine","tracks":[{"id":"9"}]}]"""),
            "favorites.json" to j("""{"1":{},"2":{}}"""), "plays.json" to j("""{"1":{"plays":3}}"""), "skips.json" to j("{}"))
        val after = mapOf("playlists.json" to j("""[{"id":"a","name":"Gym days","synced":true,"tracks":[{"id":"1"},{"id":"3"},{"id":"4"}]},{"id":"c","name":"Road trip","synced":true,"tracks":[{"id":"5"}]},{"id":"m","name":"Mine","tracks":[{"id":"9"}]}]"""),
            "favorites.json" to j("""{"1":{},"3":{},"4":{}}"""), "plays.json" to j("""{"1":{"plays":5}}"""), "skips.json" to j("{}"))
        assertEquals(listOf("“Gym days”: 2 songs added, 1 song taken out, renamed from “Gym”", "“Road trip”: new here, 1 song",
            "“Old”: removed (it was deleted on the other device, or joined into another of the same name)",
            "Favorites: 2 songs added, 1 song taken off", "Play counts: brought up to date"), SyncChangesRules.lines(before, after))
    }

    @Test fun nothingChangedSaysNothing() {
        val same = mapOf("playlists.json" to j("""[{"id":"a","name":"Gym","tracks":[{"id":"1"}]}]"""), "favorites.json" to j("""{"1":{}}"""))
        assertTrue(SyncChangesRules.lines(same, same).isEmpty())
        assertTrue("a file the sync didn't carry", SyncChangesRules.lines(same, emptyMap()).isEmpty())
    }

    // (8.4.15, the owner's) the same songs, each device with its own ids for them: nothing added or taken out; only a
    // song that's really new counts
    @Test fun theSameSongsUnderTheOtherDevicesIdsAreNotAChange() {
        val pc = mapOf("playlists.json" to j("""[{"id":"a","name":"Juice WRLD","synced":true,"tracks":[{"id":"C:/m/1.flac","title":"Lucid Dreams","artist":"Juice WRLD"},{"id":"C:/m/2.flac","title":"Robbery","artist":"Juice WRLD"}]}]"""))
        val phone = mapOf("playlists.json" to j("""[{"id":"a","name":"Juice WRLD","synced":true,"tracks":[{"id":"content://9","title":"Lucid Dreams","artist":"Juice WRLD"},{"id":"content://8","title":"Robbery","artist":"Juice WRLD, Other"}]}]"""))
        assertTrue(SyncChangesRules.lines(phone, pc).isEmpty())
        val more = mapOf("playlists.json" to j("""[{"id":"a","name":"Juice WRLD","synced":true,"tracks":[{"id":"C:/m/1.flac","title":"Lucid Dreams","artist":"Juice WRLD"},{"id":"C:/m/2.flac","title":"Robbery","artist":"Juice WRLD"},{"id":"C:/m/3.flac","title":"Wishing Well","artist":"Juice WRLD"}]}]"""))
        assertEquals(listOf("“Juice WRLD”: 1 song added"), SyncChangesRules.lines(phone, more))
    }

    @Test fun thePreviewSaysWhatHappensToTheMoods() {
        assertTrue(SyncChangesRules.moodsLine(false, false, "the PC").contains("not synced"))
        assertTrue(SyncChangesRules.moodsLine(true, true, "the PC").contains("the PC is the main device"))
        assertTrue(SyncChangesRules.moodsLine(true, false, "the PC").contains("only to songs with no moods"))
    }
}
