package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Track

// Duplicates (Music): the same song twice, copies, songs twice in a playlist.

/** Duplicates: songs you have more than once, each copy with what it is, to delete the ones you don't want. */
internal fun androidx.compose.foundation.lazy.LazyListScope.dupesView(ui: Ui) {
    val all = Music.dupes
    val groups = all?.filter { g -> g.any { trackFits(ui, it) } }   // (what the search leaves; Remove takes only the ones shown)
    when {
        Music.dupesBusy -> item { Section("LOOKING FOR DUPLICATES…") }
        groups == null -> item {
            Empty("Duplicates", "Look through all your songs (downloads and your folders) for ones you have more than once. " +
                "You'll see each copy's name, artist and file, and say which to delete.")
            ActionRow("Look for duplicates  ›") { Music.findDupes() }
        }
        groups.isEmpty() && all.isNotEmpty() -> noneFound(ui)
        groups.isEmpty() -> item {
            Empty("No duplicates", "Every song you have is there once.")
            ActionRow("Look again  ›") { Music.findDupes() }
        }
        else -> {
            item {
                Section("${groups.size} SONG${if (groups.size != 1) "S" else ""} · ${groups.sumOf { it.size - 1 }} EXTRA COPIES · THE BEST COPY FIRST")
                ActionRow("Look again  ›") { Music.findDupes() }
                // (copies not surely one song: none marked Remove until you say so)
                val picks = groups.map { g -> val sure = org.omarchy.music.sureCopies(g)
                    g to g.filterIndexed { i, t -> ui.dupeRemove[t.id] ?: (sure && i != 0) }.map { it.id }.toSet() }
                val n = picks.sumOf { (g, rm) -> if (rm.size >= g.size) g.size - 1 else rm.size }
                if (n > 0) ActionRow("Remove the $n cop${if (n != 1) "ies" else "y"} marked Remove  ›") {
                    ui.confirm = ("Remove $n duplicate cop${if (n != 1) "ies" else "y"}? In each song the copies marked Keep stay, and your " +
                        "playlists get them in place of the ones removed (a song with every copy marked keeps its best)." +
                        if (onPhone) " Android asks you once more, and the files go to its trash." else " Files go to the Recycle Bin.") to { Music.removeDupes(picks) }
                }
            }
            groups.forEach { g ->
                val sure = org.omarchy.music.sureCopies(g)
                item(key = "dupe-head-${g[0].id}") { DupeGroupHead(g[0], sure) { Music.markNotDupe(g) } }
                g.forEachIndexed { i, t ->
                    item(key = "dupe-${g[0].id}-${t.id}") {
                        val rm = ui.dupeRemove[t.id] ?: (sure && i != 0)
                        DupeCopyRow(t, best = i == 0, info = Music.copyInfo(t), where = Music.whereIs(t), remove = rm) { ui.dupeRemove[t.id] = it }
                    }
                }
            }
        }
    }
}

/** (8.4.3, the owner's) Songs here twice: the second copies the song count tells of (Settings › Remote & sync › Other
 *  device's songs), each copy to play (with a seek bar) and to keep or remove, so a broken copy or the worse one goes. */
internal fun androidx.compose.foundation.lazy.LazyListScope.twiceView(ui: Ui) {
    item {
        val groups by androidx.compose.runtime.produceState<List<List<Track>>?>(null, Music.musicVersion, Music.savedVersion) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { org.omarchy.music.LibraryMatch.twiceHere() }.getOrDefault(emptyList()) }
        }
        val g0 = groups?.filter { g -> g.any { trackFits(ui, it) } }   // (what the search leaves)
        Column {
            if (g0 == null) { Section("LOOKING FOR SONGS HERE TWICE…"); return@Column }
            // (8.4.22, the owner's) the ones marked Not a copy, to look over and unmark
            ActionRow("Marked Not a copy  ›") { goTo(ui, "music", "notcopy") }
            if (g0.isEmpty()) { Empty(if (groups.isNullOrEmpty()) "No song is here twice" else "Nothing here fits what you typed",
                if (groups.isNullOrEmpty()) "Every song on this $DEVICE is here once." else "This search looks only through this list."); return@Column }
            Section("SONGS HERE TWICE · ${g0.size} SONG${if (g0.size != 1) "S" else ""} · ${g0.sumOf { it.size - 1 }} SECOND COP${if (g0.sumOf { it.size - 1 } != 1) "IES" else "Y"}")
            Text("Each song this $DEVICE has more than once (the same title and artist in another album, single or file), the copy " +
                "most worth keeping first. ▶ plays a copy (with a seek bar to skip through it), so you can tell a real copy from a " +
                "broken file. Mark the ones to remove; nothing is removed until you tap Remove. Versions of one song, not copies (a " +
                "remix, a live take, another feature): Not a copy, and they aren't listed again. Only this $DEVICE's copies are here: " +
                "the other device shows its own the same way.", style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            val picks = g0.map { g -> g to g.filter { ui.dupeRemove["twice:" + it.id] == true }.map { it.id }.toSet() }
            val n = picks.sumOf { (g, rm) -> if (rm.size >= g.size) g.size - 1 else rm.size }
            if (n > 0) ActionRow("Remove the $n cop${if (n != 1) "ies" else "y"} marked Remove  ›") {
                ui.confirm = ("Remove $n cop${if (n != 1) "ies" else "y"}? The copies marked Keep stay, and your playlists get them in " +
                    "place of the ones removed (a song with every copy marked keeps one)." +
                    if (onPhone) " Android asks you once more, and the files go to its trash." else " Files go to the Recycle Bin.") to {
                    Music.removeDupes(picks); picks.forEach { (g, _) -> g.forEach { ui.dupeRemove.remove("twice:" + it.id) } } }
            }
            for (g in g0) {
                // (8.4.13, the owner's) Not a copy: versions of one song (a remix, a live take, a feature) leave the list
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Section(g[0].title.uppercase() + " · " + g[0].artist.split(",")[0].trim().uppercase() + " · ${g.size} COPIES") }
                    Pill("Not a copy", quiet = true) { g.forEach { ui.dupeRemove.remove("twice:" + it.id) }; org.omarchy.music.LibraryMatch.notACopy(g) }
                    Spacer(Modifier.width(10.dp))
                }
                g.forEachIndexed { i, t ->
                    DupeCopyRow(t, best = i == 0, info = Music.copyInfo(t), where = Music.whereIs(t),
                        remove = ui.dupeRemove["twice:" + t.id] == true) { ui.dupeRemove["twice:" + t.id] = it }
                }
            }
        }
    }
}

/** (8.4.22, the owner's) Marked Not a copy: the songs here twice you said weren't copies, each copy to play, and
 *  Unmark to put the song back in Songs here twice (a tap by mistake undone). */
internal fun androidx.compose.foundation.lazy.LazyListScope.notCopyView(ui: Ui) {
    item {
        val groups by androidx.compose.runtime.produceState<List<List<Track>>?>(null, Music.musicVersion, Music.savedVersion) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { org.omarchy.music.LibraryMatch.markedNotACopy() }.getOrDefault(emptyList()) }
        }
        val g0 = groups?.filter { g -> g.any { trackFits(ui, it) } }   // (what the search leaves)
        Column {
            ActionRow("‹  Songs here twice") { goTo(ui, "music", "twice") }
            if (g0 == null) { Section("LOOKING…"); return@Column }
            if (g0.isEmpty() && !groups.isNullOrEmpty()) { Empty("Nothing here fits what you typed", "This search looks only through this list."); return@Column }
            if (g0.isEmpty()) { Empty("Nothing marked Not a copy", "Songs you mark Not a copy in Songs here twice are listed here, to unmark."); return@Column }
            Section("MARKED NOT A COPY · ${g0.size} SONG${if (g0.size != 1) "S" else ""}")
            Text("The songs you marked Not a copy in Songs here twice. ▶ plays a copy; Unmark puts the song back in Songs here " +
                "twice, to keep or remove its copies there.", style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            for (g in g0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Section(g[0].title.uppercase() + " · " + g[0].artist.split(",")[0].trim().uppercase() + " · ${g.size} COPIES") }
                    Pill("Unmark", quiet = true) { org.omarchy.music.LibraryMatch.unmarkNotACopy(g) }
                    Spacer(Modifier.width(10.dp))
                }
                g.forEach { t ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${t.title} · ${t.artist}" + if (t.album.isNotEmpty()) " · ${t.album}" else "", style = T.body, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text(listOf(Music.copyInfo(t), org.omarchy.music.fmtTime(t.duration)).filter { it.isNotEmpty() }.joinToString(" · "), style = T.sub)
                            Text(Music.whereIs(t), style = T.time, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("▶", style = T.title.copy(color = C.accent), modifier = Modifier.clickable { Music.playFrom(listOf(t), 0, false) }.padding(8.dp))
                    }
                }
            }
        }
    }
}

/** A Duplicates group's heading (the library's or a playlist's): the song, Not a duplicate, and a word when its copies
 *  aren't surely one song. */
@Composable
private fun DupeGroupHead(first: Track, sure: Boolean, notDupe: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Section(first.title.uppercase() + " · " + first.artist.uppercase()) }
        Pill("Not a duplicate", quiet = true, onClick = notDupe)
        Spacer(Modifier.width(10.dp))
    }
    if (!sure) Text("Maybe one song: the names match once a track number or signs are left out, a file names no artist, " +
        "or the same name and length are under different artists. Play them (▶) before you remove one; nothing here is " +
        "marked Remove until you do it.", style = T.sub, modifier = Modifier.padding(horizontal = 12.dp))
}

/** One copy in a Duplicates group: what it is and where, ▶, Keep and Remove. */
@Composable
private fun DupeCopyRow(t: Track, best: Boolean, info: String, where: String, remove: Boolean, pick: (Boolean) -> Unit) = Column {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${t.title} · ${t.artist}" + if (t.album.isNotEmpty()) " · ${t.album}" else "", style = T.body, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text((if (best) "★ best · " else "") + listOf(info, org.omarchy.music.fmtTime(t.duration))
                .filter { it.isNotEmpty() }.joinToString(" · "), style = T.sub)
            Text(where, style = T.time, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("▶", style = T.title.copy(color = C.accent), modifier = Modifier.clickable { Music.playFrom(listOf(t), 0, false) }.padding(8.dp))
        Chip("Keep", !remove) { pick(false) }
        Spacer(Modifier.width(4.dp))
        Chip("Remove", remove) { pick(true) }
    }
    Column(Modifier.padding(horizontal = 12.dp)) { PreviewSeek(t) }
}

/** A playlist's Find duplicates: the songs in it more than once, each copy with Keep or Remove; Remove takes a copy
 *  out of the playlist only (your files stay). Picks are kept in ui.dupeRemove under "pl:" and the copy's place. A copy
 *  that can't be played (its file is gone) starts marked Remove; so do the extra copies of a song that is surely one. */
internal fun androidx.compose.foundation.lazy.LazyListScope.playlistDupesView(ui: Ui, d: org.omarchy.music.Copies.PlaylistDupes) {
    val groups = d.groups
    fun again() { ui.dupeRemove.keys.removeAll { it.startsWith("pl:") }; Music.findPlaylistDupes(d.id) }
    item { BackRow("Duplicates in this playlist") { Music.playlistDupes = null } }
    when {
        groups == null -> item { Section("LOOKING FOR DUPLICATES…") }
        groups.isEmpty() -> item {
            Empty("No duplicates", "Every song in this playlist is in it once.")
            ActionRow("Look again  ›") { again() }
        }
        else -> {
            fun key(i: Int) = "pl:$i"
            fun gone(i: Int) = d.where[i].orEmpty().startsWith("Not on")
            val sure = groups.associateWith { g -> org.omarchy.music.sureCopies(g.map { d.tracks[it] }) }
            fun marked(g: List<Int>, j: Int) = ui.dupeRemove[key(g[j])] ?: (j != 0 && (sure[g] == true || gone(g[j])))
            item {
                val extra = groups.sumOf { it.size - 1 }
                Section("${groups.size} SONG${if (groups.size != 1) "S" else ""} · $extra EXTRA COP${if (extra != 1) "IES" else "Y"} · THE BEST COPY FIRST")
                Text("Remove takes a copy out of this playlist only: your files stay.", style = T.sub, modifier = Modifier.padding(horizontal = 12.dp))
                ActionRow("Look again  ›") { again() }
                val picks = groups.map { g -> g to g.filterIndexed { j, _ -> marked(g, j) }.toSet() }
                val n = picks.sumOf { (g, rm) -> if (rm.size >= g.size) g.size - 1 else rm.size }
                if (n > 0) ActionRow("Take the $n cop${if (n != 1) "ies" else "y"} marked Remove out  ›") {
                    ui.confirm = ("Take $n cop${if (n != 1) "ies" else "y"} out of this playlist? The copies marked Keep stay in it (a song with " +
                        "every copy marked keeps its best). Your files stay where they are.") to {
                        Music.removePlaylistDupes(picks); ui.dupeRemove.keys.removeAll { it.startsWith("pl:") } }
                }
            }
            // The page's search: only the duplicates here (9.0.5)
            val here = groups.filter { g -> g.any { d.tracks[it].let { t -> fits(ui, t.title, t.artist, t.album) } } }
            if (here.isEmpty()) item { Empty("None of these fit your search", "") }
            here.forEach { g ->
                item(key = "pldupe-head-${g[0]}") { DupeGroupHead(d.tracks[g[0]], sure[g] == true) { Music.playlistNotDupe(g) } }
                g.forEachIndexed { j, i ->
                    item(key = "pldupe-$i") {
                        val t = d.tracks[i]
                        DupeCopyRow(t, best = j == 0, info = Music.copyInfo(t), where = d.where[i].orEmpty(), remove = marked(g, j)) { ui.dupeRemove[key(i)] = it }
                    }
                }
            }
        }
    }
}
