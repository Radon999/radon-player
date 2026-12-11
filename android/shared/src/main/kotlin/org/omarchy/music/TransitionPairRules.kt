package org.omarchy.music

/** Settings › Playback › Transition pairs: a song that is always followed by another (one runs into the other so
 *  well that they belong together). When the first plays, the second is put next in the queue, shuffled or not, and
 *  the two are never crossfaded. The rules alone: the list as it is kept (a pair a line, so two devices' lists merge
 *  line by line), which song follows which, and where it goes in a queue. */
object TransitionPairRules {
    const val PREF = "transition_pairs"

    data class Song(val title: String, val artist: String, val album: String = "") {
        val key: String get() = songPickKey(title, artist)
    }
    data class Pair(val first: Song, val second: Song)

    private fun tidy(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()

    fun parse(text: String): List<Pair> = text.split('\n').mapNotNull { l ->
        val f = l.split('\t')
        if (f.size < 6 || f[0].isBlank() || f[3].isBlank()) null else Pair(Song(f[0], f[1], f[2]), Song(f[3], f[4], f[5]))
    }
    fun write(pairs: List<Pair>): String = pairs.joinToString("\n") { p ->
        listOf(p.first.title, p.first.artist, p.first.album, p.second.title, p.second.artist, p.second.album).joinToString("\t") { tidy(it) } }

    /** Whether two songs can be a pair: not one song twice. */
    fun canPair(first: Song, second: Song): Boolean = first.key != second.key

    /** The list with this pair in it: a song leads into one song only, so an older pair of the same first song (the
     *  same album, or either with none) gives way. */
    fun added(pairs: List<Pair>, pair: Pair): List<Pair> =
        if (!canPair(pair.first, pair.second)) pairs else pairs.filter { !sameFirst(it.first, pair.first) } + pair
    fun removed(pairs: List<Pair>, pair: Pair): List<Pair> = pairs.filter { it != pair }

    private fun sameFirst(a: Song, b: Song) = a.key == b.key && (a.album.isBlank() || b.album.isBlank() || PlaysApart.albumKey(a.album) == PlaysApart.albumKey(b.album))

    /** The song that follows this one, if it is the first of a pair: the pair made for this very album before one made
     *  for another edition of the song. */
    fun after(pairs: List<Pair>, title: String, artist: String, album: String): Song? {
        val k = songPickKey(title, artist)
        val mine = pairs.filter { it.first.key == k }
        if (mine.isEmpty()) return null
        val a = PlaysApart.albumKey(album)
        return (mine.firstOrNull { it.first.album.isNotBlank() && PlaysApart.albumKey(it.first.album) == a } ?: mine.last()).second
    }

    /** Whether b follows a as a pair (they aren't crossfaded then). */
    fun paired(pairs: List<Pair>, a: Song, b: Song): Boolean = after(pairs, a.title, a.artist, a.album)?.key == b.key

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
