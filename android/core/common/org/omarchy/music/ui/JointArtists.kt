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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.AutoMonoSkip
import org.omarchy.music.AutoMonoSkipRules
import org.omarchy.music.ClipRules
import org.omarchy.music.DuplicateSong
import org.omarchy.music.Music
import org.omarchy.music.PlaysApart
import org.omarchy.music.ScanIgnore
import org.omarchy.music.ScanIgnoreRules
import org.omarchy.music.StatHideRules
import org.omarchy.music.StatHides
import org.omarchy.music.StatPickRules
import org.omarchy.music.Stats
import org.omarchy.music.Track
import org.omarchy.music.TransitionPairRules
import org.omarchy.music.TransitionPairs
import org.omarchy.music.YourCopies
import org.omarchy.music.cleanTitle
import org.omarchy.music.duplicateSongsPlan
import org.omarchy.music.jointCredits
import org.omarchy.music.norm
import org.omarchy.music.ownArtists
import org.omarchy.music.pairKey
import org.omarchy.music.similarArtists
import org.omarchy.music.songPickKey

/** The pairs in your plays (and songs) Most played can't tell the main artist of. */
fun jointCreditsNow(): List<Triple<String, List<String>, String?>> {
    val credits = HashMap<String, Int>()
    for (s in Stats.songs) credits.merge(s.artist, s.plays, Int::plus)
    val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList())
    for (t in songs) credits.merge(t.artist, 0, Int::plus)
    return jointCredits(credits, songs, Music.artistPicks)
}

/** Settings › Joint artists…: for each pair Most played can't tell the main artist of, whose plays they are (one of
 *  them, or the pair's own). Most played counts again on the way out. The desktop's Joint artists. */
@Composable
fun JointArtistsScreen(ui: Ui) {
    var shownAgain by remember { mutableStateOf(0) }
    // Never show: the pairs hidden before are left out; one hidden just now stays as a line with Undo
    val rows = remember(Music.artistPicks, Stats.songs, shownAgain) {
        jointCreditsNow().filter { !org.omarchy.music.ScanIgnore.has(ScanIgnoreRules.JOINT, pairKey(it.first)) } }
    val justHidden = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var changed by remember { mutableStateOf(false) }
    val close = {
        ui.jointArtists = false
        if (changed) { Stats.refresh(force = true); Music.toast("Counting Most played again with your picks") }
    }
    FullScreen("Joint artists", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text(if (rows.isEmpty()) "Every joint credit's plays already go to its main artist: nothing to pick."
                else "${rows.size} pairs whose main artist isn't clear (both or neither have songs of their own here). Pick whose plays " +
                    "they are in Most played, Artists and the time tabs. Never show leaves a pair as it is and out of this list.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            StatsHiddenLine(ScanIgnoreRules.JOINT) { justHidden.clear(); shownAgain++ }
            LazyColumn(Modifier.weight(1f)) {
                items(rows, key = { it.first }) { (credit, parts, picked) ->
                    val hideKey = pairKey(credit)
                    if (hideKey in justHidden) HiddenUndo(credit) { ScanIgnore.remove(ScanIgnoreRules.JOINT, hideKey); justHidden -= hideKey }
                    else Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(credit, style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Box {
                            var open by remember { mutableStateOf(false) }
                            Pill(when (picked) { null -> "Not picked ▾"; "" -> "As a pair ▾"; else -> "$picked ▾" }, quiet = picked == null) { open = true }
                            DropdownMenu(open, { open = false }, containerColor = C.light) {
                                (listOf<String?>(null) + parts + "").forEach { n ->
                                    DropdownMenuItem(text = { Text(when (n) { null -> "Not picked (as a pair)"; "" -> "Keep as a pair"; else -> n }, style = T.body) },
                                        onClick = { open = false; Music.setArtistPick(credit, n); changed = true })
                                }
                                DropdownMenuItem(text = { Text("Never show", style = T.body) },
                                    onClick = { open = false; ScanIgnore.add(ScanIgnoreRules.JOINT, hideKey); justHidden += hideKey })
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End) { Pill("Done") { close() } }
        }
    }
}

/** This is a song of mine…: a song your history has under a name your file doesn't have (an unreleased song put up
 *  under another title and artist). You pick your file once; the song is then shown and played as it and its plays
 *  count for its artist. Your songs of the same length come first: the likely ones. */
@Composable
fun MySongDialog(ui: Ui, t: Track) {
    var typed by remember(t) { mutableStateOf("") }
    val mine = remember { runCatching { Music.mySongs() }.getOrDefault(emptyList()) }
    // Listed first: your songs of the same name (plays counted on another album than your copy's), then the ones that run as long
    val likely = remember(t) {
        val k = Stats.statsKey(t.title, t.artist)
        (mine.filter { Stats.statsKey(it.title, it.artist) == k } +
            runCatching { YourCopies.sameLengthAs(t) }.getOrDefault(emptyList())).distinctBy { it.id } }
    val q = norm(typed)
    val shown = remember(q) {
        if (q.isEmpty()) likely.take(40)
        else mine.filter { q in norm("${it.title} ${it.artist}") }
            .sortedBy { !norm(it.title).startsWith(q) }.take(40)
    }
    val close = { ui.mySongFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Which song of yours is this?", style = T.head) },
        text = {
            Column {
                Text("“${t.title}” by ${t.artist} will be shown and played as the song you pick, and its plays are merged into that song's: " +
                    "they add to its count and count for its artist in Most played, Artists and Wrapped. " +
                    (if (likely.isNotEmpty()) "Listed first: your songs of the same name, and the ones that run just as long." else "Type its name to find it."), style = T.sub)
                OutlinedTextField(typed, { typed = it }, singleLine = true, placeholder = { Text("Type a song of yours") },
                    trailingIcon = { MicButton { said -> typed = said } },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).typing())
                LazyColumn(Modifier.padding(top = 2.dp).fillMaxWidth().heightIn(max = 300.dp)) {
                    items(shown, key = { it.id }) { s ->
                        Column(Modifier.fillMaxWidth().clickable {
                            if (YourCopies.link(t, s)) { close(); Music.toast("“${t.title}” is now your “${s.title}”") }
                            else Music.toast("“${s.title}” has no artist in its tags: give it one in the Tagger first, so its plays have someone to count for")
                        }.padding(vertical = 7.dp, horizontal = 4.dp)) {
                            Text(s.title, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${s.artist} · ${ClipRules.clock(s.duration)}" + if (s.album.isNotBlank()) " · ${s.album}" else "",
                                style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Merge into…: an artist's plays count as another's from now on (a Joint artists pick), and their songs the app
 *  downloaded get that artist in their tags (your own files are Android's to keep: the PC can change those). */
@Composable
fun MergeArtistDialog(ui: Ui, name: String) {
    var to by remember { mutableStateOf("") }
    val names = remember {
        (runCatching { Music.mySongs().flatMap { ownArtists(it.artist) } }.getOrDefault(emptyList()) +
            Stats.artists.take(500).map { it.name }).distinctBy { norm(it) }
            .filter { norm(it) != norm(name) }.sortedBy { norm(it) }
    }
    val q = norm(to)
    val shown = names.filter { q.isEmpty() || q in norm(it) }
        .sortedBy { !norm(it).startsWith(q) }.take(30)
    AlertDialog(onDismissRequest = { ui.mergeArtist = null }, containerColor = C.light,
        title = { Text("Merge $name", style = T.head) },
        text = {
            Column {
                Text("Which artist is $name really? Their plays count as that artist's in Most played, Artists and Wrapped, " +
                    "and the songs the app downloaded get that artist in their tags.", style = T.sub)
                OutlinedTextField(to, { to = it }, singleLine = true, placeholder = { Text("Type an artist") },
                    trailingIcon = { MicButton { said -> to = said } },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).typing())
                LazyColumn(Modifier.padding(top = 2.dp).fillMaxWidth().heightIn(max = 260.dp)) {
                    items(shown, key = { it }) { n ->
                        Text(n, style = T.body, modifier = Modifier.fillMaxWidth()
                            .clickable { to = n }.padding(vertical = 8.dp, horizontal = 4.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                val target = to.trim()
                if (target.isEmpty()) { Music.toast("Type the artist to merge into"); return@TextButton }
                ui.mergeArtist = null
                Music.mergeArtist(name, target)
            }) { Text("Merge", color = C.accent) }
        },
        dismissButton = { TextButton({ ui.mergeArtist = null }) { Text("Cancel", color = C.muted) } })
}

/** Similar artists…: the artists that look like another of yours, worked out from your songs and your plays. */
fun similarArtistsNow(): List<Pair<Pair<String, String>, Pair<Int, List<String>>>> {
    val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList())
    fun key(n: String) = norm(n).replace(Regex("[\\W_]+"), "")
    val library = HashSet<String>(); val played = HashMap<String, Int>(); val titles = HashMap<String, HashSet<String>>()
    val counts = HashMap<String, Int>()
    for (t in songs) for (n in ownArtists(t.artist)) {
        library += n; played.putIfAbsent(n, 0); counts.merge(key(n), 1, Int::plus)
        titles.getOrPut(key(n)) { HashSet() } += norm(cleanTitle(t.title))
    }
    for (s in Stats.songs) for (n in ownArtists(s.artist)) {
        played.merge(n, s.plays, Int::plus)
        titles.getOrPut(key(n)) { HashSet() } += norm(cleanTitle(s.title))
    }
    return similarArtists(library, played, titles, Music.artistPicks, Music.similarKept.toSet(), counts)
}

/** Settings › Similar artists…: each Merge (the first into the second), the other way, or Keep apart; merged ones'
 *  plays, each song's too, go with them, and their songs the app downloaded get the artist in their tags. */
@Composable
fun SimilarArtistsScreen(ui: Ui) {
    var shownAgain by remember { mutableStateOf(0) }
    fun hideKey(from: String, to: String) = StatPickRules.apartKey(from, to)
    // Never show: the pairs hidden before are left out; one hidden just now stays as a line with Undo, and isn't applied
    val rows = remember(shownAgain) { similarArtistsNow().filter { (n, _) -> !org.omarchy.music.ScanIgnore.has(ScanIgnoreRules.SIMILAR, hideKey(n.first, n.second)) } }
    val pick = remember { androidx.compose.runtime.mutableStateMapOf<Int, String>() }   // "merge", "other", "keep"
    val justHidden = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    val close = { ui.similarArtists = false }
    FullScreen("Similar artists", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text(if (rows.isEmpty()) "No artists that look like another of yours." else "${rows.size} artists look like another of yours. " +
                "Merge puts the first's songs and plays (each song's too) under the second; Keep apart isn't asked about again. " +
                "Never show changes nothing and leaves it out of this list.",
                style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            StatsHiddenLine(ScanIgnoreRules.SIMILAR) { justHidden.clear(); pick.clear(); shownAgain++ }
            LazyColumn(Modifier.weight(1f)) {
                items(rows.size) { i ->
                    val (names, info) = rows[i]
                    val (from, to) = names
                    if (i in justHidden) { HiddenUndo("$from → $to") { ScanIgnore.remove(ScanIgnoreRules.SIMILAR, hideKey(from, to)); justHidden -= i }; return@items }
                    val now = pick[i] ?: if (info.second.isNotEmpty()) "merge" else "keep"
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text("$from → $to", style = T.title)
                        Text(if (info.first > 0) "%,d plays as %s".format(info.first, from) else "No plays as $from", style = T.sub)
                        if (info.second.isNotEmpty()) Text("${info.second.size} song${if (info.second.size != 1) "s" else ""} of the same name: " +
                            info.second.take(5).joinToString(), style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("Merge", now == "merge") { pick[i] = "merge" }
                            Chip("Into $from", now == "other") { pick[i] = "other" }
                            Chip("Keep apart", now == "keep") { pick[i] = "keep" }
                            Chip("Never show", false) { ScanIgnore.add(ScanIgnoreRules.SIMILAR, hideKey(from, to)); justHidden += i }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                Pill(if (rows.isEmpty()) "Done" else "Apply") {
                    rows.forEachIndexed { i, (names, info) ->
                        val (from, to) = names
                        if (i in justHidden) return@forEachIndexed   // Never show: left as it is
                        when (pick[i] ?: if (info.second.isNotEmpty()) "merge" else "keep") {
                            "merge" -> Music.mergeArtist(from, to)
                            "other" -> Music.mergeArtist(to, from)
                            else -> Music.keepApart(from, to)
                        }
                    }
                    close()
                }
            }
        }
    }
}

/** Settings › Hidden from stats…: everything you hid from the stats lists; tap one to show it again. */
@Composable
fun StatHidesScreen(ui: Ui) {
    val H = StatHides
    val close = { ui.statHides = false }
    H.version
    val rows = H.all()
    FullScreen("Hidden from stats", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text(if (rows.isEmpty()) "Nothing is hidden. In a stats list, $LONG_PRESS a song, an album or an artist and pick Hide from stats."
                else "${StatHideRules.count(rows.size)}. They aren't shown in the stats lists, but their plays still count. Show again puts one back.",
                style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            // A search, once the list is long: one of two hundred is found by typing it (6.0.3)
            var typed by remember { mutableStateOf("") }
            if (rows.size >= 9) OutlinedTextField(typed, { typed = it }, singleLine = true, placeholder = { Text("Search the hidden ones") },
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).typing())
            val q = norm(typed)
            val found = if (q.isEmpty()) rows else rows.filter { q in norm(it.second) }
            if (found.isEmpty() && rows.isNotEmpty()) Text("Nothing hidden matches “$typed”.", style = T.sub)
            LazyColumn(Modifier.weight(1f)) {
                items(found, key = { it.first }) { (key, name) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(StatHideRules.kind(key), style = T.sub)
                        }
                        Pill("Show again", quiet = true) { H.show(key) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (rows.isNotEmpty()) Pill("Show all again", quiet = true) { H.showAll() }
                Pill("Done") { close() }
            }
        }
    }
}

/** Settings › Duplicates in Most played…: songs that may be one song counted twice, and versions of one; each Merge
 *  (counted as the one shown), another of its group, one you type (theirs suggested), or Leave alone (not asked again). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DuplicatesScreen(ui: Ui) {
    val close = { ui.duplicates = false }
    var shownAgain by remember { mutableStateOf(0) }
    fun hideKey(r: DuplicateSong) = songPickKey(r.title, r.artist)
    // Never show: the songs hidden before are left out; one hidden just now stays as a line with Undo, and isn't applied
    val rows = remember(shownAgain) { duplicateSongsPlan(Stats.songs, Music.songPicks)
        .filter { !org.omarchy.music.ScanIgnore.has(ScanIgnoreRules.DUPE_SONGS, hideKey(it)) } }
    val justHidden = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    val titles = remember { Stats.songs.groupBy { Stats.statsKey("", it.artist).second }
        .mapValues { (_, v) -> v.map { it.title } } }
    val pick = remember { androidx.compose.runtime.mutableStateMapOf<Int, String>() }   // a title, or "" left alone
    var typing by remember { mutableStateOf<Int?>(null) }
    var typed by remember { mutableStateOf("") }
    FullScreen("Duplicates in Most played", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text(if (rows.isEmpty()) "No duplicates: every song counted once." else "${rows.size} song${if (rows.size != 1) "s" else ""} may be " +
                "another counted twice. Merge counts its plays as the one shown; Leave alone isn't asked again. Versions (acoustic, " +
                "live, remix…) are left alone unless you pick Merge. Never show changes nothing and leaves it out of this list.",
                style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            StatsHiddenLine(ScanIgnoreRules.DUPE_SONGS) { justHidden.clear(); pick.clear(); shownAgain++ }
            LazyColumn(Modifier.weight(1f)) {
                items(rows.size) { i ->
                    val r = rows[i]
                    if (i in justHidden) { HiddenUndo("${r.title} — ${r.artist}") { ScanIgnore.remove(ScanIgnoreRules.DUPE_SONGS, hideKey(r)); justHidden -= i }; return@items }
                    val now = pick[i] ?: if (r.version) "" else r.to.first
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text("${r.title} — ${r.artist}", style = T.title)
                        Text("%,d play${if (r.plays != 1) "s" else ""} as “${r.title}” → “${r.to.first}”: %,d".format(r.plays, r.to.third), style = T.sub)
                        if (r.version) Text("A version (acoustic, live, remix…): merge only if it's the same song to you", style = T.sub)
                        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (listOf(r.to.first) + r.others).forEach { name ->
                                Chip(if (name == r.to.first) "Merge into $name" else name, now == name) { pick[i] = name }
                            }
                            if (now.isNotEmpty() && now != r.to.first && now !in r.others) Chip(now, true) {}
                            Chip("Choose your own…", false) { typing = i; typed = "" }
                            Chip("Leave alone", now.isEmpty()) { pick[i] = "" }
                            Chip("Never show", false) { ScanIgnore.add(ScanIgnoreRules.DUPE_SONGS, hideKey(r)); justHidden += i; if (typing == i) typing = null }
                        }
                        if (typing == i) {
                            Field(typed, "Type a song") { typed = it }
                            val q = norm(typed)
                            if (q.isNotEmpty()) titles[Stats.statsKey("", r.artist).second].orEmpty()
                                .filter { q in norm(it) && it != r.title }
                                .sortedBy { if (norm(it).startsWith(q)) 0 else 1 }.take(6).forEach { name ->
                                    Text(name, style = T.body, modifier = Modifier.fillMaxWidth().clickable { pick[i] = name; typing = null }
                                        .padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                Pill(if (rows.isEmpty()) "Done" else "Apply") {
                    val more = HashMap<String, String>()
                    rows.forEachIndexed { i, r ->
                        if (i in justHidden) return@forEachIndexed   // Never show: left as it is
                        val to = pick[i] ?: if (r.version) "" else r.to.first
                        val artist = if (to == r.to.first || to in r.others) r.to.second else r.artist
                        val key = songPickKey(r.title, r.artist)
                        more[key] = if (to.isEmpty() || songPickKey(to, artist) == key) "" else "$to\u0000$artist"
                    }
                    if (more.isNotEmpty()) Music.addSongPicks(more)
                    close()
                }
            }
        }
    }
}

/** The stats screens' Never show: "N hidden from this list · Show them again" (they come back, to pick for). */
@Composable
private fun StatsHiddenLine(scan: String, shown: () -> Unit) {
    ScanIgnore.version
    val n = ScanIgnore.count(scan)
    if (n == 0) return
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("%,d hidden from this list (Never show)".format(n), style = T.sub, modifier = Modifier.weight(1f))
        var see by remember { mutableStateOf(false) }
        Pill("See them…", quiet = true) { see = true }
        Pill("Show them all again", quiet = true) { ScanIgnore.clear(scan); shown() }
        if (see) ScanHiddenDialog(scan, { null }, shown) { see = false }
    }
}

/** What a list hides (Never show, Not the same): every one of them to look through, with a search, and Show again on
 *  each, so one comes back without the other two hundred (6.0.3; it was all of them or none). name: a hidden key in
 *  words (null: the key itself, tidied); changed: the list is looked through again. */
@Composable
internal fun ScanHiddenDialog(scan: String, name: (String) -> String?, changed: () -> Unit, close: () -> Unit) {
    ScanIgnore.version
    val keys = ScanIgnore.keys(scan)
    var typed by remember { mutableStateOf("") }
    val rows = remember(keys) { keys.map { k -> k to (name(k) ?: k.replace("|", " · ").replace("\u0000", " · ")) }.sortedBy { norm(it.second) } }
    val q = norm(typed)
    val shown = if (q.isEmpty()) rows else rows.filter { q in norm(it.second) }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("%,d hidden from this list".format(rows.size), style = T.head) },
        text = {
            Column {
                Text("Show again puts one back in the list; the others stay hidden.", style = T.sub)
                if (rows.size >= 9) OutlinedTextField(typed, { typed = it }, singleLine = true, placeholder = { Text("Search the hidden ones") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).typing())
                if (shown.isEmpty()) Text(if (rows.isEmpty()) "Nothing is hidden now." else "Nothing hidden matches “$typed”.", style = T.sub, modifier = Modifier.padding(top = 6.dp))
                LazyColumn(Modifier.padding(top = 2.dp).fillMaxWidth().heightIn(max = 340.dp)) {
                    items(shown, key = { it.first }) { (k, n) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(n, style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Pill("Show again", quiet = true) { ScanIgnore.remove(scan, k); changed() }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Done", color = C.accent) } })
}

/** Settings › Playback › Transition pairs…: your pairs, each with Remove, and Add a pair: a song found by typing, then
 *  the song that must follow it, found the same way. */
@Composable
fun TransitionPairsScreen(ui: Ui) {
    val P = TransitionPairs
    val close = { ui.transitionPairs = false }
    val pairs = P.all()
    var adding by remember { mutableStateOf(false) }
    FullScreen("Transition pairs", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text("Whenever the first song of a pair plays, the second is put next in the queue, shuffled or not. " +
                "Each pair has its own crossfade choice. No crossfade: the two run straight on, for songs that transition into each other. " +
                "Crossfade: they fade like any other songs (when Between songs is set to Crossfade, in Settings › Playback), for two songs you just want to hear together every time; " +
                "leave crossfade on if they don't transition well. (Songs of one album aren't crossfaded anyway with Smart transitions on.) " +
                "A song leads into one song only; pairs can follow on (A into B, B into C). " +
                "Vice versa: the pair works from either song, so when the second plays the first is put next too (then the queue carries on; the two don't go round and round). " +
                "Played that way round the songs won't transition well, since they were made to run the other way, so they are crossfaded like any other songs; " +
                "it is for two songs you just want to hear together, whichever comes up first. " +
                (if (pairs.isEmpty()) "No pairs yet." else TransitionPairRules.count(pairs.size) + "."),
                style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(pairs, key = { it.first.key + "|" + it.first.album + ">" + it.second.key }) { p ->
                    val arrow = if (p.both) "⇄" else "→"
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("${p.first.title}  $arrow  ${p.second.title}", style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(if (p.first.artist == p.second.artist) p.first.artist else "${p.first.artist}  $arrow  ${p.second.artist}", style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Pill("Remove", quiet = true) { P.remove(p) }
                        }
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(if (p.fade) "Crossfade" else "No crossfade", !p.fade) { P.setFade(p, !p.fade) }
                            Chip(if (p.both) "Vice versa: on" else "Vice versa: off", p.both) { P.setBoth(p, !p.both) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill("Add a pair…", quiet = true) { adding = true }
                Pill("Done") { close() }
            }
        }
    }
    if (adding) PairAdder(null) { adding = false }
}

/** Making a transition pair: the first song (asked for unless given: a song's own menu, Create a transition pair, gives
 *  it), then the one that follows it, then the pair's crossfade choice. done: finished or given up. */
@Composable
internal fun PairAdder(start: Track?, done: () -> Unit) {
    val P = TransitionPairs
    var first by remember(start) { mutableStateOf(start) }
    var second by remember(start) { mutableStateOf<Track?>(null) }
    if (second == null) PairSongDialog(first) { picked ->
        val f = first
        if (picked == null) done()
        else if (f == null) first = picked
        else if (!P.canPair(f, picked)) Music.toast("That's the same song: pick the one that follows it")
        else second = picked
    }
    // The pair's crossfade: asked once both are picked
    val f = first; val s2 = second
    if (f != null && s2 != null) {
        val made = { fade: Boolean ->
            if (P.add(f, s2, fade)) Music.toast("“${f.title}” is now always followed by “${s2.title}”" + if (fade) "" else ", with no crossfade")
            done()
        }
        AlertDialog(onDismissRequest = done, containerColor = C.light,
            title = { Text("Crossfade between these two?", style = T.head) },
            text = { Text("“${f.title}” → “${s2.title}”.\n\nNo crossfade: the second starts as the first ends, nothing faded. For songs that transition into each other.\n\n" +
                "Keep crossfade: they fade into each other like any other songs (when Between songs is set to Crossfade, in Settings › Playback). For two songs you just want to hear together every time; " +
                "recommended if they don't transition well. For songs you stream, crossfade needs Fetch the next song ahead on (Settings › Playback).\n\nYou can change it later in Settings › Playback › Transition pairs, where Vice versa makes the pair work from either song.", style = T.sub) },
            confirmButton = { TextButton({ made(false) }) { Text("No crossfade", color = C.accent) } },
            dismissButton = { TextButton({ made(true) }) { Text("Keep crossfade", color = C.accent) } })
    }
}

/** Settings › Playback › Songs excluded from Auto mono: the list, each song with Remove, and a song added by search
 *  (your songs, your playlists, the queue and the streaming service) or straight from what is playing. */
@Composable
fun AutoMonoSkipScreen(ui: Ui) {
    val K = AutoMonoSkip
    val close = { ui.autoMonoSkip = false }
    val songs = K.all()
    var adding by remember { mutableStateOf(false) }
    val now = Music.current()
    FullScreen("Songs excluded from Auto mono", close) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).navigationBarsPadding()) {
            Text("These songs play in stereo even while Auto mono has mono on; every other song is still mixed. For the rare song " +
                "that loses something in mono. " + (if (onPhone) "" else "Auto mono is the phone's, so this list acts there; it can be edited here. ") +
                (if (songs.isEmpty()) "No songs yet." else AutoMonoSkipRules.count(songs.size) + "."),
                style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(songs, key = { it.key }) { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(s.title, style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(s.artist, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Pill("Remove", quiet = true) { K.remove(s) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (now != null && !K.has(now)) Pill("Add the song playing", quiet = true) { K.add(now); Music.toast("“${now.title}” plays in stereo with Auto mono from now on") }
                Pill("Add a song…", quiet = true) { adding = true }
                Pill("Done") { close() }
            }
        }
    }
    if (adding) PairSongDialog(null, title = "A song to exclude", hint = "Type the name of the song that should play in stereo while Auto mono is on.") { picked ->
        adding = false
        if (picked != null) { K.add(picked); Music.toast("“${picked.title}” plays in stereo with Auto mono from now on") }
    }
}

/** One song of a pair, found as you type: among your songs, the songs in your playlists and the queue, and (a moment
 *  after you stop typing) the streaming service the search bar uses. first: the song picked already (this is for the one after it). */
@Composable
private fun PairSongDialog(first: Track?, title: String? = null, hint: String? = null, picked: (Track?) -> Unit) {
    var typed by remember(first) { mutableStateOf("") }
    val mine = remember {
        val seen = HashSet<String>()
        (runCatching { Music.mySongs() }.getOrDefault(emptyList()) + runCatching { Music.lists.all().flatMap { it.tracks } }.getOrDefault(emptyList()) + Music.queue)
            .filter { seen.add(songPickKey(it.title, it.artist) + "|" + PlaysApart.albumKey(it.album)) }
    }
    val q = norm(typed)
    // The streaming service too, once you stop typing for a moment: for music you stream and haven't saved anywhere
    var streams by remember(first) { mutableStateOf<List<Track>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(typed) {
        streams = emptyList(); searching = false
        val text = typed.trim()
        if (text.length < 2) return@LaunchedEffect
        kotlinx.coroutines.delay(450)
        val src = Music.sources[Music.searchIn] ?: Music.sources[Music.source] ?: return@LaunchedEffect
        searching = true
        streams = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { src.search(text) }.getOrDefault(emptyList()) }.take(20)
        searching = false
    }
    val shown = remember(q, first, streams) {
        if (q.isEmpty()) emptyList()
        else {
            val own = mine.filter { it.id != first?.id && q in norm("${it.title} ${it.artist}") }
                .sortedBy { !norm(it.title).startsWith(q) }.take(40)
            val have = own.mapTo(HashSet()) { songPickKey(it.title, it.artist) }
            val ids = own.mapTo(HashSet()) { it.id }
            own + streams.filter { it.id != first?.id && it.id !in ids && songPickKey(it.title, it.artist) !in have }.distinctBy { it.id }
        }
    }
    AlertDialog(onDismissRequest = { picked(null) }, containerColor = C.light,
        title = { Text(title ?: if (first == null) "The first song" else "The song that follows it", style = T.head) },
        text = {
            Column {
                Text(hint ?: if (first == null) "Type the name of the song that leads into another." else "“${first.title}” by ${first.artist} will always be followed by the song you pick now.", style = T.sub)
                OutlinedTextField(typed, { typed = it }, singleLine = true, placeholder = { Text("Type a song's name") },
                    trailingIcon = { MicButton { said -> typed = said } },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).typing())
                if (searching) Text("Searching the streaming service too…", style = T.sub)
                else if (q.isNotEmpty() && shown.isEmpty()) Text("Nothing matches “$typed”.", style = T.sub)
                LazyColumn(Modifier.padding(top = 2.dp).fillMaxWidth().heightIn(max = 300.dp)) {
                    items(shown, key = { it.id }) { s ->
                        Column(Modifier.fillMaxWidth().clickable { picked(s) }.padding(vertical = 7.dp, horizontal = 4.dp)) {
                            Text(s.title, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${s.artist} · ${ClipRules.clock(s.duration)}" + (if (s.album.isNotBlank()) " · ${s.album}" else "") +
                                (if (s.isFile || s.file != null || Music.lib.has(s.id)) "" else " · streaming"),
                                style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ picked(null) }) { Text("Cancel", color = C.muted) } })
}
