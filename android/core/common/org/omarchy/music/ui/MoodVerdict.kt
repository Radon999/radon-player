package org.omarchy.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.MoodExampleRules
import org.omarchy.music.MoodExamples
import org.omarchy.music.MoodTestRules
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.Track
import org.omarchy.music.YourCopies

/** (8.4.4–8.4.5, the owner's) Mood is right / Mood is wrong (a song's options, one song or many selected): every song
 *  picked, with all the moods it has now (every mood shown, ticked or not, to change any of them), a Play button and a
 *  seek bar, Keep it for good?, and a ✓ Right tick on each song (on at first for Mood is right, off for Mood is wrong).
 *  Save: a song whose moods you changed gets them and is kept as an example of a change (never as "right", so the app
 *  doesn't think it got it right); one left as it was and ticked Right is kept as an example that the app got it right;
 *  one neither changed nor ticked is left alone. The same on the phone and the PC. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodVerdictSheet(ui: Ui, tracks: List<Track>, right: Boolean) {
    val close = { ui.moodVerdict = null }
    val songs = remember(tracks) { tracks.mapNotNull { YourCopies.moodSong(it) }.distinctBy { it.id } }   // (8.4.27) downloads and streamed library songs too
    val had = remember(songs) { songs.associate { it.id to runCatching { Moods.all(it) }.getOrDefault(emptyList()) } }
    val ticked = remember(songs) { mutableStateMapOf<String, Boolean>() }      // ✓ Right, by song (default: right)
    val should = remember(songs) { mutableStateMapOf<String, List<String>>() } // the moods changed to, by song
    fun changedOf(t: Track) = should[t.id]?.let { it.isNotEmpty() && it.toSet() != had[t.id].orEmpty().toSet() } == true
    // (8.4.11, the owner's) songs saved one at a time: done, out of the Save at the top (Back leaves the rest unsaved)
    val saved = remember(songs) { mutableStateMapOf<String, Boolean>() }
    fun saveOne(t: Track) {
        when {
            changedOf(t) -> { MoodExamples.markWrong(listOf(t to should[t.id].orEmpty())); Music.toast("“${t.title}”: its new moods are saved") }
            ticked[t.id] ?: right -> MoodExamples.markRight(listOf(t))
            else -> { Music.toast("Tick ✓ Right, or change its moods, then Save"); return }
        }
        saved[t.id] = true
    }
    val n = songs.size
    FullScreen((if (right) "Mood is right" else "Mood is wrong") + if (n == 1) "" else " · $n songs", close) {
        if (songs.isEmpty()) { Empty("No songs of yours here", "Only songs that are files (yours or downloaded) have moods."); return@FullScreen }
        val left = songs.filter { saved[it.id] != true }
        val changed = left.filter { changedOf(it) }
        val rights = left.filter { !changedOf(it) && (ticked[it.id] ?: right) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Change any song's moods (tick the right ones, untick the wrong ones) and Play one to be sure. ✓ Right: the app " +
                "got that song right, as it is. A song whose moods you change counts as changed, never as right, so the app " +
                "learns from your change. Each is kept as an example (and leaves Check these).", style = T.sub)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = listOfNotNull(rights.size.takeIf { it > 0 }?.let { "%,d right".format(it) },
                    changed.size.takeIf { it > 0 }?.let { "%,d changed".format(it) }).joinToString(", ")
                Pill(if (label.isEmpty()) "Save" else "Save: $label") {
                    if (rights.isEmpty() && changed.isEmpty()) { Music.toast(if (left.isEmpty()) "Every song here is saved" else "Nothing to save: tick ✓ Right, or change a song's moods"); return@Pill }
                    if (rights.isNotEmpty()) MoodExamples.markRight(rights)
                    if (changed.isNotEmpty()) {
                        MoodExamples.markWrong(changed.map { it to should[it.id].orEmpty() })
                        Music.toast(if (changed.size == 1) "Its new moods are saved, and kept as an example" else "%,d songs' new moods saved, and kept as examples".format(changed.size))
                    }
                    close()
                }
                Pill("Cancel", quiet = true) { close() }
                if (saved.isNotEmpty()) Text("%,d saved".format(saved.size), style = T.sub.copy(color = C.accent))
            }
        }
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding()) {
            items(songs, key = { it.id }) { t ->
                val now = should[t.id] ?: had[t.id].orEmpty()
                val isChanged = changedOf(t)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("${t.title} · ${t.artist.split(",")[0].trim()}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (t.album.isNotBlank()) Text(t.album, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)   // (9.0.4) two songs of one name told apart
                    Text("Its moods: " + had[t.id].orEmpty().joinToString(", ").ifEmpty { "none yet" } +
                        (MoodExamples.of(t)?.let { if (it.right) " · marked right before" else " · changed before" } ?: ""), style = T.sub)
                    // Every mood, wrapped (none hidden off the edge)
                    FlowRow(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (m in Moods.ALL) Chip(m, m in now) { saved.remove(t.id); should[t.id] = if (m in now) now - m else now + m }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val playing = playsNow(t)
                        Pill(if (playing && !pausedNow()) "❚❚ Pause" else "▶ Play", quiet = !playing) {
                            if (playing) Music.togglePause() else Music.playFrom(songs, songs.indexOfFirst { it.id == t.id }, radio = false)
                        }
                        LyricsButton(t) { Music.playFrom(songs, songs.indexOfFirst { it.id == t.id }, radio = false) }
                        if (saved[t.id] == true) {
                            // saved on its own: done (the Save at the top leaves it out)
                            MoodMark(t, 16.dp)
                            Text("Saved", style = T.sub.copy(color = C.accent))
                        } else if (isChanged) {
                            Text("Changed: kept as a change", style = T.sub.copy(color = C.accent))
                            Pill("Undo", quiet = true) { should.remove(t.id) }
                            Pill("Save") { saveOne(t) }
                        } else {
                            val on = ticked[t.id] ?: right
                            Chip(if (on) "✓ Right" else "Right?", on) { ticked[t.id] = !on }
                            if (on) Pill("Save") { saveOne(t) }
                        }
                    }
                    PreviewSeek(t)
                }
            }
        }
    }
}

/** (8.4.4, the owner's) "How the moods get better", red, with its ⓘ (the Moods tab): the text, how many mood examples
 *  the base app has and how many are yours, and the two lists: Base app mood examples, Your mood examples, each with
 *  how much of it the app had right already ([ExampleScore]). */
@Composable
internal fun MoodsGetBetterRow(text: String) {
    var asked by remember { mutableStateOf(false) }
    val name = "How the moods get better"
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = T.body.copy(fontSize = 16.sp, color = C.red), modifier = Modifier.weight(1f, fill = false))
        InfoDot(true, name) { asked = true }
    }
    if (!asked) return
    val v = MoodExamples.version
    val base = remember(v) { runCatching { MoodExamples.base() }.getOrDefault(emptyList()) }
    val yours = remember(v) { runCatching { MoodExamples.yours() }.getOrDefault(emptyList()) }
    var tab by remember { mutableStateOf("base") }
    var creator by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { asked = false }, containerColor = C.light,
        title = { Text(name, style = T.head) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) { Text(text, style = T.body) }
                Pill("Latest test results") { results = true }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Base app mood examples · %,d".format(base.size), tab == "base") { tab = "base" }
                    Chip("Your mood examples · %,d".format(yours.size), tab == "yours") { tab = "yours" }
                }
                val list = if (tab == "base") base else yours
                if (list.isEmpty()) Text(if (tab == "base") "None yet." else "None yet: select songs › Mood is right, or Mood is wrong…", style = T.sub)
                else ExampleScore(list, Modifier.weight(1f, fill = false))
            }
        },
        dismissButton = { TextButton({ creator = true }) { Text("For the creator…", color = C.muted) } },
        confirmButton = { TextButton({ asked = false }) { Text("Close", color = C.accent) } })
    if (creator) CreatorMoveDialog(yours.size) { creator = false }
    if (results) TestResultsDialog(MoodTestRules.latest) { results = false }
}

/** (9.2.14, the owner's) Latest test results: how the scan was tested (on the examples only, their moods kept from it), how
 *  right it is on every mood and where it was before it learnt from them, and every song of the test with what it said. */
@Composable
private fun TestResultsDialog(t: MoodTestRules.Results, close: () -> Unit) {
    var show by remember { mutableStateOf("all") }
    val shown = remember(show) { when (show) { "right" -> t.songs.filter { it.allRight }; "none" -> t.songs.filter { it.noneRight }
        "some" -> t.songs.filter { !it.allRight && !it.noneRight }; else -> t.songs } }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Latest test results", style = T.head) },
        text = {
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(("${MoodTestRules.DAY}. The mood scan was tested only on mood examples: %,d songs from the Base app mood examples, whose right moods " +
                        "are known because they were set by hand. No other songs were used.").format(t.songs.size), style = T.body)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("How the test worked", style = T.title)
                        for (l in HOW_TESTED) Text(l, style = T.sub)
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("How right it was on each mood", style = T.title)
                        Text("The line on each bar is where the scan was on the same songs before it learnt from the examples.", style = T.sub)
                        TestBar("All ten moods", MoodTestRules.whole(t.scoreBefore), MoodTestRules.whole(t.score), "The average of the ten below.")
                    }
                }
                items(t.moods, key = { it.mood }) { TestBar(it.mood, MoodTestRules.whole(it.before.score), MoodTestRules.whole(it.now.score), MoodTestRules.line(it)) }
                item {
                    Text("A mood's percentage counts both ways of being wrong: the songs it missed, and the songs it gave the mood to that don't have it. " +
                        "With the third of the songs the scan was least sure of set right by hand (Check these puts those first), all ten come to ${MoodTestRules.ASKED}%.", style = T.sub)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Which songs it got right", style = T.title)
                        TestBar("Every mood right", MoodExampleRules.percentOf(t.exactBefore, t.songs.size), MoodExampleRules.percentOf(t.exact, t.songs.size),
                            "%,d of the %,d songs. %,d more had some of their moods right, and %,d had none.".format(t.exact, t.songs.size, t.some, t.none))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("All", show == "all") { show = "all" }
                            Chip("All right · %,d".format(t.exact), show == "right") { show = "right" }
                            Chip("Some right · %,d".format(t.some), show == "some") { show = "some" }
                            Chip("None right · %,d".format(t.none), show == "none") { show = "none" }
                        }
                    }
                }
                items(shown) { ExampleRow(it.allRight, it.title, it.artist, it.album, MoodTestRules.line(it)) }
            }
        },
        confirmButton = { TextButton(close) { Text("Close", color = C.accent) } })
}

private val HOW_TESTED = listOf(
    "1. The right moods were taken away. The songs were put in ${MoodTestRules.GROUPS} groups, and each group was judged by a copy of the scan that had learnt " +
        "only from the other groups. It was never told the moods of the songs it was tested on, so each one was like a new song to it.",
    "2. It judged each song the way it judges yours: by the sound of the whole song, what its words are about, its genre and its artist's tags.",
    "3. What it said was compared with the right moods. That shows how good it is at songs it has no example for, and whether the examples make it better.",
    "The scan in the app has since learnt from all of these songs. It's tested again when there are many more examples, and the new results come with an update.")

/** One line of the test: a name, its score now and before, the bar with a line where it was before, and the counts. */
@Composable
private fun TestBar(name: String, before: Int, now: Int, counts: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = T.title, modifier = Modifier.weight(1f))
            Text(MoodTestRules.was(before, now), style = T.sub)
            Text("$now%", style = T.title)
        }
        val fg = C.fg; val track = C.muted.copy(alpha = 0.35f)
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val h = 8.dp.toPx(); val top = (size.height - h) / 2; val round = CornerRadius(4.dp.toPx())
            drawRoundRect(track, Offset(0f, top), Size(size.width, h), round)
            drawRoundRect(MOOD_RIGHT_GREEN, Offset(0f, top), Size(size.width * now / 100f, h), round)
            val w = 2.dp.toPx()
            drawRect(fg, Offset(size.width * before / 100f - w / 2, 0f), Size(w, size.height))
        }
        Text(counts, style = T.sub)
    }
}

/** A song with the mood face (the green tick: it was right), and what was said of it. */
@Composable
private fun ExampleRow(right: Boolean, title: String, artist: String, album: String, says: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MoodFace(right, 16.dp, Modifier.padding(top = 2.dp))
        Column(Modifier.weight(1f)) {
            Text(title + (if (artist.isNotBlank()) " by $artist" else "") + (if (album.isNotBlank()) " · on “$album”" else ""), style = T.body)
            Text(says, style = T.sub)
        }
    }
}

/** (9.2.13, the owner's) How many of these examples the app had right by itself before they were marked, as a ratio and a
 *  bar, and the songs: all of them, the ones right already (the face with the green tick) or the ones that were changed,
 *  each with what the app had said. */
@Composable
private fun ExampleScore(list: List<MoodExampleRules.Example>, modifier: Modifier) {
    val s = remember(list) { MoodExampleRules.score(list) }
    var show by remember { mutableStateOf("all") }
    val shown = remember(list, show) { when (show) { "right" -> list.filter { it.right }; "changed" -> list.filter { !it.right }; else -> list } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("The app already had %,d of %,d right: %d%%".format(s.right, s.all, s.percent), style = T.title)
        Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.muted.copy(alpha = 0.35f))) {
            if (s.right > 0) Box(Modifier.weight(s.right.toFloat()).fillMaxHeight().background(MOOD_RIGHT_GREEN))
            if (s.changed > 0) Box(Modifier.weight(s.changed.toFloat()))
        }
        Text("%,d had something wrong and were changed".format(s.changed) + (if (s.partly > 0) ", %,d of them with some moods right".format(s.partly) else "") +
            (if (s.given > 0) ". Of every mood it gave, %d%% were right.".format(s.moodPercent) else "."), style = T.sub)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("All", show == "all") { show = "all" }
            Chip("Right already · %,d".format(s.right), show == "right") { show = "right" }
            Chip("Changed · %,d".format(s.changed), show == "changed") { show = "changed" }
        }
        if (shown.isEmpty()) Text("None.", style = T.sub)
        else key(show) { LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 300.dp)) {
            items(shown, key = { it.key.toString() + it.at }) { e ->
                ExampleRow(e.right, e.title, e.artist, e.album, MoodExampleRules.verdictLine(e) +
                    (if (e.words.isNotBlank()) ". Words: " + e.words.trim().take(MoodExampleRules.WORDS_MAX) else ""))
            }
        } }
    }
}

/** (8.4.4, the owner's) For the creator: with the creator's password, Your mood examples are moved to Base app mood
 *  examples (after the creator put them in an update), so yours goes back to 0. */
@Composable
private fun CreatorMoveDialog(count: Int, close: () -> Unit) {
    var pass by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("For the creator", style = T.head) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Move your %,d mood example%s to the base app's (once they're in an update). Your mood examples goes back to 0."
                    .format(count, if (count != 1) "s" else ""), style = T.body)
                Text("The password also marks this account as the creator's (once, kept with Sync and backups): the base app's " +
                    "examples, the ones the creator gave, show the mood face on their songs too.", style = T.sub)
                Field(pass, "Password", password = true) { pass = it; wrong = false }
                if (wrong) Text("That's not the password.", style = T.sub.copy(color = C.red))
            }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } },
        confirmButton = { TextButton({
            val moved = MoodExamples.moveToBase(pass)
            if (moved == null) wrong = true
            else { Music.toast(if (moved == 0) "Nothing to move: Your mood examples is 0. This account is marked as the creator's" else "%,d moved to Base app mood examples".format(moved)); close() }
        }) { Text("Move to base", color = C.accent) } })
}
