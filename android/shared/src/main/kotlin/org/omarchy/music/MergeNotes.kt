package org.omarchy.music

/** Remembered merges: every note the app keeps that counts one name's plays as another song's (Duplicates, This is a
 *  song of mine…, a song renamed in Edit tags) or puts them on another album, listed so any can be taken away again.
 *  The notes are all a merge is: plays are never moved, only added up by the notes each time, so taking a note away
 *  puts its plays back where they were counted before it. */
object MergeNotes {
    /** One note. key: its place in the notes (album: whether it is one of the album notes). from, fromArtist: the name
     *  whose plays are counted elsewhere, as the notes know it (tidied, small letters). fromAlbum: only that album's
     *  plays ("" every play under the name). title, artist: the song they count as ("" for a note that only changes
     *  the album). album: the album they are put on ("" theirs). */
    data class Note(val key: String, val isAlbum: Boolean, val from: String, val fromArtist: String, val fromAlbum: String,
                    val title: String, val artist: String, val album: String)

    private const val EVERY = "|*"

    /** Every merge remembered, by the name merged. songs: Music.songPicks, albums: Music.albumPicks. */
    fun list(songs: Map<String, String>, albums: Map<String, String>): List<Note> {
        val out = ArrayList<Note>()
        for ((k, v) in songs) {
            if (v.isEmpty()) continue
            val p = v.split("\u0000")
            out += Note(k, false, k.substringBeforeLast('|'), k.substringAfterLast('|', ""), "", p[0], p.getOrElse(1) { "" }, albums[k + EVERY].orEmpty())
        }
        for ((k, v) in albums) {
            if (v.isEmpty()) continue
            if (k.endsWith(EVERY)) {
                // (a note for every album of a name with no song note beside it: shown on its own)
                val song = k.removeSuffix(EVERY)
                if (!songs[song].isNullOrEmpty()) continue
                out += Note(k, true, song.substringBeforeLast('|'), song.substringAfterLast('|', ""), "", "", "", v)
                continue
            }
            val parts = k.split('|')
            if (parts.size < 3) continue
            val song = parts.dropLast(1).joinToString("|")
            // (the album note a song's merge wrote beside its own: part of that merge, not listed twice)
            if (!songs[song].isNullOrEmpty()) continue
            // (the same merge's note for one spelling of the album, beside its note for the album itself: one row)
            if (groupOf(k).let { it != k && albums[it] == v }) continue
            out += Note(k, true, parts.dropLast(2).joinToString("|"), parts[parts.size - 2], parts.last(), "", "", v)
        }
        return out.sortedWith(compareBy({ it.title.ifEmpty { it.from }.lowercase() }, { it.from }, { it.fromAlbum }))
    }

    /** The notes without the ones picked (their keys, as [list] gave them): a song's note goes with the album notes
     *  its merge wrote beside it. Nothing else is touched. */
    fun remove(songs: Map<String, String>, albums: Map<String, String>, picked: List<Note>): Pair<Map<String, String>, Map<String, String>> {
        val songKeys = picked.filter { !it.isAlbum }.mapTo(HashSet()) { it.key }
        val albumKeys = picked.filter { it.isAlbum }.mapTo(HashSet()) { it.key }
        return songs.filterKeys { it !in songKeys } to
            albums.filterKeys { k -> k !in albumKeys && songKeys.none { s -> k.startsWith("$s|") } && groupOf(k).let { it == k || it !in albumKeys } }
    }

    /** An album note's key with its album as plays are grouped (its editions one): the note a merge writes beside the
     *  one for the album's very spelling. */
    private fun groupOf(k: String): String {
        if (k.endsWith(EVERY)) return k
        val album = k.substringAfterLast('|')
        return k.substringBeforeLast('|') + "|" + PlaysApart.albumKey(album).ifEmpty { album }
    }

    /** A note in words: "zero from ralph breaks the internet — imagine dragons". */
    fun fromName(n: Note): String = n.from + (if (n.fromArtist.isNotEmpty()) " — ${n.fromArtist}" else "") +
        (if (n.fromAlbum.isNotEmpty()) " (on ${n.fromAlbum})" else "")
    fun toName(n: Note): String = when {
        n.title.isEmpty() -> "counted on ${n.album}"
        else -> "${n.title} — ${n.artist}" + (if (n.album.isNotEmpty()) " · on ${n.album}" else "")
    }
}
