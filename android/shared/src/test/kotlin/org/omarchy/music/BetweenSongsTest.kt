package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.13, the owner's) Settings › Playback › Between songs: Normal, Gapless or Crossfade, and gapless's rules. */
class BetweenSongsTest {
    @Test fun oneWayAtATime() {
        assertEquals(BetweenSongs.NORMAL, BetweenSongs.mode(crossfade = false, gapless = false))
        assertEquals(BetweenSongs.GAPLESS, BetweenSongs.mode(crossfade = false, gapless = true))
        assertEquals(BetweenSongs.CROSSFADE, BetweenSongs.mode(crossfade = true, gapless = false))
        assertEquals("both: Gapless crossfade", BetweenSongs.BLEND, BetweenSongs.mode(crossfade = true, gapless = true))
        assertEquals(true to true, BetweenSongs.switches(BetweenSongs.BLEND))
        assertTrue(BetweenSongs.fades(BetweenSongs.BLEND)); assertTrue(!BetweenSongs.fades(BetweenSongs.GAPLESS))
        for ((k, _) in BetweenSongs.MODES) {
            val (c, g) = BetweenSongs.switches(k)
            assertFalse("never both but for Gapless crossfade", c && g && k != BetweenSongs.BLEND)
            assertEquals(k, BetweenSongs.mode(c, g))
        }
    }

    @Test fun gaplessOnlyWhenItCan() {
        assertFalse(GaplessRules.unavailable(on = true, crossfade = false, bitPerfect = false, repeatOne = false, remote = false, casting = false, ducked = false))
        assertTrue("off", GaplessRules.unavailable(false, false, false, false, false, false, false))
        assertTrue("crossfade has it", GaplessRules.unavailable(true, true, false, false, false, false, false))
        assertTrue("bit-perfect", GaplessRules.unavailable(true, false, true, false, false, false, false))
        assertTrue("repeat one", GaplessRules.unavailable(true, false, false, true, false, false, false))
        assertTrue("casting", GaplessRules.unavailable(true, false, false, false, false, true, false))
    }

    @Test fun onlySongsThatOpenTwice() {
        assertEquals("/storage/emulated/0/Music/a.flac", GaplessRules.usable("/storage/emulated/0/Music/a.flac"))
        assertEquals("content://media/external/audio/media/12", GaplessRules.usable("content://media/external/audio/media/12"))
        assertNull(GaplessRules.usable("https://example.com/stream.flac"))
        assertNull(GaplessRules.usable("https://x/y/playlist.m3u8"))
        assertNull(GaplessRules.usable(null)); assertNull(GaplessRules.usable(""))
    }

    @Test fun theNextStartsAtTheVeryEnd() {
        assertFalse(GaplessRules.startNext(500, false))
        assertFalse(GaplessRules.startNext(41, false))
        assertTrue(GaplessRules.startNext(40, false))
        assertTrue(GaplessRules.startNext(0, false))
        assertFalse("a file running on past its length is waited for", GaplessRules.startNext(-5000, false))
        assertTrue("…until it says it's over", GaplessRules.startNext(-5000, true))
    }

    @Test fun repeatAllRunsIntoTheFirstSong() {
        assertTrue(CrossfadeRules.roundsTo(QueueRules.After.ROUND_AGAIN, shuffled = false, size = 10))
        assertFalse("shuffled: shuffled again first", CrossfadeRules.roundsTo(QueueRules.After.ROUND_AGAIN, shuffled = true, size = 10))
        assertFalse("one song: Repeat one's way", CrossfadeRules.roundsTo(QueueRules.After.ROUND_AGAIN, shuffled = false, size = 1))
        assertFalse(CrossfadeRules.roundsTo(QueueRules.After.END, shuffled = false, size = 10))
    }

    // (8.4.15, the owner's: gapless did nothing) the player says where it is only now and then: the time since is counted
    // on, so the moment to start the next song isn't missed between two of its words
    @Test fun gaplessCountsOnBetweenThePlayersWords() {
        assertEquals(1000L, GaplessRules.remainNow(200_000, 199_000, 0))
        assertEquals(30L, GaplessRules.remainNow(200_000, 199_000, 970))
        assertTrue(GaplessRules.startNext(GaplessRules.remainNow(200_000, 199_000, 970), over = false))
        assertEquals("a faster song runs out sooner", 0L, GaplessRules.remainNow(200_000, 199_000, 500, speed = 2f))
        assertEquals("a player silent a long time isn't counted on for ever", 0L, GaplessRules.remainNow(200_000, 199_000, 60_000))
    }
}
