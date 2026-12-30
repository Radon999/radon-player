package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.Found
import org.omarchy.music.Music
import org.omarchy.music.SOURCES
import org.omarchy.music.Track
import org.omarchy.music.linkSource
import org.omarchy.music.localMatches
import org.omarchy.music.rankSongs
import org.omarchy.music.norm

// The Search tab: what's looked for, on every service, and what was found.

/** Prefs: an artist's page leaves out the releases only Genius lists (Hide Genius-only, by Select on the page). */
internal const val HIDE_GENIUS = "artist_hide_genius"
private fun searchName(key: String) = if (key == "local") "your music" else if (key == "genius") "Genius" else SOURCES[key] ?: ""

/** Search: the songs of each artist and album you picked whole (hold or right-click its row), by the row's key. */
private val searchPicks = androidx.compose.runtime.mutableStateMapOf<String, List<Track>>()

/** Whether a row's songs are all picked: its tick while you're picking (null: no tick, not picking). */
private fun pickedAll(ui: Ui, key: String): Boolean? =
    if (!ui.selecting) null else searchPicks[key]?.let { s -> s.isNotEmpty() && s.all { it.id in ui.selected } } ?: false

/** An artist's or an album's songs, all picked at once (or, all picked already, all taken out again). songs is
 *  asked off the screen's thread: a service's album or artist has to be fetched. */
private fun pickAll(ui: Ui, key: String, what: String, songs: () -> List<Track>) {
    val had = searchPicks[key]
    if (ui.selecting && had != null && had.isNotEmpty() && had.all { it.id in ui.selected }) { had.forEach { ui.selected.remove(it.id) }; return }
    Music.bg(songs) { got, err ->
        if (got.isNullOrEmpty()) {
            Music.toast(if (err != null) "Couldn't get the songs of $what: ${err.message?.take(80)}" else "No songs found for $what")
            return@bg
        }
        searchPicks[key] = got
        if (!ui.selecting) ui.startSelecting(got, null, null)
        got.forEach { ui.selected[it.id] = it }
        Music.toast("%,d song%s of %s picked".format(got.size, if (got.size != 1) "s" else "", what))
    }
}

@Composable
fun SearchTab(ui: Ui) {
    val res = ui.found
    val where = searchName(ui.foundIn.ifEmpty { Music.searchIn })
    PlaceColumn(Modifier.fillMaxSize()) {
        // A new search on its way while the last one's results show: said at the top, so they aren't taken for the new ones
        if (ui.searching && res != null && !res.isEmpty) item {
            Text("Searching $where for “${ui.searched}”…", style = T.sub.copy(color = C.accent), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        // The Search tab's last ten searches (its own, apart from each page's), while the search bar is empty
        if (ui.query.isBlank()) item { RecentSearches("search") { q -> ui.query = q; ui.pages.clear(); runSearch(ui) } }
        when {
            ui.searching && (res == null || res.isEmpty) -> item { Empty("Searching $where…") }   // else what was found stays till the new results come
            res == null -> item { Empty("Search ${searchName(Music.searchIn)}", "Songs, artists or albums: pick where with the menu by the search bar. Or paste a link to a song, an album or a playlist.") }
            res.isEmpty -> item { Empty("Nothing found", "${ui.query}\nin $where") }
            else -> {
                // The song that is just what you typed, before everything else (it is in Songs below as well)
                if (res.best.isNotEmpty() && (res.songs.size > res.best.size || res.artists.isNotEmpty() || res.albums.isNotEmpty())) {
                    item { Section("BEST MATCH") }
                    tracks(res.best, ui, "search", section = "search-best") { t ->
                        when (Music.tabOf(t)) { "album" -> "In Albums"; "ep" -> "In EPs"; "single" -> "In Singles"; else -> org.omarchy.music.SearchVersions.note(t) }
                    }
                }
                if (res.artists.isNotEmpty()) {
                    item { Section("ARTISTS") }
                    // Their pictures as on the Artists tab (looked up for the ones not known yet)
                    item { androidx.compose.runtime.LaunchedEffect(res) { Music.lookUpArtists(res.artists.map { it.title }) } }
                    items(res.artists.size) { i ->
                        val a = res.artists[i]
                        val key = "artist:${ui.foundIn}:${norm(a.title)}"
                        val from = ui.foundIn
                        // Hold (right-click on the PC): every song of theirs picked, as songs are picked. In your music,
                        // all you have of them; on a service, the songs their page lists. Picking: a tap does the same.
                        val pick = { pickAll(ui, key, a.title) {
                            if (from in SOURCES) Music.artistInfo(a.title, from)?.top.orEmpty() else Music.artistSongs(a.title) } }
                        PlaylistRow(a, artistArt(a.title, a.thumb), onLongClick = pick, checked = pickedAll(ui, key)) {
                            if (ui.selecting) pick()
                            else if (from == "genius") {
                                // Genius tells same-named artists apart with a word in brackets ("Hoax (UK)"): the page is
                                // the name's, and with several of that name found, sorted with the one you tapped
                                val name = a.title.replace(Regex("""\s*\([^)]*\)\s*$"""), "").ifBlank { a.title }
                                if (res.artists.count { org.omarchy.music.GeniusRules.sameNamed(name, it.title) } > 1 && a.id.all { it.isDigit() })
                                    org.omarchy.music.GeniusArtists.pick(name, a.id)
                                ui.pages += Ui.Page.Artist(name, null)
                            }
                            else ui.pages += Ui.Page.Artist(a.title, ui.foundIn.takeIf { it in SOURCES }) }
                    }
                }
                if (res.albums.isNotEmpty()) {
                    item { Section(if (ui.foundIn == "genius") "ALBUMS, EPS AND SINGLES" else "ALBUMS") }
                    items(res.albums.size) { i ->
                        val al = res.albums[i]
                        val mine = res.albumTracks[al.id]
                        val key = "album:${ui.foundIn}:${al.id}"
                        val from = ui.foundIn
                        // Hold (right-click): all the album's songs picked; yours when it's one of yours, else the service's
                        val pick = { pickAll(ui, key, al.title) {
                            mine ?: if (from == "genius") org.omarchy.music.GeniusSearch.albumSongs(al) else Music.sources[from]?.album(al.id).orEmpty() } }
                        PlaylistRow(al, mine?.firstOrNull()?.let { artModel(it) }, onLongClick = pick, checked = pickedAll(ui, key)) {
                            if (ui.selecting) pick()
                            else if (from == "genius" && mine == null) {   // Genius has only names: the release's songs are asked for, then it opens
                                val at = ui.pages.size
                                Music.toast("Opening “${al.title}”…")
                                Music.bg({ org.omarchy.music.GeniusSearch.albumSongs(al) }) { got, err ->
                                    if (got.isNullOrEmpty()) Music.toast(if (err != null) "Couldn't open it: ${err.message?.take(80)}" else "Genius lists no songs for “${al.title}”")
                                    else if (ui.tab == "search" && ui.pages.size == at) ui.pages += Ui.Page.AlbumPage(al, "genius", got)
                                }
                            }
                            else ui.pages += Ui.Page.AlbumPage(al, ui.foundIn, mine) }
                    }
                }
                if (res.songs.isNotEmpty()) {
                    if (res.artists.isNotEmpty() || res.albums.isNotEmpty() || res.best.isNotEmpty()) item { Section(if (ui.foundIn == "genius") "SINGLES" else "SONGS") }
                    tracks(res.songs, ui, "search", radio = res.songs.size > 1 && !ui.resultsAreList) { t ->
                        // Your own songs: which tab of My music they're in
                        when (Music.tabOf(t)) { "album" -> "In Albums"; "ep" -> "In EPs"; "single" -> "In Singles"
                            // Genius has no music: a song found there that isn't yours says where it would play from
                            else -> if (ui.foundIn == "genius" && !(t.isFile || t.file != null || Music.lib.has(t.id))) org.omarchy.music.GeniusRules.NOTE else org.omarchy.music.SearchVersions.note(t) }
                    }
                }
            }
        }
    }
}

/** Search where the search bar's menu says (a pasted link: on its own service), for songs, artists and albums. */
/** Search for ui.query. quiet (searching as you type): no messages about services that aren't connected. */
fun runSearch(ui: Ui, quiet: Boolean = false) {
    val q = ui.query.trim()
    if (q.isEmpty()) return
    ui.searched = q
    org.omarchy.music.SearchHistory.add("search", q)   // (each step of one search typed isn't kept: see SearchHistoryRules)
    val link = linkSource(q)
    var key = link ?: Music.searchIn
    if (key == "tidal" && link == null && Music.sources["tidal"]?.signedIn != true) {
        if (!quiet) Music.toast("Tidal isn't connected: searching YouTube Music")
        key = "ytm"
    }
    val seq = ++ui.searchSeq
    ui.tab = "search"
    ui.resultsAreList = Regex("/(playlist|album|mix)/|list=").containsMatchIn(q)
    if (key == "genius") {   // Genius: names only (it has no music), for songs no service has
        ui.foundIn = key
        val cacheKey = "$key|${q.lowercase()}"
        SearchCache.get(cacheKey)?.let { ui.searching = false; ui.found = it; return }
        ui.searching = true
        Music.bg({ org.omarchy.music.GeniusSearch.find(q) }) { res, err ->
            if (res != null && err == null) SearchCache.put(cacheKey, res)
            if (seq != ui.searchSeq) return@bg
            ui.searching = false
            if (err != null) { ui.found = Found(emptyList()); if (!quiet) Music.toast("Genius couldn't be searched: ${err.message?.take(100)}") }
            else ui.found = res
        }
        return
    }
    if (key == "local") {   // your own songs: looked through off the screen's thread, so typing never stutters
        ui.foundIn = key
        ui.searching = true
        Music.bg({ localMatches(Music.mySongs(), q) }) { res, _ ->
            if (seq != ui.searchSeq) return@bg
            ui.searching = false
            ui.found = res ?: Found(emptyList())
        }
        return
    }
    val src = Music.sources[key]
    // (a search given up here ends the one before it too: its answer is no longer wanted, so "Searching…" must not stay)
    if (src == null) { ui.searching = false; if (!quiet) Music.toast("Still connecting to ${SOURCES[key]}…"); return }
    if (!src.signedIn && key in setOf("tidal", "spotify", "apple", "deezer")) { ui.searching = false; if (!quiet) Music.toast("Connect ${SOURCES[key]} in Settings first"); return }
    ui.foundIn = key
    // Searched a moment ago (typing on, then back): at once
    val cacheKey = "$key|${q.lowercase()}|${org.omarchy.music.SearchVersions.explicit}"
    SearchCache.get(cacheKey)?.let { ui.searching = false; ui.found = it; return }
    ui.searching = true
    Music.bg({ if (link != null) Found(src.search(q)) else src.find(q).let { org.omarchy.music.ReleaseRules.search(it) }
            // (a service lists one song several times: the ones that differ in nothing are shown once, the rest say how they differ)
            .let { it.copy(songs = org.omarchy.music.SearchVersions.tidy(it.songs)) }.let { it.copy(songs = rankSongs(it.songs, q)) }.let { it.copy(best = org.omarchy.music.SearchRank.best(it.songs, q)) } }) { res, err ->
        if (res != null && err == null) SearchCache.put(cacheKey, res)
        if (seq != ui.searchSeq) return@bg   // a newer search is on its way
        ui.searching = false
        if (err != null) { ui.found = Found(emptyList()); Music.toast("Search failed: ${err.message?.take(100)}") }
        else ui.found = res
    }
}

/** The last searches' results (for ten minutes), so going back to something you typed shows it at once. */
object SearchCache {
    private val map = object : LinkedHashMap<String, Pair<Long, Found>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, Found>>?) = size > 60
    }
    @Synchronized fun get(k: String): Found? = map[k]?.takeIf { System.currentTimeMillis() - it.first < 600_000 }?.second
    @Synchronized fun put(k: String, f: Found) { map[k] = System.currentTimeMillis() to f }
}
