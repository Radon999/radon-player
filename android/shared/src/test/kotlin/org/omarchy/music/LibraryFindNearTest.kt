package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** (9.0.2, the owner's) A title heard a little off still finds the song: "An American Dream by Hoax". */
class LibraryFindNearTest {
    private val songs = listOf(
        LibraryFind.Song("Drew", "Hoax"), LibraryFind.Song("Un-American Dream", "Hoax"), LibraryFind.Song("Soju", "Hoax"),
        LibraryFind.Song("American Dream", "Glass Harbor"), LibraryFind.Song("Dream On Paper (feat. Nobody)", "Hoax"))

    @Test fun anAmericanDreamByHoax() {
        assertEquals(1, LibraryFind.best("an american dream", "hoax", songs))
        assertEquals(1, LibraryFind.best("An American Dream", "Hoax", songs))
        assertEquals(1, LibraryFind.best("on american dream", "hoax", songs))
    }

    @Test fun theArtistHeardALittleOffToo() {
        assertEquals(1, LibraryFind.best("an american dream", "hooks", songs))
        assertEquals(1, LibraryFind.best("an american dream", "hopes", songs))
    }

    @Test fun theSongOfJustThatTitleStillWinsForItsArtist() =
        assertEquals(3, LibraryFind.best("american dream", "glass harbor", songs))

    @Test fun withoutAnArtist() {
        val few = songs.filter { it.artist == "Hoax" }
        assertEquals(listOf(1), LibraryFind.nearTitles("an american dream", few))
        assertEquals(emptyList<Int>(), LibraryFind.nearTitles("sojo", few))   // too short to guess at
        assertEquals(emptyList<Int>(), LibraryFind.nearTitles("something else entirely", few))
    }

    @Test fun nothingLikeItIsStillNotFound() = assertNull(LibraryFind.best("purple elephants", "hoax", songs))
}
