package org.omarchy.music

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.OptionsSheet
import org.omarchy.music.ui.PlaylistPicker
import org.omarchy.music.ui.RowPlace
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.songOptions
import java.io.File

/** (9.1.7, the owner's) Every option of the song menu can be moved and left out, wherever the menu is; songs go into several
 *  playlists at once; and a selection stays or goes after an option, as you chose. */
@OptIn(ExperimentalTestApi::class)
class SongMenuAndPickerTest {
    private val places = listOf("", "queue", "top", "strays", "allplays", "repeats", "skips", "neglected", "theirs", "later", "artist", "artist-left", "outside", "playlist")
    private fun menu(songs: List<Track>, kind: String, playlist: String?, several: Boolean): List<String> {
        val ui = Ui(); if (kind.startsWith("artist")) ui.pages += Ui.Page.Artist("Band of the page")
        if (kind == "outside") ui.openMine = playlist
        return songOptions(ui, songs[0].takeIf { !several }, if (several) songs else songs.take(1),
            RowPlace(songs, 0, kind, if (kind == "playlist") playlist else null, if (kind == "queue") 99 else -1)).map { it.second }
    }

    @Test fun everyRowInEveryPlaceIsAnOption() {
        val songs = Harness.files("menu", 2) + Track("menu-s", "ytm", "Streamed", "Band of the stream", "Its album")
        val had = Prefs.text(MenuOptionsRules.ORDER); val hid = Prefs.text(MenuOptionsRules.PREF)
        val id = Harness.ui { Music.lists.create("Menu test").id }
        try { Harness.ui {
            Prefs.setText(MenuOptionsRules.ORDER, ""); SongMenu.hide(emptySet())
            for (k in places) for (several in listOf(false, true)) for (l in menu(songs, k, id, several) + menu(songs.reversed(), k, id, several))
                assertTrue("“$l” in ${k.ifEmpty { "a list" }}", MenuOptionsRules.idOf(l) != null)
            val own = "Remove from this playlist"
            assertTrue(own in menu(songs, "playlist", id, false)); assertFalse(own in menu(songs, "", id, false))
            // the owner's: at the top, kept there, and simply not in the menu elsewhere
            Prefs.setText(MenuOptionsRules.ORDER, MenuOptionsRules.writeOrder(MenuOptionsRules.dragged(MenuOptionsRules.order(""), "unlist", -999)))
            for (several in listOf(false, true)) { assertEquals(own, menu(songs, "playlist", id, several)[0]); assertEquals("Play", menu(songs, "", id, several)[0]) }
            // left out, it is out; the ☰ menu's hidden entries are as they were
            val main = org.omarchy.music.ui.MenuHidden.all()
            SongMenu.hide(setOf("unlist")); assertFalse(own in menu(songs, "playlist", id, false)); assertEquals(main, org.omarchy.music.ui.MenuHidden.all())
            org.omarchy.music.ui.MenuHidden.toggle("music|dupes"); assertEquals(setOf("unlist"), SongMenu.hidden()); org.omarchy.music.ui.MenuHidden.toggle("music|dupes")
        } } finally { Harness.ui { Music.lists.delete(id); Prefs.setText(MenuOptionsRules.ORDER, had); Prefs.setText(MenuOptionsRules.PREF, hid) } }
    }

    private fun shot(test: androidx.compose.ui.test.ComposeUiTest, name: String) = with(test) {
        val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        javax.imageio.ImageIO.write(onAllNodes(isRoot())[onAllNodes(isRoot()).fetchSemanticsNodes().indices.last()].captureToImage().toAwtImage(), "png", File(out, "shown-$name.png"))
    }

    @Test fun songsGoIntoEveryPlaylistTicked() {
        val songs = Harness.files("ticks", 2); val names = listOf("Ticks one", "Ticks two", "Ticks three")
        val ids = Harness.ui { names.map { Music.lists.create(it).id } }
        fun held() = Harness.ui { ids.map { Music.lists.get(it)!!.tracks.size } }
        try {
            runComposeUiTest {
                val ui = Ui().apply { pickPlaylistFor = songs }
                setContent { ui.pickPlaylistFor?.let { PlaylistPicker(ui, it) } }
                onNodeWithText("Ticks one", substring = true).performClick(); onNodeWithText("Ticks two", substring = true).performClick(); onNodeWithText("Ticks three", substring = true).performClick()
                waitForIdle(); assertEquals("a tick adds nothing yet", listOf(0, 0, 0), held())
                onNodeWithText("Add to 3 playlists").assertExists()
                onNodeWithText("Ticks two", substring = true).performClick(); waitForIdle(); shot(this, "playlist-ticks")
                onNodeWithText("Add to 2 playlists").performClick(); waitForIdle()
                assertEquals(null, ui.pickPlaylistFor)
            }
            assertEquals(listOf(2, 0, 2), held())
        } finally { Harness.ui { ids.forEach { Music.lists.delete(it) }; Music.musicVersion++ } }
        assertEquals("Added to “A”, “B”", YourPlaylists.addedText(1, listOf("A" to 1, "B" to 1)))
        assertEquals("Added to “A” (already in “B”)", YourPlaylists.addedText(1, listOf("A" to 1, "B" to 0)))
        assertEquals("5 songs added to “A”, “B”, “C” and 1 more", YourPlaylists.addedText(5, listOf("A" to 5, "B" to 5, "C" to 5, "D" to 5)))
        assertEquals("Already in “A”, “B”", YourPlaylists.addedText(2, listOf("A" to 0, "B" to 0))); assertEquals("Added to “A”", YourPlaylists.addedText(1, listOf("A" to 1)))
    }

    /** Settings › General › Keep selections after an option, and the same choice at the foot of the options. */
    @Test fun aSelectionStaysOrGoes() {
        val was = Harness.ui { Ui().closeAfter }
        try { runComposeUiTest {
            val songs = Harness.files("keep", 2); val ui = Ui().apply { closeAfter = true; optionsFor(songs) }
            setContent { if (ui.showOptions) OptionsSheet(ui) }
            val keep = "Keep these selected after an option, to use several on them (also in Settings › General)"
            onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(hasText(keep))
            onNodeWithText(keep).performClick(); waitForIdle(); assertFalse(ui.closeAfter); assertFalse("kept as a setting", Ui().closeAfter)
            ui.useOption(false) {}; assertEquals("they stay", 2, ui.selected.size)
            ui.closeAfter = true; ui.useOption(false) {}; assertEquals("they go", 0, ui.selected.size)
        } } finally { Harness.ui { Ui().closeAfter = was } }
    }
}
