package org.omarchy.music

import org.omarchy.music.StreamLibraryRules as R

/** (8.4.27, the owner's) Your library, for streaming ([StreamLibraryRules]): the streamed songs that are yours all the
 *  same (favorites, playlists you made, Add to My Library). They get moods and the DJ's Only my library plays them. */
object StreamLibrary {
    private class Memo(val stamp: Triple<Int, Int, String>, val songs: List<Track>, val keys: Set<String>)
    @Volatile private var memo: Memo? = null

    /** The songs put in with Add to My Library, the last added first. */
    fun added(): List<Track> = R.parse(Prefs.text(R.PREF)).map { it.track }

    /** Whether the song was put in with Add to My Library. */
    fun isAdded(t: Track): Boolean = R.key(t) in addedKeys()
    private fun addedKeys(): Set<String> = R.parse(Prefs.text(R.PREF)).mapTo(HashSet()) { R.key(it.track) }

    /** Add to My Library: these streamed songs (none that are yours as files or downloads). */
    fun add(tracks: List<Track>) {
        val s = notYours(tracks)
        if (s.isEmpty()) return
        Prefs.setText(R.PREF, R.add(Prefs.text(R.PREF), s, System.currentTimeMillis()))
        changed()
        Music.toast(if (s.size == 1) "“${s[0].title}” is in your library: it gets moods and the DJ can play it" else "${s.size} songs are in your library: they get moods and the DJ can play them")
    }

    /** Remove from My Library. A song in your favorites or a playlist of yours is still in your library. */
    fun remove(tracks: List<Track>) {
        Prefs.setText(R.PREF, R.remove(Prefs.text(R.PREF), tracks))
        changed()
        val still = tracks.count { inLibrary(it) }
        Music.toast((if (tracks.size == 1) "“${tracks[0].title}” is out of My Library" else "${tracks.size} songs are out of My Library") +
            if (still > 0) " (still in your library through your favorites or a playlist: ${still})" else "")
    }

    private fun changed() { memo = null; Music.musicVersion++ }

    /** Yours as a file or a download (then it isn't a streamed library song: its file has its moods). */
    fun yours(t: Track): Boolean = yours(t, null)

    private fun own(t: Track) = t.isFile || !t.file.isNullOrEmpty() || runCatching { Music.lib.has(t.id) }.getOrDefault(false)

    /** owned: your songs' keys, worked out once for a list (else looked up for this one). */
    private fun yours(t: Track, owned: Set<Pair<String, String>>?): Boolean = own(t) ||
        (owned ?: ownedKeys()).let { songKey(t) in it || Stats.statsKey(t.title, t.artist) in it }

    /** The songs of a list that aren't yours as files or downloads (worked out once for the list). */
    fun notYours(tracks: List<Track>): List<Track> { if (tracks.isEmpty()) return tracks; val owned = ownedKeys(); return tracks.filter { !yours(it, owned) } }

    /** The songs put in with Add to My Library that aren't yours as files or downloads now (My music shows them). */
    fun addedStreams(): List<Track> = notYours(added())

    /** Your songs (files and downloads) by name and lead artist. */
    private fun ownedKeys(): Set<Pair<String, String>> = runCatching {
        Music.mySongs().flatMapTo(HashSet()) { listOf(songKey(it), Stats.statsKey(it.title, it.artist)) }
    }.getOrDefault(emptySet())

    private fun now(): Memo {
        val text = Prefs.text(R.PREF)
        // (8.4.28) the playlists too: a song put on Listen later, or into a playlist of yours, counts at once
        val listsNow = runCatching { Music.lists.items.sumOf { it.tracks.size * 31 + it.name.hashCode() } }.getOrDefault(0)
        val stamp = Triple(Music.songsVersion, runCatching { Music.favorites.size }.getOrDefault(0), text.length.toString() + ":" + text.hashCode() + ":" + listsNow)
        memo?.let { if (it.stamp == stamp) return it }
        val favs = runCatching { Music.favorites.tracks() }.getOrDefault(emptyList())
        val later = runCatching { ListenLater.playlist()?.id }.getOrNull()
        val lists = runCatching { Music.lists.items.filter { R.countsAsLibrary(it.smart != null, it.discovery != null, it.name, it.id == later) }.flatMap { it.tracks } }.getOrDefault(emptyList())
        val owned = ownedKeys()
        val songs = R.streamed(favs, lists, R.parse(text).map { it.track }) { yours(it, owned) }
        return Memo(stamp, songs, songs.mapTo(HashSet()) { R.key(it) }).also { memo = it }
    }

    /** The streamed songs of your library (not yours as files or downloads), each once. */
    fun songs(): List<Track> = runCatching { now().songs }.getOrDefault(emptyList())

    /** Whether a streamed song is in your library (false for one that's yours as a file or download). */
    fun inLibrary(t: Track): Boolean = !t.isFile && t.file.isNullOrEmpty() && runCatching { R.key(t) in now().keys }.getOrDefault(false)

    /** The key a streamed library song's moods are kept by, or null when it isn't one. */
    fun moodKey(t: Track): String? = if (inLibrary(t)) R.moodKey(t) else null

    /** Whether mood scans may fetch streamed songs now: on the PC always; on the phone on Wi-Fi, or on mobile data
     *  when that's allowed (Settings). */
    fun mayFetch(): Boolean = Prefs.on(R.MOBILE_DATA) || runCatching { !Music.ctx.onMeteredNetwork() }.getOrDefault(true)
}
