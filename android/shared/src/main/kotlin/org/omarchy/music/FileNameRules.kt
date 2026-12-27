package org.omarchy.music

/** A song file with no title in its tags is called by its file's name, "Artist - Title". But a file is as often named
 *  the other way round, "Title - Artist": "Meet You On Our Cloud - Jon Bellion.mp3" was then a song called "Jon Bellion"
 *  by Jon Bellion (9.0.5, the owner's). And a phone takes the whole name for the title, so one file has two names. */
object FileNameRules {
    private fun plain(s: String) = norm(s).replace(" ", "")

    /** The title of a song file called [name] (without .mp3), given the title and artist it was read as: the same, or,
     *  when that title is only the artist's name taken from the end of the file's name, the part before it. A song
     *  really named as its artist is ("Iron Maiden - Iron Maiden") keeps its name. */
    fun title(name: String, title: String, artist: String): String {
        val bare = name.replace(Regex("^\\d+[ .-]+"), "")
        val at = bare.indexOf(" - ")
        if (at <= 0 || noArtistNamed(artist)) return title
        val first = bare.substring(0, at).trim(); val rest = bare.substring(at + 3).trim()
        val who = plain(artist)
        if (who.isEmpty() || title.trim() != rest || plain(first) == who || first.none { it.isLetterOrDigit() }) return title
        return if (plain(rest) == who || plain(rest.substringBefore(" - ")) == who && " - " in rest) first else title
    }

    /** The name inside a title that has its artist's name on it, as a phone names a file with no tags: "Jon Bellion -
     *  Graveyard [DEMO]" and "Graveyard [DEMO] - Jon Bellion" by Jon Bellion are Graveyard [DEMO]. Null: no such title. */
    fun withoutArtist(title: String, artist: String): String? {
        val t = title.replace('_', ' ').trim()
        if (" - " !in t || noArtistNamed(artist)) return null
        val who = (listOf(artist) + splitArtists(artist)).map { plain(it) }.filter { it.isNotEmpty() }.toSet()
        val head = t.substringBefore(" - ").trim(); val tail = t.substringAfterLast(" - ").trim()
        return when {
            plain(head) in who -> t.substringAfter(" - ").trim()
            plain(tail) in who -> t.substringBeforeLast(" - ").trim()
            else -> null
        }?.takeIf { n -> n.any { it.isLetterOrDigit() } }
    }
}
