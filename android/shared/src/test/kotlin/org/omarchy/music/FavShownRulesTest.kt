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

    @Test fun aDecadeIsItsOwnFactAndTheOldestTakesAllBefore() {
        val years = mapOf("a" to 1994, "B" to 2003, "c" to 0, "D" to 1931)
        val f = { fact: String, s: String -> R.inDecade(years[s]!!, fact.removePrefix("decade:").toInt()) }
        assertEquals(listOf("a"), R.only(songs, R.decade(1990), f))
        assertEquals(listOf("D"), R.only(songs, R.decade(1950), f))
        assertEquals("Show: 1990s only ▾", R.chip(R.decade(1990)))
        assertSame(songs, R.only(songs, "decade:1234", f))
        assertEquals(1997, R.yearOf("1997-05-12")); assertEquals(2004, R.yearOf("12/05/2004")); assertEquals(0, R.yearOf("")); assertEquals(0, R.yearOf("19971"))
    }

    @Test fun skippedOftenMissingTagsAndNotPlayedInAYear() {
        assertTrue(R.oftenSkipped(3, 2)); assertFalse(R.oftenSkipped(2, 0)); assertFalse(R.oftenSkipped(5, 5))
        assertTrue(R.untagged("Song", "Unknown artist", "Album")); assertTrue(R.untagged("Song", "Band", "")); assertFalse(R.untagged("Song", "Band", "Album"))
        val now = 1_800_000_000L
        assertTrue(R.stale(0, now)); assertTrue(R.stale(now - 400L * 86_400, now)); assertFalse(R.stale(now - 30L * 86_400, now))
        // Not in any playlist: the songs the "listed" fact is false of
        assertEquals(listOf("a", "B", "c"), R.only(songs, R.NO_PLAYLIST, fact))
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
        // (9.1.2, the owner's) first in the menu, in these words
        assertEquals(listOf(R.ALL, R.HERE, R.STREAM), R.MODES.take(3))
        assertEquals("Show: Downloaded only ▾", R.chip(R.HERE)); assertEquals("Show: Streaming only ▾", R.chip(R.STREAM))
        assertEquals("Downloaded only (every file on this device)", R.name(R.HERE))
        assertEquals(R.MODES.size, R.MODES.distinct().size)
        for (m in R.MODES.drop(1)) { assertTrue(m, R.none(m).isNotEmpty()); assertTrue(m, R.name(m) != "All songs") }
    }
}

class FavShownExamplesTest {
    /** (8.4.11) Show › Mood examples only / Not a mood example yet. */
    @Test fun moodExamplesOrNot() {
        val songs = listOf("a", "b", "c")
        val ex = setOf("b")
        org.junit.Assert.assertEquals(listOf("b"), FavShownRules.only(songs, FavShownRules.EXAMPLE) { f, s -> f == "example" && s in ex })
        org.junit.Assert.assertEquals(listOf("a", "c"), FavShownRules.only(songs, FavShownRules.NO_EXAMPLE) { f, s -> f == "example" && s in ex })
        org.junit.Assert.assertEquals("Show: Mood examples only ▾", FavShownRules.chip(FavShownRules.EXAMPLE))
    }
}

class FavShownSoundFeelTest {
    /** (8.4.56) Show › Only sound moods / Only feeling moods: songs whose moods are all of one kind. */
    @Test fun soundOrFeelingOnly() {
        val moods = mapOf("a" to listOf("Energetic", "Groovy"), "b" to listOf("Sad", "Calm"), "c" to listOf("Romantic", "Bittersweet"),
            "d" to emptyList(), "e" to listOf("Focus"), "f" to listOf("Dreamy"))
        val songs = moods.keys.toList()
        val fact = { f: String, s: String -> when (f) { "soundonly" -> FavShownRules.soundOnly(moods[s]!!); "feelonly" -> FavShownRules.feelOnly(moods[s]!!); else -> false } }
        org.junit.Assert.assertEquals(listOf("a", "f"), FavShownRules.only(songs, FavShownRules.SOUND_ONLY, fact))
        org.junit.Assert.assertEquals(listOf("c", "e"), FavShownRules.only(songs, FavShownRules.FEEL_ONLY, fact))
        // every mood is one kind or the other, never both
        org.junit.Assert.assertEquals(MoodRules.ALL.toSet(), FavShownRules.SOUND_MOODS + FavShownRules.FEEL_MOODS)
        org.junit.Assert.assertTrue((FavShownRules.SOUND_MOODS intersect FavShownRules.FEEL_MOODS).isEmpty())
        org.junit.Assert.assertEquals("Show: Only sound moods (Energetic, Calm, Dreamy, Groovy) ▾", FavShownRules.chip(FavShownRules.SOUND_ONLY))
    }
}

/** (9.0.5, the owner's) Show on lists of artists, albums, genres…, and Several artists. */
class FavShownGroupsTest {
    private val R = FavShownRules
    @org.junit.Test fun anArtistUnderSeveralNames() {
        org.junit.Assert.assertTrue("their name is two artists'", R.several("Cavetown, beabadoobee", emptyList()))
        org.junit.Assert.assertTrue("a song of theirs is tagged with two", R.several("Cavetown", listOf("Cavetown", "Cavetown, beabadoobee")))
        org.junit.Assert.assertTrue(R.several("Cavetown", listOf("Cavetown feat. beabadoobee")))
        org.junit.Assert.assertTrue(R.several("Surfaces", listOf("Surfaces & Quinn XCII")))
        org.junit.Assert.assertTrue("written two ways", R.several("K.Flay", listOf("K.Flay", "KFlay")))
        org.junit.Assert.assertFalse(R.several("Bad Suns", listOf("Bad Suns", "Bad Suns ", "Bad Suns")))
        org.junit.Assert.assertFalse("a band's own name", R.several("Mumford & Sons", listOf("Mumford & Sons")))
        org.junit.Assert.assertFalse("only your history knows them", R.several("Blackbear", emptyList()))
    }

    private val played = setOf("a", "b")
    private fun shown(mode: String, vararg songs: String) = R.group(mode, "", songs.toList(), { it }) { f, s -> f == "played" && s in played || f == "lyrics" && s == "a" }
    @org.junit.Test fun aWholeAlbumNeverPlayedOrOneSongWithoutLyrics() {
        org.junit.Assert.assertTrue("played: one song will do", shown(R.PLAYED, "a", "c"))
        org.junit.Assert.assertFalse("never played: none of it was", shown(R.UNPLAYED, "a", "c"))
        org.junit.Assert.assertTrue(shown(R.UNPLAYED, "c", "d"))
        org.junit.Assert.assertTrue("without lyrics: one that lacks them", shown(R.NO_LYRICS, "a", "b"))
        org.junit.Assert.assertFalse(shown(R.NO_LYRICS, "a"))
        org.junit.Assert.assertTrue(shown(R.ALL, "c"))
        org.junit.Assert.assertFalse("nothing in it", shown(R.PLAYED)); org.junit.Assert.assertTrue(shown(R.STREAM))
    }

    @org.junit.Test fun itSaysWhatIsLeft() {
        org.junit.Assert.assertEquals("Show: Several artists only ▾", R.chip(R.SEVERAL))
        org.junit.Assert.assertTrue(R.SEVERAL !in R.MODES)
        org.junit.Assert.assertEquals("Only albums where every song fits “Never played only”", R.says(R.UNPLAYED, "albums"))
        org.junit.Assert.assertEquals("Only albums with at least one song that fits “Favorites only”", R.says(R.FAV, "albums"))
        org.junit.Assert.assertEquals("", R.says(R.FAV, "songs"))
    }
}

/** (9.1.4, the owner's) Show › Same name and artist: songs you have more than one of by that name, whatever the album. */
class SameNameTest {
    private val R = FavShownRules
    private fun song(id: String, title: String, artist: String, album: String = "") = Track(id = id, source = "file", title = title, artist = artist, album = album)
    private fun shown(vararg l: Track): List<String> { val both = R.sharedNames(l.toList())
        return R.only(l.toList(), R.SAME_NAME) { f, t -> f == "samename" && R.nameKey(t.title, t.artist) in both }.map { it.id } }

    @org.junit.Test fun twoSongsOfOneNameByOneArtist() {
        org.junit.Assert.assertEquals(listOf("1", "2"), shown(song("1", "Made Up Sky", "Band One", "First"), song("2", "Made Up Sky", "Band One", "Second"),
            song("3", "Made Up Sky", "Band Two", "First"), song("4", "Made Up Sea", "Band One", "First")))
        org.junit.Assert.assertEquals("on one album too, in other letters, with a guest", listOf("1", "2", "3"),
            shown(song("1", "Don't Go Now", "Band One", "A"), song("2", "DON’T GO NOW", "Band One", "A"), song("3", "Don't Go Now (feat. Someone)", "Band One, Someone")))
        org.junit.Assert.assertEquals("one song listed twice is one song", emptyList<String>(), shown(song("1", "Made Up Sky", "Band One"), song("1", "Made Up Sky", "Band One")))
    }

    @org.junit.Test fun songsThatOnlyLookAlikeAreNot() {
        org.junit.Assert.assertEquals("another version", emptyList<String>(), shown(song("1", "Made Up Sky", "Band One"), song("2", "Made Up Sky (Live)", "Band One"), song("3", "Made Up Sky (Remix)", "Band One")))
        org.junit.Assert.assertEquals("titles in another script", emptyList<String>(), shown(song("1", "空の歌", "Band One"), song("2", "海の歌", "Band One")))
        org.junit.Assert.assertEquals(listOf("1", "2"), shown(song("1", "空の歌", "Band One", "A"), song("2", "空の歌", "Band One", "B")))
        org.junit.Assert.assertEquals("only signs", emptyList<String>(), shown(song("1", "???", "Band One"), song("2", "!!!", "Band One")))
        org.junit.Assert.assertEquals("no artist, no name", emptyList<String>(), shown(song("1", "Track 1", "Unknown artist"), song("2", "Track 1", "Unknown artist"), song("3", "", "Band One"), song("4", "", "Band One")))
    }
}
