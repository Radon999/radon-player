package org.omarchy.music

/** Your copy of a song: which of your own files (or downloads) a song named anywhere is: by Last.fm, an import, a
 *  service's list, the queue. Out of `Music.kt` as it was (Phase 13); `Music` keeps the names and hands on. It asks
 *  `Music` only for your music as it is now: the songs saved, your files, the songs played here. */
object YourCopies {
    private val plays get() = Music.plays
    private val lib get() = Music.lib
    private val musicVersion get() = Music.songsVersion   // (8.4.7: your songs, not the plays counted)
    private fun mySongs() = Music.mySongs()

    /** Song key to your copy of it: saved, in your folders, or played here. */
    fun songIndex(): Map<Pair<String, String>, Track> {
        val mine = HashMap<Pair<String, String>, Track>()
        val copies = HashMap<Pair<String, String>, MutableList<Track>>()
        val byTitle = HashMap<String, MutableList<Track>>()
        for (t in notHere(plays.items.values.map { it.track })) { mine[songKey(t)] = t; mine[Stats.statsKey(t.title, t.artist)] = t }
        for (t in mySongs()) {   // yours on the phone win over ones only played (streamed)
            val k = Stats.statsKey(t.title, t.artist)
            mine[songKey(t)] = t
            mine[k] = t
            copies.getOrPut(k) { ArrayList() } += t
            byTitle.getOrPut(k.first) { ArrayList() } += t
        }
        // Songs you separated: the whole song, as a service still names it, is the part that stayed (SeparatedRules)
        val pairs = runCatching { SeparatedRules.parse(Prefs.text(SeparatedRules.PREF)) }.getOrDefault(emptyList())
        if (pairs.isNotEmpty()) {
            val byId = mySongs().associateBy { it.id }
            for (p in pairs) {
                val stayed = byId[p.id]
                val yours = stayed ?: copies[Stats.statsKey(p.was, p.artist)]?.firstOrNull()
                    ?: SeparatedRules.stayedGuess(p)?.let { copies[Stats.statsKey(it, p.artist)]?.firstOrNull() } ?: copies[Stats.statsKey(p.part, p.artist)]?.firstOrNull() ?: continue
                for (name in SeparatedRules.names(p, stayed?.title)) {
                    val k = Stats.statsKey(name, p.artist)
                    if (k in copies) continue   // (a song of yours by that name: itself)
                    mine[k] = yours; mine[songKey(yours.copy(title = name))] = yours
                    copies[k] = arrayListOf(yours)
                    byTitle.getOrPut(k.first) { ArrayList() } += yours
                }
            }
        }
        localCopies = copies
        localByTitle = byTitle
        return mine
    }
    /** Your copies of each song (by its Stats key), as [songIndex] last read them. */
    @Volatile var localCopies: Map<Pair<String, String>, List<Track>> = emptyMap()
        private set

    /** Your own copy of a song (file or download) when you have one, else the song as it is: lists built from
     *  plays (Skips, Recently played, favorites) show and edit your file, with its cover and tags, not a streamed copy. */
    fun mineOf(t: Track, byLength: Boolean = true): Track {
        val v = musicVersion
        if (v != mineOfVer) {
            // Built once per change to your music (each song's key worked out once), then one lookup per song;
            // safe from any thread (the DJ builds its sets in the background).
            val all = runCatching { mySongs() }.getOrDefault(emptyList())
            val byKey = HashMap<Pair<String, String>, MutableList<Track>>()
            val byLoose = HashMap<Pair<String, String>, MutableList<Track>>()
            val byCredit = HashMap<Pair<String, String>, MutableList<Track>>()
            val byName = HashMap<String, MutableList<Track>>()
            val byTitle = HashMap<String, MutableList<Track>>()
            for (s in all) {
                val (k, loose) = mineKeys(s)
                byKey.getOrPut(k) { ArrayList() } += s
                byTitle.getOrPut(k.first) { ArrayList() } += s
                byLoose.getOrPut(loose to k.second) { ArrayList() } += s
                // …and under each other artist your file credits ("A & B": B too), for a song named by B alone
                // …a file named with its track number ("11 Ruby"): under its name without it too; and one with no artist
                // in its tags: under its name alone, for a song named by its artist anywhere else
                val bare = withoutTrackNumber(s.title)
                if (bare != s.title) byKey.getOrPut(Stats.statsKey(bare, s.artist)) { ArrayList() } += s
                // …and one named with its album in front ("Meteora - Numb"): under its name without it too
                val own = plainSongName(s.title, s.album, s.artist)
                if (own != s.title) byKey.getOrPut(Stats.statsKey(own, s.artist)) { ArrayList() } += s
                if (noArtistNamed(s.artist)) for (n in listOf(s.title, bare).distinct()) byName.getOrPut(norm(cleanTitle(n))) { ArrayList() } += s
                if (s.artist.any { it == '&' || it == ',' || it == ';' } || " x " in s.artist || "feat" in s.artist.lowercase() || " ft" in s.artist.lowercase() || " with " in s.artist.lowercase())
                    for (c in creditKeys(s.title, s.artist).drop(1)) byCredit.getOrPut(c) { ArrayList() } += s
            }
            mineOfKey = byKey
            mineOfLoose = byLoose
            mineOfCredit = byCredit
            mineOfId = all.associateBy { it.id }
            mineOfName = byName
            mineOfTitle = byTitle
            mineOfVer = v
        }
        val byKey = mineOfKey
        if (byKey.isEmpty()) return t   // no songs of your own (yet)
        // The very song (a download or a file of yours, by what it is, whatever a list kept of its names): as it is now
        mineOfId[t.id]?.let { same -> return asKept(same, t) }
        // The song of yours you said it is (This is a song of mine…; Duplicates in Most played)
        if (byLength) saidToBe(t.title, t.artist)?.let { (pt, pa) -> byKey[Stats.statsKey(pt, pa)]?.let { return bestCopy(it, t.album) } }
        val (k, loose) = mineKeys(t)
        // By its name and lead artist; else by its name and any other artist it is credited to (a history says
        // "hard life & BENEE", your file says "BENEE": the same song), either way round
        val copies = byKey[k] ?: plainSongName(t.title, t.album, t.artist).takeIf { it != t.title }?.let { byKey[Stats.statsKey(it, t.artist)] }
            ?: mineOfLoose[loose to k.second]?.filterNot { apartByDash(it.title, t.title) }?.takeIf { it.isNotEmpty() }
            ?: creditKeys(t.title, t.artist).drop(1).firstNotNullOfOrNull { byKey[it] }
            ?: mineOfCredit[k]
            ?: mineOfName[k.first]   // your file of that name that has no artist in its tags
            // …or named under someone who isn't on your file at all (an unreleased song a history has under an
            // uploader's name): your only song of that name and of that very length
            ?: (if (byLength) sameLength(t.title, t.artist, t.duration, mineOfTitle[k.first]) else null)?.let { listOf(it) }
            ?: return t
        // Already your file: as it is now. A list may have kept it pared down (Repeats keeps a song without its cover,
        // length or format) or from before its tags changed: the file's own record is what is shown, with the marks
        // the list gave it. (Handing back the kept one left a WAV, whose cover isn't inside the file, with no cover.)
        if (!t.file.isNullOrEmpty()) copies.firstOrNull { it.file == t.file }?.let { same -> return asKept(same, t) }
        // (9.0.4, the owner's) your copy always, unless it's surely another song of that name: another album and another length
        val fit = copies.filter { StreamLibraryRules.fits(it, t) }
        return if (fit.isEmpty()) t else bestCopy(fit, t.album)
    }

    /** The copy of a song to play and show: the song itself when it's yours (a file or a download), else your own copy
     *  of it when you have one ([mineOf]: the same name and artist; never another version, so a live or remixed one
     *  stays the service's), else the song as it is. Its marks in the queue (queued, the DJ's set, plays) go with it.
     *  One lookup per song once [mineOf] has read your music. */
    fun localOf(t: Track): Track {
        if (t.isFile || lib.has(t.id)) return t
        // (not by its length alone: what plays must be the song asked for, and a service's song has its own artist right)
        val m = runCatching { mineOf(t, byLength = false) }.getOrNull() ?: return t
        if (m === t || m.id == t.id || !(m.isFile || lib.has(m.id))) return t
        if (versionWords(m.title) != versionWords(t.title)) return t   // "Song (Live)" isn't your "Song"
        return m.copy(queued = t.queued, dj = t.dj, plays = t.plays)
    }

    /** (8.4.27, the owner's: Close to Gold had no Mood is right / wrong) Your own copy of a song with its file filled
     *  in: [localOf], and a song the app downloaded (Tidal, YouTube Music: in Downloads, listed under its service with no
     *  file of its own) gets its download's file, as its moods are kept by it. Null when it isn't yours. */
    fun ownFile(t: Track): Track? {
        val l = runCatching { localOf(t) }.getOrDefault(t)
        if (l.isFile || !l.file.isNullOrEmpty()) return l
        val f = runCatching { lib.file(l.id) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        return l.copy(file = f)
    }

    /** (8.4.27, the owner's) A song that can have moods (and Mood is right / wrong): your own copy ([ownFile]), else a
     *  streamed song in your library (favorites, playlists, Add to My Library) as it is. Null for any other. */
    fun moodSong(t: Track): Track? = ownFile(t) ?: t.takeIf { runCatching { StreamLibrary.inLibrary(it) }.getOrDefault(false) }

    /** [localOf] for each song of a list (the queue, a DJ set, a radio). */
    fun localsOf(tracks: List<Track>): List<Track> = if (tracks.isEmpty()) tracks else tracks.map { localOf(it) }

    private fun versionWords(title: String): Set<String> = SONG_VERSION.findAll(title).map { it.value.lowercase() }.toSet()

    /** A song's Stats key and loose title, worked out once per name and artist (they take a few regexes each, and
     *  [mineOf] reads thousands of songs again whenever your music changes). */
    private fun mineKeys(t: Track): Pair<Pair<String, String>, String> {
        val id = t.title + "\u0000" + t.artist
        mineKeyMemo[id]?.let { return it }
        if (mineKeyMemo.size > 50_000) mineKeyMemo.clear()
        val made = Stats.statsKey(t.title, t.artist) to looseTitle(t.title)
        mineKeyMemo[id] = made
        return made
    }
    private val mineKeyMemo = java.util.concurrent.ConcurrentHashMap<String, Pair<Pair<String, String>, String>>()
    @Volatile private var mineOfVer = -1
    @Volatile private var mineOfKey: Map<Pair<String, String>, List<Track>> = emptyMap()
    @Volatile private var mineOfLoose: Map<Pair<String, String>, List<Track>> = emptyMap()
    @Volatile private var mineOfCredit: Map<Pair<String, String>, List<Track>> = emptyMap()
    @Volatile private var mineOfId: Map<String, Track> = emptyMap()
    @Volatile private var mineOfName: Map<String, List<Track>> = emptyMap()
    @Volatile private var mineOfTitle: Map<String, List<Track>> = emptyMap()

    /** Your file of a song a history names under someone who isn't on it at all (found by its length alone, see
     *  [mineOf]); null when the song is yours under its own name, or isn't yours. Its plays are your file's artist's. */
    fun namedOtherwise(title: String, artist: String): Track? {
        val t = Track("", title = title, artist = artist)
        if (mineOf(t, byLength = false) !== t) return null
        return sameLength(title, artist, 0.0, mineOfTitle[mineKeys(t).first.first])
    }

    /** Which song a name's plays count as: what you said (Music.songPicks: This is a song of mine…, Duplicates in Most
     *  played, a song renamed in Edit tags), and under those the songs you separated: every name the whole song is
     *  played under is the part that stayed, as it is called now ([SeparatedRules.picks]), so it keeps its plays.
     *  Made once per change to your music, your notes or the songs separated. */
    fun picks(): Map<String, String> {
        val said = Music.songPicks
        val pairs = runCatching { Prefs.text(SeparatedRules.PREF) }.getOrDefault("")
        if (pairs.isBlank()) return said
        val mark = Triple(System.identityHashCode(said), pairs, musicVersion)
        picksMade?.takeIf { it.first == mark }?.let { return it.second }
        val songs = runCatching { mySongs() }.getOrDefault(emptyList())
        val byId = songs.associateBy { it.id }
        val own = songs.mapTo(HashSet()) { Stats.statsKey(it.title, it.artist) }
        val more = SeparatedRules.picks(SeparatedRules.parse(pairs), { p -> byId[p.id]?.takeIf { !noArtistNamed(it.artist) }?.let { it.title to it.artist } }, { it in own })
        return (more + said.filterValues { it.isNotEmpty() } + said.filter { it.value.isEmpty() && it.key !in more }).also { picksMade = mark to it }
    }
    @Volatile private var picksMade: Pair<Triple<Int, String, Int>, Map<String, String>>? = null

    /** The song you said this one is (Music.songPicks: its name and artist), or null. */
    private fun saidToBe(title: String, artist: String): Pair<String, String>? =
        runCatching { picks() }.getOrNull()?.get(songPickKey(title, artist))?.takeIf { it.isNotEmpty() }
            ?.split("\u0000")?.let { p -> p[0] to p.getOrElse(1) { artist } }

    /** This is a song of mine…: a song that isn't yours is your file mine from now on: shown as it, played from it,
     *  its plays counted as its artist's. False (and nothing kept) when your file names no artist: its plays would
     *  have no one to count for. */
    fun link(t: Track, mine: Track): Boolean {
        if (noArtistNamed(mine.artist)) return false
        // A row of Plays not in your music: merged as its Duplicates merges (every name its plays have, 6.0.4)
        if (StrayPlays.mergeOne(t, mine)) return true
        // The album too (6.0.2): a song's plays are its album's (PlaysApart), so plays counted on a single stayed apart
        // from your copy on the album, and for a song of the very same name nothing was carried at all
        val (song, onto) = StrayPlayRules.merge(t.title, t.artist, t.album, mine.title, mine.artist, mine.album)
        if (onto.isNotEmpty()) Music.albumPicks = Music.albumPicks + onto
        if (song != null) Music.addSongPicks(mapOf(song))
        else if (onto.isNotEmpty()) { Music.saveState(); Stats.refresh(force = true, kept = true) }
        else Music.addSongPicks(mapOf(songPickKey(t.title, t.artist) to "${mine.title}\u0000${mine.artist}"))
        Music.musicVersion++
        return true
    }

    /** The songs counted as this one of yours (by [link] or Duplicates in Most played): their keys in Music.songPicks. */
    fun linkedTo(mine: Track): List<String> {
        val v = "${mine.title}\u0000${mine.artist}"
        return runCatching { Music.songPicks }.getOrDefault(emptyMap()).filter { it.value == v && it.key != songPickKey(mine.title, mine.artist) }.keys.toList()
    }

    /** Undo [link] for every song counted as this one. */
    fun unlink(mine: Track) {
        val keys = linkedTo(mine)
        if (keys.isEmpty()) return
        Music.addSongPicks(keys.associateWith { "" })
        Music.musicVersion++
    }

    /** Your songs that run as long as this one (within [SameLengthRules.WITHIN]): the likely ones to offer first. */
    fun sameLengthAs(t: Track): List<Track> {
        val secs = if (t.duration > 0) t.duration else HistoryLengths.of(t.title, t.artist)
        if (secs < SameLengthRules.SHORTEST) return emptyList()
        return runCatching { mySongs() }.getOrDefault(emptyList()).filter { kotlin.math.abs(it.duration - secs) <= SameLengthRules.WITHIN }
    }

    /** For adding plays up (Most played, Artists, Wrapped): a history's song to your file's name and artist when it
     *  has it under someone else ([namedOtherwise]), null for every other song. Each song worked out once. (blocking) */
    fun renamer(): (String, String) -> Pair<String, String>? {
        HistoryLengths.ensure()
        // ("" to "": none. A map takes a null for a song not looked up yet, so every play of every song looked it up again)
        val none = "" to ""
        val seen = HashMap<Pair<String, String>, Pair<String, String>>()
        return { t, a -> synchronized(seen) { seen.getOrPut(Stats.statsKey(t, a)) {
            saidToBe(t, a) ?: runCatching { namedOtherwise(t, a) }.getOrNull()?.takeIf { !noArtistNamed(it.artist) }?.let { it.title to it.artist } ?: none } }.takeIf { it !== none } }
    }

    /** Of your songs of one name, the one that is this recording by its length ([SameLengthRules]); the length is the
     *  song's own when it has one, else what your histories say its plays ran to ([HistoryLengths]). */
    private fun sameLength(title: String, artist: String, secs: Double, named: List<Track>?): Track? {
        if (named.isNullOrEmpty()) return null
        val want = if (secs > 0) secs else HistoryLengths.of(title, artist)
        return named.getOrNull(SameLengthRules.pick(want, named.map { it.duration }))
    }

    /** Your song as it is now, with the marks a list gave the one it kept (t itself when nothing differs). */
    private fun asKept(now: Track, t: Track): Track =
        if (now === t) t else now.copy(queued = t.queued, dj = t.dj, plays = if (t.plays != 0) t.plays else now.plays).let { if (it == t) t else it }
    @Volatile private var localByTitle: Map<String, List<Track>> = emptyMap()

    private val NOT_LETTERS = Regex("[\\W_]+")
    private fun bare(a: String) = norm(a).replace(NOT_LETTERS, "")

    /** Of your copies of a song, the one on the album asked for, then the best file (FLAC first). */
    private fun bestCopy(copies: List<Track>, album: String): Track {
        if (copies.size == 1) return copies[0]
        val rank = mapOf("flac" to 0, "wav" to 1, "alac" to 1, "m4a" to 2, "aac" to 2, "ogg" to 3, "opus" to 3, "mp3" to 4)
        // The copy on the album asked for: its editions as one, and "It's Time (EP Sessions)" fitting "It's Time Sessions"
        // (it was the very same name only: else the best file of any album, so the other song of one name, Evolve's
        // "Yesterday", took the place of the sessions' one in your lists, with its plays)
        val want = PlaysApart.albumKey(album)
        val c = copies[0]
        val versions = PlaysApart.split[Stats.statsKey(c.title, c.artist)]
        // the album named as one of the versions counted (PlaysApart), else no album: the main one (played most)
        val aim = (if (versions != null) PlaysApart.versionOf(album, versions) else null) ?: if (want.isEmpty()) versions?.get(0)?.get(0) else null
        fun fit(t: Track): Int {
            val a = PlaysApart.albumKey(t.album)
            return when {
                a.isEmpty() -> 3
                aim != null && versions?.firstOrNull { it[0] == aim }?.contains(a) == true -> 0
                want.isNotEmpty() && a == want -> 0
                want.length >= 4 && a.length >= 4 && (a.contains(want) || want.contains(a)) -> 1
                else -> 2
            }
        }
        return copies.minWith(compareBy<Track>({ fit(it) }, { rank[lib.items[it.id]?.format ?: it.file?.substringAfterLast('.')?.lowercase()] ?: 5 }))
    }

    /** A song Last.fm (or Spotify, or Apple Music) named: your file of it when you have one (the same song name
     *  and artist; the one on the same album first), else one played here, else one to be found on Tidal or
     *  YouTube Music when it plays. Call [songIndex] first: it reads your files. sameArtistOnly (an artist's page): never
     *  a file of the same song name on the same album by someone else (its cover and name would show on their page). */
    fun fmSong(name: String, artist: String, image: String, mine: Map<Pair<String, String>, Track>, album: String = "",
               sameArtistOnly: Boolean = false): Track {
        val k = Stats.statsKey(name, artist)
        var copies = localCopies[k].orEmpty()
        if (copies.isEmpty()) {   // the artist written differently: one of the song's artists is one of your file's
            val theirs = splitArtists(artist).map { bare(it) }.filter { it.isNotEmpty() }.toSet()
            copies = localByTitle[k.first].orEmpty().filter { t -> splitArtists(t.artist).any { bare(it) in theirs } }
        }
        if (copies.isEmpty() && album.isNotBlank()) {   // the artist tagged another way still: the same song name on the same album
            val want = norm(cleanTitle(album))
            copies = localByTitle[k.first].orEmpty().filter { norm(cleanTitle(it.album)) == want && (!sameArtistOnly || sameArtist(it.artist, artist)) }
        }
        if (copies.isEmpty()) plainSongName(name, album, artist).takeIf { it != name }?.let { copies = localCopies[Stats.statsKey(it, artist)].orEmpty() }
        // …or under someone who isn't on your file at all: your only song of that name and of that very length
        if (copies.isEmpty()) sameLength(name, artist, 0.0, localByTitle[k.first])?.let { copies = listOf(it) }
        if (copies.isNotEmpty()) return bestCopy(copies, album)
        return mine[songKey(Track("", title = name, artist = artist))] ?: mine[k] ?: heard(name, artist, image, album)
    }

    /** A song you only played: by its name, nothing of it on this device. */
    private fun heard(name: String, artist: String, image: String, album: String): Track {
        val sha = java.security.MessageDigest.getInstance("SHA-1").digest("${norm(artist)}|${norm(name)}".toByteArray())
        return Track("lfm-" + sha.joinToString("") { "%02x".format(it) }.take(16), "lastfm", name, artist,
            album = album, thumb = image.takeIf { it.isNotEmpty() && LASTFM_BLANK !in it } ?: SongCovers.known(name, artist))   // one looked up before
    }

    /** (9.1.3, the owner's: a song not on this device, under Only my music on its artist's page) Songs as your plays or a
     *  playlist kept them: one that says it's a file, of a file that isn't in your music any more, is a song you only
     *  played ([heard]). As they are while no folder has been read yet. */
    fun notHere(tracks: List<Track>): List<Track> {
        if (tracks.none { it.isFile || !it.file.isNullOrEmpty() } || runCatching { Music.local.files.isEmpty() }.getOrDefault(true)) return tracks
        val songs = runCatching { mySongs() }.getOrDefault(emptyList())
        val ids = songs.mapTo(HashSet()) { it.id }
        val files = songs.mapNotNullTo(HashSet()) { s -> s.file?.takeIf { it.isNotEmpty() }?.let { FileKeys.key(it) } }
        return tracks.map { t ->
            if (!(t.isFile || !t.file.isNullOrEmpty()) || t.id in ids || lib.has(t.id) || t.file?.let { it.isNotEmpty() && FileKeys.key(it) in files } == true) t
            else heard(t.title, t.artist, t.thumb, t.album).copy(duration = t.duration, plays = t.plays)
        }
    }

    /** Songs a service listed (an artist's top songs): your own copy of each where you have one (its file plays,
     *  its cover shows), matched as Most played matches; the service's song only where you have none. */
    fun yourCopies(tracks: List<Track>): List<Track> {
        if (tracks.isEmpty()) return tracks
        val mine = songIndex()
        fun yours(t: Track) = t.isFile || t.file != null || lib.has(t.id)
        return tracks.map { t ->
            if (yours(t)) t
            else fmSong(t.title, t.artist, t.thumb, mine, t.album, sameArtistOnly = true).takeIf { yours(it) && StreamLibraryRules.fits(it, t) }?.copy(plays = t.plays) ?: t
        }
    }
}
