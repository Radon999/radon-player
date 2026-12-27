package org.omarchy.music.ui

import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.Dj
import org.omarchy.music.Album
import org.omarchy.music.Music
import org.omarchy.music.Pin
import org.omarchy.music.Track

// Albums, Genres and Folders (from the ☰ menu), a named list of songs, and your queues.

/** Albums: your songs by album: covers in a grid (or a list, or a compact grid). */

/** Albums › Low song count albums: the albums you have this many songs of or fewer (one to four); the rest are in Albums. */
private const val LOW_COUNT = 4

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
    val playCounts by androidx.compose.runtime.produceState(emptyMap<Pair<String, String>, Int>(), Music.musicVersion, org.omarchy.music.Stats.songs) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { Music.playCounts() }.getOrDefault(emptyMap()) }
    }
    fun playsOf(songs: List<Track>): String = if (playCounts.isEmpty()) "" else
        songs.sumOf { playCounts[org.omarchy.music.PlaysApart.playKey(it)] ?: 0 }.let { n -> "%,d play%s".format(n, if (n != 1) "s" else "") }
    // (an album's lead artist, as its page names it)
    fun leadOf(songs: List<Track>) = songs.firstOrNull()?.artist?.let { org.omarchy.music.splitArtists(it).firstOrNull() ?: it } ?: ""
    fun withPlays(al: Album, songs: List<Track>) = (listOf(al.sub, playsOf(songs)) +
        // …and how much of it is here and how much you'd still only stream (from its tracklist, once counted)
        // (not on singles: one song is all of it)
        listOfNotNull(if (singles || songs.any { runCatching { org.omarchy.music.Unreleased.has(it) }.getOrDefault(false) }) null else org.omarchy.music.ReleaseCounts.of(org.omarchy.music.ReleaseCounts.albumKey(al.title, leadOf(songs)))
            ?.let { org.omarchy.music.ReleaseCounts.text(it) })).filter { it.isNotBlank() }.joinToString(" · ")
    val all = remember(Music.musicVersion, Music.savedVersion, kind) { runCatching { Music.albums() }.getOrDefault(emptyList())
        .flatMap { (al, songs) ->
            if (songs.first().album.isEmpty() && songs.none { org.omarchy.music.folderKind(Music.folderOf(it)) != null })   // no album at all: each song is its own single
                songs.map { t -> Album("single:" + (t.file ?: t.id), t.title, t.artist.split(",")[0].trim(), count = "1") to listOf(t) }
            else listOf(al to songs)
        }
        // Soundtracks: a whole release when it's one, else only its songs you marked one by one (8.4.13)
        .mapNotNull { (al, songs) -> if (ost) org.omarchy.music.Soundtracks.tabEntry(al, songs) else al to songs }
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
        }.sortedBy { org.omarchy.music.norm(it.first.title) } }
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
    val sorts = org.omarchy.music.groupSorts(withOrder = false, artist = true)
    val sort = sortNow(kind, sorts)
    val fitting = sized.filter { fits(ui, it.first.title, it.first.sub) }
    val albums = rememberSorted(fitting, sort) { d ->
        org.omarchy.music.sortGroups(fitting, sort, d) { (al, songs) ->
            org.omarchy.music.GroupFacts(al.title, al.sub, songs) } }.let { l -> ranked(ui, l, by = { it.first.sub }) { it.first.title } }
    // The ones not counted yet (what of each is here, what you'd still only stream): their tracklists looked up in the
    // background, a few at a time, and kept
    androidx.compose.runtime.LaunchedEffect(all, kind) {
        if (!singles) org.omarchy.music.ReleaseCounts.fill(all.map { (al, songs) -> Triple(al.title, leadOf(songs), songs) },
            if (eps) "ep" else if (singles) "single" else "album")
    }
    org.omarchy.music.ReleaseCounts.version   // (rows redrawn as counts come in)
    fun pin(al: Album) = Pin("album", al.id, al.title, al.sub, source = "local")
    val picking = ui.pickingIn(kind)
    val picked = ui.albumsPicked
    fun menu(al: Album, songs: List<Track>) {
        if (picking) { picked[al.id] = songs; ui.optionsFor(picked.values.flatten()); return }   // picking: Options for them
        // (in the Soundtracks tab everything is in it: Not a soundtrack takes the album, or its songs marked one by one, out)
        val isOst = ost || org.omarchy.music.Soundtracks.has(al, songs)
        ui.choices = al.title to listOfNotNull(pinChoice(pin(al)), "Options…" to { ui.optionsFor(songs) },
            "Select" to { ui.startPick(kind, al.id, songs) },
            *org.omarchy.music.splitArtists(al.sub).take(3).map { n -> "Go to $n" to { ui.pages += Ui.Page.Artist(n); Unit } }.toTypedArray(),
            // Soundtracks: in or out of that tab, whatever its name says (not a song with no album)
            if (al.id.startsWith("single:") && !ost) null else (if (isOst) "Not a soundtrack" else "Mark as a soundtrack") to {
                org.omarchy.music.Soundtracks.mark(listOf(al to songs), !isOst) })
    }
    fun tap(al: Album, songs: List<Track>) {
        if (picking) { if (al.id in picked) picked.remove(al.id) else picked[al.id] = songs }
        else ui.pages += Ui.Page.AlbumPage(al, "local", songs)
    }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            if (picking) PickBar(ui, noun, extra = listOf((if (ost) "Not soundtracks" else "Mark as soundtracks") to {
                val them = all.filter { it.first.id in picked && (ost || !it.first.id.startsWith("single:")) }
                if (them.isNotEmpty()) org.omarchy.music.Soundtracks.mark(them, !ost)
                ui.pickingAlbums = false; picked.clear()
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
    val nr = org.omarchy.music.NewReleases
    fun done() { nr.picked.clear(); nr.selecting = false }
    val n = nr.picked.size
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).lift(10.dp, R.big).clip(R.big).background(C.card).glassEdge(R.big)) {
        Text(if (n == 0) "Tap releases or artists to pick them (on any tab)" else "$n picked (on any tab)",
            style = T.sub, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            if (n > 0) {
                val names = nr.picked.values.map { it.second }.filter { it.isNotBlank() }.distinct()
                Chip("Discovery playlist", false) { ui.releasePick = nr.pickedReleases(); done() }
                Chip("Listen later", false) { org.omarchy.music.ListenLater.addReleases(nr.pickedReleases()); done() }
                Chip("Add to favorite artists", false) { nr.setFavorite(names, true); done() }
                Chip("Hide these artists", false) {
                    ui.confirm = "Hide ${names.size} artist${if (names.size != 1) "s" else ""} from New releases? They're unfollowed (Utilities › Followed artists)." to {
                        org.omarchy.music.Follows.unfollow(names) }
                    done()
                }
                BarButton(Ico.SELECT, "Clear") { nr.picked.clear() }
            }
            BarButton(Ico.CLOSE, "Cancel") { done() }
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
    val keys = songs.filter { it.album.isNotEmpty() }.map { org.omarchy.music.Covers.albumKey(it) }.toSet()
    if (keys.isEmpty()) return emptyList()
    return Music.albums().filter { (_, s) -> s.first().album.isNotEmpty() && org.omarchy.music.Covers.albumKey(s.first()) in keys }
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
                (if (isOst) "Not a soundtrack" else "Mark as a soundtrack") to { org.omarchy.music.Soundtracks.mark(them, !isOst) } })
    }
    fun markPicked(on: Boolean) {
        val them = albumsIn(picked.values.flatten())
        if (them.isNotEmpty()) org.omarchy.music.Soundtracks.mark(them, on)
        ui.pickingAlbums = false; picked.clear()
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
    val all = remember(Music.musicVersion, Music.savedVersion) { runCatching { Music.genres() }.getOrDefault(emptyList()) }
    if (all.isEmpty()) { Empty("No genres yet", "Your songs, by the genre their files give, show up here."); return }
    val genres = ranked(ui, sortedGroups("genres", all) { it }.filter { fits(ui, it.first) }) { it.first }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { Section("${genres.size} GENRES") }
        groups(ui, "genre", genres, { it }) { _, songs -> songs.take(3).joinToString { it.artist.split(",")[0] } }
    }
}

/** Each mood's colour, for its tile and row. */
internal fun moodColor(mood: String): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(when (mood.substringBefore(" + ")) {
    "Happy" -> 0xFFF6C343; "Energetic" -> 0xFFFF7A30; "Groovy" -> 0xFF26A69A
    "Calm" -> 0xFF66BB6A; "Dreamy" -> 0xFF9575CD; "Focus" -> 0xFF42A5F5
    "Romantic" -> 0xFFF06292; "Friendship" -> 0xFFFFA726; "Sad" -> 0xFF5C7AA8; "Bittersweet" -> 0xFFE8A0A8
    else -> 0xFF8A8A8A
})

/** A mood's square: its colour, fading, with the mood icon. */
@Composable
internal fun MoodSwatch(mood: String, modifier: Modifier, iconSize: androidx.compose.ui.unit.Dp) {
    val c = moodColor(mood)
    // (8.4.3) A mixed list ("Calm + Groovy"): its moods' colours across it
    val parts = mood.split(" + ").map { moodColor(it) }
    val fill = if (parts.size > 1) parts else listOf(c, c.copy(alpha = 0.45f))
    Box(modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(fill)), contentAlignment = Alignment.Center) {
        Icon(Ico.MOOD, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f), iconSize)
    }
}

/** "about 1 h 20 min left": a scan's time left, roughly. */
/** About how long something takes, short: "about 25 min", "about 2 h 10 min", "under a minute". */
private fun moodsTime(secs: Long): String = when {
    secs < 60 -> "under a minute"
    secs < 3600 -> "about ${(secs + 30) / 60} min"
    else -> "about ${secs / 3600} h ${(secs % 3600 + 30) / 60 % 60} min".replace(" 0 min", "")
}

private fun moodsLeft(secs: Long): String = when {
    secs < 60 -> "less than a minute left"
    secs < 3600 -> "about ${(secs + 30) / 60} min left"
    else -> "about ${secs / 3600} h ${(secs % 3600 + 30) / 60 % 60} min left".replace(" 0 min", "")
}

/** What the Moods tab shows, worked out from all your songs: kept from one opening of the tab to the next. */
private class MoodsView(val all: List<Pair<String, List<Track>>>, val counts: org.omarchy.music.Moods.Counts,
                        val check: List<Pair<Track, org.omarchy.music.Moods.Judged>>,
                        val mixes: List<Pair<String, List<Track>>> = emptyList())
private var moodsView: Pair<String, MoodsView>? = null
private class MoodNums(val left: Pair<Int, Long>, val scanned: Int, val toWrite: Int, val toFill: Int, val differ: Int = 0)
private var moodNums = MoodNums(0 to 0L, 0, 0, 0)

/** The Moods tab's one scan (Scan moods: each song heard whole and its words read, then its moods written into its
 *  file), Stop, how far it's got and about how long is left. */
@Composable
private fun MoodsReading(ui: Ui, reading: Pair<Int, Int>?, counts: org.omarchy.music.Moods.Counts) {
    val moods = org.omarchy.music.Moods
    val v = moods.version
    val looking = moods.looking
    // How much is left to scan and to write: counted beside the screen too (each goes through all your songs)
    val idle = reading == null
    val nums by androidx.compose.runtime.produceState(moodNums, v, idle, moods.writing) {
        val made = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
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
                moods.writeFiles(scannedOnly = true) }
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
            Chip("↶ Undo: $what (${org.omarchy.music.Sync.ago(at)})", false) {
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
                    "(%,d songs, %s).").format(last.first, org.omarchy.music.Sync.ago(last.second)) to { moods.backUpMoods() } }
            if (last != null && reading == null && !moods.writing) Chip("Restore backup (%s)…".format(org.omarchy.music.Sync.ago(last.second)), false) {
                ui.confirm = ("Put back the moods and words' readings of the backup from %s (%,d songs), into the songs' files and the app? " +
                    "An AI reading is never replaced by an older one, and Undo puts things back as they are now.").format(
                    org.omarchy.music.Sync.ago(last.second), last.first) to { moods.restoreMoodsBackup() } }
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
private fun MoodsWords(ui: Ui, counts: org.omarchy.music.Moods.Counts) {
    val moods = org.omarchy.music.Moods
    val lyrics = org.omarchy.music.LyricsScan
    val words = moods.wordsReading
    val found = lyrics.progress
    androidx.compose.runtime.LaunchedEffect(lyrics.version) { lyrics.recount() }
    Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        // (8.4.31) reading words (Read the words again, or Read moods from lyrics): how far, with Stop
        if (words != null) {
            Chip("Stop reading words", false) { moods.stopWords() }
            Text("Reading words… " + if (words.second > 0) "%,d of %,d".format(words.first, words.second) else "", style = T.sub)
        }
        // (8.4.31, the owner's) the songs the AI read again whose moods came out different: you choose
        androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { moods.reviewList() } } }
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
    var list by remember { mutableStateOf<List<org.omarchy.music.WordsReviewRules.Change>?>(null) }
    var use by remember { mutableStateOf(setOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    Chip("Review changed moods (%,d)…".format(count), false) {
        if (!busy) { busy = true
            Music.bg({ org.omarchy.music.Moods.reviewList() }) { r, _ -> busy = false; list = r.orEmpty(); use = r.orEmpty().map { it.path }.toSet() }
        }
    }
    val l = list
    if (!l.isNullOrEmpty()) {
        fun apply(paths: Set<String>) {
            list = null
            Music.bg({ org.omarchy.music.Moods.applyReview(paths) }) { n, _ ->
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
                                androidx.compose.material3.Checkbox(c.path in use, { on -> use = if (on) use + c.path else use - c.path })
                                Column(Modifier.weight(1f)) {
                                    Text("${c.title} · ${c.artist.split(",")[0].trim()}", style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(org.omarchy.music.WordsReviewRules.line(c), style = T.sub)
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
            Music.bg({ org.omarchy.music.Moods.notDone() }) { r, _ -> busy = false; list = r.orEmpty()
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
    val reading = org.omarchy.music.Moods.reading
    val v = org.omarchy.music.Moods.version
    // Every mood's songs, the counts and the songs to check are worked out from all your songs: a moment's work with
    // a few thousand of them. It used to be done on the screen's own thread as the tab opened, which held the whole
    // app still for that moment. Now it's done beside it (the tab says so the first time), and kept: the tab opens
    // at once after that, and is worked out again only when your music or its moods change.
    val key = listOf(Music.musicVersion, Music.savedVersion, v, reading == null, org.omarchy.music.Moods.looking == null,
        org.omarchy.music.Moods.wordsReading == null, org.omarchy.music.Moods.checked).joinToString("|")
    val view by androidx.compose.runtime.produceState(moodsView?.second, key) {
        val kept = moodsView
        if (kept != null && kept.first == key) { value = kept.second; return@produceState }
        val made = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            MoodsView(
                runCatching { org.omarchy.music.Moods.ALL.map { it to org.omarchy.music.Moods.songs(it) }.filter { it.second.isNotEmpty() } }.getOrDefault(emptyList()),
                runCatching { org.omarchy.music.Moods.counts() }.getOrDefault(org.omarchy.music.Moods.Counts(0, 0, 0)),
                // Songs whose moods may well be wrong (after the moods above, so they're worked out already: cheap)
                runCatching { org.omarchy.music.Moods.checkThese() }.getOrDefault(emptyList()),
                // (8.4.3) The mixed lists: the songs of a few moods together
                runCatching { org.omarchy.music.MoodRules.MIXES.map { ms -> org.omarchy.music.MoodRules.mixName(ms) to
                    org.omarchy.music.MoodRules.mixSongs(ms.map { org.omarchy.music.Moods.songs(it) }) { it.id } }.filter { it.second.isNotEmpty() } }
                    .getOrDefault(emptyList()))
        }
        moodsView = key to made
        value = made
    }
    val shownView = view
    if (shownView == null) { Empty("Looking through your moods…"); androidx.compose.runtime.LaunchedEffect(Music.musicVersion) { org.omarchy.music.Moods.lookFiles() }; return }
    val all = shownView.all
    val counts = shownView.counts
    val check = shownView.check
    // Opening the tab: a quick look at the files for moods already in them (no scan needed for those)
    androidx.compose.runtime.LaunchedEffect(Music.musicVersion) { org.omarchy.music.Moods.lookFiles() }
    if (all.isEmpty()) {
        Column {
            RescanNotice()
            MoodsReading(ui, reading, counts)
            Empty("No moods yet", "Each of your songs gets up to four of nine moods (Happy, Bittersweet, Energetic, Calm, " +
                "Groovy, Dreamy, Focus, Romantic, Friendship, Sad; the strongest first), always one of Calm, Groovy and Energetic, mostly from how it sounds and what its words mean, with " +
                "a little help from Last.fm's tags. Scan moods hears each song whole and reads its words, then writes its moods " +
                "into its file. The moods you tick in the Tagger are used as they are. No scan starts by itself: each runs only when you tap it.")
            Box(Modifier.padding(horizontal = 14.dp)) { InfoRow("What puts a song in each mood", org.omarchy.music.MoodGuideRules.moods()) }
            Box(Modifier.padding(horizontal = 14.dp)) { MoodsGetBetterInfo() }
        }
        return
    }
    val sortTab = "moods"
    val moods = ranked(ui, sortedGroups(sortTab, all) { it }.filter { fits(ui, it.first) }) { it.first }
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
            if (!picking) Box(Modifier.padding(horizontal = 14.dp)) { InfoRow("What puts a song in each mood", org.omarchy.music.MoodGuideRules.moods()) }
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
                    org.omarchy.music.MoodGuideRules.SHORT[mood]?.let { Text(it, style = T.sub, maxLines = 5, overflow = TextOverflow.Ellipsis) }   // (8.4.4: all of it, Bittersweet's is longer)
                }
                // Six of the mood's songs (different artists first), laid along the row toward the count
                val six = remember(songs) { moodSix(songs) }
                Column(Modifier.weight(2.2f).padding(end = 12.dp)) {
                    for (line in six.chunked(3)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (t in line) Text(t.title, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        repeat(3 - line.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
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
        // (8.4.3, the owner's) Mixed lists, after a line: the songs of a few moods together (not moods of their own)
        val mixes = shownView.mixes
        if (!picking && mixes.isNotEmpty()) {
            item {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp).height(1.dp).background(C.line))
                Section("MIXED LISTS")
                Text("Not moods of their own: each holds the songs of the moods in its name, together.", style = T.sub,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
            }
            items(mixes.size, key = { "mix-" + mixes[it].first }) { i ->
                val (name, songs) = mixes[i]
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp).clip(R.card).background(C.cardAt(0.6f))
                    .pressable(onClick = { ui.pages += Ui.Page.Songs(name, songs, "mix", name) },
                        onLongClick = { ui.choices = name to listOf("Options…" to { ui.optionsFor(songs) }) })
                    .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    MoodSwatch(name, Modifier.size(42.dp).clip(R.card), 22.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(name, style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("Mixed list", style = T.sub)
                    }
                    Text("%,d".format(songs.size), style = T.sub)
                }
            }
        }
    }
}

/** Check these (the Moods tab): songs whose moods may well be wrong (their sound and words disagree, or the app isn't
 *  sure), folded away until tapped. Each shows its moods: Play to hear it, tick the right ones and Save (they're then
 *  yours, exactly those), open it in the Tagger, or Looks right to leave it as it is (remembered: it isn't listed again). */
@Composable
private fun MoodsCheck(ui: Ui, list: List<Pair<Track, org.omarchy.music.Moods.Judged>>) {
    val moods = org.omarchy.music.Moods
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
            Text("Songs whose sound and words disagree, or that the app isn't sure about", style = T.sub)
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
                val playing = Music.current()?.id == t.id
                Pill(if (playing && !Music.paused) "❚❚ Pause" else "▶ Play", quiet = !playing) {
                    if (playing) Music.togglePause() else Music.playFrom(shown.map { it.first }, shown.indexOfFirst { it.first.id == t.id }, radio = false)
                }
                LyricsButton(t)
                if (edits[t.id] != null) Pill("Save") { val got = edits.remove(t.id).orEmpty(); org.omarchy.music.MoodExamples.learnFrom(listOf(t), got); moods.pick(listOf(t), got.ifEmpty { null }, KeepChoice.forGood) }
                Pill("Tagger…", quiet = true) { ui.taggerFor = listOf(t) }
                Pill("Looks right", quiet = true) { edits.remove(t.id); moods.looksRight(t) }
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
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MoodExamplesRow() {
    org.omarchy.music.MoodExamples.version
    val own = remember(org.omarchy.music.MoodExamples.version) { org.omarchy.music.MoodExamples.yours() }
    val (r, w) = org.omarchy.music.MoodExampleRules.counts(own)
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    // The file for Claude saved again each time the tab opens (examples synced from the other device included)
    androidx.compose.runtime.LaunchedEffect(Unit) { Music.bg({ org.omarchy.music.MoodExamples.saveForClaude(); Unit }) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(if (own.isEmpty()) "Your mood examples" else "Your mood examples (%,d right, %,d wrong)".format(r, w), style = T.title)
        Text("Select songs (one or many) › Mood is right, or Mood is wrong… to tick what they should be. Each one is kept as an " +
            "example: the app and its AI learn from yours, on this device and your synced one; they never change anyone else's app.", style = T.sub)
        // (8.4.27, the owner's) the examples Remove all moods › Every mood took away, kept to put back
        RestoreRemovedExamples()
        val send = org.omarchy.music.MoodExampleSend
        if (own.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (busy) Text("Getting them ready…", style = T.sub)
            else Pill("Copy for Claude") {
                busy = true
                Music.bg({ org.omarchy.music.MoodExamples.saveForClaude() }) { text, _ ->
                    busy = false
                    if (text != null) {
                        copyText("Radon Player mood examples", text)
                        Music.toast("Copied: paste it in your message to Claude" +
                            if (org.omarchy.music.RemoteHost.supported) ". Also saved as " + org.omarchy.music.MoodExamples.file.absolutePath else "")
                    }
                }
            }
            // (9.1.2, the owner's) your examples to the other device by themselves, without a whole Sync
            if (send.busy == null) Pill(org.omarchy.music.MoodExampleRules.moveLabel(org.omarchy.music.platformName == "android")) { send.start() }
            else { Text(send.busy!!, style = T.sub); if (send.wanted) Pill("Cancel", quiet = true) { send.cancel() } }
        }
    }
}

/** (9.1.6, the owner's) The switch for a notification when more than 50 songs aren't a mood example yet, with its ⓘ, how
 *  many there are now, and the way to them. */
@Composable
internal fun MoodExampleWarnRow(ui: Ui) {
    val rules = org.omarchy.music.MoodExampleWarnRules
    val warn = org.omarchy.music.MoodExampleWarn
    val on = warn.on
    val count by androidx.compose.runtime.produceState<Int?>(null, on, Music.songsVersion, Music.savedVersion, org.omarchy.music.MoodExamples.version) {
        if (on) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { warn.songs().size }.getOrNull() }
    }
    var asked by remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(R.card).background(C.cardAt(0.6f))
        .padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(rules.NAME, style = T.title, modifier = Modifier.weight(1f, fill = false))
                InfoDot(false, rules.NAME) { asked = true }
            }
            androidx.compose.material3.Switch(on, { warn.set(it) }, colors = swColors())
        }
        Text(rules.line(on, count), style = T.sub)
        Music.resumed   // (back from Android's settings: looked at again)
        if (on && !Music.notificationsOn()) {
            Text("Notifications are turned off for this app, so the warning can't be shown.", style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 4.dp))
            Pill("Turn on notifications…") { openSystemSettings("notifications") }
        }
        if (on && (count ?: 0) > 0) Row(Modifier.padding(top = 6.dp)) {
            Pill("Show them", quiet = true) { FavShown.set("music-all", org.omarchy.music.FavShownRules.NO_EXAMPLE); goTo(ui, "music", "all") }
        }
    }
    if (asked) InfoDialog(rules.NAME, rules.ABOUT, "") { asked = false }
}

/** (9.1.3, the owner's) Whether every song has the same moods on the phone and the PC, and which don't ([MoodCheck]). Only
 *  with the two paired. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MoodPairCheck() {
    val c = org.omarchy.music.MoodCheck
    if (!c.possible) return
    val rules = org.omarchy.music.MoodCheckRules
    val other = if (org.omarchy.music.platformName == "android") "PC" else "phone"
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
                val main = org.omarchy.music.MoodMatch
                Text(if (f.fixable > 0) "Make them match gives these songs the ${main.mainName}'s moods on the ${if (main.mainName == "PC") "phone" else "PC"} (the ${main.mainName} is the main device for moods: Settings › Remote & sync › Moods match)."
                    else if (!main.on) "To make them match, turn on Moods match (Settings › Remote & sync) and check again."
                    else if (f.rows.all { it.phone == null || it.pc == null || it.note.isNotEmpty() }) "These aren't wrong moods: the songs themselves are on one device only, or there twice."
                    else "The phone and the PC don't agree on the main device for moods: sync first, then check again.",
                    style = T.sub, modifier = Modifier.padding(top = 4.dp))
            }
        }
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
    val (n, at) = org.omarchy.music.MoodExamples.removedKept()
    if (n == 0) return
    val day = if (at > 0) java.time.Instant.ofEpochSecond(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() else ""
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Removed moods kept: %,d of yours (mood examples and moods you chose) that Remove all moods took%s".format(n,
            if (day.isNotEmpty()) " on $day" else ""), style = T.sub, modifier = Modifier.weight(1f))
        Pill("Restore removed moods") {
            Ui.current?.confirm = ("Put back the %,d mood example%s and mood%s you chose that Remove all moods took away? A song you've given a new " +
                "example or mood since keeps the new one. Their songs get the moods you gave them again, with no scan. (This is not Back up moods' backup: that one stays as it is.)").format(n, if (n != 1) "s" else "", if (n != 1) "s" else "") to {
                Music.bg({ org.omarchy.music.MoodExamples.restoreRemoved() }) { got, _ ->
                    org.omarchy.music.MoodExamples.touched()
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
    "Your mood examples to Base app mood examples by themselves."

/** How many songs Check these shows at a time. */
private const val CHECK_SHOWN = 25

/** Six songs for a mood's row: the surest first, one per artist before any artist comes twice. */
private fun moodSix(songs: List<Track>): List<Track> {
    val seen = HashSet<String>()
    val first = songs.filter { seen.add(it.artist.split(",")[0].trim().lowercase()) }.take(6)
    return if (first.size >= 6) first else (first + songs.filter { it !in first }).take(6)
}

/** Artists › Folders: your artist folders (Artists/<Artist>), each with every song under it, as folders. */
@Composable
fun ArtistFoldersView(ui: Ui, viewMenu: @Composable () -> Unit) {
    val all = remember(Music.musicVersion, Music.savedVersion) { runCatching {
        Music.mySongs().groupBy { org.omarchy.music.artistFolder(Music.folderOf(it)) }.filterKeys { it != null }
            .map { (f, songs) -> f!! to songs }.sortedBy { org.omarchy.music.norm(it.first.substringAfterLast('/')) }
    }.getOrDefault(emptyList()) }
    if (all.isEmpty()) {
        Column { Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) { viewMenu() }
            Empty("No artist folders", "Songs kept in an Artists folder (Artists / the artist / the album) show here, a folder per artist.") }
        return
    }
    val name = { f: String -> f.substringAfterLast('/') }
    val folders = ranked(ui, sortedGroups("artist-folders", all, name).filter { fits(ui, name(it.first)) }) { name(it.first) }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { Section("${folders.size} ARTIST FOLDERS") }
        groups(ui, "folder", folders, name, sortTab = "artist-folders", pinnable = false, head = viewMenu) { _, songs -> "%,d songs".format(songs.size) }
    }
}

/** Genres' and Folders' sorts: as they come (Default), or any of these. */
private val GROUPS_SORTS = org.omarchy.music.groupSorts(withOrder = true)

/** Genres or Folders, as their Sort menu says. */
@Composable
private fun sortedGroups(tab: String, all: List<Pair<String, List<Track>>>, name: (String) -> String): List<Pair<String, List<Track>>> {
    val list = ShownGroups.of(tab, all) { { it.second } }   // Show
    val sort = sortNow(tab, GROUPS_SORTS)
    return rememberSorted(list, sort) { d -> org.omarchy.music.sortGroups(list, sort, d) { (id, songs) -> org.omarchy.music.GroupFacts(name(id), songs = songs) } }
}

@Composable
fun FoldersTab(ui: Ui) {
    val all = remember(Music.musicVersion, Music.savedVersion) { runCatching { Music.folderSongs() }.getOrDefault(emptyList()) }
    if (all.isEmpty()) { Empty("No folders yet", "The folders your songs are in show up here."); return }
    val folders = ranked(ui, sortedGroups("folders", all) { f -> f.trimEnd('/').substringAfterLast('/').ifEmpty { f } }.filter { fits(ui, it.first) }) { f -> f.first.trimEnd('/').substringAfterLast('/').ifEmpty { f.first } }
    PlaceColumn(Modifier.fillMaxSize()) {
        item { Section("${folders.size} FOLDERS") }
        groups(ui, "folder", folders, { f -> f.trimEnd('/').substringAfterLast('/').ifEmpty { f } }) { f, _ -> fullFolderPath(f.trimEnd('/')) }
    }
}

/** Unreleased (☰ menu): your songs in any folder named "Unreleased", and in the folders you chose for it (Folders…),
 *  a row for each folder; Play, Shuffle and the DJ for all of them at the top. */
@Composable
fun UnreleasedTab(ui: Ui) {
    val un = org.omarchy.music.Unreleased
    val chosen = un.chosen.toList()
    val all = remember(Music.musicVersion, Music.savedVersion, chosen) { runCatching { un.folders() }.getOrDefault(emptyList()) }
    var choosing by remember { androidx.compose.runtime.mutableStateOf(false) }
    val name = { f: String -> org.omarchy.music.UnreleasedRules.nameIn(f, chosen) }
    if (all.isEmpty()) Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) { Pill("Folders…", quiet = true) { choosing = true } }
        Empty("No unreleased music yet", "Songs in a folder named Unreleased (and the folders inside it) show up here by themselves. " +
            "${TAP.cap()} Folders… to put other folders of yours here too.")
    } else {
        val folders = ranked(ui, sortedGroups("unreleased", all, name).filter { fits(ui, name(it.first)) }) { name(it.first) }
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
    val un = org.omarchy.music.Unreleased
    val chosen = un.chosen.toList()
    var find by remember { androidx.compose.runtime.mutableStateOf("") }
    val others = remember(Music.musicVersion, chosen) { runCatching { un.candidates() }.getOrDefault(emptyList()) }
    val words = org.omarchy.music.searchWords(find)
    val shown = remember(others, find) { if (words.isEmpty()) others else org.omarchy.music.SearchRank.sorted(others.filter { org.omarchy.music.searchHit(words, it) }, words, { it }, { "" }) }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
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
        confirmButton = { androidx.compose.material3.TextButton(close) { Text("Done", color = C.accent) } })
}

/** A genre's or a folder's songs. */
@Composable
fun SongsPage(ui: Ui, page: Ui.Page.Songs) {
    val sorts = org.omarchy.music.songSorts(true)
    val tab = "page-" + page.kind.ifEmpty { "songs" }
    val sort = sortNow(tab, sorts)
    // Most played › Moods: each song carries its plays in the period (most played first, as it came), shown on its
    // row; sorting by plays goes by those, not by all-time plays.
    val periodPlays = page.kind == "mood-plays"
    val list = favShown(tab, page.tracks)
    val songs = rememberSorted(list, sort) { d ->
        org.omarchy.music.sortTracks(list, sort, if (periodPlays && sort.startsWith("plays")) org.omarchy.music.SortData(plays = { it.plays }) else d)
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
private fun BarButton(ico: Ico, label: String, onClick: () -> Unit) {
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
    val M = org.omarchy.music.MenuOptionsRules
    val all = allSongOptions(ui, one, picked, place).let { rows -> org.omarchy.music.Prefs.text(M.ORDER).let { o -> if (o.isBlank()) rows else M.ordered(rows, M.order(o)) { it.second } } }
    val (shown, off) = M.shown(all, M.parse(org.omarchy.music.Prefs.text(M.PREF))) { it.second }
    return if (off == 0) shown else shown + Triple(Ico.SETTINGS, org.omarchy.music.MenuOptionsRules.footText(off)) { ui.menuEdit = true }
}

private fun allSongOptions(ui: Ui, one: Track?, picked: List<Track>, place: RowPlace?): List<Triple<Ico, String, () -> Unit>> =
    buildList {
        if (one != null && place?.kind == "queue" && place.queueIndex != Music.shownIndex()) {
            add(Triple(Ico.PLAY, "Play now") { Music.playIndex(place.queueIndex) })
            add(Triple(Ico.CLOSE, "Remove from the queue") { Music.unqueueMany(listOf(place.queueIndex)) })
        }
        add(Triple(Ico.PLAY, "Play") { Music.playList(picked) })
        add(Triple(Ico.SHUFFLE, "Shuffle play") { Music.playList(picked, shuffled = true) })
        if (picked.size == 1 && !org.omarchy.music.Remote.active) add(Triple(Ico.SPARKLE, "Song radio (songs like this)") { Music.songRadio(picked[0]) })
        // Your word on it, for autoplay, radios and the DJ (Signals): more like it, less like it, or never put in
        if (one != null) {
            val sig = org.omarchy.music.Signals.of(one)
            when (org.omarchy.music.SignalRules.thumb(sig)) {
                1 -> add(Triple(Ico.HEART, "More like this: on (tap to undo)") { org.omarchy.music.Signals.thumb(one, null) })
                -1 -> add(Triple(Ico.CLOSE, "Less like this: on (tap to undo)") { org.omarchy.music.Signals.thumb(one, null) })
                else -> {
                    add(Triple(Ico.HEART_LINE, "More like this") { org.omarchy.music.Signals.thumb(one, true) })
                    add(Triple(Ico.CLOSE, "Less like this") { org.omarchy.music.Signals.thumb(one, false) })
                }
            }
            if ((sig?.noAuto ?: 0) > 0) add(Triple(Ico.INFINITY, "Let autoplay, radios and the DJ put it in again") { org.omarchy.music.Signals.noAuto(one, false) })
            else add(Triple(Ico.INFINITY, "Not for autoplay, radios or the DJ") { org.omarchy.music.Signals.noAuto(one, true) })
        }
        add(Triple(Ico.NEXT, "Play after the current song") { Music.enqueue(picked, "next") })
        add(Triple(Ico.QUEUE, "Add to the queue") { Music.enqueue(picked) })
        add(Triple(Ico.PLAYLIST, "Add to a playlist…") { ui.pickPlaylistFor = picked })
        // One song alone (never several): it becomes the first of a pair, and the song that always follows it is picked next
        if (picked.size == 1) add(Triple(Ico.NEXT, "Create a transition pair (pick the song that always follows it)") { ui.pairFirst = picked[0] })
        // (8.4, the owner's) Not this mood: one wrong mood off, right where the song is playing (Now playing, a DJ set);
        // the others stay as its moods (yours now, as in the Tagger), and songs like it learn from it
        if (one != null) {
            val shownMoods = runCatching { org.omarchy.music.Moods.all(one) }.getOrDefault(emptyList())
            if (shownMoods.isNotEmpty()) add(Triple(Ico.MOOD, "Not this mood…") {
                ui.choices = "Which mood doesn't fit it?" to shownMoods.map { m -> "Not $m" to {
                    val rest = shownMoods - m
                    if (rest.isEmpty()) { Music.toast("$m was its only mood: pick the right one in the Tagger"); ui.taggerFor = listOf(one) }
                    // (8.4.37, the owner's) kept for good: a rescan never changes them
                    else { org.omarchy.music.MoodExamples.learnFrom(listOf(one), rest); org.omarchy.music.Moods.pick(listOf(one), rest, true) }
                } }
            })
        }
        // (8.4.4, the owner's) Mood is right / wrong: each song picked, with its moods, a Play button and a seek bar; kept
        // as examples the app (and the AI, and the scan's next update) learns from
        // (8.4.11, the owner's: some songs didn't offer it) a song listed as a stream or from your plays (Recently played,
        // Most played, the queue, a service's list) is your own file's when you have one: its own copy is what's marked
        val ownPicked = picked.mapNotNull { org.omarchy.music.YourCopies.ownFile(it) }.distinctBy { it.id }   // (8.4.27) downloads too
        // (8.4.13, the owner's) a song from a soundtrack that sits in its own artist's album: into Soundtracks on its own
        if (ownPicked.isNotEmpty()) {
            val allMarked = ownPicked.all { org.omarchy.music.Soundtracks.songMarked(it) }
            add(Triple(Ico.DISC, org.omarchy.music.SoundtrackRules.songLabel(ownPicked.size, allMarked)) { org.omarchy.music.Soundtracks.markSongs(ownPicked, !allMarked) })
        }
        // (8.4.27, the owner's) and a streamed song in your library: it has moods too
        val moodPicked = picked.mapNotNull { org.omarchy.music.YourCopies.moodSong(it) }.distinctBy { it.id }
        if (moodPicked.isNotEmpty()) {
            add(Triple(Ico.CHECK, "Mood is right" + if (moodPicked.size > 1) " (all of them)" else "") { ui.moodVerdict = moodPicked to true })
            add(Triple(Ico.CLOSE, "Mood is wrong…") { ui.moodVerdict = moodPicked to false })
        }
        // (8.4.27, the owner's) Add to My Library: a streamed song (not one you have as a file or download) put in your
        // library without a playlist or a favorite, so it gets moods and the DJ's Only my library plays it
        val streamedPicked = org.omarchy.music.StreamLibrary.notYours(picked)
        if (streamedPicked.isNotEmpty()) {
            // (9.0.3, the owner's) one in a playlist of yours or your favorites is in your library already; taking it out of
            // the library takes it out of those too, so that's asked first
            val (isIn, notIn) = streamedPicked.partition { org.omarchy.music.StreamLibrary.inLibrary(it) }
            if (notIn.isNotEmpty()) add(Triple(Ico.PLUS, "Add to My Library" + if (notIn.size > 1) " (${notIn.size} songs)" else "") { org.omarchy.music.StreamLibrary.add(notIn) })
            if (isIn.isNotEmpty()) add(Triple(Ico.CLOSE, "Remove from My Library" + if (isIn.size > 1) " (${isIn.size} songs)" else "") {
                ui.confirm = org.omarchy.music.StreamLibrary.removeAsk(isIn) to { org.omarchy.music.StreamLibrary.remove(isIn) } })
        }
        add(Triple(Ico.MOOD, "Queue a mood edit (look at its moods later)") { org.omarchy.music.MoodQueue.add(picked) })
        add(Triple(Ico.REFRESH, "Queue a clean/explicit change (swap it for the other version)") { org.omarchy.music.VersionQueue.add(picked) })
        add(Triple(Ico.LYRICS, "Queue a lyrics edit (fix its lyrics later)") { org.omarchy.music.LyricsQueue.add(picked) })
        add(Triple(Ico.CUT, "Queue a cut/separate (cut its ends, or separate a hidden track, later)") { org.omarchy.music.CutQueue.asking = picked })
        add(Triple(Ico.PALETTE, "Queue a colour correction (correct its scene colour later)") { org.omarchy.music.SceneFixQueue.add(picked) })
        // Cut…: one song alone (never several at once), and one whose file the app can change
        // (9.0.5: your own copy of it, when the list has the song as its service does)
        val toCut = if (picked.size == 1) org.omarchy.music.YourCopies.ownFile(picked[0]) ?: picked[0] else null
        if (toCut != null && org.omarchy.music.SongCutter.fileOf(toCut) != null) add(Triple(Ico.CUT, "Cut/Separate… (take silence off its ends, or make a hidden track its own song)") { ui.cutAsSeparate = false; ui.cutFor = toCut })
        // Correct the length: one song of yours whose length shows wrong (cut or separated before the app kept track)
        if (picked.size == 1 && (picked[0].isFile || picked[0].file != null || Music.lib.has(picked[0].id))) add(Triple(Ico.CLOCK, "Correct the length (reads it from the file)") { org.omarchy.music.SongCutter.fixLength(picked[0]) })
        // Scene colour correction…: one song alone, the colour its cover is taken for put right
        if (picked.size == 1) add(Triple(Ico.PALETTE, "Scene colour correction… (the colour its cover is taken for, for its scenes)") { ui.sceneFixFor = picked[0] })
        // Edit plays…: one song alone, its play count put right by hand
        if (picked.size == 1) add(Triple(Ico.CHART, "Edit plays… (count plays the app couldn't: heard elsewhere, or a song separated earlier)") { ui.playsFor = picked[0] })
        // A stats list: where one row's plays come from, copied to paste into a message (7.0.1); nothing is changed
        if (picked.size == 1 && place?.kind in setOf("top", "strays", "allplays")) add(Triple(Ico.CHART, "Copy where these plays come from (for support)") {
            org.omarchy.music.StrayPlays.explain(picked[0]) { copyText("Radon Player plays", it); Music.toast("Copied: paste it into your message") } })
        // Listen later: what's picked (songs, or the songs of the albums and EPs picked) put aside for another time
        // Other device's songs: the ones ticked that you have here under another name, or don't want listed: never
        // listed again (7.0: the one choice; "Leave out" did the same and is gone)
        if (place?.kind == "theirs") add(Triple(Ico.CHECK, "I have this here (don't list it)") { org.omarchy.music.LibraryMatch.haveThese(picked) })
        // A stats list (Most played, Repeats, Skips, Unplayed and neglected): hide what's picked from all of them
        if (place?.kind in setOf("top", "repeats", "skips", "neglected")) add(Triple(Ico.CLOSE, "Hide from stats") {
            org.omarchy.music.StatHides.hideSongs(picked)
            Music.toast((if (picked.size == 1) "“${picked[0].title}” is" else "${picked.size} songs are") + " hidden from the stats lists. Settings › Hidden from stats brings " + (if (picked.size == 1) "it" else "them") + " back") })
        if (place?.kind == "later") add(Triple(Ico.CLOSE, "Remove from Listen later") { org.omarchy.music.ListenLater.remove(picked) })
        else add(Triple(Ico.CLOCK, "Add to Listen later playlist") { org.omarchy.music.ListenLater.add(picked) })
        // …or only what you haven't got of the album (or EP) the picked songs are from: a small Discovery of one album
        if (place?.kind != "later" && picked.any { it.album.isNotBlank() })
            add(Triple(Ico.CLOCK, "Listen later: the album's songs I don't have") { org.omarchy.music.AlbumMissing.laterRest(picked) })
        if (one != null) {
            if (Music.favorites.has(one)) add(Triple(Ico.STAR_LINE, "Remove from favorites") { Music.setFavorite(picked, false) })
            else add(Triple(Ico.STAR, "Add to favorites") { Music.setFavorite(picked, true) })
        } else {
            add(Triple(Ico.STAR, "Add to favorites") { Music.setFavorite(picked, true) })
            add(Triple(Ico.STAR_LINE, "Remove from favorites") { Music.setFavorite(picked, false) })
        }
        // Other device's songs: the file copied from the other device (never downloaded from streaming)
        if (place?.kind == "theirs") {
            add(Triple(Ico.DOWNLOAD, "Copy from ${org.omarchy.music.SongCopy.other}") { org.omarchy.music.SongCopy.get(picked) })
            add(Triple(Ico.TRASH, "Delete from ${org.omarchy.music.SongCopy.other}…") { ui.deleteThereFor = picked })
        }
        else if (one == null || (!one.isFile && !Music.lib.has(one.id))) add(Triple(Ico.DOWNLOAD, "Download") { Music.download(picked) })
        if (one != null && Music.lib.has(one.id)) add(Triple(Ico.TRASH, "Remove download") {
            ui.deleteFor = listOf(one) })
        // Tags, cover, the files' details, lyrics: of your own songs only (the Tagger works on files). Streaming
        // songs in what's picked (an album you have part of) are skipped, and it says so.
        add(Triple(Ico.EDIT, "Tagger…") {
            val (local, streaming) = picked.partition { it.isFile || it.file != null || Music.lib.has(it.id) }
            org.omarchy.music.TaggerPickRules.skipped(streaming.size, local.size).takeIf { it.isNotEmpty() }?.let { Music.toast(it) }
            if (local.isNotEmpty()) ui.taggerFor = local
        })
        add(Triple(Ico.EQ, "Volume…") { ui.volumeFor = picked })
        add(Triple(Ico.EQ, "Custom EQ…") { ui.songEqFor = picked })
        add(Triple(Ico.CLOCK, "Speed…") { ui.speedFor = picked })
        if (Music.upgrading == null && picked.any { org.omarchy.music.upgradable(it) })
            add(Triple(Ico.SPARKLE, "Upgrade to FLAC…") { ui.upgradeFor = picked.filter { org.omarchy.music.upgradable(it) } })
        // Go to its artists (up to 3; 9.0.5: also for songs picked by holding them, and the album's artist when that is another)
        picked.flatMap { t -> org.omarchy.music.splitArtists(t.artist).take(3) + org.omarchy.music.ArtistSongs.billedTo(t) }.distinctBy { org.omarchy.music.norm(it) }
            .takeIf { it.size in 1..4 }?.forEach { n -> add(Triple(Ico.PERSON, "Go to $n") { ui.pages += Ui.Page.Artist(n, picked[0].source) }) }
        picked.filter { it.album.isNotBlank() }.distinctBy { org.omarchy.music.norm(org.omarchy.music.bareTitle(it.album)) }
            .takeIf { it.size in 1..3 }?.forEach { t ->   // the albums the songs are on (up to 3): go to one
                add(Triple(Ico.DISC, "Go to album “${t.album.trim()}”") { goToAlbum(ui, t) }) }
        if (picked.size == 1) {   // one song: the options about a single song
            val one = picked[0]
            org.omarchy.music.splitArtists(one.artist).firstOrNull()?.let { lead ->
                add(Triple(Ico.COMPASS, "Discovery playlist for $lead") { askDiscovery(ui, lead) }) }
            if (one.isFile || Music.lib.has(one.id)) add(Triple(Ico.FOLDER_OPEN, "File location") { showLocation(ui, one) })
            // A song a history has under a name your file doesn't have: you say which of yours it is
            if (!one.isFile && one.file == null && !Music.lib.has(one.id)) add(Triple(Ico.CHECK, "This is a song of mine…") { ui.mySongFor = one })
            else org.omarchy.music.YourCopies.linkedTo(one).takeIf { it.isNotEmpty() }?.let { keys ->
                add(Triple(Ico.CLOSE, "Undo: ${keys.size} other song${if (keys.size != 1) "s" else ""} counted as this one") {
                    org.omarchy.music.YourCopies.unlink(one); Music.toast("Undone: counted on their own again") }) }
        }
        // On an artist's page: hide songs from it yourself (two bands under one name), or put left-out ones back
        (ui.pages.lastOrNull() as? Ui.Page.Artist)?.let { ap ->
            if (place?.kind == "artist-left") add(Triple(Ico.CHECK, "Show on ${ap.name}'s page") { org.omarchy.music.ArtistShown.songs(ap.name, picked, hide = false) })
            else if (place?.kind == "artist") add(Triple(Ico.CLOSE, "Hide from ${ap.name}'s page") { org.omarchy.music.ArtistShown.songs(ap.name, picked, hide = true) })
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
            Music.unqueueMany(org.omarchy.music.SelectRules.queuePlaces(ui.selected.keys.toList(), Music.queue.map { it.id })) })
        val files = picked.mapNotNull { it.file ?: Music.lib.items[it.id]?.file }.filter { sharable(it) }
        if (org.omarchy.music.AudioTools.supported && picked.size == 1 && (picked[0].file ?: Music.lib.items[picked[0].id]?.file) != null)
            add(Triple(Ico.SEARCH, "Identify by sound…") { ui.identifyFor = picked[0] })
        if (one != null) add(Triple(Ico.PERSON, "Credits…") { ui.creditsFor = one })   // who wrote, produced and played on it
        add(Triple(Ico.COPY, "Copy the names") {   // "Title — Artist", a line each
            copyText("Songs", picked.joinToString("\n") { "${it.title} — ${it.artist}" }); Music.toast("Copied ${picked.size} name${if (picked.size != 1) "s" else ""}")
        })
        if (one != null) add(Triple(Ico.SHARE, "Share as a picture card…") { ui.songCard = one })
        if (one != null) add(Triple(Ico.SHARE, "Share a clip with sound…") { ui.songClip = one })
        // (9.0.5, the owner's) only for songs whose file is here: one only on the other device is there already
        if (org.omarchy.music.PlaylistSend.canSend && place?.kind != "theirs" && picked.any { org.omarchy.music.FilesHere.here(it) }) add(Triple(Ico.CLOUD, "Send to the ${if (onPhone) "PC" else "phone"} (as files)") {
            org.omarchy.music.SongCopy.send(picked) })
        if (files.isNotEmpty()) add(Triple(Ico.SHARE, "Share") {
            shareFiles(files, "Share ${files.size} songs")
        })
        if (picked.any { Music.deletable(it) } && !(one != null && Music.lib.has(one.id)))
            add(Triple(Ico.TRASH, "Delete permanently…") { ui.deleteFor = picked })
        // The songs' artists followed or not (New releases looks for the followed): picked artists' songs do them all at once
        val leads = picked.mapNotNull { org.omarchy.music.splitArtists(it.artist).firstOrNull()?.trim() }.filter { it.isNotBlank() }
            .distinctBy { org.omarchy.music.FollowRules.key(it) }
        val notYet = leads.filter { !org.omarchy.music.Follows.isFollowed(it) }; val already = leads - notYet.toSet()
        if (notYet.isNotEmpty()) add(Triple(Ico.PERSON, if (notYet.size == 1) "Follow ${notYet[0]} (new releases)" else "Follow ${notYet.size} artists (new releases)") {
            org.omarchy.music.Follows.follow(notYet) })
        if (already.isNotEmpty()) add(Triple(Ico.PERSON, if (already.size == 1) "Unfollow ${already[0]}" else "Unfollow ${already.size} artists") {
            org.omarchy.music.Follows.unfollow(already) })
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
                androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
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
                Row(Modifier.fillMaxWidth().clickable { ui.closeAfter = !ui.closeAfter; org.omarchy.music.Prefs.set("close_after", ui.closeAfter) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(ui.closeAfter, { ui.closeAfter = it; org.omarchy.music.Prefs.set("close_after", it) },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.light))
                    Text("Close the selection after an option (off: use several options on the same songs)", style = T.sub)
                }
            }
        }
    }
}

/** 24-bit FLACs or 32-bit FLACs (☰ menu): your FLAC songs of that bit depth, each with its sample rate
 *  ("24-bit · 96 kHz"), the highest sample rate first; as a list or a grid. Songs not read yet are read on opening. */
@Composable
fun FlacTab(ui: Ui, bits: Int) {
    androidx.compose.runtime.LaunchedEffect(Music.musicVersion, Music.savedVersion) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { org.omarchy.music.FlacDepths.scan() } }
    }
    val v = org.omarchy.music.FlacDepths.version
    val all = remember(Music.musicVersion, Music.savedVersion, v, bits) { runCatching { org.omarchy.music.FlacDepths.songs(bits) }.getOrDefault(emptyList()) }
    val reading = org.omarchy.music.FlacDepths.reading
    if (all.isEmpty()) {
        Empty(if (reading != null) "Reading your FLAC files… ${reading.first} of ${reading.second}" else "No $bits-bit FLACs",
            "Your FLAC songs recorded at $bits bits show up here, each with its sample rate.")
        return
    }
    val formats = remember(all) { all.associate { it.first.id to it.second } }
    val sorts = org.omarchy.music.songSorts(true)
    val sort = sortNow("flac$bits", sorts)
    val plain = favShown("flac$bits", remember(all) { all.map { it.first } })
    val songs = rememberSorted(plain, sort) { d -> org.omarchy.music.sortTracks(plain, sort, d) }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = "$bits-bit FLACs", songs = songs)) })
            Section("${all.size} $bits-BIT FLAC${if (all.size != 1) "S" else ""}" +
                (reading?.let { " · READING ${it.first} OF ${it.second}" } ?: ""))
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { SortMenu("flac$bits", sorts); FavMenu("flac$bits"); SelectAll(ui, songs) }
        }
        favNone("flac$bits", songs)
        tracks(songs, ui, "flac$bits") { t -> formats[t.id]?.let { org.omarchy.music.FlacDepths.label(it) } ?: "" }
    }
}

/** A file type's tab (☰ menu › File type: FLACs, MP3s, M4As, WAVs, Ogg and Opus, Other files): every song of yours
 *  whose file is of that kind, each with what is known of its format; as a list or a grid. For when one kind of file
 *  needs looking at (its tags, a fault). Songs not read yet are read on opening. */
@Composable
fun FileTypeTab(ui: Ui, key: String) {
    androidx.compose.runtime.LaunchedEffect(Music.musicVersion, Music.savedVersion) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { org.omarchy.music.FlacDepths.scan() } }
    }
    val v = org.omarchy.music.FlacDepths.version
    val name = org.omarchy.music.FlacDepths.typeName(key)
    val all = remember(Music.musicVersion, Music.savedVersion, v, key) { runCatching { org.omarchy.music.FlacDepths.ofType(key) }.getOrDefault(emptyList()) }
    val reading = org.omarchy.music.FlacDepths.reading
    if (all.isEmpty()) {
        Empty(if (reading != null) "Reading your song files… ${reading.first} of ${reading.second}" else "No ${name.replaceFirstChar { it.lowercase() }.let { if (key == "type-other") it else name }}",
            "Your songs whose files are of this kind show up here.")
        return
    }
    val formats = remember(all) { all.associate { it.first.id to it.second } }
    val sorts = org.omarchy.music.songSorts(true)
    val sort = sortNow(key, sorts)
    val plain = favShown(key, remember(all) { all.map { it.first } })
    val songs = rememberSorted(plain, sort) { d -> org.omarchy.music.sortTracks(plain, sort, d) }
    PlaceColumn(Modifier.fillMaxSize()) {
        item {
            ListActions(songs, onDj = { ui.djFrom(Dj.From("songs", name = name, songs = songs)) })
            Section("${all.size} ${name.uppercase()}" + (reading?.let { " · READING ${it.first} OF ${it.second}" } ?: ""))
            Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { SortMenu(key, sorts); FavMenu(key); SelectAll(ui, songs) }
        }
        favNone(key, songs)
        tracks(songs, ui, key) { t -> formats[t.id]?.let { org.omarchy.music.FlacDepths.mark(it) } ?: "" }
    }
}

/** In Downloads: how many songs are still waiting, and the ones that didn't download, each with why; Try again (all,
 *  or one by a tap) and Clear. Both are kept when the app closes. */
@Composable
private fun DownloadsLeft() {
    val waiting = Music.downloads.size
    val failed = org.omarchy.music.Downloads.failed
    if (waiting == 0 && failed.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
        if (waiting > 0) Text(Music.downloadNote.ifEmpty { "$waiting waiting to download" } + " · kept if you close the app", style = T.sub)
        if (failed.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${failed.size} didn't download", style = T.body, modifier = Modifier.weight(1f))
                Pill(if (open) "Hide" else "Show", quiet = true) { open = !open }
                Spacer(Modifier.width(6.dp))
                Pill("Try again") { org.omarchy.music.Downloads.retry() }
                Spacer(Modifier.width(6.dp))
                Pill("Clear", quiet = true) { org.omarchy.music.Downloads.clearFailed() }
            }
            if (open) failed.take(60).forEach { f ->
                Column(Modifier.fillMaxWidth().clickable { org.omarchy.music.Downloads.retry(listOf(f.track)) }.padding(vertical = 4.dp)) {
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
    val sorts = org.omarchy.music.songSorts(true)
    val sort = sortNow("downloads", sorts)
    val songs = rememberSorted(got, sort) { d -> org.omarchy.music.sortTracks(got, sort, d) }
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
