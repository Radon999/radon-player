package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrayPlayRulesTest {
    private val R = StrayPlayRules
    private val mine = listOf("You Can Get It" to "K.Flay", "Blood in the Cut" to "K.Flay", "Ruby" to "Twenty One Pilots", "Yesterday" to "Imagine Dragons")
    private val ix = StrayPlayRules.Index(mine)
    private fun found(t: String, a: String) = R.find(ix, t, a).map { mine[it.at].first to it.why }

    @Test fun theSameSongOnAnotherAlbumOrWrittenAnotherWay() {
        assertEquals(listOf("You Can Get It" to R.APART), found("You Can Get It", "KFlay"))
        assertEquals(listOf("You Can Get It" to R.APART), found("You Can Get It (feat. Someone)", "K.Flay & Someone"))
        assertEquals(listOf("You Can Get It"), found("You Can Get It - From a Film", "K.Flay").map { it.first })
    }

    @Test fun aRenamedSongAndAnotherArtist() {
        assertEquals(listOf("You Can Get It" to R.SIMILAR), found("You Can Get It Now", "K.Flay"))
        assertEquals(listOf("Blood in the Cut" to R.SIMILAR), found("Blood in the Cutt", "K.Flay"))
        assertEquals(listOf("Blood in the Cut" to R.ARTIST), found("Blood In The Cut", "Some Uploader"))
        // (a short name under someone else is too little to go by)
        assertEquals(emptyList<Any>(), found("Ruby", "Kaiser Chiefs").filter { it.second != R.ARTIST })
    }

    @Test fun aVersionIsNeverTheSongItself() {
        assertEquals(emptyList<Any>(), found("You Can Get It (Live)", "K.Flay"))
        assertEquals(emptyList<Any>(), found("Something Else Entirely", "K.Flay"))
        assertFalse(R.similar("ruby", "rube")); assertTrue(R.similar("yesterday", "yesterdays")); assertFalse(R.similar("yesterday", "tomorrow"))
    }

    @Test fun aMergeWritesTheSongAndTheAlbum() {
        val (song, onto) = R.merge("You Can Get It Now", "K.Flay", "Old Album", "You Can Get It", "K.Flay", "Solutions")
        assertEquals(songPickKey("You Can Get It Now", "K.Flay") to "You Can Get It\u0000K.Flay", song)
        assertEquals(albumPlayKey("You Can Get It Now", "K.Flay", "Old Album") to "Solutions", onto)
        // the same name: only the album; the same album (an edition of it): only the song; no album: nothing to put it on
        R.merge("You Can Get It", "KFlay", "Old Album", "You Can Get It", "K.Flay", "Solutions").let { assertNull(it.first); assertEquals("Solutions", it.second?.second) }
        assertNull(R.merge("Other", "K.Flay", "Solutions (Deluxe)", "You Can Get It", "K.Flay", "Solutions").second)
        assertNull(R.merge("Other", "K.Flay", "", "You Can Get It", "K.Flay", "Solutions").second)
    }
}
