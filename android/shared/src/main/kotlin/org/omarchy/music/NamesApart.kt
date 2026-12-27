package org.omarchy.music

/** (9.0.4, the owner's: two songs called "Clouds" by Imagine Dragons) The songs you know that share a name and an artist
 *  and are surely not one song ([StreamLibraryRules.same]: another album and another length). What is added up by name
 *  (when a song was last played, its listening time, its repeats, the DJ's counts) asks here whose a play is. A name
 *  with one song, which is nearly every one, is left as it always was: its plain key ([statsKey]).
 *
 *  songs: your files first, then your streamed library, then the songs played here. main: whether a song's plays are
 *  the name's most ([PlaysApart]); that one keeps the plain key, with the plays that came with no album. */
class NamesApart(songs: List<Track> = emptyList(), main: (Track) -> Boolean = { false }) {
    private val by: Map<Pair<String, String>, List<Track>>
    init {
        val all = HashMap<Pair<String, String>, MutableList<Track>>()
        for (t in songs) if (StreamLibraryRules.copyOf(t).known) all.getOrPut(statsKey(t.title, t.artist)) { ArrayList(1) } += t
        val out = HashMap<Pair<String, String>, List<Track>>()
        for ((k, l) in all) {
            if (l.size < 2) continue
            val each = ArrayList<Track>(2)
            for (t in l) if (StreamLibraryRules.which(StreamLibraryRules.copyOf(t), each.map { StreamLibraryRules.copyOf(it) }) < 0) each += t
            if (each.size > 1) out[k] = each.sortedWith(compareBy({ !main(it) }, { MoodExampleRules.albumPart(it.album) }))
        }
        by = out
    }

    val empty get() = by.isEmpty()

    /** Which of the songs of its name a play or a song is: the one on its album, else the first it can't be told from
     *  (a play with no album: the main one's); null: its name has only one song, or it's surely none of them. */
    fun song(title: String, artist: String, album: String, length: Double = 0.0): Track? {
        val l = by[statsKey(title, artist).also { if (by.isEmpty()) return null }] ?: return null
        return l.getOrNull(StreamLibraryRules.which(StreamLibraryRules.Copy(album.trim(), length), l.map { StreamLibraryRules.copyOf(it) }))
    }

    /** What a song is kept under: its plain key, or (another song of a name) that with its album. */
    fun key(title: String, artist: String, album: String, length: Double = 0.0): Pair<String, String> {
        val base = statsKey(title, artist)
        val l = by[base] ?: return base
        val c = StreamLibraryRules.Copy(album.trim(), length)
        val i = StreamLibraryRules.which(c, l.map { StreamLibraryRules.copyOf(it) })
        return if (i == 0) base else base.first to StreamLibraryRules.apart(base.second, if (i < 0) c else StreamLibraryRules.copyOf(l[i]))
    }
    fun key(t: Track) = key(t.title, t.artist, t.album, t.duration)

    /** The song a [key] is, of a name with more than one (null: any other). */
    fun of(key: Pair<String, String>): Track? = by[plain(key)]?.firstOrNull { key(it) == key }

    companion object {
        /** A key without its album: the song's name and artist. */
        fun plain(key: Pair<String, String>) = if (SameName.MARK in key.second) key.first to key.second.substringBefore(SameName.MARK) else key
    }
}
