package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import org.omarchy.music.Music
import androidx.compose.runtime.LaunchedEffect
import org.omarchy.music.Services
import kotlinx.coroutines.launch

// Settings: the library's tools, lyrics and moods, backups, notifications, permissions and the app itself.

/** Settings › Scanner, at the top: Prevent album cover changes. ((8.4.22, the owner's) Prevent auto mood scans is gone:
 *  no mood scan ever starts by itself, and Scan moods only does new songs.) */
@Composable
internal fun ProtectLines() {
    val P = org.omarchy.music.Prefs
    var covers by remember { mutableStateOf(P.on(org.omarchy.music.CoverGuard.PREVENT)) }
    Line("Prevent album cover changes", "", covers) {
        Switch(covers, { covers = it; P.set(org.omarchy.music.CoverGuard.PREVENT, it) }, colors = swColors())
    }
}

/** Settings › Your music: the tools that fix your songs' files (on the phone, the app's own downloads). */
@Composable
internal fun ToolLines(ui: Ui) {
    // Storage and damaged files: what takes the space, and the files that are empty, cut short or not music at all
    val fc = org.omarchy.music.FileCheck
    val res = fc.result
    Line("Storage and damaged files", "", false, note = fc.busy ?: res?.said ?: "") {
        if (fc.busy == null) Pill(if (res == null) "Check…" else "Check again", quiet = true) { fc.run() }
        if (fc.busy == null) Pill("Full check…", quiet = true) { fc.run(full = true) }
        if (fc.busy != null) Pill("Stop", quiet = true) { fc.stop() }
        if (res != null && fc.busy == null) Pill("Copy", quiet = true) { copyText("Radon Player storage", fc.text()); Music.toast("Copied") }
    }
    val leftOut = remember(fc.leftOut) { fc.leftOutCount() }
    if (leftOut > 0) Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("%,d file%s you told the check to leave out".format(leftOut, if (leftOut != 1) "s are ones" else " is one"), style = T.sub, modifier = Modifier.weight(1f))
        Pill("Check them again", quiet = true) { fc.bringBack(); Music.toast("The next check looks at them again") }
    }
    if (res != null) Column(Modifier.padding(start = 8.dp, bottom = 8.dp)) {
        @Composable fun part(name: String, rows: List<Pair<String, Long>>) {
            Text(name, style = T.sub.copy(color = C.accent), modifier = Modifier.padding(top = 6.dp))
            val most = rows.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
            rows.take(8).forEach { (what, bytes) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(what, style = T.sub.copy(color = C.fg), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(Modifier.padding(horizontal = 8.dp).width(70.dp).height(5.dp).clip(R.small).background(C.fg.copy(alpha = 0.08f))) {
                        Box(Modifier.fillMaxWidth((bytes.toFloat() / most).coerceIn(0.02f, 1f)).height(5.dp).background(C.accent)) }
                    Text(org.omarchy.music.SupportRules.size(bytes), style = T.sub)
                }
            }
        }
        if (res.damaged.isNotEmpty()) {
            Text("Damaged files", style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 6.dp))
            res.damaged.take(25).forEach { (name, why) -> Text("$name: $why", style = T.sub.copy(color = C.fg)) }
            if (res.damaged.size > 25) Text("…and %,d more: Copy has them all".format(res.damaged.size - 25), style = T.sub)
            // What to do with them is chosen song by song (DamagedDialog): new copies of the ones you tick, or never
            // listed again. Nothing is got again without being ticked: a search for a song that was never released
            // can find another song of that name, and put it in your song's place.
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (Music.upgrading != null) Text(Music.upgrading ?: "", style = T.sub)
                else Pill("Choose what to do (%,d)…".format(res.damaged.size)) { ui.damagedOpen = true }
            }
        }
        part("By kind of file", res.summary.byKind); part("Artists taking the most", res.summary.artists)
        part("Albums taking the most", res.summary.albums); part("Biggest songs", res.summary.biggest)
    }
    // New playlists sync: on from the start (most people want every playlist on both devices)
    val auto = org.omarchy.music.Prefs.on(org.omarchy.music.SyncPlaylists.AUTO, true)
    Line("New playlists sync", "", auto) {
        Switch(auto, { org.omarchy.music.Prefs.set(org.omarchy.music.SyncPlaylists.AUTO, it); Music.musicVersion++ }, colors = swColors())
    }
    // (9.1, the owner's) a download by several artists: asked which one it goes under
    val one = org.omarchy.music.OneArtist.on
    Line("One main artist for downloads", "", one) {
        Switch(one, { org.omarchy.music.Prefs.set(org.omarchy.music.OneArtistRules.PREF, it); Music.musicVersion++ }, colors = swColors())
    }
    // The file scans are on both: on the phone your own files are changed with All files access (Settings › Tagger),
    // through the same safe writes as everywhere (a copy, checked, one at a time). Files are only moved on the PC, and
    // Empty folders is the PC's (a phone has no Recycle Bin: a folder's leftovers would be gone for good).
    val ownNote = if (onPhone && !Music.canWriteOwnFiles()) "Your own files need All files access (Settings › Tagger); without it, only the songs the app downloaded are changed" else ""
    Line("Fix albums and artists", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "fixup" }
    }
    val n = org.omarchy.music.MusicTools.skip.size
    Line("Folders to leave alone", if (n > 0) "$n folder${if (n != 1) "s" else ""} left alone now" else "None chosen yet", false) {
        Pill("Choose…", quiet = true) { ui.tool = "skip" }
    }
    if (org.omarchy.music.FileTags.canListFolders) Line("Empty folders", if (onPhone) "On the phone there's no Recycle Bin: a folder you pick is deleted for good, with what's left in it" else "", false) {
        Pill("Clean up…", quiet = true) { ui.tool = "empty" }
    }
    Line("Live in song names", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "live" }
    }
    Line("Soundtrack notes in names", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "movie" }
    }
    Line("Fix genre names", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "genres" }
    }
    Line("Songs without covers", "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "nocover" }
    }
    Line("Save covers into folders", if (onPhone) "On the phone it needs All files access (Settings › Tagger)" else "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "savecovers" }
    }
    Line("Covers from folders", "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "applycovers" }
    }
}

/** Scanner › Lyrics & moods: the lyrics scanner (lyrics into the files, then the songs it found none for), reading
 *  moods from songs' words, and the optional AI reading with your own Anthropic key. */
@Composable
internal fun LyricsMoodsLines(ui: Ui) {
    val ls = org.omarchy.music.LyricsScan
    val moods = org.omarchy.music.Moods
    LaunchedEffect(ls.version) { ls.recount() }
    val c = ls.counts
    Line("Lyrics scanner", c?.let { "Lyrics in files: %,d · kept in the app: %,d · still to find: %,d".format(it.inFiles, it.inApp, it.toFind) } ?: "",
        ls.progress != null || org.omarchy.music.LyricsAutoSync.progress != null) {
        Pill(if (ls.progress != null) "Finding…" else if (org.omarchy.music.LyricsAutoSync.progress != null) "Timing…" else "Show…", quiet = true) { ui.tool = "lyrics" }
    }
    Line("Lyrics files (.lrc)", if (onPhone) "On the phone it needs All files access (Settings › Tagger)" else "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "lrc" }
    }
    Line("Moods from lyrics", moods.reading?.let { (d, n) -> "Scanning: %,d of %,d".format(d, n) } ?: "", moods.reading != null) {
        if (moods.reading != null) Pill("Stop", quiet = true) { moods.stop() } else Pill("Scan moods", quiet = true) { moods.scan() }
    }
    // (8.4.27, the owner's) streamed songs in your library are heard from their stream: on the phone, on Wi-Fi only
    // unless this is on (the PC is never on mobile data, so it has no such switch)
    if (onPhone) {
        var mobile by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.StreamLibraryRules.MOBILE_DATA)) }
        Line("Scan streamed songs on mobile data", "", mobile) {
            Switch(mobile, { mobile = it; org.omarchy.music.Prefs.set(org.omarchy.music.StreamLibraryRules.MOBILE_DATA, it) }, colors = swColors())
        }
    }
    // Starting again: the moods worked out afresh from what was heard (quick), or everything forgotten to scan again
    Line("Reset mood and lyrics scans", "", false) {}
    // The buttons under it, not beside it (beside, they squeezed the words into a thin column)
    moods.removing?.let { (d, n) -> Text("Removing moods from your files… %,d of %,d".format(d, n), style = T.sub.copy(color = C.accent)) }
    run {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Reset moods", quiet = true) {
                Ui.current?.confirm = ("Are you sure? This works every song's moods out again from what the scans already heard and read. Moods " +
                    "from a sync, a backup or another app are dropped. Nothing is heard again; tap Scan moods on the Moods tab " +
                    "afterwards to write the new moods into your files. Continue?") to {
                    moods.resetAll(keepScans = true) { n -> Music.toast("Moods worked out again for %,d songs: Scan moods writes them into the files".format(n)) } }
            }
            Pill("Reset sound scan", quiet = true) {
                Ui.current?.confirm = ("Are you sure? This forgets what the sound scans heard for all your songs, so every song " +
                    "is heard again: run Scan moods on the Moods tab afterwards (it takes as long as the first time). The lyrics " +
                    "readings and moods you picked yourself stay. Continue?") to {
                    moods.reset(org.omarchy.music.Moods.RESET_SOUND) { n -> Music.toast("Sound scan reset for %,d songs: run Scan moods on the Moods tab".format(n)) } }
            }
            Pill("Clear my moods", quiet = true) {
                Ui.current?.confirm = ("Are you sure? This clears every mood you picked yourself in the Tagger, and what your " +
                    "fixes taught the scans, so those songs' moods are worked out from their sound and words like the rest. The " +
                    "next Scan moods rewrites only the MOOD tag of their files (nothing else in them changes). Continue?") to {
                    moods.clearPicked { n -> Music.toast("Your moods cleared from %,d songs".format(n)) } }
            }
            Pill("Remove all moods", quiet = true) {
                // (8.4.27, the owner's) which moods go: only what the scans found, that and the moods you chose, or every
                // mood, your mood examples too. Each asks once more before anything changes.
                val M = org.omarchy.music.Moods
                fun go(mode: Int, what: String) {
                    Ui.current?.confirm = ("Are you sure? $what The MOOD tag and the words' reading (MOOD_LYRICS) are taken out of " +
                        "those songs' files (only those two: the artist, album, title and every other tag stay exactly as they are). " +
                        "Then run Scan moods on the Moods tab to give them their moods again from their sound and words; that takes " +
                        "as long as the first time. Continue?") to {
                        moods.removeAll(mode) { changed, left, stuck ->
                            // (8.4.4) left: the playing song (and the next), taken out of its file as soon as it isn't playing;
                            // stuck: files this $DEVICE can't change now, their moods ignored and tried again at every start
                            val later = if (left > 0) "; the playing song's file follows as soon as it stops playing" else ""
                            if (stuck == 0) Music.toast("Moods removed (%,d files changed%s): run Scan moods on the Moods tab".format(changed, later))
                            else Music.toast(("Moods removed from %,d files. %,d this $DEVICE won't let the app change yet: their moods are ignored " +
                                "and taken out when it can (Settings › Problems says why)%s").format(changed, stuck, later)) } }
                }
                Ui.current?.choices = "Remove which moods? Even the ones you chose yourself?" to listOf(
                    "Only the ones the scan found (keep the moods I chose and my mood examples)" to {
                        go(M.REMOVE_SCANNED, "This forgets every mood the scans found. Moods you chose yourself (kept for good) and your mood examples stay, in the app and in their files.") },
                    "The scan's and the ones I chose (keep my mood examples; mine are backed up first)" to {
                        go(M.REMOVE_WITH_MINE, "This forgets every mood the scans found and every mood you chose yourself. Your mood examples stay, and their songs keep the moods you gave them. The moods you chose are backed up first: Restore removed moods (the Moods tab, and here) puts them back whenever you like.") },
                    "Every mood, my mood examples too (mine and the examples are backed up first)" to {
                        go(M.REMOVE_EVERYTHING, "This forgets every mood on every song: the scans', the ones you chose yourself, and all your mood examples (Mood is right / wrong), for a completely fresh scan. Your mood examples and the moods you chose are backed up first: Restore removed moods (the Moods tab, and here) puts them back whenever you like. The backup is kept until you restore it, or until you remove newer ones in its place.") })
            }
        }
    }
    RestoreRemovedExamples()   // (8.4.27) the mood examples Remove all moods › Every mood took away, kept to put back
    var on by remember { mutableStateOf(org.omarchy.music.Moods.aiSwitch()) }
    var key by remember { mutableStateOf(org.omarchy.music.Prefs.text(org.omarchy.music.Moods.AI_KEY)) }
    Line("AI reading of lyrics (optional)", if (on && key.isNotBlank()) "Lyrics are read by Claude, with your key" else if (on) "No key saved yet: lyrics are read on this $DEVICE" else "",
        on && key.isNotBlank(), alert = true) {
        Switch(on, { on = it; org.omarchy.music.Prefs.set(org.omarchy.music.Moods.AI_ON, it) }, colors = swColors())
    }
    if (on) {
        var testing by remember { mutableStateOf(false) }
        var tested by remember { mutableStateOf("") }
        Field(key, "Anthropic API key", password = true) { key = it }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Pill("Get a key", quiet = true) { Services.open("https://platform.claude.com/settings/keys") }
            Pill("Save") {
                org.omarchy.music.Prefs.setText(org.omarchy.music.Moods.AI_KEY, org.omarchy.music.Moods.cleanKey(key))
                // A key saved: the AI reading is on (the switch shows it); you can still turn it off.
                if (key.isNotBlank()) { org.omarchy.music.Prefs.set(org.omarchy.music.Moods.AI_ON, true); on = true }
                Music.toast(if (key.isBlank()) "Key taken off" else "Key saved: lyrics are read by the AI from now on")
            }
            // One tiny request (a fraction of a cent): says whether the key and the account's credits work
            Pill(if (testing) "Testing…" else "Test the key", quiet = true) {
                if (!testing) {
                    if (org.omarchy.music.Moods.cleanKey(key) != org.omarchy.music.Moods.cleanKey(org.omarchy.music.Prefs.text(org.omarchy.music.Moods.AI_KEY)))
                        org.omarchy.music.Prefs.setText(org.omarchy.music.Moods.AI_KEY, org.omarchy.music.Moods.cleanKey(key))  // tests the key in the box
                    testing = true; tested = ""
                    org.omarchy.music.Moods.testAi { why ->
                        testing = false
                        tested = if (why.isEmpty()) "✓ The key works: the AI reads the lyrics" else "✗ The key didn't work: $why"
                        Music.toast(tested)
                    }
                }
            }
        }
        // (8.4.28, the owner's) Which Claude reads the lyrics, with about what each costs, per song and for 4,000 songs
        var model by remember { mutableStateOf(org.omarchy.music.Moods.aiChoice()) }
        Line("AI model", model.label + ": " + model.name, true) {
            Pill("Change…", quiet = true) {
                Ui.current?.choices = "Which Claude reads your lyrics? (about what it costs your Anthropic account)" to
                    org.omarchy.music.AiModelRules.ALL.map { c ->
                        ((if (c.id == model.id) "✓ " else "") + org.omarchy.music.AiModelRules.line(c) + ": " + c.about) to {
                            org.omarchy.music.Prefs.setText(org.omarchy.music.AiModelRules.PREF, c.id); model = c
                            Music.toast("Lyrics are read by ${c.name} from now on")
                        }
                    }
            }
        }
        for (c in org.omarchy.music.AiModelRules.ALL)
            Text((if (c.id == model.id) "● " else "○ ") + org.omarchy.music.AiModelRules.line(c),
                style = if (c.id == model.id) T.sub.copy(color = C.accent) else T.sub)
        Text(org.omarchy.music.AiModelRules.NOTE, style = T.sub, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        // (8.4.31, the owner's) the songs the AI read before, read again with the examples as they are now: you choose
        var counting by remember { mutableStateOf(false) }
        Line("Read the words again (review)", "Songs the AI read before: read again, nothing changes until you choose", true) {
            Pill(if (counting) "Counting…" else "Start…", quiet = true) {
                if (!counting && !org.omarchy.music.Moods.wordsBusy) { counting = true
                    Music.bg({ org.omarchy.music.Moods.rereadSongs().size }) { n, _ -> counting = false
                        val songs = n ?: 0
                        if (songs == 0) Music.toast("No songs to read again: none the AI read that aren't mood examples or set by you")
                        else Ui.current?.confirm = org.omarchy.music.WordsReviewRules.ask(songs, model.name,
                            org.omarchy.music.AiModelRules.cost(model, songs)) to { org.omarchy.music.Moods.rereadForReview() }
                    }
                }
            }
        }
        // The answer right here (a toast can hide behind this sheet)
        if (testing) Text("Testing the key with Anthropic…", style = T.sub)
        else if (tested.isNotEmpty()) Text(org.omarchy.music.Moods.hideKey(tested),
            style = T.sub.copy(color = if (tested.startsWith("✓")) C.accent else C.red))
        val status = org.omarchy.music.Moods.aiStatus
        if (status.isNotEmpty()) Text("Last AI problem: ${org.omarchy.music.Moods.hideKey(status)}", style = T.sub.copy(color = C.red))
    }
}

/** (8.4.48, the owner's) The PC's keyboard shortcuts, every one, in a list ([org.omarchy.music.KeyShortcuts]). */
@Composable
internal fun KeyShortcutsLine() {
    var open by remember { mutableStateOf(false) }
    Line("Keyboard shortcuts", "", true) { Pill("Show all") { open = true } }
    if (open) AlertDialog(onDismissRequest = { open = false }, containerColor = C.light,
        title = { Text("Keyboard shortcuts", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("The single keys work whenever you aren't typing in a box.", style = T.sub.copy(color = C.muted))
                for (g in org.omarchy.music.KeyShortcuts.groups) {
                    Text(g.name, style = T.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = C.accent),
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                    for (k in g.keys) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                        Text(k.keys, style = T.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), modifier = Modifier.width(150.dp))
                        Text(k.does, style = T.body, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text("Close", color = C.accent) } })
}

/** Start with Windows (the PC): in the tray when you sign in, ready for the media keys and the phone. */
@Composable
internal fun StartupLine() {
    var on by remember { mutableStateOf(org.omarchy.music.Startup.isOn()) }
    val sys = org.omarchy.music.Startup.system   // "Windows" or "Linux"
    Line("Start with $sys", "", on, infoKey = "Start with Windows or Linux") {
        Switch(on, { want -> if (org.omarchy.music.Startup.set(want)) on = org.omarchy.music.Startup.isOn()
            else Music.toast("Couldn't: only the installed app can start with $sys") }, colors = swColors())
    }
}

/** Names that stay whole: artists with a comma or "&" in their own name, never taken for two artists. */
@Composable
internal fun WholeArtistsLine() {
    val W = org.omarchy.music.WholeArtists
    var yours by remember { mutableStateOf(org.omarchy.music.Prefs.text(W.PREF)) }
    var edit by remember { mutableStateOf<String?>(null) }
    val n = W.parse(yours).size
    Line("Names that stay whole", "${W.BUILT_IN.size} known already" + (if (n > 0) " · $n added by you" else " · none added by you"), true) {
        Pill("Edit…", quiet = true) { edit = yours }
    }
    edit?.let { text ->
        AlertDialog(onDismissRequest = { edit = null }, containerColor = C.light,
            title = { Text("Names that stay whole", style = T.head) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("One artist a line, written as on their songs. Known already: ${W.BUILT_IN.joinToString("; ")}", style = T.sub)
                Field(text, "Tyler, The Creator", multiLine = true) { edit = it }
            } },
            confirmButton = { TextButton({
                val now = W.parse(text).joinToString("\n")
                org.omarchy.music.Prefs.setText(W.PREF, now); yours = now; W.set(W.parse(now)); edit = null
                org.omarchy.music.Stats.refresh(force = true); Music.musicVersion++
                Music.toast("Saved: your artists and stats are counted again")
            }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ edit = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** Record slow frames: for lag you can feel but not show. Turn it on, do what stutters, turn it off, Copy. */
@Composable
internal fun SlowFramesLine() {
    val R = org.omarchy.music.FrameLogRules
    val log = FrameWatch.log
    Line("Record slow frames", if (FrameWatch.on) "Recording: ${R.line(log)}. Do what feels laggy, then turn this off and Copy"
        else if (log.frames > 0) "Recorded: ${R.line(log)}"
        else "", FrameWatch.on) {
        if (!FrameWatch.on && log.frames > 0) {
            Pill("Copy", quiet = true) { copyText("Radon Player slow frames", R.report(log, org.omarchy.music.appVersion, DEVICE)); Music.toast("Copied the slow frames") }
            Pill("Clear", quiet = true) { FrameWatch.clear() }
        }
        Switch(FrameWatch.on, { FrameWatch.on = it }, colors = swColors())
    }
}

/** Battery saver: the scans that listen to or look up every song wait until the device is plugged in. Each device's own. */
@Composable
internal fun BatterySaverLine() {
    var on by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.BatterySaverRules.PREF)) }
    val sys = remember { runCatching { org.omarchy.music.Power.systemSaver() }.getOrDefault(false) }
    Line("Battery saver", if (sys) "On now, by itself: the phone's own battery saver is on" else "", on || sys) {
        Switch(on, { on = it; org.omarchy.music.Prefs.set(org.omarchy.music.BatterySaverRules.PREF, it) }, colors = swColors())
    }
}

/** What a backup holds, as Back up… tells it before making one (Backup.kt's list, in plain words). */
private val BACKUP_KEEPS = listOf(
    "Playlists, their folders and pictures, and your favorites",
    "Plays and skips counted here, repeats and the listening diary",
    "Imported histories: Spotify, Apple Music, Deezer, YouTube, Tidal",
    "Every merge and \"Not the same\" from Duplicates, artist merges, separated songs, and what you hid from the stats",
    "Moods and mood lists, pins, saved queues, artists you follow",
    "Lyrics you typed in or timed, and the pictures and covers you picked",
    "Settings, looks, layouts, visualizers, equalizer and presets",
    "Each song's speed; each song's volume and Custom EQ (put back only on the same kind of device)",
)
private val BACKUP_LEAVES = listOf(
    "Your songs themselves: copy your music folder separately",
    "Sign-ins (Last.fm, Spotify, Tidal, Apple Music): sign in again after restoring",
    "This ${DEVICE}'s own folders, sound output and text size",
    "Plays not yet sent to Last.fm (they stay in the app's own count)",
    "What the app finds again by itself: covers, artists' pictures, lyrics found online, credits",
)

/** Back up… / Restore…: the app's own files (playlists, favorites, plays, settings, imports) in a zip of your choosing. */
@Composable
internal fun BackupLines(activity: Any?) {
    val ctx = Music.ctx
    var asking by remember { mutableStateOf<String?>(null) }
    var telling by remember { mutableStateOf(false) }
    val save = rememberSaveFile("application/zip") { uri ->
        if (uri != null) Music.bg({ org.omarchy.music.Backup.make(ctx, uri) }) { n, err ->
            Music.toast(if (err != null) "Couldn't back up: ${err.message?.take(100)}" else "Backed up ($n files)")
        }
    }
    val open = rememberOpenFile { uri -> asking = uri }
    Line("Back up and restore", "", false) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Restore…", quiet = true) { open.launch(arrayOf("application/zip", "application/octet-stream")) }
        Pill("Back up…") { telling = true }
    }
    // What a backup holds and what it leaves out, told before it is made
    if (telling) AlertDialog(onDismissRequest = { telling = false }, containerColor = C.light,
        title = { Text("What this backup keeps", style = T.title) },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Kept", style = T.body, color = C.accent)
            BACKUP_KEEPS.forEach { Text("•  $it", style = T.sub) }
            Text("Not kept", style = T.body, color = C.accent, modifier = Modifier.padding(top = 6.dp))
            BACKUP_LEAVES.forEach { Text("•  $it", style = T.sub) }
        } },
        confirmButton = { TextButton({ telling = false; save.launch("Radon Player backup ${java.time.LocalDate.now()}.zip") }) { Text("Back up", color = C.accent) } },
        dismissButton = { TextButton({ telling = false }) { Text("Cancel", color = C.muted) } })
    // Back up by itself: every day or week, into the app's own folder, the newest five kept
    val B = org.omarchy.music.Backup
    var every by remember { mutableStateOf(B.autoEvery()) }
    val newest = remember(every, B.autoAt) { B.newestAuto(ctx) }
    val copy = rememberSaveFile("application/zip") { uri ->
        if (uri != null) Music.bg({ B.saveNewest(ctx, uri) }) { _, err -> Music.toast(if (err != null) "Couldn't save it: ${err.message?.take(100)}" else "Saved a copy of the newest backup") }
    }
    Line("Back up by itself", "", every != "off",
        note = if (newest != null) "Newest: ${newest.name.removePrefix("Radon Player backup ").removeSuffix(".zip")}" else if (every != "off") "The first one is made within a minute" else "") {
        if (newest != null) Pill("Save a copy…", quiet = true) { copy.launch(newest.name) }
        ChoicePill(org.omarchy.music.BackupScheduleRules.CHOICES, every) { every = it; B.setAuto(it) }
    }
    asking?.let { uri ->
        AlertDialog(onDismissRequest = { asking = null }, containerColor = C.light,
            title = { Text("Restore this backup?", style = T.title) },
            text = { Text("Your playlists, favorites, plays, settings and imported histories become the backup's (what's here now is kept " +
                "beside them, in case). The app closes after: open it again.", style = T.sub) },
            confirmButton = { TextButton({
                asking = null
                Music.restoring = true
                Music.bg({ org.omarchy.music.Backup.restore(ctx, uri) }) { names, err ->
                    if (err != null) { Music.restoring = false; Music.toast("Couldn't restore: ${err.message?.take(120)}") }
                    else { Music.toast("Restored ${names?.size ?: 0} files: open the app again"); Music.scope.launch {
                        kotlinx.coroutines.delay(1500); org.omarchy.music.Backup.close(activity) } }
                }
            }) { Text("Restore", color = C.red) } },
            dismissButton = { TextButton({ asking = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** Notifications: the player in the notification shade needs them. On: Android's question (or its settings page,
 *  once it won't ask again); off: its settings page (only Android can turn them off). */
@Composable
internal fun NotificationsLine(activity: Any?) {
    Music.resumed
    val on = Music.notificationsOn()
    val ask = rememberPermission { ok ->
        Music.resumed++
        if (!ok) openSystemSettings("notifications")
    }
    Line("Notifications", if (on) "" else "The player isn't in your notifications or on the lock screen", on) {
        Switch(on, { want ->
            if (want && org.omarchy.music.sdkAtLeast(33) && activity != null &&
                (shouldExplain(activity, Perm.NOTIFY) || !org.omarchy.music.Prefs.on("notif_asked"))) {
                org.omarchy.music.Prefs.set("notif_asked", true)
                ask.launch(Perm.NOTIFY)
            } else openSystemSettings("notifications")
        }, colors = swColors())
    }
}

@Composable
internal fun FolderPicker() {
    var open by remember { mutableStateOf(false) }
    val pickFolder = rememberFolderPick { path -> if (path != null) {
        // (8.2) one you already have (or one inside it) is said, not added again
        if (org.omarchy.music.MusicFolderRules.has(Music.folders, path)) Music.toast("That folder is already chosen: its songs are in My music")
        else Music.setFolders(Music.folders + path) } }
    if (pickFolder != null) Pill("Add a folder…", quiet = true) { pickFolder() }
    Spacer(Modifier.width(6.dp))
    // Read the folders again now (new files, ones moved or retagged elsewhere). It also happens by itself when the
    // app opens, when you change the folders, and when downloads finish.
    Pill("Refresh", quiet = true) { if (Music.local.scanning) Music.toast("Already reading your music folders…") else { Music.toast("Reading your music folders again…"); Music.rescan(say = true) } }
    Spacer(Modifier.width(6.dp))
    Pill("Choose") { open = true }
    if (open) FolderBrowser { open = false }
}

/** Settings › Personalization › Shuffle and custom playlists (8.2): Presets by time of day, Personalization shuffle (presets,
 *  scenes, energy scenes or all of them; your favourites or your playlists; every few minutes or every song) and your
 *  playlists of presets and scenes. */
@Composable
internal fun ShufflePlaylistLines(ui: Ui) {
    val L = org.omarchy.music.LookListRules
    LookLists.version
    // By time of day: a preset, a scene or a playlist for the morning, the day, the evening and the night
    var byTime by remember(MyPresets.applied) { mutableStateOf(MyPresets.todOn()) }   // (turned off by the shuffle: shown so)
    val applied = MyPresets.applied
    val TD = org.omarchy.music.TimeOfDayRules
    val partNow = TD.part(java.time.LocalDateTime.now().hour)
    val listNow = MyPresets.todList()
    Line("Presets, scenes and playlists by time of day", "", byTime,
        note = if (!byTime) "" else if (listNow != null) "Now (${TD.label(partNow).substringBefore(" (").lowercase()}): going through your playlist “${listNow.name}”, a new one ${L.everyWords(LookLists.every())}" else "") {
        Switch(byTime, { byTime = it; MyPresets.setTod(it) }, colors = swColors())
    }
    if (byTime) {
        // (8.2) each part of the day: a preset, a scene, an energy scene, or one of your playlists to go through
        val lists0 = LookLists.all()
        val scenes = remember(SceneBook.version, applied) { SceneBook.rowsOf(false) }
        val energies = remember(SceneBook.version, applied) { SceneBook.rowsOf(true) }
        val sceneGroup = remember(scenes, energies) { scenes.associate { TD.scene(it.key) to ("Scenes" to it.colour) } + energies.associate { TD.scene(it.key) to ("Energy scenes" to it.colour) } }
        val options = listOf("" to "No change") + lists0.map { TD.list(it.id) to it.name + "   " + it.items.size } +
            Favs.sorted(Favs.PRESETS, MyPresets.all().map { it.key to MyPresets.label(it) }) +
            scenes.map { TD.scene(it.key) to it.label } + energies.map { TD.scene(it.key) to it.label }
        TD.PARTS.forEach { (part, _, _) ->
            var picked by remember(part, applied) { mutableStateOf(MyPresets.todPreset(part)) }
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TD.label(part), style = T.body, modifier = Modifier.weight(1f))
                ChoicePill(options, picked,
                    group = { k -> when (TD.kind(k)) { TD.LIST_KIND -> "Custom playlists"; TD.SCENE_KIND -> sceneGroup[k]?.first ?: "Scenes"; "" -> "No change"; else -> MenuGroups.preset(k) } },
                    subgroup = { k -> if (TD.kind(k) == TD.SCENE_KIND) sceneGroup[k]?.second.orEmpty() else "" },
                    always = listOf("Custom playlists"), notFavSkip = setOf("No change", "Custom playlists", "Scenes", "Energy scenes"),
                    preview = { k -> when (TD.kind(k)) { TD.PRESET_KIND -> PresetPreview(k); TD.SCENE_KIND -> ScenePreviewOf(TD.keyOf(k)); else -> Unit } },
                    editor = { k, done -> SceneEditInline(TD.keyOf(k), done) }, favKind = Favs.PRESETS) { picked = it; MyPresets.setTodPreset(part, it) }
            }
        }
    }
    var on by remember(MyPresets.applied) { mutableStateOf(MyPresets.shuffleOn()) }
    val kind = LookLists.kind(); val every = LookLists.every(); val from = LookLists.from(); val lists = LookLists.all()
    Line("Personalization shuffle", "", on, note = if (!on) "" else LookLists.note()) {
        Switch(on, { on = it; MyPresets.setShuffle(it) }, colors = swColors())
    }
    // What it goes through, how often, and from where (shown with it off too, to set it up before it starts)
    Line("What it shuffles", "", false) {
        ChoicePill(L.KINDS, kind) { LookLists.setKind(it) }
    }
    Line("Change every", "", false) {
        ChoicePill(L.EVERYS, every) { LookLists.setEvery(it) }
    }
    Line("Shuffle from", "", false, note = if (from.isEmpty()) "Your favourites (★) of the kind picked above" else "Your playlist${if (from.size != 1) "s" else ""}: " + from.joinToString(", ") { it.name }) {
        ChoicePill(listOf("" to "Favourites (★)") + lists.map { it.id to it.name + "   " + it.items.size }, "", chosen = if (from.isEmpty()) setOf("") else from.map { it.id }.toSet()) { k ->
            val now = from.map { it.id }
            LookLists.setFrom(if (k.isEmpty()) emptyList() else if (k in now) now - k else now + k)
        }
    }
    // What the shuffle leaves alone: each kind of choice a preset holds (each dropdown of this tab) can be left out,
    // so it stays as you set it while the rest changes (shuffle the visualizers, keep your look)
    if (on) {
        var skip by remember { mutableStateOf(MyPresets.shuffleSkip()) }
        Line("Leave out of the shuffle", "",
            skip.isNotEmpty(), note = org.omarchy.music.PresetShuffleRules.note(skip)) {}
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            org.omarchy.music.PresetShuffleRules.PARTS.forEach { (k, label) ->
                Chip(if (k in skip) "✕ $label" else label, k in skip) { MyPresets.toggleShuffleSkip(k); skip = MyPresets.shuffleSkip() }
            }
        }
    }
    // Your playlists of presets and scenes: made here, filled from the presets menu and the scenes' Preview
    Line("Custom playlists", "", lists.isNotEmpty(),
        note = if (lists.isEmpty()) "None yet. Make one, then right-click a preset or a scene (on the phone: its ⋯) and choose Add to a playlist…" else "") {
        Pill("New…") { ui.askName = Triple("Name the playlist", "My playlist ${lists.size + 1}") { n: String -> LookLists.create(n)?.let { Music.toast("“${it.name}” made: add presets and scenes to it from their menus (Add to a playlist…)") }; Unit } }
    }
    var openList by remember { mutableStateOf<String?>(null) }
    lists.forEach { p -> androidx.compose.runtime.key(p.id) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text((if (openList == p.id) "▾  " else "▸  ") + p.name + "   " + p.items.size, style = T.body, maxLines = 2,
                modifier = Modifier.weight(1f).clip(R.card).clickable { openList = if (openList == p.id) null else p.id }.padding(vertical = 10.dp, horizontal = 4.dp))
            Pill("Rename", quiet = true) { ui.askName = Triple("Rename the playlist", p.name) { n: String -> LookLists.rename(p.id, n) } }
            Pill("Delete", quiet = true) { ui.confirm = "Delete the playlist “${p.name}”? The presets and scenes in it stay where they are; only the playlist goes." to { LookLists.delete(p.id) } }
        }
        if (openList == p.id) {
            if (p.items.isEmpty()) Text("Nothing in it yet. In Personalization presets or in the scenes' Preview, right-click one (on the phone: its ⋯) and choose Add to a playlist…, or Select several and add them together.",
                style = T.sub, modifier = Modifier.padding(start = 28.dp, end = 8.dp, bottom = 6.dp))
            p.items.forEach { item -> androidx.compose.runtime.key(item) {
                Row(Modifier.fillMaxWidth().padding(start = 28.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(LookLists.label(item), style = T.body, maxLines = 2, modifier = Modifier.weight(1f))
                    Pill("Put on", quiet = true) { if (!LookLists.putOn(item)) Music.toast("It is gone: take it out of the playlist with ✕") }
                    Pill("✕", quiet = true) { LookLists.remove(p.id, item) }
                }
            } }
        }
    } }
    // (a scene kept on from here: said, with the way back)
    CoverScene.pinVersion
    if (CoverScene.pinRgb() != null) Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("A scene is on as its preview shows it (“${CoverScene.now?.name.orEmpty()}”): its own colour, not the cover's. Scenes from the cover is off while it is.", style = T.sub, modifier = Modifier.weight(1f))
        Pill("Let it go", quiet = true) { CoverScene.unpin(); Music.applyLook(); MyPresets.applied++ }
    }
}

/** Settings › Personalization › Menu entries: each entry of the ☰ menu with a switch; off, it isn't in the menu. */
@Composable
internal fun MenuEntriesLines() {
    var open by remember { mutableStateOf(false) }
    val hidden = MenuHidden.all()
    val all = remember(Music.source, Music.browseLocal) { menuEntryList() }
    Line("Menu entries", "", hidden.isNotEmpty(),
        note = if (hidden.isEmpty()) "All %,d shown".format(all.size) else "%,d hidden".format(all.count { it[1] in hidden })) {
        Pill(if (open) "Hide" else "Choose…", quiet = open) { open = !open }
    }
    if (!open) return
    var section = ""
    all.forEach { (sec, key, label, can) ->
        if (sec != section) { section = sec; Text(sec.uppercase(), style = T.section, modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 2.dp)) }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = T.body, modifier = Modifier.weight(1f))
            Switch(key !in hidden, { MenuHidden.toggle(key) }, enabled = can.isNotEmpty(), colors = swColors())
        }
    }
}

/** (8.4.3, the owner's) Settings › Permissions: each permission a feature of the app needs, whether it's allowed, and
 *  Allow… to the phone's page for it. Looked at again on coming back from the phone's settings. */
@Composable
internal fun PermissionLines() {
    val resumed = Music.resumed
    val list = remember(resumed) { runCatching { appPermissions() }.getOrDefault(emptyList()) }
    if (list.isEmpty()) {
        Line("Permissions", "The PC needs no permissions: every feature works without them", true) {}
        return
    }
    val off = list.count { !it.has }
    Text(if (off == 0) "Every permission the app's features need is allowed." else
        "%d of %d not allowed: the features they're for can't work until they are.".format(off, list.size),
        style = T.sub.copy(color = if (off == 0) C.accent else C.red), modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
    // (the ⓘ: every feature that needs it, so it's plain why it's asked for)
    for (p in list) Line(p.name, (if (p.has) "Allowed" else "Not allowed") + " · " + p.forWhat, p.has, alert = !p.has,
        more = if (p.features.isEmpty()) "" else "What needs it:\n" + p.features.joinToString("\n") { "•  $it" }) {
        // (8.4.5, the owner's) Plain on each one whether it's allowed: ✓ Allowed (a tap still opens its page) or Allow…
        Pill(if (p.has) "✓ Allowed" else "Allow…", quiet = p.has) { openSystemSettings(p.open) }
    }
}
