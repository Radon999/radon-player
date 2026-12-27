package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** (9.1.2, the owner's: 7 songs were a mood example on the phone and not on the PC, where their tags were edited) A song
 *  renamed keeps its mood example, as it keeps its plays. */
class MoodExampleRenamedTest {
    private val r = MoodExampleRules
    private fun ex(title: String, artist: String, mood: String = "Happy", at: Long = 1, album: String = "", length: Int = 0) =
        MoodExampleRules.Example(title, artist, emptyList(), false, listOf(mood), at, album = album, length = length)
    private fun look(l: List<MoodExampleRules.Example>, songs: Map<String, String> = emptyMap(), artists: Map<String, String> = emptyMap()) =
        MoodExampleRules.Lookup(l, r.nowNamed(songs, artists))

    @Test fun renamedInTheTagger() {
        val notes = FormerNameRules.renamed(emptyMap(), "Old Name", "Band", "New Name", "Band")
        val l = look(listOf(ex("Old Name", "Band")), notes)
        assertEquals(listOf("Happy"), l.find("New Name", "Band", "Album", 200.0)?.should)
        // (a device whose file still has the old name)
        assertEquals(listOf("Happy"), l.find("Old Name", "Band", "Album", 200.0)?.should)
        assertNull(l.find("Another", "Band", "Album", 200.0))
        assertNull("without the note it's another song", look(listOf(ex("Old Name", "Band"))).find("New Name", "Band", "Album", 200.0))
    }

    @Test fun renamedTwiceThenBack() {
        var notes = FormerNameRules.renamed(emptyMap(), "One", "Band", "Two", "Band")
        notes = notes + FormerNameRules.renamed(notes, "Two", "Band", "Three", "Other Band")
        assertEquals(listOf("Happy"), look(listOf(ex("One", "Band")), notes).find("Three", "Other Band", "", 0.0)?.should)
        notes = notes + FormerNameRules.renamed(notes, "Three", "Other Band", "One", "Band")
        assertEquals(listOf("Happy"), look(listOf(ex("One", "Band")), notes).find("One", "Band", "", 0.0)?.should)
    }

    @Test fun oneMadeUnderTheNewNameGoesFirst() {
        val notes = FormerNameRules.renamed(emptyMap(), "Old Name", "Band", "New Name", "Band")
        val l = look(listOf(ex("Old Name", "Band", "Happy", 9), ex("New Name", "Band", "Sad", 1)), notes)
        assertEquals(listOf("Sad"), l.find("New Name", "Band", "", 0.0)?.should)
    }

    /** One made on an album is still only that recording's. */
    @Test fun byItsAlbumOrLength() {
        val notes = FormerNameRules.renamed(emptyMap(), "Old Name", "Band", "New Name", "Band")
        val l = look(listOf(ex("Old Name", "Band", album = "First", length = 200)), notes)
        assertEquals(listOf("Happy"), l.find("New Name", "Band", "First", 0.0)?.should)
        assertEquals(listOf("Happy"), l.find("New Name", "Band", "Renamed Album", 201.0)?.should)
        assertNull(l.find("New Name", "Band", "Live", 320.0))
    }

    @Test fun anArtistMergedIntoAnother() {
        val l = look(listOf(ex("Song", "Forrest"), ex("Duet", "Forrest, Guest")), artists = mapOf(pairKey("Forrest") to "Forrest Frank", pairKey("Nobody") to ""))
        assertEquals(listOf("Happy"), l.find("Song", "Forrest Frank", "", 0.0)?.should)
        assertEquals(listOf("Happy"), l.find("Duet", "Forrest Frank", "", 0.0)?.should)
        assertNull(l.find("Song", "Somebody", "", 0.0))
    }
}
