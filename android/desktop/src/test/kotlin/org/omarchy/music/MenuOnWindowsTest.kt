package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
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
import org.omarchy.music.ui.SortMenu
import org.omarchy.music.ui.Ui

/** (a try, not for keeping) which open menu never finishes drawing on Windows */
@OptIn(ExperimentalTestApi::class)
class MenuOnWindowsTest {
    private fun go(name: String, searching: Boolean, theme: Boolean, page: Boolean) {
        Harness.ctx
        val out = File(System.getProperty("user.dir"), "build/menu-$name.txt").apply { parentFile.mkdirs(); writeText("") }
        val t0 = System.currentTimeMillis()
        fun say(s: String) = out.appendText("$name ${System.currentTimeMillis() - t0} ms: $s\n")
        val dog = Thread {
            Thread.sleep(40_000); say("NOT DONE")
            val edt = Thread.getAllStackTraces().keys.first { it.name.startsWith("AWT-EventQueue") }
            val seen = HashMap<String, Int>()
            repeat(200) { seen.merge(edt.stackTrace.take(3).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName }, 1, Int::plus); Thread.sleep(20) }
            seen.entries.sortedByDescending { it.value }.take(12).forEach { say("${it.value}x ${it.key}") }
            Runtime.getRuntime().halt(3)
        }.apply { isDaemon = true; start() }
        val mine = Harness.files("menuwin", 5).mapIndexed { i, t -> t.copy(title = "Quillow $i", artist = "Ambervane", album = "Low Tide", duration = 200.0) }
        Harness.ui { Music.local.files = Music.local.files + mine; mine.forEach { Music.plays.add(it) }; Music.musicVersion++; MostPlayed.enter(RadonPlays.VIEW); Music.tabSorts["music-" + RadonPlays.VIEW] = "plays" }
        runComposeUiTest {
            val ui = Ui().apply { tab = "music"; musicView = RadonPlays.VIEW; filter = if (searching) "quillo" else null }
            @Composable fun inside() = CompositionLocalProvider(LocalSearched provides ui) { Box(Modifier.size(900.dp, 900.dp).background(C.bg)) {
                if (page) MusicTab(ui) else SortMenu("music-" + ui.musicView, listOf("title", "artist", "album", "added", "plays", "recent", "length", "year", "genre"), "plays") } }
            setContent { if (theme) OmarchyTheme { inside() } else inside() }
            waitForIdle(); say("shown")
            onNodeWithText("Sort:", substring = true).performClick(); say("tapped")
            repeat(5) { waitForIdle(); say("still $it"); Thread.sleep(200) }
            onNodeWithText("Genre", substring = true).assertExists(); say("DONE, the menu is open")
        }
        dog.interrupt()
    }
    @Test fun searchingPage() = go("searchingPage", true, false, true)
    @Test fun usualPage() = go("usualPage", false, false, true)
    @Test fun searchingAlone() = go("searchingAlone", true, false, false)
    @Test fun usualAlone() = go("usualAlone", false, false, false)
    @Test fun searchingThemed() = go("searchingThemed", true, true, true)
}
