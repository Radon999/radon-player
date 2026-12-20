package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadSyncRulesTest {
    @Test fun saysWhatCameAndWent() {
        assertEquals("Last Sync or Compare songs (2 h ago): 3 songs downloaded on SM-S948U came to this PC",
            DownloadSyncRules.line(3, "SM-S948U", "2 h ago", -1, "this PC"))
        assertEquals("Last Sync or Compare songs (just now): no downloads came from the PC to this phone; 1 song downloaded on this phone went to the PC",
            DownloadSyncRules.line(0, "the PC", "just now", 1, "this phone"))
        assertEquals("", DownloadSyncRules.cameText(0, "x"))
        assertEquals(". 2 songs downloaded on SM-S948U now downloading here", DownloadSyncRules.cameText(2, "SM-S948U"))
    }

    @Test fun notACopyVersionsArentCopies() {
        val here = listOf("Hug All Ur Friends" to "Cavetown", "Hug All Ur Friends" to "Cavetown", "Ruby" to "X", "Ruby" to "X")
        val k = LibraryMatchRules.key("Hug All Ur Friends", "Cavetown")
        val t = LibraryMatchRules.tally(here, here, { it.first }, { it.second }, setOf(k))
        assertEquals(listOf("Ruby · X (2 copies)"), t.hereTwice)
        assertEquals(3, t.hereSongs)
    }
}
