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
        assertEquals("crossfade, on from before, wins", BetweenSongs.CROSSFADE, BetweenSongs.mode(crossfade = true, gapless = true))
        for ((k, _) in BetweenSongs.MODES) {
            val (c, g) = BetweenSongs.switches(k)
            assertFalse("never both", c && g)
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
}
