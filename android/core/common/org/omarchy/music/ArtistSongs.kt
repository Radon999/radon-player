package org.omarchy.music

/** What is an artist's among your music (their songs, the ones they're featured on, their albums), and Create
 *  artist playlist. [Music] keeps the names the screens call and hands on. */
object ArtistSongs {
    private fun toast(text: String) = Music.toast(text)
    private val NOT_LETTERS = Regex("[\\W_]+")
    private fun bare(a: String) = norm(a).replace(NOT_LETTERS, "")

    /** (main thread only) Artists whose playlist is being made. */
    private val making = HashSet<String>()

    /** Whether the song is the artist's: one of its credited artists (featured ones too, in the credit or the title's
     *  "feat."), or one merged into them (Merge into…: picks, a credit's key to the name its plays count for). */
    fun credits(t: Track, name: String, picks: Map<String, String> = Music.artistPicks, billed: List<String> = billedFor(t)): Boolean {
        val want = bare(name)
        if (want.isEmpty()) return false
        return (splitArtists(t.artist) + ownArtists(t.artist) + featured(t.title) + billed).any { n ->
            bare(n) == want || picks[pairKey(n)]?.let { it.isNotEmpty() && bare(it) == want } == true
        }
    }

    /** (9.0.5) Who the song's album is billed to in its file (the album artist): an artist of yours too, so a song whose
     *  album is Forrest Frank's has a Forrest Frank to go to, whatever its artist says. Not "Various Artists". */
    fun billedTo(t: Track): List<String> = runCatching { ownArtists(Covers.albumArtistOf(t)) }.getOrDefault(emptyList())
        .filter { norm(it) !in NOBODY }

    /** (9.1.1, the owner's) The album artists a song of theirs is counted among the songs of: not the ones whose album it is
     *  while the song itself is by someone else ([AlbumArtistRules]: Atoms for Peace, on an album of Thom Yorke's). An
     *  artist only albums are billed to (none of your songs names them) keeps those songs: they're all there is of them. */
    fun billedFor(t: Track): List<String> = billedTo(t).filter { !AlbumArtistRules.someoneElses(t.artist, it) || bare(it) !in named() }

    @Volatile private var namedOf: Pair<Any, Set<String>>? = null
    /** Every artist your songs' own credits name ([bare]), worked out once for the music as it is now. */
    private fun named(): Set<String> {
        val stamp = runCatching { Triple(Music.songsVersion, Music.lib.items.size, System.identityHashCode(Music.local.files)) }.getOrNull() ?: return emptySet()
        namedOf?.let { if (it.first == stamp) return it.second }
        val out = HashSet<String>()
        for (s in runCatching { Music.mySongs() }.getOrDefault(emptyList())) (splitArtists(s.artist) + ownArtists(s.artist)).mapTo(out) { bare(it) }
        return out.also { namedOf = stamp to it }
    }

    /** Whether your copy of a song belongs on an artist's page: it names them, or its plays are counted as theirs under
     *  another spelling, or it has no artist in its tags (its plays say whose it is). */
    fun onPage(mine: Track, name: String): Boolean =
        credits(mine, name) || noArtistNamed(mine.artist) || Stats.statsKey(mine.title, mine.artist) == Stats.statsKey(mine.title, name)

    val NOBODY = setOf("", "various artists", "various", "va", "unknown artist")

    /** Your artists by the songs you have, each once: [own], then the ones only an album is billed to, each under the one
     *  you merged it into (Merge into…), without the ones in have (keys: [norm]). */
    fun others(songs: List<Track>, have: Set<String>, picks: Map<String, String>, billed: (Track) -> List<String> = ::billedTo): List<String> {
        val merged = picks.filterValues { it.isNotEmpty() }
        val out = LinkedHashMap<String, String>(); val bares = have.mapTo(HashSet()) { bare(it) }
        fun put(own: String, alsoLike: Boolean) {
            val n = merged[pairKey(own)] ?: own; val k = norm(n)
            if (k in NOBODY || k in have || k in out || (alsoLike && bare(n) in bares)) return   // (an album artist written another way is no other artist)
            out[k] = n; bares += bare(n)
        }
        for (t in songs) for (a in ownArtists(t.artist)) put(a, false)
        for (t in songs) for (a in billed(t)) put(a, true)
        // (9.1.3: "Wiz Khalifa, Someone" is no artist of its own when Wiz Khalifa is listed: the song is on that page)
        val listed = have + out.keys
        return out.values.filterNot { ArtistsMatchRules.listedAlready(it, listed) }
    }

    /** (blocking) Your songs by each artist they are on ([norm] of the name): the ones named in the song's artist, each and
     *  as they are written together, whose album it is, and the one a name was merged into. streams: your streamed library too. */
    fun byArtist(streams: Boolean): Map<String, List<Track>> {
        val merged = Music.artistPicks.filterValues { it.isNotEmpty() }
        val out = HashMap<String, MutableList<Track>>()
        for (t in Music.mySongs() + (if (streams) StreamLibrary.songs() else emptyList()))
            (ownArtists(t.artist) + splitArtists(t.artist) + billedFor(t)).flatMap { listOfNotNull(it, merged[pairKey(it)]) }.mapTo(HashSet()) { norm(it) }
                .forEach { k -> if (k !in NOBODY) out.getOrPut(k) { ArrayList() }.add(t) }
        return out
    }

    /** Every song of the artist's you have: downloaded or in your folders, the ones they're featured on too. */
    fun ownSongs(name: String): List<Track> = Music.mySongs().filter { credits(it, name) }

    /** Your albums (as Albums groups them) that are the artist's: billed to them, or most of their songs theirs. */
    fun ownAlbums(name: String): List<Pair<Album, List<Track>>> = Music.albums().filter { (al, songs) -> isTheirs(al, songs, name) }

    /** Whether an album is the artist's: billed to them, or more than half of its songs theirs. (9.1.1) Not one billed to
     *  them whose songs are all by one other artist: that is the other one's. */
    fun isTheirs(al: Album, songs: List<Track>, name: String, picks: Map<String, String> = Music.artistPicks): Boolean =
        (bare(al.sub) == bare(name) && !allAnothers(songs, name, picks)) || songs.count { credits(it, name, picks) } * 2 > songs.size
    private fun allAnothers(songs: List<Track>, name: String, picks: Map<String, String>): Boolean =
        songs.isNotEmpty() && songs.none { credits(it, name, picks) } && songs.map { bare(creditPieces(it.artist).firstOrNull().orEmpty()) }.distinct().size == 1

    /** An artist playlist's order: by album (songs with none last), then each song's number on it (9999: none), then
     *  its name; each song once. */
    fun inOrder(songs: List<Pair<Track, Int>>): List<Track> =
        songs.sortedWith(compareBy<Pair<Track, Int>>({ it.first.album.isBlank() }, { norm(it.first.album) }, { it.second },
            { norm(it.first.title) })).map { it.first.slim() }.distinctBy { it.id }

    /** What making it says at the end. */
    fun madeText(name: String, songs: Int, updated: Boolean, unreachable: Boolean): String =
        "${if (updated) "Updated" else "Made"} the playlist $name ($songs song${if (songs != 1) "s" else ""})" +
            if (unreachable) ": only yours, the services couldn't be reached" else ""

    /** Create artist playlist: a playlist named after the artist with every song of theirs you have, by album, then
     *  track number (from the files' tags), then title. withStreams (asked each time it's made): their songs on the
     *  streaming service too, their top songs and every album's; a song you have is always your own copy, never the
     *  streamed one (those are left out by title). A
     *  playlist of that exact name already there is brought up to date instead of made again. */
    fun makePlaylist(name0: String, withStreams: Boolean) {
        val name = name0.trim()
        if (name.isEmpty() || !making.add(norm(name))) return
        if (withStreams) toast("Making the playlist $name: looking up their songs…")
        Music.bg({
            val out = ArrayList<Pair<Track, Int>>()   // each song and its number on its album (9999: none)
            for (t in ownSongs(name)) {
                val f = t.file ?: Music.lib.items[t.id]?.file
                val no = f?.let { runCatching { trackNo(FileTags.read(Music.ctx, it)?.get("tracknumber")) }.getOrNull() } ?: 9999
                out += t to no
            }
            var unreachable = false
            if (withStreams) {
                val have = out.mapTo(HashSet()) { norm(cleanTitle(it.first.title)) }
                fun take(t: Track, no: Int) { if (have.add(norm(cleanTitle(t.title)))) out += t to no }
                val info = try { Music.artistInfo(name, null) } catch (e: Exception) { null }
                if (info == null) unreachable = true
                else {
                    val src = Music.sources[info.source]
                    info.albums.forEachIndexed { i, al ->
                        if (i > 0 && i % 10 == 0) toast("Making the playlist $name: album $i of ${info.albums.size}…")
                        val songs = runCatching { src?.album(al.id).orEmpty() }.getOrDefault(emptyList())
                        songs.forEachIndexed { j, t -> take(if (t.album.isEmpty()) t.copy(album = al.title) else t, j + 1) }
                    }
                    info.top.forEach { take(it, 9999) }
                }
            }
            inOrder(out) to unreachable
        }) { res, err ->
            making.remove(norm(name))
            if (res == null) { toast("Couldn't make the playlist: ${err?.message?.take(100)}"); return@bg }
            val (songs, unreachable) = res
            if (songs.isEmpty()) {
                toast(if (unreachable) "You have no songs of $name's, and the services couldn't be reached" else "You have no songs of $name's yet")
                return@bg
            }
            val old = Music.lists.named(name)
            val pl = old ?: Music.lists.create(name)
            Music.lists.replaceTracks(pl.id, songs)
            Music.musicVersion++
            toast(madeText(name, songs.size, updated = old != null, unreachable = unreachable))
        }
    }
}
