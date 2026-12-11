package org.omarchy.music

/** Settings › Playback › Transition pairs: a song that is always followed by another (one runs into the other so
 *  well that they belong together). When the first plays, the second is put next in the queue, shuffled or not, and
 *  the two are never crossfaded (unless the pair says so). Vice versa (6.2.1): the pair works from either song.
 *  The rules alone: the list as it is kept (a pair a line, so two devices' lists merge
 *  line by line), which song follows which, and where it goes in a queue. */
object TransitionPairRules {
    const val PREF = "transition_pairs"

    data class Song(val title: String, val artist: String, val album: String = "") {
        val key: String get() = songPickKey(title, artist)
    }
    /** fade: the two are crossfaded like any other songs (you only want them together); else they run on, never faded. */
    /** id, source, thumb, seconds: the second song as a stream (a song you haven't got as a file), so it can be put in
     *  the queue where no copy of it is found; empty for a song of your own, which each device finds among its files. */
    /** both (6.2.1, Vice versa): the first is also put next when the second plays (unless it has just played).
     *  firstId…: the first song as a stream, as id… is for the second, so Vice versa can queue it too. */
    data class Pair(val first: Song, val second: Song, val fade: Boolean = false,
                    val id: String = "", val source: String = "", val thumb: String = "", val seconds: Double = 0.0,
                    val both: Boolean = false,
                    val firstId: String = "", val firstSource: String = "", val firstThumb: String = "", val firstSeconds: Double = 0.0)

    private fun tidy(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()

    fun parse(text: String): List<Pair> = text.split('\n').mapNotNull { l ->
        val f = l.split('\t')
        if (f.size < 6 || f[0].isBlank() || f[3].isBlank()) null else Pair(Song(f[0], f[1], f[2]), Song(f[3], f[4], f[5]), f.getOrNull(6) == "1",
            f.getOrNull(7).orEmpty(), f.getOrNull(8).orEmpty(), f.getOrNull(9).orEmpty(), f.getOrNull(10)?.toDoubleOrNull() ?: 0.0,
            f.getOrNull(11) == "1",
            f.getOrNull(12).orEmpty(), f.getOrNull(13).orEmpty(), f.getOrNull(14).orEmpty(), f.getOrNull(15)?.toDoubleOrNull() ?: 0.0)
    }
    fun write(pairs: List<Pair>): String = pairs.joinToString("\n") { p ->
        (listOf(p.first.title, p.first.artist, p.first.album, p.second.title, p.second.artist, p.second.album, if (p.fade) "1" else "") +
            (if (p.id.isBlank()) listOf("", "", "", "") else listOf(p.id, p.source, p.thumb, if (p.seconds > 0) p.seconds.toString() else "")) +
            (if (p.both) "1" else "") +
            (if (p.firstId.isBlank()) emptyList() else listOf(p.firstId, p.firstSource, p.firstThumb, if (p.firstSeconds > 0) p.firstSeconds.toString() else "")))
            .map { tidy(it) }.dropLastWhile { it.isEmpty() }.joinToString("\t") }

    /** Whether two songs can be a pair: not one song twice. */
    fun canPair(first: Song, second: Song): Boolean = first.key != second.key

    /** The list with this pair in it: a song leads into one song only, so an older pair of the same first song (the
     *  same album, or either with none) gives way. */
    fun added(pairs: List<Pair>, pair: Pair): List<Pair> =
        if (!canPair(pair.first, pair.second)) pairs else pairs.filter { !sameFirst(it.first, pair.first) } + pair
    fun removed(pairs: List<Pair>, pair: Pair): List<Pair> = pairs.filter { it != pair }

    private fun sameFirst(a: Song, b: Song) = a.key == b.key && (a.album.isBlank() || b.album.isBlank() || PlaysApart.albumKey(a.album) == PlaysApart.albumKey(b.album))

    /** The pair this song is the first of: the one made for this very album before one made for another edition of it. */
    fun pairOf(pairs: List<Pair>, title: String, artist: String, album: String): Pair? {
        val k = songPickKey(title, artist)
        val mine = pairs.filter { it.first.key == k }
        if (mine.isEmpty()) return null
        val a = PlaysApart.albumKey(album)
        return mine.firstOrNull { it.first.album.isNotBlank() && PlaysApart.albumKey(it.first.album) == a } ?: mine.last()
    }

    /** The song that follows this one, if it is the first of a pair. */
    fun after(pairs: List<Pair>, title: String, artist: String, album: String): Song? = pairOf(pairs, title, artist, album)?.second

    /** Whether b follows a as a pair. */
    fun paired(pairs: List<Pair>, a: Song, b: Song): Boolean = after(pairs, a.title, a.artist, a.album)?.key == b.key

    /** Whether b follows a as a pair that isn't crossfaded (the pair's own choice: No crossfade). */
    fun unfaded(pairs: List<Pair>, a: Song, b: Song): Boolean = pairOf(pairs, a.title, a.artist, a.album)?.let { it.second.key == b.key && !it.fade } == true

    /** The list with this pair's crossfade choice changed. */
    fun faded(pairs: List<Pair>, pair: Pair, fade: Boolean): List<Pair> = pairs.map { if (it == pair) it.copy(fade = fade) else it }

    /** The list with this pair's Vice versa choice changed. */
    fun bothWays(pairs: List<Pair>, pair: Pair, both: Boolean): List<Pair> = pairs.map { if (it == pair) it.copy(both = both) else it }

    /** What to put next as a song starts: the pair, and whether it is the pair's first song that goes next (Vice
     *  versa: the second is the one playing). before: the song that played just before this one, if any.
     *  A pair's own order comes first. A Vice versa pair never goes round and round: the song that has just played
     *  isn't put next again (first, second, then on; or second, first, then on). null: nothing to put next. */
    fun next(pairs: List<Pair>, title: String, artist: String, album: String, before: Song?): kotlin.Pair<Pair, Boolean>? {
        pairOf(pairs, title, artist, album)?.let { p ->
            return if (p.both && before?.key == p.second.key) null else p to false
        }
        val k = songPickKey(title, artist)
        val back = pairs.lastOrNull { it.both && it.second.key == k } ?: return null
        return if (before?.key == back.first.key) null else back to true
    }

    /** The queue with second straight after the song at index: as it is when it's there already, else put there, and
     *  taken out of where it was waiting further on (it plays once, in its place). */
    fun <T> placed(queue: List<T>, index: Int, second: T, same: (T) -> Boolean): List<T> {
        if (index !in queue.indices) return queue
        if (queue.getOrNull(index + 1)?.let(same) == true) return queue
        return queue.take(index + 1) + second + queue.drop(index + 1).filter { !same(it) }
    }

    /** How many pairs, in words. */
    fun count(n: Int): String = when (n) { 0 -> "No pairs yet"; 1 -> "1 pair"; else -> "$n pairs" }
}
