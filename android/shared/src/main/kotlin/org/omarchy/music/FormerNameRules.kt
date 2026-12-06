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
}
