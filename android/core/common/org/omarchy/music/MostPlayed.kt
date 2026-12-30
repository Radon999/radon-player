package org.omarchy.music

/** Most played's lists: the songs, artists and albums you played most over a period. Every play is added up by
 *  [Stats] (Last.fm's, your Spotify and Apple history's and, without Last.fm, the plays here); this turns the
 *  counts into your own songs where you have them ([YourCopies]) and adds them up by artist and by album. Until
 *  the counts are in, the plays here stand in. The list shows your songs ([shown]); the songs you played and never
 *  saved are in Plays not in your music ([strays]). The period you chose is [Music]'s, which hands on to here. */
object MostPlayed {
    data class TopArtist(val name: String, val plays: Int, val thumb: String)
    data class TopAlbum(val key: String, val title: String, val artist: String, val plays: Int, val tracks: List<Track>)

    /** The songs last made and the counts they were made from: kept until the counts change. One value, so a
     *  reader off the main thread (the DJ) never sees one period's songs with another's counts. */
    @Volatile private var made: Pair<List<Stats.Song>, List<Track>>? = null

    /** What you chose changed (the period): the songs are made again. */
    fun forget() { made = null }

    /** A song's plays were put right by hand (Edit plays…), by [change]: its row shows it at once and moves to its
     *  place, with nothing counted again (counting every song anew took seconds). A song with no row yet (no plays
     *  before): the list is made again. Only the all-time list holds plays added by hand. */
    fun edited(id: String, change: Int) {
        val m = made ?: return
        if (m.first !== Stats.songs) return
        if (m.second.none { it.id == id }) { made = null; return }
        made = m.first to m.second.map { if (it.id == id) it.copy(plays = (it.plays + change).coerceAtLeast(0)) else it }
            .filter { it.plays > 0 }.sortedByDescending { it.plays }
    }

    /** Whether Most played's counts come from somewhere other than the plays here. */
    val fromStats get() = Stats.songs.isNotEmpty() && (LastFm.connected || SpotifyHistory.count > 0 || OtherPlays.count > 0 || AppleHistory.count > 0)

    fun songs(period: String = "all"): List<Track> {
        val counts = if (period == "all") Stats.songs else Stats.periods[period] ?: emptyList()
        if (Stats.songs.isEmpty()) return if (period == "all") Music.plays.top(Int.MAX_VALUE) else emptyList()   // Most played: every song
        made?.let { if (it.first === counts) return it.second }
        val songs = songsOf(if (period == "all") counts + carried() else counts, Music.songIndex())
        made = counts to songs
        return songs
    }

    @Volatile private var shownMade: Pair<List<Any?>, List<Track>>? = null
    private fun yours(t: Track) = t.isFile || t.file != null || runCatching { Music.lib.has(t.id) }.getOrDefault(false)
    /** The songs saved in your playlists that are no file of this device's: the streamed ones, by song ([any]), and
     *  your other device's files with no copy here, by song and the album each is on ([onAlbum]). */
    private class Listed(val any: Set<Pair<String, String>>, val onAlbum: Map<Pair<String, String>, List<String>>) {
        /** Whether plays of this song counted on this album are that saved song's. A stream's always are. Your other
         *  device's file takes only the plays on its own album (or its own single), as the file does on the device
         *  it is on (7.0.1: the phone gave it every album's plays, so plays the PC listed in Plays not in your music
         *  as counted on another album never showed on the phone, where they couldn't be merged). */
        fun has(title: String, artist: String, album: String): Boolean {
            val k = Stats.statsKey(title, artist)
            if (k in any) return true
            val on = onAlbum[k] ?: return false
            return album.isBlank() || PlaysApart.ownSingle(title, album) ||
                on.any { it.isBlank() || sameAlbum(it, album) || PlaysApart.ownSingle(title, it) }
        }
    }
    private fun listedStreams(): Listed {
        val tracks = runCatching { Music.lists.all().flatMap { it.tracks } }.getOrDefault(emptyList())
        val any = tracks.filter { !yours(it) }.mapTo(HashSet()) { Stats.statsKey(it.title, it.artist) }
        val onAlbum = tracks.filter { yours(it) && elsewhere(it) }.groupBy({ Stats.statsKey(it.title, it.artist) }, { it.album })
        return Listed(any, onAlbum)
    }

    /** A playlist's song whose file isn't on this device (your other device's, or one since moved), with no copy of the
     *  song here either: saved in a playlist all the same, so yours as a playlist's streamed song is. */
    private fun elsewhere(t: Track): Boolean = notHere(t) && YourCopies.localCopies[Stats.statsKey(t.title, t.artist)].isNullOrEmpty()
    /** A playlist's song that names a file which is none of this device's songs. */
    fun notHere(t: Track): Boolean {
        if (t.file == null && !t.isFile) return false
        val (ids, files) = hereNow()
        return t.id !in ids && (t.file == null || t.file !in files)
    }
    @Volatile private var hereMade: Triple<Int, Set<String>, Set<String>>? = null
    private fun hereNow(): Pair<Set<String>, Set<String>> {
        val v = Music.musicVersion
        hereMade?.takeIf { it.first == v }?.let { return it.second to it.third }
        val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        val made = Triple(v, songs.mapTo(HashSet()) { it.id }, songs.mapNotNullTo(HashSet()) { it.file })
        hereMade = made
        return made.second to made.third
    }

    /** What the Most played list shows (the owner's rule, 5.3.28): your songs only, the files and downloads on this
     *  device and the songs saved in your playlists. A song you played and never saved is in Plays not in your music
     *  ([strays]) instead: every counted song is in one of the two lists, never both. ([songs] is still every one,
     *  for what your taste is worked out from.) */
    fun shown(period: String = "all"): List<Track> {
        val all = songs(period)
        if (Stats.songs.isEmpty()) return all   // (no counts yet: the plays here stand in)
        val mark = listOf(all, Music.musicVersion, Music.savedVersion)
        shownMade?.let { m -> if (m.first[0] === all && m.first.drop(1) == mark.drop(1)) return m.second }
        val listed = listedStreams()
        return all.filter { yours(it) || listed.has(it.title, it.artist, it.album) }.also { shownMade = mark to it }
    }

    /** The counted songs as songs to play, most played first: your own copy where you have one (mine: [YourCopies.songIndex]),
     *  and the ones you have no copy of as themselves. */
    fun songsOf(counts: List<Stats.Song>, mine: Map<Pair<String, String>, Track>): List<Track> {
        // Two names for one song of yours (a remaster's, a feat.'s): one row, its plays added up.
        val at = LinkedHashMap<String, Track>()
        // The whole of a song you separated is never the new song (SeparatedRules.wholes): its plays stay its own
        val wholes = runCatching { SeparatedRules.wholes(SeparatedRules.parse(Prefs.text(SeparatedRules.PREF))) }.getOrDefault(emptyMap())
        fun thePart(k: Pair<String, String>, t: Track) = wholes[k]?.let { it == Stats.statsKey(t.title, t.artist).first } == true
        for (c in counts) {
            val t = rowFor(c, mine, wholes)
            at[t.id] = at[t.id]?.let { it.copy(plays = it.plays + c.plays) } ?: t.copy(plays = c.plays)
        }
        // Never a song twice: your copy is in the list, so the same song as a stream isn't (MostPlayedRules)
        fun yours(t: Track) = t.isFile || t.file != null || runCatching { Music.lib.has(t.id) }.getOrDefault(false)
        val rows = MostPlayedRules.oneEach(at.values.toList(), ::yours, { Stats.statsKey(it.title, it.artist) }, { it.id },
            { r -> Stats.statsKey(r.title, r.artist).let { k -> mine[k]?.takeIf { yours(it) && !thePart(k, it) }?.id } },
            { streamedOther(it.title, it.artist, it.album) != null })
        return rows.filter { it.plays > 0 }.sortedByDescending { it.plays }   // (plays taken off by hand, down to none: not played)
    }

    @Volatile private var mergedMade: Triple<Any?, Any?, Set<Triple<String, String, String>>>? = null
    /** Every (song, album) your merges put plays on, made again when a merge is added or taken away. */
    private fun mergedAlbums(): Set<Triple<String, String, String>> {
        val albums = runCatching { Music.albumPicks }.getOrDefault(emptyMap()); val songs = runCatching { YourCopies.picks() }.getOrDefault(emptyMap())
        mergedMade?.let { if (it.first === albums && it.second === songs) return it.third }
        return MergedAlbumRules.merged(albums, songs).also { mergedMade = Triple(albums, songs, it) }
    }

    /** (9.0.4) The streamed song you know of this name on this album, when it's another song than your file of the name. */
    private fun streamedOther(title: String, artist: String, album: String): Track? =
        SongsApart.now.song(title, artist, album)?.takeIf { !yours(it) && album.isNotBlank() && sameAlbum(it.album, album) }

    /** The song a count is shown as: your copy of it, or (a song you haven't got, or on an album your copy isn't on) itself. */
    private fun rowFor(c: Stats.Song, mine: Map<Pair<String, String>, Track>, wholes: Map<Pair<String, String>, String>): Track {
        var t = YourCopies.fmSong(c.title, c.artist, c.thumb, mine, c.album)
        if (wholes[Stats.statsKey(c.title, c.artist)]?.let { it == Stats.statsKey(t.title, t.artist).first } == true) t = standIn(c)
        // A song is its album's too: plays on an album your copy isn't on are another song's (one you haven't got),
        // never added to your copy from another album
        // (plays on the song's own single are the song's: your copy's, whichever album it's on)
        // (…but plays a merge of yours put on that album are your song's, whichever album this device's copy is on:
        // the merge was made on your other device, for its copy's album. MergedAlbumRules, 7.0.2)
        if (c.album.isNotBlank() && t.album.isNotBlank() && !sameAlbum(t.album, c.album) &&
            !PlaysApart.ownSingle(c.title, c.album) && !PlaysApart.ownSingle(t.title, t.album) &&
            !MergedAlbumRules.has(mergedAlbums(), c.title, c.artist, c.album)) t = streamedOther(c.title, c.artist, c.album) ?: standIn(c)
        return t
    }

    /** A counted song that is none of yours ([track]: it as a song to play, with its plays) and the counts it is made of. */
    class Stray(val track: Track, val counts: List<Stats.Song>,
                /** Your own copy of the song, when you have it and these plays were counted apart from it (another album). */
                val mine: Track? = null)
    @Volatile private var strayMade: Pair<List<Any?>, List<Stray>>? = null

    /** Plays not in your music: every counted song that isn't a file or download of yours, nor in a playlist of
     *  yours, most played first. With them the rows Most played leaves out as doubles of a song of yours (the same
     *  name on another album): their plays are in no row of yours. Kept until the counts or your music change. */
    fun strays(period: String = "all"): List<Stray> {
        if (Stats.songs.isEmpty()) return emptyList()
        val counts = if (period == "all") Stats.songs else Stats.periods[period] ?: emptyList()
        val mark = listOf(counts, Music.musicVersion, Music.savedVersion)
        strayMade?.let { m -> if (m.first[0] === counts && m.first.drop(1) == mark.drop(1)) return m.second }
        val mine = Music.songIndex()
        val wholes = runCatching { SeparatedRules.wholes(SeparatedRules.parse(Prefs.text(SeparatedRules.PREF))) }.getOrDefault(emptyMap())
        val listed = listedStreams()   // (a playlist's streamed songs: saved, so not here)
        val at = LinkedHashMap<String, Pair<Track, MutableList<Stats.Song>>>()
        for (c in counts) {
            if (c.plays <= 0) continue
            val t = rowFor(c, mine, wholes)
            if (yours(t) || listed.has(c.title, c.artist, c.album)) continue
            at.getOrPut(t.id) { t to ArrayList() }.second += c
        }
        val out = at.values.map { (t, cs) -> Stray(t.copy(plays = cs.sumOf { it.plays }), cs,
            runCatching { YourCopies.localOf(t) }.getOrNull()?.takeIf { it !== t && it.id != t.id }) }.sortedByDescending { it.track.plays }
        strayMade = mark to out
        return out
    }

    /** The plays a merge of yours put on an album this device's copy of the song isn't on: the copy and the count.
     *  They are that copy's in Most played ([rowFor]); with this every other list's number for the song says the same
     *  (7.0.2 showed 7 plays in Most played and 0 on the song everywhere else). */
    fun mergedOnto(): List<Pair<Track, Stats.Song>> {
        val merged = mergedAlbums()
        if (merged.isEmpty()) return emptyList()
        val counts = Stats.songs.filter { it.plays > 0 && it.album.isNotBlank() && MergedAlbumRules.has(merged, it.title, it.artist, it.album) }
        if (counts.isEmpty()) return emptyList()
        val mine = Music.songIndex()
        val wholes = runCatching { SeparatedRules.wholes(SeparatedRules.parse(Prefs.text(SeparatedRules.PREF))) }.getOrDefault(emptyMap())
        return counts.mapNotNull { c ->
            val t = rowFor(c, mine, wholes)
            val yours = t.isFile || t.file != null || runCatching { Music.lib.has(t.id) }.getOrDefault(false)
            if (yours && t.album.isNotBlank() && !sameAlbum(t.album, c.album)) t to c else null
        }
    }

    /** The counts a row is made of: every counted song whose row (the song it is shown and played as) is t. For
     *  [StrayPlays.explain]. */
    fun countsOf(t: Track): List<Stats.Song> {
        val mine = Music.songIndex()
        val wholes = runCatching { SeparatedRules.wholes(SeparatedRules.parse(Prefs.text(SeparatedRules.PREF))) }.getOrDefault(emptyMap())
        return Stats.songs.filter { it.plays > 0 && rowFor(it, mine, wholes).id == t.id }
    }

    /** All plays: every counted song, yours ([shown]) and not ([strays]), most played first. Nothing left out. */
    fun everything(period: String = "all"): List<Track> = (shown(period) + strays(period).map { it.track }).sortedByDescending { it.plays }

    /** The three lists of counted songs, by the tab that shows them: "top" (Most played: your songs), "strays" (Plays
     *  not in your music: the songs you haven't got) and "allplays" (All plays: every one). */
    fun songsFor(view: String, period: String): List<Track> = when (view) {
        // (6.0.2: with the plays of a song you have that were counted on another album than your copy's; they were left
        // out, so a song's plays went from the list the moment you got the song, with nowhere to pick them)
        "strays" -> strays(period).let { s -> othersMade?.takeIf { it.first === s }?.second ?: s.map { it.track }.also { othersMade = s to it } }
        "allplays" -> (shown(period) to strays(period)).let { (a, b) -> allMade?.takeIf { it.first === a && it.second === b }?.third
            ?: everything(period).also { allMade = Triple(a, b, it) } }
        RadonPlays.VIEW -> RadonPlays.of(period).songs   // (9.2.4) only what this app counted itself
        else -> shown(period)
    }
    /** The albums, artists and listening time of the list that's open: every play's, or this app's own ([RadonPlays]). */
    fun albumsFor(view: String, period: String): List<TopAlbum> = if (view == RadonPlays.VIEW) RadonPlays.of(period).albums else albums(period)
    fun artistsFor(view: String, period: String): List<TopArtist> = if (view == RadonPlays.VIEW) RadonPlays.of(period).artists else artists(period)
    fun timeFor(view: String, period: String): Stats.Time? = if (view == RadonPlays.VIEW) RadonPlays.made?.time?.get(period) else Stats.time[period]
    /** Most played, Plays not in your music and All plays each keep their own tab (Songs, Albums…) and period: what
     *  is picked in one doesn't change the others. Called as one of them opens; Most played's is the one kept between
     *  runs of the app. */
    private val chosen = HashMap<String, Pair<String, String>>()
    @Volatile private var tab = "top"
    fun enter(view: String) {
        if (view == tab) return
        chosen[tab] = Music.topKind to Music.topPeriod
        tab = view
        val (k, p) = chosen[view] ?: ("songs" to "all")
        if (Music.topKind != k) Music.chooseTopKind(k)
        if (Music.topPeriod != p) Music.chooseTopPeriod(p)
    }

    /** The list last opened (its Collage… and Share card… are made from it). */
    @Volatile private var othersMade: Pair<List<Stray>, List<Track>>? = null
    @Volatile private var allMade: Triple<List<Track>, List<Stray>, List<Track>>? = null
    @Volatile var viewing = "top"
    fun viewed(period: String): List<Track> = songsFor(viewing, period)

    /** (the main thread) A list in the order its Sort says: by plays in its period (as it comes), or as any list of songs. */
    fun sorted(list: List<Track>, sort: String): List<Track> =
        if (sort == "plays") list else SortedLists.of("most-played", list, sort) { d -> sortedNow(list, sort, d) }
    /** (any thread, blocking) The same, worked out here and now. */
    fun sortedNow(list: List<Track>, sort: String, d: SortData = SortData.NONE): List<Track> = when (sort) {
        "plays" -> list
        "plays-least" -> list.asReversed().toList()
        else -> sortTracks(list, sort, if (d === SortData.NONE) PlaySorts.data(sort) else d)
    }
    /** Top albums or artists by the same Sort as the songs' (a song's title or album is the group's name). facts: made for
     *  each sort anew, away from the screen; plays are the period's. */
    fun <T> sortedGroups(key: String, list: List<T>, sort0: String, artists: Boolean = false, facts: () -> (T) -> GroupFacts): List<T> {
        val by = sortBy(sort0)?.up
        val desc = sort0.endsWith("-desc")
        val sort = if (by in setOf("title", "album", "folder") || (artists && by == "artist")) (if (desc) "name-desc" else "name") else sort0
        return if (sort == "plays") list else SortedLists.of(key, list, sort, away = sort !in setOf("name", "name-desc", "artist", "artist-desc", "plays-least", "random")) { d ->
            if (sort == "plays-least") list.asReversed().toList() else sortGroups(list, sort, d, facts()) }
    }

    /** The plays given to songs you separated (Cut/Separate…, "give the new song this song's plays"): counted for
     *  all time, as songs of their own. */
    private fun carried(): List<Stats.Song> = runCatching { SeparatedRules.parse(Prefs.text(SeparatedRules.PREF)) }.getOrDefault(emptyList())
        .filter { it.carried > 0 }.map { Stats.Song(it.part, it.artist, plays = it.carried) } +
        // …and the plays put right by hand (Edit plays…)
        runCatching { PlayEditRules.parse(Prefs.text(PlayEditRules.PREF)) }.getOrDefault(emptyList()).map { Stats.Song(it.title, it.artist, it.album, plays = it.delta) }

    private fun sameAlbum(a: String, b: String) = PlaysApart.versionOf(a, listOf(listOf(PlaysApart.albumKey(b)))) != null

    /** A song on an album you haven't got: itself, found on your services when it plays. */
    private fun standIn(c: Stats.Song): Track {
        val sha = java.security.MessageDigest.getInstance("SHA-1").digest("${norm(c.artist)}|${norm(c.title)}|${PlaysApart.albumKey(c.album)}".toByteArray())
        return Track("lfm-" + sha.joinToString("") { "%02x".format(it) }.take(16), "lastfm", c.title, c.artist, album = c.album,
            thumb = c.thumb.takeIf { it.isNotEmpty() && LASTFM_BLANK !in it } ?: SongCovers.known(c.title, c.artist))
    }

    /** Most played artists over a period: every play of theirs (every source with a time), by lead artist. All time: the Artists tab's. */
    fun artists(period: String = "all"): List<TopArtist> {
        if (period == "all") return Stats.artists.map { TopArtist(it.name, it.plays, it.thumb) }
        return artistsOf(Stats.periods[period].orEmpty(), runCatching { Music.artistResolver() }.getOrDefault { c: String -> c })
    }

    /** The counted songs added up by lead artist (resolve: a credit's lead artist, "" when it can't say). */
    fun artistsOf(counts: List<Stats.Song>, resolve: (String) -> String): List<TopArtist> {
        val out = LinkedHashMap<String, TopArtist>()
        val called = HashMap<String, HashMap<String, Int>>()
        for (s in counts) {
            val lead = resolve(s.artist).ifEmpty { splitArtists(s.artist).firstOrNull() ?: s.artist }
            val k = resolvedKey(lead)
            val x = out[k]
            out[k] = if (x == null) TopArtist(lead, s.plays, s.thumb) else x.copy(plays = x.plays + s.plays, thumb = x.thumb.ifEmpty { s.thumb })
            called.getOrPut(k) { HashMap() }.merge(lead, s.plays, Int::plus)
        }
        // "Quinn XCII & Jeremy Zucker" is Quinn XCII's: named as they are on their own.
        return out.map { (k, x) -> x.copy(name = called[k]?.maxByOrNull { it.value }?.key ?: x.name) }.sortedByDescending { it.plays }
    }

    /** Most played albums: Most played's songs (the same period) added up by album. */
    fun albums(period: String = "all"): List<TopAlbum> {
        val songs = songs(period)
        if (songs.isNotEmpty() && YourCopies.localCopies.isEmpty()) Music.songIndex()
        return albumsOf(songs, YourCopies.localCopies)
    }

    /** Songs (each with its plays) added up by album. An album and its deluxe, extended or anniversary edition are
     *  one, under the edition's name; an album split by featured artists ("half•alive & The Walters") is one; a
     *  single's plays count for the album it's on, when you have that album's copy of the song (copies: your copies
     *  of each song, [YourCopies.localCopies]). The desktop's top_albums. */
    fun albumsOf(songs: List<Track>, copies: Map<Pair<String, String>, List<Track>>): List<TopAlbum> {
        class G(val key: String) { val names = HashMap<String, Int>(); val credits = HashMap<String, Int>(); var plays = 0
            val tracks = LinkedHashMap<Pair<String, String>, Track>() }
        val groups = LinkedHashMap<String, G>()
        for (t in songs) {
            var album = t.album.trim(); var credit = t.artist
            if (album.isEmpty()) continue
            val sk = Stats.statsKey(t.title, t.artist)
            if (isSingle(album, t.title)) copies[sk].orEmpty().firstOrNull { it.album.isNotBlank() && !isSingle(it.album, it.title) }?.let {
                album = it.album.trim(); credit = it.artist
            }
            val (base, edition) = albumEdition(album)
            val key = norm(cleanTitle(albumWithoutPart(base))) + "|" + artistKey(credit)   // its parts (Pt. 1, Pt. 2) one too
            val g = groups.getOrPut(key) { G(key) }
            g.names.merge(album, 1 + if (edition.isNotEmpty()) 1000 else 0, Int::plus)
            g.credits.merge(splitArtists(credit).firstOrNull()?.ifEmpty { null } ?: credit, 1, Int::plus)
            g.plays += t.plays
            g.tracks[sk] = g.tracks[sk]?.let { it.copy(plays = it.plays + t.plays) } ?: t   // the same song on both editions: one
        }
        return groups.values.map { g ->
            TopAlbum(g.key, g.names.maxByOrNull { it.value }!!.key, soloName(g.credits), g.plays, g.tracks.values.toList())
        }.sortedByDescending { it.plays }
    }
}
