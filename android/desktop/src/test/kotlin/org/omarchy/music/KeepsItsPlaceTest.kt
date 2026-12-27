package org.omarchy.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.LazyColumn
import org.omarchy.music.ui.LocalPlace
import org.omarchy.music.ui.MusicTab
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.placeDepth
import org.omarchy.music.ui.rememberPlaceState

/** (9.1, the owner's) Down a list, to Now playing, and Back: the list is where you left it. */
@OptIn(ExperimentalTestApi::class)
class KeepsItsPlaceTest {
    @Test fun howDeep() { assertEquals(0, placeDepth("tab:0:music:playlists:null")); assertEquals(1, placeDepth("tab:1:music:playlists:x")); assertEquals(0, placeDepth("page:1:2")) }

    @Test fun aListIsWhereYouLeftIt() = runComposeUiTest {
        Harness.ctx
        var place by mutableStateOf<String?>("tab:0:music:playlists:test"); var rows by mutableStateOf(300)
        lateinit var st: LazyListState
        setContent {
            place?.let { p -> CompositionLocalProvider(LocalPlace provides p) { Box(Modifier.size(300.dp, 400.dp)) {
                st = rememberPlaceState()
                LazyColumn(state = st) { items(rows) { Text("$p $it", Modifier.height(40.dp)) } }
            } } }
        }
        fun down(n: Int) { onNode(hasScrollToIndexAction()).performScrollToIndex(n); waitForIdle() }
        down(120); place = null; waitForIdle()                 // Now playing…
        place = "tab:0:music:playlists:test"; waitForIdle()    // …and Back
        assertEquals(120, st.firstVisibleItemIndex)
        // a list that fills in afterwards: a few rows first, more than a screenful, then all of them
        place = null; waitForIdle(); rows = 30; place = "tab:0:music:playlists:test"; waitForIdle()
        rows = 300; waitUntil(timeoutMillis = 4000) { st.firstVisibleItemIndex == 120 }
        // a playlist opened from the list: at its top each time it's opened, the list at its place after
        place = "tab:1:music:playlists:test:A"; waitForIdle(); assertEquals(0, st.firstVisibleItemIndex)
        down(60); place = null; waitForIdle(); place = "tab:1:music:playlists:test:A"; waitForIdle(); assertEquals(60, st.firstVisibleItemIndex)
        place = "tab:0:music:playlists:test"; waitForIdle(); assertEquals(120, st.firstVisibleItemIndex)
        place = "tab:1:music:playlists:test:A"; waitForIdle(); assertEquals(0, st.firstVisibleItemIndex)
    }

    /** The real Music screen, with a long list in it. */
    @Test fun theMusicScreen() {
        Harness.ctx
        val ids = (100..399).map { "place-$it" }
        Harness.ui { ids.forEach { Music.lib.items[it] = LibEntry(id = it, source = "td", title = "Placed $it", artist = "Kept Place", album = "Made up", file = "/music/test/$it.flac", format = "flac", added = 1.0, duration = 200.0) }; Music.musicVersion++ }
        try {
            runComposeUiTest {
                val ui = Ui().apply { tab = "music"; musicView = "all" }
                var there by mutableStateOf(true)
                setContent { if (there) CompositionLocalProvider(LocalPlace provides "tab:0:music:all") { Box(Modifier.size(420.dp, 700.dp)) { MusicTab(ui) } } }
                fun seen() = ids.filter { onAllNodesWithText("Placed $it", substring = true).fetchSemanticsNodes().isNotEmpty() }
                waitUntil(timeoutMillis = 10_000) { seen().isNotEmpty() }
                onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(150); waitForIdle()
                val was = seen()
                assertTrue("scrolled down: $was", was.isNotEmpty() && was.first() > "place-200")
                there = false; waitForIdle(); there = true; waitForIdle()
                waitUntil(timeoutMillis = 10_000) { seen().isNotEmpty() }
                assertEquals(was, seen())
            }
        } finally { Harness.ui { ids.forEach { Music.lib.items.remove(it) }; Music.musicVersion++ } }
    }
}
