package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FavShownRulesTest {
    private val songs = listOf("a", "B", "c", "D")
    private val fav = { s: String -> s.uppercase() == s }

    @Test fun onlyFavoritesOrOnlyTheRestInTheOrderTheyCame() {
        assertEquals(listOf("B", "D"), FavShownRules.only(songs, FavShownRules.FAV, fav))
        assertEquals(listOf("a", "c"), FavShownRules.only(songs, FavShownRules.NOT, fav))
    }

    @Test fun allSongsIsTheListItselfAndSoIsAnythingUnknown() {
        assertSame(songs, FavShownRules.only(songs, FavShownRules.ALL, fav))
        assertSame(songs, FavShownRules.only(songs, "", fav))
    }

    @Test fun onlyTheOnesHereOrStreamedOrPlayedOrNever() {
        val here = { s: String -> s in setOf("a", "B") }
        val played = { s: String -> s == "c" }
        assertEquals(listOf("a", "B"), FavShownRules.only(songs, FavShownRules.HERE, fav, here, played))
        assertEquals(listOf("c", "D"), FavShownRules.only(songs, FavShownRules.STREAM, fav, here, played))
        assertEquals(listOf("c"), FavShownRules.only(songs, FavShownRules.PLAYED, fav, here, played))
        assertEquals(listOf("a", "B", "D"), FavShownRules.only(songs, FavShownRules.UNPLAYED, fav, here, played))
        assertEquals("Show: Never played only ▾", FavShownRules.chip(FavShownRules.UNPLAYED))
        for (m in FavShownRules.MODES.drop(1)) org.junit.Assert.assertTrue(m, FavShownRules.none(m).isNotEmpty())
    }

    @Test fun theButtonSaysWhatIsShown() {
        assertEquals("Show: All ▾", FavShownRules.chip(FavShownRules.ALL))
        assertEquals("★ Favorites only ▾", FavShownRules.chip(FavShownRules.FAV))
        assertEquals("", FavShownRules.none(FavShownRules.ALL))
    }
}
