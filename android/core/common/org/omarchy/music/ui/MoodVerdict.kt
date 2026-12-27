package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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

/** (8.4.4–8.4.5, the owner's) Mood is right / Mood is wrong (a song's options, one song or many selected): every song
 *  picked, with all the moods it has now (every mood shown, ticked or not, to change any of them), a Play button and a
 *  seek bar, Keep it for good?, and a ✓ Right tick on each song (on at first for Mood is right, off for Mood is wrong).
 *  Save: a song whose moods you changed gets them and is kept as an example of a change (never as "right", so the app
 *  doesn't think it got it right); one left as it was and ticked Right is kept as an example that the app got it right;
 *  one neither changed nor ticked is left alone. The same on the phone and the PC. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodVerdictSheet(ui: Ui, tracks: List<Track>, right: Boolean) {
    val close = { ui.moodVerdict = null }
    val songs = remember(tracks) { tracks.mapNotNull { org.omarchy.music.YourCopies.moodSong(it) }.distinctBy { it.id } }   // (8.4.27) downloads and streamed library songs too
    val had = remember(songs) { songs.associate { it.id to runCatching { Moods.all(it) }.getOrDefault(emptyList()) } }
    val ticked = remember(songs) { mutableStateMapOf<String, Boolean>() }      // ✓ Right, by song (default: right)
    val should = remember(songs) { mutableStateMapOf<String, List<String>>() } // the moods changed to, by song
    fun changedOf(t: Track) = should[t.id]?.let { it.isNotEmpty() && it.toSet() != had[t.id].orEmpty().toSet() } == true
    // (8.4.11, the owner's) songs saved one at a time: done, out of the Save at the top (Back leaves the rest unsaved)
    val saved = remember(songs) { mutableStateMapOf<String, Boolean>() }
    fun saveOne(t: Track) {
        when {
            changedOf(t) -> { MoodExamples.markWrong(listOf(t to should[t.id].orEmpty()), KeepChoice.forGood); Music.toast("“${t.title}”: its new moods are saved") }
            ticked[t.id] ?: right -> MoodExamples.markRight(listOf(t))
            else -> { Music.toast("Tick ✓ Right, or change its moods, then Save"); return }
        }
        saved[t.id] = true
    }
    val n = songs.size
    FullScreen((if (right) "Mood is right" else "Mood is wrong") + if (n == 1) "" else " · $n songs", close) {
        if (songs.isEmpty()) { Empty("No songs of yours here", "Only songs that are files (yours or downloaded) have moods."); return@FullScreen }
        val left = songs.filter { saved[it.id] != true }
        val changed = left.filter { changedOf(it) }
        val rights = left.filter { !changedOf(it) && (ticked[it.id] ?: right) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Change any song's moods (tick the right ones, untick the wrong ones) and Play one to be sure. ✓ Right: the app " +
                "got that song right, as it is. A song whose moods you change counts as changed, never as right, so the app " +
                "learns from your change. Each is kept as an example (and leaves Check these).", style = T.sub)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = listOfNotNull(rights.size.takeIf { it > 0 }?.let { "%,d right".format(it) },
                    changed.size.takeIf { it > 0 }?.let { "%,d changed".format(it) }).joinToString(", ")
                Pill(if (label.isEmpty()) "Save" else "Save: $label") {
                    if (rights.isEmpty() && changed.isEmpty()) { Music.toast(if (left.isEmpty()) "Every song here is saved" else "Nothing to save: tick ✓ Right, or change a song's moods"); return@Pill }
                    if (rights.isNotEmpty()) MoodExamples.markRight(rights)
                    if (changed.isNotEmpty()) {
                        MoodExamples.markWrong(changed.map { it to should[it.id].orEmpty() }, KeepChoice.forGood)
                        Music.toast(if (changed.size == 1) "Its new moods are saved, and kept as an example" else "%,d songs' new moods saved, and kept as examples".format(changed.size))
                    }
                    close()
                }
                Pill("Cancel", quiet = true) { close() }
                if (saved.isNotEmpty()) Text("%,d saved".format(saved.size), style = T.sub.copy(color = C.accent))
            }
        }
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding()) {
            items(songs, key = { it.id }) { t ->
                val now = should[t.id] ?: had[t.id].orEmpty()
                val isChanged = changedOf(t)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("${t.title} · ${t.artist.split(",")[0].trim()}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (t.album.isNotBlank()) Text(t.album, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)   // (9.0.4) two songs of one name told apart
                    Text("Its moods: " + had[t.id].orEmpty().joinToString(", ").ifEmpty { "none yet" } +
                        (MoodExamples.of(t)?.let { if (it.right) " · marked right before" else " · changed before" } ?: ""), style = T.sub)
                    // Every mood, wrapped (none hidden off the edge)
                    FlowRow(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (m in Moods.ALL) Chip(m, m in now) { saved.remove(t.id); should[t.id] = if (m in now) now - m else now + m }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val playing = Music.current()?.id == t.id
                        Pill(if (playing && !Music.paused) "❚❚ Pause" else "▶ Play", quiet = !playing) {
                            if (playing) Music.togglePause() else Music.playFrom(songs, songs.indexOfFirst { it.id == t.id }, radio = false)
                        }
                        LyricsButton(t) { Music.playFrom(songs, songs.indexOfFirst { it.id == t.id }, radio = false) }
                        if (saved[t.id] == true) {
                            // saved on its own: done (the Save at the top leaves it out)
                            MoodMark(t, 16.dp)
                            Text("Saved", style = T.sub.copy(color = C.accent))
                        } else if (isChanged) {
                            Text("Changed: kept as a change", style = T.sub.copy(color = C.accent))
                            Pill("Undo", quiet = true) { should.remove(t.id) }
                            Pill("Save") { saveOne(t) }
                        } else {
                            val on = ticked[t.id] ?: right
                            Chip(if (on) "✓ Right" else "Right?", on) { ticked[t.id] = !on }
                            if (on) Pill("Save") { saveOne(t) }
                        }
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
                    items(list, key = { it.key.toString() + it.at }) { e -> Text(MoodExampleRules.aiLine(e).removePrefix("- ") + (if (e.album.isNotBlank()) " · on “${e.album}”" else ""), style = T.sub, modifier = Modifier.padding(vertical = 2.dp)) }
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
