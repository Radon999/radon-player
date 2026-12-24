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
