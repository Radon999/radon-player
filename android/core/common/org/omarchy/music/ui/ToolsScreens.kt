package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import org.omarchy.music.EmptyFolder
import org.omarchy.music.FixupChange
import org.omarchy.music.FixupPick
import org.omarchy.music.FixupSong
import org.omarchy.music.LiveName
import org.omarchy.music.MusicTools
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip

// The Python app's tools on your songs' files (MusicTools): each a full-screen list you check before anything changes.

@Composable
fun ToolScreens(ui: Ui) {
    when (ui.tool) {
        "fixup" -> FixupScreen(ui)
        "live" -> LiveNamesScreen(ui)
        "movie" -> LiveNamesScreen(ui, movie = true)
        "lone" -> LiveNamesScreen(ui, lone = true)
        "nocover" -> NoCoversScreen(ui)
        "savecovers" -> FolderCoversScreen(ui, apply = false)
        "applycovers" -> FolderCoversScreen(ui, apply = true)
        "lrc" -> LrcScreen(ui)
        "truth" -> AlbumTruthScreen(ui)
        "empty" -> EmptyFoldersScreen(ui)
        "skip" -> SkipFoldersScreen(ui)
        "quality" -> QualityScreen(ui)
        "genres" -> GenreNamesScreen(ui)
        "lyrics" -> LyricsScanScreen(ui)
    }
    ui.identifyFor?.let { IdentifyDialog(ui, it) }
}

/** "N hidden · Show them again": the things you marked in this scan to never show, brought back (the scan looks again). */
@Composable
private fun HiddenLine(ui: Ui, scan: String) {
    org.omarchy.music.ScanIgnore.version
    val n = org.omarchy.music.ScanIgnore.count(scan)
    if (n == 0) return
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$n hidden from this scan", style = T.sub, modifier = Modifier.weight(1f))
        fun again() { val t = ui.tool; ui.tool = null; Music.scope.launch { kotlinx.coroutines.delay(60); ui.tool = t } }
        var see by remember { mutableStateOf(false) }
        Pill("See them…", quiet = true) { see = true }
        Pill("Show them all again", quiet = true) { org.omarchy.music.ScanIgnore.clear(scan); again() }
        // (the scan is run again only when the list is shut, so it isn't rebuilt under the list at each one shown)
        var any by remember { mutableStateOf(false) }
        if (see) ScanHiddenDialog(scan, { null }, { any = true }) { see = false; if (any) { any = false; again() } }
    }
}

/** Fix albums and artists: albums split by featured artists, albums beside their deluxe edition, singles of songs on an
 *  album you have. Each: Change (as shown), Leave alone, or another album; then the files moved to the right folders. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FixupScreen(ui: Ui) {
    val close = { ui.tool = null }
    var status by remember { mutableStateOf("Reading your songs' tags…") }
    var plan by remember { mutableStateOf<Triple<List<FixupChange>, List<FixupSong>, Int>?>(null) }
    val pick = remember { mutableStateMapOf<Int, FixupPick>() }
    var moves by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var report by remember { mutableStateOf<List<String>?>(null) }
    var working by remember { mutableStateOf(false) }
    val hidden = remember { mutableStateMapOf<Int, Boolean>() }
    LaunchedEffect(Unit) {
        Music.bg({ MusicTools.fixupScan { s -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { status = s } } }) { r, e ->
            if (r == null) { report = listOf("Couldn't scan: ${e?.message}"); return@bg }
            plan = r
            org.omarchy.music.fixupDefaults(r.first).forEachIndexed { i, on -> pick[i] = if (on) FixupPick.Change else FixupPick.Leave }
        }
    }
    FullScreen("Fix albums and artists", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            if (org.omarchy.music.CoverGuard.prevented) Text(org.omarchy.music.CoverGuard.NOTE, style = T.sub.copy(color = C.accent),
                modifier = Modifier.padding(bottom = 6.dp))
            val p = plan
            Text(when {
                report != null -> report!!.first()
                working -> "Changing them…"
                p == null -> status
                moves != null -> "${moves!!.size} file${if (moves!!.size != 1) "s" else ""} would be better in another folder: Move puts each with its album"
                p.first.isEmpty() -> "Nothing to fix: no split albums, editions or singles" + if (p.third > 0) " (${p.third} in folders left alone)" else ""
                else -> "${p.first.size - hidden.size} song${if (p.first.size - hidden.size != 1) "s" else ""} to fix in the files' tags (titles are never changed). " +
                    "Change as shown, Leave alone, or pick another album" + if (p.third > 0) " · ${p.third} in folders left alone" else ""
            }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            if (report == null && moves == null) HiddenLine(ui, "fixup")
            val byFile = songsByFile()
            when {
                report != null -> LazyColumn(Modifier.weight(1f)) { items(report!!.drop(1)) { Text(it, style = T.body, modifier = Modifier.padding(vertical = 4.dp)) } }
                moves != null -> LazyColumn(Modifier.weight(1f)) { items(moves!!) { (a, b) ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(a.substringAfterLast('/'), style = T.title)
                        Text("→ ${b.substringBeforeLast('/')}", style = T.sub)
                    }
                } }
                p != null && !working -> LazyColumn(Modifier.weight(1f)) {
                    items(p.first.size) { i ->
                        val names = libraryNames()
                        val c = p.first[i]
                        if (hidden[i] == true) { HiddenUndo(c.title) {
                            org.omarchy.music.ScanIgnore.remove("fixup", org.omarchy.music.ScanIgnore.fixupKey(c)); hidden.remove(i); pick[i] = FixupPick.Change }
                            return@items }
                        val now = pick[i] ?: FixupPick.Change
                        val song = byFile[fileKey(c.file)]
                        ScanSong(song, c.title, c.old.get("artist").ifEmpty { song?.artist.orEmpty() }, art = song?.let { artModel(it) } ?: FileArt(c.file)) {
                            Text(c.why, style = T.sub)
                            for ((k, v) in c.new) Text("$k: ${c.old.get(k).ifEmpty { "(none)" }} → ${v.ifEmpty { "(none)" }}", style = T.sub)
                            if (c.unsure) Text("Not sure of this one: check it", style = T.sub.copy(color = C.red))
                            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Chip("Change", now is FixupPick.Change) { pick[i] = FixupPick.Change }
                                Chip("Leave alone", now is FixupPick.Leave) { pick[i] = FixupPick.Leave }
                                for (o in c.others.orEmpty()) Chip(o, now is FixupPick.Other && now.name == o) { pick[i] = FixupPick.Other(o) }
                                if (now is FixupPick.Other && now.own) Chip(now.name, true) {}
                                val albumRow = org.omarchy.music.fixupAlbumRow(c)
                                ChooseYourself(if (albumRow) "Type an album" else "Type an artist",
                                    if (albumRow) names.albums else names.artists) { pick[i] = FixupPick.Other(it, own = true) }
                                Chip("Never show", false) {
                                    org.omarchy.music.ScanIgnore.add("fixup", org.omarchy.music.ScanIgnore.fixupKey(c)); pick[i] = FixupPick.Leave; hidden[i] = true }
                                // "Same cover as": the other album's cover beside it, to see at once if they really are one
                                c.sameCover?.let { other ->
                                    Box(Modifier.align(Alignment.CenterVertically)) { ArtImage(FileArt(other), 44.dp) }
                                }
                            }
                        }
                    }
                }
                else -> Spacer(Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill(if (report != null) "Done" else "Cancel", quiet = true) { close() }
                if (p != null && report == null && !working && moves == null && p.first.isNotEmpty()) Pill("Change ${pick.values.count { it !is FixupPick.Leave }}") {
                    working = true
                    val picks = p.first.indices.map { pick[it] ?: FixupPick.Change }
                    Music.bg({
                        val chosen = org.omarchy.music.fixupWithOthers(p.first, picks)
                        val (done, failed) = MusicTools.fixupApply(chosen)
                        Triple(done, failed, MusicTools.fixupMovesFor(chosen, p.second))
                    }) { r, e ->
                        working = false
                        if (r == null) { report = listOf("Couldn't change them: ${e?.message}"); return@bg }
                        Music.rescan()
                        if (r.third.isNotEmpty() && r.second.isEmpty()) moves = r.third
                        else report = listOf("Changed ${r.first} song${if (r.first != 1) "s" else ""}") + r.second
                    }
                }
                if (moves != null && report == null && !working) {
                    Pill("Leave them", quiet = true) { report = listOf("Changed: the files stay where they are") }
                    Pill("Move") {
                        working = true
                        Music.bg({ MusicTools.moveFiles(moves!!) }) { r, e ->
                            working = false
                            report = listOf(if (r != null) "Moved ${r.first} file${if (r.first != 1) "s" else ""}" else "Couldn't move them: ${e?.message}") + (r?.second ?: emptyList())
                        }
                    }
                }
            }
        }
    }
}

/** Live in song names: songs named as live recordings you'd rather have plain; the live part taken off, the rest kept. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LiveNamesScreen(ui: Ui, movie: Boolean = false, lone: Boolean = false) {
    val close = { ui.tool = null }
    var found by remember { mutableStateOf<List<LiveName>?>(null) }
    val pick = remember { mutableStateMapOf<Int, FixupPick>() }
    val hidden = remember { mutableStateMapOf<Int, Boolean>() }
    val scan = if (lone) "lone" else if (movie) "movie" else "live"
    var report by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { Music.bg({ MusicTools.songs().let { if (lone) MusicTools.loneFound(it) else if (movie) MusicTools.movieFound(it) else MusicTools.liveFound(it) } }) { r, e -> found = r ?: emptyList(); if (r == null) report = "Couldn't read them: ${e?.message}" } }
    FullScreen(if (lone) "Songs alone in an album" else if (movie) "Soundtrack notes in names" else "Live in song names", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            val f = found
            Text(report ?: when {
                f == null -> "Reading your songs' tags…"
                f.isEmpty() -> if (lone) "No song is alone in an album or EP" else if (movie) "No song has a soundtrack note in its name" else "No song is named as a live recording"
                lone -> "${f.size} song${if (f.size != 1) "s are" else " is"} the only one you have of ${if (f.size != 1) "their" else "its"} album or EP. Make single turns the album tag into the song's name; Keep in album leaves it (not asked again)"
                movie -> "${f.size} song${if (f.size != 1) "s have" else " has"} a note like “(From the motion picture …)” in the name. Change takes it off; Leave alone keeps the name as it is (not asked again)"
                else -> "${f.size} song${if (f.size != 1) "s are" else " is"} named as live recording${if (f.size != 1) "s" else ""}. Change makes the name plain; Leave alone keeps it as it is (not asked again)"
            }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            if (report == null) HiddenLine(ui, scan)
            val byFile = songsByFile()   // (once for the list: each row that came into view went through all your songs)
            LazyColumn(Modifier.weight(1f)) {
                items(if (report == null) f?.size ?: 0 else 0) { i ->
                    val l = f!![i]
                    if (hidden[i] == true) { HiddenUndo(l.title) {
                        org.omarchy.music.ScanIgnore.remove(scan, org.omarchy.music.ScanIgnore.fileKey(l.file)); hidden.remove(i); pick.remove(i) }
                        return@items }
                    val song = byFile[fileKey(l.file)]
                    ScanSong(song, l.title, l.artist, art = song?.let { artModel(it) } ?: FileArt(l.file)) {
                        Text(if (lone) "Make it a single: “${l.name}”" else "Renamed to “${l.name}”", style = T.sub)
                        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val now = pick[i] ?: FixupPick.Change
                            Chip(if (lone) "Make single" else "Change", now is FixupPick.Change) { pick[i] = FixupPick.Change }
                            Chip(if (lone) "Keep in album" else "Leave alone", now is FixupPick.Leave) { pick[i] = FixupPick.Leave }
                            if (now is FixupPick.Other) Chip(now.name, true) {}
                            ChooseYourself("Type the name", emptyList(), start = l.name) { pick[i] = FixupPick.Other(it, own = true) }
                            Chip("Never show", false) {
                                org.omarchy.music.ScanIgnore.add(scan, org.omarchy.music.ScanIgnore.fileKey(l.file)); pick[i] = FixupPick.Leave; hidden[i] = true }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill(if (report != null) "Done" else "Cancel", quiet = true) { close() }
                if (report == null && !f.isNullOrEmpty()) Pill(if (lone) "Make singles" else "Rename") {
                    val picks = f.indices.map { pick[it] ?: FixupPick.Change }
                    Music.bg({ if (lone) MusicTools.loneApply(f, picks) else if (movie) MusicTools.movieApply(f, picks) else MusicTools.liveApply(f, picks) }) { n, e ->
                        report = if (n != null) (if (lone) "Made $n single${if (n != 1) "s" else ""}" else "Renamed $n") else "Couldn't: ${e?.message}"; Music.rescan() }
                }
            }
        }
    }
}

/** Fix genre names: one genre spelt more than one way ("Hip-Hop/Rap", "Hip-Hop-Rap") put under one name. Each group:
 *  any of its names (the one most songs have to start with), one you type, Leave alone, or Never show. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GenreNamesScreen(ui: Ui) {
    val close = { ui.tool = null }
    var found by remember { mutableStateOf<List<MusicTools.GenreGroup>?>(null) }
    val pick = remember { mutableStateMapOf<Int, String?>() }   // absent: the group's keep; null: leave alone
    val hidden = remember { mutableStateMapOf<Int, Boolean>() }
    var report by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { Music.bg({ MusicTools.genreFound() }) { r, e -> found = r ?: emptyList(); if (r == null) report = "Couldn't read them: ${e?.message}" } }
    val allGenres = remember(Music.musicVersion) { runCatching { Music.genres().map { it.first }.filter { it != "Unknown genre" } }.getOrDefault(emptyList()) }
    FullScreen("Fix genre names", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            val f = found
            Text(report ?: when {
                f == null -> "Reading your songs' genres…"
                f.isEmpty() -> "Every genre has one name: nothing to fix"
                else -> "${f.size} genre${if (f.size != 1) "s are" else " is"} spelt more than one way. Pick the name to keep and " +
                    "every song in ${if (f.size != 1) "each" else "it"} gets it, in its file's tags" + (if (onPhone) " (on the phone, the songs the app downloaded)" else "")
            }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            if (report == null) HiddenLine(ui, "genres")
            LazyColumn(Modifier.weight(1f)) {
                items(if (report == null) f?.size ?: 0 else 0) { i ->
                    val g = f!![i]
                    if (hidden[i] == true) { HiddenUndo(g.names.joinToString(" / ")) {
                        org.omarchy.music.ScanIgnore.remove("genres", org.omarchy.music.genreKey(g.keep)); hidden.remove(i); pick.remove(i) }
                        return@items }
                    val total = g.names.sumOf { g.count(it) }
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(R.card).background(C.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                Icon(Ico.GENRE, C.accent, 22.dp)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(g.names.joinToString("  ·  "), style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(g.names.joinToString(", ") { "“$it” " + "%,d".format(g.count(it)) } + " · %,d songs".format(total), style = T.sub)
                            }
                        }
                        val now = if (i in pick) pick[i] else g.keep
                        Text(if (now == null) "Left as they are" else "All " + "%,d".format(total) + " songs become “$now”", style = T.sub,
                            modifier = Modifier.padding(start = 54.dp, top = 4.dp))
                        androidx.compose.foundation.layout.FlowRow(Modifier.padding(start = 54.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (n in g.names) Chip(n, now == n) { pick[i] = n }
                            if (now != null && now !in g.names) Chip(now, true) {}
                            Chip("Leave alone", now == null) { pick[i] = null }
                            ChooseYourself("Type the genre", allGenres, start = now ?: g.keep) { pick[i] = it }
                            Chip("Never show", false) {
                                org.omarchy.music.ScanIgnore.add("genres", org.omarchy.music.genreKey(g.keep)); pick[i] = null; hidden[i] = true }
                        }
                        androidx.compose.material3.HorizontalDivider(thickness = 0.5.dp, color = C.line, modifier = Modifier.padding(start = 54.dp, top = 8.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill(if (report != null) "Done" else "Cancel", quiet = true) { close() }
                if (report == null && !f.isNullOrEmpty()) Pill("Fix genres") {
                    val picks = f.indices.map { if (it in pick) pick[it] else f[it].keep }
                    report = "Writing the genres…"
                    Music.bg({ MusicTools.genreApply(f, picks) }) { n, e ->
                        report = if (n != null) "Changed the genre of %,d song%s".format(n, if (n != 1) "s" else "") else "Couldn't: ${e?.message}"; Music.rescan() }
                }
            }
        }
    }
}

/** Albums, EPs and singles: each release looked up for what it really is; its name made to say so. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AlbumTruthScreen(ui: Ui) {
    val close = { ui.tool = null }
    var status by remember { mutableStateOf("Looking up your releases…") }
    var rows by remember { mutableStateOf<List<org.omarchy.music.AlbumTruth.Row>?>(null) }
    val pick = remember { mutableStateMapOf<Int, String>() }   // the kind to make it, or "" left alone
    var report by remember { mutableStateOf<String?>(null) }
    val hidden = remember { mutableStateMapOf<Int, Boolean>() }
    LaunchedEffect(Unit) {
        Music.bg({ org.omarchy.music.AlbumTruth.scan { s -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { status = s } }
            .filter { !org.omarchy.music.ScanIgnore.has("truth", org.omarchy.music.ScanIgnore.albumKey(it.artist, it.album)) } }) { r, e ->
            rows = r ?: emptyList(); if (r == null) report = "Couldn't look them up: ${e?.message}"
        }
    }
    fun label(k: String) = when (k) { "single" -> "Single"; "ep" -> "EP"; else -> "Album" }
    FullScreen("Albums, EPs and singles", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            val r = rows
            Text(report ?: when {
                r == null -> status
                r.isEmpty() -> "Every release is named as what it is: nothing to change"
                else -> "${r.size} release${if (r.size != 1) "s" else ""} to check. Change gives the name " +
                    "“ - Single” or “ - EP” (or takes it off an album) so it shows in the right tab; the ones no service knows are left alone unless you pick"
            }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            if (report == null) HiddenLine(ui, "truth")
            if (report == null && !r.isNullOrEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Change all", quiet = true) { r.indices.forEach { i -> if (hidden[i] != true) r[i].truth?.let { pick[i] = it } } }
                Pill("Leave all alone", quiet = true) { r.indices.forEach { pick[it] = "" } }
            }
            LazyColumn(Modifier.weight(1f)) {
                items(if (report == null) r?.size ?: 0 else 0) { i ->
                    val row = r!![i]
                    if (hidden[i] == true) return@items
                    val now = pick[i] ?: row.truth ?: ""
                    ScanSong(null, row.album, "${row.artist} · ${row.songs.size} song${if (row.songs.size != 1) "s" else ""}",
                        art = row.songs.firstOrNull()?.let { artModel(it) }) {
                        Text("Now ${label(row.now)}", style = T.sub)
                        Text(if (row.truth == null) "No service knows it: not sure. Pick what it is, or leave it"
                            else "${row.source}: ${label(row.truth)}" + (row.tracks?.let { " of $it song${if (it != 1) "s" else ""}" } ?: "") +
                                " → “${org.omarchy.music.AlbumTruth.named(row.album, row.truth)}”", style = T.sub)
                        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("Leave alone", now.isEmpty()) { pick[i] = "" }
                            for (k in listOf("album", "ep", "single")) Chip(label(k), now == k) { pick[i] = k }
                            Chip("Never show", false) {
                                org.omarchy.music.ScanIgnore.add("truth", org.omarchy.music.ScanIgnore.albumKey(row.artist, row.album)); pick[i] = ""; hidden[i] = true }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill(if (report != null) "Done" else "Cancel", quiet = true) { close() }
                if (report == null && !r.isNullOrEmpty()) Pill("Change") {
                    var n = 0
                    r.forEachIndexed { i, row ->
                        val k = pick[i] ?: row.truth ?: ""
                        if (k.isEmpty()) return@forEachIndexed
                        val name = org.omarchy.music.AlbumTruth.named(row.album, k)
                        if (name != row.album) { Music.editTags(row.songs, mapOf("album" to name)); n++ }
                    }
                    report = if (n > 0) "Renaming $n release${if (n != 1) "s" else ""}: they move to the right tab as the tags are written" else "Nothing changed"
                }
            }
        }
    }
}

/** Songs without covers: each album whose songs show no cover anywhere, with Pick a cover (the Cover… dialog), one
 *  album or all of them in turn. The list is looked at again after each pick. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun NoCoversScreen(ui: Ui) {
    val close = { ui.tool = null }
    var status by remember { mutableStateOf("Looking at your covers…") }
    var found by remember { mutableStateOf<List<List<org.omarchy.music.Track>>?>(null) }
    val picking = ui.coverFor != null
    val justHidden = remember { androidx.compose.runtime.mutableStateListOf<String>() }   // Never show just now: Undo
    LaunchedEffect(picking) {
        if (picking) return@LaunchedEffect
        Music.bg({ MusicTools.noCovers { s -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { status = s } } }) { r, e ->
            found = r ?: emptyList(); if (r == null) status = "Couldn't look: ${e?.message}"
        }
    }
    org.omarchy.music.ScanIgnore.version
    FullScreen("Songs without covers", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            val f = found
            Text(when {
                f == null -> status
                f.isEmpty() -> "Every song has a cover"
                else -> "${f.size} album${if (f.size != 1) "s" else ""} (${f.sumOf { it.size }} songs) show no cover. Pick one for each: " +
                    "it's searched for you, or choose a picture of your own"
            }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            HiddenLine(ui, "nocover")
            LazyColumn(Modifier.weight(1f)) {
                items(f.orEmpty()) { songs ->
                    val t = songs[0]
                    val key = org.omarchy.music.ScanIgnore.albumKey(t.artist, t.album.ifEmpty { t.title })
                    if (org.omarchy.music.ScanIgnore.has("nocover", key)) {
                        if (key in justHidden) HiddenUndo(t.album.ifEmpty { t.title }) { org.omarchy.music.ScanIgnore.remove("nocover", key); justHidden -= key }
                        return@items
                    }
                    ScanSong(if (songs.size == 1) t else null, t.album.ifEmpty { t.title },
                        "${t.artist} · ${songs.size} song${if (songs.size != 1) "s" else ""}", art = null) {
                        Text("No cover anywhere: not in the files, nor picked", style = T.sub)
                        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("Pick a cover", false) { ui.coverFor = listOf(songs) }
                            Chip("Never show", false) { org.omarchy.music.ScanIgnore.add("nocover", key); justHidden += key }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill("Done", quiet = true) { close() }
                if (!f.isNullOrEmpty()) Pill("Fix them all…") { ui.coverFor = f.filter { g -> !org.omarchy.music.ScanIgnore.has("nocover",
                    org.omarchy.music.ScanIgnore.albumKey(g[0].artist, g[0].album.ifEmpty { g[0].title })) } }
            }
        }
    }
}

/** The lyrics scanner: Find lyrics (with Stop and how far it's got), how it stands, the songs with words but no timing
 *  (auto-sync, at the top so they aren't under the long list), then the songs it found nothing for, each with Leave alone
 *  (remembered), Instrumental, Enter lyrics (typed in, into the file or kept in the app), Search the web (your browser, for
 *  you to read) and Search again (the lyrics sites once more, with a looser title). Streamed songs aren't in it. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LyricsScanScreen(ui: Ui) {
    val close = { ui.tool = null }
    val ls = org.omarchy.music.LyricsScan
    val progress = ls.progress
    var list by remember { mutableStateOf<List<org.omarchy.music.Track>?>(null) }
    var leftCount by remember { mutableStateOf(0) }
    val justLeft = remember { mutableStateMapOf<String, org.omarchy.music.Track>() }   // left alone just now: Undo
    val typing = remember { mutableStateMapOf<String, String>() }                       // Enter lyrics: what's typed so far
    val searching = remember { mutableStateListOf<String>() }
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    LaunchedEffect(ls.version, progress == null) {
        ls.recount()
        if (progress == null) Music.bg({ ls.notFound() to ls.leftCount() }) { r, _ -> list = r?.first ?: emptyList(); leftCount = r?.second ?: 0 }
    }
    FullScreen("Lyrics", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text("Finds each song's lyrics (the file's own, Genius, Musixmatch through Tidal, LRCLIB) and writes them into the song's " +
                "file, timed lines when there are some, so any player shows them. " +
                (if (onPhone) "On the phone that's the songs the app downloaded; Android keeps your other files to themselves, so their lyrics stay in the app (offline too)."
                else "Songs whose file the app can't change keep theirs in the app.") +
                " Songs with lyrics in their file already are skipped. Streamed songs aren't in this list (there's no file to write " +
                "into): their lyrics are found when you play them and kept in the app, offline too.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            ls.counts?.let { c ->
                Text("Lyrics in files: %,d · kept in the app: %,d · still to find: %,d".format(c.inFiles, c.inApp, c.toFind) +
                    (if (c.instrumental > 0) " · %,d instrumental".format(c.instrumental) else ""), style = T.sub.copy(color = C.accent))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (progress != null) {
                    Pill("Stop", quiet = true) { ls.stop() }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(if (progress.second > 0) "Finding lyrics… %,d of %,d".format(progress.first, progress.second) else "Finding lyrics…", style = T.sub)
                        if (ls.nowSong.isNotEmpty()) Text(ls.nowSong, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Pill("Find lyrics") { ls.start() }
            }
            if (leftCount > 0) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$leftCount left alone", style = T.sub, modifier = Modifier.weight(1f))
                Pill("Show them again", quiet = true) { ls.showLeftAgain() }
            }
            val f = list
            LazyColumn(Modifier.weight(1f)) {
                // Auto-sync at work (either job): how far, and Stop
                if (progress == null && org.omarchy.music.LyricsAutoSync.progress != null) item { AutoSyncRunning() }
                // The songs with their words but no timing, with auto-sync: first, above the (long) list of songs with none
                if (progress == null) item { UntimedLyrics(ui) }
                if (progress == null) item { AutoSyncDone() }
                if (progress == null && f != null) item {
                    Text(if (f.isEmpty()) "No songs without lyrics: each one has them, or you've said what to do with it"
                        else "No lyrics at all: ${f.size} song${if (f.size != 1) "s" else ""}", style = T.section, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                }
                // The songs with no lyrics: auto-sync can listen for their words
                if (progress == null && !f.isNullOrEmpty()) item { HearLyrics(ui) }
                items(if (progress == null) f.orEmpty() else emptyList()) { t ->
                    val key = ls.keyOf(t)
                    if (key in justLeft) { HiddenUndo(t.title) { ls.unleave(t); justLeft.remove(key) }; return@items }
                    val st = ls.stateOf(t)
                    if (st != org.omarchy.music.LyricsScan.NONE) {   // dealt with just now (found, typed in)
                        Text("“${t.title}”: " + if (st == org.omarchy.music.LyricsScan.INSTRUMENTAL) "instrumental" else "has its lyrics now",
                            style = T.sub, modifier = Modifier.padding(vertical = 6.dp))
                        return@items
                    }
                    ScanSong(t, t.title, t.artist) {
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("Leave alone", false) { ls.leave(t); justLeft[key] = t }
                            Chip("Instrumental", false) { ls.leave(t, instrumental = true) }
                            Chip("Enter lyrics", key in typing) { if (key in typing) typing.remove(key) else typing[key] = "" }
                            Chip("Search the web", false) { runCatching { links.openUri(ls.webSearch(t)) } }
                            Chip(if (key in searching) "Searching…" else "Search again", false) {
                                if (key !in searching) { searching += key; ls.searchAgain(t) { searching -= key } }
                            }
                        }
                        typing[key]?.let { text ->
                            androidx.compose.material3.OutlinedTextField(text, { typing[key] = it }, minLines = 4, maxLines = 12,
                                placeholder = { Text("Type or paste the lyrics") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).typing())
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                                Pill("Cancel", quiet = true) { typing.remove(key) }
                                Pill("Save") { if (text.isNotBlank()) { ls.enter(t, text); typing.remove(key) } }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill("Done", quiet = true) { close() }
            }
        }
    }
}

/** Auto-sync started from Lyrics (the listening model fetched first, once you've said yes to the download). */
private fun startAutoSync(ui: Ui, job: String, again: Boolean) {
    val auto = org.omarchy.music.LyricsAutoSync
    if (auto.modelReady) auto.start(job, again)
    else ui.confirm = ("Auto-sync listens with a speech recognition model (NVIDIA's Parakeet, free under CC BY 4.0) that " +
        "runs on your $DEVICE. It's ${org.omarchy.music.LyricHearing.SIZE} to download, once; then nothing more is " +
        "fetched for it, and your songs never leave the $DEVICE. Download it and start?") to { auto.start(job, again) }
}

/** Auto-sync at work: what it's doing, the song, how far, and Stop (what's done is kept; the next start carries on). */
@Composable
private fun AutoSyncRunning() {
    val auto = org.omarchy.music.LyricsAutoSync
    val running = auto.progress ?: return
    val what = if (auto.kind == org.omarchy.music.LyricsAutoSync.WORDS) "Listening for lyrics" else "Timing lyrics"
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Pill("Stop", quiet = true) { auto.stop() }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(auto.doing.ifEmpty { if (running.second > 0) "$what… %,d of %,d".format(running.first, running.second) else "$what…" }, style = T.sub)
            if (auto.nowSong.isNotEmpty()) Text(auto.nowSong, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Lyrics › the songs with no lyrics: auto-sync listens to them and writes down the words it hears (LyricsAutoSync.WORDS). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun HearLyrics(ui: Ui) {
    val auto = org.omarchy.music.LyricsAutoSync
    var songs by remember { mutableStateOf<List<org.omarchy.music.Track>?>(null) }
    LaunchedEffect(auto.version, org.omarchy.music.LyricsScan.version, auto.progress == null) {
        if (auto.progress == null) Music.bg({ auto.wordless() }) { r, _ -> songs = r ?: emptyList() }
    }
    val s = songs
    if (s.isNullOrEmpty() || auto.progress != null) return
    val failed = s.count { auto.stateOf(it)?.state == org.omarchy.music.LyricsAutoSync.FAILED }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text("Auto-sync can listen to ${if (s.size == 1) "this one" else "these %,d".format(s.size)} and write down the words " +
            "it hears, timed to the song, on this $DEVICE: a first go, to correct with Edit in the Lyrics tab (it marks them " +
            "\"Heard by Radon\"). English songs only. They go into the song's file like any lyrics.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Listen for their lyrics") { startAutoSync(ui, org.omarchy.music.LyricsAutoSync.WORDS, false) }
            if (failed > 0) Pill("Try the $failed it couldn't again", quiet = true) { startAutoSync(ui, org.omarchy.music.LyricsAutoSync.WORDS, true) }
        }
    }
}

/** Lyrics › the songs with their words but no timing, and auto-sync: timing looked up once more, else the song listened
 *  to and its lines timed by the app (LyricsAutoSync.TIMING). How many, Start, and the songs with what happened to each.
 *  Songs it has timed aren't here any more (they have timing): only the ones left are done by the next start. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun UntimedLyrics(ui: Ui) {
    val auto = org.omarchy.music.LyricsAutoSync
    val running = auto.progress
    var waiting by remember { mutableStateOf<List<org.omarchy.music.Track>?>(null) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(auto.version, org.omarchy.music.LyricsScan.version, running == null) {
        if (running == null) Music.bg({ auto.waiting() }) { r, _ -> waiting = r ?: emptyList() }
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        val w = waiting
        Text(if (w == null) "Lyrics but no timing: counting…" else "Lyrics but no timing: ${w.size} song${if (w.size != 1) "s" else ""}",
            style = T.section, modifier = Modifier.padding(bottom = 4.dp))
        Text("These have their words but not the times each line is sung. Auto-sync looks each one up once more, and the " +
            "ones nobody has timed (your unreleased songs) it listens to: it hears the words being sung and when, on this " +
            "$DEVICE (nothing is sent anywhere), and times the lines itself. The timed lyrics go into the song's file like " +
            "any lyrics (Sync takes them to your other device), and the Lyrics tab marks them \"Timed by Radon\". " +
            "Songs done are kept done: each start only does the ones left. It takes a while: " +
            (if (onPhone) "about 10 to 30 seconds a song on the phone." else "a few seconds a song on the PC."),
            style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
        if (running != null || w.isNullOrEmpty()) return@Column
        val failed = w.count { auto.stateOf(it)?.state == org.omarchy.music.LyricsAutoSync.FAILED }
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Start auto-syncing missing synced lyrics") { startAutoSync(ui, org.omarchy.music.LyricsAutoSync.TIMING, false) }
            if (failed > 0) Pill("Try the $failed it couldn't again", quiet = true) { startAutoSync(ui, org.omarchy.music.LyricsAutoSync.TIMING, true) }
            Pill(if (open) "Hide the songs" else "Show the songs", quiet = true) { open = !open }
        }
        if (open) for (t in w.take(300)) {
            val s = auto.stateOf(t)
            val note = if (s?.state == org.omarchy.music.LyricsAutoSync.FAILED) "couldn't time it: ${s.why}" else "waiting"
            Text("“${t.title}” · ${t.artist.split(",")[0].trim()} · $note", style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 3.dp))
        }
        if (open && w.size > 300) Text("…and ${w.size - 300} more", style = T.sub)
    }
}

/** Lyrics › what auto-sync has done: each song timed by listening, timed lyrics found online, or lyrics heard. */
@Composable
private fun AutoSyncDone() {
    val auto = org.omarchy.music.LyricsAutoSync
    var done by remember { mutableStateOf<List<org.omarchy.music.AutoSyncSong>>(emptyList()) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(auto.version) { Music.bg({ auto.done() }) { r, _ -> done = r ?: emptyList() } }
    if (done.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Done by auto-sync: %,d song%s".format(done.size, if (done.size != 1) "s" else ""), style = T.section, modifier = Modifier.weight(1f))
            Pill(if (open) "Hide them" else "Show them", quiet = true) { open = !open }
        }
        if (open) for (s in done.take(300)) {
            val what = when (s.state) {
                org.omarchy.music.LyricsAutoSync.FOUND -> "timed lyrics found online"
                org.omarchy.music.LyricsAutoSync.HEARD -> "lyrics heard"
                else -> "timed by listening"
            }
            Text("“${s.title}” · ${s.artist.split(",")[0].trim()} · $what", style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 3.dp))
        }
        if (open && done.size > 300) Text("…and ${done.size - 300} more", style = T.sub)
    }
}

/** Empty folders: folders in your music folders with no songs left in them; you pick which go to the Recycle Bin. */
@Composable
private fun EmptyFoldersScreen(ui: Ui) {
    val close = { ui.tool = null }
    var found by remember { mutableStateOf<List<EmptyFolder>?>(null) }
    val pick = remember { mutableStateMapOf<Int, Boolean>() }
    var report by remember { mutableStateOf<String?>(null) }
    val hidden = remember { mutableStateMapOf<Int, Boolean>() }
    LaunchedEffect(Unit) { Music.bg({ MusicTools.emptyScan() }) { r, e -> found = r ?: emptyList(); if (r == null) report = "Couldn't look: ${e?.message}" } }
    FullScreen("Empty folders", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            val f = found
            Text(report ?: when {
                f == null -> "Looking through your music folders…"
                f.isEmpty() -> "No empty folders: every folder has songs in it"
                else -> "${f.size} folder${if (f.size != 1) "s have" else " has"} no songs left in ${if (f.size != 1) "them" else "it"} (only pictures, lyrics and the like). Tick the ones to delete"
            }, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            if (report == null) HiddenLine(ui, "empty")
            LazyColumn(Modifier.weight(1f)) {
                items(if (report == null) f?.size ?: 0 else 0) { i ->
                    val d = f!![i]
                    if (hidden[i] == true) { HiddenUndo(d.folder) { org.omarchy.music.ScanIgnore.remove("empty", d.folder); hidden.remove(i); pick.remove(i) }
                        return@items }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(pick[i] ?: true, { pick[i] = it })
                        Pill("Never show", quiet = true) { org.omarchy.music.ScanIgnore.add("empty", d.folder); pick[i] = false; hidden[i] = true }
                        Spacer(Modifier.padding(start = 6.dp))
                        Column {
                            Text(d.folder, style = T.body)
                            Text("%.1f MB · %s".format(d.bytes / 1e6, d.files.take(4).joinToString().ifEmpty { "nothing in it" }), style = T.sub)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill(if (report != null) "Done" else "Cancel", quiet = true) { close() }
                if (report == null && !f.isNullOrEmpty()) Pill("Delete") {
                    val chosen = f.filterIndexed { i, _ -> pick[i] ?: true }
                    ui.confirm = "Delete ${chosen.size} empty folder${if (chosen.size != 1) "s" else ""}?" + (if (onPhone) " On the phone there's no Recycle Bin: they're deleted for good, with what's left in them (pictures, lyrics files)." else " They go to $TRASH.") to {
                        Music.bg({ MusicTools.emptyRemove(chosen) }) { n, e -> report = if (n != null) "$n folder${if (n != 1) "s" else ""} to $TRASH" else "Couldn't: ${e?.message}" }
                    }
                }
            }
        }
    }
}

/** Folders to leave alone: no scan here touches or looks in them, and no songs are moved into them. */
@Composable
private fun SkipFoldersScreen(ui: Ui) {
    val close = { ui.tool = null }
    val list = remember { mutableStateListOf<String>().apply { addAll(MusicTools.skip) } }
    val counts = remember { Music.folderSongs().map { (f, s) -> org.omarchy.music.ui.fullFolderPath(f.trimEnd('/')).replace('\\', '/') to s.size } }
    FullScreen("Folders to leave alone", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text("Fix albums and artists, the tag scanner, Empty folders and Live in song names never touch the songs in these folders, " +
                "and no songs are moved into them: unreleased songs, sessions…", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(counts.size) { i ->
                    val (f, n) = counts[i]
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(f in list, { if (it) list += f else list -= f })
                        Column { Text(f, style = T.body); Text("$n song${if (n != 1) "s" else ""}", style = T.sub) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill("Cancel", quiet = true) { close() }
                Pill("Save") { MusicTools.chooseSkip(list.toList()); close() }
            }
        }
    }
}

/** Loudness check › Show…: the songs clipped or not the hi-res they say, the worst first. */
@Composable
private fun QualityScreen(ui: Ui) {
    val list = remember { org.omarchy.music.QualityCheck.flagged() }
    org.omarchy.music.ScanIgnore.version
    FullScreen("Loudness check", { ui.tool = null }) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            item { HiddenLine(ui, "quality") }
            items(list.filter { !org.omarchy.music.ScanIgnore.has("quality", org.omarchy.music.ScanIgnore.fileKey(it.first)) }) { (f, r) ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Pill("It's fine: hide it", quiet = true) { org.omarchy.music.ScanIgnore.add("quality", org.omarchy.music.ScanIgnore.fileKey(f)) }
                    Text(f.substringAfterLast('/').substringAfterLast('\\'), style = T.title)
                    Text(listOfNotNull(if (r.clipped > 0) "clipped (${"%,d".format(r.clipped)} samples at full scale)" else null,
                        r.fake.ifEmpty { null }, r.peak?.let { "peak ${it} dBFS" }).joinToString(" · "), style = T.sub)
                    Text(f.substringBeforeLast('/'), style = T.sub)
                }
            }
        }
    }
}

/** Identify by sound…: what the song is by its sound (AcoustID); Use these tags writes them into its file. */
@Composable
private fun IdentifyDialog(ui: Ui, t: org.omarchy.music.Track) {
    var got by remember { mutableStateOf<List<org.omarchy.music.QualityCheck.Identified>?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    val file = t.file ?: Music.lib.items[t.id]?.file
    LaunchedEffect(t.id) {
        if (file == null) { err = "Only a song's file can be identified"; return@LaunchedEffect }
        Music.bg({ org.omarchy.music.QualityCheck.identify(file, t.duration.toInt()) }) { r, e -> got = r; err = e?.message?.take(160) }
    }
    AlertDialog(onDismissRequest = { ui.identifyFor = null }, containerColor = C.light,
        title = { Text("Identify by sound", style = T.title) },
        text = {
            Column {
                Text(err ?: when {
                    got == null -> "Listening to “${t.title}”…"
                    got!!.isEmpty() -> "AcoustID doesn't know this song"
                    file != null && !org.omarchy.music.FileTags.canWrite(file) -> "What it sounds like (the likeliest first). The phone can " +
                        "only change the tags of its own downloads, so this one's are shown but can't be written"
                    else -> "What it sounds like (the likeliest first): pick one to use its tags"
                }, style = T.sub)
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(got.orEmpty()) { r ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = file != null && org.omarchy.music.FileTags.canWrite(file)) {
                            val f = file ?: return@clickable
                            Music.bg({ org.omarchy.music.TagSync.write(Music.ctx, f, mapOf("title" to r.title, "artist" to r.artist) +
                                (if (r.album.isNotEmpty()) mapOf("album" to r.album) else emptyMap())) }) { ok, _ ->
                                Music.toast(if (ok == true) "Tagged: ${r.title} — ${r.artist}" else "Couldn't write its tags"); Music.rescan()
                            }
                            ui.identifyFor = null
                        }.padding(vertical = 6.dp)) {
                            Text("${r.title} — ${r.artist}", style = T.body)
                            Text(listOf(r.album, r.type, "${(r.score * 100).toInt()}%").filter { it.isNotEmpty() }.joinToString(" · "), style = T.sub)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ ui.identifyFor = null }) { Text("Close", color = C.muted) } })
}


/** One song in a scan's list, drawn as in My music (its cover, its name, who by, its length), with what the scan has to
 *  say about it and its buttons underneath, lined up under the name; a thin line between songs. */
@Composable
private fun ScanSong(t: org.omarchy.music.Track?, title: String, sub: String, art: Any? = t?.let { artModel(it) },
                     content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(art, 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (t != null && t.duration > 0) Text(org.omarchy.music.fmtTime(t.duration), style = T.time, modifier = Modifier.padding(end = 6.dp))
        }
        Column(Modifier.fillMaxWidth().padding(start = 62.dp, end = 4.dp, bottom = 8.dp), content = content)
        androidx.compose.material3.HorizontalDivider(thickness = 0.5.dp, color = C.line, modifier = Modifier.padding(start = 62.dp))
    }
}

/** Your songs by their file, to show a scan's songs with their covers. */
@Composable
private fun songsByFile(): Map<String, org.omarchy.music.Track> =
    remember(Music.songsVersion) { runCatching { Music.mySongs().filter { it.file != null }.associateBy { fileKey(it.file!!) } }.getOrDefault(emptyMap()) }

/** A file's address the same however it's written (C:\\Music\\x.flac, C:/Music/x.flac, file:///…, any case on Windows). */
private fun fileKey(f: String): String = f.removePrefix("file:///").removePrefix("file://").replace('\\', '/').lowercase()


/** Something just marked Never show: one line saying so, with Undo (in case it was the wrong one). */
@Composable
fun HiddenUndo(name: String, undo: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("“$name” won't be shown again", style = T.sub, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Chip("Undo", false) { undo() }
    }
}

/** Choose yourself…: when none of a scan's choices is right, type your own; what you type is matched as you go (your
 *  albums or artists), and Use it (or a match) picks it. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChooseYourself(hint: String, names: List<String>, start: String = "", picked: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Chip("Choose yourself…", open) { open = !open }
    if (!open) return
    var text by remember { mutableStateOf(start) }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        androidx.compose.material3.OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text(hint) },
            trailingIcon = { MicButton { said -> text = said } },
            modifier = Modifier.fillMaxWidth().typing())
        val q = org.omarchy.music.norm(text)
        val hits = remember(q, names) { if (q.isEmpty()) emptyList() else names.filter { q in org.omarchy.music.norm(it) }
            .sortedBy { !org.omarchy.music.norm(it).startsWith(q) }.take(6) }
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (h in hits) Chip(h, false) { picked(h); open = false }
            if (text.isNotBlank()) Chip("Use “${text.trim()}”", false) { picked(text.trim()); open = false }
        }
    }
}

/** Your albums' and artists' names, for Choose yourself's matches. */
private class LibraryNames(val albums: List<String>, val artists: List<String>)

@Composable
private fun libraryNames(): LibraryNames = remember(Music.musicVersion) {
    val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList())
    LibraryNames(songs.map { it.album.trim() }.filter { it.isNotEmpty() }.distinct().sorted(),
        songs.flatMap { org.omarchy.music.splitArtists(it.artist) }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted())
}


/** Save covers into folders / Covers from folders: one press, then what it did. */
@Composable
private fun FolderCoversScreen(ui: Ui, apply: Boolean) {
    val close = { ui.tool = null }
    var status by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<org.omarchy.music.FolderCovers.Done?>(null) }
    val title = if (apply) "Covers from folders" else "Save covers into folders"
    FullScreen(title, close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            if (apply && org.omarchy.music.CoverGuard.prevented) Text(org.omarchy.music.CoverGuard.NOTE, style = T.sub.copy(color = C.accent),
                modifier = Modifier.padding(bottom = 6.dp))
            val d = done
            Text(when {
                running -> status.ifEmpty { "Starting…" }
                d != null && apply -> "%,d song%s got %s cover put into the file · %,d had one already · %,d with no cover picture to use · %,d couldn't be changed".format(
                    d.saved, if (d.saved != 1) "s" else "", if (d.saved != 1) "their" else "its", d.had, d.none, d.failed)
                d != null -> "%,d cover%s saved into folders · %,d had one already · %,d with no cover anywhere · %,d couldn't be saved".format(
                    d.saved, if (d.saved != 1) "s" else "", d.had, d.none, d.failed)
                apply -> "Each song with no cover in its file gets the cover picture in its folder (its album's, EP's or single's own " +
                    "picture if the folder holds several, or the folder's only picture), or else the cover you picked for it in the " +
                    "app. Each one is read back from the file after, so the count is of covers that are really in. Songs with a " +
                    "cover already are left as they are."
                else -> "One picture of each album, EP and single goes into its folder beside its songs, taken from a song's own " +
                    "cover (one a release, however many songs). Releases with a picture there already are left as they are."
            }, style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
            d?.notes?.forEach { Text(it, style = T.sub) }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (!running && d == null) Pill("Start") {
                    running = true
                    Music.bg({
                        val p: (String) -> Unit = { s -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { status = s } }
                        if (apply) org.omarchy.music.FolderCovers.apply(p) else org.omarchy.music.FolderCovers.save(p)
                    }) { r, e ->
                        running = false
                        done = r ?: org.omarchy.music.FolderCovers.Done(0, 0, 0, 0, listOf("Couldn't finish: ${e?.message}"))
                        if (apply && (r?.saved ?: 0) > 0) Music.rescan()
                    }
                }
                if (!running) Pill(if (d == null) "Cancel" else "Done", quiet = d == null) { close() }
            }
        }
    }
}


/** Lyrics files (.lrc): one press, then what it did. */
@Composable
private fun LrcScreen(ui: Ui) {
    val close = { ui.tool = null }
    var status by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<org.omarchy.music.LrcFiles.Done?>(null) }
    FullScreen("Lyrics files (.lrc)", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            val d = done
            Text(when {
                running -> status.ifEmpty { "Starting…" }
                d != null -> ("%,d lyrics file%s saved · %,d replaced with the song's lyrics · %,d the same already · " +
                    "%,d with no lyrics in the file · %,d couldn't be saved").format(d.saved, if (d.saved != 1) "s" else "", d.replaced,
                    d.same, d.none, d.failed) + if (d.timedKept > 0) " · %,d timed .lrc kept (the song's file has only the words)".format(d.timedKept) else ""
                else -> "Each song with lyrics in its file gets a .lrc of the same name beside it: its timed lines when it has " +
                    "them, else its words. A .lrc that's there already is replaced with the lyrics in the song's file, so " +
                    "lyrics you've edited reach it (a timed .lrc isn't replaced by words without times)."
            }, style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
            d?.notes?.forEach { Text(it, style = T.sub) }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (!running && d == null) Pill("Start") {
                    running = true
                    Music.bg({ org.omarchy.music.LrcFiles.save { s -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { status = s } } }) { r, e ->
                        running = false
                        done = r ?: org.omarchy.music.LrcFiles.Done(0, 0, 0, 0, 0, 0, listOf("Couldn't finish: ${e?.message}"))
                    }
                }
                if (!running) Pill(if (d == null) "Cancel" else "Done", quiet = d == null) { close() }
            }
        }
    }
}

