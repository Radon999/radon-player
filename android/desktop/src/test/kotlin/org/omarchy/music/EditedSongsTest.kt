package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.FavShown

/** (9.1.1, the owner's) Show › Tagged or edited in the last 30 days: the songs whose files you changed, and only those. */
class EditedSongsTest {
    @Test fun onlyTheSongsYouChangedAreShown() {
        Harness.ctx
        val had = Music.local.files; val text = Prefs.text(EditedRules.PREF); val memory = Prefs.text(SongMemoryRules.PREF)
        val mine = Harness.files("edited", 5).mapIndexed { i, t -> t.copy(album = "Edited Album $i") }
        fun shown() = Harness.ui { FavShown.set("edited-test", FavShownRules.EDITED); try { FavShown.only("edited-test", mine).map { it.id } } finally { FavShown.set("edited-test", FavShownRules.ALL) } }
        try {
            Harness.ui { Music.local.files = had + mine; Music.musicVersion++; Prefs.setText(EditedRules.PREF, ""); Prefs.setText(SongMemoryRules.PREF, "") }
            assertEquals(emptyList<String>(), shown())
            // Tags changed by hand before the app noted this: from what it remembers of the song
            Harness.ui { SongMemory.edited(mine[0], Triple(mine[0].title, mine[0].artist, mine[0].album), mapOf("genre" to "Rock")) }
            assertEquals(listOf(mine[0].id), shown())
            // A tag, a cover or a cut of yours; a tool's fix, known by the file; those from before stay
            val v = EditedSongs.version
            EditedSongs.note(mine[2]); EditedSongs.file(mine[4].file!!, mapOf("album" to "Edited Album 4 (Deluxe)")); EditedSongs.file("/nowhere/at/all.flac", emptyMap())
            Harness.until("the changes to be written down") { EditedSongs.version > v }
            assertEquals(listOf(mine[0].id, mine[2].id, mine[4].id), shown())
            assertTrue(EditedSongs.at(mine[2]) > 0); assertEquals(0L, EditedSongs.at(mine[1]))
        } finally {
            Harness.ui { Music.local.files = had; Prefs.setText(EditedRules.PREF, text); Prefs.setText(SongMemoryRules.PREF, memory); Music.musicVersion++ }
        }
    }
}
