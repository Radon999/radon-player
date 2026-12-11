package org.omarchy.music

/** A streaming service's search: the same song listed several times (the single and the album, the explicit and the
 *  clean one, two qualities). The ones that differ in nothing you could tell are shown once; the ones that do differ
 *  each say how. Quality never sets two apart (the owner's rule: what plays is the quality chosen in Settings, so a
 *  song isn't listed once per quality): of listings that differ only in that, the best one is kept, so the setting
 *  can have what it asks for. Your own songs aren't touched: every copy of yours is listed. */
object SearchVersionRules {
    /** What a service says of a song beyond its tags: explicit or clean (null: not said), and its quality in words ("": not said). */
    data class Fact(val explicit: Boolean? = null, val quality: String = "")

    /** The quality a service names, in words. */
    fun quality(tidal: String?): String = when (tidal?.uppercase()) {
        "HI_RES_LOSSLESS", "HI_RES" -> "Hi-res"; "LOSSLESS" -> "Lossless"; "HIGH", "LOW" -> "AAC"; else -> "" }

    private fun same(a: Track, b: Track) = songPickKey(a.title, a.artist) == songPickKey(b.title, b.artist) &&
        (a.duration <= 0 || b.duration <= 0 || kotlin.math.abs(a.duration - b.duration) <= 2.0)

    private fun rank(quality: String) = when (quality) { "Hi-res" -> 3; "Lossless" -> 2; "AAC" -> 1; else -> 0 }

    /** The songs with each set of look-alikes cut down to the ones that differ (of each, the best quality kept, the
     *  first of those), and what to say on each of those that are left more than once: its album when the albums
     *  differ, Explicit or Clean when that does. */
    fun tidy(songs: List<Track>, fact: (Track) -> Fact?): Pair<List<Track>, Map<String, String>> {
        val groups = ArrayList<MutableList<Track>>()
        for (t in songs) (groups.firstOrNull { same(it[0], t) } ?: ArrayList<Track>().also { groups += it }) += t
        val drop = HashSet<String>(); val notes = HashMap<String, String>()
        for (g in groups) {
            if (g.size < 2) continue
            fun album(t: Track) = PlaysApart.albumKey(t.album)
            fun f(t: Track) = fact(t) ?: Fact()
            val kept = g.groupBy { album(it) to f(it).explicit }.values.map { same -> same.maxByOrNull { rank(f(it).quality) }!! }
            g.filter { t -> kept.none { it === t } }.forEach { drop += it.id }
            if (kept.size < 2) continue
            val albums = kept.map { album(it) }.distinct().size > 1
            val explicit = kept.map { f(it).explicit }.distinct().size > 1
            for (t in kept) notes[t.id] = listOfNotNull(
                when (f(t).explicit) { true -> "Explicit"; false -> "Clean"; null -> null }.takeIf { explicit },
                t.album.takeIf { albums && it.isNotBlank() }?.let { "on $it" }).joinToString(" · ")
        }
        return songs.filter { it.id !in drop } to notes.filterValues { it.isNotEmpty() }
    }
}
