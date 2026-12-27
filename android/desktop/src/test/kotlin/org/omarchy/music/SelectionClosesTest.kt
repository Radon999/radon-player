package org.omarchy.music

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.OptionsSheet
import org.omarchy.music.ui.PickDock
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.songOptions

/** (9.1.1, the owner's) Songs, artists or playlists picked and an option used on them: nothing stays picked, whatever the
 *  option opens, and what it opened still has the songs it was opened for. */
@OptIn(ExperimentalTestApi::class)
class SelectionClosesTest {
    private fun picking(songs: List<Track>) = Ui().apply {
        closeAfter = true
        startPick("artists", "Band one", songs.take(1)); albumsPicked["Band two"] = songs.drop(1)
        optionsFor(albumsPicked.values.flatten())
    }
    private fun nothingPicked(ui: Ui, after: String) { assertFalse(after, ui.selecting); assertFalse(after, ui.pickingAlbums); assertTrue(after, ui.selected.isEmpty()); assertTrue(after, ui.albumsPicked.isEmpty()) }

    @Test fun theOnesThatOpenSomethingToo() {
        val songs = Harness.files("picked", 2)
        Harness.ui {
            for (label in listOf("Tagger…", "Add to a playlist…", "Volume…", "Custom EQ…", "Speed…")) {
                val ui = picking(songs)
                val act = songOptions(ui, null, ui.selectedTracks(), null).first { it.second == label }.third
                ui.useOption(false, act); nothingPicked(ui, label)
                val opened = when (label) { "Tagger…" -> ui.taggerFor; "Add to a playlist…" -> ui.pickPlaylistFor; "Volume…" -> ui.volumeFor; "Custom EQ…" -> ui.songEqFor; else -> ui.speedFor }
                assertEquals("$label still has its songs", songs.map { it.id }.toSet(), opened.orEmpty().map { it.id }.toSet())
            }
            // kept for several options, when that's what you chose in the sheet; one song's own menu closes nothing
            picking(songs).let { ui -> ui.closeAfter = false; ui.useOption(false) {}; assertTrue(ui.pickingAlbums) }
            picking(songs).let { ui -> ui.useOption(true) {}; assertTrue(ui.pickingAlbums) }
        }
    }

    @Test fun fromTheSheetItself() = runComposeUiTest {
        val ui = picking(Harness.files("picked", 2))
        setContent { if (ui.showOptions) OptionsSheet(ui) }
        waitForIdle()
        onNodeWithText("Add to a playlist…").performClick(); waitForIdle()
        nothingPicked(ui, "Add to a playlist…"); assertEquals(2, ui.pickPlaylistFor?.size); assertFalse(ui.showOptions)
    }

    @Test fun aListsOwnOptions() = runComposeUiTest {
        val songs = Harness.files("picked", 2); val ui = picking(songs); var got = 0
        ui.pickNoun = "playlists"; ui.pickExtra = listOf("Download" to { got = ui.albumsPicked.size }, "Select all" to { ui.albumsPicked["Band three"] = songs })
        setContent { PickDock(ui) }
        onNodeWithText("Select all").performClick(); waitForIdle(); assertEquals("goes on picking", 3, ui.albumsPicked.size)
        onNodeWithText("Download").performClick(); waitForIdle(); assertEquals(3, got); nothingPicked(ui, "Download")
    }
}
