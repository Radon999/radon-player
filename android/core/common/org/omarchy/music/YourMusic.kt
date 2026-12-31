package org.omarchy.music

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** Your music as the tabs show it: every song you have, by album, by genre, by folder, by artist, and which tab
 *  (Albums, EPs, Singles) a release is in. The rules of the tabs are in [ReleaseTabRules]. [Music] keeps the names
 *  the screens call and hands on. */
object YourMusic {
    private val lib get() = Music.lib
    private val local get() = Music.local

    /** Every song you have: downloaded here (once each) and in your folders. */
    fun songs(): List<Track> {
        // (9.0, the owner's: the DJ used a lot of battery) the DJ asks for this many times while it makes each set, and
        // each asking sorted every song again. Kept until your music changes (a song, a tag; 9.2.2: not a play counted).
        val stamp = runCatching { listOf(Music.songsVersion, lib.items.size, local.files.size, System.identityHashCode(local.files)) }.getOrNull()
        kept?.let { (at, l) -> if (stamp != null && at == stamp) return l }
        return songsNow().also { if (stamp != null) kept = stamp to it }
    }
    @Volatile private var kept: Pair<List<Int>, List<Track>>? = null

    private fun songsNow(): List<Track> {
        // (8.4.23) one file however its path is written ([FileKeys]): a download and the folder scan named the same
        // file two ways and it was two songs (Songs here twice)
        val seen = HashSet<String>()
        val saved = lib.items.values.sortedByDescending { it.added }.filter { it.file.isBlank() || seen.add(FileKeys.key(it.file)) }.map { it.track() }   // (no file yet: each its own song)
        return saved + local.files.filter { f -> f.file?.let { FileKeys.key(it) !in seen } != false }
    }

    /** Your songs by album, the albums in name order (each with its songs in their order). */
    fun albums(): List<Pair<Album, List<Track>>> {
        val mine = songs()
        val stamp = listOf<Any?>(System.identityHashCode(mine), mine.size, Music.songsVersion, Music.savedVersion)
        keptAlbums?.let { (at, l) -> if (at == stamp) return l }   // (each pinned album, each tap on an album gathered them all again)
        return albumsNow(mine).also { keptAlbums = stamp to it }
    }
    @Volatile private var keptAlbums: Pair<List<Any?>, List<Pair<Album, List<Track>>>>? = null

    private fun albumsNow(mine: List<Track>): List<Pair<Album, List<Track>>> = mine.groupBy { Covers.albumKey(it) }.values.map { songs ->
        val t = songs.first()
        // (billed to its album artist where the files name one; else to whoever most of its songs are by)
        val artist = songs.groupingBy { Covers.albumOwner(it) }.eachCount().maxByOrNull { it.value }?.key ?: t.artist
        Album("album:" + Covers.albumKey(t), t.album.ifEmpty { "Unknown album" }, artist, count = songs.size.toString()) to songs
    }.sortedBy { norm(it.first.title) }

    /** Which tab a release of yours is in: "album", "ep" or "single", by its album tag as taggers write it ("… - EP",
     *  "… - Single", "… (Single)"); any other is an album, however few of its songs you have (Albums › Low song count
     *  albums); a "single" with several songs here is an EP (9.2.8). Songs in an Artists folder (Artists/<Artist>/<Title - EP>…) go by their folder; songs with no album at
     *  all (single) are singles. */
    fun releaseKind(title: String, songs: List<Track>, single: Boolean = false): String {
        ReleaseTabRules.byHand(songs.mapNotNull { Music.tabPicks[tabKey(it)] }, songs.size)?.let { return it }   // put there by hand (Tagger › Tab)
        // Where most of its songs are, then what its album tag says: a folder named as an EP or a single decides, a
        // plainly named one leaves it to the tag (releaseKindOf)
        val folder = ReleaseTabRules.most(songs.mapNotNull { folderKind(folderOf(it)) })
        return releaseKindOf(folder, ReleaseTabRules.ofTitle(title, single)).let { k ->
            if (k == "single") ReleaseTabRules.bySongs(k, songs.maxOfOrNull(::songsOnItsRelease) ?: 1) else k }
    }

    /** How many songs of yours are on this one's release, as its album tag names it (1 for a song with no album). */
    private fun songsOnItsRelease(t: Track): Int = if (t.album.isBlank()) 1 else {
        val mine = songs()
        val stamp = listOf<Any?>(System.identityHashCode(mine), mine.size, Music.songsVersion, Music.savedVersion)
        val counts = keptCounts?.takeIf { it.first == stamp }?.second
            ?: mine.filter { it.album.isNotBlank() }.groupBy(::releaseOf).mapValues { (_, l) -> ReleaseTabRules.songs(l.map { it.title }) }.also { keptCounts = stamp to it }
        counts[releaseOf(t)] ?: 1
    }
    private fun releaseOf(t: Track): Pair<String, String> = norm(Covers.albumOwner(t)) to norm(t.album)
    @Volatile private var keptCounts: Pair<List<Any?>, Map<Pair<String, String>, Int>>? = null

    /** A song's key for Tagger › Tab: its file, written one way. */
    fun tabKey(t: Track): String = ReleaseTabRules.key(t.file ?: lib.items[t.id]?.file ?: t.id)

    /** Which tab one song of yours sits in ("album", "ep", "single"), as its release is sorted; null if it isn't yours. */
    fun tabOf(t: Track): String? {
        if (!t.isFile && !lib.has(t.id)) return null
        Music.tabPicks[tabKey(t)]?.let { return it }
        val folder = folderKind(folderOf(t))
        return releaseKindOf(folder, ReleaseTabRules.ofSong(t.album, folder)).let { k -> if (k == "single") ReleaseTabRules.bySongs(k, songsOnItsRelease(t)) else k }
    }

    /** Tagger › Tab: put the songs in Albums, EPs or Singles whatever their tags say (null: back to the usual way). */
    fun setTab(tracks: List<Track>, kind: String?) {
        for (t in tracks) if (kind == null) Music.tabPicks.remove(tabKey(t)) else Music.tabPicks[tabKey(t)] = kind
        Music.saveState(); Music.musicVersion++
        Music.toast(ReleaseTabRules.movedText(kind))
    }

    /** A song's genre as the app shows it (the Genres page, top genres, the DJ, smart playlists): its tag, less
     *  "Singer", "Songwriter" and "Singer-Songwriter", which say nothing about how it sounds ([notAGenre]). A tag of only
     *  those is Unknown genre. The file's tag itself stays as it is ([genreTagOf]). */
    fun genreOf(t: Track): String {
        val tag = genreTagOf(t)
        val parts = genreParts(tag)
        if (parts.none { notAGenre(it) }) return tag
        return parts.filterNot { notAGenre(it) }.joinToString("; ").ifEmpty { ReleaseTabRules.UNKNOWN_GENRE }
    }

    /** A song's genre tag just as it is in the file (or the download): for the tools that write tags back. */
    fun genreTagOf(t: Track): String {
        val e = lib.items[t.id]
        val id = LocalFiles.idOf(t.file ?: e?.file)
        return id?.let { genreFix[it] }?.takeIf { it.isNotBlank() }   // written here since the last library read
            ?: e?.genre?.takeIf { it.isNotBlank() }                    // a download: its own genre
            ?: id?.let { local.genres[it] }?.takeIf { it.isNotBlank() } ?: ReleaseTabRules.UNKNOWN_GENRE
    }

    /** Genres written into files here, by file: the phone's media library can take a while to notice. */
    private val GENRE_FIX_SER = MapSerializer(String.serializer(), String.serializer())
    private val genreFix: MutableMap<String, String> by lazy {
        java.util.concurrent.ConcurrentHashMap(runCatching { JSON.decodeFromString(GENRE_FIX_SER, Prefs.text("genre_fix").ifEmpty { "{}" }) }.getOrDefault(emptyMap()))
    }
    internal fun noteGenre(file: String, g: String) {
        val id = LocalFiles.idOf(file) ?: return
        genreFix[id] = g
        Prefs.setText("genre_fix", JSON.encodeToString(GENRE_FIX_SER, genreFix.toMap()))
    }

    /** Your songs by genre, the most songs first. */
    fun genres(): List<Pair<String, List<Track>>> = ReleaseTabRules.genreOrder(songs().groupBy { genreOf(it) }.toList())

    /** A song's folder on the phone ("Music/Album/"). */
    fun folderOf(t: Track): String {
        val f = t.file ?: lib.items[t.id]?.file
        return local.paths[f] ?: LocalFiles.idOf(f)?.let { local.allPaths[it] } ?: LocalFiles.DOWNLOADS
    }

    /** Your songs by folder, in folder order. */
    fun folderSongs(): List<Pair<String, List<Track>>> = songs().groupBy { folderOf(it) }.toList().sortedBy { it.first.lowercase() }

    /** Your songs by the artist called name: saved, in your folders or playlists, or played. */
    fun songsBy(name: String): List<Track> {
        val seen = StreamLibraryRules.Songs()
        return (songs() + YourCopies.notHere(Music.lists.items.flatMap { it.tracks } + Music.plays.recent(2000))).filter { t ->
            (creditNames(t.artist, name) || ArtistSongs.billedFor(t).any { norm(it) == norm(name) }) && seen.add(t)   // (9.0.5: or the album's artist)
        }
    }

    /** The artist's songs you played or have, each with how often you played it (every play added
     *  up: see [Stats]): the counted ones, then the rest of yours. */
    fun artistSongs(name: String): List<Track> {
        val mine = Music.songIndex()
        val seen = StreamLibraryRules.Songs()   // (9.0.4: two songs of one name are both here, each with its plays)
        val apart = SongsApart.now
        val out = ArrayList<Track>()
        // (9.1.1, the owner's) your copy as its tags are now: one set to another artist since isn't on this page any more,
        // though plays, a playlist or the last songs played still have it under this one
        val now = songs().associateBy { it.id }
        fun theirs(t: Track) = now[t.id]?.let { ArtistSongs.onPage(it, name) } ?: true
        // (9.1.3, the owner's) one file is one song, as its tags are now: plays kept under the name it had before were a second
        // card of it, with its old artist (both were ticked when one was). Those plays are added to its own.
        val at = HashMap<String, Int>(); val old = HashMap<String, Int>()
        val credited = HashMap<Pair<String, String>, MutableList<Track>>()
        fun put(t0: Track, plays: Int) {
            val t = now[t0.id] ?: t0
            val i = at[t.id]
            if (t !== t0 && Stats.statsKey(t.title, t.artist) != Stats.statsKey(t0.title, t0.artist)) {
                if (i != null) { out[i] = out[i].copy(plays = out[i].plays + plays); return }
                old[t.id] = plays
            } else if (i != null) {
                old.remove(t.id)?.let { out[i] = out[i].copy(plays = out[i].plays + plays) }   // (its own count, once)
                return
            }
            // (a stream credited to "A & B" that is here as A's: its plays are counted as one song's, [Stats.statsKey], so it is one)
            val key = Stats.statsKey(t.title, t.artist)
            if (t.id !in now && credited[key].orEmpty().any { StreamLibraryRules.fits(it, t) }) return
            if (!seen.add(t)) return
            credited.getOrPut(key) { ArrayList(1) } += t
            at[t.id] = out.size; out += t.copy(plays = plays)
        }
        for (s in Stats.artistSongs(name)) {
            val t = apart.song(s.title, s.artist, s.album) ?: Music.fmSong(s.title, s.artist, s.thumb, mine, s.album, sameArtistOnly = true)
            if (theirs(t)) put(t, s.plays)
        }
        val byName = Music.plays.items.values.groupBy { songKey(it.track) }
        fun here(t: Track): Int? = byName[songKey(t)]?.filter { StreamLibraryRules.fits(it.track, t) }?.maxOfOrNull { it.plays }
        for (t0 in songsBy(name)) {
            // A playlist's or a played stream's copy of a song you have: yours instead (its file plays, its cover shows).
            val t = if (t0.isFile || t0.file != null || lib.has(t0.id)) t0
                else Music.fmSong(t0.title, t0.artist, t0.thumb, mine, t0.album, sameArtistOnly = true).takeIf { (it.isFile || it.file != null || lib.has(it.id)) && StreamLibraryRules.fits(it, t0) } ?: t0
            if (theirs(t) && (now[t.id] ?: t).id !in at) put(now[t.id] ?: t, here(t0) ?: here(t) ?: 0)
        }
        return out
    }
}
