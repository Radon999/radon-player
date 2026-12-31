package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.LocalSearched
import org.omarchy.music.ui.MusicTab
import org.omarchy.music.ui.Ui

/** (31 Dec 2026, the owner's) A list's search starts with the most relevant first and Sort grey; a tap on Sort sorts what was
 *  found by the list's Sort and opens the menu, with Most relevant at its top to go back to (build/shown-search-*.png). */
@OptIn(ExperimentalTestApi::class)
class SearchThenSortTest {
    // (what's typed is in the titles of the first two, in the artist's name of the next two, and nowhere in the last)
    private class Made(val title: String, val artist: String, val album: String, val plays: Int)
    private val made = listOf(Made("Quillow Left", "Ambervane", "Marrow Lane", 2), Made("Such a Quillow", "Brindlewood Choir", "Low Tide", 1),
        Made("Graves Whistle", "Quillow But Kites", "Night Ferry", 7), Made("Hostel", "Quillow But Kites", "Night Ferry", 5), Made("Unfound", "Ostrel Vane", "Elsewhere", 9))
    private val byPlays = listOf("Graves Whistle", "Hostel", "Quillow Left", "Such a Quillow")

    private fun ComposeUiTest.inOrder(names: List<String>): List<String> = names.mapNotNull { n ->
        onAllNodesWithText(n).fetchSemanticsNodes().firstOrNull()?.let { n to it.boundsInRoot } }
        .sortedWith(compareBy({ it.second.top }, { it.second.left })).map { it.first }   // (a grid: along each row)

    private val relevant = listOf("Quillow Left", "Such a Quillow", "Graves Whistle", "Hostel")   // the names first; as many plays or more first among equals

    private fun shot(test: ComposeUiTest, name: String) = with(test) {
        val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        onAllNodes(isRoot()).let { r -> javax.imageio.ImageIO.write(r[r.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage(), "png", File(out, "shown-$name-menu.png"))
            javax.imageio.ImageIO.write(r[0].captureToImage().toAwtImage(), "png", File(out, "shown-$name.png")) }
    }

    private val out = File(System.getProperty("user.dir"), "build/menu-real.txt")
    private val t0 = System.currentTimeMillis()
    private fun say(x: String) { out.parentFile.mkdirs(); out.appendText("real ${System.currentTimeMillis() - t0} ms: $x\n") }
    @Test fun mostRelevantFirstThenAsSorted() {
        Harness.ctx
        System.getenv("LATE")?.takeIf { it.isNotEmpty() }?.let { Thread.sleep(it.toLong()) }
        Thread {
            Thread.sleep(45_000); say("NOT DONE")
            val seen = java.util.concurrent.ConcurrentHashMap<String, Int>()
            androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { ch, _ -> ch.forEach { seen.merge(it.javaClass.simpleName + " " + runCatching { it.toString().take(160) }.getOrDefault("?").replace(Regex("@[0-9a-f]+|-?[0-9]+\\.[0-9E-]+"), "#"), 1, Int::plus) } }
            val stacks = HashMap<String, Int>()
            val edt = Thread.getAllStackTraces().keys.first { it.name.startsWith("AWT-EventQueue") }
            repeat(300) { edt.stackTrace.filter { it.className.startsWith("androidx.compose") || it.className.startsWith("org.omarchy") || it.className.startsWith("org.jetbrains") }.take(2).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName }.let { stacks.merge(it, 1, Int::plus) }; Thread.sleep(20) }
            seen.entries.sortedByDescending { it.value }.take(25).forEach { say("changed ${it.value}x ${it.key}") }
            stacks.entries.sortedByDescending { it.value }.take(10).forEach { say("${it.value}x ${it.key}") }
            Runtime.getRuntime().halt(3)
        }.apply { isDaemon = true; start() }
        val had = Music.local.files; val sorts = HashMap(Music.tabSorts); val counted = HashMap(Music.plays.items)
        val mine = Harness.files("sorthold", made.size).mapIndexed { i, t -> made[i].let { t.copy(title = it.title, artist = it.artist, album = it.album, duration = 200.0) } }
        // (Radon Player History: the same list as All plays, which has its buttons only with Last.fm or an import connected)
        val names = made.map { it.title }
        try {
            Harness.ui { Music.local.files = had + mine; mine.forEachIndexed { i, t -> repeat(made[i].plays) { Music.plays.add(t) } }; Music.musicVersion++ }
            for ((view, sort, sorted) in listOf(Triple(RadonPlays.VIEW, "plays", byPlays), Triple(RadonPlays.VIEW, "plays-least", byPlays.reversed()), Triple("all", "title", byPlays.sorted()))) {
                Harness.ui { MostPlayed.enter(if (view == RadonPlays.VIEW) view else "top"); Music.tabSorts["music-$view"] = sort }
                runComposeUiTest {
                    val ui = Ui().apply { tab = "music"; musicView = view; filter = "quillo" }
                    setContent { CompositionLocalProvider(LocalSearched provides ui) { Box(Modifier.size(900.dp, 900.dp).background(C.bg)) { MusicTab(ui) } } }
                    say("== $view $sort v${Music.musicVersion}")
                    fun expect(what: String, order: List<String>) {
                        say("expect $what")
                        var n = 0
                        runCatching { waitUntil(timeoutMillis = 8000) { val o = inOrder(names); if (n++ % 10 == 0) say("  look $n: $o v${Music.musicVersion}"); o == order } }.onFailure { say("  gave up: ${it.message}") }
                        assertEquals("$view by $sort: $what", order, inOrder(names))
                    }
                    if (sort == "plays-least") { waitUntil(timeoutMillis = 8000) { inOrder(names).size == 4 }; assertEquals(relevant.take(2).toSet(), inOrder(names).take(2).toSet()) }
                    else if (view == "all") { waitUntil(timeoutMillis = 8000) { inOrder(names).size == 4 }; assertEquals(relevant.take(2).toSet(), inOrder(names).take(2).toSet()) }
                    else expect("a search starts with the most relevant", relevant)
                    onNodeWithText("Most relevant", substring = true).assertExists()
                    if (view == RadonPlays.VIEW && sort == "plays") shot(this, "search-relevant")
                    // Sort tapped: sorted at once, and its menu open
                    onNodeWithText("Sort: Most relevant", substring = true).performClick(); waitForIdle()
                    expect("Sort tapped", sorted)
                    onNodeWithText("Sort: Most relevant", substring = true).assertDoesNotExist()
                    onNodeWithText("Recently added", substring = true).assertExists()
                    if (view == RadonPlays.VIEW && sort == "plays") shot(this, "search-sorted")
                    // …with Most relevant in it, to go back
                    onNodeWithText("Most relevant", substring = true).performClick(); waitForIdle()
                    onNodeWithText("Sort: Most relevant", substring = true).assertExists()
                    assertEquals(relevant.take(2).toSet(), inOrder(names).take(2).toSet())
                    // sorted, then the search closed: the list has its own Sort, and the next search starts on Most relevant
                    ui.searchSorted = true; ui.filter = null; waitForIdle()
                    onNodeWithText("Most relevant", substring = true).assertDoesNotExist()
                    ui.filter = "quillo"; waitForIdle()
                    onNodeWithText("Sort: Most relevant", substring = true).assertExists()
                    assertEquals("the Sort picked for the list is as it was", sort, Music.tabSorts["music-$view"])
                }
            }
        } finally {
            Harness.ui { Music.local.files = had; Music.plays.items.clear(); Music.plays.items.putAll(counted)
                Music.tabSorts.clear(); Music.tabSorts.putAll(sorts); MostPlayed.enter("top"); Music.musicVersion++ }
        }
    }

    /** Further in and Back: what was typed is there again, sorted as it was; a place come to anew starts on Most relevant. */
    @Test fun backKeepsHowItWasSorted() {
        Harness.ctx
        val ui = Ui().apply { filterPlace = "a"; filter = "quillo"; searchSorted = true }
        ui.leaveSearch(); ui.comeToSearch("b"); ui.filterPlace = "b"
        assertEquals(null, ui.filter); assertFalse(ui.searchSorted)
        ui.filter = "kites"; assertFalse(ui.searchSorted)
        ui.leaveSearch(); ui.comeToSearch("a"); ui.filterPlace = "a"
        assertEquals("quillo", ui.filter); assertTrue(ui.searchSorted)
        ui.filter = ""; assertFalse("emptied: the next one starts afresh", ui.searchSorted)
    }
}
