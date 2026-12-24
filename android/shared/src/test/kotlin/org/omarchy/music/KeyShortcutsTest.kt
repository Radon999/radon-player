package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.48) The shortcuts listed in Settings: each once, none left out of the ones the PC's window knows. */
class KeyShortcutsTest {
    @Test fun everyShortcutListedOnce() {
        val keys = KeyShortcuts.groups.flatMap { it.keys }.map { it.keys }
        assertEquals("no shortcut twice", keys.size, keys.toSet().size)
        for (k in listOf("Space", "→ or N", "← or P", "R", "M", "F", "L", "W", "E", "S", "/", "Alt+1", "Alt+9", "Ctrl+Q", "Ctrl+,", "Esc", "Shift+A"))
            assertTrue("$k is listed", k in keys)
        assertTrue(KeyShortcuts.asText().startsWith("Playing\nSpace:  Play or pause"))
    }
}

class ArtistKindTest {
    @Test fun serviceTypeDecides() {
        assertEquals("ep", ReleaseTabRules.artistKind("Spring", "EP", "2020"))
        assertEquals("single", ReleaseTabRules.artistKind("Talk", "SINGLE", "2021"))
        assertEquals("album", ReleaseTabRules.artistKind("OK Computer", "ALBUM", "1997", own = "single"))
    }
    @Test fun nameAndSubWhenServiceIsSilent() {
        assertEquals("ep", ReleaseTabRules.artistKind("South - EP", "", ""))
        assertEquals("single", ReleaseTabRules.artistKind("Talk - Single", "", ""))
        assertEquals("single", ReleaseTabRules.artistKind("Talk", "", "Single"))
        assertEquals("ep", ReleaseTabRules.artistKind("Bangs", "", "", own = "ep"))
        assertEquals("album", ReleaseTabRules.artistKind("Bambi", "", "2018"))
    }
}

class ArtistDuplicatesTest {
    private fun r(t: String, sub: String = "", kind: String = "album", g: Boolean = false, y: Boolean = false) =
        ArtistDuplicates.Release(t, sub, kind, g, y)

    @org.junit.Test fun geniusCopiesOfWhatThePageHasAreDuplicates() {
        val list = listOf(
            r("Warped Tour Bootleg Single", "2005", "single"),
            r("Warped Tour Bootleg Series: Avenged Sevenfold (Live)", "2005 · on Genius", g = true),
            r("Diamonds in the Rough", "2020"),
            r("Diamonds in the Rough", "2020 · on Genius", g = true),
            r("Almost Easy", "2007", "single"),
            r("Almost Easy", "2007 · on Genius", g = true),
            r("Top 9 - Cosmic Remix Contest", "2024 · on Genius", g = true),   // only Genius has it: shown
            r("Nightmare", "2010"),
            r("Book of Nightmares", "2010 · on Genius", g = true))              // not the same (one word in common)
        assertEquals(setOf(1, 3, 5), ArtistDuplicates.hidden(list, "Avenged Sevenfold"))
    }

    @org.junit.Test fun theDeluxeEditionHidesTheRegularOne() {
        val list = listOf(r("The Stage", "2016"), r("The Stage (Deluxe Edition)", "2016"),
            r("Hail to the King", "2013", y = false), r("Hail to the King", "2013", y = true),
            r("Hail to the King: Deathbat (Original Video Game Soundtrack)", "2015"),
            r("Nightmare", "2010"), r("Nightmare - Single", "2010", "single"))
        assertEquals(setOf(0, 2), ArtistDuplicates.hidden(list))
    }

    @org.junit.Test fun yearsApartAreNotTheSame() {
        assertEquals(false, ArtistDuplicates.sameRelease(r("Live at the Grammy Museum", "2017", g = true), r("Live in the LBC", "2008")))
        assertEquals(false, ArtistDuplicates.sameRelease(r("Greatest Hits Vol 2", "2019", g = true), r("Greatest Hits", "2009")))
    }
}
