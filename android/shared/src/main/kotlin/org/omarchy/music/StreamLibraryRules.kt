package org.omarchy.music

import kotlinx.serialization.Serializable

/** (8.4.27, the owner's) Your library, for streaming: the streamed songs (not files, not downloads) that are yours all
 *  the same: in your favorites, in a playlist you made, or put there with **Add to My Library**. Those, and only those,
 *  get moods (kept apart from your files' moods, in stream-moods.json) and can be played by the DJ's Only my library.
 *  Songs added with Add to My Library are kept here, a line each (synced line by line, in backups with the switches). */
object StreamLibraryRules {
    /** The switch (Prefs) that holds the songs put in with Add to My Library: a line each. */
    const val PREF = "stream_library"
    /** Moods of streamed library songs: their key in Moods starts with this, and they're kept in their own file. */
    const val MOOD_KEY = "stream:"
    const val MOODS_FILE = "stream-moods.json"
    /** Settings: mood scans of streamed songs on the phone's mobile data too (off: on Wi-Fi only). */
    const val MOBILE_DATA = "stream_moods_mobile_data"

    @Serializable
    data class Added(val track: Track, val at: Long = 0)

    /** A song, the same from any service: its name tidied and its lead artist. */
    fun key(t: Track): String = songKey(t).let { it.first + "|" + it.second }

    /** The key its moods are kept by. */
    fun moodKey(t: Track): String = MOOD_KEY + key(t)
    fun isMoodKey(k: String) = k.startsWith(MOOD_KEY)

    /** The songs put in with Add to My Library, the last added first, each once. */
    fun parse(text: String): List<Added> {
        val by = LinkedHashMap<String, Added>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val a = runCatching { JSON.decodeFromString(Added.serializer(), line) }.getOrNull() ?: continue
            if (a.track.title.isBlank()) continue
            val k = key(a.track)
            val had = by[k]
            if (had == null || a.at > had.at) by[k] = a
        }
        return by.values.sortedByDescending { it.at }
    }

    private fun write(list: List<Added>): String = list.joinToString("\n") { JSON.encodeToString(Added.serializer(), it) }

    /** These songs in (ones in already stay as they were). */
    fun add(text: String, tracks: List<Track>, now: Long): String {
        val have = parse(text)
        val keys = have.mapTo(HashSet()) { key(it.track) }
        val more = tracks.filter { it.title.isNotBlank() && keys.add(key(it)) }.map { Added(it.slim().copy(file = null), now) }
        return if (more.isEmpty()) text else write(more + have)
    }

    /** These songs out. */
    fun remove(text: String, tracks: List<Track>): String {
        val out = tracks.mapTo(HashSet()) { key(it) }
        return write(parse(text).filter { key(it.track) !in out })
    }

    /** Which of your playlists count as your library: the ones you made (not smart playlists, nor the ones the app
     *  makes for you: discovery playlists and New releases). (8.4.28, the owner's) Nor Listen later: it and the
     *  discovery playlists hold songs you're still trying out; a song from them is in your library once you download
     *  it or put it in with Add to My Library (or Review's Library). */
    fun countsAsLibrary(smart: Boolean, discovery: Boolean, name: String, listenLater: Boolean = false): Boolean =
        !smart && !discovery && !listenLater && !name.trim().equals("New releases", ignoreCase = true) &&
            !name.trim().equals(ListenLaterRules.NAME, ignoreCase = true)

    /** The streamed songs of your library: favorites, playlists' songs and added songs, each once, less the ones that
     *  are yours as files or downloads (yours: by the same key). */
    fun streamed(favorites: List<Track>, playlists: List<Track>, added: List<Track>, yours: (Track) -> Boolean): List<Track> {
        val seen = HashSet<String>()
        return (added + favorites + playlists).filter { t ->
            t.title.isNotBlank() && !t.isFile && t.file.isNullOrEmpty() && seen.add(key(t)) && !yours(t)
        }
    }

    /** The Moods and DJ tabs' word on streaming. */
    const val INFO = "Streaming: only songs in your library get moods and can be played by the DJ under Only my library. " +
        "Your library is your favorites, the songs in your playlists and songs you put in with Add to My Library (a song's options); they all show in My music. " +
        "Songs on this device (your files and downloads) are always in it. Listen later and the discovery playlists aren't: " +
        "they're for trying songs out, until you download a song or put it in your library (Review › Library)."

    /** A mood's face when every song in it is a mood example: "right" (every one marked right), "changed" (any changed),
     *  "" (not every song is an example yet, or it has none). */
    fun moodFace(examples: List<Boolean?>): String = when {
        examples.isEmpty() || examples.any { it == null } -> ""
        examples.all { it == true } -> "right"
        else -> "changed"
    }
}

/** (8.4.27) What Scan moods says of streamed songs left for Wi-Fi. */
object StreamMoodsText {
    fun waiting(n: Int): String = "%,d streamed song%s in your library wait%s for Wi-Fi to be scanned (Settings › Moods: Scan streamed songs on mobile data)"
        .format(n, if (n != 1) "s" else "", if (n == 1) "s" else "")
}
