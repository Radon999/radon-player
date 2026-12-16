package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** (8.4.13, the owner's) Songs marked a soundtrack's one by one (Infotain Me, from LittleBigPlanet, in its artist's album). */
class SoundtrackSongsTest {
    private val R = SoundtrackRules

    @Test fun oneSongWhateverItsCapitalsOrFeaturedArtists() {
        assertEquals(R.songKey("Infotain Me", "Jim Stack"), R.songKey("infotain me", "Jim Stack feat. Someone"))
        assertNotEquals(R.songKey("Infotain Me", "Jim Stack"), R.songKey("Infotain Me (Remix)", "Jim Stack"))
    }

    @Test fun markingAndTakingOff() {
        val a = R.songKey("Infotain Me", "Jim Stack"); val b = R.songKey("Orb of Dreamers", "Kenneth Young")
        val one = R.markSongs(listOf(a), true, emptyList())
        assertEquals(listOf(a), one)
        assertEquals("each once", listOf(a, b), R.markSongs(listOf(a, b), true, one))
        assertEquals(listOf(b), R.markSongs(listOf(a), false, listOf(a, b)))
        assertEquals("taking off one never marked changes nothing", listOf(b), R.markSongs(listOf(a), false, listOf(b)))
    }

    @Test fun whatTheOptionSays() {
        assertEquals("Mark as a soundtrack", R.songLabel(1, false))
        assertEquals("Not a soundtrack", R.songLabel(1, true))
        assertEquals("Mark as soundtracks", R.songLabel(3, false))
        assertEquals("Not soundtracks", R.songLabel(3, true))
        for (l in listOf("Mark as a soundtrack", "Not a soundtrack", "Mark as soundtracks", "Not soundtracks"))
            assertEquals(l, "soundtrack", MenuOptionsRules.idOf(l))
    }
}
