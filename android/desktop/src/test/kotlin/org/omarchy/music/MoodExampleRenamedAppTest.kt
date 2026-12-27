package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.2, the owner's: 2,666 songs Not a mood example yet on the phone and 2,673 on the PC) In the app itself: a song
 *  renamed keeps its example, and Compare songs names the songs that are an example on one device only. */
class MoodExampleRenamedAppTest {
    private val old = Track("mood-renamed-a", "file", "Before The Edit", "Renamed Test Band", "Album", 251.0, file = "/mood-renamed-test/a.flac")
    private val now = old.copy(title = "After The Edit")

    @Test fun theExampleFollowsTheNewName() {
        Harness.ctx; Harness.foldersRead()
        val had = Music.local.files; val hadPicks = Music.songPicks
        val hadExamples = Prefs.text(MoodExampleRules.PREF)
        val kept = java.io.File(Music.ctx.filesDir, "other-library.json").let { if (it.exists()) it.readText() else null }
        try {
            Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(hadExamples, listOf(MoodExampleRules.of(old, listOf("Sad"), false, listOf("Happy"), 5))))
            // the other device: its file still has the old name, so there it is an example
            Harness.ui { Music.local.files = had + old; Music.musicVersion++ }
            assertEquals(MoodExamples.CHANGED, MoodExamples.markOf(old))
            val theirs = LibraryMatch.mine()
            // here: the new name, first without the note
            val here = now.copy(album = "Album")
            Harness.ui { Music.local.files = had + here; Music.musicVersion++ }
            assertEquals(MoodExamples.NOT_MARKED, MoodExamples.markOf(here))
            LibraryMatch.take(theirs, "the phone")
            assertTrue(LibraryMatch.tally().second, "Not a mood example yet on this PC only (1):\n•  After The Edit · Renamed Test Band" in LibraryMatch.tally().second)
            // …then with it, as the Tagger leaves it
            Harness.ui { Music.songPicks = hadPicks + FormerNameRules.renamed(hadPicks, old.title, old.artist, here.title, here.artist); Music.musicVersion++ }
            assertEquals(MoodExamples.CHANGED, MoodExamples.markOf(here))
            assertEquals(listOf("Happy"), MoodExamples.moodsOf(here))
            assertTrue(LibraryMatch.tally().second, "Not a mood example yet on this PC only" !in LibraryMatch.tally().second)
        } finally {
            Prefs.setText(MoodExampleRules.PREF, hadExamples)
            LibraryMatch.take(kept?.takeIf { it.isNotBlank() } ?: "{}", "")
            Harness.ui { Music.songPicks = hadPicks; Music.local.files = had; Music.musicVersion++ }
        }
    }
}
