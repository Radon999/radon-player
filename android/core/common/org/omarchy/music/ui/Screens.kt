package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import kotlinx.coroutines.launch
import androidx.compose.material3.DropdownMenuItem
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
import org.omarchy.music.Album
import org.omarchy.music.Dj
import org.omarchy.music.FolderItem
import org.omarchy.music.LastFm
import org.omarchy.music.SpotifyHistory
import org.omarchy.music.Stats
import org.omarchy.music.Music
import org.omarchy.music.SOURCES
import org.omarchy.music.Track
import org.omarchy.music.fmtTotal
import org.omarchy.music.norm

@Composable
fun LibraryTab(ui: Ui) {
    val key = Music.source
    Music.accountsVersion
    val src = Music.sources[key]
    val loaded = ui.playlistsBySource.firstOrNull { it.first == key }
    LaunchedEffect(key, src?.signedIn) {
        if (src != null && src.signedIn && loaded == null) {
            ui.playlistsBySource += key to null
            Music.bg({ src.myPlaylists() }) { res, err ->
                ui.playlistsBySource.removeAll { it.first == key }
                ui.playlistsBySource += key to (res ?: emptyList())
                if (err != null) Music.toast("Couldn't load your ${SOURCES[key]} playlists: ${err.message?.take(80)}")
            }
        }
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        val open = ui.openList
        when {
            src == null -> item {
                val err = Music.sourceErrors[key]
                if (err != null) Empty("${SOURCES[key]} isn't available", err.take(140))
                else Empty("Not signed in", "Open the Settings (⚙) to sign in to ${SOURCES[key]}.")
                ActionRow("Open Settings  ›") { ui.openSettings() }
            }
            !src.signedIn -> item {
                Empty("Not signed in", src.hint + if (key == org.omarchy.music.SoundCloud.KEY) "\n\n${org.omarchy.music.SoundCloud.APART}." else "")
                ActionRow("Connect ${SOURCES[key]}  ›") { ui.openSettings("Accounts") }
            }
            open == null && ui.openFolder != null && Music.playlistFolders.get(ui.openFolder!!) != null ->
                folderView(ui, Music.playlistFolders.get(ui.openFolder!!)!!)
            open != null -> {
                item { BackRow(open.first.title) { ui.openList = null } }
                val tracks = open.second?.let { Music.sortedPlaylist(it, open.first.id) }
                if (tracks == null) item { Section("LOADING…") }
                else {
                    item { ListActions(FavShown.only(playlistFavKey(open.first.id), tracks), extra = if (key == org.omarchy.music.SoundCloud.KEY) emptyList()
                        else listOf("Import to my playlists" to { Music.importServicePlaylist(key, open.first) }),
                        onDj = { ui.djFrom(Dj.From("songs", name = open.first.title, songs = tracks)) },
                pin = org.omarchy.music.Pin("service", open.first.id, open.first.title, open.first.sub, open.first.thumb, key)) }
                    if (tracks.isNotEmpty()) item { PlaylistSortRow(open.first.id, ui, tracks) }
                    tracks(tracks, ui, "list", fav = playlistFavKey(open.first.id))
                }
            }
            loaded?.second == null -> item { Empty("Loading your library…") }
            else -> {
                if (key == org.omarchy.music.SoundCloud.KEY) item { Text(org.omarchy.music.SoundCloud.APART + ".", style = T.sub,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                else item { SyncLine() }
                if (LastFmOn()) item { ActionRow("✦  Your ${org.omarchy.music.Wrapped.year()} Wrapped  ›") { ui.sheet = "wrapped" } }
                val lists = loaded.second!!
                item { ActionRow("＋  New folder") { ui.askName = Triple("New folder", "") { n -> Music.newFolder(n) } } }
                if (lists.isNotEmpty() && key != org.omarchy.music.SoundCloud.KEY) item { ActionRow("⇩  Import all ${lists.size} into my playlists") {
                    ui.confirm = ("Import all ${lists.size} of your ${SOURCES[key]} playlists into your playlists here? Their songs stream " +
                        "until you download them: $LONG_PRESS a playlist in Music › Playlists and pick Download. Playlists imported " +
                        "before get just their new songs.") to { Music.importAllServicePlaylists(key, lists) }
                } }
                folderRows(ui)
                if (lists.isEmpty()) item { Section("NO PLAYLISTS YET") }
                else if (Music.playlistFolders.items.isNotEmpty()) item { Section("${SOURCES[key]?.uppercase()} PLAYLISTS") }
                val shown = org.omarchy.music.YourPlaylists.outsideFolders(lists, key).filter { fits(ui, it.title, it.sub) }.let { l -> ranked(ui, l, by = { it.sub }) { it.title } }   // one in a folder shows there only
                fun openPl(pl: Album) {
                    ui.openList = pl to null
                    Music.bg({ src.playlist(pl.id) }) { res, err ->
                        if (ui.openList?.first == pl) ui.openList = pl to (res ?: emptyList())
                        if (err != null) Music.toast("Couldn't open it: ${err.message?.take(80)}")
                    }
                }
                fun menu(pl: Album) {
                    ui.choices = pl.title to (if (key == org.omarchy.music.SoundCloud.KEY) listOf(pinChoice(org.omarchy.music.Pin("service", pl.id, pl.title, pl.sub, pl.thumb, key)))
                        else listOf(pinChoice(org.omarchy.music.Pin("service", pl.id, pl.title, pl.sub, pl.thumb, key)),
                        "Import to my playlists" to { Music.importServicePlaylist(key, pl) },
                        "Put in a folder…" to { ui.folderFor = FolderItem.service(pl, key) }))
                }
                laidOutItems(shown, ui, key = { "sp-" + shown[it].id + "#" + it }, names = { shown[it].title }, row = { i ->
                    PlaylistRow(shown[i], onLongClick = { menu(shown[i]) }) { openPl(shown[i]) }
                }) { i, mod, compact ->
                    val pl = shown[i]
                    Tile(pl.thumb.ifEmpty { null }, pl.title, pl.sub, mod, compact, ico = Ico.PLAYLIST, onLongClick = { menu(pl) }) { openPl(pl) }
                }
            }
        }
    }
}

private fun LastFmOn() = org.omarchy.music.LastFm.connected

@Composable
fun SyncLine() {
    Music.savedVersion
    val text = when {
        !Music.tidal.connected -> "Connect Tidal to play everything in FLAC  ›"
        Music.syncTracks.isEmpty() -> if (Music.syncing) "FLAC · reading your playlists…" else "FLAC · Tidal connected"
        else -> {
            val tr = Music.syncTracks
            val flac = tr.count { Music.lib.isFlac(it.id) }
            "FLAC · $flac of ${tr.size} songs saved" + if (Music.syncing) " · downloading…" else ""
        }
    }
    Text(text, style = T.sub.copy(color = C.accent), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
}

@Composable
fun ListActions(tracks: List<Track>, extra: List<Pair<String, () -> Unit>> = emptyList(), onDj: (() -> Unit)? = null, pin: org.omarchy.music.Pin? = null) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tracks.isNotEmpty()) {
            Pill("Play") { Music.playList(tracks) }
            Pill("Shuffle") { Music.playList(tracks, shuffled = true) }
            // (the DJ always plays from your whole library: Music › DJ)
            if (tracks.any { !it.isFile && !Music.lib.has(it.id) }) Pill("Download", quiet = true) { Music.download(tracks) }
        }
        if (pin != null) PinPill(pin)
        extra.forEach { (label, act) -> Pill(label, quiet = true, onClick = act) }
    }
    if (tracks.isNotEmpty()) Text("${tracks.size} songs · ${fmtTotal(tracks)}" +
        if (Music.downloadNote.isNotEmpty() && downloadingIds().let { ids -> ids.isNotEmpty() && tracks.any { it.id in ids } }) " · ${Music.downloadNote}" else "",
        style = T.section, modifier = Modifier.padding(start = 12.dp, bottom = 4.dp))
}

@Composable
fun MusicTab(ui: Ui) {
    val access = rememberMusicAccess()
    val granted = access.granted
    var choosing by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf("") }
    if (choosing) FolderBrowser { choosing = false }
    LaunchedEffect(Unit) { if (granted) Music.rescanSoon() }
    LaunchedEffect(ui.musicView, Music.accountsVersion, SpotifyHistory.count, org.omarchy.music.OtherPlays.count, org.omarchy.music.YouTubeHistory.count, org.omarchy.music.TidalHistory.count) { if (ui.musicView in STAT_LISTS) { org.omarchy.music.MostPlayed.enter(ui.musicView); Stats.refresh() } }
    // Smart playlists: their songs worked out again (in the background) as your music, moods and formats change.
    LaunchedEffect(ui.musicView, Music.musicVersion, org.omarchy.music.Moods.version, org.omarchy.music.FlacDepths.version) {
        if (ui.musicView == "smartlists") org.omarchy.music.SmartLists.refresh() }
    // Mood lists: the ones never made are made once, as the tab opens (a mood with no songs yet is tried again next time).
    LaunchedEffect(ui.musicView) { if (ui.musicView == "moodlists") org.omarchy.music.MoodLists.makeMissing() }
    val importer = rememberOpenFile { uri -> if (uri != null) Music.importPlaylist(uri) }
    Music.musicVersion
    Music.savedVersion
    // My music, Favorites, Not favorited and Recently played: songs, as their Sort menu says.
    val songView = ui.musicView in setOf("all", "favorites", "unfavorited", "recent", "later", "theirs")
    // Other device's songs: what it has that this device hasn't (worked out from all of both libraries, so kept until
    // your music changes or a Sync brings a new list)
    val theirsList = if (ui.musicView == "theirs") remember(Music.musicVersion, Music.savedVersion, org.omarchy.music.LibraryMatch.at) {
        runCatching { org.omarchy.music.LibraryMatch.missing() }.getOrDefault(emptyList()) } else emptyList()
    val songTab = "music-" + ui.musicView
    val songOpts = org.omarchy.music.songSorts(withOrder = ui.musicView != "all")
    val songSort = sortNow(songTab, songOpts, if (ui.musicView == "all") Music.musicSort.takeIf { it in songOpts } ?: "title" else "order")
    // (9.2.2: put together when your music changes, not again at every redraw of the page)
    val yoursNow = if (ui.musicView == "all") runCatching { Music.mySongs() }.getOrDefault(emptyList()) else emptyList()
    val streamsNow = if (ui.musicView == "all") runCatching { org.omarchy.music.StreamLibrary.songs() }.getOrDefault(emptyList()) else emptyList()
    val allOf = remember(yoursNow, streamsNow) { yoursNow + streamsNow }
    val recentOf = if (ui.musicView != "recent") emptyList() else remember(Music.musicVersion, Music.savedVersion, TopArt.tick) {
        runCatching { Music.plays.recent().map { TopArt.withCover(Music.mineOf(it)) } }.getOrDefault(emptyList()) }
    val notFavs = if (ui.musicView != "unfavorited") emptyList() else remember(Music.musicVersion, Music.savedVersion, Music.favorites.size) {
        runCatching { Music.mySongs().filter { !Music.favorites.has(it) }.sortedBy { norm(it.title) } }.getOrDefault(emptyList()) }
    val songBase = if (!songView) emptyList() else runCatching { when (ui.musicView) {
        // (9.0.3, the owner's) with every streamed song of your library: in your playlists, your favorites, or added
        "all" -> allOf
        "recent" -> recentOf   // your own files first
        "favorites" -> Music.favorites.tracks()
        "later" -> org.omarchy.music.ListenLater.tracks().map { TopArt.withCover(Music.mineOf(it)) }   // (your own copy of each one you have since got)
        "theirs" -> theirsList
        else -> notFavs
    } }.getOrDefault(emptyList())
    // Recently played and Listen later: the covers of songs that aren't yours and came with none, looked up online
    if (ui.musicView == "recent" || ui.musicView == "later") {
        TopArt.tick
        LaunchedEffect(ui.musicView, songBase.size) { TopArt.lookUp { songBase } }
    }
    val songShown = favShown(songTab, songBase)   // Show
    // (9.0.5: Show on Favorites and Not favorited too, without the kinds every song there is, or none)
    val songNot = if (ui.musicView in setOf("favorites", "unfavorited")) setOf(org.omarchy.music.FavShownRules.FAV, org.omarchy.music.FavShownRules.NOT) else emptySet()
    val songSorted = rememberSorted(songShown, songSort) { d -> org.omarchy.music.sortTracks(songShown, songSort, d) }
    Column(Modifier.fillMaxSize()) {
        // Which of these is shown is picked from the library's list (Main.kt's categories).
        val state = rememberPlaceState(if (ui.musicView != "strays") "" else org.omarchy.music.StrayPlays.let { if (it.notesOn) ":notes" else if (it.dupesOn) ":dupes" else "" })
        // Most played, Plays not in your music and All plays: the covers of the songs that aren't yours and have none,
        // looked up online (Deezer, your service, Last.fm, iTunes, then Genius) from where the list is scrolled to, a
        // few hundred at a time, and kept. Scrolling on looks up the next ones.
        if (ui.musicView in STAT_LISTS) {
            val sort = sortNow("music-" + ui.musicView, TOP_SORTS, "plays")
            val at = remember(state) { androidx.compose.runtime.derivedStateOf { state.firstVisibleItemIndex / 40 } }.value
            LaunchedEffect(ui.musicView, Music.topPeriod, Music.topKind, sort, at, org.omarchy.music.Stats.songs, org.omarchy.music.RadonPlays.made) {
                if (Music.topKind != "songs" && ui.musicView != "strays") return@LaunchedEffect
                kotlinx.coroutines.delay(700)   // (not for rows only scrolled past)
                TopArt.lookUp { org.omarchy.music.MostPlayed.sortedNow(org.omarchy.music.MostPlayed.songsFor(ui.musicView, Music.topPeriod), sort)
                    .drop((at * 40 - 12).coerceAtLeast(0)).take(400) }
            }
        }
        // (9.0, the owner's) the DJ's first set is made ahead only while its screen is open
        if (ui.musicView == "dj") androidx.compose.runtime.DisposableEffect(Unit) {
            org.omarchy.music.DjDirector.djScreenShown(true)
            onDispose { org.omarchy.music.DjDirector.djScreenShown(false) }
        }
        LazyColumn(Modifier.fillMaxSize(), state = state) {
            TopArt.tick   // (a cover found online: the rows are drawn again with it)
            Music.musicVersion   // read here too: the list is built apart from the screen, and must follow a scan
            if (ui.musicView == "skips") Music.skipsVersion   // (a skip counted: only Skips is worked out again)
            org.omarchy.music.StatHides.version   // …and something hidden from the stats lists, or shown again
            Music.savedVersion
            if (!granted && ui.musicView == "all") item {
                ActionRow("Allow access to the music on this $DEVICE  ›") { access.ask() }
            } else if (ui.musicView == "all") item {
                val from = if (Music.folders.isEmpty()) "no folders" else Music.folders.joinToString { it.trimEnd('/') }
                ActionRow("From $from  ·  Choose folders  ›") { choosing = true }
            }
            // Most played, Plays not in your music and All plays are one kind of list (topLike): the same chips, periods,
            // Sort, Collage… and Share card…, each over its own songs. Plays not in your music › Duplicates is its own screen.
            val topLike = ui.musicView in STAT_LISTS
            val ownPlays = ui.musicView == org.omarchy.music.RadonPlays.VIEW   // (9.2.4) Radon Player History: this app's own count
            val topKinds = ui.musicView != "strays" && topLike   // Albums, Artists, the times and Moods (they count every play)
            val topSort = if (topLike) sortNow("music-" + ui.musicView, TOP_SORTS, "plays") else "plays"
            when (if (ui.musicView == "strays" && !org.omarchy.music.StrayPlays.dupesOn) "strays-list" else ui.musicView) {
                "playlists" -> myPlaylists(ui) { importer.launch(arrayOf("*/*")) }
                "smartlists" -> smartPlaylists(ui)
                "moodlists" -> moodLists(ui)
                "dj" -> djView(ui, ask) { ask = it }
                "dupes" -> dupesView(ui)
                "twice" -> twiceView(ui)
                "notcopy" -> notCopyView(ui)
                "pinned" -> pinnedView(ui)
                "followed" -> followedView(ui)
                "newreleases" -> newReleasesView(ui)
                "discovery" -> discoveryView(ui)
                "repeat" -> repeatView(ui)
                "repeats" -> repeatsView(ui)
                "neglected" -> neglectedView(ui)
                "strays" -> strayPlaysView(ui)
                "milestones" -> milestonesView(ui)
                "taste" -> tasteView(ui)
                "moodqueue" -> moodQueueView(ui)
                "versionqueue" -> versionQueueView(ui)
                "lyricsqueue" -> lyricsQueueView(ui)
                "cutqueue" -> cutQueueView(ui)
                "colourqueue" -> sceneFixQueueView(ui)
                "savedshares" -> savedSharesView(ui)
                else -> {
                    // Your own copy of each song (its file's cover and tags), not the streamed copy the count was made with
                    val skipRows = if (ui.musicView == "skips") Music.songStats.rows(Music.skipsSince())
                        .map { (t, k, f) -> Triple(Music.mineOf(t), k, f) }.filter { !org.omarchy.music.StatHides.song(it.first) }
                        // (one row a song: two counted songs that are one file of yours are added up. Shown apart, both
                        // rows carried the count of one of them, so a row sorted as 100 skips said 1.)
                        .let { l -> org.omarchy.music.StreamLibraryRules.bySong(l) { it.first } }.map { g -> Triple(g.first().first, g.sumOf { it.second }, g.sumOf { it.third }) }
                        else emptyList()
                    val skipInfo = skipRows.associate { (t, k, f) -> (org.omarchy.music.songKey(t) to t.id) to (k to f) }   // (its id too: two songs of one name)
                    val tracksAll = when (ui.musicView) {
                        "all", "recent", "favorites", "unfavorited", "later", "theirs" -> songSorted
                        "skips" -> {
                            val r = { a: Int, b: Int -> org.omarchy.music.SongStats.rate(a, b) }
                            // (the skips and full plays are the period's; every other sort is as in any list of songs)
                            val most = { skipRows.sortedWith(compareBy<Triple<Track, Int, Int>>({ -it.second }, { -r(it.second, it.third) })) }
                            when (val by = skipSort()) {
                                "skips-least" -> skipRows.sortedWith(compareBy<Triple<Track, Int, Int>>({ r(it.second, it.third) }, { -it.third }, { it.second }))
                                "heard" -> skipRows.sortedWith(compareBy<Triple<Track, Int, Int>>({ -it.third }, { it.second }))
                                "heard-least" -> skipRows.sortedWith(compareBy<Triple<Track, Int, Int>>({ it.third }, { -it.second }))
                                "skips" -> most()
                                else -> org.omarchy.music.SortedLists.of("skips", most(), by) { d -> org.omarchy.music.sortBySong(most(), by, d) { it.first } }
                            }.map { it.first }
                        }
                        // (less what you hid: a song, its album or its artist)
                        else -> TopArt.withCovers(org.omarchy.music.MostPlayed.sorted(org.omarchy.music.MostPlayed.songsFor(ui.musicView, Music.topPeriod), topSort))
                            .filter { !org.omarchy.music.StatHides.play(it.title, it.artist, it.album) }
                    }
                    // The lists that hold both your own songs and streaming ones: everything, only your music, or only
                    // streaming, as the list's dropdown says (ListFrom)
                    val fromKey = ui.musicView.takeIf { it in setOf("recent", "favorites", "later", "top", "skips") }?.let { "music-$it" }
                    val tracksHere = if (fromKey != null) ListFrom.filter(fromKey, tracksAll) else tracksAll
                    // (9.0.5) Show on Skips and the stats' lists of songs too (the others were narrowed before they were sorted)
                    val showHere = ui.musicView == "skips" || (topLike && (!topKinds || Music.topKind == "songs"))
                    val tracks = if (showHere) ShownGroups.songs(songTab, tracksHere) else tracksHere
                    // Show left no song (Missing tags, when every song is tagged): the Sort and Show buttons stay, with why the
                    // list is empty. It was shown as "No music yet", with no button left to put the list back.
                    if ((songView && songBase.isNotEmpty() && tracksAll.isEmpty()) || (showHere && tracksHere.isNotEmpty() && tracks.isEmpty())) {
                        item {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (songView) SortMenu(songTab, songOpts, songSort)
                                FavMenu(songTab, without = songNot)
                            }
                        }
                        if (showHere) shownNote(songTab, "songs", tracks) else favNone(songTab, tracksAll)
                    } else
                    if (tracksAll.isEmpty() && !(ui.musicView == "skips" && Music.skipPeriod != "all") && !(topLike && (Music.topPeriod != "all" || ui.musicView != "top"))) item {   // (a period with none: its chips stay)
                        val (t, b) = when (ui.musicView) {
                            "all" -> "No music yet" to "Songs you download, and the music in your folders\n(${Music.folders.joinToString()}), show up here."
                            "recent" -> "Nothing played yet" to "The songs you listen to show up here, the last one first."
                            "favorites" -> "No favorites yet" to "${LONG_PRESS.cap()} a song (or select a few) and pick Favorite, or $TAP the ☆ by the song playing."
                            "unfavorited" -> "Every song is a favorite" to "Your songs you haven't starred show up here."
                            "theirs" -> org.omarchy.music.LibraryMatch.from.let { dev ->
                                if (dev.isEmpty()) "Sync with your other device first" to "At a Sync (Settings › Remote & sync) your phone and PC tell each other every song they have. The songs the other has that this one hasn't are listed here, to tick and download or to leave out. Both need this version of the app."
                                else org.omarchy.music.LibraryMatchRules.heading(0, dev) to "Counted at the last Sync" + org.omarchy.music.LibraryMatch.at.let { a -> if (a > 0) ", from $dev's list of " + org.omarchy.music.Sync.ago(a) else "" } +
                                    ": songs added on $dev since then aren't in it. Sync (or Compare songs on $dev) again after adding music there." +
                                    (if (org.omarchy.music.LibraryMatch.leftOutCount > 0) " %,d left out by you aren't shown.".format(org.omarchy.music.LibraryMatch.leftOutCount) else "") }
                            "later" -> "Nothing on Listen later yet" to "For music you want to hear but can't right now. Pick songs, albums or EPs (${LONG_PRESS} one), open Options and choose “Add to Listen later playlist”: they wait here until you have time for them."
                            "skips" -> "No skips counted yet" to "Go on to the next song with more than ${org.omarchy.music.SongStats.SKIP_LEFT} seconds left and it counts as a skip; hear it to the end and it counts as heard out. Last.fm keeps no skips, so this starts now."
                            else -> "Nothing played yet" to "The songs you play most show up here."
                        }
                        Empty(t, b)
                    } else {
                        item {
                            if (ui.musicView == "all") {
                                // My music: play it all, shuffled, or as a DJ set
                                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Pill("Play") { Music.playList(tracks) }
                                    Pill("Shuffle") { Music.playList(tracks, shuffled = true) }
                                    Pill("DJ", quiet = true) { ui.djFrom(org.omarchy.music.Dj.From("mine")) }
                                }
                                // (8.4.3, the owner's) every song on the device as one number, downloaded or not
                                Section("%,d SONG%s · %s".format(tracks.size, if (tracks.size != 1) "S" else "", fmtTotal(tracks).uppercase()))
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SortMenu(songTab, songOpts, songSort)
                                    FavMenu(songTab)
                                    SelectAll(ui, tracks)
                                }
                            } else if (ui.musicView == "skips") {
                                Section("${tracks.size} SONGS · SKIPPED OR HEARD OUT")
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("week" to "This week", "month" to "This month", "year" to "This year", "all" to "All time").forEach { (k, l) ->
                                        Chip(l, Music.skipPeriod == k) { Music.chooseSkipPeriod(k) }
                                    }
                                }
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SortDrop(skipSort(), TOP_SORTS) { Music.setSort("skips", it) }
                                    FavMenu(songTab)
                                    SelectAll(ui, tracks)
                                }
                            } else Section(when (ui.musicView) {
                                "recent" -> "RECENTLY PLAYED · THE LAST ${tracks.size} SONG${if (tracks.size != 1) "S" else ""}"
                                org.omarchy.music.RadonPlays.VIEW -> "RADON PLAYER HISTORY"
                                "favorites" -> "${tracks.size} FAVORITES"
                                "unfavorited" -> "${tracks.size} SONGS NOT FAVORITED"
                                "later" -> "LISTEN LATER · ${tracks.size} SONG${if (tracks.size != 1) "S" else ""}" +
                                    (org.omarchy.music.ListenLater.playlist()?.let { " · " + org.omarchy.music.Sync.mark(it) } ?: "")
                                "theirs" -> org.omarchy.music.LibraryMatchRules.heading(tracks.size, org.omarchy.music.LibraryMatch.from.ifEmpty { "your other device" }).uppercase()
                                else -> if (Music.mostPlayedFromStats) "MOST PLAYED · STATS" else "MOST PLAYED"
                            })
                            if (fromKey != null) ListFromMenu(fromKey, tracksAll)
                            // Listen later › Review: the songs on it you haven't got, each to download or leave streaming
                            if (ui.musicView == "later" && tracks.isNotEmpty()) Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) {
                                Pill("Review…", quiet = true) { org.omarchy.music.ListenLater.playlist()?.let { ui.reviewFor = it } }
                            }
                            if (ui.musicView == "recent") Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Pill("Refresh", quiet = true) { Music.musicVersion++; org.omarchy.music.Stats.refresh(force = true)   // (9.0.5) the plays counted again too
                                    Music.toast("Recently played is up to date") }
                                SortMenu(songTab, songOpts, songSort, names = newestFirst("When played"))
                                FavMenu(songTab)
                                SelectAll(ui, tracks)
                            }
                            if (ui.musicView == "theirs") {
                                // The checklist: every one ticked to start with; untick what you don't want, then Options ›
                                // Get (or Leave out, for the ones never to be offered again). Each row says how it will come.
                                val copy = org.omarchy.music.SongCopy
                                Text("The songs ${copy.other} has as files that this $DEVICE hasn't. Tick the ones you want and copy them: each one's own " +
                                    "file comes from ${copy.other} into My music, never a download from streaming. " +
                                    "Or delete them from ${copy.other}. The ones you mark “I have this here” aren't listed again. Nothing comes or goes by itself. " + org.omarchy.music.SongTransferRules.NEEDS + ".", style = T.sub,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
                                if (copy.busy) Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(copy.note, style = T.sub.copy(color = C.accent), modifier = Modifier.weight(1f, fill = false))
                                    Pill("Stop", quiet = true) { copy.cancel() }
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Pill("Tick them all") { ui.startSelecting(tracks, RowPlace(tracks, 0, "theirs"), null); ui.selectAllHere() }
                                    Pill("Copy all %,d".format(tracks.size), quiet = true) {
                                        ui.confirm = "Copy all %,d song%s from ${copy.other} to this $DEVICE?".format(tracks.size, if (tracks.size != 1) "s" else "") to { copy.get(tracks) } }
                                    // (9.0.5, the owner's) …or deleted over there
                                    val shownNow = FavShown.only(songTab, tracks)   // (only the ones listed: never one Show hides)
                                    if (shownNow.isNotEmpty()) Pill("Delete all %,d from ${copy.other}…".format(shownNow.size), quiet = true) { ui.deleteThereFor = shownNow }
                                    copy.version   // (the count waiting, as it changes)
                                    val toDelete = org.omarchy.music.SongDeletes.waiting
                                    if (toDelete > 0) Pill("Don't delete the %,d waiting".format(toDelete), quiet = true) { org.omarchy.music.SongDeletes.cancel() }
                                    // (8.4.25, the owner's) the songs left out, to look over and bring one back
                                    if (org.omarchy.music.LibraryMatch.leftOutCount > 0) LeftOutButton()
                                    if (org.omarchy.music.LibraryMatch.leftOutCount > 0) Pill("Bring back the %,d left out".format(org.omarchy.music.LibraryMatch.leftOutCount), quiet = true) {
                                        org.omarchy.music.LibraryMatch.bringBack() }
                                    SortMenu(songTab, songOpts, songSort, names = mapOf("order" to "As on the other device"))
                                    FavMenu(songTab)
                                }
                            }
                            if (ui.musicView == "later") Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Pill("Play") { Music.playFrom(tracks, 0, false) }
                                Pill("Shuffle") { Music.playList(tracks, shuffled = true) }
                                SortMenu(songTab, songOpts, songSort, names = newestFirst("When put here"))
                                FavMenu(songTab)
                                SelectAll(ui, tracks)
                            }
                            if (ui.musicView == "favorites" || ui.musicView == "unfavorited") Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SortMenu(songTab, songOpts, songSort, names = if (ui.musicView == "favorites") newestFirst("When favorited") else mapOf("order" to "Usual order"))
                                FavMenu(songTab, without = songNot)
                                SelectAll(ui, tracks)
                            }
                            if (ui.musicView == "strays") {
                                val apart = runCatching { org.omarchy.music.MostPlayed.strays(Music.topPeriod) }.getOrDefault(emptyList()).filter { it.mine != null }
                                Text("Every play your stats know of (Last.fm and each history you imported) of a song you haven't got: not a file or download on this $DEVICE, " +
                                    "and not in a playlist. Most played lists your songs and this lists the rest: no song is in both, and no play is counted twice." +
                                    (if (apart.isNotEmpty()) " Also listed, and marked: %,d plays of %,d songs you do have, counted on another album than your copy's (a single's plays, with your copy on the album)."
                                        .format(apart.sumOf { it.track.plays }, apart.size) else ""),
                                    style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                            }
                            if (ui.musicView == "allplays") Text("Every song your stats have a play of, from Last.fm and each history you imported: the songs on this $DEVICE and the ones that aren't, " +
                                "even ones you never played in this app. It is Most played and Plays not in your music in one list. A song you have whose plays were also counted on another album has a second row for those, which says so.",
                                style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                            if (ownPlays) RadonHistoryAbout()
                            // How plays are merged, said on every stats list (the owner's, 6.0.2: the option's name alone doesn't say it)
                            if (topLike && !ownPlays) Text(when (ui.musicView) {
                                "top" -> "Plays missing from a song of yours? They may be counted under another name or album. Open Plays not in your music (or All plays), " +
                                    "$LONG_PRESS that song and pick This is a song of mine…, then pick your song: its plays are merged into yours, and it leaves that list."
                                else -> "To merge plays into a song of yours: $LONG_PRESS a song here (one you haven't got, or one counted on another album), pick This is a song of mine…, " +
                                    "then pick your song. Its plays are added to your song's count from then on, and it leaves Plays not in your music. Remembered merges undoes one; Duplicates does many at once."
                            }, style = T.sub.copy(color = C.accent), modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                            if (topLike && (ownPlays || org.omarchy.music.LastFm.connected || Music.mostPlayedFromStats)) {
                                val st = org.omarchy.music.Stats
                                if (topKinds) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("songs" to "Songs", "albums" to "Albums", "artists" to "Artists", "time_songs" to "Songs time",
                                        "time_albums" to "Albums time", "time_artists" to "Artists time", "moods" to "Moods").forEach { (k, l) -> Chip(l, Music.topKind == k) { Music.chooseTopKind(k) } }
                                }
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("week" to "This week", "month" to "This month", "year" to "This year", "all" to "All time").forEach { (k, l) ->
                                        Chip(l, Music.topPeriod == k) { Music.chooseTopPeriod(k) }
                                    }
                                }
                                if (ownPlays) RadonHistoryRefresh(tracks.size)
                                else ActionRow(if (st.busy) "Refreshing…" else "Refresh  ↻  ${tracks.size} songs · ${st.sources.joinToString(" + ")}") {
                                    if (!st.busy) st.refresh(force = true)
                                }
                                // (Plays not in your music has no Albums, Artists… of its own: its songs)
                                val kind = if (topKinds) Music.topKind else "songs"
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (kind in setOf("songs", "albums", "artists")) SortMenu("music-" + ui.musicView, TOP_SORTS, "plays")
                                    FavMenu(topShowTab(ui.musicView, kind), noun = kind.removePrefix("time_"))   // Show, each kind its own
                                    if (kind == "songs") SelectAll(ui, tracks)
                                    if (!kind.startsWith("time") && kind != "moods") Chip("Collage…", false) { org.omarchy.music.MostPlayed.viewing = ui.musicView; ui.collageFor = kind }
                                    if (kind != "moods") Chip("Share card…", false) { org.omarchy.music.MostPlayed.viewing = ui.musicView; ui.cardFor = kind }
                                    // (the search of Plays not in your music: plays that may be a song of yours under another name)
                                    if (!ownPlays) Chip("Duplicates", false) { org.omarchy.music.StrayPlays.notesOn = false; org.omarchy.music.StrayPlays.dupesOn = true; org.omarchy.music.StrayPlays.look(); goTo(ui, "music", "strays") }
                                    // (every merge the app remembers, to take any away again)
                                    if (!ownPlays) Chip("Remembered merges", false) { org.omarchy.music.StrayPlays.openNotes(); goTo(ui, "music", "strays") }
                                }
                                if (ui.musicView == "top") { Milestones(); OnThisDay() }
                            }
                        }
                        if (topKinds && Music.topKind.startsWith("time")) timeItems(ui, Music.topKind.removePrefix("time_"))   // listening time
                        else if (topKinds && Music.topKind == "moods") moodPlaysItems(ui)   // plays by your songs' moods
                        else if (topKinds && Music.topKind == "albums") topAlbumsItems(ui, topSort)   // the songs above, added up by album
                        else if (topKinds && Music.topKind == "artists") topArtistsItems(ui, topSort)   // every play of theirs
                        else if (ui.musicView == "all" && songSort in setOf("artist", "album") && layoutNow(ui) == "list" && ui.filter.isNullOrBlank()) grouped(tracks, ui, songSort == "artist")
                        else tracks(tracks, ui, if (topLike) "top" else ui.musicView) { t ->
                            when (ui.musicView) {
                                "top", org.omarchy.music.RadonPlays.VIEW -> "${t.plays} play${if (t.plays != 1) "s" else ""}"
                                // (a song you have, its plays on another album than your copy's: said first, where a narrow
                                // phone doesn't cut it off, so it's plain why a song of yours is here. 6.0.5: it came last and
                                // was cut to "yo…", and the row looked like a mistake.)
                                "strays" -> "${t.plays} play${if (t.plays != 1) "s" else ""}" +
                                    (if (t.id.startsWith("lfm-") && Music.localOf(t).let { it !== t && it.id != t.id }) " · not on your copy's album (${Music.localOf(t).album.ifBlank { "none" }})" else "") +
                                    (if (t.album.isNotBlank()) " · counted on ${t.album}" else "")
                                // (a song you have can be here twice: your copy with its count, and its plays counted on another album)
                                "allplays" -> "${t.plays} play${if (t.plays != 1) "s" else ""}" + (if (t.id.startsWith("lfm-") && Music.localOf(t).let { it !== t && it.id != t.id })
                                    " · counted on ${t.album.ifBlank { "another album" }}, apart from your copy" else "")
                                "skips" -> skipInfo[org.omarchy.music.songKey(t) to t.id]?.let { (k, f) ->
                                    (if (k > 0) "$k skip${if (k != 1) "s" else ""}" else "never skipped") + if (f > 0) " · heard out ${f}×" else "" } ?: ""
                                "theirs" -> org.omarchy.music.SongCopy.how(t)   // ⇄ from your PC
                                else -> ""
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun leadArtist(t: Track) = t.artist.split(",")[0].trim().ifEmpty { "Unknown artist" }

/** The songs under a heading per artist (tap it for their page) or per album. */
private fun androidx.compose.foundation.lazy.LazyListScope.grouped(list: List<Track>, ui: Ui, byArtist: Boolean) {
    var start = 0
    while (start < list.size) {
        val key = { t: Track -> if (byArtist) norm(leadArtist(t)) else norm(t.album) }
        val k = key(list[start])
        var end = start
        while (end < list.size && key(list[end]) == k) end++
        val first = list[start]
        val from = start
        item(key = "head#$from") {
            Column(Modifier.fillMaxWidth().then(if (byArtist) Modifier.clickable { ui.pages += Ui.Page.Artist(leadArtist(first), first.source) } else Modifier)
                .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 4.dp)) {
                Text(if (byArtist) leadArtist(first) else first.album.ifEmpty { "No album" }, style = T.title, maxLines = 1)
                if (!byArtist) Text(leadArtist(first), style = T.sub, maxLines = 1)
            }
        }
        items(end - start, key = { "${list[from + it].id}#${from + it}" }) { j ->
            val i = from + j
            TrackRow(list[i], RowPlace(list, i, "all"), ui, "") { Music.playFrom(list, i, false) }
        }
        start = end
    }
}

/** Artists' view: "View: Most plays ▾", a tap lists Most plays and Folders. */
@Composable
internal fun ArtistsViewMenu(view: String, pick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val names = linkedMapOf("plays" to "Most plays", "folders" to "Folders")
    Box {
        Chip("View: ${names[view] ?: view} ▾", false) { open = true }
        androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
            names.forEach { (k, l) ->
                androidx.compose.material3.DropdownMenuItem({ Text((if (k == view) "✓  " else "     ") + l, style = T.body) }, { open = false; pick(k) })
            }
        }
    }
}

/** Most played's sorts, and Plays not in your music's and All plays': a list of songs', by plays to start with. */
private val TOP_SORTS = org.omarchy.music.songSorts(false)

/** Skips' sort: the one picked, else what its three buttons before 9.0.5 were left at. */
private fun skipSort() = sortNow("skips", TOP_SORTS, mapOf("least" to "skips-least", "heard" to "heard")[Music.skipOrder] ?: "skips")

/** Your playlists' sorts, and the smart ones'. */
internal val PLAYLISTS_SORTS = org.omarchy.music.groupSorts(withOrder = true, made = true)

/** Artists' sorts: your most played first, or any of these. */
internal val ARTIST_SORTS = org.omarchy.music.groupSorts(withOrder = false)

/** The lists of counted plays: one kind of list, each over its own songs. */
private val STAT_LISTS = setOf("top", "strays", "allplays", org.omarchy.music.RadonPlays.VIEW)

/** Show's key for a list of the stats: the songs' is the page's own, every other kind has one of its own. */
internal fun topShowTab(view: String, kind: String) = "music-$view" + if (kind == "songs") "" else "-$kind"

/** Undo for the queue: there while there is a change of yours to take back (cleared, shuffled, moved, removed, added). */
@Composable
fun QueueUndo(modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { Pill("↶  " + Music.queueUndoLabel.ifEmpty { "Undo the last change to the PC's queue" }, quiet = true) { Music.undoQueue() } }
}

/** (8.4.25, the owner's) Other device's songs › Left out: the songs you marked “I have this here”, to see which they are
 *  and bring any back (one left out by mistake, or one you want after all). */
@Composable
internal fun LeftOutButton() {
    var open by remember { mutableStateOf(false) }
    Pill("Left out (%,d)".format(org.omarchy.music.LibraryMatch.leftOutCount), quiet = true) { open = true }
    if (!open) return
    val v = Music.musicVersion
    val got by androidx.compose.runtime.produceState<Pair<List<org.omarchy.music.Track>, Int>?>(null, v) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { org.omarchy.music.LibraryMatch.leftOutSongs() }.getOrDefault(emptyList<org.omarchy.music.Track>() to 0)
        }
    }
    androidx.compose.material3.AlertDialog(onDismissRequest = { open = false }, containerColor = C.light,
        title = { Text("Left out", style = T.head) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Songs you marked “I have this here”: they aren't listed in Other device's songs. Bring one back and it's " +
                    "listed again (if this $DEVICE still hasn't got it).", style = T.sub)
                val g = got
                if (g == null) Text("Looking…", style = T.sub)
                else {
                    if (g.first.isEmpty() && g.second == 0) Text("Nothing left out.", style = T.body)
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(g.first.size) { i ->
                            val t = g.first[i]
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(listOf(t.artist, t.album).filter { it.isNotBlank() }.joinToString(" · "), style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Pill("Bring back", quiet = true) { org.omarchy.music.LibraryMatch.bringBackOne(t) }
                            }
                        }
                    }
                    if (g.second > 0) Text("%,d more left out that the other device no longer lists (Bring back the left out offers them again).".format(g.second), style = T.sub)
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ open = false }) { Text("Close", color = C.accent) } })
}
