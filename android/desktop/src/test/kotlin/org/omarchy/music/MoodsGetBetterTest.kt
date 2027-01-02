package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.omarchy.music.ui.MOODS_GET_BETTER
import org.omarchy.music.ui.MoodsGetBetterRow

/** (9.2.13, the owner's) The ⓘ of How the moods get better: how much the app had right already, and which songs
 *  (build/shown-better-*.png). */
@OptIn(ExperimentalTestApi::class)
class MoodsGetBetterTest {
    private fun e(n: String, had: List<String>, right: Boolean, should: List<String> = emptyList()) =
        MoodExampleRules.Example(n, "Ambervane", had, right, should, System.currentTimeMillis(), album = "Low Tide", length = 200)

    @Test fun theRatioAndTheSongs() {
        Harness.ctx
        val had = Prefs.text(MoodExampleRules.PREF)
        try {
            Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add("", listOf(e("Marrow Lane", listOf("Happy", "Groovy"), true),
                e("Glass Harbour", listOf("Calm"), false, listOf("Energetic")), e("Paper Comet", listOf("Happy", "Energetic"), false, listOf("Bittersweet", "Energetic")))))
            runComposeUiTest {
                setContent { CompositionLocalProvider(LocalDensity provides Density(1f)) { Box(Modifier.size(411.dp, 760.dp).background(Color(0xFF181818))) { MoodsGetBetterRow(MOODS_GET_BETTER) } } }
                fun shot(name: String) { waitForIdle(); javax.imageio.ImageIO.write(onAllNodes(isDialog()).onLast().captureToImage().toAwtImage(), "png",
                    File(File(System.getProperty("user.dir"), "build").apply { mkdirs() }, "shown-better-$name.png")) }
                onNode(androidx.compose.ui.test.hasClickAction()).performClick(); waitForIdle()
                val s = MoodExampleRules.score(MoodExamples.base())
                onNodeWithText("The app already had %,d of %,d right: %d%%".format(s.right, s.all, s.percent)).assertExists()
                shot("base")
                onNodeWithText("Your mood examples · 3").performClick(); waitForIdle()
                onNodeWithText("The app already had 1 of 3 right: 33%").assertExists()
                shot("yours")
                onNodeWithText("Changed · 2").performClick(); waitForIdle()
                assertEquals("only the changed ones", 0, onAllNodesWithText("Marrow Lane", substring = true).fetchSemanticsNodes().size)
                onNode(hasText("The app said Calm → changed to Energetic", substring = true)).assertExists()
                shot("changed")
                onNodeWithText("Right already · 1").performClick(); waitForIdle()
                onNode(hasText("Right already: Happy, Groovy", substring = true)).assertExists()
                assertEquals(0, onAllNodesWithText("Glass Harbour", substring = true).fetchSemanticsNodes().size)
                onNodeWithText("Latest test results").performClick(); waitForIdle()
                onNode(hasText("tested only on mood examples: 1,194 songs", substring = true)).assertExists()
                shot("results")
                val list = onAllNodes(hasScrollToNodeAction()).onLast()
                for (m in MoodTestRules.latest.moods) { list.performScrollToNode(hasText(MoodTestRules.line(m)))
                    onNode(hasText(m.mood) and hasText("${MoodTestRules.whole(m.now.score)}%") and hasText(MoodTestRules.line(m))).assertExists()
                    if (m.mood == "Calm") shot("results-moods") }
                list.performScrollToNode(hasText("None right · 42")); onNodeWithText("None right · 42").performClick(); waitForIdle()
                list.performScrollToNode(hasText("The scan said", substring = true)); list.performTouchInput { swipeUp() }; shot("results-songs")
            }
        } finally { Prefs.setText(MoodExampleRules.PREF, had) }
    }
}
