package org.omarchy.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
 *  mood by its words. Found as the lyrics are anywhere in the app (the file, then the lyrics sites). */
@Composable
internal fun LyricsButton(t: Track) {
    var open by remember(t.id) { mutableStateOf(false) }
    Pill("Lyrics…", quiet = true) { open = true }
    if (open) LyricsWindow(t) { open = false }
}

@Composable
internal fun LyricsWindow(t: Track, close: () -> Unit) {
    var words by remember(t.id) { mutableStateOf<String?>(null) }
    var done by remember(t.id) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(t.id) {
        Music.bg({ org.omarchy.music.LyricsScan.wordsFor(t) }) { r, _ ->
            words = r?.first ?: if (r?.second == true) "(An instrumental: no words.)" else null
            done = true
        }
    }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(t.title + " · " + t.artist.split(",")[0].trim(), style = T.head) },
        text = {
            androidx.compose.foundation.layout.Box(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(words ?: if (done) "No lyrics found for this song." else "Finding the lyrics…", style = T.body.copy(lineHeight = 24.sp))
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(close) { Text("Close", color = C.accent) } })
}
