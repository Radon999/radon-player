package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class DiscoveryRulesTest {
    private val R = DiscoveryRules

    @Test fun notDownloadedLeavesOutOnlyYourOwnSongs() {
        assertEquals(setOf("mine"), R.got(setOf("mine"), setOf("in a playlist"), R.NOT_DOWNLOADED))
    }

    @Test fun nowhereLeavesOutTheOnesInYourPlaylistsToo() {
        assertEquals(setOf("mine", "in a playlist"), R.got(setOf("mine"), setOf("in a playlist"), R.NOWHERE))
    }

    @Test fun itSaysWhichKindItMade() {
        assertEquals("“Sody Discovery playlist”: 12 songs of Sody's you haven't downloaded", R.made("Sody Discovery playlist", 12, "Sody", R.NOT_DOWNLOADED))
        assertEquals("“Sody Discovery playlist”: 1 song of Sody's you don't have anywhere", R.made("Sody Discovery playlist", 1, "Sody", R.NOWHERE))
        assertEquals("You have every song of Sody's the services list", R.made("x", 0, "Sody", R.NOT_DOWNLOADED))
        assertEquals("Finding Sody's songs you don't have anywhere…", R.finding("Sody", R.NOWHERE))
    }
}
