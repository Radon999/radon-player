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

    /** (9.0.4) Which copy of a song something is about: its album and its length (seconds). */
    @Serializable
    data class Copy(val album: String = "", val length: Double = 0.0) {
        val known get() = album.isNotBlank() && length > 0
    }
    fun copyOf(t: Track) = Copy(t.album.trim(), t.duration)

    /** (9.0.4, the owner's: two songs of one name each with their own moods, streamed ones too) Whether two songs of the
     *  same [key] are one song. They're two only when that's sure: both albums and both lengths known, another album AND
     *  another length. The same song from another service (often with no album) stays one. */
    fun same(a: Copy, b: Copy): Boolean = !a.known || !b.known || MoodExampleRules.sameAlbum(a.album, b.album) ||
        kotlin.math.abs(a.length - b.length) <= MoodExampleRules.SAME_LENGTH
    fun same(a: Track, b: Track): Boolean = key(a) == key(b) && same(copyOf(a), copyOf(b))

    /** (9.0.4, the owner's: your own copy always first, but never one "Clouds" for the other) Whether a song of yours may
     *  stand for t, the two already found to have one name and artist: not when it's surely another song ([same]). */
    fun fits(yours: Track, t: Track): Boolean = same(copyOf(yours), copyOf(t))

    /** Which of these a copy is: the one on its album first, else the one as long as it is (9.0.5: a song that came with
     *  no album was the first of its name, whichever that was), else the first it can't be told from; -1: none. */
    fun which(c: Copy, all: List<Copy>): Int {
        fun apart(o: Copy) = if (c.length > 0 && o.length > 0) kotlin.math.abs(o.length - c.length) else MoodExampleRules.SAME_LENGTH + 1
        fun nearest(ok: (Copy) -> Boolean) = all.indices.filter { ok(all[it]) }.minByOrNull { apart(all[it]) } ?: -1
        val album = if (c.album.isBlank()) -1 else nearest { MoodExampleRules.sameAlbum(it.album, c.album) }
        if (album >= 0) return album
        return nearest { apart(it) <= MoodExampleRules.SAME_LENGTH }.takeIf { it >= 0 } ?: all.indexOfFirst { same(it, c) }
    }

    /** What sets a second song of one name apart in a key kept by name and artist. */
    fun apart(base: String, c: Copy) = base + "\u0001" + MoodExampleRules.albumPart(c.album)

    /** Things about songs (of: whose each is), one group a song, in the order they came. */
    fun <T> bySong(things: List<T>, of: (T) -> Track): List<List<T>> {
        val byName = LinkedHashMap<Pair<String, String>, MutableList<Pair<Copy, MutableList<T>>>>()
        for (x in things) {
            val t = of(x); val c = copyOf(t)
            val songs = byName.getOrPut(songKey(t)) { ArrayList(1) }
            songs.getOrNull(which(c, songs.map { it.first }))?.second?.add(x) ?: songs.add(c to mutableListOf(x))
        }
        return byName.values.flatMap { l -> l.map { it.second } }
    }

    /** Songs, each once ([same]): the first of each is the one kept. */
    class Songs(tracks: List<Track> = emptyList()) {
        private val by = HashMap<String, MutableList<Track>>()
        init { tracks.forEach { add(it) } }
        /** Put in, unless it's there already (false). */
        fun add(t: Track): Boolean {
            val l = by.getOrPut(key(t)) { ArrayList(1) }
            return if (l.any { same(copyOf(it), copyOf(t)) }) false else l.add(t)
        }
        /** The songs of that key, as they came. */
        fun of(key: String): List<Track> = by[key].orEmpty()
        operator fun contains(t: Track) = copyOf(t).let { c -> of(key(t)).any { same(copyOf(it), c) } }
    }

    /** (9.0.5) A list with each song once, two different songs of one name both kept. */
    fun once(tracks: List<Track>): List<Track> = Songs().let { s -> tracks.filter { s.add(it) } }

    /** (9.0.4) The key a copy's moods are kept by, base ([moodKey]) being the song's own: that one belongs to the copy it
     *  was first used for (owner; null: nobody yet); another song of the same name has its album added. */
    fun moodKeyFor(base: String, c: Copy, owner: Copy?): String =
        if (owner == null || same(c, owner)) base else apart(base, c)

    /** The key a song of the library's moods are kept by (null: it isn't in it). owner: the copy a base key belongs to. */
    fun moodKeyIn(t: Track, library: Songs, owner: (String) -> Copy?): String? {
        val k = key(t); val c = copyOf(t)
        val all = library.of(k)
        // (its own album's first: one that says its album but not its length is still the right one of the two)
        val mine = all.getOrNull(which(c, all.map { copyOf(it) })) ?: return null
        val base = MOOD_KEY + k
        return moodKeyFor(base, copyOf(mine), owner(base) ?: copyOf(all[0]))
    }

    /** The songs put in with Add to My Library, the last added first, each once. */
    fun parse(text: String): List<Added> {
        val all = ArrayList<Added>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val a = runCatching { JSON.decodeFromString(Added.serializer(), line) }.getOrNull() ?: continue
            if (a.track.title.isBlank()) continue
            all += a
        }
        val once = Songs()
        return all.sortedByDescending { it.at }.filter { once.add(it.track) }
    }

    private fun write(list: List<Added>): String = list.joinToString("\n") { JSON.encodeToString(Added.serializer(), it) }

    /** These songs in (ones in already stay as they were). */
    fun add(text: String, tracks: List<Track>, now: Long): String {
        val have = parse(text)
        val there = Songs(have.map { it.track })
        val more = tracks.filter { it.title.isNotBlank() && there.add(it) }.map { Added(it.slim().copy(file = null), now) }
        return if (more.isEmpty()) text else write(more + have)
    }

    /** These songs out. */
    fun remove(text: String, tracks: List<Track>): String {
        val out = Songs(tracks)
        return write(parse(text).filter { it.track !in out })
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
        val seen = Songs()
        return (added + favorites + playlists).filter { t ->
            t.title.isNotBlank() && !t.isFile && t.file.isNullOrEmpty() && seen.add(t) && !yours(t)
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
