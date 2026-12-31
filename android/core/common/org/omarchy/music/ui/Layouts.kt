package org.omarchy.music.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.Album
import org.omarchy.music.MoodExamples
import org.omarchy.music.MoodLists
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.Pin
import org.omarchy.music.SearchHistory
import org.omarchy.music.SmartLists
import org.omarchy.music.Track
import org.omarchy.music.SearchRank
import org.omarchy.music.searchHit
import org.omarchy.music.searchWords

// 1.4: list, grid and compact grid layouts, searching the page you're on, and Pinned.

/** The pages that can be a list, a grid or a compact grid (and searched on their own). */
private val LAID_OUT = setOf("all", "recent", "favorites", "unfavorited", "top", "skips", "playlists", "smartlists", "moodlists", "playlist", "pinned",
    "library", "albums", "eps", "singles", "soundtracks", "artists", "genres", "moods", "folders", "unreleased", "downloads", "flac24", "flac32", "type-flac", "type-mp3", "type-m4a", "type-wav", "type-ogg", "type-other", "artist-page", "album-page", "songs-page", "repeat", "repeats", "neglected", "newreleases", "followed", "strays", "allplays", "radonplays", "later", "theirs")

/** (9.0.5) The other pages that list something: no layout to pick, but a search of their own, like every list's. */
private val SEARCHED = setOf("discovery", "milestones", "taste", "dupes", "twice", "notcopy", "moodqueue", "versionqueue", "lyricsqueue", "cutqueue", "colourqueue", "savedshares")

/** Which page is in front, for its layout. */
fun layoutKey(ui: Ui): String = when (ui.pages.lastOrNull()) {
    is Ui.Page.Artist -> "artist-page"
    is Ui.Page.AlbumPage -> "album-page"
    is Ui.Page.Songs -> "songs-page"
    null -> when (ui.tab) {
        "music" -> if (ui.openMine != null) "playlist" else if (ui.openFolder != null) "playlists"
            else if (ui.musicView == "smartlists" && SmartEdit.draft != null) "smart-edit" else ui.musicView   // the editor: no layouts
        "library" -> if (Music.browseLocal) "all" else if (ui.openList != null) "playlist" else "library"
        else -> ui.tab
    }
}

/** The page in front has a layout to pick, and its own search. */
fun laidOut(ui: Ui) = layoutKey(ui) in LAID_OUT

/** (9.0.5, the owner's: "Any tab that has a search bar should be searching in that specific tab") The page in front has
 *  a list to search: its header's search looks through that list only. Search in the ☰ menu (and the bar's Search) is the
 *  one that looks everywhere; a page with nothing to look through has no search button. */
fun searchable(ui: Ui) = layoutKey(ui).let { it in LAID_OUT || it in SEARCHED }

/** Said in a page's list when what was typed fits nothing in it. */
fun LazyListScope.noneFound(ui: Ui) { item(key = "none-found") { Empty("Nothing here fits “${ui.filter?.trim().orEmpty()}”",
    "This search looks only through this list. Search in the ☰ menu looks through everything.") } }

/** The page in front's layout: list, grid or compact. */
fun layoutNow(ui: Ui): String = layoutKey(ui).let { if (it in LAID_OUT) Music.layoutOf(it) else "list" }

/** How many covers fit across, for a grid: small, as they were, bigger (two across a phone), biggest (one). */
private fun columns(ui: Ui, layout: String): Int {
    val a = Themes.current.art   // the theme's cover size: Compact fits more across, Roomy fewer
    return when (layout) {
        "compact" -> maxOf(3, ((ui.width - 16f) / (94f * a)).toInt())
        "large" -> maxOf(2, ((ui.width - 16f) / (170f * a)).toInt())
        "huge" -> maxOf(1, ((ui.width - 16f) / (300f * a)).toInt())
        else -> maxOf(2, ((ui.width - 16f) / (128f * a)).toInt())
    }
}

/** The grid being drawn (for the size of its covers and names). */
val LocalTileLayout = androidx.compose.runtime.compositionLocalOf { "grid" }

/** How big a cover to fetch for a tile. */
@Composable
fun tilePx(compact: Boolean): Int = when (LocalTileLayout.current) { "huge" -> 1080; "large" -> 640; else -> if (compact) 226 else 400 }

// (what's typed taken apart once, not again for each of a list's thousands of rows)
@Volatile private var typed: Pair<String, List<String>> = "" to emptyList()
private fun wordsOf(q: String): List<String> = typed.takeIf { it.first == q }?.second ?: searchWords(q).also { typed = q to it }

/** What's typed in the page's search fits one of these. */
fun fits(ui: Ui, vararg text: String): Boolean {
    val q = ui.filter?.trim().orEmpty()
    if (q.isEmpty()) return true
    return searchHit(wordsOf(q), text.joinToString(" "))   // symbols don't matter
}

fun trackFits(ui: Ui, t: Track) = fits(ui, t.title, t.artist, t.album)

/** The page in front, for its Sort menu to know it is being searched (null: a list outside the pages). */
val LocalSearched = androidx.compose.runtime.staticCompositionLocalOf<Ui?> { null }

/** Something is typed in the page's own search. */
fun searchingHere(ui: Ui): Boolean = !ui.filter.isNullOrBlank() && searchable(ui)
/** …and what it found is shown the most relevant first (until Sort is tapped). */
fun mostRelevant(ui: Ui): Boolean = searchingHere(ui) && !ui.searchSorted

/** What the page's search found, the most relevant first (SearchRank, as the Search tab): the one named just what was
 *  typed, then names with the word whole, then names it starts, then the rest; ones that fit the same stay in the page's
 *  own order. Nothing typed, or Sort tapped (31 Dec 2026, the owner's): the list as it is, in its Sort's order.
 *  noSort: a list with no Sort button beside others on its page that have one: always the most relevant. */
fun <T> ranked(ui: Ui, list: List<T>, by: (T) -> String = { "" }, of: (T) -> String = { "" }, noSort: Boolean = false, name: (T) -> String): List<T> {
    if (list.size < 2 || !(if (noSort) searchingHere(ui) else mostRelevant(ui))) return list
    return SearchRank.sorted(list, searchWords(ui.filter?.trim().orEmpty()), name, by, of)
}
/** A heading's words for a list's order: what it says when nothing is typed, else MOST RELEVANT FIRST. */
fun orderSaid(ui: Ui, usual: String, noSort: Boolean = false) = if (if (noSort) searchingHere(ui) else mostRelevant(ui)) "MOST RELEVANT FIRST" else usual

/** A list laid out as the page's layout: rows, or rows of covers. (names and otherNames fed the jump-to-a-letter strip,
 *  taken out in 4.0.34; nothing reads them now.) */
fun <T> LazyListScope.laidOutItems(list: List<T>, ui: Ui, key: (Int) -> String, names: ((Int) -> String)? = null,
                                   otherNames: List<(Int) -> String> = emptyList(),
                                   row: @Composable (Int) -> Unit, tile: @Composable (Int, Modifier, Boolean) -> Unit) {
    val layout = layoutNow(ui)
    val k = if (layout == "list") 1 else columns(ui, layout)
    if (layout == "list") { items(list.size, key = key) { row(it) }; return }
    val n = list.size
    items((n + k - 1) / k, key = { "$layout$k|" + key(it * k) }) { r ->
        Row(Modifier.fillMaxWidth().padding(horizontal = Themes.gap(8.dp))) {
            for (j in 0 until k) {
                val i = r * k + j
                if (i < n) androidx.compose.runtime.CompositionLocalProvider(LocalTileLayout provides layout) {
                    tile(i, Modifier.weight(1f), layout == "compact")
                } else Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A cover with its name under it (and whose, and a count). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tile(art: Any?, title: String, sub: String, modifier: Modifier, compact: Boolean, extra: String = "", round: Boolean = false,
         ico: Ico = Ico.NOTE, lit: Boolean = false, onLongClick: (() -> Unit)? = null, over: @Composable BoxScope.() -> Unit = {},
         mark: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val shape = if (round) CircleShape else R.card
    val big = when (LocalTileLayout.current) { "huge" -> 2; "large" -> 1; else -> 0 }   // bigger covers, bigger names
    Column(modifier.padding(Themes.gap(if (compact) 3.dp else 5.dp)).themeCard(R.card).clip(R.card)
        .background(if (lit) C.accent.copy(alpha = 0.10f) else Color.Transparent)
        .pressable(onClick = onClick, onLongClick = onLongClick)
        .padding(Themes.gap(if (compact) 3.dp else 4.dp) + if (Themes.current.cards != CardStyle.NONE) 3.dp else 0.dp),
        horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(C.card), contentAlignment = Alignment.Center) {
            Icon(ico, C.muted.copy(alpha = 0.5f), if (compact) 24.dp else 34.dp)
            if (art != null) AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            over()
        }
        Text(title, style = T.title.copy(fontSize = Themes.sp(if (compact) 12f else 13.5f + big * 1.5f, title = true), color = if (lit) C.accent else C.fg), maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
        if (sub.isNotEmpty()) Text(sub, style = T.sub.copy(fontSize = Themes.sp(if (compact) 11f else 12f + big)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        // (8.4.11, the owner's) a small mark before the count (a mood example's face), never over the cover
        if (extra.isNotEmpty() || mark != null) Row(verticalAlignment = Alignment.CenterVertically) {
            if (mark != null) Box(Modifier.padding(end = 6.dp)) { mark() }
            if (extra.isNotEmpty()) Text(extra, style = T.time.copy(fontSize = Themes.sp(if (compact) 10f else 11f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** On a song's cover, in its top right corner: a small cloud when the song isn't on this device (it plays as a stream). */
@Composable
fun BoxScope.StreamCorner(compact: Boolean) {
    Box(Modifier.align(Alignment.TopEnd).padding(if (compact) 3.dp else 5.dp).clip(CircleShape)
        .background(Color.Black.copy(alpha = 0.6f)).padding(if (compact) 3.dp else 4.dp)) {
        Icon(Ico.CLOUD, Color.White, if (compact) 11.dp else 14.dp)
    }
}

/** A song as a cover: a tap plays it, a long-press has its options; the count (plays, skips) stays under it. */
@Composable
fun TrackTile(t: Track, place: RowPlace, ui: Ui, extra: String, modifier: Modifier, compact: Boolean, onPlay: () -> Unit) {
    // Your own copy's cover and tags when you have the song (t stays the tile's song for its menu and picking)
    val own = remember(t, Music.musicVersion, Music.savedVersion) { Music.localOf(t) }
    val nowId = Music.shownTrack()?.id
    val playing = nowId != null && (nowId == t.id || nowId == own.id)
    val checked = ui.picked(t, place)
    var menu by remember { mutableStateOf(false) }
    if (ui.selecting) androidx.compose.runtime.SideEffect { if (ui.selectPool !== place.group) { ui.selectPool = place.group; ui.selectPlace = place } }
    Box(modifier) {
        Tile(artModel(own, tilePx(compact)), own.title, own.artist, Modifier.fillMaxWidth(), compact, ShownPlays.with(extra, own), lit = playing || checked,
            onLongClick = { if (ui.selecting) ui.optionsHere(t, place) else ui.startSelecting(place.group, place, t) },   // hold: picking starts
            over = {
                if (playing) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    Icon(if (Music.paused) Ico.PAUSE else Ico.PLAY, C.accent, if (compact) 20.dp else 26.dp)
                }
                if (!onThisDevice(own)) StreamCorner(compact)
                // A favorite: its star in the cover's bottom right corner
                if (FavShown.starred(own)) Box(Modifier.align(Alignment.BottomEnd).padding(if (compact) 3.dp else 5.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f)).padding(if (compact) 3.dp else 4.dp)) {
                    Icon(Ico.STAR, C.accent, if (compact) 11.dp else 14.dp) }
                if (ui.selecting) Checkbox(checked, { ui.toggle(t, place) }, Modifier.align(Alignment.TopStart),
                    colors = CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.darker, uncheckedColor = Color.White))
            },
            // (8.4.11, the owner's) a song that's a mood example: the mood face, beside its plays
            mark = if (MoodExamples.marked(own)) ({ MoodMark(own, if (compact) 11.dp else 13.dp) }) else null) {
                when {
                    !ui.selecting && (HeldKeys.ctrl || HeldKeys.shift) -> ui.startSelecting(place.group, place, t)
                    ui.selecting && HeldKeys.shift -> { ui.pick(t, place); ui.selectBetween() }
                    ui.selecting -> ui.toggle(t, place)
                    else -> onPlay()
                }
            }
        TrackMenu(t, place, ui, menu) { menu = false }
    }
}

/** The page's own search, under its name: it looks only through what's on the page. Its last ten searches (kept apart
 *  for each kind of page: Albums', Artists', a playlist's…) show under it while it's empty, a tap to search again. */
@Composable
fun FilterField(ui: Ui, title: String) {
    val focus = LocalFocusManager.current
    val ask = remember { FocusRequester() }
    val place = layoutKey(ui)
    LaunchedEffect(Unit) { runCatching { ask.requestFocus() } }
    // Kept once you stop typing for a moment (each step of one search typed isn't kept: see SearchHistoryRules)
    LaunchedEffect(ui.filter, place) {
        val q = ui.filter?.trim().orEmpty()
        if (q.length < 2) return@LaunchedEffect
        kotlinx.coroutines.delay(1500)
        SearchHistory.add(place, q)
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).clip(R.pill)
            .background(C.field), verticalAlignment = Alignment.CenterVertically) {
            Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 16.dp))
            Box(Modifier.weight(1f).padding(start = 10.dp, top = 12.dp, bottom = 12.dp)) {
                if (ui.filter.isNullOrEmpty()) Text("Search $title", style = T.body.copy(color = C.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(ui.filter.orEmpty(), { ui.filter = it }, singleLine = true, textStyle = T.body, cursorBrush = SolidColor(C.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { SearchHistory.add(place, ui.filter.orEmpty()); focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(ask).typing())
            }
            MicButton { said -> ui.filter = said; SearchHistory.add(place, said); focus.clearFocus() }
            Box(Modifier.clip(R.pill).clickable { ui.filter = null; focus.clearFocus() }.padding(12.dp)) { Icon(Ico.CLOSE, C.muted, 16.dp) }
        }
        if (ui.filter.isNullOrBlank()) RecentSearches(place) { q -> ui.filter = q; SearchHistory.add(place, q); focus.clearFocus() }
    }
}

/** A short list of things to do with what was long-pressed (Pin, Put in a folder…). */
@Composable
fun ChoicesDialog(ui: Ui) {
    val (title, list) = ui.choices ?: return
    AlertDialog(onDismissRequest = { ui.choices = null }, containerColor = C.light,
        title = { Text(title, style = T.head, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                list.forEach { (label, act) ->
                    Text(label, style = T.body, modifier = Modifier.fillMaxWidth().clip(R.small)
                        .clickable { ui.choices = null; act() }.padding(horizontal = 8.dp, vertical = 13.dp))
                }
            }
        },
        confirmButton = { TextButton({ ui.choices = null }) { Text("Cancel", color = C.accent) } })
}

/** Pin or Unpin, for a long-press's choices. */
fun pinChoice(p: Pin): Pair<String, () -> Unit> = (if (Music.pinned(p)) "Unpin" else "Pin") to { Music.togglePin(p) }

/** Pin or Unpin, as a pill on a page. */
@Composable
fun PinPill(p: Pin) {
    Pill(if (Music.pinned(p)) "Unpin" else "Pin", quiet = true) { Music.togglePin(p) }
}

private val PIN_KINDS = mapOf("artist" to "Artist", "album" to "Album", "mine" to "Playlist", "service" to "Playlist", "smart" to "Smart playlist", "mood" to "Mood list",
    "genre" to "Genre", "folder" to "Folder", "listfolder" to "Folder of playlists")

/** Open what was pinned, where it lives. */
fun openPin(ui: Ui, p: Pin) {
    when (p.kind) {
        "artist" -> ui.pages += Ui.Page.Artist(p.id, p.source.ifEmpty { null })
        "album" -> if (p.source == "local") {
            val found = runCatching { Music.albums() }.getOrDefault(emptyList()).firstOrNull { it.first.id == p.id }
            if (found == null) Music.toast("“${p.title}” isn't in your songs any more") else ui.pages += Ui.Page.AlbumPage(found.first, "local", found.second)
        } else ui.pages += Ui.Page.AlbumPage(Album(p.id, p.title, p.sub, p.thumb), p.source)
        "genre" -> runCatching { Music.genres() }.getOrDefault(emptyList()).firstOrNull { it.first == p.id }
            ?.let { ui.pages += Ui.Page.Songs(p.title, it.second, "genre", p.id) } ?: Music.toast("No songs in “${p.title}” now")
        "folder" -> runCatching { Music.folderSongs() }.getOrDefault(emptyList()).firstOrNull { it.first == p.id }
            ?.let { ui.pages += Ui.Page.Songs(p.title, it.second, "folder", p.id) } ?: Music.toast("No songs in “${p.title}” now")
        "mine" -> if (Music.lists.get(p.id) == null) Music.toast("“${p.title}” was deleted")
            else { ui.pages.clear(); ui.tab = "music"; ui.musicView = "playlists"; ui.openFolder = null; ui.openMine = p.id }
        "smart" -> if (Music.lists.get(p.id)?.smart == null) Music.toast("“${p.title}” was deleted")
            else { ui.pages.clear(); ui.tab = "music"; ui.musicView = "smartlists"; ui.openFolder = null; ui.openMine = p.id }
        "mood" -> if (p.id !in Moods.ALL) Music.toast("“${p.title}” isn't a mood list any more")
            else { ui.pages.clear(); ui.tab = "music"; ui.musicView = "moodlists"; ui.openFolder = null; ui.openMine = p.id }
        "listfolder" -> if (Music.playlistFolders.get(p.id) == null) Music.toast("“${p.title}” was deleted")
            else { ui.pages.clear(); ui.tab = "music"; ui.musicView = "playlists"; ui.openMine = null; ui.openFolder = p.id }
        "service" -> openServicePlaylist(ui, p.id, p.title, p.thumb, p.source)
    }
}

/** A service's playlist, open in the Library. */
fun openServicePlaylist(ui: Ui, id: String, title: String, thumb: String, source: String) {
    ui.pages.clear(); ui.openFolder = null
    Music.browse(source)
    ui.tab = "library"
    val al = Album(id, title, "", thumb)
    ui.openList = al to null
    val src = Music.sources[source]
    Music.bg({ src?.playlist(id) ?: emptyList() }) { res, err ->
        if (ui.openList?.first == al) ui.openList = al to (res ?: emptyList())
        if (err != null) Music.toast("Couldn't open it: ${err.message?.take(80)}")
    }
}

/** A pin's picture: the artist's, the album's cover, the first song's. */
@Composable
internal fun pinArt(p: Pin): Any? = remember(p.key, Music.musicVersion, Music.artistsVersion, SmartLists.version, MoodLists.version) {
    when (p.kind) {
        "artist" -> artistArt(p.id, p.thumb)
        "mine" -> Music.lists.get(p.id)?.tracks?.firstOrNull { it.thumb.isNotEmpty() || it.isFile }?.let { artModel(it) }
        "smart" -> Music.lists.get(p.id)?.let { SmartLists.songs(it) }?.firstOrNull { it.thumb.isNotEmpty() || it.isFile }?.let { artModel(it) }
        "mood" -> MoodLists.songs(p.id).firstOrNull { it.thumb.isNotEmpty() || it.isFile }?.let { artModel(it) }
        "album" -> if (p.source == "local") runCatching { Music.albums() }.getOrNull()?.firstOrNull { it.first.id == p.id }?.second?.firstOrNull()?.let { artModel(it) }
            else p.thumb.ifEmpty { null }
        "genre" -> runCatching { Music.genres() }.getOrNull()?.firstOrNull { it.first == p.id }?.second?.firstOrNull()?.let { artModel(it) }
        "folder" -> runCatching { Music.folderSongs() }.getOrNull()?.firstOrNull { it.first == p.id }?.second?.firstOrNull()?.let { artModel(it) }
        else -> p.thumb.ifEmpty { null }
    }
}

private fun pinIco(p: Pin) = when (p.kind) {
    "artist" -> Ico.PERSON; "album" -> Ico.DISC; "genre" -> Ico.GENRE; "folder", "listfolder" -> Ico.FOLDER; "mood" -> Ico.MOOD; else -> Ico.PLAYLIST
}

/** Pinned: what you pinned, the newest first; a tap opens it, a long-press unpins it or moves it up. */
fun LazyListScope.pinnedView(ui: Ui) {
    val pins = ranked(ui, Music.pins.filter { fits(ui, it.title, it.sub, PIN_KINDS[it.kind] ?: "") }, by = { it.sub }) { it.title }
    if (Music.pins.isEmpty()) { item { Empty("Nothing pinned yet", "Long-press a playlist, artist, album, genre or folder and pick Pin, or tap Pin on its page.") }; return }
    item { Section("${pins.size} PINNED") }
    fun menu(p: Pin) {
        ui.choices = p.title to listOfNotNull(pinChoice(p),
            if (Music.pins.firstOrNull()?.key != p.key) "Move to the top" to { Music.pins.removeAll { it.key == p.key }; Music.pins.add(0, p); Music.saveState() } else null)
    }
    laidOutItems(pins, ui, key = { "pin-" + pins[it].key }, names = { pins[it].title }, row = { i ->
        val p = pins[i]
        val label = listOf(PIN_KINDS[p.kind] ?: "", p.sub).filter { it.isNotEmpty() }.joinToString(" · ")
        PlaylistRow(Album(p.id, p.title, label, ""), pinArt(p), onLongClick = { menu(p) }) { openPin(ui, p) }
    }) { i, mod, compact ->
        val p = pins[i]
        Tile(pinArt(p), p.title, PIN_KINDS[p.kind] ?: "", mod, compact, round = p.kind == "artist", ico = pinIco(p),
            onLongClick = { menu(p) }) { openPin(ui, p) }
    }
}
