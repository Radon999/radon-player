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
