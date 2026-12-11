package org.omarchy.music

/** Settings › Playback › Transition pairs ([TransitionPairRules]): the list as it is kept (a switch, so it syncs and
 *  is in backups with the rest), and the doing of it: as the first song of a pair starts, the second is put next in
 *  the queue. */
object TransitionPairs {
    private val R = TransitionPairRules
    @Volatile private var made: Pair<String, List<TransitionPairRules.Pair>>? = null

    fun all(): List<TransitionPairRules.Pair> {
        val text = Prefs.text(R.PREF)
        made?.takeIf { it.first == text }?.let { return it.second }
        return R.parse(text).also { made = text to it }
    }

    fun song(t: Track) = TransitionPairRules.Song(t.title, t.artist, t.album)

    /** False: the two are one song. */
    fun canPair(first: Track, second: Track) = R.canPair(song(first), song(second))
    fun add(first: Track, second: Track, fade: Boolean): Boolean {
        if (!canPair(first, second)) return false
        // A stream (not a file or download of yours): kept with its id, so it can be queued where no copy of it is found
        val own = second.isFile || second.file != null || runCatching { Music.lib.has(second.id) }.getOrDefault(false)
        val p = if (own) TransitionPairRules.Pair(song(first), song(second), fade)
            else TransitionPairRules.Pair(song(first), song(second), fade, second.id, second.source, second.thumb, second.duration)
        Prefs.setText(R.PREF, R.write(R.added(all(), p)))
        return true
    }
    fun setFade(p: TransitionPairRules.Pair, fade: Boolean) = Prefs.setText(R.PREF, R.write(R.faded(all(), p, fade)))
    fun remove(p: TransitionPairRules.Pair) = Prefs.setText(R.PREF, R.write(R.removed(all(), p)))

    /** Whether b follows a as a pair you chose No crossfade for. */
    fun unfaded(a: Track, b: Track): Boolean = all().let { it.isNotEmpty() && R.unfaded(it, song(a), song(b)) }

    /** Your copy of a pair's song on this device: the one on the album the pair was made with, else any. */
    private fun mine(s: TransitionPairRules.Song): Track? {
        val all = runCatching { Music.mySongs() }.getOrDefault(emptyList()).filter { songPickKey(it.title, it.artist) == s.key }
        val a = PlaysApart.albumKey(s.album)
        return all.firstOrNull { s.album.isNotBlank() && PlaysApart.albumKey(it.album) == a } ?: all.firstOrNull()
    }

    /** The queue with the song that follows the one at index put next, when that one is the first of a pair and you
     *  have the second here; null: nothing to do. */
    fun queued(queue: List<Track>, index: Int): List<Track>? {
        val pairs = all()
        if (pairs.isEmpty()) return null
        val c = queue.getOrNull(index) ?: return null
        val p = R.pairOf(pairs, c.title, c.artist, c.album) ?: return null
        val s = p.second
        val same = { t: Track -> songPickKey(t.title, t.artist) == s.key }
        if (queue.getOrNull(index + 1)?.let(same) == true) return null
        // (the one waiting further on is the one moved up, as it is in the queue; else your copy of it)
        // …else the one in a playlist of yours, else the stream the pair was made with (for music you stream)
        val second = queue.drop(index + 1).firstOrNull(same) ?: mine(s)
            ?: runCatching { Music.lists.all().firstNotNullOfOrNull { l -> l.tracks.firstOrNull(same) } }.getOrNull()
            ?: p.id.takeIf { it.isNotBlank() }?.let { Track(it, p.source.ifBlank { "ytm" }, s.title, s.artist, s.album, p.seconds, p.thumb) }
            ?: return null
        return R.placed(queue, index, second.copy(queued = true), same)
    }
}
