package org.omarchy.music

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.*
import java.io.File

/** (The owner's, 30 Dec 2026) "All of these menus should operate the same… there should always be the 3-dot button to favorite, etc." */
@OptIn(ExperimentalTestApi::class)
class MenusSameTest {
    private val dots = "\u22EF"
    private fun names(kind: String, key: String, making: Boolean = false) = Favs.rowMenu(kind, key, key, making).map { it.first }

    @Test fun everyMenuOfAKindSaysWhichKindItIs() {
        // a menu that sorts its choices by a kind's favourites names the kind: ⋯ comes with it
        val from = File(System.getProperty("user.dir"), "../core/common/org/omarchy/music"); assertTrue("$from", from.isDirectory)
        var seen = 0; val without = ArrayList<String>()
        from.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val s = f.readText(); var at = s.indexOf("ChoicePill(")
            while (at >= 0) {
                var depth = 0; var i = s.indexOf('(', at)
                while (i < s.length) { if (s[i] == '(') depth++ else if (s[i] == ')' && --depth == 0) break; i++ }
                val call = s.substring(at, minOf(i + 1, s.length))
                if ("Favs.sorted(" in call) { seen++; if (!Regex("\\b(favKind|kind) = ").containsMatchIn(call)) without += "${f.name}:${s.take(at).count { it == '\n' } + 1}" }
                at = s.indexOf("ChoicePill(", at + 5)
            }
        }
        assertEquals("menus with no ⋯", emptyList<String>(), without); assertTrue("$seen menus", seen >= 30)
    }

    @Test fun eachChoiceHasTheSameOptions() {
        Harness.ctx
        Harness.ui {
            val vis = Vis.BOTTOM_STYLES.map { it.first }.first { Favs.choice(it) && it != "slim" }
            for ((kind, key) in listOf(Favs.VIS to vis, Favs.VIS_COLOURS to "fire", Favs.EFFECTS to "rain", Favs.LOOKS to Looks.ALL.first().first)) {
                val all = names(kind, key)
                for (what in listOf("Copy code", "Hide")) assertTrue("$kind $key: $all", what in all)
                assertTrue("$kind $key: $all", all.any { it.contains("avourite") })
                // inside a maker: nothing that would leave what is being made
                assertEquals(setOf("Copy code", "Hide"), names(kind, key, true).filter { !it.contains("avourite") }.toSet())
            }
            // the rows that aren't choices have none
            for (none in listOf("", "off", CoverSceneRules.NONE, WidgetVisRules.TAB, TimeOfDayRules.list("a"))) assertEquals(none, emptyList<String>(), names(Favs.VIS, none))
        }
    }

    // (no moving pictures here: they never stand still, and waitForIdle waits until everything does, which held the checks up for good)
    /** The menu opened, ⋯ tapped on the first choice, Favourite tapped: it is a favourite, and nothing was put on. */
    private fun works(name: String, kind: String, options: List<Pair<String, String>>, menu: @Composable (List<Pair<String, String>>, (String) -> Unit) -> Unit) {
        Harness.ctx
        val had = Prefs.text(kind); val hidden = Hidden.of(kind)
        try {
            Harness.ui { Prefs.setText(kind, ""); Hidden.showAll(kind) }
            var put = 0
            runComposeUiTest {
                setContent { menu(options) { put++ } }; waitForIdle()
                fun shot(n: String) { val roots = onAllNodes(isRoot()); val last = roots.fetchSemanticsNodes().indices.last()
                    File("build").mkdirs(); javax.imageio.ImageIO.write(roots[last].captureToImage().toAwtImage(), "png", File("build/card-yourlook-zmenu-$n.png")) }
                onAllNodesWithText("\u25BE", substring = true)[0].performClick(); waitForIdle()
                assertTrue("$name: ⋯ on its choices", onAllNodesWithText(dots).fetchSemanticsNodes().isNotEmpty())
                shot(name)
                onAllNodesWithText(dots)[0].performClick(); waitForIdle()
                for (what in listOf("Select", "★ Favourite", "Copy code", "Hide")) onAllNodesWithText(what).assertCountEquals(1)
                shot("$name-dots")
                onNodeWithText("★ Favourite").performClick(); waitForIdle()
                assertEquals("$name: one favourite", 1, Favs.of(kind).size)
                assertEquals("$name: nothing put on", 0, put)
            }
        } finally { Harness.ui { Prefs.setText(kind, had); if (hidden.isNotEmpty()) Hidden.hide(kind, hidden, emptySet()) } }
    }

    @Test fun alongTheBottom() = works("bottom", Favs.VIS, Vis.BOTTOM_STYLES) { o, put ->
        ChoicePill(o, o.last { Favs.choice(it.first) }.first, group = { MenuGroups.vis(it) }, favKind = Favs.VIS) { put(it) } }

    @Test fun inTheMiddle() = works("middle", Favs.VIS, Vis.MIDDLE_STYLES) { o, put ->
        ChoicePill(o, o.last { Favs.choice(it.first) }.first, group = { MenuGroups.vis(it) }, favKind = Favs.VIS) { put(it) } }

    @Test fun eachVisualizersColour() = works("colour", Favs.VIS_COLOURS, listOf("" to "As it comes") + VIS_COLORS) { o, put ->
        ChoicePill(o, VIS_COLORS.first().first, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, kind = Favs.VIS_COLOURS) { put(it) } }
}
