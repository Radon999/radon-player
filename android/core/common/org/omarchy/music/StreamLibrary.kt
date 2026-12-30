package org.omarchy.music

import org.omarchy.music.StreamLibraryRules as R

/** (8.4.27, the owner's) Your library, for streaming ([StreamLibraryRules]): the streamed songs that are yours all the
 *  same (favorites, playlists you made, Add to My Library). They get moods and the DJ's Only my library plays them. */
object StreamLibrary {
    private class Memo(val stamp: Triple<Int, Int, String>, val songs: List<Track>, val index: R.Songs)
    @Volatile private var memo: Memo? = null

    /** The songs put in with Add to My Library, the last added first. */
    fun added(): List<Track> = R.parse(Prefs.text(R.PREF)).map { it.track }

    /** Add to My Library: these streamed songs (none that are yours as files or downloads). */
    fun add(tracks: List<Track>) {
        val s = notYours(tracks)
        if (s.isEmpty()) return
        Prefs.setText(R.PREF, R.add(Prefs.text(R.PREF), s, System.currentTimeMillis()))
        changed()
        Music.toast(if (s.size == 1) "“${s[0].title}” is in your library: in My music, with moods, and the DJ can play it" else "${s.size} songs are in your library: in My music, with moods, and the DJ can play them")
    }

    /** (9.0.3) Songs of yours that stream from now on (their files deleted here): in your library as they were. */
    fun keep(tracks: List<Track>) {
        val s = notYours(tracks)
        if (s.isEmpty()) return
        Prefs.setText(R.PREF, R.add(Prefs.text(R.PREF), s, System.currentTimeMillis()))
        changed()
    }

    /** What Remove from My Library warns of: the playlists the songs are in, and your favorites. */
    fun removeAsk(tracks: List<Track>): String {
        val out = R.Songs(tracks)
        return StreamInsteadRules.removeAsk(tracks.map { it.title }, Music.lists.items.filter { p -> p.tracks.any { it in out } }.map { it.name },
            Music.favorites.tracks().any { it in out })
    }

    /** Remove from My Library (asked first: [removeAsk]): out of My music, your favorites and every playlist. */
    fun remove(tracks: List<Track>) {
        takeOut(tracks)
        Music.toast(if (tracks.size == 1) "“${tracks[0].title}” is out of your library" else "${tracks.size} songs are out of your library")
    }

    /** (9.0.3, the owner's) These songs out of your playlists, your favorites and Add to My Library, whichever service's
     *  copy of them is in there. A song you still have here as a file or download: only the very entries given go. */
    fun takeOut(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val ids = tracks.mapTo(HashSet()) { it.id }
        val owned = ownedNow()
        val whole = tracks.filter { it !in owned }
        val gone = R.Songs(whole)   // (9.0.4: never another song of the same name)
        for (p in Music.lists.items.toList()) {
            val out = p.tracks.filter { it.id in ids || it in gone }.mapTo(HashSet()) { it.id }
            if (out.isNotEmpty()) Music.lists.remove(p.id, out)
        }
        if (whole.isNotEmpty()) {
            Music.favorites.set(Music.favorites.tracks().filter { it in gone }, false)
            Prefs.setText(R.PREF, R.remove(Prefs.text(R.PREF), whole))
        }
        changed()
    }

    private fun changed() { memo = null; Music.musicVersion++ }

    /** Yours as a file or a download (then it isn't a streamed library song: its file has its moods). */
    fun yours(t: Track): Boolean = yours(t, null)

    private fun own(t: Track) = t.isFile || !t.file.isNullOrEmpty() || runCatching { Music.lib.has(t.id) }.getOrDefault(false)

    /** owned: your songs by name, worked out once for a list (else looked up for this one). */
    private fun yours(t: Track, owned: Owned?): Boolean = own(t) || t in (owned ?: ownedNow())

    /** The songs of a list that aren't yours as files or downloads (worked out once for the list). */
    fun notYours(tracks: List<Track>): List<Track> {
        val rest = tracks.filter { !own(it) }   // (nearly always all of them are your files: nothing more to look up)
        if (rest.isEmpty()) return rest
        val owned = ownedNow(); return rest.filter { it !in owned }
    }

    /** Your songs (files and downloads) by name and lead artist. (9.0.4) A streamed song that's surely another one of
     *  that name ([StreamLibraryRules.fits]) isn't among them: it's a song of your streamed library of its own. */
    private class Owned(private val mine: List<Track>) {
        fun isOf(l: List<Track>) = l === mine
        private val by = HashMap<Pair<String, String>, MutableList<Track>>()
        init {
            for (t in mine)
                for (k in setOf(songKey(t), Stats.statsKey(t.title, t.artist))) by.getOrPut(k) { ArrayList(1) } += t
        }
        operator fun contains(t: Track) = (by[songKey(t)].orEmpty() + by[Stats.statsKey(t.title, t.artist)].orEmpty()).any { R.fits(it, t) }
    }

    /** (kept while your songs are the same: each song's ⋮ menu made it anew) */
    private fun ownedNow(): Owned { val l = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        return kept?.takeIf { it.isOf(l) } ?: Owned(l).also { kept = it } }
    @Volatile private var kept: Owned? = null

    private fun now(): Memo {
        val text = Prefs.text(R.PREF)
        // (8.4.28) the playlists too: a song put on Listen later, or into a playlist of yours, counts at once
        val listsNow = runCatching { Music.lists.items.sumOf { it.tracks.size * 31 + it.name.hashCode() } }.getOrDefault(0)
        val stamp = Triple(Music.songsVersion, runCatching { Music.favorites.size }.getOrDefault(0), text.length.toString() + ":" + text.hashCode() + ":" + listsNow)
        memo?.let { if (it.stamp == stamp) return it }
        val favs = runCatching { Music.favorites.tracks() }.getOrDefault(emptyList())
        val later = runCatching { ListenLater.playlist()?.id }.getOrNull()
        val lists = runCatching { Music.lists.items.filter { R.countsAsLibrary(it.smart != null, it.discovery != null, it.name, it.id == later) }.flatMap { it.tracks } }.getOrDefault(emptyList())
        val owned = ownedNow()
        val songs = R.streamed(favs, lists, R.parse(text).map { it.track }) { yours(it, owned) }
        return Memo(stamp, songs, R.Songs(songs)).also { memo = it }
    }

    /** The streamed songs of your library (not yours as files or downloads), each once. */
    fun songs(): List<Track> = runCatching { now().songs }.getOrDefault(emptyList())

    /** Whether a streamed song is in your library (false for one that's yours as a file or download). */
    fun inLibrary(t: Track): Boolean = !t.isFile && t.file.isNullOrEmpty() && runCatching { t in now().index }.getOrDefault(false)

    /** The key a streamed library song's moods are kept by, or null when it isn't one. owner: the copy a key belongs to. */
    fun moodKey(t: Track, owner: (String) -> R.Copy?): String? =
        if (t.isFile || !t.file.isNullOrEmpty()) null else runCatching { R.moodKeyIn(t, now().index, owner) }.getOrNull()

    /** The songs of your streamed library of a name and artist ([StreamLibraryRules.key]), the first one listed first. */
    fun named(key: String): List<Track> = runCatching { now().index.of(key) }.getOrDefault(emptyList())

    /** Whether mood scans may fetch streamed songs now: on the PC always; on the phone on Wi-Fi, or on mobile data
     *  when that's allowed (Settings). */
    fun mayFetch(): Boolean = Prefs.on(R.MOBILE_DATA) || runCatching { !Music.ctx.onMeteredNetwork() }.getOrDefault(true)
}
