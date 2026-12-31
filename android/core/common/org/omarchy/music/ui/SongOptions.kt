package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.unit.sp
import org.omarchy.music.AlbumMissing
import org.omarchy.music.ArtistShown
import org.omarchy.music.ArtistSongs
import org.omarchy.music.AudioTools
import org.omarchy.music.CutQueue
import org.omarchy.music.Discord
import org.omarchy.music.DiscordCovers
import org.omarchy.music.DiscordPickRules
import org.omarchy.music.FilesHere
import org.omarchy.music.FollowRules
import org.omarchy.music.Follows
import org.omarchy.music.LibraryMatch
import org.omarchy.music.ListenLater
import org.omarchy.music.LyricsQueue
import org.omarchy.music.MenuOptionsRules
import org.omarchy.music.MoodExamples
import org.omarchy.music.MoodQueue
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.PlaylistSend
import org.omarchy.music.Prefs
import org.omarchy.music.Remote
import org.omarchy.music.SceneFixQueue
import org.omarchy.music.SelectRules
import org.omarchy.music.SignalRules
import org.omarchy.music.Signals
import org.omarchy.music.SongCopy
import org.omarchy.music.SongCutter
import org.omarchy.music.SongMenu
import org.omarchy.music.SoundtrackRules
import org.omarchy.music.Soundtracks
import org.omarchy.music.StatHides
import org.omarchy.music.StrayPlays
import org.omarchy.music.StreamLibrary
import org.omarchy.music.TaggerPickRules
import org.omarchy.music.Track
import org.omarchy.music.VersionQueue
import org.omarchy.music.YourCopies
import org.omarchy.music.bareTitle
import org.omarchy.music.norm
import org.omarchy.music.splitArtists
import org.omarchy.music.upgradable

// A song's options (and several songs' at once): the bar while you pick, what a song offers, and the sheet they are in.

/** The bar while you pick songs: how many, Options, Advanced select, Cancel. */
@Composable
fun SelectBar(ui: Ui) {
    var adv by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).lift(10.dp, R.big).clip(R.big).background(C.over).glassEdge(R.big)) {
        Text("${ui.selected.size} song${if (ui.selected.size != 1) "s" else ""} selected", style = T.sub,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            BarButton(Ico.MORE, "Options") { if (ui.selected.isNotEmpty()) ui.showOptions = true }
            Box {
                BarButton(Ico.SELECT, "Advanced select") { adv = true }
                androidx.compose.material3.DropdownMenu(adv, { adv = false }, containerColor = C.light) {
                    listOf("Select all from this list" to { ui.selectAllHere() },
                        "Deselect all from this list" to { ui.deselectAllHere() },
                        "Select songs in between the first and last selected" to { ui.selectBetween() },
                        "Invert selection" to { ui.invertHere() },
                        "Deselect everything" to { ui.selected.clear() }).forEach { (l, act) ->
                        androidx.compose.material3.DropdownMenuItem({ Text(l, style = T.body) }, { adv = false; act() })
                    }
                }
            }
            BarButton(Ico.CLOSE, "Cancel") { ui.stopSelecting() }
        }
    }
}

@Composable
internal fun BarButton(ico: Ico, label: String, onClick: () -> Unit) {
    Column(Modifier.clip(R.card).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(ico, C.accent, 22.dp)
        Text(label, style = T.time.copy(fontSize = 11.sp, color = C.fg), modifier = Modifier.padding(top = 2.dp))
    }
}

/** The options for songs (one, or picked several): the same everywhere they're offered, the options sheet and the PC's
 *  widgets (right-click there). place: where they were picked (a playlist, the queue, an artist's page…); ui: the main
 *  window's screens, for the options that open something there. */
fun songOptions(ui: Ui, one: Track?, picked: List<Track>, place: RowPlace?): List<Triple<Ico, String, () -> Unit>> {
    // The options you left out of the menu aren't in it (Settings › Personalization › Song options menu); its foot says so
    // …and the rest are in the order you put them in
    val M = MenuOptionsRules
    val all = allSongOptions(ui, one, picked, place).let { rows -> Prefs.text(M.ORDER).let { o -> if (o.isBlank()) rows else M.ordered(rows, M.order(o)) { it.second } } }
    val (shown, off) = M.shown(all, SongMenu.hidden()) { it.second }
    return if (off == 0) shown else shown + Triple(Ico.SETTINGS, MenuOptionsRules.footText(off)) { ui.menuEdit = true }
}

private fun allSongOptions(ui: Ui, one: Track?, picked: List<Track>, place: RowPlace?): List<Triple<Ico, String, () -> Unit>> =
    buildList {
        if (one != null && place?.kind == "queue" && place.queueIndex != Music.shownIndex()) {
            add(Triple(Ico.PLAY, "Play now") { Music.playIndex(place.queueIndex) })
            add(Triple(Ico.CLOSE, "Remove from the queue") { Music.unqueueMany(listOf(place.queueIndex)) })
        }
        add(Triple(Ico.PLAY, "Play") { Music.playList(picked) })
        add(Triple(Ico.SHUFFLE, "Shuffle play") { Music.playList(picked, shuffled = true) })
        if (picked.size == 1 && !Remote.active) add(Triple(Ico.SPARKLE, "Song radio (songs like this)") { Music.songRadio(picked[0]) })
        // Your word on it, for autoplay, radios and the DJ (Signals): more like it, less like it, or never put in
        if (one != null) {
            val sig = Signals.of(one)
            when (SignalRules.thumb(sig)) {
                1 -> add(Triple(Ico.HEART, "More like this: on (tap to undo)") { Signals.thumb(one, null) })
                -1 -> add(Triple(Ico.CLOSE, "Less like this: on (tap to undo)") { Signals.thumb(one, null) })
                else -> {
                    add(Triple(Ico.HEART_LINE, "More like this") { Signals.thumb(one, true) })
                    add(Triple(Ico.CLOSE, "Less like this") { Signals.thumb(one, false) })
                }
            }
            if ((sig?.noAuto ?: 0) > 0) add(Triple(Ico.INFINITY, "Let autoplay, radios and the DJ put it in again") { Signals.noAuto(one, false) })
            else add(Triple(Ico.INFINITY, "Not for autoplay, radios or the DJ") { Signals.noAuto(one, true) })
        }
        add(Triple(Ico.NEXT, "Play after the current song") { Music.enqueue(picked, "next") })
        add(Triple(Ico.QUEUE, "Add to the queue") { Music.enqueue(picked) })
        add(Triple(Ico.PLAYLIST, "Add to a playlist…") { ui.pickPlaylistFor = picked })
        // One song alone (never several): it becomes the first of a pair, and the song that always follows it is picked next
        if (picked.size == 1) add(Triple(Ico.NEXT, "Create a transition pair (pick the song that always follows it)") { ui.pairFirst = picked[0] })
        // (8.4, the owner's) Not this mood: one wrong mood off, right where the song is playing (Now playing, a DJ set);
        // the others stay as its moods (yours now, as in the Tagger), and songs like it learn from it
        if (one != null) {
            val shownMoods = runCatching { Moods.all(one) }.getOrDefault(emptyList())
            if (shownMoods.isNotEmpty()) add(Triple(Ico.MOOD, "Not this mood…") {
                ui.choices = "Which mood doesn't fit it?" to shownMoods.map { m -> "Not $m" to {
                    val rest = shownMoods - m
                    if (rest.isEmpty()) { Music.toast("$m was its only mood: pick the right one in the Tagger"); ui.taggerFor = listOf(one) }
                    // (8.4.37, the owner's) kept for good: a rescan never changes them
                    else { MoodExamples.learnFrom(listOf(one), rest); Moods.pick(listOf(one), rest) }
                } }
            })
        }
        // (8.4.4, the owner's) Mood is right / wrong: each song picked, with its moods, a Play button and a seek bar; kept
        // as examples the app (and the AI, and the scan's next update) learns from
        // (8.4.11, the owner's: some songs didn't offer it) a song listed as a stream or from your plays (Recently played,
        // Most played, the queue, a service's list) is your own file's when you have one: its own copy is what's marked
        val ownPicked = picked.mapNotNull { YourCopies.ownFile(it) }.distinctBy { it.id }   // (8.4.27) downloads too
        // (8.4.13, the owner's) a song from a soundtrack that sits in its own artist's album: into Soundtracks on its own
        if (ownPicked.isNotEmpty()) {
            val allMarked = ownPicked.all { Soundtracks.songMarked(it) }
            add(Triple(Ico.DISC, SoundtrackRules.songLabel(ownPicked.size, allMarked)) { Soundtracks.markSongs(ownPicked, !allMarked) })
        }
        // (8.4.27, the owner's) and a streamed song in your library: it has moods too
        val moodPicked = picked.mapNotNull { YourCopies.moodSong(it) }.distinctBy { it.id }
        if (moodPicked.isNotEmpty()) {
            add(Triple(Ico.CHECK, "Mood is right" + if (moodPicked.size > 1) " (all of them)" else "") { ui.moodVerdict = moodPicked to true })
            add(Triple(Ico.CLOSE, "Mood is wrong…") { ui.moodVerdict = moodPicked to false })
        }
        // (8.4.27, the owner's) Add to My Library: a streamed song (not one you have as a file or download) put in your
        // library without a playlist or a favorite, so it gets moods and the DJ's Only my library plays it
        val streamedPicked = StreamLibrary.notYours(picked)
        if (streamedPicked.isNotEmpty()) {
            // (9.0.3, the owner's) one in a playlist of yours or your favorites is in your library already; taking it out of
            // the library takes it out of those too, so that's asked first
            val (isIn, notIn) = streamedPicked.partition { StreamLibrary.inLibrary(it) }
            if (notIn.isNotEmpty()) add(Triple(Ico.PLUS, "Add to My Library" + if (notIn.size > 1) " (${notIn.size} songs)" else "") { StreamLibrary.add(notIn) })
            if (isIn.isNotEmpty()) add(Triple(Ico.CLOSE, "Remove from My Library" + if (isIn.size > 1) " (${isIn.size} songs)" else "") {
                ui.confirm = StreamLibrary.removeAsk(isIn) to { StreamLibrary.remove(isIn) } })
        }
        add(Triple(Ico.MOOD, "Queue a mood edit (look at its moods later)") { MoodQueue.add(picked) })
        add(Triple(Ico.REFRESH, "Queue a clean/explicit change (swap it for the other version)") { VersionQueue.add(picked) })
        add(Triple(Ico.LYRICS, "Queue a lyrics edit (fix its lyrics later)") { LyricsQueue.add(picked) })
        add(Triple(Ico.CUT, "Queue a cut/separate (cut its ends, or separate a hidden track, later)") { CutQueue.asking = picked })
        add(Triple(Ico.PALETTE, "Queue a colour correction (correct its scene colour later)") { SceneFixQueue.add(picked) })
        // Cut…: one song alone (never several at once), and one whose file the app can change
        // (9.0.5: your own copy of it, when the list has the song as its service does)
        val toCut = if (picked.size == 1) YourCopies.ownFile(picked[0]) ?: picked[0] else null
        if (toCut != null && SongCutter.fileOf(toCut) != null) add(Triple(Ico.CUT, "Cut/Separate… (take silence off its ends, or make a hidden track its own song)") { ui.cutAsSeparate = false; ui.cutFor = toCut })
        // Correct the length: one song of yours whose length shows wrong (cut or separated before the app kept track)
        if (picked.size == 1 && (picked[0].isFile || picked[0].file != null || Music.lib.has(picked[0].id))) add(Triple(Ico.CLOCK, "Correct the length (reads it from the file)") { SongCutter.fixLength(picked[0]) })
        // Scene colour correction…: one song alone, the colour its cover is taken for put right
        if (picked.size == 1) add(Triple(Ico.PALETTE, "Scene colour correction… (the colour its cover is taken for, for its scenes)") { ui.sceneFixFor = picked[0] })
        // Edit plays…: one song alone, its play count put right by hand
        if (picked.size == 1) add(Triple(Ico.CHART, "Edit plays… (count plays the app couldn't: heard elsewhere, or a song separated earlier)") { ui.playsFor = picked[0] })
        // A stats list: where one row's plays come from, copied to paste into a message (7.0.1); nothing is changed
        if (picked.size == 1 && place?.kind in setOf("top", "strays", "allplays")) add(Triple(Ico.CHART, "Copy where these plays come from (for support)") {
            StrayPlays.explain(picked[0]) { copyText("Radon Player plays", it); Music.toast("Copied: paste it into your message") } })
        // Listen later: what's picked (songs, or the songs of the albums and EPs picked) put aside for another time
        // Other device's songs: the ones ticked that you have here under another name, or don't want listed: never
        // listed again (7.0: the one choice; "Leave out" did the same and is gone)
        if (place?.kind == "theirs") add(Triple(Ico.CHECK, "I have this here (don't list it)") { LibraryMatch.haveThese(picked) })
        // A stats list (Most played, Repeats, Skips, Unplayed and neglected): hide what's picked from all of them
        if (place?.kind in setOf("top", "repeats", "skips", "neglected")) add(Triple(Ico.CLOSE, "Hide from stats") {
            StatHides.hideSongs(picked)
            Music.toast((if (picked.size == 1) "“${picked[0].title}” is" else "${picked.size} songs are") + " hidden from the stats lists. Settings › Hidden from stats brings " + (if (picked.size == 1) "it" else "them") + " back") })
        if (place?.kind == "later") add(Triple(Ico.CLOSE, "Remove from Listen later") { ListenLater.remove(picked) })
        else add(Triple(Ico.CLOCK, "Add to Listen later playlist") { ListenLater.add(picked) })
        // …or only what you haven't got of the album (or EP) the picked songs are from: a small Discovery of one album
        if (place?.kind != "later" && picked.any { it.album.isNotBlank() })
            add(Triple(Ico.CLOCK, "Listen later: the album's songs I don't have") { AlbumMissing.laterRest(picked) })
        if (one != null) {
            if (Music.favorites.has(one)) add(Triple(Ico.STAR_LINE, "Remove from favorites") { Music.setFavorite(picked, false) })
            else add(Triple(Ico.STAR, "Add to favorites") { Music.setFavorite(picked, true) })
        } else {
            add(Triple(Ico.STAR, "Add to favorites") { Music.setFavorite(picked, true) })
            add(Triple(Ico.STAR_LINE, "Remove from favorites") { Music.setFavorite(picked, false) })
        }
        // Other device's songs: the file copied from the other device (never downloaded from streaming)
        if (place?.kind == "theirs") {
            add(Triple(Ico.DOWNLOAD, "Copy from ${SongCopy.other}") { SongCopy.get(picked) })
            add(Triple(Ico.TRASH, "Delete from ${SongCopy.other}…") { ui.deleteThereFor = picked })
        }
        else if (one == null || (!one.isFile && !Music.lib.has(one.id))) add(Triple(Ico.DOWNLOAD, "Download") { Music.download(picked) })
        if (one != null && Music.lib.has(one.id)) add(Triple(Ico.TRASH, "Remove download") {
            ui.deleteFor = listOf(one) })
        // Tags, cover, the files' details, lyrics: of your own songs only (the Tagger works on files). Streaming
        // songs in what's picked (an album you have part of) are skipped, and it says so.
        add(Triple(Ico.EDIT, "Tagger…") {
            val (local, streaming) = picked.partition { it.isFile || it.file != null || Music.lib.has(it.id) }
            TaggerPickRules.skipped(streaming.size, local.size).takeIf { it.isNotEmpty() }?.let { Music.toast(it) }
            if (local.isNotEmpty()) ui.taggerFor = local
        })
        add(Triple(Ico.EQ, "Volume…") { ui.volumeFor = picked })
        add(Triple(Ico.EQ, "Custom EQ…") { ui.songEqFor = picked })
        add(Triple(Ico.CLOCK, "Speed…") { ui.speedFor = picked })
        if (Music.upgrading == null && picked.any { upgradable(it) })
            add(Triple(Ico.SPARKLE, "Upgrade to FLAC…") { ui.upgradeFor = picked.filter { upgradable(it) } })
        // Go to its artists (up to 3; 9.0.5: also for songs picked by holding them, and the album's artist when that is another)
        picked.flatMap { t -> splitArtists(t.artist).take(3) + ArtistSongs.billedTo(t) }.distinctBy { norm(it) }
            .takeIf { it.size in 1..4 }?.forEach { n -> add(Triple(Ico.PERSON, "Go to $n") { ui.pages += Ui.Page.Artist(n, picked[0].source) }) }
        picked.filter { it.album.isNotBlank() }.distinctBy { norm(bareTitle(it.album)) }
            .takeIf { it.size in 1..3 }?.forEach { t ->   // the albums the songs are on (up to 3): go to one
                add(Triple(Ico.DISC, "Go to album “${t.album.trim()}”") { goToAlbum(ui, t) }) }
        if (picked.size == 1) {   // one song: the options about a single song
            val one = picked[0]
            splitArtists(one.artist).firstOrNull()?.let { lead ->
                add(Triple(Ico.COMPASS, "Discovery playlist for $lead") { askDiscovery(ui, lead) }) }
            if (one.isFile || Music.lib.has(one.id)) add(Triple(Ico.FOLDER_OPEN, "File location") { showLocation(ui, one) })
            // A song a history has under a name your file doesn't have: you say which of yours it is
            if (!one.isFile && one.file == null && !Music.lib.has(one.id)) add(Triple(Ico.CHECK, "This is a song of mine…") { ui.mySongFor = one })
            else YourCopies.linkedTo(one).takeIf { it.isNotEmpty() }?.let { keys ->
                add(Triple(Ico.CLOSE, "Undo: ${keys.size} other song${if (keys.size != 1) "s" else ""} counted as this one") {
                    YourCopies.unlink(one); Music.toast("Undone: counted on their own again") }) }
        }
        // On an artist's page: hide songs from it yourself (two bands under one name), or put left-out ones back
        (ui.pages.lastOrNull() as? Ui.Page.Artist)?.let { ap ->
            if (place?.kind == "artist-left") add(Triple(Ico.CHECK, "Show on ${ap.name}'s page") { ArtistShown.songs(ap.name, picked, hide = false) })
            else if (place?.kind == "artist") add(Triple(Ico.CLOSE, "Hide from ${ap.name}'s page") { ArtistShown.songs(ap.name, picked, hide = true) })
        }
        // (9.0.5) a playlist's "In my music, not in this playlist": into it
        if (place?.kind == "outside") ui.openMine?.let { Music.lists.get(it) }?.let { pl ->
            add(Triple(Ico.PLUS, "Add to “${pl.name}”") { Music.addToPlaylist(pl.id, picked) }) }
        if (place?.playlistId != null) add(Triple(Ico.CLOSE, "Remove from this playlist") {
            val ids = picked.map { it.id }.toSet()
            ui.confirm = "Take ${ids.size} song${if (ids.size != 1) "s" else ""} out of this playlist? They stay in your music." to {
                Music.removeFromPlaylist(place.playlistId, ids) } })
        if (place?.kind == "queue" && one == null) add(Triple(Ico.CLOSE, "Remove from the queue") {
            // Only the rows picked: of a song waiting twice, the one you picked stays out, the other stays in
            Music.unqueueMany(SelectRules.queuePlaces(ui.selected.keys.toList(), Music.queue.map { it.id })) })
        val files = picked.mapNotNull { it.file ?: Music.lib.items[it.id]?.file }.filter { sharable(it) }
        if (AudioTools.supported && picked.size == 1 && (picked[0].file ?: Music.lib.items[picked[0].id]?.file) != null)
            add(Triple(Ico.SEARCH, "Identify by sound…") { ui.identifyFor = picked[0] })
        if (one != null) add(Triple(Ico.PERSON, "Credits…") { ui.creditsFor = one })   // who wrote, produced and played on it
        // (9.1.7, the owner's) the picture Discord shows for the song's album, put right by hand: one song, or songs of one album
        if (Discord.on && picked.isNotEmpty() && DiscordCovers.oneAlbum(picked))
            add(Triple(Ico.DISC, DiscordPickRules.OPTION) { ui.discordCoverFor = picked })
        add(Triple(Ico.COPY, "Copy the names") {   // "Title — Artist", a line each
            copyText("Songs", picked.joinToString("\n") { "${it.title} — ${it.artist}" }); Music.toast("Copied ${picked.size} name${if (picked.size != 1) "s" else ""}")
        })
        if (one != null) add(Triple(Ico.SHARE, "Share as a picture card…") { ui.songCard = one })
        if (one != null) add(Triple(Ico.SHARE, "Share a clip with sound…") { ui.songClip = one })
        // (9.0.5, the owner's) only for songs whose file is here: one only on the other device is there already
        if (PlaylistSend.canSend && place?.kind != "theirs" && picked.any { FilesHere.here(it) }) add(Triple(Ico.CLOUD, "Send to the ${if (onPhone) "PC" else "phone"} (as files)") {
            SongCopy.send(picked) })
        if (files.isNotEmpty()) add(Triple(Ico.SHARE, "Share") {
            shareFiles(files, "Share ${files.size} songs")
        })
        if (picked.any { Music.deletable(it) } && !(one != null && Music.lib.has(one.id)))
            add(Triple(Ico.TRASH, "Delete permanently…") { ui.deleteFor = picked })
        // The songs' artists followed or not (New releases looks for the followed): picked artists' songs do them all at once
        val leads = picked.mapNotNull { splitArtists(it.artist).firstOrNull()?.trim() }.filter { it.isNotBlank() }
            .distinctBy { FollowRules.key(it) }
        val notYet = leads.filter { !Follows.isFollowed(it) }; val already = leads - notYet.toSet()
        if (notYet.isNotEmpty()) add(Triple(Ico.PERSON, if (notYet.size == 1) "Follow ${notYet[0]} (new releases)" else "Follow ${notYet.size} artists (new releases)") {
            Follows.follow(notYet) })
        if (already.isNotEmpty()) add(Triple(Ico.PERSON, if (already.size == 1) "Unfollow ${already[0]}" else "Unfollow ${already.size} artists") {
            Follows.unfollow(already) })
        if (one != null && place != null) add(Triple(Ico.SELECT, "Select…") { ui.startSelecting(place.group, place, one) })

    }

/** Options for the songs picked: any of them, one after another if "close after an option" is off. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun OptionsSheet(ui: Ui) {
    val one = ui.oneSong   // one song's menu (not a selection)
    val picked = one?.let { listOf(it) } ?: ui.selectedTracks()
    val place = ui.selectPlace
    fun close() { ui.showOptions = false; ui.oneSong = null }
    // Always open all the way, so every option shows without dragging the sheet up.
    val sheet = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = { close() }, sheetState = sheet, containerColor = C.light) {
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            // Its name, and ✕ at the top right to close it (on a small window there's nowhere else to click)
            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (one != null) "“${one.title}”" else "Options for ${picked.size} selected song${if (picked.size != 1) "s" else ""}",
                    style = T.head, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 20.dp, top = 8.dp, bottom = 8.dp))
                IconButton(Ico.CLOSE, C.muted, 22.dp, desc = "Close") { close() }
                Spacer(Modifier.width(8.dp))
            } }
            val opts = songOptions(ui, one, picked, place)
            items(opts.size) { i ->
                val (ico, label, act) = opts[i]
                Row(Modifier.fillMaxWidth().clickable {
                    val single = one != null
                    close()
                    ui.useOption(single, act)
                }.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(ico, if (label.startsWith("Delete")) C.red else C.accent, 20.dp)
                    Text(label, style = T.body.copy(color = if (label.startsWith("Delete")) C.red else C.fg), modifier = Modifier.padding(start = 16.dp))
                }
            }
            if (one == null) item {
                Row(Modifier.fillMaxWidth().clickable { ui.closeAfter = !ui.closeAfter }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(!ui.closeAfter, { ui.closeAfter = !it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.light))
                    Text("Keep these selected after an option, to use several on them (also in Settings › General)", style = T.sub)
                }
            }
        }
    }
}
