package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.CutQueue
import org.omarchy.music.CutQueueRules
import org.omarchy.music.Music

/** Utilities › Queued song cuts: the songs you put aside to cut (Queue a cut), each with Listen and Cut…, which opens
 *  the same Cut… as one song's options; a song that has been cut comes off the list. As Queued lyrics edits. */
fun androidx.compose.foundation.lazy.LazyListScope.cutQueueView(ui: Ui) {
    val queued = org.omarchy.music.Prefs.text(CutQueue.PREF) + "\n\n" + org.omarchy.music.Prefs.text(CutQueue.SEPARATE)
    val all = CutQueue.shownNow(queued to Music.musicVersion)
    val view = CutQueueView.now
    val rows = all?.filter { CutQueueRules.shows(view, it.separate) }
    val items = rows?.map { it.item } ?: CutQueue.items().filter { CutQueueRules.shows(view, it.second) }.map { it.first }
    val any = all?.isNotEmpty() ?: CutQueue.items().isNotEmpty()
    item {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("Songs to cut (silence, or something else unwanted, at their start or end) or to separate (a hidden track, or two songs in one, " +
                "made two songs): select songs anywhere (My music, a playlist, the queue) and pick Queue a cut/separate, which asks which. " +
                "Here, Cut… or Separate… opens the song as Cut/Separate… in its options does; once it is done it comes off the list.", style = T.sub)
            // All of them, or only the cuts, or only the separates
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CutQueueRules.VIEWS.forEach { (k, name) -> Chip(name, view == k) { CutQueueView.now = k } }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val here = rows.orEmpty().mapNotNull { it.track }
                if (here.isNotEmpty()) Pill("Listen to them all", quiet = true) { Music.playList(here) }
                if (any) Pill("Clear the list", quiet = true) { ui.confirm = "Take every song off the list, cuts and separates? The songs stay as they are." to { CutQueue.clear() } }
            }
        }
    }
    if (items.isEmpty()) { item { Empty(if (!any) "No queued song cuts" else if (view == "separate") "No songs queued to separate" else "No songs queued to cut",
        "Select songs and pick Queue a cut/separate: they wait here until you have the time.") }; return }
    item { Section("%,d SONG%s".format(items.size, if (items.size != 1) "S" else "")) }
    if (rows == null) { item { Empty("Finding these songs…", "") }; return }
    val fit = rows.filter { fits(ui, it.item.title, it.item.artist, it.track?.album.orEmpty()) }
    if (fit.isEmpty()) noneFound(ui)
    for (r in fit) item(key = "cq-" + r.item.title + "\t" + r.item.artist) { QueuedCutRow(ui, r) }
}

/** Which of them the tab shows ([CutQueueRules.VIEWS]). */
internal object CutQueueView { var now by androidx.compose.runtime.mutableStateOf("all") }

/** Queue a cut/separate asks which it is to be. */
@Composable
internal fun CutQueueAsk() {
    val songs = CutQueue.asking ?: return
    val close = { CutQueue.asking = null }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Cut or separate?", style = T.title) },
        text = { Text(CutQueueRules.ask(songs.size), style = T.body) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                androidx.compose.material3.TextButton({ close(); CutQueue.add(songs, separate = false) }) { Text("Cut", color = C.accent) }
                androidx.compose.material3.TextButton({ close(); CutQueue.add(songs, separate = true) }) { Text("Separate", color = C.accent) }
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(close) { Text("Cancel", color = C.muted) } })
}

@Composable
private fun QueuedCutRow(ui: Ui, r: CutQueue.Shown) {
    val i = r.item; val t = r.track
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(C.light)
        .border(1.dp, C.line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (t != null) {
                val art = remember(t) { artModel(t) }   // (it looks on disk: once, not at each redraw)
                ArtImage(art, 44.dp, Modifier.clickable { Music.playList(listOf(t)) })
            }
            Column(Modifier.weight(1f).padding(start = if (t != null) 10.dp else 0.dp)) {
                Text(i.title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(CutQueueRules.rowText(i.artist, t?.duration ?: 0.0, r.canCut, t != null, r.separate), style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (t != null) {
                val playing = Music.current()?.id == t.id
                if (!playing) Pill("▶ Listen", quiet = true) { Music.playList(listOf(t)) }
                else Pill(if (Music.paused) "▶ Play" else "⏸ Pause", quiet = true) { Music.togglePause() }
                if (r.canCut) Pill(if (r.separate) "Separate…" else "Cut…") { ui.cutAsSeparate = r.separate; ui.cutFor = t }
            }
            Pill("Take off the list", quiet = true) { CutQueue.remove(i) }
        }
        PreviewSeek(t)
    }
}
