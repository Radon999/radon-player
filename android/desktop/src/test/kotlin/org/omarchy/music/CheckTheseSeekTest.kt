package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.MoodsCheck
import org.omarchy.music.ui.Ui

/** (1 Jan 2027, the owner's) Check these has its seek bar under the song that plays, on this device and, with Play on on, on
 *  the PC, which plays its own copy of it (build/shown-check-seek-*.png). */
@OptIn(ExperimentalTestApi::class)
class CheckTheseSeekTest {
    private val songs = listOf("Marrow Lane", "Glass Harbour", "Paper Comet").mapIndexed { i, n ->
        Track("checkseek-$i", "file", n, "Ambervane", "Low Tide", 200.0 + i, file = "/music/checkseek-$i.flac") }
    private val list = songs.map { it to Moods.Judged(listOf("Bittersweet" to 0.6, "Groovy" to 0.5), 0.3, 0.0, false, true) }

    private fun seen(name: String, song: Int, at: Float) = runComposeUiTest {
        setContent { CompositionLocalProvider(LocalDensity provides Density(1.2f)) { Box(Modifier.width(411.dp).background(Color(0xFF181818))) { Column { MoodsCheck(Ui(), list) } } } }
        onNodeWithText("Check these (3)").performClick(); waitForIdle()
        val bars = onAllNodes(SemanticsMatcher("a seek bar") { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null }).fetchSemanticsNodes()
        assertEquals("$name: one seek bar", 1, bars.size)
        assertEquals(at, bars[0].config[SemanticsProperties.ProgressBarRangeInfo].current, 0.5f)
        val top = bars[0].boundsInRoot.top
        fun titleAt(i: Int) = onNodeWithText("${songs[i].title} · Ambervane").fetchSemanticsNode().boundsInRoot.top
        assertTrue("$name: under its song", top > titleAt(song) && (song == songs.lastIndex || top < titleAt(song + 1)))
        assertEquals("$name: its row says Pause", 1, onAllNodesWithText("❚❚ Pause").fetchSemanticsNodes().size)
        javax.imageio.ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(File(System.getProperty("user.dir"), "build").apply { mkdirs() }, "shown-check-seek-$name.png"))
    }

    @Test fun playingHere() {
        Harness.ctx
        val q = PlaybackCore.queue; val i = PlaybackCore.index; val p = Music.paused; val at = Music.position; val len = Music.duration
        val choose = Moods.appChooses
        try {
            Harness.ui { Moods.setAppChooses(false); PlaybackCore.queue = songs; PlaybackCore.index = 1; Music.paused = false; Music.position = 60.0; Music.duration = 201.0 }
            seen("here", 1, 60f)
        } finally { Harness.ui { Moods.setAppChooses(choose); PlaybackCore.queue = q; PlaybackCore.index = i; Music.paused = p; Music.position = at; Music.duration = len } }
    }

    @Test fun playingOnThePc() {
        val c = Harness.ctx
        val choose = Moods.appChooses
        val pcs = songs[0].copy(id = "ph77", file = "http://127.0.0.1:1/song/77")
        try {
            Harness.ui { Moods.setAppChooses(false)
                Remote.forTest(File(c.filesDir, "remote-seek-test.json"), Remote.Status(pcs, false, 90.0, 200.0, queue = listOf(pcs), index = 0)) }
            seen("pc", 0, 90f)
        } finally { Harness.ui { Remote.forget(); Moods.setAppChooses(choose) } }
    }
}
