package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shuffle and custom playlists: playlists of presets and scenes, and what the shuffle goes through. */
class LookListRulesTest {
    private val R = LookListRules
    private fun energy(k: String): Boolean? = when { k.startsWith("d:Energy") -> true; k == "c:gone" -> null; else -> false }

    @Test fun aPlaylistIsKeptAndReadBack() {
        val (all, n) = R.with(R.added(emptyList(), "pl1", "Evening"), "pl1", listOf(R.preset("preset-12"), R.scene("fav:d:Embers"), R.scene("c:s3"), R.preset("preset-12")))
        assertEquals(3, n)
        assertEquals(listOf("p:preset-12", "s:d:Embers", "s:c:s3"), all[0].items)   // (a favourite's row is the scene itself; each once)
        assertEquals(all, R.parse(R.write(all)))
    }

    @Test fun addingWhatIsThereAlreadyAddsNothing() {
        val (all, _) = R.with(R.added(emptyList(), "pl1", "A"), "pl1", listOf("p:a"))
        assertEquals(0, R.with(all, "pl1", listOf("p:a")).second)
    }

    @Test fun theSamePlaylistFromBothDevicesIsOneWithBothsThings() {
        val text = "pl1\tEvening\tp:a;s:d:Embers\npl1\tEvening\tp:b;p:a"
        assertEquals(listOf(LookListRules.Playlist("pl1", "Evening", listOf("p:a", "s:d:Embers", "p:b"))), R.parse(text))
    }

    @Test fun namesAreNotTakenTwice() {
        val all = R.added(emptyList(), "pl1", "Evening")
        assertTrue(R.nameProblem(all, "evening").isNotEmpty())
        assertTrue(R.nameProblem(all, "  ").isNotEmpty())
        assertEquals("", R.nameProblem(all, "Evening", but = "pl1"))   // (renamed to its own name)
        assertEquals("", R.nameProblem(all, "Morning"))
    }

    @Test fun takenOutRenamedAndDeleted() {
        var all = R.with(R.added(emptyList(), "pl1", "A"), "pl1", listOf("p:a", "p:b")).first
        all = R.without(all, "pl1", "p:a")
        assertEquals(listOf("p:b"), all[0].items)
        assertEquals("B", R.renamed(all, "pl1", "B")[0].name)
        assertTrue(R.deleted(all, "pl1").isEmpty())
    }

    @Test fun eachKindOfShuffleTakesItsOwnFromYourFavourites() {
        val favs = listOf("p:a", "s:d:Embers", "s:d:Energy one", "p:gone", "s:c:gone")
        fun pool(kind: String) = R.pool(kind, emptyList(), favs, { it != "gone" }, ::energy)
        assertEquals(listOf("p:a"), pool(R.PRESETS))
        assertEquals(listOf("s:d:Embers"), pool(R.SCENES))
        assertEquals(listOf("s:d:Energy one"), pool(R.ENERGY))
        assertEquals(listOf("p:a", "s:d:Embers", "s:d:Energy one"), pool(R.ALL))   // (the ones that are gone are left out)
    }

    @Test fun withPlaylistsChosenItGoesThroughThoseNotYourFavourites() {
        val lists = listOf(LookListRules.Playlist("pl1", "A", listOf("p:a", "s:d:Embers")), LookListRules.Playlist("pl2", "B", listOf("p:a", "p:b")), LookListRules.Playlist("pl3", "C", listOf("p:c")))
        val chosen = R.from("pl1,pl2,deleted", lists)
        assertEquals(listOf("pl1", "pl2"), chosen.map { it.id })
        assertEquals(listOf("p:a", "s:d:Embers", "p:b"), R.pool(R.ALL, chosen, listOf("p:fav"), { true }, ::energy))
        assertEquals(listOf("p:a", "p:b"), R.pool(R.PRESETS, chosen, listOf("p:fav"), { true }, ::energy))
        assertTrue(R.from("", lists).isEmpty())
    }

    @Test fun theNextOneIsNeverTheOneJustOn() {
        repeat(20) { assertEquals("p:b", R.next(listOf("p:a", "p:b"), "p:a", kotlin.random.Random(it))) }
        assertEquals("p:a", R.next(listOf("p:a"), "p:a"))
        assertNull(R.next(emptyList(), ""))
    }

    @Test fun byTheClockOrBySong() {
        assertTrue(R.due("5", 0L, 5 * 60_000L))
        assertFalse(R.due("5", 0L, 5 * 60_000L - 1))
        assertFalse("every song: never by the clock", R.due(R.SONG, 0L, Long.MAX_VALUE))
        assertEquals("15", R.every(null, 0))
        assertEquals("30", R.every(null, 30))   // (the minutes picked before 8.2 are kept)
        assertEquals(R.SONG, R.every(R.SONG, 30))
        assertEquals(R.PRESETS, R.kind("nonsense"))
    }

    @Test fun whatTheRowSays() {
        assertEquals("Shuffling 4 favourite presets, every 15 minutes", R.note(R.PRESETS, emptyList(), 4, "15"))
        assertEquals("Shuffling 3 scenes from “Evening”, with every song", R.note(R.SCENES, listOf(LookListRules.Playlist("p", "Evening", emptyList())), 3, R.SONG))
        assertTrue(R.note(R.ENERGY, emptyList(), 0, "15").startsWith("No favourite energy scenes yet"))
    }

    @Test fun whatWasCopiedIsRemembered() {
        var text = CopiedRules.added("", "c:s3", "preset")
        text = CopiedRules.added(text, "mycard-abc", "scene")
        assertEquals(mapOf("c:s3" to "preset", "mycard-abc" to "scene"), CopiedRules.parse(text))
        assertEquals(mapOf("mycard-abc" to "scene"), CopiedRules.parse(CopiedRules.removed(text, "c:s3")))
        assertTrue(CopiedRules.parse(null).isEmpty())
    }
}
