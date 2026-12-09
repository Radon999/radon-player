package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundtrackRulesTest {
    private val R = SoundtrackRules

    @Test fun theNameSaysSoundtrackOrOstAsAWord() {
        for (n in listOf("Rayman Legends (Original Game Soundtrack)", "DOOM OST", "Hades: Original Soundtrack", "Celeste (O.S.T.)", "ost vol. 2", "Halo 3 [OST]"))
            assertTrue(n, R.named(n))
        for (n in listOf("Ghost Stories", "Lost in the Dream", "Most Wanted", "Post", "Costello Music", "OK Computer"))
            assertFalse(n, R.named(n))
    }

    @Test fun anAlbumYouMarkIsOneAndOneYouSayIsNotIsNot() {
        val k = R.key("Interstellar", "Hans Zimmer")
        assertFalse(R.isSoundtrack("Interstellar", "Hans Zimmer", emptyList(), emptyList()))
        assertTrue(R.isSoundtrack("INTERSTELLAR", "hans zimmer", listOf(k), emptyList()))
        assertTrue(R.isSoundtrack("Soundtrack to Your Escape", "In Flames", emptyList(), emptyList()))
        assertFalse(R.isSoundtrack("Soundtrack to Your Escape", "In Flames", emptyList(), listOf(R.key("Soundtrack to Your Escape", "In Flames"))))
    }

    @Test fun markingAndUnmarkingKeepTheTwoListsApart() {
        val k = R.key("Interstellar", "Hans Zimmer")
        assertEquals(listOf(k) to emptyList<String>(), R.mark("Interstellar", "Hans Zimmer", true, emptyList(), emptyList()))
        assertEquals(emptyList<String>() to emptyList<String>(), R.mark("Interstellar", "Hans Zimmer", false, listOf(k), emptyList()))
        val n = R.key("DOOM OST", "Mick Gordon")
        assertEquals(emptyList<String>() to listOf(n), R.mark("DOOM OST", "Mick Gordon", false, emptyList(), emptyList()))
        assertEquals(emptyList<String>() to emptyList<String>(), R.mark("DOOM OST", "Mick Gordon", true, emptyList(), listOf(n)))
    }
}
