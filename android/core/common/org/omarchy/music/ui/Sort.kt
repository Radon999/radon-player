package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.omarchy.music.EditedSongs
import org.omarchy.music.FavShownRules
import org.omarchy.music.FlacDepths
import org.omarchy.music.LyricsScan
import org.omarchy.music.MoodExamples
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.PlaySorts
import org.omarchy.music.SORT_NAMES
import org.omarchy.music.SongYears
import org.omarchy.music.SortData
import org.omarchy.music.SoundCloud
import org.omarchy.music.StreamLibrary
import org.omarchy.music.StreamLibraryRules
import org.omarchy.music.TasteService
import org.omarchy.music.Track
import org.omarchy.music.songKey
import org.omarchy.music.sortBy
import org.omarchy.music.sortFlipped
import org.omarchy.music.sortGoesUp
import org.omarchy.music.sortNeedsFacts
import org.omarchy.music.sortWay

// The Sort menu every list has: a drop-down naming the sort, which opens the list of sorts, and beside it which way it goes.

/** tab's sort now (kept per tab), from options, default if none was picked. */
fun sortNow(tab: String, options: List<String>, default: String = options.first()) = Music.sortOf(tab, default, options)

/** "Sort: Recently added ▾" and, beside it, "↓ Newest first": a tap on the first lists the tab's sorts, on the second turns
 *  the list round. What's picked is kept for the tab. names: other words for some of them (a list's own order, say "Your
 *  order"; "order way" and "order-desc way": which way round that is, see [newestFirst]). */
@Composable
fun SortMenu(tab: String, options: List<String>, default: String = options.first(), names: Map<String, String> = emptyMap()) {
    SortDrop(sortNow(tab, options, default), options, names) { Music.setSort(tab, it) }
}

/** The names of a list whose own order is the newest first (Recently played, Favorites…), by what that order is of. */
fun newestFirst(name: String) = mapOf("order" to name, "order way" to "Newest first", "order-desc way" to "Oldest first")

/** (9.0.5, the owner's) The Sort drop-down itself, the same on every list: now, and pick for another. */
@Composable
fun SortDrop(now: String, options: List<String>, names: Map<String, String> = emptyMap(), pick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // (a list's own order named by the list: "Your order", whichever way it goes)
    fun named(k: String, usual: String) = names[k] ?: names[sortFlipped(k)] ?: usual
    val by = sortBy(now)
    fun wayOf(k: String) = names["$k way"] ?: sortWay(k)
    val turned = "order way" in names   // (a list whose own order is the newest first: that is descending)
    fun up(k: String) = sortGoesUp(k) != (turned && k.startsWith("order"))
    fun arrow(k: String) = if (up(k)) "↑" else "↓"
    val way = wayOf(now)
    // (31 Dec 2026, the owner's) While the page is searched: the most relevant first and this button grey, until it's tapped.
    // A tap sorts what was found by the list's own Sort and opens the menu, which has Most relevant too, to go back to it
    val ui = LocalSearched.current
    val searching = ui != null && searchingHere(ui)
    val relevant = ui != null && mostRelevant(ui)
    Box {
        if (relevant) GreyChip("Sort: Most relevant ▾") { ui!!.searchSorted = true; open = true }
        else Chip("Sort: ${named(now, SORT_NAMES[now] ?: now)} ▾", searching) { open = true }   // (lit: what was found is sorted)
        DropdownMenu(open, { open = false }, containerColor = C.light) {
            if (searching) {
                DropdownMenuItem({ Text((if (relevant) "✓  " else "     ") + "Most relevant", style = T.body) }, { open = false; ui!!.searchSorted = false })
                androidx.compose.material3.HorizontalDivider(color = C.line)
            }
            // Which way round first, then what by
            if (way.isNotEmpty() && by != null) {
                listOf(by.up, by.down).sortedByDescending { up(it) }.forEach { k ->
                    DropdownMenuItem({ Text((if (k == now) "✓  " else "     ") + "${arrow(k)} ${if (up(k)) "Ascending" else "Descending"} · ${wayOf(k)}", style = T.body) }, { open = false; pick(k) })
                }
                androidx.compose.material3.HorizontalDivider(color = C.line)
            }
            options.mapNotNull { sortBy(it) }.distinct().forEach { b ->
                DropdownMenuItem({ Text((if (b === by) "✓  " else "     ") + named(b.first, b.menu), style = T.body) }, { open = false; if (b !== by) pick(b.first) })
            }
        }
    }
    if (way.isNotEmpty() && !relevant) Chip("${arrow(now)} $way", false) { pick(sortFlipped(now)) }
}

/** A button that isn't in force now (Sort, while a search shows the most relevant first): grey whatever the theme. */
@Composable
private fun GreyChip(text: String, onClick: () -> Unit) {
    Text(text, style = T.tab.copy(color = if (C.isLight) Color(0xFF8C8C8C) else Color(0xFF7C7C7C)), modifier = Modifier.clip(R.pill)
        .background(Color.Gray.copy(alpha = 0.08f)).clickable(onClick = onClick).padding(horizontal = Themes.pad(12.dp), vertical = Themes.pad(6.dp)))
}

/** "Select all" beside Sort and Show on a list of songs: picks every song listed (what Show left, not the ones it
 *  hides), as holding one and picking the rest would. All picked already: it reads "Deselect all" and unpicks them. */
@Composable
fun SelectAll(ui: Ui, songs: List<Track>) {
    if (songs.isEmpty()) return
    val all = ui.selecting && ui.selected.size >= songs.size && songs.all { it.id in ui.selected }
    Chip(if (all) "Deselect all" else "Select all", all) {
        if (all) songs.forEach { ui.selected.remove(it.id) }
        else {
            if (!ui.selecting) ui.startSelecting(songs, null, null)
            ui.selected.putAll(songs.associateBy { it.id })
        }
    }
}

/** Show: all songs, or only one kind (favorites or not, on this device or streamed, played or never), beside Sort on every list of songs. What's picked is kept for
 *  each list (tab) while the app is open, and starts at All songs: a list never opens with songs missing. */
object FavShown {
    private val modes = androidx.compose.runtime.mutableStateMapOf<String, String>()
    fun of(tab: String): String = modes[tab] ?: FavShownRules.ALL
    fun set(tab: String, mode: String) { if (mode == FavShownRules.ALL) modes.remove(tab) else modes[tab] = mode }
    /** A favorite of yours: starred (a SoundCloud song: liked there, as its star does). */
    fun starred(t: Track): Boolean =
        if (t.source == SoundCloud.KEY) t.id in Music.liked else Music.favorites.has(t)
    /** list as tab shows it now (the very list while it shows all songs). */
    fun only(tab: String, list: List<Track>): List<Track> {
        val m = of(tab)
        if (m == FavShownRules.ALL) return list
        Music.musicVersion; Music.savedVersion   // a star given or taken, a song downloaded: looked at again
        LyricsScan.version; FlacDepths.version; SongYears.version
        MoodExamples.version; EditedSongs.version
        return FavShownRules.only(list, m, facts())
    }
    /** Tells whether a fact is true of a song, for one look through a list. */
    fun facts(): (String, Track) -> Boolean {
        val now = System.currentTimeMillis() / 1000.0
        // The songs in your playlists (not the smart ones, which fill themselves), worked out once a look
        val listed by lazy { Music.lists.all().filter { it.smart == null }.flatMapTo(HashSet()) { p -> p.tracks.map { songKey(it) } } }
        // The names more than one song of My music has (your files and your streamed library), once a look too
        val shared by lazy { FavShownRules.sharedNames(Music.mySongs() + StreamLibrary.songs()) }
        fun twice(t: Track) = FavShownRules.nameKey(t.title, t.artist)?.let { it in shared } ?: false
        return { f, t -> runCatching { if (f == "samename") twice(t) else fact(f, t, now) { songKey(it) in listed } }.getOrDefault(false) }
    }

    // When you last played each song (Not played in the last year): worked out away from the screen, the first time
    // it's asked for and again when your music changes; until it's ready nothing is shown as not played.
    private var lastHeard by androidx.compose.runtime.mutableStateOf<((Track) -> Long)?>(null)
    private var lastFor = -1
    private var lastBusy = false
    /** Changes when what's worked out in the background does (for what is kept from it). */
    val stamp: Any? get() = lastHeard
    private fun lastOf(t: Track): Long? {
        val v = Music.musicVersion
        if ((lastHeard == null || lastFor != v) && !lastBusy) {
            lastBusy = true; lastFor = v
            Music.bg({ TasteService.lastHeardOf() }) { m, _ -> lastBusy = false; lastHeard = m ?: { 0L } }
        }
        val m = lastHeard ?: return null
        return m(t)
    }

    /** Whether a fact (see FavShownRules) is true of a song: of your own copy of it, where you have one. */
    private fun fact(fact: String, t: Track, now: Double, listed: (Track) -> Boolean): Boolean {
        val F = FavShownRules
        if (fact == "fav") return starred(t)
        if (fact == "played") return ShownPlays.of(t) > 0 || t.plays > 0 || ShownPlays.of(Music.localOf(t)) > 0   // (your copy's, as its row shows)
        if (fact == "stale") return lastOf(t)?.let { F.stale(it, now.toLong()) } ?: false
        if (fact == "skipped") return Music.songStats.get(t).let { (skips, full) -> F.oftenSkipped(skips, full) }
        val own = Music.localOf(t)
        if (fact.startsWith("decade:")) return F.inDecade(SongYears.of(own), fact.removePrefix("decade:").toIntOrNull() ?: 0)
        return when (fact) {
            "here" -> onThisDevice(own)
            "listed" -> listed(t) || listed(own)
            "untagged" -> F.untagged(own.title, own.artist, own.album)
            // (what the lyrics scanner and the Lyrics tab have found and kept: in the file, or in the app)
            "lyrics" -> LyricsScan.stateOf(own) in setOf(LyricsScan.FILE, LyricsScan.APP)
            // (by the format its row shows: FLAC, WAV, AIFF, ALAC)
            "lossless" -> ((Music.lib.items[own.id]?.let { formatBadge(it.format, it.quality) } ?: FlacDepths.badge(own.file)) ?: "")
                .substringBefore(' ').lowercase() in setOf("flac", "wav", "aiff", "aif", "alac")
            "mood" -> Moods.of(own) != null
            "soundonly" -> F.soundOnly(Moods.all(own))
            "feelonly" -> F.feelOnly(Moods.all(own))
            "example" -> MoodExamples.marked(own)
            "edited" -> F.recent(maxOf(EditedSongs.at(own), EditedSongs.at(t)).toDouble(), now)
            "recent" -> F.recent(maxOf(own.added, t.added), now)
            else -> true
        }
    }
}

/** list as tab shows it (see [FavShown]), worked out again only when the list, the pick or your favorites change. */
@Composable
fun favShown(tab: String, list: List<Track>): List<Track> {
    val m = FavShown.of(tab)
    if (m == FavShownRules.ALL) return list
    return remember(list, m, Music.musicVersion, Music.savedVersion, ShownPlays.stamp, LyricsScan.version, Moods.version,
        MoodExamples.version, FavShown.stamp, SongYears.version, EditedSongs.version) { FavShown.only(tab, list) }
}

/** "Show: All ▾" beside Sort: a tap asks which to show, all songs, favorites only or non-favorites only. Lit while
 *  the list is narrowed. */
@Composable
fun FavMenu(tab: String, inPlaylist: Boolean = false, noun: String = "songs", without: Set<String> = emptySet()) {   // inPlaylist: a playlist of yours (what it lacks can be shown)
    // noun: what the list is of ("artists", "albums"…: see ShownGroups); without: kinds that say nothing here
    var open by remember { mutableStateOf(false) }
    val now = FavShown.of(tab)
    val F = FavShownRules
    var decades by remember { mutableStateOf(false) }   // the menu's second page: By decade ›
    val years = SongYears.reading      // reading your files' years, the first time a decade is picked
    Box {
        Chip(F.chip(now) + (if (now.startsWith("decade:") && years != null) "  (reading ${years.first} of ${years.second})" else ""), now != F.ALL) { decades = false; open = true }
        DropdownMenu(open, { open = false }, containerColor = C.light) {
            @Composable fun line(k: String) = DropdownMenuItem({ Text((if (k == now) "✓  " else "     ") + (if (k == F.ALL) "All $noun" else F.name(k)), style = T.body) }, { open = false; FavShown.set(tab, k) })
            if (!decades) {
                line(F.ALL)
                if (inPlaylist) line(F.OUTSIDE)
                if (noun == "artists") line(F.SEVERAL)
                F.MODES.forEach { if (it != F.ALL && it !in without) line(it) }
                DropdownMenuItem({ Text((if (now.startsWith("decade:")) "✓  " else "     ") + "By decade  ›", style = T.body) }, { decades = true })
            } else {
                DropdownMenuItem({ Text("‹  Back", style = T.body.copy(color = C.muted)) }, { decades = false })
                F.DECADES.forEach { line(F.decade(it)) }
            }
        }
    }
}

/** Under a list's Sort and Show buttons, when Show leaves no song: says so (the buttons stay, so it can be put back). */
fun androidx.compose.foundation.lazy.LazyListScope.favNone(tab: String, shown: List<*>) {
    val m = FavShown.of(tab)
    if (shown.isNotEmpty() || m == FavShownRules.ALL) return
    item(key = "fav-none-$tab") { Empty(FavShownRules.none(m), "Show is set to “${FavShownRules.name(m)}”. Tap Show and pick All to see every song again.") }
}

/** A small star: the song is a favorite of yours. On every row, tile and queue line a song has. */
@Composable
fun FavStar(t: Track, size: Dp, modifier: Modifier = Modifier,
            color: Color = C.accent) {
    Music.musicVersion
    if (FavShown.starred(t)) Icon(Ico.STAR, color, size, modifier)
}

/** (8.4.11, the owner's) A song that's a mood example: the mood face when you changed its moods, the face with a green
 *  tick when they were right already (Mood is right). Nothing when it isn't one. */
@Composable
fun MoodMark(t: Track, size: Dp, modifier: Modifier = Modifier) {
    val ex = MoodExamples
    val k = ex.markOf(t)
    if (k == ex.NOT_MARKED) return
    MoodFace(k == ex.RIGHT, size, modifier)
}

/** (8.4.27, the owner's) A mood (the Moods tab) every song of which is a mood example: the face, with the green tick
 *  when every one was marked right. Nothing while a song in it isn't an example yet (a scan put a new one in). */
@Composable
fun MoodSetMark(songs: List<Track>, size: Dp, modifier: Modifier = Modifier) {
    val ex = MoodExamples
    val face = androidx.compose.runtime.remember(songs, ex.version) {
        runCatching { StreamLibraryRules.moodFace(songs.map { when (ex.markOf(it)) { ex.RIGHT -> true; ex.CHANGED -> false; else -> null } }) }.getOrDefault("")
    }
    if (face.isEmpty()) return
    MoodFace(face == "right", size, modifier)
}

/** The mood face, with a green tick when right. */
@Composable
fun MoodFace(right: Boolean, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier) {
        Icon(Ico.MOOD, C.accent, size)
        if (right) Box(Modifier.align(androidx.compose.ui.Alignment.BottomEnd)
            .offset(x = size * 0.3f, y = size * 0.2f).clip(androidx.compose.foundation.shape.CircleShape)
            .background(MOOD_RIGHT_GREEN)) { Icon(Ico.CHECK, Color.White, size * 0.6f) }
    }
}
internal val MOOD_RIGHT_GREEN = Color(0xFF2EAD4B)

/** items sorted by work, given what the sort needs; sorts that look something up (plays, year…) are worked out away from the
 *  screen (the list stays as it was until they're ready). */
@Composable
fun <T> rememberSorted(items: List<T>, sort: String, away: Boolean = sortNeedsFacts(sort), work: (SortData) -> List<T>): List<T> {
    if (!away) return remember(items, sort) { runCatching { work(Music.sortData(sort)) }.getOrDefault(items) }
    val out by produceState(items, items, sort, PlaySorts.stamp(sort)) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { work(Music.sortData(sort)) }.getOrDefault(items)
        }
    }
    return out
}
