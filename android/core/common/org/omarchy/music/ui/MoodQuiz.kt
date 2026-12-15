package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omarchy.music.Music
import org.omarchy.music.Track

/** How long a quiz clip plays, in seconds, and where in the song it starts (a share of its length: past the intro). */
private const val CLIP_SECS = 20
private const val CLIP_AT = 0.4

/** (8.4, the owner's) Mood quiz: one song at a time, the ones the app is least sure of first (Check these), then others.
 *  Hear a 20-second clip from its middle or the whole song, tick the moods it should have, and Save (yours, as in the
 *  Tagger: songs like it learn from it), or Looks right. The same on the phone and the PC. */
@Composable
internal fun MoodQuizButton(ui: Ui, check: List<Pair<Track, org.omarchy.music.Moods.Judged>>, others: List<Track>) {
    var open by remember { mutableStateOf(false) }
    if (check.isEmpty() && others.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.light.copy(alpha = 0.6f))
        .clickable { open = true }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.MOOD, C.accent, 20.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Mood quiz", style = T.title)
            Text("One song at a time: hear a clip (or all of it) and say which moods fit", style = T.sub)
        }
    }
    if (open) {
        // The doubtful ones first, then a few others at random; fixed while the quiz is open
        val songs = remember { (check.map { it.first } + others.shuffled().take(30)).distinctBy { it.id }.take(50) }
        MoodQuiz(ui, songs) { open = false }
    }
}

@Composable
private fun MoodQuiz(ui: Ui, songs: List<Track>, close: () -> Unit) {
    val moods = org.omarchy.music.Moods
    var at by remember { mutableIntStateOf(0) }
    var done by remember { mutableIntStateOf(0) }
    var clipOf by remember { mutableStateOf<String?>(null) }   // the song whose clip is playing (it pauses after CLIP_SECS)
    val t = songs.getOrNull(at)
    fun next() { at++; clipOf = null }
    fun stopClip() { if (clipOf != null && Music.current()?.id == clipOf && !Music.paused) Music.togglePause(); clipOf = null }
    AlertDialog(onDismissRequest = { stopClip(); close() }, containerColor = C.light,
        title = { Text(if (t == null) "That's all" else "Mood quiz · ${at + 1} of ${songs.size}", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (t == null) { Text("You went through ${songs.size} songs and fixed $done. Thanks: songs that sound like them learn from it.", style = T.body); return@Column }
                val shown = remember(t.id, moods.version) { runCatching { moods.all(t) }.getOrDefault(emptyList()) }
                var ticked by remember(t.id) { mutableStateOf(shown) }
                Text(t.title, style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(t.artist.split(",")[0].trim(), style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Now: " + shown.joinToString(", ").ifEmpty { "no mood" }, style = T.sub, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("▶ Clip (${CLIP_SECS}s)") {
                        clipOf = t.id
                        val from = if (t.duration > 0) t.duration * CLIP_AT else 0.0
                        Music.playList(listOf(t))
                        Music.scope.launch {
                            delay(900); if (Music.current()?.id == t.id) Music.seek(from)
                            delay(CLIP_SECS * 1000L)
                            if (clipOf == t.id && Music.current()?.id == t.id && !Music.paused) { Music.togglePause(); clipOf = null }
                        }
                    }
                    Pill("▶ Whole song", quiet = true) {
                        clipOf = null
                        if (Music.current()?.id == t.id) { if (Music.paused) Music.togglePause() } else Music.playList(listOf(t))
                    }
                    LyricsButton(t)   // (8.4.6) its words in a window of their own
                }
                PreviewSeek(t)
                Text("Which moods fit it?", style = T.sub)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (m in moods.ALL) Chip(m, m in ticked) {
                        ticked = if (m in ticked) ticked - m
                        // Moods that never go together: ticking one unticks the other (Happy and Sad, Calm and Energetic)
                        else (ticked.filterNot { org.omarchy.music.MoodRules.apart(it, m) } + m).take(org.omarchy.music.MoodRules.MOST)
                    }
                }
                KeepForGood(KeepChoice.forGood) { KeepChoice.forGood = it }
                Text("Playing a clip or the song replaces what's playing.", style = T.sub)
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ticked != shown && ticked.isNotEmpty()) Pill("Save") { org.omarchy.music.MoodExamples.learnFrom(listOf(t), ticked); moods.pick(listOf(t), ticked, KeepChoice.forGood); done++; next() }
                    Pill("Looks right", quiet = true) { moods.looksRight(t); next() }
                    Pill("Skip", quiet = true) { next() }
                }
            }
        },
        confirmButton = { TextButton({ stopClip(); close() }) { Text(if (t == null) "Close" else "Done", color = C.accent) } })
}
