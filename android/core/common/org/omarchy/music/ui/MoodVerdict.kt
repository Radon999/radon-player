package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import org.omarchy.music.MoodExampleRules
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.MoodExamples
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.Track

/** (8.4.4, the owner's) Mood is right / Mood is wrong (a song's options, one song or many selected): every song picked,
 *  with all the moods it has now, a Play button and a seek bar to hear it and be sure. Right: Save keeps them as they
 *  are (each kept as an example; a song can be left out). Wrong: tick the moods each should have (untick the wrong
 *  ones), then Save: those changed get their new moods and are kept as examples of what was wrong. The same on the
 *  phone and the PC. */
@Composable
fun MoodVerdictSheet(ui: Ui, tracks: List<Track>, right: Boolean) {
    val close = { ui.moodVerdict = null }
    val songs = remember(tracks) { tracks.filter { it.isFile || it.file != null }.distinctBy { it.id } }
    val had = remember(songs) { songs.associate { it.id to runCatching { Moods.all(it) }.getOrDefault(emptyList()) } }
    val left = remember(songs) { mutableStateMapOf<String, Boolean>() }        // right: songs left out
    val should = remember(songs) { mutableStateMapOf<String, List<String>>() } // wrong: the moods ticked for a song
    val n = songs.size
    FullScreen((if (right) "Mood is right" else "Mood is wrong") + if (n == 1) "" else " · $n songs", close) {
        if (songs.isEmpty()) { Empty("No songs of yours here", "Only songs that are files (yours or downloaded) have moods."); return@FullScreen }
        val changed = songs.count { s -> should[s.id]?.let { it.isNotEmpty() && it.toSet() != had[s.id].orEmpty().toSet() } == true }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (right) "Each keeps the moods it has, and is kept as an example the app learns from (and leaves Check these). " +
                "Play one to be sure; Leave out one that isn't right."
                else "Tick the moods each song should have and untick the wrong ones. Play one to be sure. Each one you change " +
                "gets those moods and is kept as an example of what was wrong; one left as it is isn't changed.", style = T.sub)
            if (!right) KeepForGood(KeepChoice.forGood) { KeepChoice.forGood = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (right) {
                    val keep = songs.filter { left[it.id] != true }
                    Pill(if (keep.size == 1) "Save: right" else "Save: %,d right".format(keep.size)) {
                        MoodExamples.markRight(keep); close()
                    }
                } else Pill(if (changed == 0) "Save" else "Save %,d changed".format(changed)) {
                    MoodExamples.markWrong(songs.map { it to (should[it.id] ?: had[it.id].orEmpty()) }, KeepChoice.forGood)
                    if (changed > 0) { Music.toast(if (changed == 1) "Its new moods are saved, and kept as an example" else "%,d songs' new moods saved, and kept as examples".format(changed)); close() }
                }
                Pill("Cancel", quiet = true) { close() }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding()) {
            items(songs, key = { it.id }) { t ->
                val now = should[t.id] ?: had[t.id].orEmpty()
                val out = left[t.id] == true
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("${t.title} · ${t.artist.split(",")[0].trim()}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Its moods: " + had[t.id].orEmpty().joinToString(", ").ifEmpty { "none yet" } +
                        (MoodExamples.of(t)?.let { if (it.right) " · marked right before" else " · marked wrong before" } ?: ""), style = T.sub)
                    if (!right) Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (m in Moods.ALL) Chip(m, m in now) { should[t.id] = if (m in now) now - m else now + m }
                    }
                    Row(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val playing = Music.current()?.id == t.id
                        Pill(if (playing && !Music.paused) "❚❚ Pause" else "▶ Play", quiet = !playing) {
                            if (playing) Music.togglePause() else Music.playFrom(songs, songs.indexOfFirst { it.id == t.id }, radio = false)
                        }
                        if (right) Chip(if (out) "Left out" else "Leave out", out) { left[t.id] = !out }
                        else if (should[t.id] != null) Pill("Undo", quiet = true) { should.remove(t.id) }
                    }
                    PreviewSeek(t)
                }
            }
        }
    }
}

/** (8.4.4, the owner's) "How the moods get better", red, with its ⓘ (the Moods tab): the text, how many mood examples
 *  the base app has and how many are yours, and the two lists: Base app mood examples, Your mood examples. */
@Composable
internal fun MoodsGetBetterRow(text: String) {
    var asked by remember { mutableStateOf(false) }
    val name = "How the moods get better"
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = T.body.copy(fontSize = 16.sp, color = C.red), modifier = Modifier.weight(1f, fill = false))
        InfoDot(true, name) { asked = true }
    }
    if (!asked) return
    val v = MoodExamples.version
    val base = remember(v) { runCatching { MoodExamples.base() }.getOrDefault(emptyList()) }
    val yours = remember(v) { runCatching { MoodExamples.yours() }.getOrDefault(emptyList()) }
    var tab by remember { mutableStateOf("base") }
    var creator by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { asked = false }, containerColor = C.light,
        title = { Text(name, style = T.head) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) { Text(text, style = T.body) }
                Text("Base app mood examples: %,d · Your mood examples: %,d".format(base.size, yours.size), style = T.title)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Base app mood examples", tab == "base") { tab = "base" }
                    Chip("Your mood examples", tab == "yours") { tab = "yours" }
                }
                val list = if (tab == "base") base else yours
                if (list.isEmpty()) Text(if (tab == "base") "None yet." else "None yet: select songs › Mood is right, or Mood is wrong…", style = T.sub)
                else LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(list, key = { it.key.toString() }) { e -> Text(MoodExampleRules.aiLine(e).removePrefix("- "), style = T.sub, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            }
        },
        dismissButton = { TextButton({ creator = true }) { Text("For the creator…", color = C.muted) } },
        confirmButton = { TextButton({ asked = false }) { Text("Close", color = C.accent) } })
    if (creator) CreatorMoveDialog(yours.size) { creator = false }
}

/** (8.4.4, the owner's) For the creator: with the creator's password, Your mood examples are moved to Base app mood
 *  examples (after the creator put them in an update), so yours goes back to 0. */
@Composable
private fun CreatorMoveDialog(count: Int, close: () -> Unit) {
    var pass by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("For the creator", style = T.head) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Move your %,d mood example%s to the base app's (once they're in an update). Your mood examples goes back to 0."
                    .format(count, if (count != 1) "s" else ""), style = T.body)
                Text("The password also marks this account as the creator's (once, kept with Sync and backups): the base app's " +
                    "examples, the ones the creator gave, show the mood face on their songs too.", style = T.sub)
                Field(pass, "Password", password = true) { pass = it; wrong = false }
                if (wrong) Text("That's not the password.", style = T.sub.copy(color = C.red))
            }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } },
        confirmButton = { TextButton({
            val moved = MoodExamples.moveToBase(pass)
            if (moved == null) wrong = true
            else { Music.toast(if (moved == 0) "Nothing to move: Your mood examples is 0. This account is marked as the creator's" else "%,d moved to Base app mood examples".format(moved)); close() }
        }) { Text("Move to base", color = C.accent) } })
}
