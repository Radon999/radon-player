package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.TransitionPairRules.Song
import org.omarchy.music.TransitionPairRules.Pair as TP

class TransitionPairRulesTest {
    private val R = TransitionPairRules
    private val a = Song("The Hype", "Twenty One Pilots", "Trench")
    private val b = Song("Nico and the Niners", "Twenty One Pilots", "Trench")
    private val c = Song("Jumpsuit", "Twenty One Pilots", "Trench")

    @Test fun `the list is kept a pair a line and read back the same`() {
        val pairs = listOf(TP(a, b), TP(b, c))
        assertEquals(pairs, R.parse(R.write(pairs)))
        assertEquals(emptyList<TransitionPairRules.Pair>(), R.parse(""))
        assertEquals(1, R.parse(R.write(listOf(TP(Song("A\tB", "X\nY"), c)))).size)
    }

    @Test fun `the second follows the first, however the names are written`() {
        val pairs = listOf(TP(a, b))
        assertEquals(b, R.after(pairs, "the hype", "twenty one pilots", "Trench"))
        assertEquals(b, R.after(pairs, "The Hype", "Twenty One Pilots", ""))
        assertNull(R.after(pairs, "Nico and the Niners", "Twenty One Pilots", "Trench"))
        assertTrue(R.paired(pairs, a, b)); assertFalse(R.paired(pairs, b, a)); assertFalse(R.paired(pairs, a, c))
    }

    @Test fun `a song leads into one song only, and never into itself`() {
        var pairs = R.added(emptyList(), TP(a, b))
        pairs = R.added(pairs, TP(a, c))
        assertEquals(listOf(TP(a, c)), pairs)
        assertEquals(pairs, R.added(pairs, TP(a, a.copy(album = "Single"))))
        assertEquals(emptyList<TransitionPairRules.Pair>(), R.removed(pairs, TP(a, c)))
    }

    @Test fun `the pair made for this album comes before another edition's`() {
        val live = a.copy(album = "Live in Paris")
        val pairs = listOf(TP(a, b), TP(live, c))
        assertEquals(c, R.after(pairs, "The Hype", "Twenty One Pilots", "Live in Paris"))
        assertEquals(b, R.after(pairs, "The Hype", "Twenty One Pilots", "Trench"))
    }

    @Test fun `it is put next in the queue, once`() {
        val same = { s: String -> s == "B" }
        assertEquals(listOf("A", "B", "X", "Y"), R.placed(listOf("A", "X", "B", "Y"), 0, "B", same))   // moved up from further on
        assertEquals(listOf("X", "A", "B", "Y"), R.placed(listOf("X", "A", "Y"), 1, "B", same))        // put in
        assertEquals(listOf("A", "B", "X"), R.placed(listOf("A", "B", "X"), 0, "B", same))              // there already
        assertEquals(listOf("B", "A", "B"), R.placed(listOf("B", "A"), 1, "B", same))                   // the one played before stays
        assertEquals(listOf("A"), R.placed(listOf("A"), 3, "B", same))
    }

    @Test fun `a pair says whether it is crossfaded, and none is unless you say so`() {
        val pairs = listOf(TP(a, b), TP(b, c, fade = true))
        assertEquals(pairs, R.parse(R.write(pairs)))
        assertTrue(R.unfaded(pairs, a, b)); assertFalse(R.unfaded(pairs, b, c)); assertFalse(R.unfaded(pairs, a, c))
        assertTrue(R.paired(pairs, b, c))
        assertEquals(listOf(TP(a, b, fade = true), TP(b, c, fade = true)), R.faded(pairs, pairs[0], true))
        assertFalse("a list from before the choice: not crossfaded", R.parse(R.write(listOf(TP(a, b)))).single().fade)
    }

    @Test fun `the pairs and each one's crossfade choice sync and are in backups`() {
        assertTrue(SyncRules.prefSyncs(R.PREF))
        assertTrue("merged a pair a line, so both devices' pairs are kept", R.PREF in SyncRules.LINE_SWITCHES)
        val text = R.write(listOf(TP(a, b), TP(b, c, fade = true)))
        val saved = BackupMerge.switchesToSave(mapOf(R.PREF to text))
        for (other in listOf(false, true)) assertEquals(text, BackupMerge.switchesToRestore(saved, other)[R.PREF])   // the same device, and the other one
        assertEquals(listOf(false, true), R.parse(BackupMerge.switchesToRestore(saved, true)[R.PREF] as String).map { it.fade })
    }

    @Test fun `a streamed second song is kept with what is needed to queue it`() {
        val pairs = listOf(TP(a, b, id = "12345", source = "tidal", thumb = "https://x/y.jpg", seconds = 201.5), TP(b, c, fade = true, id = "abc", source = "ytm"), TP(c, a))
        assertEquals(pairs, R.parse(R.write(pairs)))
        assertEquals("a song of your own: the line as it was before streams", 6, R.write(listOf(TP(c, a))).split('\t').size)
    }

    @Test fun `how many, in words`() {
        assertEquals("No pairs yet", R.count(0)); assertEquals("1 pair", R.count(1)); assertEquals("3 pairs", R.count(3))
    }

    @Test fun `vice versa makes a pair work from either song, without going round and round`() {
        val one = listOf(TP(a, b))
        assertEquals(one[0] to false, R.next(one, a.title, a.artist, a.album, null))
        assertNull("a pair as it was: the second leads nowhere", R.next(one, b.title, b.artist, b.album, null))
        val both = R.bothWays(one, one[0], true)
        assertTrue(both.single().both)
        assertEquals(both[0] to false, R.next(both, a.title, a.artist, a.album, c))
        assertEquals("the second plays first: the first goes next", both[0] to true, R.next(both, b.title, b.artist, b.album, c))
        assertNull("first then second: on with the queue", R.next(both, b.title, b.artist, b.album, a))
        assertNull("second then first: on with the queue", R.next(both, a.title, a.artist, a.album, b))
        val chain = listOf(TP(a, b, both = true), TP(b, c))
        assertEquals("a pair's own order comes first", chain[1] to false, R.next(chain, b.title, b.artist, b.album, null))
        assertFalse("the other way round is crossfaded like any songs", R.unfaded(both, b, a))
        val kept = listOf(TP(a, b, both = true, firstId = "77", firstSource = "tidal", firstSeconds = 180.0), TP(b, c, id = "9", source = "ytm", both = true), TP(c, a))
        assertEquals(kept, R.parse(R.write(kept)))
        assertEquals(listOf(false), R.parse(R.write(one)).map { it.both })
    }
}
