package org.omarchy.music

/** One main artist (9.1, the owner's: "I always like to have one main artist"): with the switch on, a song by several
 *  artists that is downloaded is put under the one you pick, in its artist and its album artist. */
object OneArtistRules {
    const val PREF = "one_artist"

    /** The names to pick from: each artist of the credit, then a pair written with "&" as one (it may be a duo). */
    fun names(credit: String): List<String> {
        val pieces = creditPieces(credit)
        val each = pieces.flatMap { ownArtists(it) }.map { it.trim() }.filter { it.isNotEmpty() }
        val pairs = if (pieces.size > 1) pieces.filter { ownArtists(it).size > 1 } else emptyList()
        return (each + pairs).distinctBy { norm(it).ifEmpty { it } }
    }

    private val FEAT = Regex("[(\\[]\\s*(?:feat\\.?|ft\\.?|featuring|with)\\s+([^)\\]]+)[)\\]]", RegexOption.IGNORE_CASE)
    private val NOBODY = setOf("", "various artists", "various", "va", "unknown artist")

    /** The Tagger's One artist?: every artist these songs name, in their artists, their album artists and a title's
     *  "(feat. …)"; the ones most of the songs name first. */
    fun named(songs: List<Triple<String, String, String>>): List<String> {   // title, artist, album artist
        val shown = LinkedHashMap<String, String>(); val count = HashMap<String, Int>()
        for ((title, artist, albumArtist) in songs)
            (names(artist) + names(albumArtist) + FEAT.findAll(title).flatMap { names(it.groupValues[1]) }).distinctBy { norm(it) }.forEach { n ->
                val k = norm(n); if (k in NOBODY) return@forEach
                shown.getOrPut(k) { n }; count.merge(k, 1, Int::plus) }
        return shown.keys.sortedByDescending { count[it] }.map { shown.getValue(it) }
    }

    /** What to do about a song just downloaded: write these tags (none: it is under one artist already), or ask. */
    sealed interface Do
    data class Write(val changes: Map<String, String>) : Do
    data class Ask(val credit: String) : Do

    /** listed: the song's artist where you tapped it; artist and albumArtist: its file's. A song listed under one of its
     *  file's artists is that one's: nothing to ask. */
    fun about(listed: String, artist: String, albumArtist: String): Do {
        if (creditsSeveral(artist)) {
            val one = names(artist).firstOrNull { norm(it) == norm(listed) && norm(it).isNotEmpty() } ?: return Ask(artist)
            return Write(changes(artist, albumArtist, one))
        }
        // (one artist, on an album that says several with them among those)
        return if (artist.isNotBlank() && creditsSeveral(albumArtist) && names(albumArtist).any { norm(it) == norm(artist) }) Write(changes(artist, albumArtist, artist))
            else Write(emptyMap())
    }

    /** The tags that put a song under one artist. */
    fun changes(artist: String, albumArtist: String, one: String): Map<String, String> = buildMap {
        if (artist != one) put("artist", one)
        if (albumArtist != one) put("albumartist", one)
    }

    /** The songs asked about, by how their artists are written: one answer for each. */
    fun <T> grouped(songs: List<T>, credit: (T) -> String): List<Pair<String, List<T>>> = songs.groupBy(credit).toList()
}
