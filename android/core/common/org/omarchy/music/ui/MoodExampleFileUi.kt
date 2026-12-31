package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.omarchy.music.MoodExampleFileRules as F
import org.omarchy.music.MoodExampleRules
import org.omarchy.music.MoodExamples
import org.omarchy.music.Music
import org.omarchy.music.Sync
import org.omarchy.music.platformName

/** (9.1.8, the owner's) The ⓘ of Your mood examples: where their file is on this device, to back it up yourself. */
@Composable
internal fun MoodExamplesInfo() {
    var asked by remember { mutableStateOf(false) }
    InfoDot(false, "Your mood examples") { asked = true }
    if (asked) MoodExamplesInfoDialog(MoodExamples.file.absolutePath, platformName == "android") { asked = false }
}

@Composable
internal fun MoodExamplesInfoDialog(path: String, onPhone: Boolean, close: () -> Unit) {
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Your mood examples", style = T.head) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(F.ABOUT, style = T.body)
                SelectionContainer { Text(path, style = T.body.copy(color = C.accent), modifier = Modifier.fillMaxWidth().clip(R.card).background(C.card).padding(10.dp)) }
                if (!onPhone) Pill("Copy the path", quiet = true) { copyText("mood-examples.json", path); Music.toast("The file's path is copied") }
                Text(F.about(onPhone), style = T.body)
            }
        },
        confirmButton = { TextButton(close) { Text("Close", color = C.accent) } })
}

/** (9.1.8, the owner's) Back up examples… (asks: only yours, or the base app's too) and Restore examples…. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun MoodExamplesBackup() {
    var asking by remember { mutableStateOf(false) }
    var withBase by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val save = rememberSaveFile("application/json") { uri ->
        if (uri != null) { busy = true; Music.bg({ MoodExamples.backUp(uri, withBase) }) { h, err ->
            busy = false
            Music.toast(if (h == null) "Couldn't back up the mood examples: ${err?.message?.take(100)}" else F.backedUp(h))
        } }
    }
    val open = rememberOpenFile { uri ->
        if (uri != null) { busy = true; Music.bg({ MoodExamples.restore(uri) }) { said, err ->
            busy = false
            Music.toast(said ?: "Couldn't restore the mood examples: ${err?.message?.take(100)}")
        } }
    }
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (busy) Text("Working on the mood examples…", style = T.sub)
        else {
            Pill(F.BACK_UP, quiet = true) { asking = true }
            Pill(F.RESTORE, quiet = true) {
                if (Sync.busy != null) Music.toast("A sync is going: restore them when it's done")
                else open.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
            }
        }
    }
    if (asking) MoodExamplesBackupDialog({ asking = false }) { all ->
        asking = false; withBase = all
        save.launch(F.name(java.time.LocalDate.now().toString()))
    }
}

@Composable
internal fun MoodExamplesBackupDialog(close: () -> Unit, pick: (withBase: Boolean) -> Unit) {
    val v = MoodExamples.version
    val h = remember(v) { MoodExamples.held(true) }
    val inBase = remember(v) { h.own.size - MoodExampleRules.yours(h.own, h.base).size }
    @Composable fun choice(name: String, line: String, on: Boolean, act: () -> Unit) =
        Column(Modifier.fillMaxWidth().clip(R.card).background(C.card).clickable(enabled = on, onClick = act).padding(12.dp)) {
            Text(name, style = T.title.copy(color = if (on) C.accent else C.muted)); Text(line, style = T.sub)
        }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Back up which mood examples?", style = T.head) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choice(F.MINE, F.mineLine(h.own.size, inBase), h.own.isNotEmpty()) { pick(false) }
            choice(F.BOTH, F.bothLine(h.base.size), true) { pick(true) }
        } },
        confirmButton = {},
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}
