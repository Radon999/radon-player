package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import org.omarchy.music.Eq
import org.omarchy.music.Music
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch

// The boxes that open for songs: into a playlist, cover, artist, speed, volume, EQ, upgrade, damaged files, delete, tags.

/** Add to a playlist…: a tick for each playlist the songs are to go into, then Add. */
@Composable
internal fun PlaylistPicker(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val then = ui.pickPlaylistThen
    val close = { ui.pickPlaylistFor = null; ui.pickPlaylistThen = null }
    // (9.1.7, the owner's) ticks: the songs go into every playlist ticked, at once
    val ticked = remember(tracks) { androidx.compose.runtime.mutableStateListOf<String>() }
    fun add(ids: List<String>) { close(); Music.addToPlaylists(ids, tracks); then?.invoke() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Add “${tracks[0].title}” to…" else "Add ${tracks.size} songs to…", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn {
                item {
                    // (named, it's made and gets the songs at once, with the ones ticked; Cancel there comes back to the ticks)
                    Text(if (ticked.isEmpty()) "＋  New playlist" else "＋  New playlist, and the ones ticked", style = T.body.copy(color = C.accent), modifier = Modifier.fillMaxWidth().clickable {
                        ui.askName = Triple("New playlist", "") { n -> add(ticked.toList() + Music.newPlaylist(n)) }
                    }.padding(vertical = 10.dp))
                }
                // Not the ones the app fills itself (discovery pairs, artist playlists, weekly mixes, smart playlists, Listen later): AddToRules
                val lists = Music.lists.all().filter { pl ->
                    org.omarchy.music.AddToRules.offered(pl.name, pl.discovery != null, pl.tracks.map { it.artist }, smart = pl.smart != null) }
                items(lists.size) { i ->
                    val pl = lists[i]
                    val on = pl.id in ticked
                    fun flip() { if (on) ticked.remove(pl.id) else ticked.add(pl.id) }
                    Row(Modifier.fillMaxWidth().clickable { flip() }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(on, { flip() },
                            colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted, checkmarkColor = C.light))
                        Text("${pl.shown}  ·  ${pl.tracks.size}", style = T.body, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton({ add(ticked.toList()) }, enabled = ticked.isNotEmpty()) {
            Text(if (ticked.size > 1) "Add to ${ticked.size} playlists" else "Add", color = if (ticked.isEmpty()) C.muted else C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Long-press on a playlist: which folder to put it in (or a new one). */
@Composable
internal fun FolderPicker(ui: Ui, item: org.omarchy.music.FolderItem) {
    AlertDialog(onDismissRequest = { ui.folderFor = null }, containerColor = C.light,
        title = { Text("Put “${item.title}” in a folder", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn {
                item {
                    Text("＋  New folder", style = T.body.copy(color = C.accent), modifier = Modifier.fillMaxWidth().clickable {
                        ui.folderFor = null
                        ui.askName = Triple("New folder", "") { n -> Music.newFolder(n, item) }
                    }.padding(vertical = 10.dp))
                }
                val folders = Music.playlistFolders.all()
                items(folders.size) { i ->
                    val f = folders[i]
                    Text("${f.name}  ·  ${f.playlists.size}", style = T.body, modifier = Modifier.fillMaxWidth().clickable {
                        ui.folderFor = null; Music.addToFolder(f.id, item)
                    }.padding(vertical = 10.dp))
                }
            }
        },
        confirmButton = { TextButton({ ui.folderFor = null }) { Text("Cancel", color = C.muted) } })
}

/** Cover…: covers of the first album left to pick from (Google's, Genius's, Wikipedia's), or a
 *  picture of yours; then the next album. Unreleased songs often have none: skip, or pick a file. */
@Composable
internal fun CoverDialog(ui: Ui, albums: List<List<org.omarchy.music.Track>>) {
    val songs = albums[0]
    val t = songs[0]
    var choices by remember(songs) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    var busy by remember(songs) { mutableStateOf(false) }
    var wholeAlbum by remember(songs) { mutableStateOf(true) }
    var allPicked by remember(albums.size) { mutableStateOf(true) }   // several albums: one cover for every song picked
    val several = albums.size > 1
    val start = "${t.artist.split(",")[0].trim()} - ${t.album.ifEmpty { t.title }}"
    var query by remember(songs) { mutableStateOf(start) }
    var asked by remember(songs) { mutableStateOf(start) }
    val next = { ui.coverFor = albums.drop(1).ifEmpty { null } }
    val use = { src: String ->
        busy = true
        if (several && allPicked) Music.setCover(albums.flatten(), src, true) { ui.coverFor = null }
        else Music.setCover(songs, src, wholeAlbum) { next() }
    }
    val pick = rememberOpenFile { uri -> if (uri != null) use(uri) }
    // Pictures of the artist too: an unreleased song with no cover anywhere can wear one of them
    val lead = t.artist.split(",")[0].split(Regex(" & | x | feat\\.? | ft\\.? ", RegexOption.IGNORE_CASE))[0].trim()
    var artistPics by remember(songs) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    LaunchedEffect(songs) {
        if (lead.isEmpty()) { artistPics = emptyList(); return@LaunchedEffect }
        Music.bg({ org.omarchy.music.Pictures.artistChoices(lead) }) { c, _ -> artistPics = c ?: emptyList() }
    }
    LaunchedEffect(songs, asked) {
        choices = null
        val (a, al) = if (" - " in asked) asked.substringBefore(" - ").trim() to asked.substringAfter(" - ").trim() else "" to asked.trim()
        Music.bg({ org.omarchy.music.Pictures.coverChoices(a, al) }) { c, _ -> choices = c ?: emptyList() }
    }
    AlertDialog(onDismissRequest = { ui.coverFor = null }, containerColor = C.light,
        title = { Text("Cover of “${t.album.ifEmpty { t.title }}”" + if (albums.size > 1) " · ${albums.size} left" else "", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            val c = choices
            Column {
                // Search by hand: "Artist - Album", or anything.
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(R.pill).background(if (C.glass) C.field else C.bg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 12.dp))
                    androidx.compose.foundation.text.BasicTextField(query, { query = it }, singleLine = true, textStyle = T.body,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(C.accent),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { asked = query }),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 11.dp).typing())
                    if (query.isNotEmpty()) IconButton(Ico.CLOSE, C.muted, 14.dp, 8.dp) { query = "" }
                    MicButton { said -> query = said; asked = said }
                    IconButton(Ico.SEARCH, C.accent, 18.dp, 8.dp) { asked = query }
                }
                Text(when {
                    busy -> "Putting it on the songs…"
                    c == null -> "Looking on Google, Genius and Wikipedia…"
                    c.isEmpty() -> "No cover found: unreleased songs often have none. Use a picture of $lead below, pick a picture of yours, or skip it."
                    else -> "${t.artist}${if (t.album.isNotEmpty()) " · goes on every song of the album" else ""}"
                }, style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
                val pics = artistPics
                if (!busy && (!c.isNullOrEmpty() || !pics.isNullOrEmpty() || lead.isNotEmpty())) LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    fun grid(list: List<org.omarchy.music.Pictures.Choice>) = items((list.size + 2) / 3) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            for (ch in list.drop(row * 3).take(3)) Column(Modifier.clickable { use(ch.url) }) {
                                ArtImage(ch.thumb, 84.dp)
                                Text(ch.from, style = T.time)
                            }
                        }
                    }
                    if (!c.isNullOrEmpty()) grid(c)
                    if (lead.isNotEmpty()) {
                        item { Text("PICTURES OF ${lead.uppercase()}", style = T.time, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)) }
                        if (pics == null) item { Text("Looking for pictures of $lead…", style = T.sub) }
                        else if (pics.isEmpty()) item { Text("No pictures of $lead found", style = T.sub) }
                        else grid(pics)
                    }
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (several) Row(Modifier.clickable { allPicked = !allPicked }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(allPicked, { allPicked = it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent))
                    Text("Use this cover for all ${albums.sumOf { it.size }} songs picked, not one album at a time", style = T.sub)
                }
                if (t.album.isNotEmpty() && !(several && allPicked)) Row(Modifier.clickable { wholeAlbum = !wholeAlbum }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(wholeAlbum, { wholeAlbum = it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent))
                    Text("Apply the cover to all the songs on this album", style = T.sub)
                }
                Row {
                    TextButton(next, enabled = !busy) { Text(if (albums.size > 1) "Skip" else "Cancel", color = C.muted) }
                    TextButton({ pick.launch(arrayOf("image/*")) }, enabled = !busy) { Text(if (onPhone) "From gallery…" else "From a file…", color = C.accent) }
                }
            }
        })
}

/** Change picture…: pictures of the artist to pick from (Google's, Genius's, Wikipedia's), or one of yours. */
@Composable
internal fun ArtistPictureDialog(ui: Ui, name: String) {
    var choices by remember(name) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    val close = { ui.artistPictureFor = null }
    val use = { src: String -> close(); Music.setArtistPicture(name, src) }
    val pick = rememberOpenFile { uri -> if (uri != null) use(uri) }
    LaunchedEffect(name) { Music.bg({ org.omarchy.music.Pictures.artistChoices(name) }) { c, _ -> choices = c ?: emptyList() } }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("A picture of $name", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            val c = choices
            Column {
                Text(when {
                    c == null -> "Looking on Google, Genius and Wikipedia…"
                    c.isEmpty() -> "Nothing found. Pick a picture of yours."
                    else -> "Kept for their tile and their page"
                }, style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
                if (!c.isNullOrEmpty()) LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items((c.size + 2) / 3) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            for (ch in c.drop(row * 3).take(3)) Column(Modifier.clickable { use(ch.url) }) {
                                ArtImage(ch.thumb, 84.dp)
                                Text(ch.from, style = T.time)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ pick.launch(arrayOf("image/*")) }) { Text("Pick a picture…", color = C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Change bio… (9.0.5): whose bio the artist's page shows. Every one Genius and Wikipedia have for a name, the name being
 *  yours to change (Forrest is Forrest Frank there); or none, or the one found by itself again. */
@Composable
internal fun ArtistBioDialog(ui: Ui, name: String) {
    var typed by remember(name) { mutableStateOf(name) }
    var asked by remember(name) { mutableStateOf(name) }
    var found by remember(name) { mutableStateOf<List<org.omarchy.music.Pictures.Bio>?>(null) }
    val close = { ui.artistBioFor = null }
    val now = remember(name) { org.omarchy.music.Prefs.text(org.omarchy.music.ArtistBioRules.key(name)) }
    val use = { pick: String? -> close(); org.omarchy.music.ArtistLookups.pickBio(name, pick) }
    LaunchedEffect(typed) { kotlinx.coroutines.delay(700); if (typed.isNotBlank()) asked = typed.trim() }
    LaunchedEffect(asked) { found = null; val q = asked
        Music.bg({ org.omarchy.music.Pictures.bioChoices(q) }) { c, _ -> if (asked == q) found = c ?: emptyList() } }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Whose bio is $name's?", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text("Not here? Search the name they go by now", style = T.sub, modifier = Modifier.padding(bottom = 4.dp))
                Row(Modifier.fillMaxWidth().clip(R.pill).background(if (C.glass) C.field else C.bg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 12.dp))
                    BasicTextField(typed, { typed = it }, singleLine = true, textStyle = T.body, cursorBrush = SolidColor(C.accent),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 11.dp).typing())
                    if (typed.isNotEmpty()) IconButton(Ico.CLOSE, C.muted, 14.dp, 8.dp) { typed = "" }
                }
                val c = found
                LazyColumn(Modifier.padding(top = 8.dp).heightIn(max = 380.dp)) {
                    if (c == null) item { Text("Looking on Genius and Wikipedia…", style = T.sub, modifier = Modifier.padding(vertical = 8.dp)) }
                    else if (c.isEmpty()) item { Text("Nobody with a bio was found for “$asked”", style = T.sub, modifier = Modifier.padding(vertical = 8.dp)) }
                    items(c.orEmpty().size) { i ->
                        val b = c!![i]
                        Column(Modifier.fillMaxWidth().clickable { use(b.pick) }.padding(vertical = 8.dp)) {
                            Text((if (b.pick == now) "✓  " else "") + b.name + " · " + b.from, style = T.body.copy(color = C.accent))
                            Text(b.text, style = T.sub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    item { Text((if (now == org.omarchy.music.ArtistBioRules.NONE) "✓  " else "") + "No bio", style = T.body,
                        modifier = Modifier.fillMaxWidth().clickable { use(org.omarchy.music.ArtistBioRules.NONE) }.padding(vertical = 10.dp)) }
                    if (now.isNotEmpty()) item { Text("Find it by itself again", style = T.body,
                        modifier = Modifier.fillMaxWidth().clickable { use(null) }.padding(vertical = 10.dp)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Speed…: how fast the songs play, from half to twice their speed. */
@Composable
internal fun SpeedDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val start = remember(tracks) { Music.speeds.get(tracks[0]) }
    var speed by remember(tracks) { mutableStateOf(start.speed.toFloat()) }
    var pitch by remember(tracks) { mutableStateOf(start.pitch) }
    val close = { ui.speedFor = null }
    val done = { s: Double -> close(); Music.setSpeed(tracks, s, pitch); ui.afterOption() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Speed of “${tracks[0].title}”" else "Speed of ${tracks.size} songs", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(org.omarchy.music.fmtSpeed(Math.round(speed * 20) / 20.0), style = T.title.copy(color = C.accent))
                Slider(speed, { speed = Math.round(it * 20) / 20f }, valueRange = 0.5f..2f, steps = 29,
                    colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pitch moves with it (a sped-up edit)", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(pitch, { pitch = it }, colors = swColors())
                }
            }
        },
        confirmButton = { TextButton({ done(Math.round(speed * 20) / 20.0) }) { Text("Save", color = C.accent) } },
        dismissButton = {
            Row {
                TextButton({ done(1.0) }) { Text("Normal", color = C.fg) }
                TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Volume…: a song's own volume (quiet unreleased songs), from -12 to +12 dB, kept for it: on the output it's playing
 *  through now (headphones a song is quiet on, so it doesn't blast in the car), or on every output. */
@Composable
internal fun VolumeDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val here = Music.outputNow.key
    val first = tracks[0]
    // Where this change goes: this output (its own change, if it has one, or none yet) or every output
    var scope by remember(tracks) { mutableStateOf<String?>(if (Music.gains.saved(first, here) == null && Music.gains.saved(first, null) != null) null else here) }
    var db by remember(tracks, scope) { mutableStateOf((Music.gains.saved(first, scope) ?: 0.0).toFloat()) }
    val close = { ui.volumeFor = null }
    val done = { v: Double -> close(); Music.setGain(tracks, v, scope); ui.afterOption() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Volume of “${first.title}”" else "Volume of ${tracks.size} songs", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("On ${Music.outputNow.label}", scope == here) { scope = here }
                    Chip("On every output", scope == null) { scope = null }
                }
                Text("%+.1f dB".format(db), style = T.title.copy(color = C.accent))
                Slider(db, { db = Math.round(it * 2) / 2f }, valueRange = -12f..12f, steps = 47,
                    colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                Text((if (scope == null) "Plays this much louder (or quieter) everywhere, unless an output has its own change for it. "
                    else "Plays this much louder (or quieter) only while the sound goes to ${Music.outputNow.label}: the car or the speaker keep " +
                        "their own. ") + "+6 dB is about twice as loud; very loud songs may distort above 0.", style = T.sub)
                if (tracks.size == 1) {   // what else this song has
                    val others = Music.gains.outputsOf(first).filterKeys { it != scope } +
                        (if (scope != null) Music.gains.saved(first, null)?.let { mapOf("" to it) } ?: emptyMap() else emptyMap())
                    if (others.isNotEmpty()) Text("Also: " + others.entries.joinToString(" · ") { (k, v) ->
                        (if (k.isEmpty()) "every output" else Music.eq.outputs[k]?.label?.ifEmpty { null } ?: Music.outLabel(k)) +
                            " %+.1f dB".format(v) }, style = T.sub, modifier = Modifier.padding(top = 6.dp))
                }
            }
        },
        confirmButton = { TextButton({ done(Math.round(db * 2) / 2.0) }) { Text("Save", color = C.accent) } },
        dismissButton = {
            Row {
                TextButton({ done(0.0) }) { Text("Normal", color = C.fg) }
                TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Custom EQ…: a song's own EQ on the output playing now (its Headphones correction, Sound and Boost), used instead of
 *  that output's EQ whenever this song plays there; everywhere else, and every other song, keeps the usual one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SongEqDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val E = org.omarchy.music.Eq
    val first = tracks[0]
    val had = Music.songEqs.get(first, Music.outputNow.key)
    val base = had ?: Music.eq.toOutput(Music.outputNow.label)
    var hp by remember(tracks) { mutableStateOf(base.headphones) }
    var preset by remember(tracks) { mutableStateOf(base.preset) }
    val count = base.count
    var bands by remember(tracks) { mutableStateOf(base.bands.takeIf { it.size == count } ?: List(count) { 0.0 }) }
    var boost by remember(tracks) { mutableStateOf(base.boost) }
    val close = { ui.songEqFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Custom EQ for “${first.title}”" else "Custom EQ for ${tracks.size} songs", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("On ${Music.outputNow.label} only: whenever ${if (tracks.size == 1) "this song plays" else "these songs play"} there, " +
                    "this EQ is used instead of the usual one (C EQ lights up red in Now playing). Everywhere else, and every other " +
                    "song, keeps the usual EQ. Bass and treble, dither and the other sound settings stay as they are.", style = T.sub)
                Text("Boost: " + if (boost == 0.0) "off" else "+%.1f dB".format(boost), style = T.title.copy(color = C.accent),
                    modifier = Modifier.padding(top = 10.dp))
                Slider(boost.toFloat(), { boost = Math.round(it * 2) / 2.0 }, valueRange = 0f..E.BOOST_MAX.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                Text("Sound", style = T.time, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    E.presets(Music.eq).forEach { (k, v) ->
                        Chip(v.first, preset == k) { preset = k; E.presetOf(Music.eq, k, count)?.let { bands = it } }
                    }
                }
                E.bandsFor(count).forEachIndexed { i, hz ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(E.label(hz), style = T.time, modifier = Modifier.width(40.dp))
                        Slider(bands[i].toFloat(), { v -> bands = bands.toMutableList().also { it[i] = E.clamp(v.toDouble()) }; preset = "custom" },
                            valueRange = -12f..12f, modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                        Text(E.fmtDb(bands[i]), style = T.time, modifier = Modifier.width(36.dp))
                    }
                }
                Text("Headphones correction", style = T.time, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    E.headphones(Music.eq).forEach { (k, v) -> Chip(v.first, hp == k) { hp = k } }
                }
            }
        },
        confirmButton = { TextButton({
            close()
            Music.setSongEq(tracks, base.copy(on = true, headphones = hp, preset = preset, bands = bands, custom = bands, count = count, boost = boost))
            ui.afterOption()
        }) { Text("Save", color = C.accent) } },
        dismissButton = {
            Row {
                if (tracks.any { Music.songEqs.get(it, Music.outputNow.key) != null })
                    TextButton({ ui.confirm = "Remove the volume you set for ${if (tracks.size == 1) "this song" else "these songs"}?" to { close(); Music.setSongEq(tracks, null); ui.afterOption() } }) { Text("Remove", color = C.red) }
                TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Upgrade…: these songs (none: every song of yours) for Tidal's FLAC where it's better. */
@Composable
internal fun UpgradeDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val all = tracks.isEmpty()
    val n = if (all) Music.local.files.size else tracks.size
    var every by remember { mutableStateOf(false) }
    val close = { ui.upgradeFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (!all && n == 1) "Upgrade “${tracks[0].title}”?" else if (all) "Upgrade your $n songs?" else "Upgrade these $n songs?",
            style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text((if (n == 1) "The song is" else "Each song is") + " looked up on Tidal. Where Tidal has it better, the FLAC is downloaded and " +
                    "takes the old file's place: in your playlists and the queue.\n\n" +
                    "• MP3, AAC and other lossy files: replaced with FLAC\n" +
                    "• 16-bit FLAC/WAV: replaced only when Tidal has it in 24-bit\n" +
                    "• 24-bit files, and songs Tidal doesn't have: left as they are (you're asked about the ones kept as good already, at the end)\n\n" +
                    "The old files go to $TRASH" + (if (onPhone) " (it asks you first)" else "") + ", so you can get them back. The new ones go into the music folder " +
                    "the old file was in (" + Music.downloadFolder() + " if it was in none), always as FLAC whatever Download quality is set to. It takes a while: you can keep listening, and Stop it in Settings.",
                    style = T.body)
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Replace every song Tidal has, even ones yours is as good as or better than", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(every, { every = it }, colors = swColors())
                }
            }
        },
        confirmButton = { TextButton({ close(); Music.upgradeSongs(if (all) null else tracks, every); ui.afterOption() }) { Text("Upgrade", color = C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Storage and damaged files: every damaged song, to tick. The ticked ones are got again (new copies put in their
 *  places) or never listed again. None is ticked to start with: a song that was never released can't be got again,
 *  and a search for it can bring another song of that name. */
@Composable
internal fun DamagedDialog(ui: Ui) {
    val fc = org.omarchy.music.FileCheck
    val res = fc.result
    val close = { ui.damagedOpen = false }
    if (res == null || res.damaged.isEmpty()) { androidx.compose.runtime.LaunchedEffect(Unit) { close() }; return }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val rows = res.tracks.indices.map { res.tracks[it] to res.damaged[it] }
    val spots = res.spots
    val chosen = rows.map { it.first }.filter { it.id in picked }
    val up = org.omarchy.music.Upgrades
    val again = chosen.filter { up.canGetAgain(it) }
    val unseen = again.filter { it.id !in up.plans }           // ticked, and not looked up yet
    val ready = again.filter { up.plans[it.id] != null }       // ticked, and what it'd be replaced with is shown
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("%,d damaged file%s".format(rows.size, if (rows.size != 1) "s" else ""), style = T.title) },
        text = {
            Column {
                Text("Listen plays a song from a few seconds before where its damage was found, so you can hear it for yourself; a song damaged in several places has one for each (A, B, C…). Tick songs, then choose. Show replacements looks each ticked song up and shows, under it, the very song it would be replaced with " +
                    "(its album, length and quality, and in red what is different from yours); nothing is downloaded yet. Download new copies then gets those, " +
                    "and puts each in the damaged file's place (a file of yours goes to $TRASH only after its new copy is here and you say yes). Never show again keeps " +
                    "the ticked files as they are and leaves them out of every later check: for a song that was never released, which can't be got again.",
                    style = T.sub)
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("Tick all", quiet = true) { picked = rows.map { it.first.id }.toSet() }
                    Pill("Untick all", quiet = true) { picked = emptySet() }
                    // Only these files looked at again: one you replaced yourself, or that has its new copy, leaves the list
                    if (fc.busy == null) Pill("Check these again", quiet = true) { fc.again() } else Text(fc.busy ?: "", style = T.sub)
                    Text("%,d ticked".format(chosen.size), style = T.sub)
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(rows.size) { i ->
                        val (t, d) = rows[i]
                        val on = t.id in picked
                        Row(Modifier.fillMaxWidth().clickable { picked = if (on) picked - t.id else picked + t.id }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(on, { picked = if (it) picked + t.id else picked - t.id })
                            Column(Modifier.weight(1f)) {
                                Text(t.title + " – " + t.artist, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(d.first.substringBefore("  (") + ": " + d.second, style = T.sub, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                // Damaged in several places: one to listen to each (A, B, C…), each from a few seconds before it
                                val places = spots.getOrElse(i) { emptyList() }
                                if (places.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Listen:", style = T.sub)
                                    places.forEachIndexed { k, s ->
                                        Pill((if (k < 26) ('A' + k).toString() else (k + 1).toString()) + " · " + org.omarchy.music.fmtTime(s), quiet = true) {
                                            val from = fc.listen(t, s)
                                            Music.toast(if (from > 0) "Playing from ${org.omarchy.music.fmtTime(from)}: the damage is a few seconds on" else "Playing it from the start")
                                        }
                                    }
                                }
                                // What it would be replaced with, once looked up (Show replacements)
                                if (t.id in up.plans) up.plans[t.id].let { p ->
                                    if (p == null) Text("→ Not found to download again: it is left as it is", style = T.sub.copy(color = C.red))
                                    else {
                                        Text("→ " + p.track.title + " – " + p.track.artist + " · " + p.info, style = T.sub.copy(color = C.accent), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (p.differs.isNotEmpty()) Text("Different from yours: " + p.differs.joinToString(", "), style = T.sub.copy(color = C.red))
                                    }
                                }
                            }
                            // Hear it for yourself: played from a few seconds before where the damage was found
                            val at = spots.getOrElse(i) { emptyList() }
                            if (at.size <= 1) Pill("Listen", quiet = true) {
                                val from = fc.listen(t, at.firstOrNull())
                                Music.toast(if (from > 0) "Playing from ${org.omarchy.music.fmtTime(from)}: the damage is a few seconds on" else "Playing it from the start")
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (chosen.isNotEmpty()) Pill("Never show again (%,d)".format(chosen.size), quiet = true) {
                        fc.leaveOut(chosen); picked = emptySet()
                        Music.toast("%,d left as %s, and out of later checks".format(chosen.size, if (chosen.size != 1) "they are" else "it is"))
                    }
                    if (up.planning != null) Text(up.planning ?: "", style = T.sub)
                    else if (unseen.isNotEmpty()) Pill("Show replacements (%,d)".format(unseen.size)) { up.plan(unseen) }
                    else if (ready.isNotEmpty() && Music.upgrading == null) Pill("Download new copies (%,d)…".format(ready.size)) {
                        val odd = ready.count { up.plans[it.id]?.differs?.isNotEmpty() == true }
                        ui.confirm = ("Download %,d damaged song%s again and put the new cop%s in place of the damaged file%s? ".format(
                            ready.size, if (ready.size != 1) "s" else "", if (ready.size != 1) "ies" else "y", if (ready.size != 1) "s" else "") +
                            (if (odd > 0) "%,d of them %s different from yours in some way (in red in the list): untick any you don't want. ".format(odd, if (odd != 1) "are" else "is") else "") +
                            "Only the songs you ticked, each replaced with the song shown under it. Your playlists, favorites and plays stay with each song. " +
                            "A damaged file is only removed after its new copy is here: one the app downloaded is replaced straight away, one of your own files goes to the bin when you say yes.") to
                            { close(); up.damaged(ready, ready.mapNotNull { t -> up.plans[t.id]?.let { t.id to it.match } }.toMap()) }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Close", color = C.muted) } })
}

/** After Upgrade: the songs it left because yours are as good or better. Replace them anyway? */
@Composable
internal fun UpgradeKeptDialog(kept: List<Pair<org.omarchy.music.Track, String>>) {
    val close = { Music.upgradeKept = null }
    val n = kept.size
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("$n song${if (n != 1) "s" else ""} kept as ${if (n != 1) "they are" else "it is"}", style = T.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (n != 1) "Yours are as good as Tidal's or better, so they weren't replaced:" else "Yours is as good as Tidal's or better, so it wasn't replaced:",
                    style = T.body)
                kept.take(8).forEach { (t, why) -> Text("• ${t.title} — ${t.artist}\n   $why", style = T.sub, modifier = Modifier.padding(top = 4.dp)) }
                if (n > 8) Text("…and ${n - 8} more", style = T.sub)
                Text("Replace them with Tidal's anyway? The new copies may be lower quality than yours (yours go to $TRASH).",
                    style = T.body, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton({ close(); Music.upgradeSongs(kept.map { it.first }, force = true) }) { Text("Replace anyway", color = C.red) } },
        dismissButton = { TextButton(close) { Text("Keep mine", color = C.muted) } })
}

/** Before downloading songs you may have: which ones, what you have of them, and for each one its own answer (6.0.2):
 *  keep both, replace yours, or leave it out. The chips at the top answer for all of them at once. */
@Composable
internal fun DupeDownloadDialog(new: List<org.omarchy.music.Track>, dupes: List<Pair<org.omarchy.music.Track, List<org.omarchy.music.Track>>>) {
    val R = org.omarchy.music.DupeChoiceRules
    val n = dupes.size
    val choices = remember(dupes) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val ids = remember(dupes) { dupes.map { it.first.id }.toSet() }
    val asked = remember(new) { new.map { it.id } }
    AlertDialog(onDismissRequest = { Music.answerDupes("cancel") }, containerColor = C.light,
        title = { Text(if (n == 1) "You may have this song already" else "You may have $n of these songs already", style = T.title) },
        text = {
            Column {
                Text("These look like the same song (the name, artist or album match closely). Pick for each: Keep both downloads it and keeps yours; " +
                    "Replace mine downloads it and puts your old copy in $TRASH; Leave out doesn't download it." +
                    (if (new.size > n) " The ${new.size - n} you haven't got ${if (new.size - n == 1) "is" else "are"} downloaded either way." else ""),
                    style = T.sub)
                if (n > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("All:", style = T.sub)
                    R.ALL.forEach { (k, l) -> Chip(l, ids.all { R.of(choices, it) == k }) { ids.forEach { choices[it] = k } } }
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(max = 340.dp)) {
                    items(dupes.size, key = { dupes[it].first.id }) { i ->
                        val (t, copies) = dupes[i]
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("“${t.title}” — ${t.artist}" + (if (t.album.isNotEmpty()) " (${t.album})" else ""), style = T.body)
                            copies.take(3).forEach { c ->
                                Text("you have: ${c.title} — ${c.artist}" + (if (c.album.isNotEmpty()) " (${c.album})" else "") +
                                    "\n   " + listOf(Music.copyInfo(c), org.omarchy.music.fmtTime(c.duration), Music.whereIs(c)).filter { it.isNotEmpty() }.joinToString(" · "),
                                    style = T.sub)
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                R.ALL.forEach { (k, l) -> Chip(l, R.of(choices, t.id) == k) { choices[t.id] = k } }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ Music.answerDupesEach(choices.toMap()) }) { Text(R.said(asked, ids, choices), color = C.accent) } },
        dismissButton = { TextButton({ Music.answerDupes("cancel") }) { Text("Cancel", color = C.muted) } })
}

/** Songs by several artists being downloaded (Settings › Your files › One main artist for downloads): which one each goes
 *  under. One answer for all the songs credited the same way; a tap answers. */
@Composable
internal fun OneArtistDialog() {
    val O = org.omarchy.music.OneArtist
    val groups = org.omarchy.music.OneArtistRules.grouped(O.asks) { it.credit }
    // (only its buttons close it: a stray tap beside it would leave every song as it is)
    AlertDialog(onDismissRequest = {}, containerColor = C.light,
        title = { Text("Which artist?", style = T.title) },
        text = {
            Column {
                Text((if (O.asks.size == 1) "This song is" else "These songs are") + " by several artists. Tap the one to put " + (if (O.asks.size == 1) "it" else "them") +
                    " under: their name alone goes into the artist and the album artist. The download goes on meanwhile.", style = T.sub)
                androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(max = 360.dp)) {
                    items(groups.size, key = { groups[it].first }) { i ->
                        val (credit, songs) = groups[i]
                        Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                            Text(songs.take(3).joinToString(", ") { "“${it.song.title}”" } + (if (songs.size > 3) " and ${songs.size - 3} more" else ""), style = T.body)
                            Text(credit, style = T.sub)
                            org.omarchy.music.OneArtistRules.names(credit).forEach { name ->
                                Row(Modifier.padding(top = 5.dp)) { Pill(name) { O.answer(credit, name) } }
                            }
                            Row(Modifier.padding(top = 5.dp)) { Pill("Leave as it is", quiet = true) { O.answer(credit, "") } }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ groups.forEach { O.answer(it.first, "") } }) { Text(if (groups.size > 1) "Leave them all as they are" else "Cancel", color = C.muted) } })
}

/** Your files Android is asked to put in its trash (Upgrade, Replace, Duplicates): it asks you, then they go. */
@Composable
internal fun Trasher() {
    var asked by remember { mutableStateOf<Music.TrashJob?>(null) }
    val ask = rememberFileRemoval(trash = true) { ok ->
        val job = asked
        asked = null
        if (job != null) Music.trashed(job, ok)
    }
    val job = Music.trashJob
    LaunchedEffect(job) {
        if (job == null || asked != null) return@LaunchedEffect
        val uris = job.tracks.mapNotNull { Music.phoneFile(it) }
        if (uris.isEmpty() || !canRemoveFiles) Music.trashed(job, false)
        else { asked = job; ask(uris) }
    }
}

/** A file of yours deleted while it played, where Android has to ask first: asked once another song is on and the app is
 *  on the screen ([org.omarchy.music.DeletingSongs.later]). */
@Composable
internal fun LaterDeleter() {
    var asked by remember { mutableStateOf<List<org.omarchy.music.DeleteLaterRules.Item>>(emptyList()) }
    val ask = rememberFileRemoval(trash = false) { ok ->
        val job = asked
        asked = emptyList()
        if (job.isNotEmpty()) org.omarchy.music.DeletingSongs.answered(job, ok)
    }
    val job = org.omarchy.music.DeletingSongs.toAsk
    LaunchedEffect(job) {
        if (job.isEmpty() || asked.isNotEmpty() || !canRemoveFiles) return@LaunchedEffect
        org.omarchy.music.AppVisible.awaitShown()
        val uris = job.mapNotNull { Music.phoneFile(it.track) }
        if (uris.isNotEmpty()) { asked = job; ask(uris) }
    }
}

/** Export: a playlist as an .m3u8 file, where you pick. */
@Composable
internal fun Exporter(ui: Ui) {
    var pending by remember { mutableStateOf<List<org.omarchy.music.Track>?>(null) }
    val save = rememberSaveFile("audio/x-mpegurl") { uri ->
        val t = pending
        pending = null
        if (uri != null && t != null) Music.exportM3u8(uri, t)
    }
    val job = ui.exportFor
    LaunchedEffect(job) {
        if (job == null) return@LaunchedEffect
        ui.exportFor = null
        pending = job.second
        save.launch(org.omarchy.music.pathPart(job.first, "Playlist") + ".m3u8")
    }
}

/** Delete: are you sure? Downloads go at once; the phone's own songs (other apps' files) only once
 *  Android asks too and you say yes there. (9.0.3, the owner's) It asks whether the songs leave your playlists,
 *  favorites and library too; if not, only the files go and the songs stream in the same places. */
@Composable
internal fun DeleteDialog(ui: Ui) {
    var phone by remember { mutableStateOf<List<org.omarchy.music.Track>>(emptyList()) }
    var everywhere by remember { mutableStateOf(false) }
    val ask = rememberFileRemoval(trash = !onPhone) { ok ->   // the PC's go to the Recycle Bin, as the Python app's
        // (the PC: when one of them couldn't go, the ones that did are still said to be gone)
        Music.phoneFilesDeleted(if (ok) phone else if (onPhone) emptyList() else phone.filter { t -> t.file?.let { !java.io.File(it).exists() } == true }, everywhere)
        if (!ok && !onPhone) Music.toast("Some files couldn't be deleted: they're still there")
        phone = emptyList()
    }
    val tracks = ui.deleteFor ?: return
    val downloads = tracks.filter { Music.lib.has(it.id) }
    val files = tracks.filter { Music.phoneFile(it) != null }
    val n = downloads.size + files.size
    val playingNow = Music.current()?.id
    val close = { ui.deleteFor = null }
    // A few files: looked for on your streaming service now, so you know before you delete them
    var found by remember(tracks) { mutableStateOf("") }
    LaunchedEffect(tracks) {
        if (files.isEmpty() || files.size > 25) return@LaunchedEffect
        found = if (files.size == 1) "Looking for it to stream…" else "Looking for them to stream…"
        val seen = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { files.map { it.title to org.omarchy.music.StreamInstead.find(it) } }
        found = org.omarchy.music.StreamInsteadRules.foundText(files.size, seen.count { it.second?.track != null },
            seen.filter { it.second != null && it.second?.track == null }.map { it.first }, seen.firstNotNullOfOrNull { it.second?.from?.ifEmpty { null } } ?: "")
    }
    fun delete(all: Boolean) {
        close(); ui.afterOption()
        everywhere = all
        Music.deleteDownloads(downloads, all)
        val playing = Music.current()?.id
        val todo = files.filter { it.id != playing }
        files.firstOrNull { it.id == playing }?.let { org.omarchy.music.DeletingSongs.later(it, all) }   // once another song is on
        if (todo.isNotEmpty() && canRemoveFiles) {
            phone = todo
            ask(todo.mapNotNull { Music.phoneFile(it) })
        }
    }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (n == 1) "Delete “${(downloads + files)[0].title}”?" else "Delete $n songs?", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Text(listOfNotNull(
                if (downloads.isNotEmpty()) "${if (n == 1) "Its" else "${downloads.size}"} downloaded file${if (downloads.size > 1) "s" else ""} will be deleted for good (you can download ${if (downloads.size > 1) "them" else "it"} again)." else null,
                if (files.isNotEmpty()) "${if (n == 1) "Its file" else "${files.size} files"} on the $DEVICE will be deleted" + if (!onPhone) " (into the Recycle Bin)." else if (Music.canWriteOwnFiles() && files.all { it.id == playingNow }) "." else ": Android asks you once more." else null,
                if (playingNow != null && (downloads + files).any { it.id == playingNow }) (if (n == 1) "It's playing now, so it goes" else "The one playing now goes") + " as soon as you switch songs." else null,
                (tracks.size - n).takeIf { it > 0 }?.let { left ->
                    if (left == 1) "1 of the songs you picked has no file here: it stays." else "$left of the songs you picked have no file here: they stay."
                },
                if (n > 0) org.omarchy.music.StreamInsteadRules.question(n) else null,
                found.ifEmpty { null },
            ).joinToString("\n\n"), style = T.body)
        },
        confirmButton = {
            TextButton({ delete(true) }, enabled = n > 0) { Text("Yes, remove from all", color = C.red) }
            TextButton({ delete(false) }, enabled = n > 0) { Text(if (n == 1) "No, stream it instead" else "No, stream them instead", color = C.accent) }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** (9.0.5, the owner's) Other device's songs › Delete from the other device: are you sure, and whether they leave your
 *  playlists, favorites and library too (as Delete permanently… asks). */
@Composable
internal fun DeleteThereDialog(ui: Ui) {
    val tracks = ui.deleteThereFor ?: return
    val R = org.omarchy.music.SongDeleteRules
    val other = org.omarchy.music.SongCopy.other
    val close = { ui.deleteThereFor = null }
    fun delete(everywhere: Boolean) { close(); ui.stopSelecting(); org.omarchy.music.SongDeletes.ask(tracks, everywhere) }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(R.question(tracks.size, tracks.firstOrNull()?.title.orEmpty(), other), style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = { Text(R.warning(tracks.size, other), style = T.body) },
        confirmButton = {
            TextButton({ delete(true) }) { Text("Yes, remove from all", color = C.red) }
            TextButton({ delete(false) }) { Text(if (tracks.size == 1) "No, stream it instead" else "No, stream them instead", color = C.accent) }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Edit tags…: the downloaded FLACs' tags. With several songs, a field they disagree on is left
 *  as it is in each unless you type in it. */
@Composable
internal fun TagsDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val songs = remember(tracks) { tracks.filter { org.omarchy.music.Tags.editableAny(it) != null } }
    var have by remember { mutableStateOf<Map<String, String?>?>(null) }
    val typed = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    LaunchedEffect(songs) {
        Music.bg({ org.omarchy.music.Tags.read(Music.ctx, songs.mapNotNull { org.omarchy.music.Tags.editableAny(it) }) }) { h, _ -> have = h ?: emptyMap() }
    }
    val close = { ui.editTagsFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (songs.size == 1) "Edit tags" else "Edit tags · ${songs.size} songs", style = T.title) },
        text = {
            val h = have
            if (h == null) Text("Reading the tags…", style = T.sub)
            else LazyColumn {
                if (songs.size < tracks.size) item {
                    Text("Only songs downloaded here can be edited: ${tracks.size - songs.size} of them are left out.", style = T.sub,
                        modifier = Modifier.padding(bottom = 6.dp))
                }
                items(org.omarchy.music.Tags.FIELDS.size) { i ->
                    val (k, label) = org.omarchy.music.Tags.FIELDS[i]
                    Text(label, style = T.sub, modifier = Modifier.padding(top = 4.dp))
                    Field(typed[k] ?: h[k] ?: "", if (h.containsKey(k) && h[k] == null) "Several (left as they are)" else "") { typed[k] = it }
                }
            }
        },
        confirmButton = {
            TextButton({ close(); Music.editTags(songs, org.omarchy.music.TagEdits.withAlbumArtist(songs, typed.toMap(), have.orEmpty())); ui.afterOption() }, enabled = have != null) {
                Text("Save", color = C.accent)
            }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

@Composable
internal fun NameDialog(title: String, start: String, dismiss: () -> Unit, done: (String) -> Unit) {
    var name by remember { mutableStateOf(start) }
    AlertDialog(onDismissRequest = dismiss, containerColor = C.light, title = { Text(title, style = T.title) },
        text = { Field(name, "Name") { name = it } },
        confirmButton = { TextButton({ if (name.isNotBlank()) done(name.trim()) }) { Text("OK", color = C.accent) } },
        dismissButton = { TextButton(dismiss) { Text("Cancel", color = C.muted) } })
}
