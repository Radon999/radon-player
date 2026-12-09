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

    @Test fun theButtonSaysWhatIsShown() {
        assertEquals("Show: All ▾", FavShownRules.chip(FavShownRules.ALL))
        assertEquals("★ Favorites only ▾", FavShownRules.chip(FavShownRules.FAV))
        assertEquals("", FavShownRules.none(FavShownRules.ALL))
    }
}
