package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test
import org.omarchy.music.ui.FavShown

/** (9.1.4, the owner's) Show › Same name and artist, over My music and over a playlist that has only one of the two. */
class SameNameShownTest {
    @Test fun songsOfOneNameAndArtistAreShown() {
        Harness.ctx
        val had = Music.local.files
        val f = Harness.files("samename", 4)
        val mine = listOf(f[0].copy(title = "Made Up Clouds", artist = "Same Name Band", album = "One"), f[1].copy(title = "Made Up Clouds", artist = "Same Name Band", album = "Two"),
            f[2].copy(title = "Made Up Clouds", artist = "Another Same Band", album = "One"), f[3])
        fun shown(l: List<Track>) = Harness.ui { FavShown.set("same-test", FavShownRules.SAME_NAME); try { FavShown.only("same-test", l).map { it.id } } finally { FavShown.set("same-test", FavShownRules.ALL) } }
        try {
            Harness.ui { Music.local.files = had + mine; Music.musicVersion++ }
            assertEquals(listOf(mine[0].id, mine[1].id), shown(mine))
            assertEquals("in a playlist with one of them, that one", listOf(mine[1].id), shown(listOf(mine[1], mine[3])))
        } finally { Harness.ui { Music.local.files = had; Music.musicVersion++ } }
    }
}
