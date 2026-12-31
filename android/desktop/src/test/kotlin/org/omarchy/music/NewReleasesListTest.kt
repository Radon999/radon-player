package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.MusicTab
import org.omarchy.music.ui.Ui

/** (31 Dec 2026, the owner's) New releases without its bell: a list saved by a version that had one opens as it was, with what
 *  the bell held on the tabs, as before (build/shown-releases.png). */
@OptIn(ExperimentalTestApi::class)
class NewReleasesListTest {
    private val nothing = object : Source {
        override val key = "ytm"
        override val name = "The test's service"
        override val hint = ""
        override val signedIn = false
        override fun search(q: String): List<Track> = emptyList()
        override fun find(q: String): Found = Found(songs = emptyList())
        override fun myPlaylists(): List<Album> = emptyList()
        override fun playlist(id: String): List<Track> = emptyList()
        override fun likedIds(): Set<String> = emptySet()
        override fun rate(t: Track, like: Boolean) {}
        override fun album(id: String): List<Track> = emptyList()
        override fun artist(name: String): ArtistInfo = ArtistInfo(name, "", emptyList(), emptyList())
        override fun radio(t: Track): List<Track> = emptyList()
    }

    @Test fun aListFromBeforeOpensWithoutTheBell() {
        val c = Harness.ctx
        val file = File(c.filesDir, "new-releases.json")
        val had = file.takeIf { it.isFile }?.readText()
        val sources = HashMap(Music.sources); val kind = NewReleases.kind; val fav = NewReleases.favView(); val hide = NewReleases.hideDeezer()
        fun day(back: Long) = LocalDate.now().minusDays(back).toString()
        fun one(title: String, artist: String, date: String, type: String) = """{"title":"$title","artist":"$artist","date":"$date","type":"$type"}"""
        try {
            Harness.ui { Music.sources.keys.toList().forEach { Music.sources[it] = nothing }; NewReleases.kind = "all"; NewReleases.setFavView(false); NewReleases.setHideDeezer(false) }
            // As 9.2.9 wrote it: two found by Refresh…, and under the bell one of those, one more of this month and one too old
            file.writeText("""{"artists":["Ambervane"],"scanned":1.0,"range":"month","unseen":2,"favUnseen":1,"found":[${one("Marrow Lane", "Ambervane", day(9), "album")},${one("Low Tide", "Brindlewood Choir", day(3), "single")}],
                "told":[${one("Night Ferry", "Quillow But Kites", day(1), "ep")},${one("Low Tide", "Brindlewood Choir", day(3), "single")},${one("Elsewhere", "Ostrel Vane", day(90), "album")}]}""")
            Harness.ui { NewReleases.init(c) }
            Harness.until("the list is read") { NewReleases.found.size == 3 }
            assertEquals(listOf("Night Ferry", "Low Tide", "Marrow Lane"), NewReleases.found.map { it.title })
            Harness.until("the bell's part is out of the file") { !file.readText().let { "told" in it || "unseen" in it } && "Night Ferry" in file.readText() }
            runComposeUiTest {
                val ui = Ui().apply { tab = "music"; musicView = "newreleases" }
                setContent { Box(Modifier.size(700.dp, 620.dp).background(C.bg)) { MusicTab(ui) } }
                waitForIdle()
                for (t in listOf("Refresh…", "Select", "All artists", "Night Ferry", "Low Tide", "Marrow Lane")) onNodeWithText(t).assertExists()
                onNodeWithText("Elsewhere").assertDoesNotExist()
                assertEquals("no bell", 0, onAllNodesWithContentDescription("new releases found for you", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
                javax.imageio.ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(File(System.getProperty("user.dir"), "build").apply { mkdirs() }, "shown-releases.png"))
                // The tabs and Favorites still work with it gone
                onNodeWithText("EPs").performClick(); waitForIdle()
                onNodeWithText("Night Ferry").assertExists(); onNodeWithText("Low Tide").assertDoesNotExist()
                onNodeWithText("All artists").performClick(); waitForIdle()
                onNodeWithText("★ Favorites").assertExists(); onNodeWithText("Night Ferry").assertDoesNotExist()
                assertFalse(NewReleases.selecting)
            }
        } finally {
            Harness.ui { Music.sources.putAll(sources); NewReleases.kind = kind; NewReleases.setFavView(fav); NewReleases.setHideDeezer(hide) }
            ReleaseLookup.forget()
            file.writeText(had ?: "{}")
            Harness.ui { NewReleases.init(c) }
            Harness.until("the list from before is back") { NewReleases.found.none { it.title == "Night Ferry" } }
        }
    }
}
