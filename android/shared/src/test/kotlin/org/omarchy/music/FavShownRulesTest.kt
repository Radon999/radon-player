package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FavShownRulesTest {
    private val R = FavShownRules
    private val songs = listOf("a", "B", "c", "D")
    // A song has a fact when the fact's name holds its letter (any case): "fav" is true of "a", "here" of none…
    private val fact = { f: String, s: String -> when (f) { "fav" -> s.uppercase() == s; "here" -> s in setOf("a", "B"); "played" -> s == "c"; else -> s == "D" } }

    @Test fun onlyFavoritesOrOnlyTheRestInTheOrderTheyCame() {
        assertEquals(listOf("B", "D"), R.only(songs, R.FAV, fact))
        assertEquals(listOf("a", "c"), R.only(songs, R.NOT, fact))
    }

    @Test fun allSongsIsTheListItselfAndSoIsAnythingUnknown() {
        assertSame(songs, R.only(songs, R.ALL, fact))
        assertSame(songs, R.only(songs, "", fact))
    }

    @Test fun onlyTheOnesHereOrStreamedOrPlayedOrNever() {
        assertEquals(listOf("a", "B"), R.only(songs, R.HERE, fact))
        assertEquals(listOf("c", "D"), R.only(songs, R.STREAM, fact))
        assertEquals(listOf("c"), R.only(songs, R.PLAYED, fact))
        assertEquals(listOf("a", "B", "D"), R.only(songs, R.UNPLAYED, fact))
    }

    @Test fun everyOtherKindGoesByItsOwnFactOneWayOrTheOther() {
        for ((yes, no) in listOf(R.LYRICS to R.NO_LYRICS, R.LOSSLESS to R.LOSSY, R.MOOD to R.NO_MOOD)) {
            assertEquals(yes, listOf("D"), R.only(songs, yes, fact))
            assertEquals(no, listOf("a", "B", "c"), R.only(songs, no, fact))
        }
        assertEquals(listOf("D"), R.only(songs, R.RECENT, fact))
    }

    @Test fun addedInTheLastThirtyDays() {
        val now = 1_800_000_000.0
        assertTrue(R.recent(now - 29 * 86_400.0, now))
        assertFalse(R.recent(now - 31 * 86_400.0, now))
        assertFalse("when it came isn't known", R.recent(0.0, now))
    }

    @Test fun theButtonAndTheEmptyListSayWhatIsShown() {
        assertEquals("Show: All ▾", R.chip(R.ALL))
        assertEquals("★ Favorites only ▾", R.chip(R.FAV))
        assertEquals("Show: Never played only ▾", R.chip(R.UNPLAYED))
        assertEquals("", R.none(R.ALL))
        assertEquals(R.MODES.size, R.MODES.distinct().size)
        for (m in R.MODES.drop(1)) { assertTrue(m, R.none(m).isNotEmpty()); assertTrue(m, R.name(m) != "All songs") }
    }
}
