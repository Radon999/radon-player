package org.omarchy.music.ui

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
import org.omarchy.music.SongCutter
import org.omarchy.music.Track

/** Cut… (one song's options): where the song should start and end from now on, set with two sliders or found by the
 *  app (the silence at its ends), heard before anything is done, and asked once more before the file is changed. */
@Composable
internal fun CutDialog(ui: Ui, t: Track) {
    var song by remember(t.id) { mutableStateOf(0.0) }          // how long it is (0: being read)
    var start by remember(t.id) { mutableStateOf(0.0) }
    var end by remember(t.id) { mutableStateOf(0.0) }
    var busy by remember(t.id) { mutableStateOf("") }           // what is going on, in words ("": nothing)
    LaunchedEffect(t.id) {
        Music.bg({ SongCutter.lengthOf(t) }) { len, _ -> val l = (len ?: t.duration).coerceAtLeast(0.0); song = l; start = 0.0; end = l }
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
            org.omarchy.music.CutQueue.done(t)   // (it was waiting in Queued song cuts: done with)
            Music.toast(if (waits) "Cut: “${t.title}” is playing, so its file is changed as soon as it has finished (it will be ${CutRules.clock(secs)} long)"
                else "Cut: “${t.title}” is now ${CutRules.clock(secs)} long")
            close()
        }
    }
    AlertDialog(onDismissRequest = { if (busy.isEmpty()) close() }, containerColor = C.light,
        title = { Text("Cut “${t.title}”", style = T.title, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Takes silence, or anything else unwanted, off the start or the end of this song's file, for good. The part that stays isn't " +
                    "touched or converted, so it sounds exactly as it did.", style = T.sub)
                if (song <= 0) Text("Reading the song…", style = T.sub, modifier = Modifier.padding(top = 10.dp))
                else {
                    val sliders = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f))
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Starts", style = T.sub, modifier = Modifier.width(48.dp))
                        Slider(start.toFloat(), { v -> CutRules.bounds(v.toDouble(), end, song, "start").let { start = it.first; end = it.second } },
                            valueRange = 0f..song.toFloat(), enabled = busy.isEmpty(), modifier = Modifier.weight(1f), colors = sliders)
                        Text(CutRules.clock(start), style = T.sub, modifier = Modifier.width(58.dp).padding(start = 6.dp))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ends", style = T.sub, modifier = Modifier.width(48.dp))
                        Slider(end.toFloat(), { v -> CutRules.bounds(start, v.toDouble(), song, "end").let { start = it.first; end = it.second } },
                            valueRange = 0f..song.toFloat(), enabled = busy.isEmpty(), modifier = Modifier.weight(1f), colors = sliders)
                        Text(CutRules.clock(end), style = T.sub, modifier = Modifier.width(58.dp).padding(start = 6.dp))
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
            TextButton({ ui.confirm = CutRules.CONFIRM to { cutNow() } }, enabled = busy.isEmpty() && CutRules.cuts(start, end, song)) {
                Text("Apply", color = if (busy.isEmpty() && CutRules.cuts(start, end, song)) C.red else C.muted) }
        },
        dismissButton = { TextButton({ if (busy.isEmpty()) close() }) { Text("Cancel", color = C.muted) } })
}
