package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubePiecesTest {
    @Test fun theWholeFilesSize() {
        assertEquals(3433514L, YouTubePieces.total("bytes 0-1048575/3433514"))
        assertEquals(-1L, YouTubePieces.total("bytes 0-1048575/*")); assertEquals(-1L, YouTubePieces.total(null)); assertEquals(-1L, YouTubePieces.total(""))
    }
    @Test fun aWebPageInItsPlace() {
        assertEquals(true, YouTubePieces.turnedAway("Got HTML document, expected JSON response (latest url was: …)"))
        assertEquals(false, YouTubePieces.turnedAway("Could not parse the player")); assertEquals(false, YouTubePieces.turnedAway(null))
    }
}
