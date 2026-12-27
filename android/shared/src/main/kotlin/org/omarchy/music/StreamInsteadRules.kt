package org.omarchy.music

/** (9.0.3, the owner's) A song deleted from this device to stream it instead: it stays in your playlists, your favorites
 *  and your library, as the same song from a streaming service. What is kept, what is picked and what is said. */
object StreamInsteadRules {
    /** The songs deleted here whose stream isn't found yet (no connection, or many at once): a line each. This device's
     *  own ("sync_" stays here). */
    const val WAITING = "sync_stream_instead"
    /** The ones no service has, by id: they keep their place in your playlists (nothing is taken out of them unasked). */
    const val NOWHERE = "sync_stream_nowhere"

    fun parse(text: String): List<Track> = text.lineSequence().filter { it.isNotBlank() }
        .mapNotNull { runCatching { JSON.decodeFromString(Track.serializer(), it) }.getOrNull() }.distinctBy { it.id }.toList()
    fun write(tracks: List<Track>): String = tracks.distinctBy { it.id }.joinToString("\n") { JSON.encodeToString(Track.serializer(), it.slim()) }

    /** The services looked on, in turn: Tidal when you're signed in, then YouTube Music (both can play what they find). */
    fun services(tidalSignedIn: Boolean): List<String> = if (tidalSignedIn) listOf("tidal", "ytm") else listOf("ytm")

    /** Of a search's hits, the song this file is: the same title and kind of version (live, a remix…), the same album when there's
     *  a choice; else null. */
    fun pick(file: Track, hits: List<Track>): Track? {
        val title = withoutTrackNumber(file.title)
        // (its title too, not just one like it: it takes the song's place unasked)
        fun named(t: String) = bareTitle(t).isNotEmpty() && bareTitle(t) == bareTitle(title) || similar(cleanTitle(t), cleanTitle(title)) >= 0.85
        val same = hits.filter { named(it.title) && CopyRules.versionWords(it.title) == CopyRules.versionWords(title) }
        val album = albumBase(file.album)
        val here = if (album.isEmpty()) emptyList() else same.filter { albumBase(it.album) == album }
        val secs = file.duration.toInt()
        return bestMatch(here, file.artist, title, secs) ?: bestMatch(same, file.artist, title, secs)
    }

    /** The stream in the file's place, under the names your file has: so its plays, moods and favorite stay its own. */
    fun inPlaceOf(file: Track, stream: Track): Track = stream.slim().copy(file = null, title = withoutTrackNumber(file.title), artist = file.artist,
        album = file.album.ifBlank { stream.album })

    private fun songs(n: Int) = "%,d song%s".format(n, if (n != 1) "s" else "")

    /** The question asked before anything is deleted. */
    fun question(n: Int): String = if (n == 1) "Do you also want to remove it from all your playlists, your favorites and your library?\n\n" +
        "No: it stays in them as a streaming song. Yes: it's gone from all of them."
        else "Do you also want to remove them from all your playlists, your favorites and your library?\n\n" +
        "No: they stay in them as streaming songs. Yes: they're gone from all of them."

    /** What was found before deleting, of the n songs looked for: on a service (from: its name, for one song), on none, or
     *  can't tell now. */
    fun foundText(n: Int, found: Int, none: List<String>, from: String): String = when {
        found + none.size < n -> "Can't look for the stream now. It is looked for again when you're online."
        none.isEmpty() -> if (n == 1) "Found to stream on $from." else "All $n were found to stream."
        n == 1 -> "Not found to stream: if you delete it, it keeps its place in your playlists but can't play."
        else -> "%,d of %,d weren't found to stream, so they won't play once deleted: ".format(none.size, n) +
            none.take(5).joinToString(", ") + if (none.size > 5) " and %,d more".format(none.size - 5) else ""
    }

    /** What is said when the deleted songs have been looked for. */
    fun doneText(streamed: List<String>, nowhere: List<String>, later: Int): String = listOfNotNull(
        when (streamed.size) { 0 -> null; 1 -> "“${streamed[0]}” streams now, in the same playlists"; else -> "${songs(streamed.size)} stream now, in the same playlists" },
        when (nowhere.size) { 0 -> null; 1 -> "“${nowhere[0]}” wasn't found to stream"; else -> "${songs(nowhere.size)} weren't found to stream" },
        if (later > 0) "${songs(later)} will be looked for when you're online" else null,
    ).joinToString(". ")

    /** Remove from My Library's warning. playlists: the names of the ones it's in. */
    fun removeAsk(titles: List<String>, playlists: List<String>, favorite: Boolean): String {
        val one = titles.size == 1
        val it = if (one) "it" else "them"
        val named = playlists.take(4).joinToString(", ") { "“$it”" } + if (playlists.size > 4) " and ${playlists.size - 4} more" else ""
        val from = listOfNotNull("My music", if (favorite) "your favorites" else null,
            if (playlists.isEmpty()) null else if (playlists.size == 1) "the playlist $named" else "the ${playlists.size} playlists with $it ($named)")
        val where = if (from.size == 1) from[0] else from.dropLast(1).joinToString(", ") + " and " + from.last()
        return "Remove ${if (one) "“${titles[0]}”" else songs(titles.size)} from your library?\n\nThis also takes $it out of $where."
    }
}
