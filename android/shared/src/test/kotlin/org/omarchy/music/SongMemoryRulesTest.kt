package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.0.5) A song deleted and downloaded again is as it was: "Ride", a single by Forrest, set as Forrest Frank's. */
class SongMemoryRulesTest {
    private val R = SongMemoryRules
    private val ride = SongMemoryRules.Known("Ride", "Forrest Frank", "Ride - Single", 180, listOf("yt1", "td:5", "isrc:US1"), mapOf("artist" to "Forrest Frank"), 100)

    @Test fun aLineASong() {
        val all = listOf(ride, SongMemoryRules.Known("Odd\tName", "A\nB", "", 0, emptyList(), emptyMap(), 5))
        val back = R.parse(R.write(all))
        assertTrue(ride in back)
        assertEquals("Odd Name" to "A B", back.first { it.at == 5L }.let { it.title to it.artist })
        assertEquals(emptyList<Any>(), R.parse("")); assertEquals(emptyList<Any>(), R.parse("not a line"))
        assertTrue(SongMemoryRules.PREF in SyncRules.LINE_SWITCHES)
    }

    @Test fun aSongNotedAgainIsOneSongWithBothChanges() {
        val edited = ride.copy(set = mapOf("genre" to "Pop"), at = 200)
        val all = R.add(R.add(emptyList(), ride), edited)
        assertEquals(1, all.size); assertEquals(mapOf("artist" to "Forrest Frank", "genre" to "Pop"), all[0].set)
        // deleted: nothing changed by hand then, what was changed before is kept
        assertEquals(all[0].set, R.add(all, ride.copy(set = emptyMap(), at = 300)).single().set)
        // renamed: found by the name it had
        val renamed = R.add(listOf(ride), SongMemoryRules.Known("Ride On", "Forrest Frank", "Ride - Single", 180, emptyList(), mapOf("title" to "Ride On"), 400), ride.copy(ids = emptyList()))
        assertEquals("Ride On", renamed.single().title); assertEquals("Forrest Frank", renamed.single().set["artist"])
        // each device noted it: the later one
        assertEquals("Ride On", R.parse(R.write(listOf(ride)) + "\n" + R.write(listOf(ride.copy(title = "Ride On", at = 900)))).single().title)
        assertEquals("two songs of one name are two", 2, R.add(listOf(ride), ride.copy(album = "Warm", secs = 240, ids = listOf("x"))).size)
    }

    @Test fun itIsFoundByItsIdsOrItsNamesAndLength() {
        val all = listOf(ride)
        assertEquals(ride, R.find(all, listOf("other", "isrc:US1"), emptyList(), "", 181.0))
        assertNull("the same id and another length: not it", R.find(all, listOf("yt1"), emptyList(), "", 260.0))
        assertNull("Forrest's isn't known to be it", R.find(all, emptyList(), listOf("Ride" to "Forrest"), "", 180.0))
        assertEquals("…unless your plays say so", ride, R.find(all, emptyList(), listOf("Ride" to "Forrest", "Ride" to "Forrest Frank"), "Warm", 178.0))
        assertNull("a live take", R.find(all, emptyList(), listOf("Ride (Live)" to "Forrest Frank"), "", 180.0))
        assertNull("no length to tell it by", R.find(all, emptyList(), listOf("Ride" to "Forrest Frank"), "", 0.0))
        val two = listOf(ride, ride.copy(album = "Warm", ids = emptyList(), secs = 181))
        assertEquals("Warm", R.find(two, emptyList(), listOf("Ride" to "Forrest Frank"), "Warm", 180.0)?.album)
        assertNull("which of two can't be told", R.find(two, emptyList(), listOf("Ride" to "Forrest Frank"), "Other", 180.0))
    }

    @Test fun whatGoesBackIntoTheFile() {
        val file = mapOf("title" to "Ride", "artist" to "Forrest", "album" to "Ride - Single", "genre" to "Rap")
        assertEquals(mapOf("artist" to "Forrest Frank"), R.changes(file, ride, null))
        assertEquals("only your plays' note is kept", mapOf("artist" to "Forrest Frank"), R.changes(file, null, "Ride" to "Forrest Frank"))
        assertEquals("counted as a song of another name: not renamed", emptyMap<String, String>(), R.changes(file, null, "Ride (Remastered Again)" + " Two" to "Forrest Frank"))
        assertEquals("nothing to change", emptyMap<String, String>(), R.changes(file + ("artist" to "Forrest Frank"), ride, null))
        assertEquals("“Ride” is as you had it: Forrest Frank · Ride - Single", R.told("Ride", "Forrest Frank", "Ride - Single"))
    }

    @Test fun theNamesItsPlaysCameUnderAreWrittenDown() {
        val played = listOf("Ride" to "Forrest", "Ride" to "Forrest Frank", "Ride" to "Twenty One Pilots", "Ride (Live)" to "forrest.", "Ride" to "Noted", "Other" to "Forrest")
        val counted = setOf(statsKey("Ride", "Twenty One Pilots"))   // (a song of its own in the last count)
        assertEquals(mapOf(songPickKey("Ride", "Forrest") to "Ride\u0000Forrest Frank"),
            R.lostNames("Ride", "Forrest Frank", played, counted, setOf(songPickKey("Ride", "Noted"))))
    }

    @Test fun itComesFromTheReleaseItWasOn() {
        fun rel(title: String, type: String) = ReleasePick.Release(type, "forrest.", title, false)
        val all = listOf(rel("Warm", "ALBUM"), rel("Ride", "SINGLE"))
        assertEquals("not known: the album", 0, ReleasePick.best(all, "Ride"))
        assertEquals("it was the single", 1, ReleasePick.best(all, "Warm", "Ride - Single"))
        assertEquals("not there any more: the album", 0, ReleasePick.best(all, "", "Gone EP"))
    }
}
