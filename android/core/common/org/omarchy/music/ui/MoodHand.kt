package org.omarchy.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import kotlinx.coroutines.launch
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import org.omarchy.music.Music
import org.omarchy.music.Track
import org.omarchy.music.fmtTime

/** (8.4.3, the owner's) Wherever moods are chosen by hand (the Tagger, Not this mood, the Mood quiz, Check these, Queued
 *  mood edits): keep the choice for good (no scan ever changes it) or let a later rescan change it. Off at first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeepForGood(forGood: Boolean, onChange: (Boolean) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Keep it for good?", style = T.sub, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 2.dp))
        Chip("Yes: no scan changes it", forGood) { onChange(true) }
        Chip("No: a rescan may change it", !forGood) { onChange(false) }
    }
}

/** The choice above, remembered while the app runs (so it needn't be made again for every song). */
internal object KeepChoice {
    var forGood by mutableStateOf(false)
}

/** (8.4.3, the owner's) A seek bar under a song's preview (Check these, the Mood quiz, Discovery…): while that song is
 *  the one playing, it shows where the song is and a drag moves it there. Nothing when another song is playing. */
@Composable
internal fun PreviewSeek(t: Track?) {
    val cur = Music.current()
    if (t == null || cur?.id != t.id) return
    val len = Music.duration.takeIf { it > 0 } ?: t.duration
    if (len <= 0) return
    var drag by remember(t.id) { mutableStateOf<Float?>(null) }
    val at = drag ?: Music.position.toFloat().coerceIn(0f, len.toFloat())
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(fmtTime(at.toDouble()), style = T.sub, modifier = Modifier.width(44.dp))
        Slider(at, { drag = it }, valueRange = 0f..len.toFloat(), modifier = Modifier.weight(1f),
            onValueChangeFinished = { drag?.let { Music.seek(it.toDouble()) }; drag = null },
            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f)))
        Text(fmtTime(len), style = T.sub, modifier = Modifier.padding(start = 6.dp))
    }
}

/** (8.4.3, the owner's) In red, right in the Moods and DJ tabs (not behind an ⓘ): a full rescan is recommended, until one
 *  has gone through by 8.4.3's rules ([org.omarchy.music.Moods.rescanDue]). */
@Composable
internal fun RescanNotice(inset: Boolean = true) {
    val v = org.omarchy.music.Moods.version
    val due by androidx.compose.runtime.produceState(false, v, org.omarchy.music.Moods.reading == null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { org.omarchy.music.Moods.rescanDue() }
    }
    if (!due) return
    Text("Highly recommended: clear your moods completely (from the files too: Settings › Scanner › Lyrics & moods › Remove all moods) and do a " +
        "complete rescan (Scan moods). In 8.4.3 the way the scan decides moods has been greatly overhauled for better " +
        "results, and some changes are so big that the moods found before don't match them. If you're happy with where " +
        "your moods are, you can leave them as they are, but for the best results do a complete rescan. This goes away " +
        "once a complete rescan has been done.",
        style = T.sub.copy(color = C.red), modifier = Modifier.padding(horizontal = if (inset) 14.dp else 0.dp, vertical = 6.dp))
}

/** (8.4.6, the owner's) Lyrics… wherever moods are chosen by hand (the Tagger, Mood is right / wrong, Check these,
 *  the Mood quiz, Queued mood edits): the song's lyrics in a window of their own, big enough to read, to judge its
 *  mood by its words. Found as the lyrics are anywhere in the app (the file, then the lyrics sites).
 *  (8.4.25, the owner's) Timed when they can be: the line being sung lit up and kept in view as the song plays, with the
 *  song's own Play and seek bar in the window, so you see where you are in the song and in its words together; a tap
 *  on a line plays it from there. [play] starts the song as the screen behind would (its own list). */
@Composable
internal fun LyricsButton(t: Track, play: (() -> Unit)? = null) {
    var open by remember(t.id) { mutableStateOf(false) }
    Pill("Lyrics…", quiet = true) { open = true }
    if (open) LyricsWindow(t, play) { open = false }
}

@Composable
internal fun LyricsWindow(t: Track, play: (() -> Unit)? = null, close: () -> Unit) {
    var words by remember(t.id) { mutableStateOf<String?>(null) }
    var timed by remember(t.id) { mutableStateOf<List<Pair<Double, String>>>(emptyList()) }
    var done by remember(t.id) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(t.id) {
        Music.bg({
            val g = runCatching { org.omarchy.music.Lyrics.get(Music.ctx, t) }.getOrNull()
            var lines = org.omarchy.music.Lyrics.parseLrc(g?.synced)
            // Only the words here (the file's): their timing looked up as the Lyrics tab does
            if (lines.isEmpty() && g?.instrumental != true)
                lines = org.omarchy.music.Lyrics.parseLrc(runCatching { org.omarchy.music.Lyrics.timed(Music.ctx, t) }.getOrNull())
            Triple(lines, g?.let { org.omarchy.music.LyricsTags.words(it) }, g?.instrumental == true)
        }) { r, _ ->
            timed = r?.first.orEmpty()
            words = r?.second ?: if (r?.third == true) "(An instrumental: no words.)" else null
            done = true
        }
    }
    val start = play ?: { Music.playList(listOf(t)) }
    val here = Music.current()?.id == t.id
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(t.title + " · " + t.artist.split(",")[0].trim(), style = T.head) },
        text = {
            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(if (here && !Music.paused) "❚❚ Pause" else "▶ Play", quiet = !here) { if (here) Music.togglePause() else start() }
                    Text(if (timed.isNotEmpty()) (if (here) "The line being sung is lit: tap a line to play from there" else "Play it to follow along")
                        else if (done && words != null) "These lyrics have no timing: the words only" else "", style = T.sub)
                }
                PreviewSeek(t)
                if (timed.isNotEmpty())
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(420.dp)) {
                        Synced(timed, ink = C.fg, size = 17.sp, follow = here) { at ->
                            if (Music.current()?.id == t.id) { Music.seek(at); if (Music.paused) Music.togglePause() }
                            else {
                                start()
                                Music.scope.launch { kotlinx.coroutines.delay(900); if (Music.current()?.id == t.id) Music.seek(at) }
                            }
                        }
                    }
                else androidx.compose.foundation.layout.Box(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(words ?: if (done) "No lyrics found for this song." else "Finding the lyrics…", style = T.body.copy(lineHeight = 24.sp))
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(close) { Text("Close", color = C.accent) } })
}

