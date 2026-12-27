package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SortingTest {
    private val a = Track("a", title = "Bravo", artist = "Zed", album = "One", duration = 100.0, added = 3.0)
    private val b = Track("b", title = "alpha", artist = "Amy", album = "Two", duration = 300.0, added = 1.0)
    private val c = Track("c", title = "Charlie", artist = "Moe", album = "", duration = 200.0, added = 2.0)
    private val all = listOf(a, b, c)

    @Test fun songs() {
        assertEquals(listOf(b, a, c), sortTracks(all, "title"))
        assertEquals(listOf(c, a, b), sortTracks(all, "title-desc"))
        assertEquals(listOf(b, c, a), sortTracks(all, "artist"))
        assertEquals(listOf(a, c, b), sortTracks(all, "added"))
        assertEquals(listOf(b, c, a), sortTracks(all, "added-old"))
        assertEquals(listOf(b, c, a), sortTracks(all, "length"))
        assertEquals(all, sortTracks(all, "order"))
        val d = SortData(plays = { mapOf("a" to 5, "b" to 9).getOrDefault(it.id, 0) }, last = { if (it.id == "c") 50L else 1L })
        assertEquals(listOf(b, a, c), sortTracks(all, "plays", d))
        assertEquals(c, sortTracks(all, "played", d).first())
    }

    @Test fun groups() {
        val g = listOf("x" to listOf(a), "y" to listOf(b, c), "w" to emptyList())
        val facts = { p: Pair<String, List<Track>> -> GroupFacts(p.first, p.second.firstOrNull()?.artist ?: "", p.second) }
        assertEquals(listOf("w", "x", "y"), sortGroups(g, "name", facts = facts).map { it.first })
        assertEquals(listOf("y", "x", "w"), sortGroups(g, "songs", facts = facts).map { it.first })
        assertEquals(listOf("x", "y", "w"), sortGroups(g, "added", facts = facts).map { it.first })
        assertEquals(listOf("y", "x", "w"), sortGroups(g, "length", facts = facts).map { it.first })
        assertEquals(listOf("x", "y", "w"), sortGroups(g, "order", facts = facts).map { it.first })
    }

    /** (9.0.5, the owner's) Every sort goes both ways, the list's own order too; what isn't known stays last either way. */
    @Test fun everySortGoesBothWays() {
        val songs = listOf(Track("1", title = "One", artist = "B", album = "Y", duration = 0.0), Track("2", title = "Two", artist = "A", album = "", duration = 9.0),
            Track("3", title = "Three", artist = "C", album = "X", duration = 5.0))
        fun ids(sort: String, d: SortData = SortData.NONE) = sortTracks(songs, sort, d).joinToString("") { it.id }
        assertEquals("123", ids("order")); assertEquals("321", ids("order-desc"))
        assertEquals("312", ids("album")); assertEquals("132", ids("album-desc"))
        assertEquals("231", ids("length")); assertEquals("321", ids("length-short"))
        val d = SortData(year = { mapOf("1" to 2001, "3" to 1999)[it.id] ?: 0 }, genre = { mapOf("1" to "Rock", "2" to "Folk")[it.id].orEmpty() },
            fav = { it.id == "3" }, skips = { it.id.toInt() }, quality = { 4.0 - it.id.toInt() }, tempo = { if (it.id == "2") 120.0 else 90.0 })
        assertEquals("132", ids("year", d)); assertEquals("312", ids("year-old", d))
        assertEquals("213", ids("genre", d)); assertEquals("123", ids("genre-desc", d))
        assertEquals('3', ids("fav", d).first()); assertEquals('3', ids("fav-last", d).last())
        assertEquals("321", ids("skips", d)); assertEquals("123", ids("skips-least", d))
        assertEquals("123", ids("rate", d)); assertEquals('2', ids("tempo", d).first())
        for (k in songSorts(true) + groupSorts(true, artist = true, made = true)) {
            assertEquals(k, sortFlipped(sortFlipped(k)))
            if (k != "random") { assertTrue(k, sortFlipped(k) != k); assertTrue(k, sortWay(k).isNotEmpty() && sortWay(k) != sortWay(sortFlipped(k))) }
            assertEquals("nothing lost by $k", 3, sortTracks(songs, k, d).size)
            assertTrue(k, SORT_NAMES[k]!!.isNotEmpty())
        }
    }

    @Test fun anAlbumsSongsAreInItsOrder() {
        val songs = listOf(Track("1", title = "B side", artist = "A", album = "X"), Track("2", title = "Opener", artist = "A", album = "X"), Track("3", title = "An extra", artist = "A", album = "X"))
        val d = SortData(place = { mapOf("2" to 1001, "1" to 1002)[it.id] ?: 0 })
        assertEquals("213", sortTracks(songs, "album", d).joinToString("") { it.id })
    }

    /** The sorts kept from before this version all still mean what they did. */
    @Test fun oldPicksStillWork() {
        for (k in listOf("title", "artist", "album", "plays", "length", "added", "added-old", "plays-least", "played", "played-old", "length-short", "random")) assertTrue(k, k in songSorts(false))
        for (k in listOf("name", "name-desc", "artist-desc", "songs", "songs-least", "created", "created-old", "updated")) assertTrue(k, k in groupSorts(false, artist = true, made = true))
    }
}
