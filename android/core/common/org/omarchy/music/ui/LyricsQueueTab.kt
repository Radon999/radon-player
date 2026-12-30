package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.omarchy.music.LyricsQueue
import org.omarchy.music.Music
import org.omarchy.music.Track

/** Utilities › Queued lyrics edits: the songs you put aside to fix their lyrics (Queue a lyrics edit), each with what it
 *  has now, Listen, and Edit: its lyrics to change (or type, or paste) and Save, which writes them as the Lyrics tab's
 *  Edit does and takes the song off the list. As Queued mood edits. */
fun androidx.compose.foundation.lazy.LazyListScope.lyricsQueueView(ui: Ui) {
    val queued = org.omarchy.music.Prefs.text(LyricsQueue.PREF)
    val rows = LyricsQueue.shownNow(Triple(queued, org.omarchy.music.LyricsScan.version, Music.musicVersion))
    val items = rows?.map { it.item } ?: LyricsQueue.items()
    item {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("Songs whose lyrics you want to fix: select songs anywhere (My music, a playlist, the queue) and pick Queue a lyrics edit. " +
                "Here, Edit shows a song's lyrics to change, type or paste; Save writes them into the song's file (kept in the app " +
                "for a streamed song) and takes it off the list.", style = T.sub)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val here = rows.orEmpty().map { it.track }
                if (here.isNotEmpty()) Pill("Listen to them all", quiet = true) { Music.playList(here) }
                if (items.isNotEmpty()) Pill("Clear the list", quiet = true) { ui.confirm = "Take every song off the list? Their lyrics stay as they are." to { LyricsQueue.clear() } }
            }
        }
    }
    if (items.isEmpty()) { item { Empty("No queued lyrics edits", "Select songs and pick Queue a lyrics edit: they wait here until you have the time.") }; return }
    item { Section("%,d SONG%s".format(items.size, if (items.size != 1) "S" else "")) }
    if (rows == null) { item { Empty("Finding these songs…", "") }; return }
    val fit = rows.filter { fits(ui, it.item.title, it.item.artist, it.track.album) }
    if (fit.isEmpty()) noneFound(ui)
    for (r in fit) item(key = "lq-" + r.item.title + "\t" + r.item.artist) { QueuedLyricsRow(ui, r) }
}

/** Whether a tap on a line in the lyrics editor moves the song to that line (on, until you untick it: kept). */
internal object LyricsTapJump {
    const val PREF = "lyrics_edit_tap_jumps"
    var on by mutableStateOf(org.omarchy.music.Prefs.on(PREF, true))
    fun set(v: Boolean) { on = v; org.omarchy.music.Prefs.set(PREF, v) }
}

/** The tick above the lyrics editor: unticked, a tap on a line only puts the cursor there and the song plays on (for
 *  when you know what you want to change and would rather keep listening). */
@Composable
internal fun LyricsTapSwitch() {
    Row(Modifier.fillMaxWidth().clickable { LyricsTapJump.set(!LyricsTapJump.on) }, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(LyricsTapJump.on, { LyricsTapJump.set(it) },
            colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted))
        Text("${TAP.replaceFirstChar { it.uppercase() }} a line to go to it in the song", style = T.sub.copy(color = C.fg))
    }
}

/** The box lyrics are edited in (the Lyrics tab's Edit, and Queued lyrics edits). With timed lines, a tap on a line (or
 *  moving the cursor to it) plays the song from that line, as a tap on a line of synced lyrics does: hear the line you
 *  doubt, and put it right. Words with no times (most lyrics waiting to be fixed): while the song is playing, a tap
 *  goes to about where that line is sung ([LyricEditRules.guessTime]). Typing never moves the song. onLine: the time
 *  (seconds) of the line gone to. playingSecs: the song's length while it is the one playing, else 0. */
@Composable
internal fun LyricsEditField(text: String, onChange: (String) -> Unit, modifier: Modifier, playingSecs: () -> Double = { 0.0 }, onLine: (Double) -> Unit) {
    val R = org.omarchy.music.LyricEditRules
    var tf by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(text)) }
    if (tf.text != text) tf = tf.copy(text = text)   // (changed from outside)
    var line by remember { mutableStateOf(-1) }
    androidx.compose.material3.OutlinedTextField(tf, { v ->
        val typed = v.text != tf.text
        tf = v
        val at = R.lineAt(v.text, v.selection.start)
        if (typed) { onChange(v.text); line = at }
        else if (v.selection.collapsed && at != line) {
            line = at
            if (LyricsTapJump.on) (R.timeAtCursor(v.text, v.selection.start) ?: (if (R.timed(v.text)) null else R.guessTime(v.text, at, playingSecs())))?.let(onLine)
        }
    }, modifier = modifier)
}

/** The song's length while it is the one playing (for [LyricsEditField]): 0 when another song, or none, is. */
internal fun playingSecsOf(t: org.omarchy.music.Track): Double = if (Music.current()?.id == t.id) Music.duration else 0.0

/** Plays t from a line's time (see [LyricsEditField]): the song playing is moved there (and goes on if it was paused);
 *  another song playing, this one is started first. */
internal fun playFromLine(t: org.omarchy.music.Track, time: Double) {
    val at = org.omarchy.music.LyricEditRules.startFor(time)
    if (Music.current()?.id == t.id) { Music.seek(at); if (Music.paused) Music.togglePause(); return }
    Music.playList(listOf(t))
    Music.scope.launch { kotlinx.coroutines.delay(900); if (Music.current()?.id == t.id) Music.seek(at) }
}

/** A song waiting in a queue (lyrics to edit, colours to correct): its cover (a tap plays it), its name and a line on it. */
@Composable
internal fun QueuedSongHead(t: Track, title: String, line: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val art = remember(t) { artModel(t) }   // (it looks on disk: once, not at each redraw)
        ArtImage(art, 44.dp, Modifier.clickable { Music.playList(listOf(t)) })
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QueuedLyricsRow(ui: Ui, r: LyricsQueue.Shown) {
    val i = r.item; val t = r.track
    // The editor: closed (null), or the text being edited; the app's own mark on timed lyrics is kept apart
    var text by remember(i.key) { mutableStateOf<String?>(null) }
    var mark by remember(i.key) { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember(i.key) { mutableStateOf(false) }
    var saving by remember(i.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(C.card)
        .border(1.dp, C.line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        QueuedSongHead(t, i.title, i.artist + " · now: " + r.has + if (!r.yours) " · streamed" else "")
        // Listen while you read along: play it (or pause), and jump on
        val playing = Music.current()?.id == t.id
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!playing) Pill("▶ Listen", quiet = text == null) { Music.playList(listOf(t)) }
            else {
                Pill(if (Music.paused) "▶ Play" else "⏸ Pause") { Music.togglePause() }
                val len = org.omarchy.music.PlaybackCore.duration
                if (len > 30) {
                    Pill("−10 s", quiet = true) { Music.seek((org.omarchy.music.PlaybackCore.position - 10).coerceAtLeast(0.0)) }
                    Pill("+20 s", quiet = true) { Music.seek((org.omarchy.music.PlaybackCore.position + 20).coerceAtMost(len - 1)) }
                }
            }
            if (text == null) {
                Pill(if (loading) "Opening…" else "Edit lyrics") {
                    if (loading) return@Pill
                    loading = true
                    Music.bg({ LyricsQueue.textOf(t) }) { got, _ -> loading = false; text = got?.first.orEmpty(); mark = got?.second.orEmpty() }
                }
                // The Lyrics tab, with the song playing: its search by another name, timing by listening and the rest
                Pill("Open in Lyrics", quiet = true) { Music.playList(listOf(t)); goTo(ui, "lyrics") }
                Pill("Take off the list", quiet = true) { LyricsQueue.remove(i) }
            }
        }
        PreviewSeek(t)
        val editing = text ?: return@Column
        Text((if (mark.isNotEmpty() || org.omarchy.music.Lyrics.parseLrc(editing).isNotEmpty()) "Each line starts with when it's sung ([minutes:seconds]): change the words, or the times. " else "") +
            (if (editing.isBlank()) "It has no lyrics yet: type or paste them. " else "") +
            (if (org.omarchy.music.LyricEditRules.timed(editing)) "${TAP.replaceFirstChar { it.uppercase() }} a line to hear the song from there. "
                else if (editing.isNotBlank()) (if (playing) "${TAP.replaceFirstChar { it.uppercase() }} a line to hear about where it's sung (these words have no times, so it's a close guess: −10 s and +20 s move it). "
                    else "Press Listen, then $TAP a line to hear about where it's sung. ") else "") +
            "Saving puts them straight into the song's file" + (if (org.omarchy.music.LyricsScan.pathOf(t) == null) " (this one is streamed: kept in the app)" else "") + ".",
            style = T.sub, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        LyricsTapSwitch()
        LyricsEditField(editing, { text = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 380.dp).typing(), { playingSecsOf(t) }) { at -> playFromLine(t, at) }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            Pill("Cancel", quiet = true) { text = null }
            Pill(if (saving) "Saving…" else "Save") {
                if (saving) return@Pill
                saving = true
                LyricsQueue.write(i, t, editing, mark) { ok -> saving = false; if (ok) text = null }
            }
        }
    }
}
