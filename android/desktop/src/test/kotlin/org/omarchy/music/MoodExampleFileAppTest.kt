package org.omarchy.music

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.MoodExamplesBackupDialog
import org.omarchy.music.ui.MoodExamplesInfoDialog
import org.omarchy.music.ui.MoodExamplesRow
import java.io.File
import org.omarchy.music.MoodExampleFileRules as F

/** (9.1.8, the owner's) In the app itself: mood examples backed up to a file, and restored from it. */
class MoodExampleFileAppTest {
    private val rules = MoodExampleRules
    private val keys = listOf(MoodExampleRules.PREF, MoodExampleRules.MOVED, "mood_examples_live")

    @Test fun backedUpLostAndRestored() {
        Harness.foldersRead()
        val had = keys.map { Prefs.text(it) }; val files = Music.local.files
        val song = Track("mood-file-a", "file", "Backed Song", "Mood File Band", "An Album", 200.0, file = "/mood-file-test/a.flac")
        val mine = rules.of(song, listOf("Sad"), false, listOf("Happy"), 20)
        val moved = MoodExampleRules.Example("Moved By Hand", "File Band", listOf("Calm"), true, at = 10)
        val both = File.createTempFile("mood-both", ".json"); val only = File.createTempFile("mood-only", ".json")
        try {
            Harness.ui { Music.local.files = files + song; Music.musicVersion++ }
            Prefs.setText(MoodExampleRules.PREF, rules.line(mine)); Prefs.setText(MoodExampleRules.MOVED, rules.line(moved)); Prefs.setText("mood_examples_live", "")
            both.writeText("x".repeat(3_000_000)); only.writeText("old")   // (an older, longer file is replaced whole)
            assertEquals(rules.all(MoodExamplesShipped.TEXT).size, MoodExamples.backUp(both.path, true).base.size)
            MoodExamples.backUp(only.path, false)
            assertEquals(F.Held(listOf(mine), listOf(moved), rules.all(MoodExamplesShipped.TEXT)), F.read(both.readText()))
            assertEquals("only yours", F.Held(listOf(mine), listOf(moved)), F.read(only.readText()))
            // the app's own file is one too, with the base app's; what Copy for Claude copies isn't made longer by them
            val copied = MoodExamples.saveForClaude()
            assertEquals(F.read(both.readText()), F.read(MoodExamples.file.readText())); assertTrue("base_app" !in copied && "\"own\"" !in copied)

            assertTrue(MoodExamples.restore(both.path).startsWith("Everything"))
            for (f in listOf(only, both)) {
                keys.forEach { Prefs.setText(it, "") }; Harness.ui { MoodExamples.touched() }
                assertEquals(null, MoodExamples.moodsOf(song))
                assertEquals("Restored: 2 mood examples from the backup were new here", MoodExamples.restore(f.path))
                assertEquals(listOf(mine), MoodExamples.own()); assertEquals(listOf("Happy"), MoodExamples.moodsOf(song))
                assertTrue(moved in MoodExamples.base())
            }
            only.writeText("not one"); assertEquals(F.NOT_ONE, MoodExamples.restore(only.path)); assertEquals(listOf(mine), MoodExamples.own())
        } finally {
            both.delete(); only.delete(); keys.zip(had).forEach { (k, v) -> Prefs.setText(k, v) }
            Harness.ui { MoodExamples.touched(); Music.local.files = files; Music.musicVersion++ }
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun picture(name: String, click: String? = null, content: @Composable () -> Unit) = runComposeUiTest {
        setContent(content); waitForIdle()
        click?.let { onNodeWithText(it).performClick(); waitForIdle() }
        val roots = onAllNodes(isRoot()); val last = roots.fetchSemanticsNodes().indices.last()
        File("build").mkdirs(); javax.imageio.ImageIO.write(roots[last].captureToImage().toAwtImage(), "png", File("build/shown-$name.png"))
    }

    @Test fun howItLooks() {
        val had = Prefs.text(MoodExampleRules.PREF)
        try {
            Prefs.setText(MoodExampleRules.PREF, rules.line(MoodExampleRules.Example("One", "Band", listOf("Calm"), true, at = 9)))
            Harness.ui { MoodExamples.touched() }
            picture("examples-row") { MoodExamplesRow() }
            picture("examples-info-pc") { MoodExamplesInfoDialog("C:\\Users\\You\\AppData\\Roaming\\Radon Player\\mood-examples.json", false) {} }
            picture("examples-info-phone") { MoodExamplesInfoDialog("/data/user/0/org.omarchy.music.next/files/mood-examples.json", true) {} }
            var all: Boolean? = null
            picture("examples-backup") { MoodExamplesBackupDialog({}) { all = it } }
            picture("examples-backup-tapped", F.MINE) { MoodExamplesBackupDialog({}) { all = it } }; assertEquals(false, all)
            picture("examples-backup-tapped", F.BOTH) { MoodExamplesBackupDialog({}) { all = it } }; assertEquals(true, all)
        } finally { Prefs.setText(MoodExampleRules.PREF, had); Harness.ui { MoodExamples.touched() } }
    }
}
