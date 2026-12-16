package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShuffleTest {
    private fun songs(n: Int) = (0 until n).map { Track("$it", title = "Song $it", artist = "A") }

    @Test fun everyOrderEquallyLikely() {
        val rng = Random(7)
        val runs = 60_000
        val seen = HashMap<String, Int>()
        repeat(runs) { seen.merge(shuffleSongs(songs(4), rng = rng).joinToString("") { it.id }, 1, Int::plus) }
        assertEquals(24, seen.size)   // all 4! orders turn up
        val expected = runs / 24.0
        val chi2 = seen.values.sumOf { (it - expected) * (it - expected) / expected }
        assertTrue("chi-squared $chi2", chi2 < 49.7)   // 23 degrees of freedom, p = 0.001
    }

    @Test fun theSongThatJustPlayedIsNotFirst() {
        val rng = Random(1)
        val last = songs(5)[2]
        repeat(500) {
            val out = shuffleSongs(songs(5), after = last, rng = rng)
            assertNotEquals("2", out[0].id)
            assertEquals(listOf("0", "1", "2", "3", "4"), out.map { it.id }.sorted())
        }
        assertEquals(listOf("0"), shuffleSongs(songs(1), after = songs(1)[0]).map { it.id })
    }

    // (8.4.13, the owner's) Random is pure chance, checked with the app's own random source (SHUFFLE_RANDOM, as a real
    // shuffle uses it): every song is as likely in every place, and songs of one album sit next to each other only as
    // often as chance alone puts them there (nothing keeps them together or apart)
    @Test fun randomPutsEverySongAnywhereEqually() {
        val n = 10; val runs = 50_000
        val at = Array(n) { IntArray(n) }
        repeat(runs) { shuffleSongs(songs(n), weight = null, rested = null).forEachIndexed { place, t -> at[t.id.toInt()][place]++ } }
        val expected = runs / n.toDouble()
        for (song in 0 until n) {
            val chi2 = at[song].sumOf { (it - expected) * (it - expected) / expected }
            assertTrue("song $song: chi-squared $chi2", chi2 < 33.0)   // 9 degrees of freedom, far past p = 0.001 (27.9)
        }
    }

    @Test fun albumSongsSitTogetherOnlyByChance() {
        // 40 songs: 4 albums of 10. By chance alone, a song's neighbour is from its album 9 times in 39
        val list = (0 until 40).map { Track("$it", title = "Song $it", artist = "A", album = "Album ${it / 10}") }
        val runs = 5_000; var same = 0
        repeat(runs) { shuffleSongs(list, weight = null, rested = null).zipWithNext().forEach { (a, b) -> if (a.album == b.album) same++ } }
        val rate = same / (runs * 39.0)
        assertTrue("same-album neighbours $rate", kotlin.math.abs(rate - 9.0 / 39) < 0.01)
    }

    @Test fun shuffleAgainMovesEverySongButThePlayingOne() {
        val q = songs(8); val runs = 40_000
        val first = IntArray(8)
        repeat(runs) { QueueRules.reshuffled(q, 3) { shuffleSongs(it, weight = null, rested = null) }.also {
            assertEquals("3", it[0].id); assertEquals(8, it.map { t -> t.id }.toSet().size); first[it[1].id.toInt()]++ } }
        val expected = runs / 7.0
        val chi2 = (0 until 8).filter { it != 3 }.sumOf { (first[it] - expected) * (first[it] - expected) / expected }
        assertTrue("chi-squared $chi2", chi2 < 22.5)   // 6 degrees of freedom, p = 0.001
    }
}
