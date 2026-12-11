package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.AutoMonoSkipRules.Song

class AutoMonoSkipRulesTest {
    private val pre = Song("Pre-Occupied (feat. Blaque Keyz)", "Jon Bellion")

    @Test fun theListComesBackAsItWasWritten() {
        val list = listOf(pre, Song("A song\twith a tab", "Some\nOne"))
        val back = AutoMonoSkipRules.parse(AutoMonoSkipRules.write(list))
        assertEquals(listOf(pre, Song("A song with a tab", "Some One")), back)
        assertEquals(emptyList<Song>(), AutoMonoSkipRules.parse(""))
    }

    @Test fun everyCopyOfTheSongCounts() {
        val list = listOf(pre)
        assertTrue(AutoMonoSkipRules.has(list, "Pre-Occupied (feat. Blaque Keyz)", "Jon Bellion"))
        assertTrue(AutoMonoSkipRules.has(list, "Pre-Occupied (feat. Blaque Keyz)", "Jon Bellion, Blaque Keyz"))
        assertFalse(AutoMonoSkipRules.has(list, "All Time Low", "Jon Bellion"))
    }

    @Test fun aSongIsOnTheListOnceAndComesOffIt() {
        val twice = AutoMonoSkipRules.added(AutoMonoSkipRules.added(emptyList(), pre), pre)
        assertEquals(listOf(pre), twice)
        assertEquals(emptyList<Song>(), AutoMonoSkipRules.removed(twice, pre))
    }

    @Test fun autoMonoIsOffOnlyForTheExcludedSong() {
        assertTrue(AutoMonoSkipRules.monoFor(autoOn = true, excluded = false))
        assertFalse(AutoMonoSkipRules.monoFor(autoOn = true, excluded = true))
        assertFalse(AutoMonoSkipRules.monoFor(autoOn = false, excluded = false))
    }

    @Test fun twoDevicesListsMergeLineByLineAtSync() {
        assertTrue(AutoMonoSkipRules.PREF in SyncRules.LINE_SWITCHES)
    }
}
