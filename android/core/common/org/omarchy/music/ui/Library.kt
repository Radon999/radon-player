package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import org.omarchy.music.Album
import org.omarchy.music.Covers
import org.omarchy.music.Dj
import org.omarchy.music.Downloads
import org.omarchy.music.FlacDepths
import org.omarchy.music.Follows
import org.omarchy.music.GroupFacts
import org.omarchy.music.ListenLater
import org.omarchy.music.Music
import org.omarchy.music.NewReleases
import org.omarchy.music.Pin
import org.omarchy.music.PlaysApart
import org.omarchy.music.ReleaseCounts
import org.omarchy.music.SearchRank
import org.omarchy.music.SortData
import org.omarchy.music.Soundtracks
import org.omarchy.music.Stats
import org.omarchy.music.Track
import org.omarchy.music.Unreleased
import org.omarchy.music.UnreleasedRules
import org.omarchy.music.artistFolder
import org.omarchy.music.folderKind
import org.omarchy.music.groupSorts
import org.omarchy.music.norm
import org.omarchy.music.searchHit
import org.omarchy.music.searchWords
import org.omarchy.music.songSorts
import org.omarchy.music.sortGroups
import org.omarchy.music.sortTracks
import org.omarchy.music.splitArtists

// Albums, Genres and Folders (from the ☰ menu), a named list of songs, and your queues.

/** Albums › Low song count albums: the albums you have this many songs of or fewer (one to four); the rest are in Albums. */
private const val LOW_COUNT = 4

/** Albums: your songs by album: covers in a grid (or a list, or a compact grid). */
@Composable
fun AlbumsTab(ui: Ui, kind: String = "albums") {
    // EPs and Singles: by the album tag ("Title - EP", "Title - Single"); songs with no album are singles; the rest are albums
    val eps = kind == "eps"; val singles = kind == "singles"
    // Soundtracks: a game's, a film's or a show's, whatever kind of release: the ones named so ("soundtrack", "OST") and
    // the ones you marked (hold an album › Mark as a soundtrack), and songs you marked one by one (a song's options), each
    // under its own album with only those songs. They stay in Albums, EPs or Singles as well.
    val ost = kind == "soundtracks"
    val noun = if (eps) "EPs" else if (singles) "singles" else if (ost) "soundtracks" else "albums"
    // Each one's plays: its songs' plays added up, as the Artists tab counts them (Last.fm and your imports; the plays here
    // only without Last.fm), worked out off the screen's thread
    val playCounts by androidx.compose.runtime.produceState(emptyMap<Pair<String, String>, Int>(), Music.musicVersion, Stats.songs) {
        value = kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { Music.playCounts() }.getOrDefault(emptyMap()) }
    }
    fun playsOf(songs: List<Track>): String = if (playCounts.isEmpty()) "" else
        songs.sumOf { playCounts[PlaysApart.playKey(it)] ?: 0 }.let { n -> "%,d play%s".format(n, if (n != 1) "s" else "") }
    // (an album's lead artist, as its page names it)
    fun leadOf(songs: List<Track>) = songs.firstOrNull()?.artist?.let { splitArtists(it).firstOrNull() ?: it } ?: ""
    fun withPlays(al: Album, songs: List<Track>) = (listOf(al.sub, playsOf(songs)) +
        // …and how much of it is here and how much you'd still only stream (from its tracklist, once counted)
        // (not on singles: one song is all of it)
        listOfNotNull(if (singles || songs.any { runCatching { org.omarchy.music.Unreleased.has(it) }.getOrDefault(false) }) null else ReleaseCounts.of(ReleaseCounts.albumKey(al.title, leadOf(songs)))
            ?.let { ReleaseCounts.text(it) })).filter { it.isNotBlank() }.joinToString(" · ")
    val all = rememberAway("releases $kind", listOf(Music.songsVersion, Music.savedVersion)) { runCatching { Music.albums() }.getOrDefault(emptyList())
        .flatMap { (al, songs) ->
            if (songs.first().album.isEmpty() && songs.none { folderKind(Music.folderOf(it)) != null })   // no album at all: each song is its own single
                songs.map { t -> Album("single:" + (t.file ?: t.id), t.title, t.artist.split(",")[0].trim(), count = "1") to listOf(t) }
            else listOf(al to songs)
        }
        // Soundtracks: a whole release when it's one, else only its songs you marked one by one (8.4.13)
        .mapNotNull { (al, songs) -> if (ost) Soundtracks.tabEntry(al, songs) else al to songs }
        .filter { (al, songs) ->
            // Each release is in exactly one of the three tabs: an EP is only in EPs; a single (named one, or an album
            // of one song) only in Singles; everything else only in Albums
            // (by the album tag: "… - EP" an EP, "… - Single" a single, else an album however few of its songs you have)
            val k = Music.releaseKind(al.title, songs, al.id.startsWith("single:"))
            when (kind) {
                "soundtracks" -> true
                "eps" -> k == "ep"
                "singles" -> k == "single"
                else -> k == "album"
            }
        }.sortedBy { norm(it.first.title) } } ?: return
    if (all.isEmpty() && ost) { Empty("No soundtracks yet", "Albums with “soundtrack” or “OST” in their name show up here. " +
        "For one named otherwise: ${LONG_PRESS} it in Albums and pick Mark as a soundtrack. For a song on its own: its options › Mark as a soundtrack."); return }
    if (all.isEmpty()) { Empty(if (eps) "No EPs yet" else if (singles) "No singles yet" else "No albums yet",
        if (eps) "Your EPs (\"- EP\" at the end of their album name) show up here." else if (singles) "Your singles (\"- Single\" at the end of their album name, or no album) show up here." else "Your songs, by album, show up here."); return }
    // Albums: the ones you have five songs or more of, or the ones you have only a few (one to four) of; while you search
    // the page, all of them (whichever group they're in), so a search finds any album
    val searching = !ui.filter.isNullOrBlank()
    val split = kind == "albums" && !searching
    val bigAlbums = kind == "albums" && ui.albumsLow.not()
    val kept = ShownGroups.of(kind, all) { { (_, songs) -> songs } }   // Show
    val sized = if (!split || ui.albumsAll) kept else kept.filter { (_, songs) -> if (ui.albumsLow) songs.size <= LOW_COUNT else songs.size > LOW_COUNT }
    val sorts = groupSorts(withOrder = false, artist = true)
    val sort = sortNow(kind, sorts)
    val albums = rememberSorted(sized, sort) { d ->
        sortGroups(sized, sort, d) { (al, songs) ->
            GroupFacts(al.title, al.sub, songs) } }.filter { fits(ui, it.first.title, it.first.sub) }   // (sorted first: a letter typed only leaves rows out)
        .let { l -> ranked(ui, l, by = { it.first.sub }) { it.first.title } }
    // The ones not counted yet (what of each is here, what you'd still only stream): their tracklists looked up in the
    // background, a few at a time, and kept
    LaunchedEffect(all, kind) {
        if (!singles) ReleaseCounts.fill(all.map { (al, songs) -> Triple(al.title, leadOf(songs), songs) },
            if (eps) "ep" else if (singles) "single" else "album")
    }
    ReleaseCounts.version   // (rows redrawn as counts come in)
    fun pin(al: Album) = Pin("album", al.id, al.title, al.sub, source = "local")
    val picking = ui.pickingIn(kind)
    val picked = ui.albumsPicked
    fun menu(al: Album, songs: List<Track>) {
        if (picking) { picked[al.id] = songs; ui.optionsFor(picked.values.flatten()); return }   // picking: Options for them
        // (in the Soundtracks tab everything is in it: Not a soundtrack takes the album, or its songs marked one by one, out)
        val isOst = ost || org.omarchy.music.Soundtracks.has(al, songs)
        ui.choices = al.title to listOfNotNull(pinChoice(pin(al)), "Options…" to { ui.optionsFor(songs) },
            "Select" to { ui.startPick(kind, al.id, songs) },
            *splitArtists(al.sub).take(3).map { n -> "Go to $n" to { ui.pages += Ui.Page.Artist(n); Unit } }.toTypedArray(),
            // Soundtracks: in or out of that tab, whatever its name says (not a song with no album)
            if (al.id.startsWith("single:") && !ost) null else (if (isOst) "Not a soundtrack" else "Mark as a soundtrack") to {
                Soundtracks.mark(listOf(al to songs), !isOst) })
    }
    fun tap(al: Album, songs: List<Track>) {
        if (picking) { if (al.id in picked) picked.remove(al.id) else picked[al.id] = songs }
        else ui.pages += Ui.Page.AlbumPage(al, "local", songs)
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            if (picking) PickBar(ui, noun, extra = listOf((if (ost) "Not soundtracks" else "Mark as soundtracks") to {
                val them = all.filter { it.first.id in picked && (ost || !it.first.id.startsWith("single:")) }
                if (them.isNotEmpty()) Soundtracks.mark(them, !ost)   // (the bar closes the selection, or keeps it)
            }))   // Select: tap albums, then Options for all their songs
            else {
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!ost) Chip("Collage of your top $noun…", false) { ui.collageFor = "$kind-all" }
                    Chip("Select", false) { ui.startPick(kind) }
                    SortMenu(kind, sorts)
                    FavMenu(kind, noun = noun)
                }
                if (split) Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // (8.4.48, the owner's: "a third option… all, mixing the low song count albums and the regular albums together")
                    Chip("All (${kept.size})", ui.albumsAll) { ui.albumsAll = true }
                    Chip("Albums (${kept.count { it.second.size > LOW_COUNT }})", !ui.albumsAll && !ui.albumsLow) { ui.albumsAll = false; ui.albumsLow = false }
                    Chip("Low song count albums (${kept.count { it.second.size <= LOW_COUNT }})", !ui.albumsAll && ui.albumsLow) { ui.albumsAll = false; ui.albumsLow = true }
                }
            }
            Section("${albums.size} ${if (ost) "SOUNDTRACK" else if (eps) "EP" else if (singles) "SINGLE" else if (split && !bigAlbums && !ui.albumsAll) "LOW SONG COUNT ALBUM" else "ALBUM"}${if (albums.size != 1) "S" else ""}")
        }
        shownNote(kind, noun, albums)
        laidOutItems(albums, ui, key = { "al-" + albums[it].first.id }, names = { albums[it].first.title },
            otherNames = listOf({ albums[it].second.firstOrNull()?.artist.orEmpty() }), row = { i ->
            val (al, songs) = albums[i]
            PlaylistRow(Album(al.id, al.title, withPlays(al, songs), "", songs.size.toString()), artModel(songs.first()),
                onLongClick = { menu(al, songs) }, checked = if (picking) al.id in picked else null) { tap(al, songs) }
        }) { i, mod, compact ->
            val (al, songs) = albums[i]
            Tile(artModel(songs.first(), tilePx(compact)), al.title, withPlays(al, songs), mod, compact, ico = Ico.DISC, lit = picking && al.id in picked,
                onLongClick = { menu(al, songs) }) { tap(al, songs) }
        }
    }
}

/** Select on a list of groups (albums, genres, folders, artists, playlists): the list's line on what to do; the bar
 *  itself (Options for all their songs, the list's extra options, Clear, Cancel) stays at the bottom (PickDock),
 *  so it's there wherever you've scrolled to. */
@Composable
fun PickBar(ui: Ui, noun: String, extra: List<Pair<String, () -> Unit>> = emptyList()) {
    androidx.compose.runtime.SideEffect { ui.pickNoun = noun; ui.pickExtra = extra }
    val picked = ui.albumsPicked
    Section(if (picked.isEmpty()) "PICK ${noun.uppercase()}: A TAP TICKS ONE" else "${picked.size} PICKED")
}

/** The bar at the bottom while you pick albums, artists, playlists…: how many, Options, the list's own options, Clear, Cancel. */
@Composable
fun PickDock(ui: Ui) {
    val picked = ui.albumsPicked
    val n = picked.values.sumOf { it.size }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).lift(10.dp, R.big).clip(R.big).background(C.card).glassEdge(R.big)) {
        Text(if (picked.isEmpty()) "Tap ${ui.pickNoun} to pick them" else "${picked.size} ${ui.pickNoun} picked · %,d song%s".format(n, if (n != 1) "s" else ""),
            style = T.sub, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            BarButton(Ico.MORE, "Options") { if (picked.isNotEmpty()) ui.optionsFor(picked.values.flatten()) }
            if (picked.isNotEmpty()) for ((label, run) in ui.pickExtra) Chip(label, false) { ui.useOption(single = label == "Select all", run) }   // (Select all goes on picking)
            if (picked.isNotEmpty()) BarButton(Ico.SELECT, "Clear") { picked.clear() }
            BarButton(Ico.CLOSE, "Cancel") { picked.clear(); ui.pickingAlbums = false }
        }
    }
}

/** The bar at the bottom while you pick in New releases: how many, what to do with them, Clear, Cancel (which stops selecting). */
@Composable
fun ReleaseDock(ui: Ui) {
    val nr = NewReleases
    fun close() { nr.picked.clear(); nr.selecting = false }
    fun done() { if (ui.closeAfter) close() }   // (an option used: closed, unless you keep selections, Settings › General)
    val n = nr.picked.size
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).lift(10.dp, R.big).clip(R.big).background(C.card).glassEdge(R.big)) {
        Text(if (n == 0) "Tap releases or artists to pick them (on any tab)" else "$n picked (on any tab)",
            style = T.sub, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            if (n > 0) {
                val names = nr.picked.values.map { it.second }.filter { it.isNotBlank() }.distinct()
                Chip("Discovery playlist", false) { ui.releasePick = nr.pickedReleases(); done() }
                Chip("Listen later", false) { ListenLater.addReleases(nr.pickedReleases()); done() }
                Chip("Add to favorite artists", false) { nr.setFavorite(names, true); done() }
                Chip("Hide these artists", false) {
                    ui.confirm = "Hide ${names.size} artist${if (names.size != 1) "s" else ""} from New releases? They're unfollowed (Utilities › Followed artists)." to {
                        Follows.unfollow(names) }
                    done()
                }
                BarButton(Ico.SELECT, "Clear") { nr.picked.clear() }
            }
            BarButton(Ico.CLOSE, "Cancel") { close() }
        }
    }
}

/** A row in Genres and Folders: an icon, a name, how many songs. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(ico: Ico, name: String, sub: String, count: Int, onLongClick: () -> Unit, picked: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp).clip(R.card).background(if (picked) C.accent.copy(alpha = 0.22f) else C.cardAt(0.6f))
        .pressable(onClick = onClick, onLongClick = onLongClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(R.card).background(C.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(ico, C.accent, 22.dp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(name, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("%,d".format(count), style = T.sub)
    }
}

/** The albums these songs are on (whole, as the Albums tab has them; not songs with no album): a folder's albums. */
private fun albumsIn(songs: List<Track>): List<Pair<Album, List<Track>>> {
    val keys = songs.filter { it.album.isNotEmpty() }.map { Covers.albumKey(it) }.toSet()
    if (keys.isEmpty()) return emptyList()
    return Music.albums().filter { (_, s) -> s.first().album.isNotEmpty() && Covers.albumKey(s.first()) in keys }
}

/** Genres or Folders: a group of your songs each, as rows or covers. */
private fun androidx.compose.foundation.lazy.LazyListScope.groups(ui: Ui, kind: String, list: List<Pair<String, List<Track>>>,
                                                                  name: (String) -> String, sortTab: String = kind + "s", pinnable: Boolean = true,
                                                                  head: @Composable () -> Unit = {}, sub: (String, List<Track>) -> String) {
    val ico = if (kind == "genre") Ico.GENRE else Ico.FOLDER
    val picking = ui.pickingIn(kind)
    val picked = ui.albumsPicked
    fun open(id: String, songs: List<Track>) {
        if (picking) { if (id in picked) picked.remove(id) else picked[id] = songs; return }
        ui.pages += Ui.Page.Songs(name(id), songs, kind, id)
    }
    fun menu(id: String, songs: List<Track>) {
        if (picking) { picked[id] = songs; ui.optionsFor(picked.values.flatten()); return }
        ui.choices = name(id) to listOfNotNull(if (pinnable) pinChoice(Pin(kind, id, name(id))) else null, "Options…" to { ui.optionsFor(songs) }, "Select" to { ui.startPick(kind, id, songs) },
            // A folder that is one soundtrack (many artists, many albums): every album in it into Soundtracks, or out
            if (kind != "folder") null else albumsIn(songs).takeIf { it.isNotEmpty() }?.let { them ->
                val isOst = them.all { org.omarchy.music.Soundtracks.has(it.first, it.second) }
                (if (isOst) "Not a soundtrack" else "Mark as a soundtrack") to { Soundtracks.mark(them, !isOst) } })
    }
    fun markPicked(on: Boolean) {
        val them = albumsIn(picked.values.flatten())
        if (them.isNotEmpty()) Soundtracks.mark(them, on)
    }
    item { if (picking) PickBar(ui, if (kind == "genre") "genres" else "folders", extra = if (kind != "folder") emptyList() else
        listOf("Mark as soundtracks" to { markPicked(true) }, "Not soundtracks" to { markPicked(false) })) else Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) { head(); Chip("Select", false) { ui.startPick(kind) }; SortMenu(sortTab, GROUPS_SORTS); FavMenu(sortTab, noun = kind + "s") } }
    shownNote(sortTab, kind + "s", list)
    laidOutItems(list, ui, key = { "$kind-" + list[it].first }, names = { name(list[it].first) }, row = { i ->
        val (id, songs) = list[i]
        GroupRow(ico, name(id), listOf(sub(id, songs), ShownPlays.allText(songs)).filter { it.isNotEmpty() }.joinToString(" · "), songs.size,
            onLongClick = { menu(id, songs) }, picked = picking && id in picked) { open(id, songs) }
    }) { i, mod, compact ->
        val (id, songs) = list[i]
        // Folders show as folders in the grid too (the folder icon, not a song's cover), on the phone and the PC.
        Tile(if (kind == "folder") null else artModel(songs.first(), tilePx(compact)), name(id), ShownPlays.songsAndPlays(songs), mod, compact, ico = ico, lit = picking && id in picked,
            onLongClick = { menu(id, songs) }) { open(id, songs) }
    }
}

@Composable
fun GenresTab(ui: Ui) {
    val all = rememberAway("genres", listOf(Music.songsVersion, Music.savedVersion)) { runCatching { Music.genres() }.getOrDefault(emptyList()) } ?: return
    if (all.isEmpty()) { Empty("No genres yet", "Your songs, by the genre their files give, show up here."); return }
    val genres = sortedGroups("genres", all) { it }.filter { fits(ui, it.first) }.let { l -> ranked(ui, l) { it.first } }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { Section("${genres.size} GENRES") }
        groups(ui, "genre", genres, { it }) { _, songs -> songs.take(3).joinToString { it.artist.split(",")[0] } }
    }
}

/** Artists › Folders: your artist folders (Artists/<Artist>), each with every song under it, as folders. */
@Composable
fun ArtistFoldersView(ui: Ui, viewMenu: @Composable () -> Unit) {
    val all = rememberAway("artist folders", listOf(Music.songsVersion, Music.savedVersion)) { runCatching {
        Music.mySongs().groupBy { artistFolder(Music.folderOf(it)) }.filterKeys { it != null }
            .map { (f, songs) -> f!! to songs }.sortedBy { norm(it.first.substringAfterLast('/')) }
    }.getOrDefault(emptyList()) } ?: return
    if (all.isEmpty()) {
        Column { Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) { viewMenu() }
            Empty("No artist folders", "Songs kept in an Artists folder (Artists / the artist / the album) show here, a folder per artist.") }
        return
    }
    val name = { f: String -> f.substringAfterLast('/') }
    val folders = sortedGroups("artist-folders", all, name).filter { fits(ui, name(it.first)) }.let { l -> ranked(ui, l) { name(it.first) } }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { Section("${folders.size} ARTIST FOLDERS") }
        groups(ui, "folder", folders, name, sortTab = "artist-folders", pinnable = false, head = viewMenu) { _, songs -> "%,d songs".format(songs.size) }
    }
}

/** Genres' and Folders' sorts: as they come (Default), or any of these. */
internal val GROUPS_SORTS = groupSorts(withOrder = true)

/** Genres or Folders, as their Sort menu says. */
@Composable
internal fun sortedGroups(tab: String, all: List<Pair<String, List<Track>>>, name: (String) -> String): List<Pair<String, List<Track>>> {
    val list = ShownGroups.of(tab, all) { { it.second } }   // Show
    val sort = sortNow(tab, GROUPS_SORTS)
    return rememberSorted(list, sort) { d -> sortGroups(list, sort, d) { (id, songs) -> GroupFacts(name(id), songs = songs) } }
}

@Composable
fun FoldersTab(ui: Ui) {
    val all = rememberAway("folders", listOf(Music.songsVersion, Music.savedVersion)) { runCatching { Music.folderSongs() }.getOrDefault(emptyList()) } ?: return
    if (all.isEmpty()) { Empty("No folders yet", "The folders your songs are in show up here."); return }
    val folders = sortedGroups("folders", all) { f -> f.trimEnd('/').substringAfterLast('/').ifEmpty { f } }.filter { fits(ui, it.first) }
        .let { l -> ranked(ui, l) { f -> f.first.trimEnd('/').substringAfterLast('/').ifEmpty { f.first } } }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { Section("${folders.size} FOLDERS") }
        groups(ui, "folder", folders, { f -> f.trimEnd('/').substringAfterLast('/').ifEmpty { f } }) { f, _ -> fullFolderPath(f.trimEnd('/')) }
    }
}

/** Unreleased (☰ menu): your songs in any folder named "Unreleased", and in the folders you chose for it (Folders…),
 *  a row for each folder; Play, Shuffle and the DJ for all of them at the top. */
@Composable
fun UnreleasedTab(ui: Ui) {
    val un = Unreleased
    val chosen = un.chosen.toList()
    val all = rememberAway("unreleased", listOf(Music.songsVersion, Music.savedVersion, chosen)) { runCatching { un.folders() }.getOrDefault(emptyList()) } ?: return
    var choosing by remember { androidx.compose.runtime.mutableStateOf(false) }
    val name = { f: String -> UnreleasedRules.nameIn(f, chosen) }
    if (all.isEmpty()) Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { Pill("Folders…", quiet = true) { choosing = true } }
        Empty("No unreleased music yet", "Songs in a folder named Unreleased (and the folders inside it) show up here by themselves. " +
            "${TAP.cap()} Folders… to put other folders of yours here too.")
    } else {
        val folders = sortedGroups("unreleased", all, name).filter { fits(ui, name(it.first)) }.let { l -> ranked(ui, l) { name(it.first) } }
        val songs = remember(folders) { folders.flatMap { it.second } }
        PlaceColumn(Modifier.fillMaxSize()) {
            item { ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = "Unreleased", songs = songs)) }) }
            item { Section("%,d UNRELEASED SONG%s · %,d FOLDER%s".format(songs.size, if (songs.size != 1) "S" else "", folders.size, if (folders.size != 1) "S" else "")) }
            groups(ui, "folder", folders, name, sortTab = "unreleased", head = { Chip("Folders…", false) { choosing = true } }) { f, _ -> fullFolderPath(f.trimEnd('/')) }
        }
    }
    if (choosing) UnreleasedFolders { choosing = false }
}

/** Unreleased › Folders…: the folders you put in the tab (each with Take out), and your other folders to put in
 *  (type to find one). A folder named Unreleased is in by itself and isn't listed. */
@Composable
private fun UnreleasedFolders(close: () -> Unit) {
    val un = Unreleased
    val chosen = un.chosen.toList()
    var find by remember { androidx.compose.runtime.mutableStateOf("") }
    val others = remember(Music.musicVersion, chosen) { runCatching { un.candidates() }.getOrDefault(emptyList()) }
    val words = searchWords(find)
    val shown = remember(others, find) { if (words.isEmpty()) others else SearchRank.sorted(others.filter { searchHit(words, it) }, words, { it }, { "" }) }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Folders in Unreleased", style = T.head) },
        text = {
            Column {
                Text("Any folder named Unreleased is here by itself, with everything in it. Put other folders here too: each brings " +
                    "every folder inside it.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                androidx.compose.material3.OutlinedTextField(find, { find = it }, singleLine = true, textStyle = T.body,
                    placeholder = { Text("Find a folder", style = T.sub) }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 6.dp)) {
                    if (chosen.isNotEmpty()) item { Section("IN THE TAB") }
                    items(chosen.size, key = { "in-" + chosen[it] }) { i ->
                        val f = chosen[i]
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(fullFolderPath(f), style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Chip("Take out", false) { un.remove(f) }
                        }
                    }
                    item { Section(if (shown.isEmpty()) "NO OTHER FOLDERS" + (if (find.isNotBlank()) " NAMED SO" else "") else "YOUR OTHER FOLDERS · %,d".format(shown.size)) }
                    items(shown.size, key = { "out-" + shown[it] }) { i ->
                        val f = shown[i]
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(fullFolderPath(f), style = T.body, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Chip("Put in", false) { un.add(f) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Done", color = C.accent) } })
}

/** A genre's or a folder's songs. */
@Composable
fun SongsPage(ui: Ui, page: Ui.Page.Songs) {
    val sorts = songSorts(true)
    val tab = "page-" + page.kind.ifEmpty { "songs" }
    val sort = sortNow(tab, sorts)
    // Most played › Moods: each song carries its plays in the period (most played first, as it came), shown on its
    // row; sorting by plays goes by those, not by all-time plays.
    val periodPlays = page.kind == "mood-plays"
    val list = favShown(tab, page.tracks)
    val songs = rememberSorted(list, sort) { d ->
        sortTracks(list, sort, if (periodPlays && sort.startsWith("plays")) SortData(plays = { it.plays }) else d)
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = page.title, songs = list)) },
                pin = if (page.id.isNotEmpty() && page.kind in setOf("genre", "folder")) Pin(page.kind, page.id, page.title) else null)
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SortMenu(tab, sorts, names = if (periodPlays) mapOf("order" to "Most played in this time", "order way" to "Most first", "order-desc way" to "Least first") else emptyMap())
                FavMenu(tab)
                SelectAll(ui, songs)
            }
        }
        favNone(tab, songs)
        if (periodPlays) tracks(songs, ui, page.kind) { t -> "%,d play%s".format(t.plays, if (t.plays != 1) "s" else "") }
        else tracks(songs, ui, page.kind)
    }
}

/** Your queues: go back to one where you left it, rename them, close them. */
@Composable
fun QueuesDialog(ui: Ui) {
    AlertDialog(onDismissRequest = { ui.showQueues = false }, containerColor = C.light,
        title = { Text("Queues", style = T.head) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                    Text("A separate queue for each folder, album, artist and playlist you play from", style = T.sub,
                        modifier = Modifier.weight(1f))
                    Switch(Music.multiQueue, { Music.setMultiQueue(it) }, colors = SwitchDefaults.colors(
                        checkedThumbColor = C.light, checkedTrackColor = C.accent))
                }
                val queuesList = androidx.compose.foundation.lazy.rememberLazyListState()
                val dragScroll = rememberDragScroll(queuesList)
                androidx.compose.runtime.CompositionLocalProvider(LocalDragScroll provides dragScroll) {
                LazyColumn(Modifier.heightIn(max = 380.dp).dragScrollArea(dragScroll), state = queuesList) {
                    item("playing") { QueueLine(ui, Music.queueId, Music.queueName.ifEmpty { "Queue" }, Music.queue, Music.index, true) }
                    items(Music.queues.size, key = { "q" + Music.queues[it].id }) { i ->
                        val q = Music.queues[i]
                        QueueLine(ui, q.id, q.name, q.tracks, q.index, false, i)
                    }
                }
                }
            }
        },
        confirmButton = { TextButton({ ui.showQueues = false }) { Text("Done", color = C.accent) } },
        dismissButton = {
            if (Music.queues.isNotEmpty()) TextButton({ ui.confirm = "Delete all your other queues? Only the one playing stays." to { Music.removeOtherQueues() } }) { Text("Remove all other queues", color = C.red) }
        })
}

@Composable
private fun QueueLine(ui: Ui, id: String, name: String, tracks: List<Track>, index: Int, current: Boolean, place: Int = -1) {
    var dy by remember(id) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var rowPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Row(Modifier.fillMaxWidth().onSizeChanged { rowPx = it.height.toFloat() }.zIndex(if (dy != 0f) 1f else 0f).graphicsLayer(translationY = dy + if (place >= 0) dragSlide("queues", place) else 0f)
        .background(if (dy != 0f) C.fg.copy(alpha = 0.10f) else Color.Transparent, R.small)
        .clip(R.small).clickable(enabled = !current) { Music.switchQueue(id); ui.showQueues = false }
        .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(current, { if (!current) { Music.switchQueue(id); ui.showQueues = false } },
            colors = RadioButtonDefaults.colors(selectedColor = C.accent, unselectedColor = C.muted))
        Column(Modifier.weight(1f)) {
            Text(name, style = T.title.copy(color = if (current) C.accent else C.fg), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val t = tracks.getOrNull(index)
            Text("${index + 1}/${tracks.size}" + (t?.let { " · ${it.title}" } ?: ""), style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!current) {
            IconButton(Ico.UP, C.muted, 18.dp, 6.dp, desc = "Move up") { Music.moveQueue(id, -1) }
            IconButton(Ico.DOWN, C.muted, 18.dp, 6.dp, desc = "Move down") { Music.moveQueue(id, 1) }
            // ≡: the queue dragged to its place
            Box(Modifier.size(36.dp).then(dragHandle(id, start = { dy = 0f }, add = { dy += it },
                end = { val steps = if (rowPx > 0) Math.round(dy / rowPx) else 0; dy = 0f; if (steps != 0) Music.dragQueue(id, steps) }, cancel = { dy = 0f }, group = "queues", index = place, rowPx = rowPx)),
                contentAlignment = Alignment.Center) { Icon(Ico.GRIP, C.muted, 18.dp) }
        }
        IconButton(Ico.EDIT, C.muted, 18.dp, 6.dp, desc = "Rename") {
            ui.askName = Triple("Rename the queue", name) { n -> Music.renameQueue(id, n) }
        }
        if (!current) IconButton(Ico.CLOSE, C.muted, 16.dp, 6.dp, desc = "Remove") { ui.confirm = "Delete this queue?" to { Music.deleteQueue(id) } }
    }
}

/** 24-bit FLACs or 32-bit FLACs (☰ menu): your FLAC songs of that bit depth, each with its sample rate
 *  ("24-bit · 96 kHz"), the highest sample rate first; as a list or a grid. Songs not read yet are read on opening. */
@Composable
fun FlacTab(ui: Ui, bits: Int) {
    LaunchedEffect(Music.musicVersion, Music.savedVersion) {
        kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { FlacDepths.scan() } }
    }
    val v = FlacDepths.version
    val all = remember(Music.songsVersion, Music.savedVersion, v, bits) { runCatching { FlacDepths.songs(bits) }.getOrDefault(emptyList()) }
    val reading = FlacDepths.reading
    if (all.isEmpty()) {
        Empty(if (reading != null) "Reading your FLAC files… ${reading.first} of ${reading.second}" else "No $bits-bit FLACs",
            "Your FLAC songs recorded at $bits bits show up here, each with its sample rate.")
        return
    }
    val formats = remember(all) { all.associate { it.first.id to it.second } }
    val sorts = songSorts(true)
    val sort = sortNow("flac$bits", sorts)
    val plain = favShown("flac$bits", remember(all) { all.map { it.first } })
    val songs = rememberSorted(plain, sort) { d -> sortTracks(plain, sort, d) }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = "$bits-bit FLACs", songs = songs)) })
            Section("${all.size} $bits-BIT FLAC${if (all.size != 1) "S" else ""}" +
                (reading?.let { " · READING ${it.first} OF ${it.second}" } ?: ""))
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { SortMenu("flac$bits", sorts); FavMenu("flac$bits"); SelectAll(ui, songs) }
        }
        favNone("flac$bits", songs)
        tracks(songs, ui, "flac$bits") { t -> formats[t.id]?.let { FlacDepths.label(it) } ?: "" }
    }
}

/** A file type's tab (☰ menu › File type: FLACs, MP3s, M4As, WAVs, Ogg and Opus, Other files): every song of yours
 *  whose file is of that kind, each with what is known of its format; as a list or a grid. For when one kind of file
 *  needs looking at (its tags, a fault). Songs not read yet are read on opening. */
@Composable
fun FileTypeTab(ui: Ui, key: String) {
    LaunchedEffect(Music.musicVersion, Music.savedVersion) {
        kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { FlacDepths.scan() } }
    }
    val v = FlacDepths.version
    val name = FlacDepths.typeName(key)
    val all = remember(Music.songsVersion, Music.savedVersion, v, key) { runCatching { FlacDepths.ofType(key) }.getOrDefault(emptyList()) }
    val reading = FlacDepths.reading
    if (all.isEmpty()) {
        Empty(if (reading != null) "Reading your song files… ${reading.first} of ${reading.second}" else "No ${name.replaceFirstChar { it.lowercase() }.let { if (key == "type-other") it else name }}",
            "Your songs whose files are of this kind show up here.")
        return
    }
    val formats = remember(all) { all.associate { it.first.id to it.second } }
    val sorts = songSorts(true)
    val sort = sortNow(key, sorts)
    val plain = favShown(key, remember(all) { all.map { it.first } })
    val songs = rememberSorted(plain, sort) { d -> sortTracks(plain, sort, d) }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = name, songs = songs)) })
            Section("${all.size} ${name.uppercase()}" + (reading?.let { " · READING ${it.first} OF ${it.second}" } ?: ""))
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { SortMenu(key, sorts); FavMenu(key); SelectAll(ui, songs) }
        }
        favNone(key, songs)
        tracks(songs, ui, key) { t -> formats[t.id]?.let { FlacDepths.mark(it) } ?: "" }
    }
}

/** In Downloads: how many songs are still waiting, and the ones that didn't download, each with why; Try again (all,
 *  or one by a tap) and Clear. Both are kept when the app closes. */
@Composable
private fun DownloadsLeft() {
    val waiting = Music.downloads.size
    val failed = Downloads.failed
    if (waiting == 0 && failed.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
        if (waiting > 0) Text(Music.downloadNote.ifEmpty { "$waiting waiting to download" } + " · kept if you close the app", style = T.sub)
        if (failed.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${failed.size} didn't download", style = T.body, modifier = Modifier.weight(1f))
                Pill(if (open) "Hide" else "Show", quiet = true) { open = !open }
                Spacer(Modifier.width(6.dp))
                Pill("Try again") { Downloads.retry() }
                Spacer(Modifier.width(6.dp))
                Pill("Clear", quiet = true) { Downloads.clearFailed() }
            }
            if (open) failed.take(60).forEach { f ->
                Column(Modifier.fillMaxWidth().clickable { Downloads.retry(listOf(f.track)) }.padding(vertical = 4.dp)) {
                    Text("${f.track.title} · ${f.track.artist.split(",")[0].trim()}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(f.why + " · $TAP to try again", style = T.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (open && failed.size > 60) Text("…and ${failed.size - 60} more", style = T.sub)
        }
    }
}

/** Downloads (☰ menu): the songs you downloaded from a service (Tidal, or YouTube where Tidal hasn't them), the newest
 *  first, each with its quality; as a list or a grid. */
@Composable
fun DownloadsTab(ui: Ui) {
    val all = remember(Music.savedVersion) { runCatching { Music.lib.items.values.sortedByDescending { it.added } }.getOrDefault(emptyList()) }
    if (all.isEmpty()) {
        // Refresh is here too: with nothing showing is when a download that didn't show up needs reading again
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { Pill("↻  Refresh", quiet = true) { Music.refreshDownloads() } }
            DownloadsLeft()
            Empty("No downloads yet", "Songs you download from Tidal or YouTube show up here. If one you downloaded isn't here, $TAP Refresh.")
        }
        return
    }
    val got = favShown("downloads", remember(all) { all.map { it.track() } })
    val quality = remember(all) { all.associate { it.track().id to it.quality } }
    val sorts = songSorts(true)
    val sort = sortNow("downloads", sorts)
    val songs = rememberSorted(got, sort) { d -> sortTracks(got, sort, d) }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = "Downloads", songs = songs)) })
            Section("%,d SONG%s".format(songs.size, if (songs.size != 1) "S" else ""))
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { SortMenu("downloads", sorts, names = newestFirst("When downloaded")) }
                Spacer(Modifier.width(6.dp))
                FavMenu("downloads")
                Spacer(Modifier.width(6.dp))
                SelectAll(ui, songs)
                Spacer(Modifier.width(8.dp))
                Pill("↻  Refresh", quiet = true) { Music.refreshDownloads() }
            }
            DownloadsLeft()
            // The ones that came from YouTube (Opus): got again from Tidal in FLAC
            val yt = remember(all) { Music.youtubeDownloads().size }
            if (yt > 0 || Music.flacing != null) Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Music.flacing ?: "$yt from YouTube: FLAC from Tidal where it has them, else AAC in place of Opus", style = T.sub, modifier = Modifier.weight(1f))
                if (Music.flacing == null) Pill("Upgrade") { Music.flacDownloads() }
            }
        }
        favNone("downloads", songs)
        tracks(songs, ui, "downloads") { t -> quality[t.id].orEmpty() }
    }
}
