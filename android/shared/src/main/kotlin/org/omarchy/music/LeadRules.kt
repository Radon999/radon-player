package org.omarchy.music

/** The song the DJ names first is the song that plays first. A set's line is written before its songs are put in
 *  their playing order (by mood, no artist twice in a row), so a line saying a song "leads", "gets us going" or that
 *  "we start with" it could be followed by another song. The first song the line names by its title goes to the front;
 *  a line that names no title but artists ("…Noah Kahan, Mt. Joy and Hozier…"): a song of the first artist it names. */
object LeadRules {
    /** Which of the set's songs (by their titles, in playing order) the line names first, as the DJ writes a title
     *  (“Title”); -1 when it names none of them. */
    fun named(titles: List<String>, line: String): Int {
        var best = -1
        var at = Int.MAX_VALUE
        titles.forEachIndexed { i, t ->
            if (t.isBlank()) return@forEachIndexed
            val p = line.indexOf("“$t”")
            if (p in 0 until at) { at = p; best = i }
        }
        return best
    }

    /** Which of the set's songs (by their lead artists, in playing order) is the first by the artist the line names
     *  first, as a whole name (not inside another word); -1 when it names none of them. */
    fun namedArtist(artists: List<String>, line: String): Int {
        var best = -1
        var at = Int.MAX_VALUE
        artists.forEachIndexed { i, a ->
            if (a.isBlank()) return@forEachIndexed
            val m = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(a) + "(?![\\p{L}\\p{N}])").find(line) ?: return@forEachIndexed
            if (m.range.first < at) { at = m.range.first; best = i }
        }
        return best
    }

    /** The set with the song its line names first moved to the front (by title, else by artist); as it was when the
     *  line names none (or it leads already). */
    fun <T> leadFirst(songs: List<T>, line: String, artist: (T) -> String = { "" }, title: (T) -> String): List<T> {
        val i = named(songs.map(title), line).takeIf { it >= 0 } ?: namedArtist(songs.map(artist), line)
        return if (i <= 0) songs else listOf(songs[i]) + songs.filterIndexed { j, _ -> j != i }
    }

    /** (9.2.7) A set begun from a song further in: the line without what it says of the songs passed over. gone, left: the
     *  (title, artist) of the songs passed over and of those that play. The sentences before the first one that names a song
     *  that's gone (or an artist who has none left) stay, unless one of them is about a single song ("this one"); else name,
     *  the set's. Then [first], which says what plays first. A line that names nothing gone stays as it is. */
    fun startingAt(line: String, gone: List<Pair<String, String>>, left: List<Pair<String, String>>, name: String, first: String): String {
        val said = sentences(line)
        val clean = said.takeWhile { !names(it, gone, left) }
        if (clean.size == said.size) return line
        val kept = if (clean.any { ONE_SONG.containsMatchIn(it) }) emptyList() else clean
        return (kept.ifEmpty { listOf(name).filter { it.isNotBlank() }.map { "$it." } } + first).joinToString(" ")
    }

    /** Whether text names a song that's gone, or an artist who has none left. */
    fun names(text: String, gone: List<Pair<String, String>>, left: List<Pair<String, String>>): Boolean {
        val titles = left.map { it.first }.toSet(); val artists = left.map { it.second.lowercase() }.toSet()
        return named(gone.map { it.first }.filter { it !in titles }, text) >= 0 ||
            namedArtist(gone.map { it.second }.filter { it.lowercase() !in artists }, text) >= 0
    }

    private val ONE_SONG = Regex("\\b(this one|that one|here's one|this song|that song|it)\\b(?!['’]s)", RegexOption.IGNORE_CASE)

    /** A line's sentences: never cut inside a title (“…”), nor after a short name ("Mt. Joy", "Dr. Dre"). */
    private fun sentences(line: String): List<String> {
        val out = ArrayList<String>(); var from = 0; var quoted = false
        line.forEachIndexed { i, c ->
            if (c == '“') quoted = true else if (c == '”') quoted = false
            if (quoted || c !in ".?!" || line.getOrNull(i + 1) != ' ') return@forEachIndexed
            val word = line.substring(from, i).substringAfterLast(' ')
            if (c == '.' && word.length <= 3 && word.firstOrNull()?.isUpperCase() == true) return@forEachIndexed
            out += line.substring(from, i + 1).trim(); from = i + 1
        }
        return (out + line.substring(from).trim()).filter { it.isNotEmpty() }
    }
}
