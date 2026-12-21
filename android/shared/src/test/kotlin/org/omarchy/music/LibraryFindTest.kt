package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryFindTest {
    private val mine = listOf(
        LibraryFind.Song("Soju", "Hoax"),
        LibraryFind.Song("5", "Hoax"),
        LibraryFind.Song("Separator", "Radiohead"),
        LibraryFind.Song("In the Band (feat. Someone)", "Max Rickham"),
        LibraryFind.Song("03 Drew", "Hoax"),
        LibraryFind.Song("Creep", "Radiohead"),
        LibraryFind.Song("Creep", "Stone Temple Pilots"),
    )
    private fun find(t: String, a: String) = LibraryFind.best(t, a, mine)?.let { mine[it].title + " / " + mine[it].artist }

    @Test fun theOwnersSongs() {
        assertEquals("Soju / Hoax", find("soju", "hoax"))
        assertEquals("Soju / Hoax", find("Soju", "HOAX"))
        assertEquals("5 / Hoax", find("five", "hopes"))
        assertEquals("5 / Hoax", find("5", "hooks"))
        assertEquals("Separator / Radiohead", find("separator", "radio head"))
        assertEquals("In the Band (feat. Someone) / Max Rickham", find("in the band", ""))
        assertEquals("03 Drew / Hoax", find("drew", "hoax"))
        assertEquals("Creep / Stone Temple Pilots", find("creep", "stone temple pilots"))
        // (8.4.36) as the PC's listening model heard them in tests
        assertEquals("Soju / Hoax", find("sagu", "hooks"))
        assertEquals("Soju / Hoax", find("sardu", "hoax"))
        assertEquals("Soju / Hoax", find("saju", "hooks"))
        assertEquals("Separator / Radiohead", find("separator", "radio hid"))
    }

    @Test fun nothingOfYoursNothingFound() {
        assertNull(find("bohemian rhapsody", "queen"))
        assertNull(find("soju", "taylor swift"))
    }
}
