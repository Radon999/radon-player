package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.omarchy.music.FavShownRules
import org.omarchy.music.LyricsScan
import org.omarchy.music.MoodCheck
import org.omarchy.music.MoodCheckRules
import org.omarchy.music.MoodExampleRules
import org.omarchy.music.MoodExampleSend
import org.omarchy.music.MoodExampleWarn
import org.omarchy.music.MoodExampleWarnRules
import org.omarchy.music.MoodExamples
import org.omarchy.music.MoodGuideRules
import org.omarchy.music.MoodMatch
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.RemoteHost
import org.omarchy.music.Sync
import org.omarchy.music.Track
import org.omarchy.music.WordsReviewRules
import org.omarchy.music.platformName

// The Moods tab: the moods and their songs, how far the scans are, Check these, and the mood examples waiting.

/** Each mood's colour, for its tile and row. */
internal fun moodColor(mood: String): Color = Color(when (mood) {
    "Happy" -> 0xFFF6C343; "Energetic" -> 0xFFFF7A30; "Groovy" -> 0xFF26A69A
    "Calm" -> 0xFF66BB6A; "Dreamy" -> 0xFF9575CD; "Focus" -> 0xFF42A5F5
    "Romantic" -> 0xFFF06292; "Friendship" -> 0xFFFFA726; "Sad" -> 0xFF5C7AA8; "Bittersweet" -> 0xFFE8A0A8
    else -> 0xFF8A8A8A
})

/** A mood's square: its colour, fading, with the mood icon. */
@Composable
internal fun MoodSwatch(mood: String, modifier: Modifier, iconSize: androidx.compose.ui.unit.Dp) {
    val c = moodColor(mood)
    Box(modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c, c.copy(alpha = 0.45f)))), contentAlignment = Alignment.Center) {
        Icon(Ico.MOOD, Color.White.copy(alpha = 0.9f), iconSize)
    }
}

/** About how long something takes, short: "about 25 min", "about 2 h 10 min", "under a minute". */
private fun moodsTime(secs: Long): String = when {
    secs < 60 -> "under a minute"
    secs < 3600 -> "about ${(secs + 30) / 60} min"
    else -> "about ${secs / 3600} h ${(secs % 3600 + 30) / 60 % 60} min".replace(" 0 min", "")
}

/** "about 1 h 20 min left": a scan's time left, roughly. */
private fun moodsLeft(secs: Long): String = when {
    secs < 60 -> "less than a minute left"
    secs < 3600 -> "about ${(secs + 30) / 60} min left"
    else -> "about ${secs / 3600} h ${(secs % 3600 + 30) / 60 % 60} min left".replace(" 0 min", "")
}

/** What the Moods tab shows, worked out from all your songs: kept from one opening of the tab to the next. */
private class MoodsView(val all: List<Pair<String, List<Track>>>, val counts: Moods.Counts,
                        val check: List<Pair<Track, Moods.Judged>>)
private var moodsView: Pair<String, MoodsView>? = null
private class MoodNums(val left: Pair<Int, Long>, val scanned: Int, val toWrite: Int, val toFill: Int, val differ: Int = 0)
private var moodNums = MoodNums(0 to 0L, 0, 0, 0)

/** The Moods tab's one scan (Scan moods: each song heard whole and its words read, then its moods written into its
 *  file), Stop, how far it's got and about how long is left. */
@Composable
private fun MoodsReading(ui: Ui, reading: Pair<Int, Int>?, counts: Moods.Counts) {
    val moods = Moods
    val v = moods.version
    val looking = moods.looking
    // How much is left to scan and to write: counted beside the screen too (each goes through all your songs)
    val idle = reading == null
    val nums by androidx.compose.runtime.produceState(moodNums, v, idle, moods.writing) {
        val made = kotlinx.coroutines.withContext(Dispatchers.Default) {
            MoodNums(if (idle) moods.scanLeft() else 0 to 0L, moods.scannedCount(), if (idle) moods.toWrite() else 0, if (idle) moods.toFill() else 0,
                if (idle) runCatching { moods.differing().size }.getOrDefault(0) else 0)
        }
        moodNums = made
        value = made
    }
    val left = nums.left
    val scanned = nums.scanned
    val toWrite = nums.toWrite
    val toFill = nums.toFill   // what the Write moods into the files button fills in: scanned songs whose files have no moods at all
    Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (reading != null) {
            Chip("Stop", false) { moods.stop() }
            Text("Scanning moods… " + "%,d of %,d".format(reading.first, reading.second) + " · " +
                (moods.readingLeft?.let { moodsLeft(it) } ?: "working out the time left…"), style = T.sub.copy(color = C.accent))
        } else if (looking == null && !moods.wordsBusy && moods.removing == null) {
            // With about how long it will take (from how fast the last scan went on this device)
            if (left.first > 0) Chip("Scan moods (%,d song%s, %s)".format(left.first, if (left.first != 1) "s" else "", moodsTime(left.second)) +
                (if (moods.aiOn()) " · AI" else ""), false) { moods.scan() }
            else if (counts.total > 0) Chip("Scan moods (moods into the files)", false) { moods.scan() }
            // Write moods into the files: always there. It writes the moods the app has worked out into the files
            // that have none, and never touches a file that has moods (those change only when you clear them with
            // the buttons for that and scan again). With nothing to write, it says why.
            if (!moods.writing) Chip("Write moods into the files" + (if (toFill > 0) " (%,d song%s)".format(toFill, if (toFill != 1) "s" else "") else ""), false) {
                moods.writeFiles() }
            // The files that hold other moods than the app worked out since: counted, and yours to overwrite (asked first:
            // the moods in those files now are replaced)
            if (nums.differ > 0 && !moods.writing) Chip("Overwrite the moods that differ (%,d song%s)…".format(nums.differ, if (nums.differ != 1) "s" else ""), false) {
                ui.confirm = ("%,d song%s: the file%s other moods than the app has worked out since. Replace them with the app's? " +
                    "The moods in %s now are written over. Files with no moods, and files whose moods match, aren't touched.").format(
                    nums.differ, if (nums.differ != 1) "s" else "", if (nums.differ != 1) "s hold" else " holds", if (nums.differ != 1) "those files" else "that file") to {
                    moods.writeFiles(differingOnly = true) } }
        }
    }
    // (8.4, the owner's) Safe rescans: the last scan, overwrite or reset can be undone for a week
    if (reading == null && !moods.writing) moods.undoable()?.let { (what, at) ->
        Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) {
            Chip("↶ Undo: $what (${Sync.ago(at)})", false) {
                ui.confirm = ("Put every song's moods back as they were before \"$what\"? The files it changed get their old moods " +
                    "back (not the song playing).") to {
                    moods.undoChange { n -> Music.toast(if (n < 0) "Couldn't undo it" else "Moods put back" +
                        (if (n > 0) " (%,d file%s)".format(n, if (n != 1) "s" else "") else "")) } }
            }
        }
    }
    // (8.4.13, the owner's) Back up moods / Restore backup: every song's moods and words' readings kept aside, and put back
    Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        moods.version
        val last = moods.lastBackup()
        if (moods.backupNow.isNotEmpty()) Text(moods.backupNow, style = T.sub.copy(color = C.accent))
        else {
            Chip("Back up moods", false) {
                if (last == null) moods.backUpMoods()
                else ui.confirm = ("Back up every song's moods and words' readings as they are now? This replaces the last backup " +
                    "(%,d songs, %s).").format(last.first, Sync.ago(last.second)) to { moods.backUpMoods() } }
            if (last != null && reading == null && !moods.writing) Chip("Restore backup (%s)…".format(Sync.ago(last.second)), false) {
                ui.confirm = ("Put back the moods and words' readings of the backup from %s (%,d songs), into the songs' files and the app? " +
                    "An AI reading is never replaced by an older one, and Undo puts things back as they are now.").format(
                    Sync.ago(last.second), last.first) to { moods.restoreMoodsBackup() } }
        }
    }
    Column(Modifier.padding(horizontal = 14.dp)) {
        if (moods.writing && !moods.writingWords) Text("Writing moods into the files… %,d of %,d".format(moods.writeProgress.first, moods.writeProgress.second), style = T.sub.copy(color = C.accent))
        if (looking != null) Text("Looking at your files for moods already in them… %,d of %,d".format(looking.first, looking.second), style = T.sub)
        if (reading != null) {
            if (moods.readingNow.isNotEmpty()) Text(moods.readingNow, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else if (counts.total > 0 && looking == null) {
            Text("Scanned %,d of %,d songs (sound heard whole and words read) · %,d have their moods in their files".format(
                scanned, counts.total, counts.inFiles), style = T.sub)
            Text("Scan moods hears each song whole and reads its words" + (if (moods.aiOn()) " with the AI" else "") + ", and only " +
                "once both are done writes its moods into its file. A song is scanned once; Settings › Reset mood and lyrics " +
                "scans starts over. Stop any time: it carries on from there.", style = T.sub)
            // What there is to write, said as it is: files with no moods (the Write moods into the files button fills
            // those in), and files that hold other moods than the app worked out (those are kept, never written over
            // by the button). Before, both were one number under words that named a button which wasn't always there.
            val differ = nums.differ
            if (toFill > 0) Text("%,d scanned song%s %s no moods in %s file%s yet: Write moods into the files (above) fills %s in".format(
                toFill, if (toFill != 1) "s" else "", if (toFill != 1) "have" else "has", if (toFill != 1) "their" else "its",
                if (toFill != 1) "s" else "", if (toFill != 1) "them" else "it"), style = T.sub.copy(color = C.accent))
            if (differ > 0) Text("%,d scanned song%s: the file%s other moods than the app worked out. %s".format(
                differ, if (differ != 1) "s" else "", if (differ != 1) "s hold" else " holds",
                "They are left as they are unless you tap Overwrite the moods that differ"), style = T.sub)
            if (toWrite == 0 && left.first == 0 && scanned >= counts.total) Text("Every song is scanned", style = T.sub.copy(color = C.accent))
        }
    }
    MoodsWords(ui, counts)
}

/** The Moods tab's words: Find lyrics (the lyrics scanner), and
 *  how many songs have had their words read and have lyrics. */
@Composable
private fun MoodsWords(ui: Ui, counts: Moods.Counts) {
    val moods = Moods
    val lyrics = LyricsScan
    val words = moods.wordsReading
    val found = lyrics.progress
    LaunchedEffect(lyrics.version) { lyrics.recount() }
    Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        // (8.4.31) reading words (Read the words again, or Read moods from lyrics): how far, with Stop
        if (words != null) {
            Chip("Stop reading words", false) { moods.stopWords() }
            Text("Reading words… " + if (words.second > 0) "%,d of %,d".format(words.first, words.second) else "", style = T.sub)
        }
        // (8.4.31, the owner's) the songs the AI read again whose moods came out different: you choose
        LaunchedEffect(Unit) { kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { moods.reviewList() } } }
        if (moods.reviewCount > 0) ReviewChangedMoods(moods.reviewCount)
        if (found != null) {
            Chip("Stop", false) { lyrics.stop() }
            Text("Finding lyrics… " + if (found.second > 0) "%,d of %,d".format(found.first, found.second) else "", style = T.sub)
        } else Chip("Find lyrics (into the files)…", false) { ui.tool = "lyrics" }
    }
    // (9.1.3, the owner's: 3,082 on the PC and 874 on the phone) what the words say, read on the other device and brought by a
    // sync, was only ever kept in the app
    if (moods.writingWords) Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Chip("Stop", false) { moods.stopWriting() }
        Text("Writing the words read into the files… %,d of %,d".format(moods.writeProgress.first, moods.writeProgress.second) +
            (moods.writeLeft?.let { " · " + moodsLeft(it) } ?: ""), style = T.sub.copy(color = C.accent))
    } else if (counts.wordsToWrite > 0 && !moods.writing && words == null && moods.reading == null) Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) {
        Chip("Write the words read into the files (%,d song%s)".format(counts.wordsToWrite, if (counts.wordsToWrite != 1) "s" else ""), false) {
            ui.confirm = ("Write what the words of %,d song%s say (their mood and themes, not the lyrics) into %s? They are read already: this only " +
                "keeps it in the file%s as well as in the app. No mood changes and nothing is read again. It can take a while: keep the app open. " +
                "You can stop any time, and it carries on from there.").format(counts.wordsToWrite, if (counts.wordsToWrite != 1) "s" else "",
                if (counts.wordsToWrite != 1) "their files" else "its file", if (counts.wordsToWrite != 1) "s" else "") to { moods.writeWordsRead() } }
    }
    Column(Modifier.padding(horizontal = 14.dp)) {
        if (words != null && moods.wordsNow.isNotEmpty()) Text(moods.wordsNow, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (found != null && lyrics.nowSong.isNotEmpty()) Text(lyrics.nowSong, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // (8.4.4) the sound's part of Scan moods shown too, beside the words'
        if (counts.total > 0) Text("Sound heard for %,d of %,d songs (each one whole)".format(counts.full, counts.total), style = T.sub)
        if (counts.total > 0) Text(("Words read for %,d of %,d songs (%,d in their files)" +
            (if (counts.noWords > 0) " · %,d with no lyrics found" else "")).format(counts.words, counts.total, counts.wordsInFiles, counts.noWords) +
            (if (moods.aiOn()) " · AI reading on" else ""), style = T.sub)
        lyrics.counts?.let { c ->
            Text("Lyrics in files: %,d · kept in the app: %,d · still to find: %,d".format(c.inFiles, c.inApp, c.toFind), style = T.sub)
        }
        // (8.4.29, the owner's) the songs left out of those counts, each with why
        if (counts.total > 0 && (counts.full < counts.total || counts.words < counts.total)) WhyNotAll()
    }
}

/** (8.4.31, the owner's) Review changed moods: the songs whose words the AI read again and whose moods came out
 *  different, each with its moods before and after; the ones ticked take the new moods (written into their files, no
 *  scan), the rest keep theirs. */
@Composable
private fun ReviewChangedMoods(count: Int) {
    var list by remember { mutableStateOf<List<WordsReviewRules.Change>?>(null) }
    var use by remember { mutableStateOf(setOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    Chip("Review changed moods (%,d)…".format(count), false) {
        if (!busy) { busy = true
            Music.bg({ Moods.reviewList() }) { r, _ -> busy = false; list = r.orEmpty(); use = r.orEmpty().map { it.path }.toSet() }
        }
    }
    val l = list
    if (!l.isNullOrEmpty()) {
        fun apply(paths: Set<String>) {
            list = null
            Music.bg({ Moods.applyReview(paths) }) { n, _ ->
                Music.toast(if ((n ?: 0) > 0) "New moods for %,d song%s, written into the files the app may change (Undo last change puts them back)".format(n, if (n != 1) "s" else "")
                    else "Every song keeps its moods")
            }
        }
        AlertDialog(onDismissRequest = { list = null }, containerColor = C.light,
            title = { Text("Changed moods", style = T.head) },
            text = {
                Column {
                    Text("The AI read these songs' words again, with your mood examples as they are now, and their moods came out different. " +
                        "Ticked ones take the new moods; the rest keep theirs.", style = T.sub)
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("Tick all", quiet = true) { use = l.map { it.path }.toSet() }
                        Pill("Untick all", quiet = true) { use = emptySet() }
                    }
                    LazyColumn(Modifier.heightIn(max = 400.dp).padding(top = 6.dp)) {
                        items(l.size) { i ->
                            val c = l[i]
                            Row(Modifier.fillMaxWidth().clickable { use = if (c.path in use) use - c.path else use + c.path }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(c.path in use, { on -> use = if (on) use + c.path else use - c.path })
                                Column(Modifier.weight(1f)) {
                                    Text("${c.title} · ${c.artist.split(",")[0].trim()}", style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(WordsReviewRules.line(c), style = T.sub)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ apply(use) }) { Text("Use the new moods for %,d".format(use.size), color = C.accent) } },
            dismissButton = { Row {
                TextButton({ list = null }) { Text("Later", color = C.muted) }
                TextButton({ apply(emptySet()) }) { Text("Keep all old", color = C.muted) }
            } })
    }
}

/** (8.4.29, the owner's) Why not all songs?: every song whose sound isn't heard whole or whose words aren't read, and why. */
@Composable
private fun WhyNotAll() {
    var list by remember { mutableStateOf<List<Triple<Track, String, String>>?>(null) }
    var busy by remember { mutableStateOf(false) }
    Pill(if (busy) "Looking…" else "Why not all songs?…", quiet = true) {
        if (!busy) { busy = true
            Music.bg({ Moods.notDone() }) { r, _ -> busy = false; list = r.orEmpty()
                if (r.isNullOrEmpty()) Music.toast("Every song is heard and read") }
        }
    }
    val l = list
    if (!l.isNullOrEmpty()) {
        fun line(x: Triple<Track, String, String>) = "${x.first.title} · ${x.first.artist.split(",")[0].trim()}"
        val sound = l.count { it.second == "Sound" }; val words = l.count { it.second == "Words" }
        AlertDialog(onDismissRequest = { list = null }, containerColor = C.light,
            title = { Text("Why not all songs?", style = T.head) },
            text = {
                Column {
                    Text("Sound not heard whole: %,d · words not read: %,d. Each song, and why:".format(sound, words), style = T.sub)
                    LazyColumn(Modifier.heightIn(max = 420.dp).padding(top = 6.dp)) {
                        items(l.size) { i ->
                            val x = l[i]
                            Column(Modifier.padding(vertical = 5.dp)) {
                                Text(line(x), style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text((if (x.second == "Sound") "Sound: " else "Words: ") + x.third, style = T.sub)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton({ list = null }) { Text("Close", color = C.accent) } },
            dismissButton = { TextButton({
                copyText("Why not all songs", l.joinToString("\n") { x -> line(x) + " — " + x.second + ": " + x.third })
                Music.toast("Copied")
            }) { Text("Copy", color = C.muted) } })
    }
}

/** Moods: your songs by mood (Chill, Happy, Sad…), found from their sound, genres and tags (see Moods). A tap opens a
 *  mood's songs; Scan moods reads the songs not read yet, showing how far they've got, with Stop. */
@Composable
fun MoodsTab(ui: Ui) {
    val reading = Moods.reading
    val v = Moods.version
    // Every mood's songs, the counts and the songs to check are worked out from all your songs: a moment's work with
    // a few thousand of them. It used to be done on the screen's own thread as the tab opened, which held the whole
    // app still for that moment. Now it's done beside it (the tab says so the first time), and kept: the tab opens
    // at once after that, and is worked out again only when your music or its moods change.
    val key = listOf(Music.musicVersion, Music.savedVersion, v, reading == null, Moods.looking == null,
        Moods.wordsReading == null, Moods.checked).joinToString("|")
    val view by androidx.compose.runtime.produceState(moodsView?.second, key) {
        val kept = moodsView
        if (kept != null && kept.first == key) { value = kept.second; return@produceState }
        val made = kotlinx.coroutines.withContext(Dispatchers.Default) {
            MoodsView(
                runCatching { Moods.ALL.map { it to Moods.songs(it) }.filter { it.second.isNotEmpty() } }.getOrDefault(emptyList()),
                runCatching { Moods.counts() }.getOrDefault(Moods.Counts(0, 0, 0)),
                // Songs whose moods may well be wrong (after the moods above, so they're worked out already: cheap)
                runCatching { Moods.checkThese() }.getOrDefault(emptyList()))
        }
        moodsView = key to made
        value = made
    }
    val shownView = view
    if (shownView == null) { Empty("Looking through your moods…"); LaunchedEffect(Music.musicVersion) { Moods.lookFiles() }; return }
    val all = shownView.all
    val counts = shownView.counts
    val check = shownView.check
    // Opening the tab: a quick look at the files for moods already in them (no scan needed for those)
    LaunchedEffect(Music.musicVersion) { Moods.lookFiles() }
    if (all.isEmpty()) {
        Column {
            RescanNotice()
            MoodsReading(ui, reading, counts)
            Empty("No moods yet", "Each of your songs gets up to four of nine moods (Happy, Bittersweet, Energetic, Calm, " +
                "Groovy, Dreamy, Focus, Romantic, Friendship, Sad; the strongest first), always one of Calm, Groovy and Energetic, mostly from how it sounds and what its words mean, with " +
                "a little help from Last.fm's tags. Scan moods hears each song whole and reads its words, then writes its moods " +
                "into its file. The moods you tick in the Tagger are used as they are. No scan starts by itself: each runs only when you tap it.")
            Box(Modifier.padding(horizontal = 14.dp)) { InfoRow("What puts a song in each mood", MoodGuideRules.moods()) }
            Box(Modifier.padding(horizontal = 14.dp)) { MoodsGetBetterInfo() }
        }
        return
    }
    val sortTab = "moods"
    val moods = sortedGroups(sortTab, all) { it }.filter { fits(ui, it.first) }.let { l -> ranked(ui, l) { it.first } }
    val picking = ui.pickingIn("mood")
    val picked = ui.albumsPicked
    fun open(mood: String, songs: List<Track>) {
        if (picking) { if (mood in picked) picked.remove(mood) else picked[mood] = songs; return }
        ui.pages += Ui.Page.Songs(mood, songs, "mood", mood)
    }
    fun menu(mood: String, songs: List<Track>) {
        if (picking) { picked[mood] = songs; ui.optionsFor(picked.values.flatten()); return }
        ui.choices = mood to listOf("Options…" to { ui.optionsFor(songs) }, "Select" to { ui.startPick("mood", mood, songs) })
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            RescanNotice()   // (8.4.3, the owner's) a full rescan recommended, in red, until one is done
            MoodsReading(ui, reading, counts)
            if (picking) PickBar(ui, "moods")
            else Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) { Chip("Select", false) { ui.startPick("mood") }; SortMenu(sortTab, GROUPS_SORTS); FavMenu(sortTab, noun = "moods") }
            // Where to put a wrong mood right
            if (!picking) Box(Modifier.padding(horizontal = 14.dp)) { InfoRow("What puts a song in each mood", MoodGuideRules.moods()) }
            if (!picking) Box(Modifier.padding(horizontal = 14.dp)) { MoodsGetBetterInfo() }
            if (!picking) Text("Each song is in up to four moods that fit it (an upbeat workout song can be in Energetic and Focus), " +
                "the strongest first; some never go together (Happy and Sad, Calm and Energetic). A mood looks wrong? Tick the right ones in the Tagger " +
                "(Tagger › Tags › Mood): long-press a song (right-click on the PC) › Tagger… Why these moods? there shows where each came from. Songs that sound like it, and the " +
                "artist's other songs, learn a little from your fix.", style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            if (!picking) Text("Note: the moods won't always be spot on. From lots of testing, Scan moods, hearing the whole song and " +
                "reading its lyrics together, gives the best results, but mood is partly a matter of taste: some songs " +
                "will land in the wrong mood. Fix one with Not this mood (a song's options) or the Tagger, or go through " +
                "a few at a time with the Mood quiz.", style = T.sub,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            if (!picking) MoodExamplesRow()
            if (!picking) MoodExampleWarnRow(ui)
            if (!picking) MoodPairCheck()
            if (!picking) MoodsCheck(ui, check)
            if (!picking) MoodQuizButton(ui, check, remember(all) { all.flatMap { it.second }.distinctBy { it.id } })
            Section("${moods.size} MOOD${if (moods.size != 1) "S" else ""}")
        }
        shownNote(sortTab, "moods", moods)
        laidOutItems(moods, ui, key = { "mood-" + moods[it].first }, names = { moods[it].first }, row = { i ->
            val (mood, songs) = moods[i]
            val lit = picking && mood in picked
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp).clip(R.card)
                .background(if (lit) C.accent.copy(alpha = 0.22f) else C.cardAt(0.6f))
                .pressable(onClick = { open(mood, songs) }, onLongClick = { menu(mood, songs) }).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                MoodSwatch(mood, Modifier.size(42.dp).clip(R.card), 22.dp)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(mood, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // (8.4.3, the owner's) what the mood is, in a few words
                    MoodGuideRules.SHORT[mood]?.let { Text(it, style = T.sub, maxLines = 5, overflow = TextOverflow.Ellipsis) }   // (8.4.4: all of it, Bittersweet's is longer)
                }
                // Six of the mood's songs (different artists first), laid along the row toward the count
                val six = remember(songs) { moodSix(songs) }
                Column(Modifier.weight(2.2f).padding(end = 12.dp)) {
                    for (line in six.chunked(3)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (t in line) Text(t.title, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                // (8.4.27, the owner's) every song of the mood a mood example: its face beside the count
                MoodSetMark(songs, 18.dp, Modifier.padding(end = 8.dp))
                Text("%,d".format(songs.size) + ShownPlays.allText(songs).let { if (it.isEmpty()) "" else "\n$it" }, style = T.sub,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }) { i, mod, compact ->
            val (mood, songs) = moods[i]
            Tile(null, mood, ShownPlays.songsAndPlays(songs), mod, compact, ico = Ico.MOOD, lit = picking && mood in picked,
                onLongClick = { menu(mood, songs) }, over = { Box(Modifier.fillMaxSize()) {
                    MoodSwatch(mood, Modifier.fillMaxSize(), if (compact) 26.dp else 40.dp)
                    MoodSetMark(songs, if (compact) 14.dp else 18.dp, Modifier.align(Alignment.TopEnd).padding(6.dp))   // (8.4.27)
                } }) { open(mood, songs) }
        }
    }
}

/** Check these (the Moods tab): songs whose moods may well be wrong (their sound and words disagree, or the app isn't
 *  sure), folded away until tapped. Each shows its moods: Play to hear it, tick the right ones and Save (they're then
 *  yours, exactly those), open it in the Tagger, or Looks right to leave it as it is (remembered: it isn't listed again). */
@Composable
internal fun MoodsCheck(ui: Ui, list: List<Pair<Track, Moods.Judged>>) {
    val moods = Moods
    // (8.4.4, the owner's) Let the app choose: a tick that leaves the unsure songs to the app (Check these hidden)
    val appChooses = moods.appChooses
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .clickable { moods.setAppChooses(!appChooses) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).clip(R.card).background(if (appChooses) C.accent else C.card)
            .border(1.5.dp, if (appChooses) C.accent else C.muted, R.card), contentAlignment = Alignment.Center) {
            if (appChooses) Icon(Ico.CHECK, C.bg, 16.dp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Let the app choose", style = T.title)
            Text(if (appChooses) "On: the app's own moods stand for the songs it isn't sure about" +
                (if (list.isNotEmpty()) " (%,d now)".format(list.size) else "") + ", so there's nothing to check. Untick to check them yourself."
                else "Tick to keep the app's own moods for the songs it isn't sure about, instead of checking them yourself", style = T.sub)
        }
    }
    if (list.isEmpty() || appChooses) return
    var open by remember { androidx.compose.runtime.mutableStateOf(false) }
    val edits = remember { androidx.compose.runtime.mutableStateMapOf<String, List<String>>() }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .clickable { open = !open }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.CHECK, C.accent, 20.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Check these (%,d)".format(list.size), style = T.title)
            Text("Songs the scan isn't sure about, the least sure first", style = T.sub)
        }
        Icon(if (open) Ico.UP else Ico.DOWN, C.muted, 16.dp)
    }
    if (!open) return
    // (8.4.4, the owner's) All of them at once: each keeps the moods the app gave it and leaves the list
    var sure by remember { androidx.compose.runtime.mutableStateOf(false) }
    Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!sure) Pill("Let the app choose all of them") { sure = true }
        else {
            Text("Keep the app's moods for all %,d?".format(list.size), style = T.body, modifier = Modifier.weight(1f, fill = false))
            Pill("Yes") { sure = false; edits.clear(); moods.looksRightAll(list.map { it.first }) }
            Pill("Cancel", quiet = true) { sure = false }
        }
    }
    val shown = list.take(CHECK_SHOWN)
    for ((t, j) in shown) {
        val now = edits[t.id] ?: j.moods.map { it.first }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text("${t.title} · ${t.artist.split(",")[0].trim()}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(now.joinToString(", ").ifEmpty { "No mood" } + " · " + moods.doubtWhy(j), style = T.sub, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            // Tick the moods it should have (Save makes them its own)
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (m in moods.ALL) Chip(m, m in now) { edits[t.id] = if (m in now) now - m else now + m }
            }
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Hear it to decide: plays this song, the others of the list after it (Next goes on to the next one)
                val playing = playsNow(t)
                Pill(if (playing && !pausedNow()) "❚❚ Pause" else "▶ Play", quiet = !playing) {
                    if (playing) Music.togglePause() else Music.playFrom(shown.map { it.first }, shown.indexOfFirst { it.first.id == t.id }, radio = false)
                }
                LyricsButton(t)
                if (edits[t.id] != null) Pill("Save") { val got = edits.remove(t.id).orEmpty(); MoodExamples.learnFrom(listOf(t), got); moods.pick(listOf(t), got.ifEmpty { null }) }
                Pill("Tagger…", quiet = true) { ui.taggerFor = listOf(t) }
                Pill("Looks right", quiet = true) { edits.remove(t.id); MoodExamples.markRight(listOf(t)) }
            }
            PreviewSeek(t)
        }
    }
    if (list.size > shown.size) Text("…and %,d more: they come up here as you go through these.".format(list.size - shown.size),
        style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
}

/** (8.4.4, the owner's) Your mood examples (the Moods tab): how many songs you marked Mood is right / Mood is wrong (a
 *  song's options), and Copy for Claude: them with what the app measured of each song, to send in so the scan is tuned
 *  from them for everyone (on the PC they're also saved as mood-examples.json beside the app's moods.json). Yours stay
 *  yours: only the owner's go out with the app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoodExamplesRow() {
    MoodExamples.version
    val own = remember(MoodExamples.version) { MoodExamples.yours() }
    val (r, w) = MoodExampleRules.counts(own)
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    // The file for Claude saved again each time the tab opens (examples synced from the other device included)
    LaunchedEffect(Unit) { Music.bg({ MoodExamples.saveForClaude(); Unit }) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (own.isEmpty()) "Your mood examples" else "Your mood examples (%,d right, %,d wrong)".format(r, w), style = T.title, modifier = Modifier.weight(1f, fill = false))
            MoodExamplesInfo()   // (9.1.8, the owner's) where their file is, and backing it up
        }
        Text("Select songs (one or many) › Mood is right, or Mood is wrong… to tick what they should be. Each one is kept as an " +
            "example: the app and its AI learn from yours, on this device and your synced one; they never change anyone else's app.", style = T.sub)
        // (8.4.27, the owner's) the examples Remove all moods › Every mood took away, kept to put back
        RestoreRemovedExamples()
        val send = MoodExampleSend
        if (own.isNotEmpty()) FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (busy) Text("Getting them ready…", style = T.sub)
            else Pill("Copy for Claude") {
                busy = true
                Music.bg({ MoodExamples.saveForClaude() }) { text, _ ->
                    busy = false
                    if (text != null) {
                        copyText("Radon Player mood examples", text)
                        Music.toast("Copied: paste it in your message to Claude" +
                            if (RemoteHost.supported) ". Also saved as " + MoodExamples.file.absolutePath else "")
                    }
                }
            }
            // (9.1.2, the owner's) your examples to the other device by themselves, without a whole Sync
            if (send.busy == null) Pill(MoodExampleRules.moveLabel(platformName == "android")) { send.start() }
            else { Text(send.busy!!, style = T.sub); if (send.wanted) Pill("Cancel", quiet = true) { send.cancel() } }
        }
        MoodExamplesBackup()
    }
}

/** (9.1.6, the owner's) The switch for a notification when more than 50 songs aren't a mood example yet, with its ⓘ, how
 *  many there are now, and the way to them. */
@Composable
internal fun MoodExampleWarnRow(ui: Ui) {
    val rules = MoodExampleWarnRules
    val warn = MoodExampleWarn
    val on = warn.on
    val count by androidx.compose.runtime.produceState<Int?>(null, on, Music.songsVersion, Music.savedVersion, MoodExamples.version) {
        if (on) value = kotlinx.coroutines.withContext(Dispatchers.Default) { runCatching { warn.songs().size }.getOrNull() }
    }
    var asked by remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(rules.NAME, style = T.title, modifier = Modifier.weight(1f, fill = false))
                InfoDot(false, rules.NAME) { asked = true }
            }
            Switch(on, { warn.set(it) }, colors = swColors())
        }
        Text(rules.line(on, count), style = T.sub)
        Music.resumed   // (back from Android's settings: looked at again)
        if (on && !Music.notificationsOn()) {
            Text("Notifications are turned off for this app, so the warning can't be shown.", style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 4.dp))
            Pill("Turn on notifications…") { openSystemSettings("notifications") }
        }
        if (on && (count ?: 0) > 0) Row(Modifier.padding(top = 6.dp)) {
            Pill("Show them", quiet = true) { FavShown.set("music-all", FavShownRules.NO_EXAMPLE); goTo(ui, "music", "all") }
        }
    }
    if (asked) InfoDialog(rules.NAME, rules.ABOUT, "") { asked = false }
}

/** (9.1.3, the owner's) Whether every song has the same moods on the phone and the PC, and which don't ([MoodCheck]). Only
 *  with the two paired. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodPairCheck() {
    val c = MoodCheck
    if (!c.possible) return
    val rules = MoodCheckRules
    val other = if (platformName == "android") "PC" else "phone"
    var all by remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text("The same moods on phone and PC?", style = T.title)
        val f = c.found
        if (f == null) Text("Checks every song's moods here against the $other's and names the ones that differ. Nothing is changed.", style = T.sub)
        else {
            Text(rules.headline(f), style = T.sub.copy(color = C.fg))
            (if (all) f.rows else f.rows.take(10)).forEach { Text("•  " + rules.line(it), style = T.sub, modifier = Modifier.padding(top = 2.dp)) }
            if (f.rows.isNotEmpty()) {
                val main = MoodMatch
                Text(if (f.fixable > 0) "Make them match gives these songs the ${main.mainName}'s moods on the ${if (main.mainName == "PC") "phone" else "PC"} (the ${main.mainName} is the main device for moods: Settings › Remote & sync › Moods match)."
                    else if (!main.on) "To make them match, turn on Moods match (Settings › Remote & sync) and check again."
                    else if (f.rows.all { it.phone == null || it.pc == null || it.note.isNotEmpty() }) "These aren't wrong moods: the songs themselves are on one device only, or there twice."
                    else "The phone and the PC don't agree on the main device for moods: sync first, then check again.",
                    style = T.sub, modifier = Modifier.padding(top = 4.dp))
            }
        }
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (c.busy != null) { Text(c.busy!!, style = T.sub); if (c.wanted.isNotEmpty()) Pill("Cancel", quiet = true) { c.cancel() } }
            else {
                if (f != null && f.fixable > 0) Pill("Make them match") { c.start(fix = true) }
                Pill(if (f == null) "Check phone and PC" else "Check again", quiet = f != null && f.fixable > 0) { c.start() }
            }
            if (f != null && f.rows.size > 10) Pill(if (all) "Show fewer" else "Show all %,d".format(f.rows.size), quiet = true) { all = !all }
            if (f != null && f.rows.isNotEmpty()) Pill("Copy", quiet = true) { copyText("Moods that differ", rules.text(f)); Music.toast("Copied") }
        }
    }
}

/** (8.4.27, the owner's) Restore removed moods (a backup of its own, apart from Back up moods): the mood examples and your own (Tagger) moods Remove all moods took away (kept until put back, or
 *  until newer ones are removed in their place). Nothing when none are kept. */
@Composable
internal fun RestoreRemovedExamples() {
    val (n, at) = MoodExamples.removedKept()
    if (n == 0) return
    val day = if (at > 0) java.time.Instant.ofEpochSecond(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() else ""
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Removed moods kept: %,d of yours (mood examples and moods you chose) that Remove all moods took%s".format(n,
            if (day.isNotEmpty()) " on $day" else ""), style = T.sub, modifier = Modifier.weight(1f))
        Pill("Restore removed moods") {
            Ui.current?.confirm = ("Put back the %,d mood example%s and mood%s you chose that Remove all moods took away? A song you've given a new " +
                "example or mood since keeps the new one. Their songs get the moods you gave them again, with no scan. (This is not Back up moods' backup: that one stays as it is.)").format(n, if (n != 1) "s" else "", if (n != 1) "s" else "") to {
                Music.bg({ MoodExamples.restoreRemoved() }) { got, _ ->
                    MoodExamples.touched()
                    Music.toast(if ((got ?: 0) > 0) "%,d restored".format(got) else "Every one of those songs has a newer example or mood already")
                }
            }
        }
    }
}

/** (8.4.4, the owner's words) A red ⓘ in the Moods tab: how the moods get better, update by update, from the examples
 *  the app's creator gives it (Mood is right / Mood is wrong), and that yours change your own app. */
@Composable
private fun MoodsGetBetterInfo() = MoodsGetBetterRow(MOODS_GET_BETTER)

internal const val MOODS_GET_BETTER = "Every once in a while, the creator of the app looks through the moods and selects songs (one or many " +
    "at once), showing the app which ones are in the wrong moods and which are right (a song's options › Mood is right, or Mood is wrong…). " +
    "These go into the app's example file.\n\n" +
    "Your own examples work the same way, on your own: mark songs with Mood is right or Mood is wrong… and the app learns from them for you " +
    "(your app only: they never change anyone else's).\n\n" +
    "Every time the app updates, the creator's example file comes with it (and the app checks for a newer one every day), so the scan gets " +
    "better and better, update by update, aiming at every song being right.\n\n" +
    "There are always going to be some songs in the wrong mood. Getting the moods right has been very difficult, and mood is partly a matter " +
    "of taste, so it will never be 100% correct. But the creator is working to make the moods as good as possible, and they get better with every update.\n\n" +
    "Below: Base app mood examples are the ones that come with the app, for everyone; Your mood examples are the ones you put in " +
    "yourself (synced to your other device and kept in backups). When the creator's own examples are put in the app, they move from " +
    "Your mood examples to Base app mood examples by themselves.\n\n" +
    "Each list shows how much the app already had right by itself: a song counts as right only when every one of its moods was, as it stood " +
    "when the song was marked. The scan has changed since many of them were, so it isn't a score of today's scan."

/** How many songs Check these shows at a time. */
private const val CHECK_SHOWN = 25

/** Six songs for a mood's row: the surest first, one per artist before any artist comes twice. */
private fun moodSix(songs: List<Track>): List<Track> {
    val seen = HashSet<String>()
    val first = songs.filter { seen.add(it.artist.split(",")[0].trim().lowercase()) }.take(6)
    return if (first.size >= 6) first else (first + songs.filter { it !in first }).take(6)
}
