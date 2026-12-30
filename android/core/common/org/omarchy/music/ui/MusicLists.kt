package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.Album
import org.omarchy.music.Stats
import org.omarchy.music.Music
import org.omarchy.music.Track

// Music's other lists: new releases, discovery, repeats, milestones, merges, plays not in your music, neglected.

// The pages that come with 1.4 (filled in as they're built).
/** New releases: albums, singles and EPs of the artists in your songs, newest first, from the last
 *  Refresh (it looks only when you tap it). */
fun androidx.compose.foundation.lazy.LazyListScope.newReleasesView(ui: Ui) {
    val nr = org.omarchy.music.NewReleases
    item {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // The bell: what the app's own daily look found (Settings › Playback › New releases by themselves), with how
            // many are new since it was last opened. Tap it again to go back to the tabs
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.TopEnd) {
                // The bell of the view shown: in Favorites, only your favorite artists' new releases and their count
                val bellN = nr.bellCount()
                IconButton(Ico.BELL, color = if (nr.bell || bellN > 0) C.accent else C.fg, pad = 6.dp,
                    desc = if (bellN > 0) "$bellN new releases found for you" else "New releases found for you") { nr.openBell(!nr.bell) }
                if (bellN > 0) Text(if (bellN > 99) "99+" else "$bellN",
                    style = T.sub.copy(color = C.darker, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                    modifier = Modifier.background(C.accent, androidx.compose.foundation.shape.CircleShape).padding(horizontal = 4.dp))
            }
            if (nr.status == null) Pill("Refresh…") {
                ui.choices = "New releases: what the artists with songs on your $DEVICE put out in…" to listOf(
                    "The last week" to { nr.scan("week") }, "The last month" to { nr.scan("month") }, "The last year" to { nr.scan("year") })
            } else Pill("Stop", quiet = true) { nr.stop = true }
            if (nr.scanned > 0 && (nr.found.isNotEmpty() || nr.told.isNotEmpty()))
                Pill(if (nr.selecting) "Done" else "Select", quiet = true) { nr.selecting = !nr.selecting; if (!nr.selecting) nr.picked.clear() }
            // Your favorite artists only (a shorter list, with its own bell), or every artist you follow
            Pill(if (nr.favView()) "★ Favorites" else "All artists", quiet = !nr.favView()) { nr.setFavView(!nr.favView()) }
        }
        // Selecting: picks kept across Albums, Singles, EPs and Artists; what to do with them is on the bar at the bottom (ReleaseDock)
        if (nr.selecting) Section(if (nr.picked.isEmpty()) "PICK RELEASES OR ARTISTS, ON ANY TAB: A TAP TICKS ONE, ANOTHER UNTICKS IT" else "${nr.picked.size} PICKED (ON ANY TAB)")
        nr.status?.let { Section(it.uppercase()) }
    }
    if (nr.scanned <= 0 && !nr.bell) {
        item { Empty("New releases", "${TAP.cap()} Refresh… to look at every artist with songs on your $DEVICE for what they've put out in the last " +
            "week, month or year. Nothing is checked on its own.") }
        return
    }
    if (!nr.bell) item {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "All", "album" to "Albums", "single" to "Singles", "ep" to "EPs", "artists" to "Artists").forEach { (k, l) -> Chip(l, nr.kind == k) { nr.kind = k } }
            // Only the ones you can play (on Tidal or YouTube Music), or the Deezer-only ones too
            Chip("Hide Deezer-only", nr.hideDeezer()) { nr.setHideDeezer(!nr.hideDeezer()) }
        }
    }
    val whenText = mapOf("week" to "THE LAST WEEK", "month" to "THE LAST MONTH", "year" to "THE LAST YEAR")[nr.range] ?: ""
    // The newest looked up ahead (Tidal first, then YouTube Music), so each says where it plays from and starts at once
    // (With Hide Deezer-only on, every one is looked up, so all those only on Deezer go)
    val hideDeezer = nr.hideDeezer()
    item { LaunchedEffect(nr.found, hideDeezer) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { org.omarchy.music.ReleaseLookup.warm(nr.found.sortedByDescending { it.date }, if (hideDeezer) nr.found.size else 20) } } } }
    // A release: its own page on Tidal or YouTube Music, straight away (your files aren't looked through).
    fun find(r: org.omarchy.music.NewReleases.Release) {
        if (nr.selecting) { nr.toggle(nr.key(r), r to r.artist); return }
        Music.toast("Opening “${r.title}”…")
        Music.bg({ Music.releaseFind(r) }) { found, err ->
            // Can't be opened: why (only on Deezer so far, Tidal not signed in, no connection), as the widgets say it
            if (found == null) { Music.toast(org.omarchy.music.ReleaseLookup.whyNot(r)); return@bg }
            val (key, al, songs) = found
            ui.pages += if (al != null) Ui.Page.AlbumPage(al, key)
                else Ui.Page.AlbumPage(Album("single-${songs[0].id}", r.title, "${r.artist} · Single", songs[0].thumb.ifEmpty { r.cover }), key, songs)
        }
    }
    // Long-press: a discovery playlist of it (its songs picked first), or Select to pick several.
    fun menu(title: String, rs: List<org.omarchy.music.NewReleases.Release>, key: String, pick: Pair<org.omarchy.music.NewReleases.Release?, String>) {
        ui.choices = title to listOfNotNull("Discovery playlist…" to { ui.releasePick = rs },
            // To hear later: its songs (every release of the artist's, on Artists) on your Listen later playlist
            (if (rs.size == 1) "Add to Listen later" else "Add these ${rs.size} releases to Listen later") to { org.omarchy.music.ListenLater.addReleases(rs) },
            if (!nr.selecting) "Select" to { nr.selecting = true; nr.toggle(key, pick) } else null,
            // Not an artist of yours (a name a scan once got wrong, someone you're done with): unfollowed, their releases gone
            // Someone else of the same name: that artist hidden for good, yours of the name still followed
            pick.first?.takeIf { nr.canSayNotMine(it) }?.let { r -> "Not my ${r.artist} (someone else of that name)" to {
                ui.confirm = "Is the ${r.artist} who made “${r.title}” someone else, not the ${r.artist} you listen to? Their releases go, " +
                    "and yours of that name stays followed." to { nr.notMine(r) } } },
            // Favorites: a shorter list of artists you really want to hear about (they stay in the whole list too)
            pick.second.takeIf { it.isNotBlank() }?.let { a -> if (nr.isFavorite(a)) "Remove $a from favorite artists" to { nr.setFavorite(listOf(a), false) }
                else "Add $a to favorite artists" to { nr.setFavorite(listOf(a), true) } },
            pick.second.takeIf { it.isNotBlank() }?.let { a -> "Hide $a (unfollow)" to {
                ui.confirm = "Hide $a from New releases? They're unfollowed (Utilities › Followed artists brings them back)." to { org.omarchy.music.Follows.unfollow(listOf(a)) } } })
    }
    if (nr.bell) {
        val told = ranked(ui, nr.told.filter { fits(ui, it.artist, it.title) && nr.shown(it) && nr.inView(it) }, by = { it.artist }) { it.title }
        val kinds = mapOf("album" to "Album", "single" to "Single", "ep" to "EP")
        item {
            Section((if (nr.favView()) "FAVORITES' BELL" else "THE BELL") + if (told.isEmpty()) " · NOTHING NEW FOUND YET" else " · ${told.size} FOUND FOR YOU · NEWEST FIRST")
            if (told.isEmpty()) Empty("Nothing under the bell yet", "The app used to look once a day by itself and list what it found here. " +
                "Since 9.0 nothing is looked for by itself: New releases only looks when you press Refresh…, and the list stays as it is until then. ${TAP.cap()} the bell again for the tabs.")
            else Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) { Pill("Clear the bell", quiet = true) { nr.clearBell() } }
        }
        items(told.size, key = { "nrb-${nr.key(told[it])}-$it" }) { i ->
            val r = told[i]
            PlaylistRow(Album(r.link, r.title, "${r.artist} · ${kinds[r.type] ?: "Album"} · ${r.date}" + releaseWhere(r), r.cover), onLongClick = { menu(r.title, listOf(r), nr.key(r), r to r.artist) },
                checked = if (nr.selecting) nr.key(r) in nr.picked else null) { find(r) }
        }
        return
    }
    if (nr.kind == "artists") {
        val by = nr.listed().filter { fits(ui, it.artist, it.title) && nr.shown(it) && nr.inView(it) }.sortedByDescending { it.date }.groupBy { it.artist }.toList().let { l -> ranked(ui, l) { it.first } }
        item { Section("${by.size} ARTISTS WITH NEW MUSIC · $whenText") }
        items(by.size, key = { "nra-${by[it].first}" }) { i ->
            val (artist, rs) = by[i]
            val k = nr.artistKey(artist)
            PlaylistRow(Album(artist, artist, "${rs.size} new · latest ${rs[0].title} (${rs[0].date})", rs[0].cover),
                onLongClick = { menu(artist, rs, k, null to artist) },
                checked = if (nr.selecting) k in nr.picked else null) {
                if (nr.selecting) nr.toggle(k, null to artist)
                else ui.pages += Ui.Page.Artist(artist, Music.source.takeIf { it == "tidal" || it == "ytm" })
            }
        }
        return
    }
    val rows = ranked(ui, nr.listed().filter { (nr.kind == "all" || it.type == nr.kind) && fits(ui, it.artist, it.title) && nr.shown(it) && nr.inView(it) }, by = { it.artist }) { it.title }
    // Favorites with none yet: how to add one
    if (nr.favView() && nr.favorites().isEmpty()) item { Empty("No favorite artists yet", "Right-click (or hold) a release and pick " +
        "Add to favorite artists: Favorites then shows only theirs, with a bell of its own. Your whole list stays as it is.") }
    val name = mapOf("all" to "RELEASES", "album" to "ALBUMS", "single" to "SINGLES", "ep" to "EPS")[nr.kind] ?: ""
    val kindName = mapOf("album" to "Album", "single" to "Single", "ep" to "EP")
    item { Section("${rows.size} ${if (rows.size == 1) name.dropLast(1) else name} · $whenText · NEWEST FIRST") }
    if (rows.isEmpty()) item { Empty("None in this time", "Refresh… a longer time, or look at the other tabs.") }
    laidOutItems(rows, ui, key = { "nr-${rows[it].link}-${rows[it].title}-$it" }, names = { rows[it].title }, otherNames = listOf({ rows[it].artist }), row = { i ->
        val r = rows[i]
        PlaylistRow(Album(r.link, r.title, r.artist + (if (nr.kind == "all") " · ${kindName[r.type] ?: "Album"}" else "") + " · ${r.date}" + releaseWhere(r), r.cover), onLongClick = { menu(r.title, listOf(r), nr.key(r), r to r.artist) },
            checked = if (nr.selecting) nr.key(r) in nr.picked else null) { find(r) }
    }) { i, mod, compact ->
        val r = rows[i]
        val on = nr.selecting && nr.key(r) in nr.picked
        Tile(r.cover.ifEmpty { null }, r.title, r.artist, mod, compact, extra = r.date + releaseWhere(r), ico = Ico.DISC, lit = on,
            onLongClick = { menu(r.title, listOf(r), nr.key(r), r to r.artist) },
            over = { if (nr.selecting) Tick(on, Modifier.align(Alignment.TopEnd).padding(6.dp)) }) { find(r) }
    }
}

/** Discovery: the artists you're discovering, each with its discovery playlist (the songs to hear)
 *  and its discovered one (the ones heard to the end), to review. */
fun androidx.compose.foundation.lazy.LazyListScope.discoveryView(ui: Ui) {
    val open = ui.openMine?.let { Music.lists.get(it) }
    if (open != null) { minePlaylist(ui, open); return }
    Music.musicVersion
    val pairs = Music.discoveryLists()
    if (Music.discovering.isNotEmpty()) item { Section("FINDING SONGS…") }
    if (pairs.isEmpty()) {
        item { Empty("Discovery", "${LONG_PRESS.cap()} a song (or select one) and pick “Discovery playlist for…”, or open an artist and $TAP " +
            "Discovery playlist: every song of theirs you haven't got, album by album. The ones you hear to the end go to " +
            "“… discovered”, to download or let go.") }
        return
    }
    // Select (hold one, or Select): then tap to pick more, and delete (or download) them together, as in Playlists
    val picking = ui.pickingIn("discovery")
    val picked = ui.albumsPicked
    item(key = "disc-bar") {
        if (picking) PickBar(ui, "discovery playlists", listOf(
            "Delete…" to {
                val ids = picked.keys.toList()
                ui.confirm = ("Delete ${ids.size} discovery playlist${if (ids.size != 1) "s" else ""}? " +
                    ids.mapNotNull { Music.lists.get(it)?.name }.joinToString(", ") { "“$it”" } + ". The songs you have stay in your music.") to {
                    ids.forEach { Music.deletePlaylist(it) }; picked.clear(); ui.pickingAlbums = false }
            },
            "Download" to { Music.downloadPlaylists(picked.keys.toList()) },
            "Select all" to { pairs.forEach { (_, d, f) -> listOfNotNull(d, f).forEach { picked[it.id] = it.tracks } } },
        ))
        else Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) { Chip("Select", false) { ui.startPick("discovery") } }
    }
    val fit = pairs.filter { (artist, disc, found) -> fits(ui, artist, disc?.name.orEmpty(), found?.name.orEmpty()) }
    if (fit.isEmpty()) noneFound(ui)
    for ((artist, disc, found) in fit) {
        item(key = "dh-$artist") { Section(artist.uppercase()) }
        listOfNotNull(disc, found).forEach { pl ->
            item(key = "dp-${pl.id}") {
                val cover = pl.tracks.firstOrNull { it.thumb.isNotEmpty() || it.isFile }
                PlaylistRow(Album(pl.id, pl.name, (if (pl === disc) "Songs to hear" else "Heard to the end: open it to review them") +
                    " · ${pl.tracks.size}"), cover?.let { artModel(it) },
                    onLongClick = { if (picking) picked[pl.id] = pl.tracks else ui.startPick("discovery", pl.id, pl.tracks) },
                    checked = if (picking) pl.id in picked else null,
                    badge = org.omarchy.music.Sync.mark(pl), badgeOn = pl.synced == true) {
                    if (picking) { if (pl.id in picked) picked.remove(pl.id) else picked[pl.id] = pl.tracks } else ui.openMine = pl.id
                }
            }
        }
    }
}

/** Repeats: the songs you let play again with Repeat one (RepeatLoopRules), the most repeated first. */
fun androidx.compose.foundation.lazy.LazyListScope.repeatsView(ui: Ui) {
    val RR = org.omarchy.music.RepeatLoopRules
    org.omarchy.music.RepeatLoops.version   // read, so the list is made again when a song repeats
    TopArt.tick   // …and when a cover is found online
    org.omarchy.music.StatHides.version
    val periods = listOf("all" to ("All time" to 0), "year" to ("The last year" to 365), "month" to ("The last 30 days" to 30), "week" to ("The last 7 days" to 7))
    item {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            periods.forEach { (k, l) -> Chip(l.first, Music.repeatsPeriod == k) { Music.repeatsPeriod = k } }
            Chip("Collage…", false) { ui.collageFor = "repeats" }   // as on Most played: the covers in a grid, each with its repeats
        }
    }
    val days = periods.firstOrNull { it.first == Music.repeatsPeriod }?.second?.second ?: 0
    val since = org.omarchy.music.RepeatLoops.since(days)
    val saved = org.omarchy.music.RepeatLoops.all()
    val top = RR.top(saved, since)   // every song repeated in that time (it stopped at 200, and a song further down couldn't be found by searching)
    // The repeats your imported history and scrobbles show, and the two things said about repeats
    item {
        val RL = org.omarchy.music.RepeatLoops; val P = org.omarchy.music.Prefs
        var notes by remember { mutableStateOf(P.on(RL.NOTES, true)) }
        var nudge by remember { mutableStateOf(P.on(RL.NUDGE, true)) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(if (RL.historyBusy) "Looking through your history…" else "Look through my history again", false) { if (!RL.historyBusy) Music.bg({ RL.fromHistory() }) }
                Chip("Notes at milestones", notes) { notes = !notes; P.set(RL.NOTES, notes) }
                Chip("DJ offers a change after a long run", nudge) { nudge = !nudge; P.set(RL.NUDGE, nudge) }
            }
            Text(RL.historyText.ifEmpty { "What you played here before, your Last.fm scrobbles and your imported history are looked through by themselves (after an import, or when Last.fm is connected) for a song played again the moment it ended, and what is found is kept. Nothing recorded that Repeat one was on, so those are a good guess; from now on every repeat is counted as it happens" },
                style = T.sub, modifier = Modifier.padding(top = 4.dp))
        }
    }
    if (top.isEmpty()) item { Empty(if (days == 0) "No repeats yet" else "No repeats in this time",
        "Put Repeat one on (the repeat button, twice) and let a song play again: each time it starts over by itself is counted here. " +
        "Only Repeat one counts, and they are counted from this version on.") }
    else {
        // your own copy of a song the history named
        // Your copy of each song as it is today. A song counted here is kept as it was on the day (the stream it was
        // then, or a file where it was then); once it is downloaded, moved or tagged again that is no longer a song of
        // yours, and it showed with no cover and as not on this device though its name matched your file exactly.
        // A song that isn't yours has no picture here (a history gives none): its cover is looked up, as on Most played.
        // (one you hid from the stats lists isn't shown: by the name it has here, or the one your file of it has)
        val rows = top.filter { !org.omarchy.music.StatHides.song(it.first.track) }
            .mapIndexed { i, p -> TopArt.withCover(Music.mineOf(p.first.track)) to RR.line(i + 1, p.second, p.first.best) }
            .filter { !org.omarchy.music.StatHides.song(it.first) }
        item {
            Section(RR.summary(saved.songs.values.count { RR.count(it, since) > 0 }, RR.total(saved, since)).uppercase())
            LaunchedEffect(top.size, Music.repeatsPeriod, Music.musicVersion) { TopArt.lookUp { rows.map { it.first } } }
        }
        val lines = rows.associate { it.first.id to it.second }
        tracks(rows.map { it.first }, ui, "repeats") { t -> lines[t.id] ?: "" }
    }
}

/** Milestones: which ones show (all, songs or artists) and in what order (newest first, or biggest first). */
private var milestonesShow by mutableStateOf("all")
private var milestonesBiggest by mutableStateOf(false)

/** Milestones (Statistics): every milestone you've reached, a song or an artist getting to 100, 250, 500, 1,000…
 *  plays, each dated by the play that got it there (Most played shows the last month's five). Songs, artists or both;
 *  newest first (by year) or biggest first (by how many plays). A song of yours plays when tapped; an artist opens. */
fun androidx.compose.foundation.lazy.LazyListScope.milestonesView(ui: Ui) {
    val all = org.omarchy.music.Stats.shownMilestones()   // (less what you hid from your stats)
    item {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("All", milestonesShow == "all") { milestonesShow = "all" }
            Chip("Songs", milestonesShow == "songs") { milestonesShow = "songs" }
            Chip("Artists", milestonesShow == "artists") { milestonesShow = "artists" }
            Spacer(Modifier.width(8.dp))
            Chip("Newest first", !milestonesBiggest) { milestonesBiggest = false }
            Chip("Biggest first", milestonesBiggest) { milestonesBiggest = true }
        }
    }
    if (all.isEmpty()) { item { Empty("No milestones yet", "A song or an artist reaching 100 plays is the first. They're counted from your stats " +
        "(Last.fm and your imported history) and the plays here, as Most played is.") }; return }
    val rows = all.filter { when (milestonesShow) { "songs" -> it.what == "song"; "artists" -> it.what == "artist"; else -> true } }
        .sortedWith(if (milestonesBiggest) compareBy({ -it.plays }, { -it.at }) else compareBy({ -it.at }, { -it.plays }))
    item {
        val songs = all.count { it.what == "song" }; val artists = all.size - songs
        val top = all.maxWithOrNull(compareBy({ it.plays }, { it.what == "artist" }))
        Text("%,d milestones: %,d for songs, %,d for artists".format(all.size, songs, artists) +
            (top?.let { ". The biggest: %,d plays of %s".format(it.plays, if (it.what == "song") "“${it.name}”" else it.name) } ?: "") +
            ". Each is dated by the play that got it there; one from plays with no date (an all-time count from an import) is undated.",
            style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    }
    if (rows.isEmpty()) { item { Empty("None of these yet", "Try All.") }; return }
    val fit = rows.filter { fits(ui, it.name, it.artist) }
    if (fit.isEmpty()) noneFound(ui)
    // In sections: each year (newest first), or each number of plays (biggest first)
    val zone = java.time.ZoneId.systemDefault()
    var head = ""
    for (m in fit) {
        val h = if (milestonesBiggest) "%,d PLAYS".format(m.plays) else if (m.at <= 0) "UNDATED" else java.time.Instant.ofEpochSecond(m.at).atZone(zone).year.toString()
        if (h != head) { head = h; item { Section(h) } }
        item { MilestoneRow(ui, m) }
    }
}

/** One milestone: ✦, how many plays of what, and when. */
@Composable
private fun MilestoneRow(ui: Ui, m: org.omarchy.music.Stats.Milestone) {
    val song = m.what == "song"
    val day = if (m.at <= 0) "undated" else java.time.Instant.ofEpochSecond(m.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))
    Row(Modifier.fillMaxWidth().clickable {
            if (song) {
                val mine = Music.mineOf(Track("", title = m.name, artist = m.artist))
                if (mine.isFile) Music.playList(listOf(mine)) else Music.toast("“${m.name}” isn't on this device")
            } else ui.pages += Ui.Page.Artist(m.name, null)
        }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("✦", style = T.title.copy(color = C.accent), modifier = Modifier.padding(end = 12.dp))
        Column(Modifier.weight(1f)) {
            Text("%,d plays · %s".format(m.plays, if (song) m.name else m.name), style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((if (song) (m.artist.ifEmpty { "Song" }) else "Artist") + " · " + day, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Remembered merges: every merge the app keeps (one name's plays counted as another song's, or put on another
 *  album), each with the plays it carries. All are left as they are until ticked; the ticked ones are taken away and
 *  their plays counted where they were before. */
private fun androidx.compose.foundation.lazy.LazyListScope.mergeNotesView(ui: Ui) {
    val S = org.omarchy.music.StrayPlays
    val N = org.omarchy.music.MergeNotes
    val every = S.notes()
    val notes = every.filter { n -> fits(ui, S.noteNames?.get(n.key)?.first ?: N.fromName(n), N.toName(n)) }   // (what the search leaves)
    val ticked = every.count { S.noteTicks[it.key] == true }
    item {
        Text("Every merge the app remembers: plays under one name counted as another song's (from Duplicates, This is a song of mine…, or a song you renamed), " +
            "or put on another album. Each one is left as it is unless you tick it. Removing a merge takes nothing away from your plays: " +
            "the plays under the merged name are counted on their own again, as they were before, on this $DEVICE and (after a sync) on your other one. " +
            "It shows up in Duplicates again afterwards, to merge differently or to mark Not the same.",
            style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Chip("‹  Back", false) { S.notesOn = false }
            if (notes.isNotEmpty()) {
                val allIn = notes.all { S.noteTicks[it.key] == true }
                Chip(if (allIn) "Deselect all" else "Select all", allIn) { if (allIn) notes.forEach { S.noteTicks.remove(it.key) } else notes.forEach { S.noteTicks[it.key] = true } }
            }
            if (ticked > 0) Pill("Remove $ticked and return their plays") { S.removeNotes() }
        }
    }
    if (notes.isEmpty() && every.isNotEmpty()) { noneFound(ui); return }
    if (notes.isEmpty()) { item { Empty("No merges remembered", "Nothing is merged: every play is counted under the name it came with.") }; return }
    item { Section("%,d REMEMBERED · TICK THE ONES TO REMOVE, THE REST STAY AS THEY ARE".format(notes.size)) }
    val names = S.noteNames
    items(notes.size, key = { "note-" + notes[it].key }) { i ->
        val n = notes[i]; val on = S.noteTicks[n.key] == true
        val known = names?.get(n.key)
        Row(Modifier.fillMaxWidth().clickable { S.noteTicks[n.key] = !on }.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(on, { S.noteTicks[n.key] = it })
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(known?.first ?: N.fromName(n), style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("merges into " + N.toName(n) + (when { known != null -> " · %,d play%s".format(known.second, if (known.second != 1) "s" else ""); names != null -> " · no plays under this name now"; else -> "" }),
                    style = T.sub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(if (on) "Remove: its plays go back" else "Leave the same", style = T.sub.copy(color = if (on) C.red else C.muted))
            }
        }
    }
}

/** Plays not in your music: the counted songs that are none of yours (not a file, a download or in a playlist), and
 *  Duplicates: the ones that may be a song of yours under another name, to merge or to leave. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun androidx.compose.foundation.lazy.LazyListScope.strayPlaysView(ui: Ui) {
    val S = org.omarchy.music.StrayPlays
    Music.musicVersion; Music.savedVersion; org.omarchy.music.StatHides.version; org.omarchy.music.ScanIgnore.version
    if (S.notesOn) { mergeNotesView(ui); return }
    val rows = runCatching { org.omarchy.music.MostPlayed.strays() }.getOrDefault(emptyList())
        .filter { s -> s.counts.none { org.omarchy.music.StatHides.play(it.title, it.artist, it.album) } }
    item {
        Text("Every play your stats know of (Last.fm and each history you imported) that is counted for no song of yours: " +
            "not a file or download on this $DEVICE, and not in a playlist. Most played lists your songs and this lists the songs you haven't got: " +
            "no song is in both, and no play is counted twice. Duplicates looks for the ones that may be a song of yours under another name or on another album, " +
            "so you can merge them and get its true count. Nothing is ever merged by itself: Duplicates only shows what it found, " +
            "nothing is picked for you, and only the ones you pick are merged. No play is deleted by a merge, and the last one can be undone.",
            style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Chip("‹  Back to the list", false) { S.dupesOn = false }
            if (S.dupesOn && S.picks.isNotEmpty()) Pill("Merge ${S.picks.size} picked") { S.merge() }
            S.lastMerged.let { n -> if (S.dupesOn && n > 0 && S.picks.isEmpty()) Pill("Undo last merge ($n)", quiet = true) { S.undo() } }
            // The ones put away (Not the same): looked through, one shown again without the rest; or all of them
            if (S.dupesOn && org.omarchy.music.ScanIgnore.count(S.SCAN) > 0) {
                var see by remember { mutableStateOf(false) }
                Pill("Hidden (%,d)…".format(org.omarchy.music.ScanIgnore.count(S.SCAN)), quiet = true) { see = true }
                Pill("Show all again", quiet = true) { org.omarchy.music.ScanIgnore.clear(S.SCAN); S.look() }
                if (see) {
                    val names = remember { runCatching { org.omarchy.music.MostPlayed.strays() }.getOrDefault(emptyList()).associate { st ->
                        S.key(st) to st.counts.first().let { c -> "${c.title} · ${c.artist}" + (if (c.album.isNotBlank()) " · counted on ${c.album}" else "") + " · %,d plays".format(st.track.plays) } } }
                    ScanHiddenDialog(S.SCAN, { names[it] }, { S.look() }) { see = false }
                }
            }
            if (S.dupesOn) Pill("Remembered merges", quiet = true) { S.openNotes() }
        }
        // A merge's recount is in: look again, so what merged leaves and what didn't says why
        androidx.compose.runtime.LaunchedEffect(Music.musicVersion, org.omarchy.music.Stats.counting) { if (S.stale()) S.look() }
    }
    if (org.omarchy.music.Stats.songs.isEmpty()) { item { Empty("No plays counted yet", "Connect Last.fm or import a history (Settings › Last.fm & your stats), and the plays of songs you haven't got show up here.") }; return }
    val found = S.dupes
    if (found == null || S.looking) { item { Section("LOOKING THROUGH YOUR PLAYS…") }; return }
    // (what is still here: a song merged since has left the list, one marked Not the same isn't asked again)
    val here = rows.mapTo(HashSet()) { S.key(it) }
    val every = found.filter { S.key(it.stray) in here && !S.hidden(it.stray) }
    val shown = every.filter { r -> r.stray.counts.any { fits(ui, it.title, it.artist, it.album) } || r.found.any { trackFits(ui, it.first) } }
    if (shown.isEmpty() && every.isNotEmpty()) { noneFound(ui); return }
    if (shown.isEmpty()) { item { Empty("No duplicates found", "None of these plays looks like a song of yours under another name. " +
        "For one the search can't tell (a song you renamed entirely), $LONG_PRESS it in the list and pick This is a song of mine….") }; return }
    item { Section("%,d MAY BE A SONG OF YOURS · OPEN A GROUP, PICK THE SONG TO MERGE INTO, THEN MERGE".format(shown.size)) }
    // Merged, and still here: each says why under its name, and they can all be put away at once
    val wont = shown.count { S.stuck[S.key(it.stray)] != null }
    if (wont > 0) item(key = "stray-stuck") {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("%,d of these %s merged before and %s still here. Each says why under its name (open its group).".format(wont, if (wont == 1) "was" else "were", if (wont == 1) "is" else "are"), style = T.sub.copy(color = C.accent))
            Row(Modifier.padding(top = 6.dp)) { Pill("Hide the %,d that won't merge".format(wont), quiet = true) { S.hideStuck() } }
        }
    }
    // One drop-down for each kind of duplicate (why it was found), closed until tapped, with how many it holds
    val DR = org.omarchy.music.StrayPlayRules
    for (why in listOf(DR.APART, DR.WRITTEN, DR.SIMILAR)) {
        val list = shown.filter { it.found.first().second == why }
        if (list.isEmpty()) continue
        val open = S.open[why] == true
        item(key = "stray-fold-$why") { ArtistFold(why, "%,d".format(list.size), open) { S.open[why] = !open } }
        if (!open) continue
        // Select all to merge: every row of this group picked at once (its first, surest song), nothing merged yet:
        // Merge is still yours to tap, after unpicking (or Not the same) the few that are wrong
        item(key = "stray-all-$why") {
            val allIn = list.all { S.picks[S.key(it.stray)] != null }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Chip(if (allIn) "Deselect all" else "Select all to merge (%,d)".format(list.size), allIn) {
                    if (allIn) list.forEach { S.picks.remove(S.key(it.stray)) }
                    else list.forEach { r -> val k = S.key(r.stray); if (S.picks[k] == null) S.picks[k] = r.found.first().first.id }
                }
            }
        }
        items(list.size, key = { "stray-" + S.key(list[it].stray) }) { i ->
        val r = list[i]; val c = r.stray.counts.first(); val k = S.key(r.stray)
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("${c.title} — ${c.artist}", style = T.title)
            val from = listOfNotNull("Last.fm %,d".format(r.stray.counts.sumOf { it.lastfm }).takeIf { r.stray.counts.any { it.lastfm > 0 } },
                "Spotify %,d".format(r.stray.counts.sumOf { it.spotify }).takeIf { r.stray.counts.any { it.spotify > 0 } },
                "Apple Music %,d".format(r.stray.counts.sumOf { it.apple }).takeIf { r.stray.counts.any { it.apple > 0 } },
                "other imports %,d".format(r.stray.counts.sumOf { it.deezer }).takeIf { r.stray.counts.any { it.deezer > 0 } },
                "here %,d".format(r.stray.counts.sumOf { it.here }).takeIf { r.stray.counts.any { it.here > 0 } })
            Text(listOfNotNull(c.album.takeIf { it.isNotBlank() }, "%,d play${if (r.stray.track.plays != 1) "s" else ""}".format(r.stray.track.plays),
                from.joinToString(", ").takeIf { it.isNotEmpty() }).joinToString(" · "), style = T.sub)
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                r.found.forEach { (m, _, plays) ->
                    Chip("Merge into ${m.title} — ${m.artist}" + (if (m.album.isNotBlank()) " · on ${m.album}" else "") +   // (the album had its own brackets round it: "(Origins (Deluxe Edition))")
                        " · %,d now + these %,d = %,d".format(plays, r.stray.track.plays, plays + r.stray.track.plays),
                        S.picks[k] == m.id) { if (S.picks[k] == m.id) S.picks.remove(k) else S.picks[k] = m.id }
                }
                Chip("Not the same", false) { S.notTheSame(r.stray) }
            }
            S.stuck[k]?.let { Text(it, style = T.sub.copy(color = C.accent), modifier = Modifier.padding(bottom = 2.dp)) }
            Text(r.found.first().second + ". These plays are not in your song's count now: each play is in your history once and counted for one song only.", style = T.sub)
        }
        }
    }
}

/** Unplayed and neglected: the songs of yours you have never played, and the ones you haven't played in a long time
 *  (RestedRules; the counts and times are your stats' and the plays here). */
fun androidx.compose.foundation.lazy.LazyListScope.neglectedView(ui: Ui) {
    val N = org.omarchy.music.Neglected; val RR = org.omarchy.music.RestedRules
    org.omarchy.music.StatHides.version
    item {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Never played", N.show == "unplayed") { N.show = "unplayed" }
            RR.SPANS.forEach { (k, l, _) -> Chip("Not in ${l.replaceFirstChar { it.lowercase() }}", N.show == k) { N.show = k } }
        }
    }
    val all = N.rowsNow()
    if (all == null) { item { Section("ADDING UP YOUR PLAYS…") }; return }
    val nowS = System.currentTimeMillis() / 1000
    val found = N.shown(all, N.show, nowS).filter { !org.omarchy.music.StatHides.song(it.track) }
    val left = FavShown.only("neglected", found.map { it.track }).let { l -> if (l.size == found.size) null else l.mapTo(HashSet()) { it.id } }   // Show
    val rows = if (left == null) found else found.filter { it.track.id in left }
    val never = N.show == "unplayed"
    item {
        Text("Counted from your stats (Last.fm and your imported history) and the plays here: a song you played somewhere else that your stats know of isn't unplayed. " +
            "A song with plays but no date (an all-time count from an import) is in neither list. Settings › Playback › Shuffle › Unheard and neglected makes every shuffle out of these.",
            style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
        if (rows.isNotEmpty()) Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Play") { Music.playList(rows.map { it.track }) }
            Pill("Shuffle", quiet = true) { Music.playList(rows.map { it.track }, shuffled = true) }
        }
    }
    if (found.isNotEmpty()) item { Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FavMenu("neglected", without = setOf(org.omarchy.music.FavShownRules.STALE)); SelectAll(ui, rows.map { it.track }) } }
    if (rows.isEmpty() && found.isNotEmpty()) { favNone("neglected", rows); return }
    if (rows.isEmpty()) { item { Empty(if (never) "Nothing unplayed" else "Nothing neglected that long",
        if (never) "Every song of yours has been played at least once." else "No song of yours has gone that long without a play. Try a shorter time.") }; return }
    val span = RR.SPANS.firstOrNull { it.first == N.show }?.second?.uppercase().orEmpty()
    item { Section(if (never) "%,d OF YOUR %,d SONGS NEVER PLAYED".format(rows.size, all.size)
        else "%,d OF YOUR %,d SONGS NOT PLAYED IN $span · LONGEST AGO FIRST".format(rows.size, all.size)) }
    val lines = rows.associate { it.track.id to RR.line(it.plays, it.last, nowS) }
    tracks(rows.map { it.track }, ui, "neglected") { t -> lines[t.id] ?: "" }
}

/** Repeat: your top 50 of the last week, 100 of the month, 200 of the year. */
fun androidx.compose.foundation.lazy.LazyListScope.repeatView(ui: Ui) {
    item {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("week" to "Week · top 50", "month" to "Month · top 100", "year" to "Year · top 200").forEach { (k, l) ->
                Chip(l, Music.repeatPeriod == k) { Music.repeatPeriod = k }
            }
        }
    }
    val chart = org.omarchy.music.Repeat.chart(Music.repeatPeriod)
    when {
        chart == null -> item { Section("ADDING UP YOUR PLAYS…") }
        chart.isEmpty() -> item { Empty("Nothing played in this time yet", "Play some songs (or connect Last.fm, or import your Spotify or Apple Music history in Settings) and your charts show up here.") }
        else -> {
            val days = org.omarchy.music.Repeat.PERIODS[Music.repeatPeriod]?.first ?: 7
            item { Section("YOUR TOP ${chart.size} · THE LAST $days DAYS") }
            val rank = chart.withIndex().associate { (i, t) -> t.id to i + 1 }
            item { Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { FavMenu("repeat"); SelectAll(ui, FavShown.only("repeat", chart)) } }
            tracks(chart, ui, "repeat", fav = "repeat") { t -> "#${rank[t.id] ?: ""} · ${t.plays} play${if (t.plays != 1) "s" else ""}" }
        }
    }
}

/** Where a new release plays from, after its date: " · Tidal", " · YouTube Music", " · Deezer only: can't play yet", or
 *  nothing before it's been looked up. Read in Compose: it shows as soon as it's known. */
internal fun releaseWhere(r: org.omarchy.music.NewReleases.Release): String {
    org.omarchy.music.ReleaseLookup.version
    return org.omarchy.music.ReleaseLookup.whereLabel(r).let { if (it.isEmpty()) "" else " · $it" }
}
