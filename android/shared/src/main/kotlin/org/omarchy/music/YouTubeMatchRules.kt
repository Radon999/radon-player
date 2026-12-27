package org.omarchy.music

/** Which of YouTube Music's results are the song asked for: the same title, artist, kind of version and length. */
object YouTubeMatchRules {
    /** How surely c is t (0: it isn't). A video is an upload: its artist may be only in its name ("Artist - Song (Official Video)"),
     *  the channel being anyone's; and its length must be known when the song's is. */
    fun score(t: Track, c: Track, video: Boolean = false): Double {
        if (t.duration > 0 && c.duration > 0 && kotlin.math.abs(c.duration - t.duration) > 6) return 0.0
        if (video && t.duration > 0 && c.duration <= 0) return 0.0
        // The same version: a live take, remix or sped-up one only for a song that is one (a length that isn't known can't
        // tell them apart)
        if (CopyRules.versionWords(c.title) != CopyRules.versionWords(t.title)) return 0.0
        val lead = artistNames(listOf(t.artist.split(",")[0].trim()))
        fun artist(names: List<String>) = lead.flatMap { x -> artistNames(names).map { y -> similar(x, y) } }.maxOrNull() ?: 0.0
        fun of(title: String, names: List<String>): Double {
            val a = similar(cleanTitle(t.title), cleanTitle(title)); val b = artist(names)
            return if (a >= 0.75 && b >= 0.8) 0.6 * a + 0.4 * b else 0.0
        }
        // (nearly its name on another album is likelier another song: it comes after one that fits better)
        val plain = of(c.title, c.artist.split(",")).let { if (it > 0 && otherByAlbum(t, c)) it - 0.1 else it }
        if (!video) return plain
        val cut = Regex("\\s+[-–—|:]\\s+").find(c.title) ?: return plain
        return maxOf(plain, of(c.title.substring(cut.range.last + 1), listOf(c.title.substring(0, cut.range.first))))
    }

    /** The ones that are the song, the likeliest first. */
    fun best(t: Track, found: List<Track>, video: Boolean = false): List<Track> =
        found.map { it to score(t, it, video) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
}
