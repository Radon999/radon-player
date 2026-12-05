package org.omarchy.music

/** How well a song or an album fits what was typed in Search, so the best fits come first (5.3.12). Before, your own
 *  music came in the order it is kept in, and anything with the letters in it counted the same: "me imagine dragons"
 *  listed Mercury and It's Time (the letters "me" are in them) above the song called Me.
 *
 *  A name that is just what was typed, with the rest of the words being its artist's (or its album's), is [EXACT] and
 *  goes first. After that a typed word counts for more as a whole word than as the start of one, and more as the
 *  start than somewhere inside one; and more in the name than in the artist's, and there more than in the album's. */
object SearchRank {
    const val EXACT = 1000

    // (a page's search ranks every row at every letter typed: a name's words are worked out once and kept)
    private val WORDS = object : LinkedHashMap<String, List<String>>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?) = size > 30_000
    }
    private fun wordsOf(s: String): List<String> = synchronized(WORDS) { WORDS[s] } ?:
        searchNorm(s).split(" ").filter { it.isNotEmpty() }.also { synchronized(WORDS) { WORDS[s] = it } }
    private val CLEAN = object : LinkedHashMap<String, String>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 30_000
    }
    private fun clean(s: String): String = synchronized(CLEAN) { CLEAN[s] } ?: cleanTitle(s).also { synchronized(CLEAN) { CLEAN[s] = it } }

    /** [name] is the song's (or album's) name, [by] its artist, [of] the album a song is on ("" for an album). */
    fun score(words: List<String>, name: String, by: String, of: String = ""): Int {
        if (words.isEmpty()) return 0
        val n = wordsOf(clean(name)).ifEmpty { wordsOf(name) }
        val raw = wordsOf(name)
        val a = wordsOf(by); val al = wordsOf(of)
        if (exact(words, n, a + al) || (raw != n && exact(words, raw, a + al))) return EXACT
        var sum = 0
        for (w in words) sum += maxOf(fit(w, n, 6, 4, 1), fit(w, a, 5, 3, 1), fit(w, al, 3, 2, 1))
        var s = sum * 10 / words.size
        // the name starts with what was typed first ("me imagine dragons": Me Before You before Speak To Me)
        if (n.isNotEmpty() && n[0] == words[0]) s += 3
        // every word of the name was typed: nothing in it you didn't ask for
        if (n.isNotEmpty() && n.all { it in words }) s += 5
        return s
    }

    private fun fit(w: String, inWords: List<String>, whole: Int, start: Int, inside: Int): Int = when {
        w in inWords -> whole
        inWords.any { it.startsWith(w) } -> start
        inWords.any { w in it } || w in inWords.joinToString("") -> inside
        else -> 0
    }

    /** What was typed is the name, and before or after it only words of the artist or album (the last one may be
     *  half typed: "me imagine drag"). The name alone counts too. */
    private fun exact(words: List<String>, name: List<String>, others: List<String>): Boolean {
        if (name.isEmpty() || words.size < name.size) return false
        fun rest(r: List<String>) = r.withIndex().all { (i, w) -> w in others || (i == r.lastIndex && w.length >= 2 && others.any { it.startsWith(w) }) }
        if (words.take(name.size) == name && rest(words.drop(name.size))) return true
        // the artist first, the name last ("imagine dragons me"); the name's last word may be half typed
        val tail = words.takeLast(name.size)
        return tail == name && words.dropLast(name.size).all { it in others }
    }

    /** Best fits first; ones that fit the same stay in the order they came in. */
    fun <T> sorted(items: List<T>, words: List<String>, name: (T) -> String, by: (T) -> String, of: (T) -> String = { "" }): List<T> {
        if (words.isEmpty() || items.size < 2) return items
        return items.map { it to score(words, name(it), by(it), of(it)) }.withIndex()
            .sortedWith(compareByDescending<IndexedValue<Pair<T, Int>>> { it.value.second }.thenBy { it.index }).map { it.value.first }
    }

    /** The songs that are just what was typed (at most three: the same song on two albums, say), for Best match. */
    fun best(songs: List<Track>, q: String): List<Track> {
        val words = searchWords(q)
        return songs.filter { score(words, it.title, it.artist, it.album) == EXACT }.take(3)
    }
}
