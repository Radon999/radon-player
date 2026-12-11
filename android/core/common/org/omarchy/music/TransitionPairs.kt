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
        fun own(t: Track) = t.isFile || t.file != null || runCatching { Music.lib.has(t.id) }.getOrDefault(false)
        val o1 = own(first); val o2 = own(second)
        val p = TransitionPairRules.Pair(song(first), song(second), fade,
            if (o2) "" else second.id, if (o2) "" else second.source, if (o2) "" else second.thumb, if (o2) 0.0 else second.duration,
            false,
            if (o1) "" else first.id, if (o1) "" else first.source, if (o1) "" else first.thumb, if (o1) 0.0 else first.duration)
        Prefs.setText(R.PREF, R.write(R.added(all(), p)))
        return true
    }
    fun setFade(p: TransitionPairRules.Pair, fade: Boolean) = Prefs.setText(R.PREF, R.write(R.faded(all(), p, fade)))
    fun setBoth(p: TransitionPairRules.Pair, both: Boolean) = Prefs.setText(R.PREF, R.write(R.bothWays(all(), p, both)))
    fun remove(p: TransitionPairRules.Pair) = Prefs.setText(R.PREF, R.write(R.removed(all(), p)))

    /** Whether b follows a as a pair you chose No crossfade for. */
    fun unfaded(a: Track, b: Track): Boolean = all().let { it.isNotEmpty() && R.unfaded(it, song(a), song(b)) }

    /** Your copy of a pair's song on this device: the one on the album the pair was made with, else any. */
    private fun mine(s: TransitionPairRules.Song): Track? {
        val all = runCatching { Music.mySongs() }.getOrDefault(emptyList()).filter { songPickKey(it.title, it.artist) == s.key }
        val a = PlaysApart.albumKey(s.album)
        return all.firstOrNull { s.album.isNotBlank() && PlaysApart.albumKey(it.album) == a } ?: all.firstOrNull()
    }

    /** The other song of a pair as a song to queue: one of these (the queue's own, or the ones being added) before
     *  your copy of it, then the one in a playlist of yours, then the stream the pair was made with. back: the pair's
     *  first song is the one wanted (Vice versa). */
    private fun other(p: TransitionPairRules.Pair, back: Boolean, among: List<Track>): Track? {
        val s = if (back) p.first else p.second
        val same = { t: Track -> songPickKey(t.title, t.artist) == s.key }
        val id = if (back) p.firstId else p.id
        return among.firstOrNull(same) ?: mine(s)
            ?: runCatching { Music.lists.all().firstNotNullOfOrNull { l -> l.tracks.firstOrNull(same) } }.getOrNull()
            ?: id.takeIf { it.isNotBlank() }?.let {
                Track(it, (if (back) p.firstSource else p.source).ifBlank { "ytm" }, s.title, s.artist, s.album, if (back) p.firstSeconds else p.seconds, if (back) p.firstThumb else p.thumb) }
    }

    /** Songs being added to the queue, each pair's other half put straight after its song (6.2.1), so the queue shows
     *  what will really play: the same song [queued] would put there as the first one starts. A song already among
     *  them isn't put in twice, so pairs that follow on (A into B, B into C) come along once each.
     *  Also a shuffled queue put right: wherever a pair's first song lands, its second is straight after it. */
    fun withPartners(tracks: List<Track>): List<Track> {
        val pairs = all()
        if (pairs.isEmpty() || tracks.isEmpty()) return tracks
        val keys = { l: List<Track> -> l.map { songPickKey(it.title, it.artist) } }
        val out = ArrayList<Track>(tracks.size + 2)
        val rest = ArrayList(tracks)
        while (rest.isNotEmpty() && out.size < tracks.size + 50) {
            val t = rest.removeAt(0); out += t
            val (p, back) = R.next(pairs, t.title, t.artist, t.album, out.getOrNull(out.size - 2)?.let { song(it) }) ?: continue
            val k = (if (back) p.first else p.second).key
            if (rest.firstOrNull()?.let { songPickKey(it.title, it.artist) } == k) continue   // already next
            if (k in keys(out)) continue                                                         // already had its turn
            val o = other(p, back, rest) ?: continue
            rest.removeAll { songPickKey(it.title, it.artist) == k }
            rest.add(0, if (o.queued == t.queued) o else o.copy(queued = t.queued))   // one of yours in the queue, or the list's, as its song is
        }
        return out + rest
    }

    /** The queue with the song that follows the one at index put next, when that one is the first of a pair and you
     *  have the second here; null: nothing to do. */
    fun queued(queue: List<Track>, index: Int): List<Track>? {
        val pairs = all()
        if (pairs.isEmpty()) return null
        val c = queue.getOrNull(index) ?: return null
        val (p, back) = R.next(pairs, c.title, c.artist, c.album, queue.getOrNull(index - 1)?.let { song(it) }) ?: return null
        // back (Vice versa): the pair's second is playing, so its first goes next
        val s = if (back) p.first else p.second
        val same = { t: Track -> songPickKey(t.title, t.artist) == s.key }
        if (queue.getOrNull(index + 1)?.let(same) == true) return null
        // (the one waiting further on is the one moved up, as it is in the queue; else your copy of it)
        // …else the one in a playlist of yours, else the stream the pair was made with (for music you stream)
        val second = other(p, back, queue.drop(index + 1)) ?: return null
        return R.placed(queue, index, second.copy(queued = true), same)
    }
}
