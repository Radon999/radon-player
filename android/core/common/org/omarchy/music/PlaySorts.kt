package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Sorting by how you listen: each tab's sort, how often you played each song (the stats and the plays here), a
 *  playlist's songs as its sort says, and Smart shuffle's weights. [Music] keeps the names the screens call and
 *  hands on. */
object PlaySorts {
    /** Each tab's sort (its Sort menu), kept: tab -> a key of SORT_NAMES. */
    fun of(tab: String, default: String, allowed: List<String>): String = pick(Music.tabSorts[tab], default, allowed)
    fun set(tab: String, sort: String) { Music.tabSorts[tab] = sort; Music.saveState() }

    /** The sort a tab uses: the one kept for it when the tab allows it, else the tab's usual one. (Before 9.0.5 a release's
     *  year was kept as "created".) */
    fun pick(kept: String?, default: String, allowed: List<String>): String {
        val k = if (kept in setOf("created", "created-old") && kept !in allowed) kept!!.replace("created", "year") else kept
        return k?.takeIf { it in allowed } ?: default
    }

    /** (blocking) What the sort needs to know of each song ([SortData]): how often you played it, when last, its year… Each
     *  is asked of your own copy of the song, where you have one. */
    fun data(sort: String): SortData {
        if (sort.startsWith("album") || sort.startsWith("artist")) return PLACES
        if (!sortNeedsFacts(sort)) return SortData.NONE
        val counts = if (sort.startsWith("plays")) runCatching { counts() }.getOrDefault(emptyMap()) else emptyMap()
        val last = if (sort.startsWith("played")) runCatching { TasteService.lastHeardOf() }.getOrNull() else null
        fun <R> own(none: R, of: (Track) -> R): (Track) -> R = { t -> runCatching { of(Music.localOf(t)) }.getOrDefault(none) }
        fun mine(t: Track) = t.isFile || Music.lib.has(t.id)
        return SortData(
            plays = { counts[PlaysApart.playKey(it)] ?: it.plays }, last = { last?.invoke(it) ?: 0L },
            year = own(0) { SongYears.of(it) },
            genre = own("") { t -> if (mine(t)) Music.genreOf(t).takeIf { it != ReleaseTabRules.UNKNOWN_GENRE }.orEmpty() else "" },
            fav = { t -> if (t.source == SoundCloud.KEY) t.id in Music.liked else Music.favorites.has(t) },
            skips = { Music.songStats.get(it).first }, heard = { Music.songStats.get(it).second },
            energy = own(0) { t -> if (Moods.sound(t) == null && Moods.of(t) == null) 0 else Moods.energy(t) },
            tempo = own(0.0) { t -> Moods.sound(t)?.bpm?.toDouble() ?: 0.0 },
            quality = own(0.0) { t -> FlacDepths.rank(Music.lib.items[t.id]?.file ?: t.file) },
            folder = own("") { t -> if (mine(t)) Music.folderOf(t) else "" })
    }
    /** Where each song is on its album, as your files say (disc, then track): an album's songs in its order. */
    private val PLACES = SortData(place = { t -> t.file?.let { Music.local.extras[it] }?.let { it.disc * 1000 + it.track } ?: 0 })

    /** What a sort's outcome goes by, besides the list: when it changes, the list is sorted again. */
    internal fun stamp(sort: String): List<Any?> = listOf(Music.musicVersion, Music.savedVersion, nowVer) + when (sortBy(sort)?.first) {
        "plays", "played" -> listOf(System.identityHashCode(Stats.songs))
        "year" -> listOf(SongYears.version)
        "rate" -> listOf(FlacDepths.version)
        "energy", "tempo" -> listOf(Moods.version)
        else -> emptyList()
    }

    /** song key -> how often you played it: the stats (Last.fm and Spotify too), else the plays here. */
    fun counts(): Map<Pair<String, String>, Int> {
        // (made once and kept until the stats, the plays here or the songs' albums change: every list sorted by plays,
        // and every row's plays, asked for it afresh)
        val mark = listOf(System.identityHashCode(Stats.songs), Music.plays.items.size, Music.plays.items.values.sumOf { it.plays },
            System.identityHashCode(PlaysApart.split), Prefs.text(SeparatedRules.PREF).hashCode(), Prefs.text(PlayEditRules.PREF).hashCode(),
            System.identityHashCode(runCatching { Music.albumPicks }.getOrNull()), System.identityHashCode(runCatching { Music.songPicks }.getOrNull()), Music.musicVersion)
        countsMade?.takeIf { it.first == mark }?.let { return it.second }
        return countsNow().also { countsMade = mark to it }
    }
    @Volatile private var countsMade: Pair<List<Int>, Map<Pair<String, String>, Int>>? = null

    private fun countsNow(): Map<Pair<String, String>, Int> = merged(
        Music.plays.items.values.map { PlaysApart.playKey(it.track) to it.plays },
        // (two different songs of one name: each its own count, by its album: PlaysApart)
        Stats.songs.map { s -> PlaysApart.key(Stats.statsKey(s.title, s.artist), s.title, s.artist, s.album) to s.plays }).let { all ->
            // …and the plays a song you separated was given (SeparatedRules.carried), on top of its own
            val given = runCatching { SeparatedRules.carried(SeparatedRules.parse(Prefs.text(SeparatedRules.PREF))) }.getOrDefault(emptyMap())
            // …and the plays put right by hand (Edit plays…: PlayEditRules)
            val edits = runCatching { PlayEditRules.parse(Prefs.text(PlayEditRules.PREF)) }.getOrDefault(emptyList())
            // …and the plays a merge put on an album this device's copy isn't on: that copy's (MostPlayed.mergedOnto)
            val onto = runCatching { MostPlayed.mergedOnto() }.getOrDefault(emptyList())
            if (given.isEmpty() && edits.isEmpty() && onto.isEmpty()) all else HashMap(all).also { m ->
                onto.forEach { (t, c) ->
                    val k = PlaysApart.playKey(t)
                    if (k != PlaysApart.key(Stats.statsKey(c.title, c.artist), c.title, c.artist, c.album)) m.merge(k, c.plays, Int::plus)
                }
                given.forEach { (k, n) -> m.merge(k, n, Int::plus) }
                edits.forEach { e -> val k = PlaysApart.key(Stats.statsKey(e.title, e.artist), e.title, e.artist, e.album); m[k] = ((m[k] ?: 0) + e.delta).coerceAtLeast(0) }
            }
        }

    /** The plays here and the stats' as one count per song: where both know a song, the higher of the two (the
     *  stats hold the plays here too, so they are not added up). */
    fun <K> merged(here: List<Pair<K, Int>>, stats: List<Pair<K, Int>>): Map<K, Int> {
        val out = HashMap<K, Int>()
        here.forEach { (k, n) -> out[k] = n }
        stats.forEach { (k, n) -> out.merge(k, n) { a, b -> maxOf(a, b) } }
        return out
    }

    /** When each song was last heard: the later of the play here and the one heard anywhere (seconds), into here. */
    fun <K> latest(here: MutableMap<K, Double>, anywhere: Map<K, Long>?) {
        anywhere?.forEach { (k, t) -> if (t > (here[k] ?: 0.0)) here[k] = t.toDouble() }
    }

    /** A playlist's songs as its Sort says. wait: sorted here and now, whatever has to be looked up (a widget's Play);
     *  else a sort that needs that shows once it's ready ([SortedLists]). */
    fun playlist(tracks: List<Track>, id: String? = null, wait: Boolean = false): List<Track> {
        val sort = playlistSortOf(id)
        // (away from the screen your songs are gathered first if they changed: sorted halfway through that, some songs had
        // their dates and some hadn't. On the screen: as far as they're known, and again once they are: nowVer)
        fun sorted(d: SortData): List<Track> { val now = gathered(); return sortSongsAsNow(tracks, sort, d) { t -> now[t.id] ?: runCatching { Music.localOf(t) }.getOrDefault(t) } }
        return if (wait) sorted(data(sort)) else SortedLists.of("playlist:" + id.orEmpty(), tracks, sort) { d ->
            if (d === SortData.NONE) sortSongsAsNow(tracks, sort, data(sort)) { asNow(it) } else sorted(d) }
    }

    // A sort of its own for each playlist (PlaylistSortRules): the one picked in it; else the last one picked anywhere
    private var own: Map<String, String>? = null
    private fun ownSorts() = own ?: PlaylistSortRules.parse(Prefs.text(PlaylistSortRules.PREF)).also { own = it }
    private val picks = androidx.compose.runtime.mutableStateOf(0)   // (read where a sort is shown: a pick redraws it)
    /** The sorts kept came anew (a sync, a backup put back). */
    fun forgetPlaylistSorts() { own = null; picks.value++ }
    fun playlistSortOf(id: String?): String { picks.value; return PlaylistSortRules.of(id, ownSorts(), Music.playlistSort) }
    fun pickPlaylistSort(sort: String, id: String?) {
        if (id != null) { own = PlaylistSortRules.picked(ownSorts(), id, sort); Prefs.setText(PlaylistSortRules.PREF, PlaylistSortRules.write(own!!)) }
        Music.playlistSort = sort; Music.saveState(); picks.value++
    }

    private var nowVer by androidx.compose.runtime.mutableStateOf(-1)   // (read by the lists on the screen: sorted again once it's in)
    @Volatile private var nowById: Map<String, Track> = emptyMap()
    /** (blocking) Your songs by their ids, as they are now. */
    private fun gathered(): Map<String, Track> =
        if (nowVer == Music.songsVersion) nowById else runCatching { Music.mySongs().associateBy { it.id } }.getOrDefault(nowById)

    /** A song as its tags stand today: your own copy of it (the file's or the download's tags as they are now), else
     *  itself. Your songs by their ids are gathered once per change to your music. */
    fun asNow(t: Track): Track {
        val v = Music.songsVersion
        // (8.4.7) Gathered in the background: at a skip the songs were gathered on the spot, and the app stood still
        // while they were. Until the new gathering is in, the last one (and the song's own lookup) answers.
        if (v != nowVer && nowFor != v) {
            nowFor = v
            Music.bg({ runCatching { Music.mySongs().associateBy { it.id } }.getOrNull() }) { m, _ -> if (m != null && nowFor == v) { nowById = m; nowVer = v } }
        }
        val hit = nowById[t.id]
        return hit ?: runCatching { Music.localOf(t) }.getOrDefault(t)
    }
    private var nowFor = -1

    /** Smart shuffle (Settings › Playback): each song's weight, more for the ones you love (play a lot) that you haven't
     *  heard in a while; null (plain chance) with it off. */
    fun shuffleWeight(): ((Track) -> Double)? {
        if (Neglected.mode() != RestedRules.SMART) return null
        val apart = TasteService.current?.apart ?: SongsApart.now   // (9.0.4: two songs of one name, each its own)
        val plays = HashMap<Pair<String, String>, Int>()
        for (st in Stats.songs.take(20000)) plays.putIfAbsent(apart.key(st.title, st.artist, st.album), st.plays)   // (most played first: a name's main song)
        val last = HashMap<Pair<String, String>, Double>()
        for (e in Music.plays.items.values) { val k = apart.key(e.track); last[k] = maxOf(last[k] ?: 0.0, e.last) }
        // …and when you last heard it anywhere (Last.fm, your imports), from what TasteService has now: never waited for
        latest(last, TasteService.current?.last)
        val now = System.currentTimeMillis() / 1000.0
        return { t -> apart.key(t).let { k -> smartWeight(plays[k] ?: 0, last[k] ?: 0.0, now) } }
    }
}
