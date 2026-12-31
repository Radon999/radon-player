package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.LocalSearched
import org.omarchy.music.ui.MusicTab
import org.omarchy.music.ui.OmarchyTheme
import org.omarchy.music.ui.Ui

/** (a try, not for keeping) which open menu never finishes drawing on Windows */
@OptIn(ExperimentalTestApi::class)
class MenuOnWindowsTest {
    private class Made(val title: String, val artist: String, val album: String, val plays: Int)
    private val made = listOf(Made("Quillow Left", "Ambervane", "Marrow Lane", 2), Made("Such a Quillow", "Brindlewood Choir", "Low Tide", 1),
        Made("Graves Whistle", "Quillow But Kites", "Night Ferry", 7), Made("Hostel", "Quillow But Kites", "Night Ferry", 5), Made("Unfound", "Ostrel Vane", "Elsewhere", 9))
    private fun go(name: String, shots: Boolean, tap: Boolean, theme: Boolean = false, last: Boolean = false, view: String = RadonPlays.VIEW, sort: String = "plays", read: Boolean = false) {
        Harness.ctx
        val out = File(System.getProperty("user.dir"), "build/menu-$name.txt").apply { parentFile.mkdirs(); writeText("") }
        val t0 = System.currentTimeMillis()
        fun say(s: String) = out.appendText("$name ${System.currentTimeMillis() - t0} ms: $s\n")
        val dog = Thread {
            try { Thread.sleep(40_000) } catch (e: InterruptedException) { return@Thread }
            say("NOT DONE")
            val edt = Thread.getAllStackTraces().keys.first { it.name.startsWith("AWT-EventQueue") }
            val seen = HashMap<String, Int>()
            repeat(200) { seen.merge(edt.stackTrace.take(3).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName }, 1, Int::plus); Thread.sleep(20) }
            seen.entries.sortedByDescending { it.value }.take(12).forEach { say("${it.value}x ${it.key}") }
            Runtime.getRuntime().halt(3)
        }.apply { isDaemon = true; start() }
        if (read) Harness.foldersRead()
        val mine = Harness.files("menuwin", 5).mapIndexed { i, t -> made[i].let { t.copy(title = it.title, artist = it.artist, album = it.album, duration = 200.0) } }
        Harness.ui { Music.local.files = Music.local.files + mine; mine.forEachIndexed { i, t -> repeat(made[i].plays) { Music.plays.add(t) } }; Music.musicVersion++; MostPlayed.enter(if (view == RadonPlays.VIEW) view else "top"); Music.tabSorts["music-$view"] = sort }
        runComposeUiTest {
            val ui = Ui().apply { tab = "music"; musicView = view; filter = "quillo" }
            @Composable fun inside() = CompositionLocalProvider(LocalSearched provides ui) { Box(Modifier.size(900.dp, 900.dp).background(C.bg)) { MusicTab(ui) } }
            setContent { if (theme) OmarchyTheme { inside() } else inside() }
            fun order() = made.map { it.title }.mapNotNull { n -> onAllNodesWithText(n).fetchSemanticsNodes().firstOrNull()?.let { n to it.boundsInRoot.top } }.sortedBy { it.second }.map { it.first }
            waitUntil(timeoutMillis = 8000) { order().size == 4 }; say("shown ${order()}")
            fun shot(w: String) { val r = onAllNodes(isRoot()); val n = r.fetchSemanticsNodes().size
                for (k in (if (last) listOf(n - 1) else listOf(n - 1, 0))) { r[k].captureToImage(); say("$w picture of root $k of $n") } }
            if (shots) shot("before:")
            if (tap) onNodeWithText("Sort:", substring = true).performClick() else ui.searchSorted = true
            say("tapped"); waitForIdle(); say("idle")
            repeat(20) { val o = order(); if (it % 2 == 0) say("order $o files ${Music.local.files.size} mine ${mine.count { m -> Music.local.files.any { f -> f.id == m.id } }} v${Music.musicVersion} plays ${mine.map { m -> Music.plays.items.values.filter { e -> e.track.title == m.title }.map { e -> e.plays } }} made ${RadonPlays.made?.lists?.get("all")?.songs?.map { x -> x.title.take(3) + x.plays }} busy ${RadonPlays.busy}") ; Thread.sleep(50) }
            if (shots) shot("after:")
            say("DONE")
        }
        dog.interrupt()
    }
    @Test fun plays() = go("plays", false, true)
    @Test fun playsRead() = go("playsRead", false, true, read = true)
    @Test fun least() = go("least", false, true, sort = "plays-least")
    @Test fun all() = go("all", false, true, view = "all", sort = "title")
    @Test fun allNoMenu() = go("allNoMenu", false, false, view = "all", sort = "title")
}
