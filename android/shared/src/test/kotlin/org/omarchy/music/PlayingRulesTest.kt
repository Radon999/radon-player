package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayingRulesTest {
    private val mine = Track("file-1", "file", "Marrow Lane", "Ambervane", "Low Tide", 200.0, file = "/music/a.flac")
    private fun same(a: Track, b: Track, remote: Boolean = false) = PlayingRules.same(a, b, a.file.orEmpty(), b.file.orEmpty(), remote)

    @Test fun thePcsCopyIsTheSongInThePhonesList() {
        assertTrue(same(mine.copy(id = "ph77", file = "http://pc/song/77"), mine, remote = true))
        assertFalse("another song", same(mine.copy(id = "ph78", title = "Glass Harbour", file = "http://pc/song/78"), mine, remote = true))
        assertFalse("one of that name from another album, of another length",
            same(mine.copy(id = "ph79", album = "High Water", duration = 312.0, file = "http://pc/song/79"), mine, remote = true))
    }

    @Test fun hereTwoFilesAreTwoSongs() {
        assertTrue(same(mine, mine.copy(title = "Retagged since")))
        assertTrue("one file under a new id", same(mine, mine.copy(id = "file-9")))
        assertFalse("its duplicate", same(mine, mine.copy(id = "file-2", file = "/music/b.flac")))
        assertTrue("your file of a streamed song", same(mine, mine.copy(id = "123", source = "tidal", file = null)))
    }
}
