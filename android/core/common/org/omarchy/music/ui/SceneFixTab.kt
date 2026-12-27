package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.SceneFix
import org.omarchy.music.SceneFixQueue
import org.omarchy.music.SceneFixRules
import org.omarchy.music.Track

/** Scene colour correction (one song's options, and Queued colour corrections): what the app takes the song's cover
 *  for, and the seventeen colours to pick the one it really is. The pick is for the song and the rest of its album
 *  (they share the cover); Scenes from the cover and the Now playing look use it from then on. */
@Composable
fun SceneFixDialog(ui: Ui, t: Track) {
    val close = { ui.sceneFixFor = null }
    val art = remember(t.id) { artModel(t) }
    val read by produceState<org.omarchy.music.CoverReadRules.Reading?>(null, t.id) { value = runCatching { Tint.readingOf(art) }.getOrNull() }
    val saved = remember(t.id, SceneFix.version) { SceneFix.of(t) }
    var primary by remember(t.id) { mutableStateOf(saved?.primary) }
    var subs by remember(t.id) { mutableStateOf(saved?.subs.orEmpty()) }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Scene colour correction", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(art, 56.dp)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(t.title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("The app reads its cover as: " + (read?.let { SceneFixRules.Fix(it.main, it.subs).said } ?: "nothing (no cover found)"), style = T.sub)
                        if (saved != null) Text("You corrected it to: " + saved.said, style = T.sub.copy(color = C.accent))
                    }
                }
                Text("Tap the colour the cover really is: its main colour. A cover of several colours? Tick up to two more with + (sub-colours): " +
                    "the scene's backdrop then runs from the main colour through them, top to bottom. Scenes from the cover and the Now playing look " +
                    "use them for this song" + (if (t.album.isNotBlank()) " and the rest of its album (they share the cover)" else "") + ".",
                    style = T.sub, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                for (i in 0 until SceneFixRules.COUNT) {
                    val main = primary == i; val sub = i in subs
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (main) C.selection else Color.Transparent)
                        .clickable { primary = i; subs = subs - i }.padding(start = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(0xFF000000L or SceneFixRules.rgb(i).toLong())).border(1.dp, C.line, CircleShape))
                        Text(SceneFixRules.name(i) + (if (main) "  ·  main colour" else ""), style = T.body, modifier = Modifier.weight(1f).padding(start = 12.dp))
                        // (a sub-colour: ticked on and off; never the main colour, and no more than two)
                        if (!main && primary != null) Text(if (sub) "✓ sub-colour" else "+",
                            style = T.body.copy(color = if (sub) C.accent else if (subs.size >= SceneFixRules.MAX_SUBS) C.muted.copy(alpha = 0.35f) else C.muted),
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { subs = SceneFixRules.toggled(subs, i, primary) }.padding(horizontal = 14.dp, vertical = 7.dp))
                        else Box(Modifier.padding(vertical = 7.dp)) { Text(" ", style = T.body) }
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ primary?.let { SceneFix.set(t, SceneFixRules.fix(it, subs)) }; close() }, enabled = primary != null) {
            Text("Save", color = if (primary != null) C.accent else C.muted) } },
        dismissButton = {
            Row {
                if (saved != null) androidx.compose.material3.TextButton({ SceneFix.set(t, null); close() }) { Text("As the app reads it", color = C.muted) }
                androidx.compose.material3.TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Utilities › Queued colour corrections: the songs you put aside to correct their scene colour (Queue a colour
 *  correction), each with Listen and Correct…, which opens the same box as one song's options; a song that has been
 *  corrected comes off the list. As Queued song cuts. */
fun androidx.compose.foundation.lazy.LazyListScope.sceneFixQueueView(ui: Ui) {
    val queued = org.omarchy.music.Prefs.text(SceneFixQueue.PREF)
    val rows = SceneFixQueue.shownNow(Triple(queued, Music.musicVersion, SceneFix.version))
    val count = rows?.size ?: SceneFixQueue.items().size
    item {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("Songs whose scene colour you want to correct (the app takes the cover for one colour, you see another): select songs anywhere " +
                "(My music, a playlist, the queue) and pick Queue a colour correction. Here, Correct… opens the song as Scene colour correction… " +
                "in its options does; once it is corrected it comes off the list.", style = T.sub)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val here = rows.orEmpty().filter { it.yours }.map { it.track }
                if (here.isNotEmpty()) Pill("Listen to them all", quiet = true) { Music.playList(here) }
                if (count > 0) Pill("Clear the list", quiet = true) { ui.confirm = "Take every song off the list? Corrections already made stay." to { SceneFixQueue.clear() } }
            }
        }
    }
    if (count == 0) { item { Empty("No queued colour corrections", "Select songs and pick Queue a colour correction: they wait here until you have the time.") }; return }
    item { Section("%,d SONG%s".format(count, if (count != 1) "S" else "")) }
    if (rows == null) { item { Empty("Finding these songs…", "") }; return }
    val fit = rows.filter { fits(ui, it.item.title, it.item.artist, it.track.album) }
    if (fit.isEmpty()) noneFound(ui)
    for (r in fit) item(key = "sf-" + r.item.title + "\t" + r.item.artist) { QueuedColourRow(ui, r) }
}

@Composable
private fun QueuedColourRow(ui: Ui, r: SceneFixQueue.Shown) {
    val i = r.item; val t = r.track
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(C.light)
        .border(1.dp, C.line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val art = remember(t) { artModel(t) }   // (it looks on disk: once, not at each redraw)
            ArtImage(art, 44.dp, Modifier.clickable { Music.playList(listOf(t)) })
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(i.title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(SceneFixRules.rowText(i.artist, r.corrected, r.yours), style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val playing = Music.current()?.id == t.id
            if (!playing) Pill("▶ Listen", quiet = true) { Music.playList(listOf(t)) }
            else Pill(if (Music.paused) "▶ Play" else "⏸ Pause", quiet = true) { Music.togglePause() }
            Pill("Correct…") { ui.sceneFixFor = t }
            Pill("Take off the list", quiet = true) { SceneFixQueue.remove(i) }
        }
        PreviewSeek(t)
    }
}
