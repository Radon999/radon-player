package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditedRulesTest {
    private val R = EditedRules
    private val now = 1_800_000_000L
    private fun e(at: Long, id: String, title: String, artist: String = "Band", album: String = "Album") = EditedRules.Edit(at, id, title, artist, album)

    @Test fun writtenDownAndReadBack() {
        assertEquals(listOf(e(now, "f1", "Odd Name", "", "")), R.parse(R.write(listOf(e(now, "f1", "Odd\tName", "", "")))))
        assertTrue(R.parse("").isEmpty()); assertTrue(R.parse("nothing\tof\tthe\tkind\there").isEmpty())
        assertTrue("both devices' are kept by a sync", R.PREF in SyncRules.LINE_SWITCHES)
        assertTrue(SyncRules.prefSyncs(R.PREF))
    }

    @Test fun aSongIsNotedOnceAndOldOnesGo() {
        val had = listOf(e(now - 40 * 86_400L, "f0", "Long ago"), e(now - 5, "f1", "One"), e(now - 4, "f2", "Two"))
        assertEquals("renamed: the same song by its id", listOf("Two" to now - 4, "One (new)" to now),
            R.add(had, listOf(e(now, "f1", "One (new)")), now).map { it.title to it.at })
        assertEquals("moved, or noted on the other device: by its name", listOf("f1", "f9"), R.add(had, listOf(e(now, "f9", "Two")), now).map { it.id })
        assertEquals(R.MAX, R.add(emptyList(), (1..R.MAX + 10).map { e(now, "g$it", "Song $it") }, now).size)
    }

    @Test fun foundByItsIdOrItsNameAndAlbum() {
        val t = R.times(listOf(e(5, "f1", "Clouds", album = "Demo"), e(9, "f1", "Clouds", album = "Demo"), e(3, "", "Part two")))
        assertEquals(9L, t["f1"]); assertEquals(9L, t[R.keyOf("Clouds", "Band", "Demo")]); assertEquals(3L, t[R.keyOf("Part two", "Band", "Album")])
        assertEquals("the other song of that name isn't it", null, t[R.keyOf("Clouds", "Band", "Evolve")])
    }
}
