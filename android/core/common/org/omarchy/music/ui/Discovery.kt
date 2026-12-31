package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.ListenLater
import org.omarchy.music.Music
import org.omarchy.music.NewReleases
import org.omarchy.music.Playlist
import org.omarchy.music.StreamLibrary
import org.omarchy.music.Tagger
import org.omarchy.music.Track
import org.omarchy.music.songKey

/** The discovered songs, each with Download, Playlist (into a playlist of yours, and off this list), Library (8.4.28:
 *  into your library as a streaming song, and off this list) and Remove, and Apply. */
@Composable
fun ReviewDialog(ui: Ui, pl: Playlist) {
    val get = remember(pl.id) { mutableStateMapOf<String, Boolean>() }
    val drop = remember(pl.id) { mutableStateMapOf<String, Boolean>() }
    val add = remember(pl.id) { mutableStateMapOf<String, Boolean>() }
    val lib = remember(pl.id) { mutableStateMapOf<String, Boolean>() }   // (8.4.28) into your library, off this list
    val box = CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.darker, uncheckedColor = C.muted)
    // Listen later's Review: only the songs on it you haven't got (a song of yours has nothing to decide)
    val later = pl.id == ListenLater.playlist()?.id
    val songs = remember(pl.id, pl.tracks, later) { if (later) pl.tracks.filter { !onThisDevice(Music.mineOf(it)) } else pl.tracks }
    AlertDialog(onDismissRequest = { ui.reviewFor = null }, containerColor = C.light,
        title = { Text(pl.name, style = T.head, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(if (later) (if (songs.isEmpty()) "Every song on Listen later is on this device already." else
                        "The songs on it you haven't got. Download the ones to keep; the others stay as streaming songs. Playlist puts a song in a playlist of yours and takes it off Listen later; Library puts it in your library as a streaming song (it gets moods and the DJ can play it) and takes it off; Remove just takes it off. Then Apply.")
                    else "Download the ones to keep, tick Playlist for the ones to put in a playlist of yours, Library for the ones to keep streaming in your library (both leave this list), remove the ones to let go, then Apply.", style = T.sub)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Download all", quiet = true) { songs.filter { !Music.lib.has(it.id) }.forEach { get[it.id] = true } }
                    Pill("All to a playlist", quiet = true) { songs.forEach { add[it.id] = true; drop.remove(it.id) } }
                    Pill("All to my library", quiet = true) { songs.forEach { lib[it.id] = true; drop.remove(it.id) } }
                    Pill("Remove all", quiet = true) { songs.forEach { drop[it.id] = true; add.remove(it.id); lib.remove(it.id) } }
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(songs.size) { i ->
                        val t = songs[i]
                        val have = Music.lib.has(t.id)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(listOf(t.artist, t.album).filter { it.isNotEmpty() }.joinToString(" · "), style = T.sub, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(get[t.id] == true, { get[t.id] = it }, enabled = !have, colors = box)
                                Text(if (have) "Saved" else "Download", style = T.time)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(add[t.id] == true, { add[t.id] = it; if (it) drop.remove(t.id) }, colors = box)
                                Text("Playlist", style = T.time)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(lib[t.id] == true, { lib[t.id] = it; if (it) drop.remove(t.id) }, colors = box)
                                Text("Library", style = T.time)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(drop[t.id] == true, { drop[t.id] = it; if (it) { add.remove(t.id); lib.remove(t.id) } }, colors = box)
                                Text("Remove", style = T.time)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                val g = get.filterValues { it }.keys; val d = drop.filterValues { it }.keys
                val into = songs.filter { add[it.id] == true }
                val keep = songs.filter { lib[it.id] == true }   // (8.4.28) into your library, off this list
                // (the ones for a playlist: which playlist is asked next; they leave this list once they are in it)
                val apply = {
                    Music.reviewDiscovered(pl.id, g, d); ui.reviewFor = null
                    if (keep.isNotEmpty()) {
                        StreamLibrary.add(keep)
                        // off this list once in the library (one waiting for a playlist leaves it then)
                        val off = keep.filter { add[it.id] != true }.map { it.id }.toSet()
                        if (off.isNotEmpty()) Music.reviewDiscovered(pl.id, emptySet(), off)
                    }
                    if (into.isNotEmpty()) { ui.pickPlaylistThen = { Music.reviewDiscovered(pl.id, emptySet(), into.map { it.id }.toSet()) }; ui.pickPlaylistFor = into }
                }
                if (d.isEmpty()) apply()
                else ui.confirm = "Remove ${d.size} song${if (d.size != 1) "s" else ""} from “${pl.name}”?" to apply
            }) { Text("Apply", color = C.accent) }
        },
        dismissButton = { TextButton({ ui.reviewFor = null }) { Text("Cancel", color = C.muted) } })
}

/** Where a song's file is: its folder, to copy (Android can't open a file manager at a file; the PC opens it). */
fun showLocation(ui: Ui, t: Track) {
    val folder = fullFolderPath((if (Music.lib.has(t.id)) Music.downloadFolder() else Music.folderOf(t)).trimEnd('/'))
    ui.choices = "In $folder" to listOfNotNull("Copy the folder" to {
        copyText("Folder", folder)
        Music.toast("Copied")
    }, if (canOpenFolders) "Open the folder" to { openFolder(folder) } else null)
}

/** Tag now, seen first: what the tagger would change in the first few songs (yours → new), then Tag all. */
@Composable
fun TagPreviewDialog(ui: Ui, ids: List<String>, full: Boolean) {
    val tagger = Tagger
    var plans by androidx.compose.runtime.remember(ids) { androidx.compose.runtime.mutableStateOf<List<Tagger.Plan>?>(null) }
    var err by androidx.compose.runtime.remember(ids) { androidx.compose.runtime.mutableStateOf<String?>(null) }
    LaunchedEffect(ids) {
        Music.bg({ ids.take(3).mapNotNull { id ->
            tagger.plan(id, light = !full && (Music.lib.items[id]?.tagged ?: 0) >= 1) } }) { p, e ->
            plans = p ?: emptyList(); err = e?.message
        }
    }
    val n = ids.size
    fun short(v: List<String>?) = v?.joinToString("; ")?.replace(Regex("\\s+"), " ")?.let { if (it.length > 90) it.take(88) + "…" else it }
        ?.ifEmpty { null } ?: "—"
    AlertDialog(onDismissRequest = { ui.tagPreview = null }, containerColor = C.light,
        title = { Text("Tag preview", style = T.head) },
        text = {
            Column {
                Text(when {
                    err != null -> "Couldn't look it up: ${err?.take(120)}"
                    plans == null -> if (n == 1) "Looking it up…" else "Looking up the first ${minOf(3, n)} of $n songs, to show what changes…"
                    n == 1 -> "What changes, yours on the left:"
                    else -> "What changes in the first ${plans!!.size}, yours on the left. The rest are done the same way."
                }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    val ps = plans ?: emptyList()
                    items(ps.size) { i ->
                        val p = ps[i]
                        val e = Music.lib.items[p.id]
                        Text("${e?.title ?: ""} — ${e?.artist ?: ""}", style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                        if (p.fill.isEmpty()) Text("Nothing to change", style = T.sub)
                        p.fill.forEach { (k, v) ->
                            Column(Modifier.padding(bottom = 4.dp)) {
                                Text(tagger.NAMES[k] ?: k, style = T.time)
                                Text("${short(p.old[k])}  →  ${short(v)}", style = T.sub)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                val ps = plans ?: return@TextButton
                ui.tagPreview = null
                Music.bg({ ps.forEach { tagger.write(it) } }) { _, _ -> Music.savedVersion++ }   // looked up already: written as shown
                val rest = ids.filter { id -> ps.none { it.id == id } }
                if (rest.isNotEmpty()) tagger.start(rest, full) else Music.toast(if (n == 1) "Tagged" else "Tagged $n songs")
            }, enabled = plans != null) { Text(if (n == 1) "Tag it" else "Tag all $n", color = C.accent) }
        },
        dismissButton = { TextButton({ ui.tagPreview = null }) { Text("Cancel", color = C.muted) } })
}

/** A discovery playlist for each release (“Persona (Extended) from half•alive”), its songs checked first, one release
 *  after another: each song Add or Leave out (the ones you have already start out left out). The desktop's release_picker. */
@Composable
fun ReleasePicker(ui: Ui, releases: List<NewReleases.Release>) {
    var at by remember(releases) { androidx.compose.runtime.mutableIntStateOf(0) }
    val made = remember(releases) { ArrayList<String>() }   // each release's playlist, made as soon as its songs are picked
    var songs by remember(releases) { androidx.compose.runtime.mutableStateOf<List<Track>?>(null) }
    var note by remember(releases) { androidx.compose.runtime.mutableStateOf("") }
    val add = remember(releases) { mutableStateMapOf<String, Boolean>() }
    val r = releases.getOrNull(at)
    fun finish() {
        ui.releasePick = null
        if (made.isNotEmpty()) Music.toast(if (made.size == 1) "Made “${made[0]} Discovery playlist”"
            else "Made ${made.size} discovery playlists, one for each release")
    }
    if (r == null) { LaunchedEffect(Unit) { finish() }; return }
    LaunchedEffect(at) {
        songs = null; note = "Getting its songs…"; add.clear()
        Music.bg({ Music.releaseTracks(r) to Music.mySongs().map { songKey(it) }.toSet() }) { res, err ->
            val (got, mine) = res ?: (emptyList<Track>() to emptySet())
            if (got.isEmpty()) {
                note = "Couldn't find it on your services" + (err?.message?.let { ": ${it.take(80)}" } ?: "")
                songs = emptyList(); return@bg
            }
            got.forEach { add[it.id] = songKey(it) !in mine }
            note = "Add the songs you want in it, leave out the rest (the ones you have already are left out)."
            songs = got
        }
    }
    val box = CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.darker, uncheckedColor = C.muted)
    val last = at + 1 >= releases.size
    AlertDialog(onDismissRequest = { ui.releasePick = null }, containerColor = C.light,
        title = { Text("${at + 1} of ${releases.size} · ${Music.releaseName(r)}", style = T.head, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(note, style = T.sub)
                val list = songs.orEmpty()
                if (list.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Add all", quiet = true) { list.forEach { add[it.id] = true } }
                    Pill("Leave out all", quiet = true) { list.forEach { add[it.id] = false } }
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(list.size) { i ->
                        val t = list[i]
                        val on = add[t.id] == true
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.artist, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(on, { add[t.id] = true }, colors = box)
                                Text("Add", style = T.time)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(!on, { add[t.id] = false }, colors = box)
                                Text("Leave out", style = T.time)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                val keep = songs.orEmpty().filter { add[it.id] == true }
                if (keep.isNotEmpty()) made += Music.makeReleaseDiscoveries(listOf(r to keep), quiet = true)
                if (last) finish() else at++
            }, enabled = songs != null) { Text(if (last) "Make the playlist" else "Make it, then the next", color = C.accent) }
        },
        dismissButton = { TextButton({ ui.releasePick = null }) { Text("Cancel", color = C.muted) } })
}
