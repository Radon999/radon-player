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

    @Test fun aRenamedSongButNeverAnotherArtists() {
        assertEquals(listOf("You Can Get It" to R.SIMILAR), found("You Can Get It Now", "K.Flay"))
        assertEquals(listOf("Blood in the Cut" to R.SIMILAR), found("Blood in the Cutt", "K.Flay"))
        // the same name under another artist is another song: never offered
        assertEquals(emptyList<Any>(), found("Blood In The Cut", "Some Uploader"))
        assertEquals(emptyList<Any>(), found("Ruby", "Kaiser Chiefs"))
    }

    @Test fun aVersionIsNeverTheSongItself() {
        assertEquals(emptyList<Any>(), found("You Can Get It (Live)", "K.Flay"))
        assertEquals(emptyList<Any>(), found("Something Else Entirely", "K.Flay"))
        assertFalse(R.similar("ruby", "rube")); assertTrue(R.similar("yesterday", "yesterdays")); assertFalse(R.similar("yesterday", "tomorrow"))
    }

    @Test fun aMergeWritesTheSongAndTheAlbum() {
        val (song, onto) = R.merge("You Can Get It Now", "K.Flay", "Old Album", "You Can Get It", "K.Flay", "Solutions")
        assertEquals(songPickKey("You Can Get It Now", "K.Flay") to "You Can Get It\u0000K.Flay", song)
        // (the album it was counted on, and every album a later play of that name comes with)
        assertEquals(listOf(albumPlayKey("You Can Get It Now", "K.Flay", "Old Album") to "Solutions", R.everyAlbumKey("You Can Get It Now", "K.Flay") to "Solutions"), onto)
        // the same name on another album: only that album (the song's other albums stay apart)
        R.merge("You Can Get It", "KFlay", "Old Album", "You Can Get It", "K.Flay", "Solutions").let { assertNull(it.first); assertEquals(listOf(albumPlayKey("You Can Get It", "KFlay", "Old Album") to "Solutions"), it.second) }
        // another name on the same album, or with no album: the name, and its later plays whatever their album
        assertEquals(listOf(R.everyAlbumKey("Other", "K.Flay") to "Solutions"), R.merge("Other", "K.Flay", "Solutions (Deluxe)", "You Can Get It", "K.Flay", "Solutions").second)
        assertEquals(listOf(R.everyAlbumKey("Other", "K.Flay") to "Solutions"), R.merge("Other", "K.Flay", "", "You Can Get It", "K.Flay", "Solutions").second)
    }

    @Test fun `a note counting your song's own name as the other name is a circle`() {
        val long = "Zero - From the Original Motion Picture \"Ralph Breaks The Internet\""
        val mine = songPickKey("Zero", "Imagine Dragons"); val stray = songPickKey(long, "Imagine Dragons")
        // the song was once named the long way: "Zero" was noted as it
        val old = mapOf(mine to "$long\u0000Imagine Dragons")
        assertTrue(StrayPlayRules.circles(old, mine, setOf(stray)))
        assertFalse(StrayPlayRules.circles(emptyMap(), mine, setOf(stray)))
        assertFalse(StrayPlayRules.circles(mapOf(mine to ""), mine, setOf(stray)))
        // a note about another song is no circle
        assertFalse(StrayPlayRules.circles(mapOf(mine to "Other\u0000Imagine Dragons"), mine, setOf(stray)))
        // through one more name
        val mid = songPickKey("Zero (Film)", "Imagine Dragons")
        assertTrue(StrayPlayRules.circles(mapOf(mine to "Zero (Film)\u0000Imagine Dragons", mid to "$long\u0000Imagine Dragons"), mine, setOf(stray)))
    }

    @Test fun aMergeCarriesEveryEditionOfTheAlbumThePlaysAreOn() {
        // the row is every play on Posthumous, some under "Posthumous (Deluxe Edition)": both are noted
        val (song, onto) = R.merge("All Life Long", "Juice WRLD", "Posthumous (Deluxe Edition)", "All Life Long", "Juice WRLD", "Legends Never Die")
        assertNull(song)
        assertEquals(setOf(albumPlayKey("All Life Long", "Juice WRLD", "Posthumous (Deluxe Edition)"), R.albumGroupKey("All Life Long", "Juice WRLD", "Posthumous")), onto.map { it.first }.toSet())
        assertTrue(onto.all { it.second == "Legends Never Die" })
        // one spelling only: one note, as before
        assertEquals(1, R.merge("Anxious", "Hippo Campus", "Demos I", "Anxious", "Hippo Campus", "Bambi").second.size)
        // the same name on the same album: nothing to write
        assertTrue(R.merge("Take My Heart Away", "Imagine Dragons", "Mercury - Sessions", "Take My Heart Away", "Imagine Dragons", "Mercury - Sessions").let { it.first == null && it.second.isEmpty() })
    }

    @Test fun aRowStillThereAfterAMergeSaysWhy() {
        val R = StrayPlayRules
        assertTrue(R.whyStuck(emptyList(), "Bambi").contains("couldn't find these plays"))
        // a play under a name the note didn't cover: named, and merged again
        val missed = R.whyStuck(listOf(StrayPlayRules.Raw("Anxious - Demo", "Hippo Campus", "Demos I", 7, true, "Demos I")), "Bambi")
        assertTrue(missed, missed.contains("“Anxious - Demo — Hippo Campus” on “Demos I” (7)") && missed.contains("Merge it once more"))
        // plays that came with no album
        assertTrue(R.whyStuck(listOf(StrayPlayRules.Raw("Anxious", "Hippo Campus", "", 7, true, "")), "Bambi").contains("no album name"))
        // sent to the right album and still apart
        assertTrue(R.whyStuck(listOf(StrayPlayRules.Raw("Anxious", "Hippo Campus", "Demos I", 7, true, "Bambi (Deluxe)")), "Bambi").contains("isn't taking them"))
        // another name not yet counted as yours
        assertTrue(R.whyStuck(listOf(StrayPlayRules.Raw("Grandpops Uke", "X", "Warm", 3, false, "Warm")), "Warm").contains("Merge it once more"))
    }

    /** The owner's Enemy: about a hundred plays on the single, then the song downloaded from the album. The same name,
     *  so no song note; the album note is what carries the single's plays onto the copy (This is a song of mine…, 6.0.2). */
    @Test fun `a single's plays go onto your copy on the album`() {
        val (song, onto) = StrayPlayRules.merge("Enemy", "Imagine Dragons, JID", "Enemy (from the series Arcane League of Legends)",
            "Enemy", "Imagine Dragons, JID", "Mercury - Acts 1 & 2")
        org.junit.Assert.assertNull(song)
        org.junit.Assert.assertTrue(onto.isNotEmpty())
        org.junit.Assert.assertTrue(onto.all { it.second == "Mercury - Acts 1 & 2" })
        // on the very album your copy is on: nothing to write
        val same = StrayPlayRules.merge("Enemy", "Imagine Dragons", "Mercury – Acts 1 & 2 (Deluxe)", "Enemy", "Imagine Dragons", "Mercury - Acts 1 & 2")
        org.junit.Assert.assertNull(same.first)
    }
}
