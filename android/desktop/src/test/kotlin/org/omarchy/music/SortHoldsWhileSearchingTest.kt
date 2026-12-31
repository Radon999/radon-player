package org.omarchy.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.omarchy.music.ui.AlbumsTab
import org.omarchy.music.ui.MusicTab
import org.omarchy.music.ui.Ui

/** (31 Dec 2026, the owner's: All plays by Most played, with something typed, had a song of 1 play above one of 67) A list's
 *  search leaves out what doesn't fit and keeps the order its Sort says: names that fit best aren't put first. */
@OptIn(ExperimentalTestApi::class)
class SortHoldsWhileSearchingTest {
    // (what's typed is in the titles of the first two, in the artist's name of the next two, and nowhere in the last)
    private class Made(val title: String, val artist: String, val album: String, val plays: Int)
    private val made = listOf(Made("Quillow Left", "Ambervane", "Marrow Lane", 2), Made("Such a Quillow", "Brindlewood Choir", "Low Tide", 1),
        Made("Graves Whistle", "Quillow But Kites", "Night Ferry", 7), Made("Hostel", "Quillow But Kites", "Night Ferry", 5), Made("Unfound", "Ostrel Vane", "Elsewhere", 9))
    private val byPlays = listOf("Graves Whistle", "Hostel", "Quillow Left", "Such a Quillow")

    private fun ComposeUiTest.inOrder(names: List<String>): List<String> = names.mapNotNull { n ->
        onAllNodesWithText(n).fetchSemanticsNodes().firstOrNull()?.let { n to it.boundsInRoot } }
        .sortedWith(compareBy({ it.second.top }, { it.second.left })).map { it.first }   // (a grid: along each row)

    @Test fun whatIsTypedNeverChangesTheOrder() {
        Harness.ctx
        val had = Music.local.files; val sorts = HashMap(Music.tabSorts); val counted = HashMap(Music.plays.items)
        val mine = Harness.files("sorthold", made.size).mapIndexed { i, t -> made[i].let { t.copy(title = it.title, artist = it.artist, album = it.album, duration = 200.0) } }
        try {
            Harness.ui { Music.local.files = had + mine; mine.forEachIndexed { i, t -> repeat(made[i].plays) { Music.plays.add(t) } }; Music.musicVersion++ }
            fun shown(view: String, sort: String, expected: List<String>) {
                Harness.ui { MostPlayed.enter(if (view in setOf("top", "allplays")) view else "top"); Music.tabSorts["music-$view"] = sort }
                runComposeUiTest {
                    val ui = Ui().apply { tab = "music"; musicView = view; filter = "quillo" }
                    setContent { Box(Modifier.size(900.dp, 1400.dp)) { MusicTab(ui) } }
                    val names = made.map { it.title }
                    runCatching { waitUntil(timeoutMillis = 8000) { inOrder(names) == expected } }
                    assertEquals("$view by $sort", expected, inOrder(names))
                }
            }
            shown("allplays", "plays", byPlays); shown("allplays", "plays-least", byPlays.reversed()); shown("allplays", "title-desc", byPlays.sortedDescending())
            shown("top", "plays", byPlays); shown("all", "plays", byPlays); shown("all", "title", byPlays.sorted())
            // Albums: the same (by Name, Z to A)
            Harness.ui { Music.tabSorts["albums"] = "name-desc" }
            runComposeUiTest {
                val ui = Ui().apply { tab = "music"; musicView = "albums"; filter = "e" }
                setContent { Box(Modifier.size(900.dp, 1400.dp)) { AlbumsTab(ui) } }
                val names = listOf("Night Ferry", "Marrow Lane", "Low Tide", "Elsewhere")
                runCatching { waitUntil(timeoutMillis = 8000) { inOrder(names).size == 4 } }
                assertEquals(names, inOrder(names))
            }
        } finally {
            Harness.ui { Music.local.files = had; Music.plays.items.clear(); Music.plays.items.putAll(counted)
                Music.tabSorts.clear(); Music.tabSorts.putAll(sorts); MostPlayed.enter("top"); Music.musicVersion++ }
        }
    }
}
