package org.omarchy.music

/** A song of yours renamed (its title or artist changed in Edit tags) keeps its plays (the owner's rule, 5.3.14):
 *  plays are counted by name, so the name it had is noted as this song ("song picks", the same notes This is a song
 *  of mine… and Duplicates in Most played make: [songPickKey] to "title\u0000artist"; "" takes a note away). */
object FormerNameRules {
    /** The notes to add when a song goes from one name to another. picks: the notes there are. Nothing when the song
     *  is the same song by its key (a capital, a "feat." added), or has no artist to count for. */
    fun renamed(picks: Map<String, String>, oldTitle: String, oldArtist: String, title: String, artist: String): Map<String, String> {
        val was = songPickKey(oldTitle, oldArtist); val now = songPickKey(title, artist)
        if (was == now || title.isBlank() || artist.isBlank() || oldTitle.isBlank()) return emptyMap()
        val to = "$title\u0000$artist"
        val out = LinkedHashMap<String, String>()
        // Names already counted as the song under its old name: counted as it under the new one
        for ((k, v) in picks) if (v.isNotEmpty() && k != now && v.split("\u0000").let { songPickKey(it[0], it.getOrElse(1) { oldArtist }) } == was) out[k] = to
        out[was] = to
        if (!picks[now].isNullOrEmpty()) out[now] = ""   // (named back to what it was: itself again, never a circle)
        return out
    }

    /** (9.1.3, the owner's: "it shows two of the same song, and when I select one, it selects both") A play kept for one of
     *  your files (by the file) names the song as it was when it was played. Whether that is this song under a name it had:
     *  the title is the same ("&" for "and"), or it runs as long and its album or its lead artist is the same. (A phone can
     *  give a deleted song's number to another file: then nothing of it is the same.) */
    fun wasThis(was: Track, now: Track): Boolean {
        fun title(t: Track) = looseTitle(plainSongName(t.title, t.album, t.artist).replace("&", " and "))
        val a = title(was)
        if (a.isNotEmpty() && a == title(now) && !apartByDash(was.title, now.title)) return true
        if (was.duration <= 0 || now.duration <= 0 || kotlin.math.abs(was.duration - now.duration) > 2.0) return false
        return (was.album.isNotBlank() && now.album.isNotBlank() && MoodExampleRules.sameAlbum(was.album, now.album)) ||
            statsKey("", was.artist).second.let { it.isNotEmpty() && it == statsKey("", now.artist).second }
    }

    /** The notes to add for songs whose plays are kept under a name they had, with nothing noted of it (their tags changed
     *  some other way than the Tagger, or before names were noted). pairs: the song as it was when played, and as it is.
     *  own: the names your songs have now ([songPickKey]): a play of one of those is that song's. */
    fun missed(picks: Map<String, String>, pairs: List<Pair<Track, Track>>, own: Set<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var notes = picks
        for ((was, now) in pairs) {
            val k = songPickKey(was.title, was.artist)
            if (k in own || k in notes || noArtistNamed(was.artist) || noArtistNamed(now.artist) || !wasThis(was, now)) continue   // ("" noted: you undid it)
            if (!notes[songPickKey(now.title, now.artist)].isNullOrEmpty()) continue   // (your song counts as another one: yours to say)
            val more = renamed(notes, was.title, was.artist, now.title, now.artist)
            out += more; notes = notes + more
        }
        return out
    }
}
