package org.omarchy.music

/** (9.0.4, the owner's) Your songs that share a name and an artist but are two songs ([NamesApart]), out of your files
 *  and downloads, your streamed library and what you played here. Made again, away from the screen, when any of those
 *  change; until then the last one made answers. */
object SongsApart {
    @Volatile private var made: Pair<List<Int>, NamesApart>? = null
    @Volatile private var asked: List<Int>? = null
    private fun mark() = listOf(Music.songsVersion, runCatching { Music.plays.items.size }.getOrDefault(0), System.identityHashCode(PlaysApart.split))

    /** (blocking) As your music is now. */
    fun fresh(): NamesApart {
        val m = mark()
        made?.let { if (it.first == m) return it.second }
        return of(PlaysApart.split).also { made = m to it }
    }

    /** What there is now: never waited for. */
    val now: NamesApart get() {
        val m = mark(); val have = made
        if (have?.first != m && asked != m) { asked = m; Music.bg({ fresh() }) }
        return have?.second ?: NONE
    }
    private val NONE = NamesApart()

    /** (blocking) Made with these albums of each song (the stats', as they're being added up). */
    fun of(split: Map<Pair<String, String>, List<List<String>>>): NamesApart {
        val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList()) + StreamLibrary.songs() +
            runCatching { YourCopies.notHere(Music.plays.items.values.toList().map { it.track }) }.getOrDefault(emptyList())
        return NamesApart(songs) { t -> Stats.statsKey(t.title, t.artist).let { it == PlaysApart.key(it, t.title, t.artist, t.album, split) } }
    }
}
