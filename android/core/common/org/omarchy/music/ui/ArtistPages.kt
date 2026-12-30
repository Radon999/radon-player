package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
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
import org.omarchy.music.ArtistInfo
import org.omarchy.music.Dj
import org.omarchy.music.Stats
import org.omarchy.music.Music
import org.omarchy.music.SOURCES
import org.omarchy.music.Track
import org.omarchy.music.norm

// The Artists tab, an artist's page and an album's.

@Composable
fun PageScreen(ui: Ui, page: Ui.Page) {
    when (page) {
        is Ui.Page.Artist -> ArtistPage(ui, page)
        is Ui.Page.AlbumPage -> AlbumPage(ui, page)
        is Ui.Page.Songs -> SongsPage(ui, page)
    }
}

/** An artist's picture: one picked or found (Google, Genius, Wikipedia), else what a service has. */
/** A long-press on an artist (Most played, Artists): Pin, a picture of them to pick, or Merge into…. */
fun artistMenu(ui: Ui, name: String, thumb: String) {
    ui.choices = name to listOf(pinChoice(org.omarchy.music.Pin("artist", name, name, thumb = thumb)),
        // New releases looks for the artists you follow
        if (org.omarchy.music.Follows.isFollowed(name)) "Unfollow (no new releases)" to { org.omarchy.music.Follows.unfollow(listOf(name)) }
        else "Follow (their new releases)" to { org.omarchy.music.Follows.follow(listOf(name)) },
        "Change picture…" to { ui.artistPictureFor = name }, "Change bio…" to { ui.artistBioFor = name }, "Merge into…" to { ui.mergeArtist = name },
        if (org.omarchy.music.StatHides.artist(name)) "Show in stats again" to { org.omarchy.music.StatHides.show(org.omarchy.music.StatHideRules.artist(name)) }
        else "Hide from stats" to { org.omarchy.music.StatHides.hideArtist(name); Music.toast("$name is hidden from the stats lists. Settings › Hidden from stats brings it back") })
}

/** A stats row's menu for an album (Most played's albums and their times): hide it from the stats lists. */
fun albumStatMenu(ui: Ui, title: String, artist: String) {
    ui.choices = title to listOf("Hide from stats" to {
        org.omarchy.music.StatHides.hideAlbum(title, artist); Music.toast("$title is hidden from the stats lists. Settings › Hidden from stats brings it back") })
}

fun artistArt(name: String, fallback: String = ""): Any? =
    Music.artistsVersion.let { org.omarchy.music.Pictures.known(name) }   // (read: drawn again as pictures come in)
        ?.let { a -> a.saved.takeIf { it.isNotEmpty() && java.io.File(it).exists() }?.let { java.io.File(it) }   // kept on the phone
            ?: a.image.takeIf { it.isNotEmpty() }?.let { if (it.startsWith("http") || it.startsWith("content:")) it else java.io.File(it.removePrefix("file://")) } }
        ?: fallback.ifEmpty { null }

@Composable
fun RoundArt(model: Any?, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(C.card), contentAlignment = Alignment.Center) {
        if (model != null) AsyncImage(model = model, contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(size))
        else Text("♪", style = T.title.copy(color = C.muted))
    }
}

/** Artists: the ones you listen to most, from every play added up ([org.omarchy.music.Stats]). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ArtistsTab(ui: Ui) {
    // View: Most plays (your artists, most played first, with their pictures) or Folders (your artist folders)
    var view by remember { mutableStateOf(org.omarchy.music.Prefs.text("artists_view").ifEmpty { "plays" }) }
    val viewMenu: @Composable () -> Unit = { ArtistsViewMenu(view) { view = it; org.omarchy.music.Prefs.setText("artists_view", it) } }
    if (view == "folders") { ArtistFoldersView(ui, viewMenu); return }
    LaunchedEffect(Unit) { org.omarchy.music.Stats.refresh() }
    val stats = org.omarchy.music.Stats.artists
    // Your most played (120 of them), then every other artist you have songs of: by plays, then name.
    val top = rememberAway("artists", listOf(stats, Music.songsVersion, Music.savedVersion, Music.artistPicks, org.omarchy.music.ArtistsMatch.version)) {
        val first = stats.take(120)
        val have = first.mapTo(HashSet()) { norm(it.name) }
        val plays = stats.associateBy { norm(it.name) }
        // (Merge into…: shown under the one merged into)
        // (…and with Tags match, the names the main device has: ArtistsMatch)
        val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        val rest = org.omarchy.music.ArtistsMatch.shown(org.omarchy.music.ArtistSongs.others(songs, have, Music.artistPicks), songs)
            .map { n -> plays[norm(n)] ?: org.omarchy.music.Stats.ArtistPlays(n) }
        first + rest.sortedWith(compareBy({ -it.plays }, { norm(it.name) }))
    } ?: return
    @Suppress("UNUSED_VARIABLE") val v = Music.artistsVersion   // redraw as pictures come in
    LaunchedEffect(top) { Music.lookUpArtists(top.map { it.name }) }
    if (top.isEmpty()) {
        Empty(if (org.omarchy.music.Stats.busy) "Working your plays out…" else "No plays yet",
            "Connect Last.fm, import your Spotify history, or play a few songs: your most played artists show here.")
        return
    }
    val sort = sortNow("artists", ARTIST_SORTS, "plays")
    val fitting = ShownGroups.artists("artists", top) { it.name }.filter { fits(ui, it.name) }   // Show
    val shown = rememberSorted(fitting, sort, away = sort !in setOf("name", "name-desc", "random")) { d ->
        val own = HashMap<String, MutableList<Track>>()   // each artist's songs here
        if (sort !in setOf("name", "name-desc", "plays", "plays-least", "random"))
            for (t in Music.mySongs()) for (a in org.omarchy.music.ownArtists(t.artist)) own.getOrPut(norm(a)) { ArrayList() }.add(t)
        org.omarchy.music.sortGroups(fitting, sort, d) { a -> org.omarchy.music.GroupFacts(a.name, songs = own[norm(a.name)].orEmpty(), plays = a.plays) }
    }.let { l -> ranked(ui, l) { it.name } }
    val picking = ui.pickingIn("artists")
    val picked = ui.albumsPicked
    fun menu(name: String, thumb: String) {
        if (picking) { picked[name] = ArtistFrom.songs(name); ui.optionsFor(picked.values.flatten()); return }
        artistMenu(ui, name, thumb)
        val sig = org.omarchy.music.Signals.ofArtist(name)
        val said = org.omarchy.music.SignalRules.thumb(sig)
        // Your word on the artist, for autoplay, radios and the DJ (Signals)
        val taste = listOfNotNull(
            (if (said == 1) "More of $name: on (tap to undo)" to { org.omarchy.music.Signals.artistThumb(name, null) } else "More of $name" to { org.omarchy.music.Signals.artistThumb(name, true) }),
            (if (said == -1) "Less of $name: on (tap to undo)" to { org.omarchy.music.Signals.artistThumb(name, null) } else "Less of $name" to { org.omarchy.music.Signals.artistThumb(name, false) }),
            (if ((sig?.noAuto ?: 0) > 0) "Let autoplay put $name in again" to { org.omarchy.music.Signals.artistNoAuto(name, false) }
             else "$name: not for autoplay, radios or the DJ" to { org.omarchy.music.Signals.artistNoAuto(name, true) }))
        ui.choices = ui.choices?.let { (t, l) -> t to (l + taste + listOf("Create artist playlist" to { askArtistPlaylist(ui, name) },
            "Options…" to { ui.optionsFor(ArtistFrom.songs(name)) },
            "Select" to { ui.startPick("artists", name, ArtistFrom.songs(name)) })) }
    }
    fun open(name: String) {
        if (picking) { if (name in picked) picked.remove(name) else picked[name] = ArtistFrom.songs(name); return }
        ui.pages += Ui.Page.Artist(name)
    }
    fun plays(n: Int) = "%,d play%s".format(n, if (n != 1) "s" else "")
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            Section((listOf("${top.size} ARTISTS" + if (sort == "plays") ", YOUR MOST PLAYED FIRST" else "") + org.omarchy.music.Stats.sources.joinToString(" + ").uppercase().ifEmpty { null })
                .filterNotNull().joinToString(" · "))
            // Which of an artist's songs are meant when artists are selected (for a playlist, the queue, a download…), and
            // on each artist's own page: everything, only your music, or only streaming. Changed here with artists already
            // selected, their songs are taken again by the new choice.
            ArtistFromMenu(ArtistFrom.now) { v ->
                ArtistFrom.pick(v)
                if (picking) picked.keys.toList().forEach { picked[it] = ArtistFrom.songs(it) }
            }
            if (picking) {
                Text(org.omarchy.music.ArtistFromRules.selecting(ArtistFrom.now), style = T.sub, modifier = Modifier.padding(horizontal = 12.dp))
                PickBar(ui, "artists")
            }
            else Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                viewMenu()
                Chip("Collage…", false) { ui.collageFor = "artists-all" }
                Chip("Select", false) { ui.startPick("artists") }
                SortMenu("artists", ARTIST_SORTS, "plays")
                FavMenu("artists", noun = "artists")
            }
        }
        shownNote("artists", "artists", shown)
        laidOutItems(shown, ui, key = { "ar-" + shown[it].name }, names = { shown[it].name }, row = { i ->
            val a = shown[i]
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp).clip(R.card)
                .background(if (picking && a.name in picked) C.accent.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent)
                .pressable(onClick = { open(a.name) }, onLongClick = { menu(a.name, a.thumb) })
                .padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundArt(artistArt(a.name, a.thumb), 52.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(a.name, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(plays(a.plays) + (org.omarchy.music.ReleaseCounts.of(org.omarchy.music.ReleaseCounts.artistKey(a.name))?.let { " · " + org.omarchy.music.ReleaseCounts.text(it) } ?: ""),
                        style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }) { i, mod, compact ->
            val a = shown[i]
            Tile(artistArt(a.name, a.thumb), a.name, plays(a.plays), mod, compact, round = true, ico = Ico.PERSON, lit = picking && a.name in picked,
                onLongClick = { menu(a.name, a.thumb) }) { open(a.name) }
        }
    }
}

@Composable
private fun ArtistPage(ui: Ui, page: Ui.Page.Artist) {
    // What the page found the last time it was open (within the half hour): it is shown from that at once, so coming
    // back from an album is as quick as any other screen, at the place you were, with nothing looked up again.
    val snapKey = norm(page.name) + "|" + (page.prefer ?: "")
    val snap = remember(page) { artistSnaps[snapKey]?.takeIf { System.currentTimeMillis() - it.at < 30 * 60_000L } }
    var info by remember(page) { mutableStateOf<ArtistInfo?>(snap?.info) }
    var failed by remember(page) { mutableStateOf<String?>(null) }
    var morePics by remember(page) { mutableStateOf(false) }
    // Two bands with one name: the ones the service has under this name (when more than one), to say which is meant;
    // the page is looked up again once you've said (reload).
    var choices by remember(page) { mutableStateOf<List<org.omarchy.music.ArtistChoice>>(snap?.choices ?: emptyList()) }
    var reload by remember(page) { mutableStateOf(0) }
    // Every song on their releases, once asked for (each release is fetched in turn: everyAt says how far)
    var every by remember(page, reload) { mutableStateOf<List<Track>?>(if (reload == 0) snap?.every else null) }
    var everyFor by remember(page, reload) { mutableStateOf(if (reload == 0) snap?.everyFor else null) }
    var everyAt by remember(page, reload) { mutableStateOf<Pair<Int, Int>?>(null) }
    // Genius as a second opinion on whose a song is (a service can mix two bands of one name; Genius keeps them
    // apart, mostly): the Genius artists of this name, the one you picked, its songs, and the service's releases
    // gone through with them. Apart from the service's own "which one?" below: either can be used, or both.
    var gChoices by remember(page) { mutableStateOf<List<org.omarchy.music.ArtistChoice>>(snap?.gChoices ?: emptyList()) }
    val gPick = remember(page, Music.artistsVersion) { org.omarchy.music.GeniusArtists.picked(page.name) }
    val snapG = snap?.takeIf { it.gPick == gPick }   // (what was kept of Genius is for the Genius artist picked then)
    var gSongs by remember(page, gPick) { mutableStateOf<List<org.omarchy.music.GeniusRules.Hit>?>(snapG?.gSongs) }
    var gFailed by remember(page, gPick) { mutableStateOf(false) }
    var sorted by remember(page, gPick, reload) { mutableStateOf<org.omarchy.music.GeniusArtists.Sorted?>(if (reload == 0) snapG?.sorted else null) }
    var sortAt by remember(page, gPick, reload) { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(page) { if (snap == null) Music.bg({ org.omarchy.music.GeniusArtists.choices(page.name) }) { c, _ -> gChoices = c.orEmpty() } }
    // Their whole discography: the releases Genius lists for them that the page doesn't have are added to it (a
    // service's artist page can leave some out). From the Genius artist you picked, or its only one of the name.
    val gId = gPick ?: gChoices.singleOrNull()?.id
    var gAlbums by remember(page, gId) { mutableStateOf<List<Album>>(snap?.takeIf { it.gId == gId }?.gAlbums ?: emptyList()) }
    LaunchedEffect(page, gId) { if (gId != null && gAlbums.isEmpty()) Music.bg({ org.omarchy.music.GeniusArtists.albums(gId) }) { a, _ -> gAlbums = a.orEmpty() } }
    LaunchedEffect(page, gPick) { org.omarchy.music.ArtistLookups.checkBio(page.name) }
    LaunchedEffect(page, gPick) {
        if (gPick != null && gSongs == null) Music.bg({ org.omarchy.music.GeniusArtists.songs(gPick) }) { got, _ -> gSongs = got.orEmpty(); gFailed = got.isNullOrEmpty() }
    }
    LaunchedEffect(page, reload) {
        Music.lookUpArtists(listOf(page.name))
        if (reload == 0 && info != null) return@LaunchedEffect   // shown from what was kept: nothing to look up again
        // Their top songs: your own copy of each you have (it plays your file, shows its cover), the service's otherwise.
        Music.bg({ Music.artistInfo(page.name, page.prefer)?.let { it.copy(top = Music.yourCopies(it.top)) } }) { res, err ->
            info = res
            failed = err?.message ?: if (res == null) "No service knows ${page.name}" else null
            if (res != null && res.source.isNotEmpty() && choices.isEmpty())
                Music.bg({ org.omarchy.music.ArtistLookups.choices(page.name, res.source) }) { c, _ -> choices = c.orEmpty() }
        }
    }
    LaunchedEffect(info, gSongs) {
        val i = info; val hits = gSongs
        if (i != null && !hits.isNullOrEmpty() && sorted == null && sortAt == null) {
            sortAt = 0 to (i.albums.size + i.also.size)
            Music.bg({
                org.omarchy.music.GeniusArtists.sort(i, page.name, hits) { d, n ->
                    Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { if (sortAt != null) sortAt = d to n }
                }
            }) { res, _ -> sorted = res; sortAt = null }
        }
    }
    // Featured on: other artists' songs that credit this one (found once the page knows them; a moment, as their
    // releases are asked for)
    var feats by remember(page, reload) { mutableStateOf<org.omarchy.music.FeatureRules.Featured?>(if (reload == 0) snapG?.feats else null) }
    LaunchedEffect(info, gPick) {   // (Genius's list of features only from the Genius artist you picked: a name alone can be someone else)
        val i = info ?: return@LaunchedEffect
        if (feats != null && i === snap?.info) return@LaunchedEffect
        Music.bg({ org.omarchy.music.ArtistLookups.features(i, page.name, gPick) }) { f, _ -> if (f != null) feats = f }
    }
    // The service's singles that are on an album or an EP of theirs already: left out (the song is on its release).
    // Their releases' songs are asked for one by one, so they go a moment after the page shows.
    var folded by remember(page, reload) { mutableStateOf<Set<String>>(if (reload == 0) snap?.folded ?: emptySet() else emptySet()) }
    LaunchedEffect(info) {
        val i = info
        if (i != null && i.albums.size > 1) Music.bg({ org.omarchy.music.ArtistLookups.foldedSingles(i) }) { f, _ -> folded = f.orEmpty() }
    }
    val v = Music.artistsVersion
    val pics = remember(page, v) { org.omarchy.music.Pictures.known(page.name) }
    // (kept with the page's snapshot while your music hasn't changed: gathering them goes through all your songs)
    // (9.2.2: away from the screen; meanwhile what the page showed last)
    val kept = snap?.takeIf { it.musicVer == Music.musicVersion }
    val songs = kept?.songs ?: rememberAway("artist songs ${page.name}", listOf(Music.musicVersion, Music.artistPicks)) { runCatching { Music.artistSongs(page.name) }.getOrDefault(emptyList()) } ?: snap?.songs ?: emptyList()
    // Songs that aren't yours and have no picture (ones only Last.fm or your history knows, demos): their covers looked
    // up one by one (each found shows at once; remembered, never looked up again), else the artist's picture.
    var coverTick by remember(page) { mutableStateOf(0) }
    fun needsCover(t: Track) = t.file == null && !t.isFile && t.thumb.isEmpty() && !Music.lib.has(t.id)
    fun withCover(t: Track): Track = if (!needsCover(t)) t
        else org.omarchy.music.SongCovers.shown(t.title, t.artist).let { if (it.isEmpty()) t else t.copy(thumb = it) }
    LaunchedEffect(songs, info) {
        val todo = (songs + info?.top.orEmpty()).filter { needsCover(it) && !org.omarchy.music.SongCovers.settled(it.title, it.artist) }
            .distinctBy { org.omarchy.music.songPickKey(it.title, it.artist) }.take(200)
        for (t in todo) {   // leaving the page stops it (what was found is kept)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { org.omarchy.music.SongCovers.look(t) } }
            coverTick++
        }
        if (todo.isNotEmpty()) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { org.omarchy.music.SongCovers.flush() } }
    }
    // Where the page's songs and albums come from (the dropdown at the top, remembered): everything (the service's,
    // with your own copy in place of each one you have) or only your music (your downloads and files).
    val from = ArtistFrom.now   // (the Artists tab's choice too: changed here or there)
    val onlyMine = from == "mine"
    val onlyStream = from == "stream"
    // Every song of theirs is listed without being asked for: as soon as the page knows them (and, with a Genius
    // artist picked, Genius's list), their releases are gone through. Again when either changes.
    var everySeq by remember(page) { mutableStateOf(0) }
    LaunchedEffect(info, gPick, gSongs, onlyMine) {
        val i = info ?: return@LaunchedEffect
        if (onlyMine || (gPick != null && gSongs == null)) return@LaunchedEffect   // Genius's list is on its way
        val hits = gSongs?.takeIf { it.isNotEmpty() }
        // Listed already for just this (shown from what was kept): left as it is
        val what = "${System.identityHashCode(i)}|$gPick|${hits?.size ?: -1}"
        if (every != null && everyFor == what) return@LaunchedEffect
        everyFor = what
        val seq = ++everySeq
        every = null
        everyAt = 0 to (i.albums.size + i.also.size)
        Music.bg({
            val step = { d: Int, n: Int -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { if (seq == everySeq && everyAt != null) everyAt = d to n }; Unit }
            // With a Genius artist picked: the songs of the releases that are theirs, then the ones only Genius lists
            if (hits != null) org.omarchy.music.GeniusArtists.every(org.omarchy.music.GeniusArtists.sort(i, page.name, hits, step), hits)
            else org.omarchy.music.ArtistLookups.everySong(i, page.name, step)
        }) { res, _ -> if (seq == everySeq) { every = res.orEmpty(); everyAt = null } }
    }
    fun yours(t: Track) = t.isFile || t.file != null || Music.lib.has(t.id)
    val ownAlbums = kept?.ownAlbums ?: rememberAway("artist albums ${page.name}", listOf(Music.songsVersion, Music.savedVersion, Music.artistPicks)) { runCatching { Music.artistOwnAlbums(page.name) }.getOrDefault(emptyList()) } ?: snap?.ownAlbums ?: emptyList()
    // Your songs are yours: only what is on this device (your files and downloads). Songs of theirs the app knows from
    // your listening history or a service's library but that you don't have are not listed there (with Only streaming
    // picked, those are what the list shows instead, under their own heading).
    val allRaw = remember(songs, coverTick, v, from) { songs.filter { if (onlyStream) !yours(it) else yours(it) }.map { withCover(it) } }
    val topRaw = remember(info, coverTick, v, onlyMine) { info?.top.orEmpty().filter { !onlyMine || yours(it) }.map { withCover(it) } }
    // The albums: only yours; or the service's (yours in place of each one you have: its cover, your songs), then
    // yours the service doesn't list.
    val albumsRaw = remember(info, ownAlbums, from, gAlbums, gPick) {
        if (onlyMine) ownAlbums.map { ArtistAlbum(it.first, it, streamed = false) }
        else {
            val byBase = ownAlbums.associateBy { org.omarchy.music.albumBase(it.first.title) }
            val streamed = info?.albums.orEmpty().map { ArtistAlbum(it, if (onlyStream) null else byBase[org.omarchy.music.albumBase(it.title)], streamed = true) }
            val used = streamed.mapNotNull { it.own?.first?.id }.toSet()
            val listed = streamed + (if (onlyStream) emptyList() else ownAlbums.filter { it.first.id !in used }.map { ArtistAlbum(it.first, it, streamed = false) })
            // …then the ones only Genius lists (opened, their songs play from your copy or are looked for on a service)
            val have = listed.map { it.al.title } + ownAlbums.map { it.first.title }
            val sure = gPick != null || org.omarchy.music.GeniusRules.sharesARelease(gAlbums.map { it.title }, have)
            listed + (if (!sure) emptyList() else org.omarchy.music.GeniusRules.unlisted(gAlbums, have) { it.title }
                .map { ArtistAlbum(it.copy(sub = listOf(it.sub, "on Genius").filter { s -> s.isNotEmpty() }.joinToString(" · ")), null, streamed = false, genius = true) })
        }
    }
    // What shows: what you hid yourself is off the page, what you put back is on it; with a Genius artist picked, a
    // song or release of the service's that isn't on Genius's list for them is left out too (never your own files).
    val marks = remember(page, v, org.omarchy.music.ArtistShown.version) { org.omarchy.music.ArtistShown.marks(page.name) }
    val theirs = remember(gSongs) { gSongs?.takeIf { it.isNotEmpty() }?.let { org.omarchy.music.GeniusRules.judge(it) } }
    fun songShown(t: Track) = org.omarchy.music.ArtistShownRules.shown(marks[org.omarchy.music.ArtistShownRules.songKey(t.title)],
        theirs == null || yours(t) || theirs(t.title))
    fun albumShown(a: ArtistAlbum) = org.omarchy.music.ArtistShownRules.shown(marks[org.omarchy.music.ArtistShownRules.albumKey(a.al.title)],
        !a.streamed || a.own != null || (sorted?.notTheirs?.contains(a.al.id) != true && a.al.id !in folded))
    val all = allRaw.filter { songShown(it) }
    val top = topRaw.filter { songShown(it) }
    // Hide Genius-only (6.0.2, a button by Select): the releases only Genius lists are left out, for looking through
    // just what the service (and you) have. One choice for every artist's page, kept.
    val hideGenius = org.omarchy.music.Prefs.on(HIDE_GENIUS)
    // Duplicates (8.4.48, the owner's): a Genius release the page already has (under its own name or one close to it),
    // and the regular edition of an album whose deluxe one is there, are left out; the Duplicates button shows them.
    fun kindOf(a: ArtistAlbum): String = org.omarchy.music.ReleaseTabRules.artistKind(a.al.title, a.al.kind, a.al.sub,
        a.own?.let { runCatching { Music.releaseKind(it.first.title, it.second, it.first.id.startsWith("single:")) }.getOrNull() })
    val shownRaw = albumsRaw.filter { albumShown(it) }
    val dupes = remember(shownRaw, page.name) {
        val at = org.omarchy.music.ArtistDuplicates.hidden(shownRaw.map { org.omarchy.music.ArtistDuplicates.Release(it.al.title, it.al.sub,
            kindOf(it), it.genius, it.own != null) }, page.name)
        at.mapTo(HashSet()) { shownRaw[it] }
    }
    var showDupes by remember(page.name) { mutableStateOf(false) }
    val geniusOnly = shownRaw.count { it.genius && it !in dupes }
    val albums = shownRaw.filter { !(hideGenius && it.genius) && (showDupes || it !in dupes) }
    val everyShown = every?.filter { songShown(it) }
    // Features: only what you hid yourself is left out (Genius's list of their own songs has no say on these)
    fun featShown(t: Track) = marks[org.omarchy.music.ArtistShownRules.songKey(t.title)] != org.omarchy.music.ArtistShownRules.HIDE
    val featSongs = if (onlyMine) emptyList() else feats?.songs.orEmpty().filter { featShown(it) && (!onlyStream || !yours(it)) }
    val featAlbums = if (onlyMine) emptyList() else feats?.albums.orEmpty().filter {
        marks[org.omarchy.music.ArtistShownRules.albumKey(it.first.title)] != org.omarchy.music.ArtistShownRules.HIDE }
    val leftSongs = (allRaw + topRaw + every.orEmpty()).filter { !songShown(it) }.distinctBy { it.id }
    val leftAlbums = albumsRaw.filter { !albumShown(it) }
    var opening by remember(page) { mutableStateOf(false) }
    /** An album: yours opens your album's page (your files, their covers and tags); the service's is looked up first, and
     *  opens as your album when you have every song on it, else as the service's with your copy of each song you have. */
    fun openAlbum(a: ArtistAlbum) {
        if (a.genius) {   // one only Genius lists: names only, so its songs are asked for, then it opens
            if (opening) return
            opening = true
            Music.bg({ org.omarchy.music.GeniusSearch.albumSongs(a.al) }) { got, err ->
                opening = false
                if (got.isNullOrEmpty()) Music.toast(if (err != null) "Couldn't open it: ${err.message?.take(80)}" else "Genius lists no songs for “${a.al.title}”")
                else if (ui.pages.lastOrNull() == page) ui.pages += Ui.Page.AlbumPage(a.al, "genius", got)
            }
            return
        }
        val own = a.own
        val src = info?.source.orEmpty()
        if (!a.streamed || src.isEmpty()) {
            ui.pages += if (own != null) Ui.Page.AlbumPage(own.first, "local", own.second) else Ui.Page.AlbumPage(a.al, src)
            return
        }
        if (opening) return
        opening = true
        Music.bg({
            Music.yourCopies(Music.sources[src]?.album(a.al.id).orEmpty().map { if (it.album.isEmpty()) it.copy(album = a.al.title) else it })
        }) { res, _ ->
            opening = false
            if (ui.pages.lastOrNull() != page) return@bg   // you went somewhere else meanwhile
            val got = res.orEmpty()
            ui.pages += when {
                own != null && got.all { yours(it) } -> Ui.Page.AlbumPage(own.first, "local", own.second)
                got.isNotEmpty() -> Ui.Page.AlbumPage(a.al, src, got)
                else -> Ui.Page.AlbumPage(a.al, src)   // it tries again, and says what went wrong
            }
        }
    }
    fun pinOf(a: ArtistAlbum): org.omarchy.music.Pin? {
        val own = a.own
        return if (a.genius) null
            else if (a.streamed || own == null) org.omarchy.music.Pin("album", a.al.id, a.al.title, a.al.sub, a.al.thumb, info?.source.orEmpty())
            else org.omarchy.music.Pin("album", own.first.id, own.first.title, own.first.sub, source = "local")
    }
    /** With Everything showing (yours and streaming together): which of the two a release is, marked under its year
     *  as a song's format is: LOCAL when you have it (your files or downloads), STREAMING when it plays from a service. */
    fun whereBadge(a: ArtistAlbum): String? {
        if (onlyMine || onlyStream || a.genius) return null
        // Some of it yours and some not: both, with how many of each (once the release's songs are known: they are
        // asked for as the page loads, and the mark fills in then)
        folded.size   // (read so the marks are drawn again once the releases have been gone through)
        val all = if (a.streamed) org.omarchy.music.ArtistLookups.knownReleaseSongs(info?.source.orEmpty(), a.al.id)?.map { it.title } else null
        return org.omarchy.music.ReleaseRules.whereMark(all, a.own?.second.orEmpty().map { it.title })
    }
    // Picking releases (hold one, or Select): several albums, EPs and singles at once, to pin or hide them together,
    // or for Options on all their songs as anywhere else. A tap ticks one; the bar at the bottom has what to do.
    val picking = ui.pickingIn("artist-albums")
    val pickedAlbums = ui.albumsPicked
    androidx.compose.runtime.DisposableEffect(page) {
        onDispose { if (ui.pickWhere == "artist-albums" && ui.pickingAlbums) { ui.albumsPicked.clear(); ui.pickingAlbums = false } }
    }
    /** Tick a release (or untick it). Its songs are asked for, so Options has them: yours at once, a service's fetched. */
    fun pickAlbum(a: ArtistAlbum) {
        val id = a.al.id
        if (!ui.pickingIn("artist-albums")) ui.startPick("artist-albums")   // (asked now: Select all ticks many in one go)
        else if (id in pickedAlbums) { pickedAlbums.remove(id); return }
        pickedAlbums[id] = a.own?.second.orEmpty()
        if (a.own != null) return
        val src = info?.source.orEmpty()
        Music.bg({
            if (a.genius) org.omarchy.music.GeniusSearch.albumSongs(a.al)
            else Music.yourCopies(org.omarchy.music.ArtistLookups.releaseSongs(src, id).orEmpty().map { if (it.album.isEmpty()) it.copy(album = a.al.title) else it })
        }) { got, _ -> if (ui.pickingIn("artist-albums") && id in pickedAlbums && !got.isNullOrEmpty()) pickedAlbums[id] = got }
    }
    // Featured on and Left out hold songs and releases together: while songs are being picked there, a release is
    // ticked too (a tap, or Select all), and its songs are picked with the rest. ticked: which releases, with the songs
    // each brought (yours at once, a service's fetched), so unticking one takes them out again.
    val ticked = remember(page) { androidx.compose.runtime.mutableStateMapOf<String, List<Track>>() }
    if (!ui.selecting && ticked.isNotEmpty()) androidx.compose.runtime.SideEffect { ticked.clear() }
    fun tickRelease(id: String, songs: List<Track>, fetch: (() -> List<Track>?)? = null, keep: Boolean = false) {
        if (id in ticked) { if (!keep) ticked.remove(id)?.forEach { ui.selected.remove(it.id) }; return }
        if (!ui.selecting) ui.startSelecting(songs, null, null)
        ticked[id] = songs
        ui.selected.putAll(songs.associateBy { it.id })
        if (fetch != null) Music.bg({ fetch() }) { got, _ ->
            if (ui.selecting && id in ticked && !got.isNullOrEmpty()) { ticked[id] = got; ui.selected.putAll(got.associateBy { it.id }) } }
    }
    fun tickAlbum(a: ArtistAlbum, keep: Boolean = false) {
        val src = info?.source.orEmpty()
        tickRelease(a.al.id, a.own?.second.orEmpty(), if (a.own != null) null else ({
            if (a.genius) org.omarchy.music.GeniusSearch.albumSongs(a.al)
            else Music.yourCopies(org.omarchy.music.ArtistLookups.releaseSongs(src, a.al.id).orEmpty().map { if (it.album.isEmpty()) it.copy(album = a.al.title) else it })
        }), keep)
    }
    fun albumMenu(a: ArtistAlbum) {
        val own = a.own
        val pin = pinOf(a) ?: org.omarchy.music.Pin("album", a.al.id, a.al.title, a.al.sub, a.al.thumb, info?.source.orEmpty())
        val hidden = !albumShown(a)
        ui.choices = a.al.title to (if (a.genius) emptyList() else listOf(pinChoice(pin))) + listOf("Select" to { pickAlbum(a) },
            (if (hidden) "Show on ${page.name}'s page" else "Hide from ${page.name}'s page") to { org.omarchy.music.ArtistShown.albums(page.name, listOf(a.al.title), hide = !hidden) })
    }
    // Sorting, as on the other tabs (each list's sort is kept): the songs by album unless you pick another; the
    // releases and Every song in the order they come in unless you pick one.
    val songSorts = org.omarchy.music.songSorts(false)
    val sort = sortNow("artist-songs", songSorts, "album")
    val allShown = favShown("artist-songs", all)
    val mine = rememberSorted(allShown, sort) { d -> org.omarchy.music.sortTracks(allShown, sort, d) }
    val albumSort = sortNow("artist-albums", ARTIST_ALBUM_SORTS)
    // (a release you haven't got is known by its name and year only: by plays, length… the ones you have go first)
    val albumsSorted = rememberSorted(albums, albumSort) { d -> org.omarchy.music.sortGroups(albums, albumSort, d) { a ->
        org.omarchy.music.GroupFacts(a.al.title, songs = a.own?.second.orEmpty(),
            year = Regex("""\b(19|20)\d\d\b""").find(a.al.sub)?.value?.toInt()) } }
    // Your songs, as a list of songs or as your albums, EPs and singles of theirs (the dropdown by its Sort; kept)
    var songsView by remember { mutableStateOf(org.omarchy.music.Prefs.text("artist_songs_view").ifEmpty { "songs" }) }
    // The releases follow the same sort as the songs (the one menu): a song's sort as it fits a release (by title is
    // by the release's name; most played is the release whose songs you played most)
    val ownFit = remember(ownAlbums, marks) {
        ownAlbums.filter { marks[org.omarchy.music.ArtistShownRules.albumKey(it.first.title)] != org.omarchy.music.ArtistShownRules.HIDE } }
    val ownSort = when (sort) { "title", "album", "artist", "folder" -> "name"; "title-desc", "album-desc", "artist-desc", "folder-desc" -> "name-desc"; else -> sort }
    val ownShown = rememberSorted(ownFit, ownSort) { d ->
        org.omarchy.music.sortGroups(ownFit, ownSort, d) { a -> org.omarchy.music.GroupFacts(a.first.title, songs = a.second) } }
    // How often you played each song, shown on its row while a list is sorted by plays (worked out off the screen's thread)
    val byPlays = sort.startsWith("plays") || sortNow("artist-every", org.omarchy.music.songSorts(true)).startsWith("plays")
    val playData by androidx.compose.runtime.produceState<org.omarchy.music.SortData?>(null, byPlays, Music.musicVersion) {
        value = if (!byPlays) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { Music.sortData("plays") }.getOrNull() }
    }
    fun playsText(n: Int) = "%,d play%s".format(n, if (n != 1) "s" else "")
    fun playsOf(t: Track) = playData?.plays?.invoke(t) ?: t.plays
    val everySorts = org.omarchy.music.songSorts(true)
    val everySort = sortNow("artist-every", everySorts)
    val everyList = everyShown?.let { l -> rememberSorted(l, everySort) { d -> org.omarchy.music.sortTracks(l, everySort, d) } }
    // Kept for the next time the page is opened (coming back from an album, or the same artist again soon)
    androidx.compose.runtime.SideEffect {
        val i = info
        // (only once the songs and albums are this music's, not what the page showed while they were gathered)
        if (i != null && (kept != null || (awayReady("artist songs ${page.name}", listOf(Music.musicVersion, Music.artistPicks)) &&
                awayReady("artist albums ${page.name}", listOf(Music.songsVersion, Music.savedVersion, Music.artistPicks))))) {
            if (artistSnaps.size > 12) artistSnaps.remove(artistSnaps.keys.first())
            artistSnaps[snapKey] = ArtistSnap(snap?.takeIf { it.info === i }?.at ?: System.currentTimeMillis(), i, choices, every, everyFor, gChoices, gPick, gId, gSongs, sorted, gAlbums, feats, folded, Music.musicVersion, songs, ownAlbums)
        }
    }
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    // The page's sections fold open and shut, as Settings' do, and are all shut when the page opens: a list of what
    // there is to look through (their albums and singles, featured on, every song, your songs, top songs, what's
    // left out), and you open the one you want. Which are open is kept for the page, so Back finds it as you left it.
    val placeKey = LocalPlace.current
    var open by remember(placeKey) { mutableStateOf(artistOpen[placeKey] ?: emptySet()) }
    fun isOpen(k: String) = k in open
    fun toggle(k: String) {
        open = if (k in open) open - k else open + k
        if (artistOpen.size > 300) artistOpen.clear()
        artistOpen[placeKey] = open
    }
    // Concerts: their coming shows, asked for when the section is opened (only with a key of yours in Settings › Remote & sync);
    // also when Setlists is, so it knows their next show
    val concertsOn = org.omarchy.music.Concerts.on
    val concertsWanted = isOpen("concerts") || isOpen("setlists")
    val concerts by androidx.compose.runtime.produceState<Pair<List<org.omarchy.music.ConcertRules.Concert>?, String>>(null to "", page.name, concertsOn, concertsWanted) {
        if (!concertsOn || !concertsWanted) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { org.omarchy.music.Concerts.find(page.name) to "" }.getOrElse { null to (it.message ?: "Ticketmaster couldn't be reached") } }
    }
    // Setlists: their recent shows' songs from setlist.fm, asked for when Setlists (or Concerts, for each show's setlist) is
    // opened, with a key of yours; a setlist opened shows over the page
    val setlistsOn = org.omarchy.music.Setlists.on
    val setlistsWanted = isOpen("setlists") || isOpen("concerts")
    val setlists by androidx.compose.runtime.produceState<Pair<List<org.omarchy.music.SetlistRules.Setlist>?, String>>(null to "", page.name, setlistsOn, setlistsWanted) {
        if (!setlistsOn || !setlistsWanted) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { org.omarchy.music.Setlists.find(page.name) to "" }.getOrElse { null to (it.message ?: "setlist.fm couldn't be reached") } }
    }
    var setlistOpen by remember(page.name) { mutableStateOf<SetlistView?>(null) }
    setlistOpen?.let { SetlistDialog(page.name, it) { setlistOpen = null } }
    // Picking releases: what the bar at the bottom offers for the ones ticked (besides Options for all their songs).
    // Said from the page itself, not from a row of its list: a row is only there while it's on the screen, and far
    // down the list the bar was left with options made before anything was ticked (Hide did nothing). Each option
    // looks at what is ticked at the moment it's tapped.
    if (picking) {
        fun ticked() = (albumsRaw + ownAlbums.map { ArtistAlbum(it.first, it, streamed = false) }).filter { it.al.id in pickedAlbums }.distinctBy { it.al.id }
        fun done() { pickedAlbums.clear(); ui.pickingAlbums = false }
        val now = ticked()
        val bar = listOfNotNull<Pair<String, () -> Unit>>(
            if (now.any { a -> pinOf(a)?.let { !Music.pinned(it) } == true }) "Pin" to {
                val n = ticked().count { a -> pinOf(a)?.let { p -> if (!Music.pinned(p)) { Music.togglePin(p); true } else false } == true }
                Music.toast("%,d release%s pinned".format(n, if (n != 1) "s" else "")); done() } else null,
            if (now.any { albumShown(it) }) "Hide from ${page.name}'s page" to {
                val l = ticked().filter { albumShown(it) }
                org.omarchy.music.ArtistShown.albums(page.name, l.map { it.al.title }, hide = true); done() } else null,
            if (now.any { !albumShown(it) }) "Show on ${page.name}'s page" to {
                val l = ticked().filter { !albumShown(it) }
                org.omarchy.music.ArtistShown.albums(page.name, l.map { it.al.title }, hide = false); done() } else null)
        androidx.compose.runtime.SideEffect { ui.pickNoun = "releases"; ui.pickExtra = bar }
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { BackRow(page.name) { ui.pages.removeAt(ui.pages.lastIndex) } }
        item { ArtistFromMenu(from) { ArtistFrom.pick(it) } }
        val i = info
        // Two bands with one name: which one this page is (kept: the name means that one from now on)
        if (choices.size > 1 && i != null) item {
            var open by remember { mutableStateOf(false) }
            val now = org.omarchy.music.ArtistLookups.picked(page.name)?.second ?: i.id
            Box(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Chip("${choices.size} artists are called ${page.name}: which one? ▾", false) { open = true }
                DropdownMenu(open, { open = false }, containerColor = C.light) {
                    choices.forEach { c ->
                        DropdownMenuItem({ Text((if (c.id == now) "✓  " else "     ") + c.name + (if (c.hint.isNotEmpty()) " · ${c.hint}" else ""), style = T.body) }, {
                            open = false
                            if (c.id != now) { org.omarchy.music.ArtistLookups.pick(page.name, i.source, c.id); info = null; reload++ }
                        })
                    }
                }
            }
        }
        // Genius's word on whose songs these are (shown when Genius has more than one artist of this name, or you
        // picked one): only what's on that artist's list on Genius stays; Off shows all the service has.
        if (gChoices.size > 1 || gPick != null) item {
            var open by remember { mutableStateOf(false) }
            val name = gChoices.firstOrNull { it.id == gPick }?.name
            Column(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Box {
                    Chip(if (gPick == null) "Mixed with another ${page.name}? Sort with Genius ▾" else "Sorted with Genius${name?.let { ": $it" } ?: ""} ▾", gPick != null) { open = true }
                    DropdownMenu(open, { open = false }, containerColor = C.light) {
                        DropdownMenuItem({ Text((if (gPick == null) "✓  " else "     ") + "Off · show all the service has", style = T.body) }, {
                            open = false; if (gPick != null) org.omarchy.music.GeniusArtists.pick(page.name, null) })
                        gChoices.forEach { c ->
                            DropdownMenuItem({ Text((if (c.id == gPick) "✓  " else "     ") + c.name + (if (c.hint.isNotEmpty()) " · ${c.hint}" else ""), style = T.body) }, {
                                open = false; if (c.id != gPick) { every = null; everyAt = null; org.omarchy.music.GeniusArtists.pick(page.name, c.id) } })
                        }
                    }
                }
                val at = sortAt
                if (gPick != null && gFailed) Text("Genius couldn't be reached: showing all the service has", style = T.sub)
                else if (at != null) Text("Going through their releases with Genius's list… ${at.first} of ${at.second}", style = T.sub)
            }
        }
        item {
            Row(Modifier.padding(12.dp)) {
                RoundArt(artistArt(page.name, i?.thumb ?: ""), 112.dp)
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(i?.name ?: page.name, style = T.title.copy(fontSize = T.title.fontSize * 1.3f))
                    val st = org.omarchy.music.Stats.artist(page.name)
                    Text(listOfNotNull(st?.plays?.takeIf { it > 0 }?.let { "%,d plays".format(it) },
                        all.size.takeIf { it > 0 }?.let { "$it song${if (it != 1) "s" else ""}" },
                        i?.let { "from ${SOURCES[it.source]}" } ?: if (failed == null) "looking them up…" else null).joinToString(" · "), style = T.sub)
                    val bio = pics?.bio.orEmpty()
                    if (bio.isNotEmpty()) {
                        Text(bio, style = T.sub, maxLines = if (morePics) Int.MAX_VALUE else 9, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp).clickable { morePics = !morePics })
                        if (pics!!.bioUrl.isNotEmpty()) Text("More on ${pics.bioFrom.ifEmpty { "the web" }}", style = T.sub.copy(color = C.accent),
                            modifier = Modifier.padding(top = 4.dp).clickable { links.openUri(pics.bioUrl) })
                        if (!remember(page, v) { org.omarchy.music.Pictures.bioIsPicked(page.name) }) Text("Wrong artist? Pick the right bio…", style = T.sub.copy(color = C.accent),
                            modifier = Modifier.padding(top = 4.dp).clickable { ui.artistBioFor = page.name })
                    } else if (pics == null) Text("Looking for their bio…", style = T.sub, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (mine.isNotEmpty()) {
                    Pill("Play") { Music.playFrom(mine, 0, false) }
                    Pill("Shuffle") { Music.playList(mine, shuffled = true) }
                }
                PinPill(org.omarchy.music.Pin("artist", page.name, page.name, thumb = i?.thumb ?: "", source = page.prefer ?: ""))
                Pill("Change picture…", quiet = true) { ui.artistPictureFor = page.name }
                Pill("Change bio…", quiet = true) { ui.artistBioFor = page.name }
                Pill("Discovery playlist", quiet = true) { askDiscovery(ui, page.name) }
                Pill("Create artist playlist", quiet = true) { askArtistPlaylist(ui, page.name) }
                Pill("Merge into…", quiet = true) { ui.mergeArtist = page.name }
                // (9.0.5) …and taken back: each artist merged into this one can be their own again
                for (was in remember(page.name, Music.artistPicks, Music.musicVersion) { org.omarchy.music.StatPicks.mergedInto(page.name) })
                    Pill("Separate $was again", quiet = true) { ui.confirm = ("$was was merged into ${page.name}. Make $was an artist of their own again? Their plays count as theirs again, " +
                        "and they get their own page. Your files stay as they are.") to { org.omarchy.music.StatPicks.unmergeArtist(was); Music.toast("$was is an artist of their own again") } }
            }
        }
        // Their albums, singles and EPs first (8.4.48, the owner's: "an albums drop down, a singles drop down, and an EPs
        // drop down, separating all of them for easier view"), every one of them; then every song; then your songs and
        // their top songs. Each drop-down has its own Select all; Select, the sort and Hide Genius-only are shared.
        val byKind = albumsSorted.groupBy { kindOf(it) }
        val kinds = listOf("albums" to "album", "singles" to "single", "eps" to "ep")
        val names = mapOf("albums" to "Albums", "singles" to "Singles", "eps" to "EPs")
        for ((fold, kind) in kinds) {
            val these = byKind[kind].orEmpty()
            // (Hide Genius-only hid them all: the Albums drop-down stays, so its button can bring them back)
            val foldDupes = dupes.count { kindOf(it) == kind && !(hideGenius && it.genius) }
            if (these.isEmpty() && foldDupes == 0 && !(fold == "albums" && hideGenius && geniusOnly > 0)) continue
            item { ArtistFold(if (onlyMine) "Your " + names[fold]!!.let { if (it == "EPs") it else it.lowercase() } else names[fold]!!,
                "%,d".format(these.size), isOpen(fold) || picking) { toggle(fold) } }
            if (!(isOpen(fold) || picking)) continue
            if (picking && fold == kinds.firstOrNull { byKind[it.second].orEmpty().isNotEmpty() }?.first)
                item { Section(if (pickedAlbums.isEmpty()) "PICK RELEASES: A TAP TICKS ONE" else "${pickedAlbums.size} PICKED") }
            val shown = ranked(ui, ShownGroups.of("artist-albums", these, key = "artist-albums|${page.name}|$kind") { { it.own?.second.orEmpty() } }.filter { fits(ui, it.al.title, it.al.sub) }, by = { it.al.sub }) { it.al.title }
            if (!picking) item { Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Select", false) { ui.startPick("artist-albums") }; SortMenu("artist-albums", ARTIST_ALBUM_SORTS); FavMenu("artist-albums", noun = "releases")
                // Only what the service and you have: the releases only Genius lists hidden (shown when there are some)
                if (geniusOnly > 0) Chip(if (hideGenius) "Genius-only hidden ($geniusOnly)" else "Hide Genius-only ($geniusOnly)", hideGenius) {
                    org.omarchy.music.Prefs.set(HIDE_GENIUS, !hideGenius) }
                // Duplicates: the Genius copies and regular editions left out, shown again (lit) or hidden
                if (foldDupes > 0) Chip("Duplicates ($foldDupes)", showDupes) { showDupes = !showDupes }
                // Select all: every release listed here ticked (this drop-down's only)
                if (shown.isNotEmpty()) Chip("Select all", false) { ui.startPick("artist-albums"); shown.forEach { pickAlbum(it) } } } }
            shownNote("artist-albums", "releases", shown, key = "artist-albums|${page.name}|$kind")
            // Hold a release: picking starts with it ticked (its own menu is then the bar's); picking, a tap ticks
            laidOutItems(shown, ui, key = { "a$fold-" + shown[it].al.id + "#" + it }, names = { shown[it].al.title }, row = { j ->
                val a = shown[j]
                PlaylistRow(a.al, a.ownCover(), onLongClick = { if (picking) albumMenu(a) else pickAlbum(a) },
                    checked = if (picking) a.al.id in pickedAlbums else null, badge = whereBadge(a)) { if (picking) pickAlbum(a) else openAlbum(a) }
            }) { j, mod, compact ->
                val a = shown[j]
                Tile(a.ownCover() ?: a.al.thumb.ifEmpty { null }, a.al.title, a.al.sub, mod, compact, extra = whereBadge(a)?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty(),
                    ico = Ico.DISC, lit = picking && a.al.id in pickedAlbums,
                    onLongClick = { if (picking) albumMenu(a) else pickAlbum(a) }) { if (picking) pickAlbum(a) else openAlbum(a) }
            }
        }
        // Featured on: songs by others that credit them, between their releases and every song of their own. A list
        // of songs; a release only when all of it features them (rare).
        if (featAlbums.isNotEmpty() || featSongs.isNotEmpty()) {
            item { ArtistFold("Featured on", "%,d".format(featAlbums.size + featSongs.size), isOpen("feat")) { toggle("feat") } }
            if (isOpen("feat")) {
            val src = i?.source.orEmpty()
            // Hold a release: Select ticks it (picking already: a hold ticks it straight away)
            fun featHold(al: Album, songs: List<Track>) {
                if (ui.selecting) tickRelease(al.id, Music.yourCopies(songs))
                else ui.choices = al.title to listOf("Select" to { tickRelease(al.id, Music.yourCopies(songs)) },
                    "Hide from ${page.name}'s page" to { org.omarchy.music.ArtistShown.albums(page.name, listOf(al.title), hide = true) })
            }
            // Select all: every release and every song in this drop-down
            item { Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                val allIn = ui.selecting && featAlbums.all { it.first.id in ticked } && featSongs.all { it.id in ui.selected }
                Chip(if (allIn) "Deselect all" else "Select all", allIn) {
                    if (allIn) { featAlbums.forEach { tickRelease(it.first.id, emptyList()) }; featSongs.forEach { ui.selected.remove(it.id) } }
                    else {
                        if (!ui.selecting) ui.startSelecting(featSongs, null, null)
                        ui.selected.putAll(featSongs.associateBy { it.id })
                        featAlbums.forEach { (al, songs) -> tickRelease(al.id, Music.yourCopies(songs), keep = true) }
                    }
                } } }
            laidOutItems(featAlbums, ui, key = { "af-" + featAlbums[it].first.id + "#" + it }, names = { featAlbums[it].first.title }, row = { j ->
                val (al, songs) = featAlbums[j]
                PlaylistRow(al, null, onLongClick = { featHold(al, songs) }, checked = if (ui.selecting) al.id in ticked else null) {
                    if (ui.selecting) tickRelease(al.id, Music.yourCopies(songs)) else ui.pages += Ui.Page.AlbumPage(al, src, Music.yourCopies(songs)) }
            }) { j, mod, compact ->
                val (al, songs) = featAlbums[j]
                Tile(al.thumb.ifEmpty { null }, al.title, al.sub, mod, compact, ico = Ico.DISC, lit = ui.selecting && al.id in ticked,
                    onLongClick = { featHold(al, songs) }) {
                    if (ui.selecting) tickRelease(al.id, Music.yourCopies(songs)) else ui.pages += Ui.Page.AlbumPage(al, src, Music.yourCopies(songs)) }
            }
            tracks(featSongs, ui, "artist", section = "artist-feat") { t -> t.album }
        } }
        // Every song they have, always (no button to ask for it): the songs of all their releases, and of the
        // compilations they're on, each once; with a Genius artist picked, the ones only Genius lists too. It fills
        // in a moment after the page opens (each release is asked for).
        if (i != null && !onlyMine && (i.albums.isNotEmpty() || i.also.isNotEmpty() || gSongs?.isNotEmpty() == true)) {
            val list = everyList
            val at = everyAt
            // How much of it is here: each song once (the list has each once, however many releases it's on), the ones
            // you hid off the page not counted; kept for the Artists tab
            // (your unreleased songs aren't counted: the count is of what can be streamed and downloaded)
            val have = list?.let { l -> l.filter { !runCatching { org.omarchy.music.Unreleased.has(it) }.getOrDefault(false) }
                .distinctBy { org.omarchy.music.ArtistShownRules.songKey(it.title) } }
            val counted = have?.let { l -> l.count { yours(it) } to l.count { !yours(it) } }
            // (kept as soon as it's counted: the list's heading below is drawn once it is)
            if (counted != null && have.isNotEmpty()) item(key = "every-count") { androidx.compose.runtime.LaunchedEffect(counted) {
                org.omarchy.music.ReleaseCounts.put(org.omarchy.music.ReleaseCounts.artistKey(page.name), counted.first, counted.second) } }
            // (while the list is gone through again, the count kept from last time, at once)
            val kept = org.omarchy.music.ReleaseCounts.of(org.omarchy.music.ReleaseCounts.artistKey(page.name))
            item { ArtistFold("Every song", if (list != null) "%,d".format(have?.size ?: list.size) + (counted?.let { " · " + org.omarchy.music.ReleaseCounts.text(it) } ?: "")
                else kept?.let { "%,d · ".format(it.first + it.second) + org.omarchy.music.ReleaseCounts.text(it) } ?: "…", isOpen("every")) { toggle("every") } }
            if (isOpen("every")) {
            if (list == null) item {
                Text(if (at != null) "Going through their releases… ${at.first} of ${at.second}" else "Going through their releases…", style = T.sub,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            } else if (list.isEmpty()) item { Text("No songs could be listed", style = T.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
            else {
                item { Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SortMenu("artist-every", everySorts); FavMenu("artist-every"); SelectAll(ui, FavShown.only("artist-every", list)) } }
                // Sorted by plays: each song's plays first, then its album
                val everyByPlays = everySort.startsWith("plays")
                tracks(list, ui, "artist", section = "artist-every", fav = "artist-every") { t -> if (everyByPlays) listOf(playsText(playsOf(t)), t.album).filter { it.isNotEmpty() }.joinToString(" · ") else t.album }
            }
        } }
        if (all.isNotEmpty()) {   // (the songs before Show: its buttons stay when Show leaves none)
            item { ArtistFold(if (onlyStream) "Streaming songs you've played" else "Your songs", "%,d".format(mine.size), isOpen("mine")) { toggle("mine") } }
            if (isOpen("mine")) {
            // As songs, or as your releases of theirs: with a big discography, tapping the album beats scrolling to it
            val asReleases = songsView == "releases" && !onlyStream && ownShown.isNotEmpty()
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!onlyStream && ownAlbums.isNotEmpty()) {
                        var open by remember { mutableStateOf(false) }
                        val names = linkedMapOf("songs" to "Songs", "releases" to "Albums, EPs and singles")
                        Box {
                            Chip("Show: ${names[if (asReleases) "releases" else "songs"]} ▾", false) { open = true }
                            DropdownMenu(open, { open = false }, containerColor = C.light) {
                                names.forEach { (k, l) ->
                                    DropdownMenuItem({ Text((if (k == (if (asReleases) "releases" else "songs")) "✓  " else "     ") + l, style = T.body) }, {
                                        open = false; songsView = k; org.omarchy.music.Prefs.setText("artist_songs_view", k) })
                                }
                            }
                        }
                    }
                    SortMenu("artist-songs", songSorts, "album")   // one sort for both: the releases follow it
                    FavMenu("artist-songs")
                    if (!asReleases) SelectAll(ui, mine)
                }
            }
            if (asReleases) {
                laidOutItems(ownShown, ui, key = { "ao-" + ownShown[it].first.id + "#" + it }, names = { ownShown[it].first.title }, row = { j ->
                    val a = ArtistAlbum(ownShown[j].first, ownShown[j], streamed = false)
                    // Sorted by plays: how often you played its songs, by its name
                    val al = if (sort.startsWith("plays")) a.al.copy(sub = listOf(a.al.sub, playsText(a.own!!.second.sumOf { playsOf(it) })).filter { it.isNotEmpty() }.joinToString(" · ")) else a.al
                    PlaylistRow(al, a.ownCover(), onLongClick = { albumMenu(a) }) { openAlbum(a) }
                }) { j, mod, compact ->
                    val a = ArtistAlbum(ownShown[j].first, ownShown[j], streamed = false)
                    Tile(a.ownCover() ?: a.al.thumb.ifEmpty { null }, a.al.title, a.al.sub, mod, compact, ico = Ico.DISC,
                        onLongClick = { albumMenu(a) }) { openAlbum(a) }
                }
            } else { favNone("artist-songs", mine); tracks(mine, ui, "artist") { t -> playsText(playsOf(t)) } }
        } }
        if (onlyMine && all.isEmpty() && albums.isEmpty()) item { Empty("None of their music is yours yet",
            "You have no downloads or files of ${page.name}'s. Pick “Everything” at the top to see their songs on the streaming services.") }
        when {
            i == null && failed == null -> if (!onlyMine) item { Section("LOADING…") }
            i == null -> if (!onlyMine && all.isEmpty() && albums.isEmpty()) item { Empty("Couldn't find them", failed ?: "") }
            top.isNotEmpty() -> {
                item { ArtistFold(if (onlyMine) "Your copies of their top songs"
                    else "Top songs" + (if (i.topSource != i.source) " · ${SOURCES[i.topSource]}" else ""), "%,d".format(top.size), isOpen("top")) { toggle("top") } }
                if (isOpen("top")) {
                    item { Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) { SelectAll(ui, top) } }
                    tracks(top, ui, "artist", radio = true, section = "artist-top")
                }
            }
        }
        // What's left out of the page: hidden by you, or not on Genius's list. Nothing is gone; any of it can be put back.
        if (concertsOn) {
            val (shows, why) = concerts
            item { ArtistFold("Concerts", if (shows != null) "%,d".format(shows.size) else "", isOpen("concerts")) { toggle("concerts") } }
            if (isOpen("concerts")) {
                val city = org.omarchy.music.Concerts.city()
                if (shows == null) item { Text(why.ifEmpty { "Looking at Ticketmaster's listings…" }, style = T.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                else if (shows.isEmpty()) item { Text("No shows listed" + (if (city.isNotEmpty()) " in $city (Settings › Remote & sync › Concert dates has the city)" else "") +
                    ". Ticketmaster lists only the shows it sells", style = T.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                else items(shows.size, key = { "concert-" + shows[it].date + shows[it].venue }) { i ->
                    val sh = shows[i]
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 1.dp).clip(R.card)
                        .clickable(enabled = sh.url.isNotEmpty()) { runCatching { links.openUri(sh.url) } }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(org.omarchy.music.ConcertRules.line(sh), style = T.body)
                            Text(listOf(sh.name, sh.country).filter { it.isNotBlank() }.joinToString(" · "), style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (setlistsOn) SetlistLink(page.name, sh, setlists.first) { setlistOpen = it }
                        if (sh.url.isNotEmpty()) Text("Tickets ›", style = T.sub.copy(color = C.accent))
                    }
                }
            }
        }
        // Setlists: the songs of their recent shows and what they've been playing on this tour (without a key, how to get one)
        item { ArtistFold("Setlists", setlists.first?.let { "%,d".format(it.size) } ?: "", isOpen("setlists")) { toggle("setlists") } }
        if (isOpen("setlists")) {
            val today = java.time.LocalDate.now().toString()
            setlistItems(page.name, setlistsOn, setlists, concerts.first?.firstOrNull { it.date >= today }) { setlistOpen = it }
        }
        // (features hidden by you are among them, to put back)
        val leftFeats = feats?.songs.orEmpty().filter { !featShown(it) }
        val left = leftSongs.size + leftAlbums.size + leftFeats.size
        if (left > 0) {
            item { ArtistFold("Left out of this page", "%,d".format(left), isOpen("left")) { toggle("left") } }
            if (isOpen("left")) {
                // Select all: every release and every song in this drop-down
                item { Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                    val songsLeft = (leftSongs + leftFeats).distinctBy { it.id }
                    val allIn = ui.selecting && leftAlbums.all { it.al.id in ticked } && songsLeft.all { it.id in ui.selected }
                    Chip(if (allIn) "Deselect all" else "Select all", allIn) {
                        if (allIn) { leftAlbums.forEach { tickAlbum(it) }; songsLeft.forEach { ui.selected.remove(it.id) } }
                        else {
                            if (ui.pickingAlbums) { ui.albumsPicked.clear(); ui.pickingAlbums = false }
                            if (!ui.selecting) ui.startSelecting(songsLeft, null, null)
                            ui.selected.putAll(songsLeft.associateBy { it.id })
                            leftAlbums.forEach { tickAlbum(it, keep = true) }
                        }
                    } } }
                item { Text("Hidden by you" + (if (theirs != null) ", not on Genius's list for them" else "") + ", or a single that is on an album or EP already. A song's Options (an album's menu) has “Show on ${page.name}'s page”.",
                    style = T.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) }
                laidOutItems(leftAlbums, ui, key = { "al-" + leftAlbums[it].al.id + "#" + it }, names = { leftAlbums[it].al.title }, row = { j ->
                    val a = leftAlbums[j]
                    // (songs being picked: a release is ticked with them; else its own picking, as in Albums and singles)
                    PlaylistRow(a.al, a.ownCover(), onLongClick = { if (ui.selecting) tickAlbum(a) else if (picking) albumMenu(a) else pickAlbum(a) },
                        checked = if (ui.selecting) a.al.id in ticked else if (picking) a.al.id in pickedAlbums else null) {
                        if (ui.selecting) tickAlbum(a) else if (picking) pickAlbum(a) else openAlbum(a) }
                }) { j, mod, compact ->
                    val a = leftAlbums[j]
                    Tile(a.ownCover() ?: a.al.thumb.ifEmpty { null }, a.al.title, a.al.sub, mod, compact, ico = Ico.DISC,
                        lit = if (ui.selecting) a.al.id in ticked else picking && a.al.id in pickedAlbums,
                        onLongClick = { if (ui.selecting) tickAlbum(a) else if (picking) albumMenu(a) else pickAlbum(a) }) {
                        if (ui.selecting) tickAlbum(a) else if (picking) pickAlbum(a) else openAlbum(a) }
                }
                val leftList = (leftSongs + leftFeats).distinctBy { it.id }
                tracks(leftList, ui, "artist-left", section = "artist-left") { t -> t.album }
            }
        }
    }
}

/** An album on an artist's page: the service's (streamed) or one of yours, with your copy of it (album, songs) if you have one. */
private val ARTIST_ALBUM_SORTS = org.omarchy.music.groupSorts(withOrder = true)

/** What an artist's page found, kept in memory for a while so the page shows at once the next time. */
private class ArtistSnap(val at: Long, val info: ArtistInfo, val choices: List<org.omarchy.music.ArtistChoice>, val every: List<Track>?, val everyFor: String?,
                         val gChoices: List<org.omarchy.music.ArtistChoice>, val gPick: String?, val gId: String?,
                         val gSongs: List<org.omarchy.music.GeniusRules.Hit>?, val sorted: org.omarchy.music.GeniusArtists.Sorted?,
                         val gAlbums: List<Album>, val feats: org.omarchy.music.FeatureRules.Featured?, val folded: Set<String>,
                         val musicVer: Int, val songs: List<Track>, val ownAlbums: List<Pair<Album, List<Track>>>)
private val artistSnaps = LinkedHashMap<String, ArtistSnap>()

/** Which of each artist page's sections are open (by the page: [LocalPlace]). */
private val artistOpen = HashMap<String, Set<String>>()

/** A section of an artist's page: a row with its name, how many it holds, and an arrow that folds it open or shut,
 *  as a section of Settings. */
@Composable
internal fun ArtistFold(title: String, count: String, open: Boolean, onClick: () -> Unit) {
    val bg = if (C.apple && C.isLight) androidx.compose.ui.graphics.Color(0xFFF2F2F7) else C.card
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).clip(R.card).background(bg).clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = T.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), modifier = Modifier.weight(1f))
        if (count.isNotEmpty()) Text(count, style = T.sub, modifier = Modifier.padding(end = 10.dp))
        Text(if (open) "▾" else "▸", style = T.sub)
    }
}

/** (genius: one only Genius lists, added so the discography is whole.) */
private data class ArtistAlbum(val al: Album, val own: Pair<Album, List<Track>>?, val streamed: Boolean, val genius: Boolean = false) {
    /** Your copy's cover (the one in its files), or null. */
    fun ownCover(): Any? = own?.second?.firstOrNull()?.let { artModel(it) }
}

/** Which of an artist's songs are meant: everything, only your music, or only streaming. One choice, kept, for the
 *  Artists tab (what selecting artists takes: their songs for a playlist, the queue…) and for an artist's own page;
 *  changed in either, it is the other's too. */
internal object ArtistFrom {
    private val state by lazy { mutableStateOf(org.omarchy.music.ArtistFromRules.of(org.omarchy.music.Prefs.text(Music.ARTIST_PAGE_FROM))) }
    val now: String get() = state.value
    fun pick(v: String) { state.value = org.omarchy.music.ArtistFromRules.of(v); org.omarchy.music.Prefs.setText(Music.ARTIST_PAGE_FROM, state.value) }

    private fun yours(t: Track) = t.isFile || t.file != null || Music.lib.has(t.id)
    /** The artist's songs the choice means (of the ones you played or have: [Music.artistSongs]). */
    fun songs(name: String): List<Track> { val from = now; return Music.artistSongs(name).filter { org.omarchy.music.ArtistFromRules.keeps(from, yours(it)) } }
}

/** Discovery playlist asks each time which songs it is made of: the artist's songs you haven't downloaded (to go through
 *  what isn't on the device, whether or not you stream it from a playlist), or the ones you have nowhere at all (not
 *  downloaded and in none of your playlists or favorites: what is really new to you). */
internal fun askDiscovery(ui: Ui, artist: String) {
    val R = org.omarchy.music.DiscoveryRules
    ui.choices = "Discovery playlist for $artist: which songs?" to listOf(
        "Their songs I haven't downloaded" to { Music.makeDiscovery(artist, R.NOT_DOWNLOADED) },
        "Their songs I don't have anywhere (not downloaded, and in none of my playlists or favorites)" to { Music.makeDiscovery(artist, R.NOWHERE) })
}

/** Create artist playlist asks each time which songs it is made of (it was a switch in Settings, set once for every
 *  artist): only the ones on this device, or every song of theirs, the streaming service's too. With every song, your
 *  own copy of a song is always the one taken; the streamed one only for songs you haven't got. */
internal fun askArtistPlaylist(ui: Ui, name: String) {
    ui.choices = "Create the playlist “$name” with" to listOf(
        "Only the songs I have on this $DEVICE" to { Music.makeArtistPlaylist(name, withStreams = false) },
        "Every song of theirs, streaming ones too (my own copy wherever I have one)" to { Music.makeArtistPlaylist(name, withStreams = true) })
}

/** Any list that can hold both your own songs and streaming ones (a playlist, Favorites, Recently played, Listen later,
 *  Most played, Skips): the same dropdown, each list's choice its own and kept. Everything, only your music, or only
 *  streaming: what is shown, and so what Play, Shuffle and Select all take. */
internal object ListFrom {
    private val kept = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private fun pref(key: String) = "list_from_$key"
    fun of(key: String): String = kept[key] ?: org.omarchy.music.ArtistFromRules.of(org.omarchy.music.Prefs.text(pref(key)))
    fun pick(key: String, v: String) { val now = org.omarchy.music.ArtistFromRules.of(v); kept[key] = now; org.omarchy.music.Prefs.setText(pref(key), now) }
    fun yours(t: Track) = t.isFile || t.file != null || Music.lib.has(t.id)
    fun filter(key: String, list: List<Track>): List<Track> {
        val from = of(key)
        return if (from == org.omarchy.music.ArtistFromRules.ALL) list else list.filter { org.omarchy.music.ArtistFromRules.keeps(from, yours(it)) }
    }
    /** Whether the list holds both kinds (only then is there anything to choose between). */
    fun mixed(list: List<Track>): Boolean { var mine = false; var other = false
        for (t in list) { if (yours(t)) mine = true else other = true; if (mine && other) return true }
        return false }
}

/** The dropdown for a list of both kinds ([ListFrom]): shown when the list has both, or when a choice other than
 *  everything is on (so it can always be put back). all: the list before the choice. */
@Composable
internal fun ListFromMenu(key: String, all: List<Track>) {
    val from = ListFrom.of(key)
    if (from == org.omarchy.music.ArtistFromRules.ALL && !remember(all) { ListFrom.mixed(all) }) return
    ArtistFromMenu(from) { ListFrom.pick(key, it) }
}

/** The dropdown at the top of the Artists tab and of an artist's page: everything (streaming and yours), only your music
 *  (downloads and files), or only streaming. */
@Composable
private fun ArtistFromMenu(from: String, pick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val names = org.omarchy.music.ArtistFromRules.NAMES
    Box(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
        Chip("${names[from] ?: "Everything (streaming and yours)"} ▾", false) { open = true }
        DropdownMenu(open, { open = false }, containerColor = C.light) {
            names.forEach { (k, l) ->
                DropdownMenuItem({ Text((if (k == from) "✓  " else "     ") + l, style = T.body) }, { open = false; pick(k) })
            }
        }
    }
}

@Composable
internal fun AlbumPage(ui: Ui, page: Ui.Page.AlbumPage) {
    var tracks by remember(page) { mutableStateOf<List<Track>?>(null) }
    // Your own album: its songs you haven't got, at the very bottom (Download missing tracks…).
    var missing by remember(page) { mutableStateOf<List<org.omarchy.music.MissingSong>>(emptyList()) }
    var picking by remember(page) { mutableStateOf(false) }
    // …each found on your streaming service, so it plays, queues and can be picked like any streamed song
    var streams by remember(page) { mutableStateOf<List<Pair<org.omarchy.music.MissingSong, Track>>>(emptyList()) }
    val artist = page.tracks?.firstOrNull()?.artist?.let { org.omarchy.music.splitArtists(it).firstOrNull() ?: it } ?: ""
    LaunchedEffect(page, missing) {
        streams = emptyList()
        val want = missing
        if (want.isNotEmpty()) Music.bg({ org.omarchy.music.AlbumMissing.streams(artist, page.album.title, want) }) { got, _ -> if (missing == want) streams = got.orEmpty() }
    }
    // An EP of yours (as the EPs tab sorts it) says EP in its missing section, and is looked for as an EP
    val kind = remember(page) {
        page.tracks?.takeIf { page.source == "local" && it.isNotEmpty() }
            ?.let { runCatching { Music.releaseKind(page.album.title, it, page.album.id.startsWith("single:")) }.getOrNull() } ?: "album"
    }
    // Refresh (the pill under its name) reads it again; an album of yours also reads itself again as your music
    // changes, so a missing song you download comes in at its place.
    var reload by remember(page) { mutableStateOf(0) }
    var shown by remember(page) { mutableStateOf(page.album) }   // the album as it is named now (its tags may change while its page is open)
    var said by remember(page) { mutableStateOf(0) }   // the last Refresh that was answered ("… is up to date")
    val local = page.source == "local" && page.tracks != null
    LaunchedEffect(page, reload, if (local) Music.musicVersion else 0) {
        val was = page.tracks
        val asked = reload
        fun done() { if (asked > said) { said = asked; Music.toast("“${page.album.title}” is up to date") } }
        val src = Music.sources[page.source]
        if (was == null || (!local && asked > said && src != null)) {   // a service's album: its songs from the service, in its order
            Music.bg({ src?.album(page.album.id) ?: emptyList() }) { res, err ->
                tracks = res ?: was ?: emptyList()
                if (err != null) Music.toast("Couldn't open the album: ${err.message?.take(80)}") else done()
            }
            return@LaunchedEffect
        }
        if (tracks == null) tracks = was
        if (!local) { done(); return@LaunchedEffect }
        // Yours: its songs as they are now, by track number; then what's missing from it
        val reread = asked > said
        Music.bg({
            val (al, now) = org.omarchy.music.AlbumSongs.current(page.album.id, was, reread = reread)
            // (an album of your unreleased music: no "missing" songs looked for, nor counted)
            Triple(al, now, if (now.isEmpty() || now.any { runCatching { org.omarchy.music.Unreleased.has(it) }.getOrDefault(false) }) emptyList() else runCatching { Music.albumMissing(al?.title ?: page.album.title, now.firstOrNull()?.artist?.let { org.omarchy.music.splitArtists(it).firstOrNull() ?: it } ?: artist, now, kind) }.getOrDefault(emptyList()))
        }) { res, _ ->
            if (res != null) { res.first?.let { shown = it }; tracks = res.second; missing = res.third
                // kept for the Albums tab: what of it is here and what you'd still only stream
                if (res.second.isNotEmpty() && org.omarchy.music.AlbumMissing.listed(res.first?.title ?: page.album.title, artist))
                    org.omarchy.music.ReleaseCounts.put(org.omarchy.music.ReleaseCounts.albumKey(page.album.title, artist), res.second.distinctBy { org.omarchy.music.songKey(it) }.size, res.third.size) }
            done()
        }
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { BackRow(shown.title) { ui.pages.removeAt(ui.pages.lastIndex) } }
        item {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtImage(page.album.thumb.ifEmpty { null } ?: (tracks ?: page.tracks)?.firstOrNull()?.let { artModel(it) }, 96.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(shown.title, style = T.title.copy(fontSize = T.title.fontSize * 1.2f))
                    // (9.0.5) the artist's name opens their page, as on a song
                    if (shown.sub.isNotEmpty()) { if (local) ArtistLinks(shown.sub, ui, null) else Text(shown.sub, style = T.sub,
                        modifier = if (artist.isEmpty()) Modifier else Modifier.clickable { ui.pages += Ui.Page.Artist(artist, page.source.takeIf { it in SOURCES }) }) }
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Pill("↻  Refresh", quiet = true) { reload++ }
            }
        }
        val t = tracks
        if (t == null) item { Section("LOADING…") } else {
            item { ListActions(t, onDj = { ui.djFrom(Dj.From("songs", name = shown.title, songs = t)) },
                pin = if (page.source.isEmpty()) null else org.omarchy.music.Pin("album", shown.id, shown.title, shown.sub, shown.thumb, page.source)) }
            if (t.isNotEmpty()) item { Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FavMenu("album-page"); SelectAll(ui, FavShown.only("album-page", t)) } }
            tracks(t, ui, "album", fav = "album-page")
            if (missing.isNotEmpty()) {
                item { Section("MISSING FROM THIS ${if (kind == "ep") "EP" else "ALBUM"} · ${missing.size}" + if (streams.isNotEmpty()) " · TAP ONE TO STREAM IT" else "") }
                // The ones found on your streaming service: rows like any streamed song's (play, queue, pick, playlists)
                val found = streams.map { it.second }
                if (found.isNotEmpty()) tracks(found, ui, "album", section = "missing")
                // …and the ones not found there (or not looked up yet): named, as before
                val rest = missing.filter { m -> streams.none { it.first == m } }
                items(rest.size) { i ->
                    val m = rest[i]
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).graphicsLayer(alpha = 0.55f),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.n}", style = T.sub, modifier = Modifier.width(28.dp))
                        Text(m.title, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (m.secs > 0) Text(org.omarchy.music.fmtTime(m.secs.toDouble()), style = T.sub)
                    }
                }
                item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Download missing tracks…") { picking = true }
                    // To hear them first: on Listen later, where Review downloads the ones to keep
                    if (found.isNotEmpty()) Pill("Listen later (%,d)".format(found.size), quiet = true) { org.omarchy.music.ListenLater.add(found) }
                } }
            }
        }
    }
    if (picking) MissingPicker(page.album.title, missing, { picking = false }) { want -> picking = false; Music.downloadMissing(artist, page.album.title, want) }
}

/** Download missing tracks…: each song Download or Leave alone. */
@Composable
private fun MissingPicker(album: String, missing: List<org.omarchy.music.MissingSong>, close: () -> Unit, go: (List<org.omarchy.music.MissingSong>) -> Unit) {
    val on = remember(missing) { androidx.compose.runtime.mutableStateMapOf<Int, Boolean>().apply { missing.indices.forEach { put(it, true) } } }
    val box = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.darker, uncheckedColor = C.muted)
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Missing from “$album”", style = T.head, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(missing.size) { i ->
                    val m = missing[i]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.n}  ${m.title}", style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.material3.Checkbox(on[i] == true, { on[i] = true }, colors = box); Text("Download", style = T.time)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.material3.Checkbox(on[i] != true, { on[i] = false }, colors = box); Text("Leave alone", style = T.time)
                        }
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ go(missing.filterIndexed { i, _ -> on[i] == true }) }) { Text("Download", color = C.accent) } },
        dismissButton = { androidx.compose.material3.TextButton(close) { Text("Cancel", color = C.muted) } })
}
