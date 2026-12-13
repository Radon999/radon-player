package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music

private class Folder(val path: String, val songs: Int, val hasSub: Boolean)

/** (8.2.1) "3,348 songs already there · 240 downloaded by the app" (either part left out when it is none; "No songs"). */
private fun both(there: Int, downloaded: Int): String = listOfNotNull(
    if (there > 0 || downloaded == 0) "%,d song%s already there".format(there, if (there != 1) "s" else "") else null,
    if (downloaded > 0) "%,d downloaded by the app".format(downloaded) else null).joinToString("  ·  ")
private fun under(counts: Map<String, Int>, path: String): Int = counts.entries.sumOf { (p, n) -> if (p.startsWith(path)) n else 0 }

/** The folders right inside at, each with every song under it. */
private fun children(counts: Map<String, Int>, at: String): List<Folder> {
    val out = sortedMapOf<String, IntArray>(String.CASE_INSENSITIVE_ORDER)   // path → songs, has subfolders
    for ((p, n) in counts) {
        if (!p.startsWith(at) || p == at) continue
        val child = at + p.substring(at.length).substringBefore('/') + "/"
        val e = out.getOrPut(child) { IntArray(2) }
        e[0] += n
        if (p != child) e[1] = 1
    }
    return out.map { (k, v) -> Folder(k, v[0], v[1] == 1) }
}

private fun parent(path: String) = path.trimEnd('/').substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }

private fun songs(n: Int) = "$n song${if (n != 1) "s" else ""}"

/** Pick the folders whose songs show in the Music tab: walk into a folder with ›, tick the
 *  ones you want. Ticking a folder takes everything inside it. */
@Composable
fun FolderBrowser(onClose: () -> Unit) {
    val access = rememberMusicAccess()
    var counts by remember { mutableStateOf<Map<String, Int>?>(null) }
    // (8.2.1) the app's own downloads in each folder: counted beside the songs that were already there
    var downloads by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var at by remember { mutableStateOf("") }
    // (as this window writes folders, so one picked in the folder window shows ticked here: left unticked, ticking it
    // again kept it twice and every song in it was read twice)
    var chosen by remember { mutableStateOf(Music.folders.map { f -> runCatching { Music.local.shownFolder(f) }.getOrDefault(f) }.toSet()) }
    LaunchedEffect(access.granted) {
        if (access.granted) Music.bg({
            val saved = Music.lib.items.values.mapNotNull { it.file?.takeIf { f -> f.isNotEmpty() } }
            Music.local.folderCounts() to runCatching { Music.local.downloadCounts(saved) }.getOrDefault(emptyMap())
        }) { res, _ -> downloads = res?.second ?: emptyMap(); counts = res?.first ?: emptyMap() }
    }
    // (a folder with only downloads in it is in the tree too)
    val kids = remember(counts, downloads, at) { counts?.let { c -> children((c.keys + downloads.keys).associateWith { (c[it] ?: 0) + (downloads[it] ?: 0) }, at) } ?: emptyList() }
    AlertDialog(onDismissRequest = onClose, containerColor = C.light,
        title = { Text("Choose folders", style = T.title) },
        text = {
            Column {
                when {
                    !access.granted -> {
                        Text("Radon Player needs permission to see the music on this $DEVICE.", style = T.sub,
                            modifier = Modifier.padding(bottom = 10.dp))
                        Pill("Allow access") { access.ask() }
                    }
                    counts == null -> Text("Reading your music…", style = T.sub)
                    else -> {
                        // (8.2) The folders chosen, each with a ✕ to take it out, wherever in the tree you are
                        if (chosen.isNotEmpty()) {
                            Text("Chosen", style = T.sub.copy(color = C.muted))
                            Column(Modifier.heightIn(max = 132.dp).verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                                chosen.sortedWith(String.CASE_INSENSITIVE_ORDER).forEach { f ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(f.trimEnd('/') + "  ·  " + both(under(counts!!, f), under(downloads, f)), style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Text("✕", style = T.body.copy(color = C.muted), modifier = Modifier.clip(R.pill).clickable { chosen = chosen - f }
                                            .semantics { contentDescription = "Remove " + f }.padding(horizontal = 12.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        } else Text("No folder chosen: tick the ones with your music.", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(bottom = 8.dp))
                        Text(if (at.isEmpty()) "This $DEVICE" else at, style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (at.isNotEmpty()) BackRow("Up") { at = parent(at) }
                        LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            if (kids.isEmpty()) item { Text("No folders with music in here.", style = T.sub, modifier = Modifier.padding(vertical = 10.dp)) }
                            items(kids.size, key = { kids[it].path }) { i ->
                                val f = kids[i]
                                val outer = chosen.firstOrNull { f.path != it && f.path.startsWith(it) }
                                val state = when {
                                    outer != null || f.path in chosen -> ToggleableState.On
                                    chosen.any { it.startsWith(f.path) } -> ToggleableState.Indeterminate
                                    else -> ToggleableState.Off
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    TriStateCheckbox(state, enabled = outer == null, onClick = {
                                        chosen = if (state == ToggleableState.On) chosen - f.path
                                                 else chosen.filterNot { it.startsWith(f.path) }.toSet() + f.path
                                    }, colors = CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted,
                                        checkmarkColor = C.darker, disabledCheckedColor = C.accent.copy(alpha = 0.45f)))
                                    Column(Modifier.weight(1f).clickable(enabled = f.hasSub) { at = f.path }.padding(vertical = 8.dp)) {
                                        Text(f.path.removePrefix(at).trimEnd('/'), style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(both(under(counts!!, f.path), under(downloads, f.path)) + if (outer != null) " · in $outer" else "", style = T.sub, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                    if (f.hasSub) Text("›", style = T.title.copy(color = C.muted),
                                        modifier = Modifier.clickable { at = f.path }.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                            }
                        }
                        val total = counts!!.entries.sumOf { (p, n) -> if (chosen.any { p.startsWith(it) }) n else 0 }
                        val got = downloads.entries.sumOf { (p, n) -> if (chosen.any { p.startsWith(it) }) n else 0 }
                        val elsewhere = downloads.values.sum() - got
                        Text("${songs(total + got)} in ${chosen.size} folder${if (chosen.size != 1) "s" else ""}: " + both(total, got) +
                            (if (elsewhere > 0) "\n%,d more downloaded by the app are in other folders: downloads are always in My music".format(elsewhere) else ""), style = T.sub.copy(color = C.accent),
                            modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ Music.setFolders(chosen.toList()); onClose() }, enabled = access.granted && counts != null) {
                Text("Done", color = C.accent)
            }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel", color = C.muted) } })
}
