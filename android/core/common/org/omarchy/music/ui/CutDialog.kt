package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omarchy.music.CutRules
import org.omarchy.music.Music
import org.omarchy.music.SeparateRules
import org.omarchy.music.SongCutter
import org.omarchy.music.Track

/** Cut/Separate… (one song's options). Cut: where the song should start and end from now on, set with two sliders or found by the
 *  app (the silence at its ends), heard before anything is done, and asked once more before the file is changed. */
@Composable
internal fun CutDialog(ui: Ui, t: Track) {
    var song by remember(t.id) { mutableStateOf(0.0) }          // how long it is (0: being read)
    var start by remember(t.id) { mutableStateOf(0.0) }
    var end by remember(t.id) { mutableStateOf(0.0) }
    var busy by remember(t.id) { mutableStateOf("") }           // what is going on, in words ("": nothing)
    // Separate (the tick): one part of the song made a song of its own, instead of a cut
    var separate by remember(t.id) { mutableStateOf(ui.cutAsSeparate) }
    var firstEnds by remember(t.id) { mutableStateOf(0.0) }     // where the first part ends
    var secondStarts by remember(t.id) { mutableStateOf(0.0) }  // where the second starts (what's between is thrown away)
    var carry by remember(t.id) { mutableStateOf(false) }       // the new song is given this song's plays
    val playsNow = remember(t.id) { runCatching { Music.playCounts()[org.omarchy.music.PlaysApart.playKey(t)] ?: 0 }.getOrDefault(0) }
    var newIsSecond by remember(t.id) { mutableStateOf(true) }  // which part becomes the new song
    var naming by remember(t.id) { mutableStateOf(false) }      // the new song's name is being asked
    var newName by remember(t.id) { mutableStateOf("") }
    LaunchedEffect(t.id) {
        Music.bg({ SongCutter.lengthOf(t) }) { len, _ ->
            val l = (len ?: t.duration).coerceAtLeast(0.0); song = l; start = 0.0; end = l
            SeparateRules.bounds(l / 2, l / 2, l).let { firstEnds = it.first; secondStarts = it.second }
        }
    }
    val close = { ui.cutFor = null }
    val playingIt = Music.current()?.id == t.id
    /** Plays the song from a place (starting it if another is playing), and stops at [until] when that is given. */
    fun hear(from: Double, until: Double? = null) {
        val at = from.coerceAtLeast(0.0)
        if (Music.current()?.id == t.id) { Music.seek(at); if (Music.paused) Music.togglePause() }
        else { Music.playList(listOf(t)); Music.scope.launch { delay(900); if (Music.current()?.id == t.id) Music.seek(at) } }
        if (until != null) Music.scope.launch {
            delay(1500)
            // (it stops where the song would end; given up on if you move about in the song or change it meanwhile)
            for (i in 0 until 200) {
                if (Music.current()?.id != t.id || Music.paused || Music.position < at - 1 || Music.position > until + 2) return@launch
                if (Music.position >= until) { Music.togglePause(); return@launch }
                delay(50)
            }
        }
    }
    fun cutNow() {
        val a = start; val b = end
        busy = "Cutting…"
        Music.bg({ SongCutter.cut(t, a, b) }) { res, err ->
            busy = ""
            if (res == null) { Music.toast("Couldn't cut it: " + (err?.message ?: "?").take(140) + ". Your file is as it was."); return@bg }
            val (secs, waits) = res
            SongCutter.applied(t, secs, a)
            org.omarchy.music.EditedSongs.note(t)
            org.omarchy.music.CutQueue.done(t)   // (it was waiting in Queued song cuts: done with)
            Music.toast(if (waits) "Cut: “${t.title}” is playing, so its file is changed as soon as it has finished (it will be ${CutRules.clock(secs)} long)"
                else "Cut: “${t.title}” is now ${CutRules.clock(secs)} long")
            close()
        }
    }
    fun separateNow() {
        val (a, b) = SeparateRules.bounds(firstEnds, secondStarts, song)
        val second = newIsSecond; val name = newName.trim(); val given = if (carry) playsNow else 0
        busy = "Separating…"
        Music.bg({ SongCutter.separate(t, a, b, second, name) }) { res, err ->
            busy = ""
            if (res == null) { Music.toast("Couldn't separate it: " + (err?.message ?: "?").take(160) + ". Your file is as it was."); return@bg }
            val (secs, waits, _) = res
            org.omarchy.music.EditedSongs.note(listOf(t, org.omarchy.music.Track("", title = name, artist = t.artist, album = t.album)))   // (both parts)
            SongCutter.applied(t, secs, if (second) 0.0 else b)   // (the first part gone: its timed lyrics move sooner)
            org.omarchy.music.CutQueue.done(t)
            // Remembered: the two were one song, which a service still lists as one (you have it, whatever you rename them to)
            org.omarchy.music.SeparatedRules.let { R -> org.omarchy.music.Prefs.setText(R.PREF, R.write(R.added(R.parse(org.omarchy.music.Prefs.text(R.PREF)),
                org.omarchy.music.SeparatedRules.Pair2(t.artist, t.title, name, t.id, given)))) }
            org.omarchy.music.MostPlayed.forget()
            Music.toast(SeparateRules.doneText(t.title, name, waits))
            // The new song is read into your music (the phone's own list of songs takes a moment to see a new file)
            Music.scope.launch { delay(2500); Music.rescan(); delay(6000); Music.rescan(); delay(1500); runCatching { org.omarchy.music.Stats.refresh() } }
            close()
        }
    }
    if (naming) AlertDialog(onDismissRequest = { naming = false }, containerColor = C.light,
        title = { Text("Name the new song", style = T.title) },
        text = {
            Column {
                Text("Everything else (artist, album, cover, year…) is copied from “${t.title}”. " +
                    (if (carry && playsNow > 0) "It starts with that song's %,d plays.".format(playsNow) else "It starts with no plays."), style = T.sub)
                Field(newName, "The new song's name") { newName = it }
                SeparateRules.nameProblem(newName, t.title).takeIf { it.isNotEmpty() && newName.isNotBlank() }?.let {
                    Text(it, style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 4.dp)) }
            }
        },
        confirmButton = {
            val ok = SeparateRules.nameProblem(newName, t.title).isEmpty()
            TextButton({ if (ok) { naming = false; ui.confirm = SeparateRules.CONFIRM to { separateNow() } } }, enabled = ok) {
                Text("Apply", color = if (ok) C.red else C.muted) }
        },
        dismissButton = { TextButton({ naming = false }) { Text("Back", color = C.muted) } })
    else AlertDialog(onDismissRequest = { if (busy.isEmpty()) close() }, containerColor = C.light,
        title = { Text((if (separate) "Separate" else "Cut") + " “${t.title}”", style = T.title, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (separate) "For a file that holds two songs (a hidden track after a silence, or two songs in one): one part stays this song, " +
                        "with its name and its plays; the other becomes a song of its own in a new file beside it, with the same tags but a name " +
                        "you give, starting at no plays. Neither part is converted, so both sound exactly as they did."
                    else "Takes silence, or anything else unwanted, off the start or the end of this song's file, for good. The part that stays isn't " +
                        "touched or converted, so it sounds exactly as it did.", style = T.sub)
                Row(Modifier.fillMaxWidth().clickable(enabled = busy.isEmpty()) { separate = !separate }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(separate, { if (busy.isEmpty()) separate = it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted))
                    Text("Separate: make part of this song its own song", style = T.sub.copy(color = C.fg))
                }
                if (song <= 0) Text("Reading the song…", style = T.sub, modifier = Modifier.padding(top = 10.dp))
                else if (separate) {
                    if (!SeparateRules.can(song)) Text("This song is too short to separate.", style = T.sub, modifier = Modifier.padding(top = 8.dp))
                    else {
                        val sliders = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f))
                        Text("The first song ends at", style = T.sub, modifier = Modifier.padding(top = 6.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Slider(firstEnds.toFloat(), { v -> SeparateRules.bounds(v.toDouble(), secondStarts, song, "first").let { firstEnds = it.first; secondStarts = it.second } },
                                valueRange = 0f..song.toFloat(), enabled = busy.isEmpty(), modifier = Modifier.weight(1f), colors = sliders)
                            TimeTap(CutRules.clock(firstEnds), firstEnds, song, "The first song ends at", T.sub, Modifier.width(58.dp).padding(start = 6.dp), busy.isEmpty()) { v -> SeparateRules.bounds(v, secondStarts, song, "first").let { firstEnds = it.first; secondStarts = it.second } }
                        }
                        Text("The second song starts at", style = T.sub)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Slider(secondStarts.toFloat(), { v -> SeparateRules.bounds(firstEnds, v.toDouble(), song, "second").let { firstEnds = it.first; secondStarts = it.second } },
                                valueRange = 0f..song.toFloat(), enabled = busy.isEmpty(), modifier = Modifier.weight(1f), colors = sliders)
                            TimeTap(CutRules.clock(secondStarts), secondStarts, song, "The second song starts at", T.sub, Modifier.width(58.dp).padding(start = 6.dp), busy.isEmpty()) { v -> SeparateRules.bounds(firstEnds, v, song, "second").let { firstEnds = it.first; secondStarts = it.second } }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton({
                                busy = "Listening for the silence between them…"
                                Music.bg({ SongCutter.gap(t) }) { found, _ ->
                                    busy = ""
                                    if (found == null) Music.toast("No silence found between two songs: set the sliders yourself")
                                    else { firstEnds = found.first; secondStarts = found.second }
                                }
                            }, enabled = busy.isEmpty()) { Text("Find the silence between them", color = C.accent) }
                            TextButton({ hear(firstEnds - 5, firstEnds) }, enabled = busy.isEmpty()) { Text("Hear the first's end", color = C.accent) }
                            TextButton({ hear(secondStarts) }, enabled = busy.isEmpty()) { Text("Hear the second's start", color = C.accent) }
                        }
                        if (playingIt) Row(Modifier.horizontalScroll(rememberScrollState())) {
                            TextButton({ SeparateRules.bounds(Music.position, secondStarts, song, "first").let { firstEnds = it.first; secondStarts = it.second } }, enabled = busy.isEmpty()) {
                                Text("The first ends where it's playing now", color = C.accent) }
                            TextButton({ SeparateRules.bounds(firstEnds, Music.position, song, "second").let { firstEnds = it.first; secondStarts = it.second } }, enabled = busy.isEmpty()) {
                                Text("The second starts where it's playing now", color = C.accent) }
                        }
                        Row(Modifier.fillMaxWidth().clickable(enabled = busy.isEmpty()) { newIsSecond = !newIsSecond }, verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(!newIsSecond, { if (busy.isEmpty()) newIsSecond = !it },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted))
                            Text("The first part is the new song (unticked: the second part is)", style = T.sub.copy(color = C.fg))
                        }
                        Row(Modifier.fillMaxWidth().clickable(enabled = busy.isEmpty()) { carry = !carry }, verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(carry, { if (busy.isEmpty()) carry = it },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted))
                            Text(org.omarchy.music.SeparatedRules.carryText(playsNow) + " (unticked: it starts at none)", style = T.sub.copy(color = C.fg))
                        }
                        Text(if (busy.isNotEmpty()) busy else SeparateRules.summary(t.title, firstEnds, secondStarts, song, newIsSecond),
                            style = T.sub.copy(color = if (busy.isNotEmpty()) C.accent else C.fg), modifier = Modifier.padding(top = 6.dp))
                        if (playingIt && busy.isEmpty()) Text("This song is playing: its own file is shortened once it has finished.", style = T.sub, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                else {
                    val sliders = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f))
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Starts", style = T.sub, modifier = Modifier.width(48.dp))
                        Slider(start.toFloat(), { v -> CutRules.bounds(v.toDouble(), end, song, "start").let { start = it.first; end = it.second } },
                            valueRange = 0f..song.toFloat(), enabled = busy.isEmpty(), modifier = Modifier.weight(1f), colors = sliders)
                        TimeTap(CutRules.clock(start), start, song, "Starts at", T.sub, Modifier.width(58.dp).padding(start = 6.dp), busy.isEmpty()) { v -> CutRules.bounds(v, end, song, "start").let { start = it.first; end = it.second } }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ends", style = T.sub, modifier = Modifier.width(48.dp))
                        Slider(end.toFloat(), { v -> CutRules.bounds(start, v.toDouble(), song, "end").let { start = it.first; end = it.second } },
                            valueRange = 0f..song.toFloat(), enabled = busy.isEmpty(), modifier = Modifier.weight(1f), colors = sliders)
                        TimeTap(CutRules.clock(end), end, song, "Ends at", T.sub, Modifier.width(58.dp).padding(start = 6.dp), busy.isEmpty()) { v -> CutRules.bounds(start, v, song, "end").let { start = it.first; end = it.second } }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton({
                            busy = "Listening for the silence…"
                            Music.bg({ SongCutter.silence(t) }) { found, _ ->
                                busy = ""
                                if (found == null) Music.toast("Couldn't listen to this song: set the sliders yourself")
                                else {
                                    val (a, b) = CutRules.bounds(found.first, minOf(found.second, song), song)
                                    start = a; end = b
                                    if (!CutRules.cuts(a, b, song)) Music.toast("No silence found at its start or its end")
                                }
                            }
                        }, enabled = busy.isEmpty()) { Text("Find the silence", color = C.accent) }
                        TextButton({ hear(start) }, enabled = busy.isEmpty()) { Text("Hear the new start", color = C.accent) }
                        TextButton({ hear(end - 5, end) }, enabled = busy.isEmpty()) { Text("Hear the new end", color = C.accent) }
                    }
                    if (playingIt) TextButton({ CutRules.bounds(start, Music.position, song, "end").let { start = it.first; end = it.second } }, enabled = busy.isEmpty()) {
                        Text("End it where it's playing now (${CutRules.clock(Music.position)})", color = C.accent) }
                    Text(if (busy.isNotEmpty()) busy else CutRules.summary(start, end, song), style = T.sub.copy(color = if (busy.isNotEmpty()) C.accent else C.fg),
                        modifier = Modifier.padding(top = 6.dp))
                    if (playingIt && busy.isEmpty()) Text("This song is playing: its file is changed once it has finished.", style = T.sub, modifier = Modifier.padding(top = 4.dp))
                }
            }
        },
        confirmButton = {
            if (separate) {
                val ok = busy.isEmpty() && SeparateRules.can(song)
                // (the name is asked first, then the warning, then it is done)
                TextButton({ if (newName.isBlank()) newName = SeparateRules.firstName(t.title, newIsSecond); naming = true }, enabled = ok) {
                    Text("Apply", color = if (ok) C.red else C.muted) }
            }
            else TextButton({ ui.confirm = CutRules.CONFIRM to { cutNow() } }, enabled = busy.isEmpty() && CutRules.cuts(start, end, song)) {
                Text("Apply", color = if (busy.isEmpty() && CutRules.cuts(start, end, song)) C.red else C.muted) }
        },
        dismissButton = { TextButton({ if (busy.isEmpty()) close() }) { Text("Cancel", color = C.muted) } })
}
