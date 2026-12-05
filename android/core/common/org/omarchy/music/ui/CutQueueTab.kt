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
    val queued = org.omarchy.music.Prefs.text(CutQueue.PREF)
    val rows = CutQueue.shownNow(queued to Music.musicVersion)
    val items = rows?.map { it.item } ?: CutQueue.items()
    item {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("Songs with silence, or something else unwanted, at their start or end that you want to cut off: select songs anywhere " +
                "(My music, a playlist, the queue) and pick Queue a cut. Here, Cut… opens a song to set where it should start and end, as " +
                "Cut… in a song's options does; once it is cut it comes off the list.", style = T.sub)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val here = rows.orEmpty().mapNotNull { it.track }
                if (here.isNotEmpty()) Pill("Listen to them all", quiet = true) { Music.playList(here) }
                if (items.isNotEmpty()) Pill("Clear the list", quiet = true) { ui.confirm = "Take every song off the list? The songs stay as they are." to { CutQueue.clear() } }
            }
        }
    }
    if (items.isEmpty()) { item { Empty("No queued song cuts", "Select songs and pick Queue a cut: they wait here until you have the time.") }; return }
    item { Section("%,d SONG%s".format(items.size, if (items.size != 1) "S" else "")) }
    if (rows == null) { item { Empty("Finding these songs…", "") }; return }
    for (r in rows) item(key = "cq-" + r.item.title + "\t" + r.item.artist) { QueuedCutRow(ui, r) }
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
                Text(CutQueueRules.rowText(i.artist, t?.duration ?: 0.0, r.canCut, t != null), style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (t != null) {
                val playing = Music.current()?.id == t.id
                if (!playing) Pill("▶ Listen", quiet = true) { Music.playList(listOf(t)) }
                else Pill(if (Music.paused) "▶ Play" else "⏸ Pause", quiet = true) { Music.togglePause() }
                if (r.canCut) Pill("Cut/Separate…") { ui.cutFor = t }
            }
            Pill("Take off the list", quiet = true) { CutQueue.remove(i) }
        }
    }
}
