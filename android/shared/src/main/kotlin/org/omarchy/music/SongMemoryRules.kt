package org.omarchy.music

/** What the app remembers of a song for when it is downloaded again (9.0.5, the owner's: "when re-downloading the song, it
 *  will remember. That way you don't lose your plays"): the tags changed by hand, and the album it was on when it was
 *  deleted. A line a song in one switch, so both devices' are kept by a sync, and a backup has them. */
object SongMemoryRules {
    const val PREF = "song_memory"
    const val MAX = 1500
    /** The tags kept when they were changed by hand (its mood and lyrics have ways of their own). */
    val TAGS = listOf("title", "artist", "album", "albumartist", "genre", "date", "tracknumber", "discnumber")

    /** A song by its name as it was last here, the album it was on, its length, every id a service gave it ([ids]), and
     *  the tags changed by hand (set), each as it was left. at: when it was noted (seconds). */
    data class Known(val title: String, val artist: String, val album: String, val secs: Int = 0, val ids: List<String> = emptyList(),
                     val set: Map<String, String> = emptyMap(), val at: Long = 0) {
        val key get() = songPickKey(title, artist)
    }

    /** A song's ids as they are kept: its own, its Tidal number and its recording's code. */
    fun ids(id: String, tidal: Long?, isrc: String?): List<String> =
        listOfNotNull(id.takeIf { it.isNotBlank() }, tidal?.takeIf { it > 0 }?.let { "td:$it" }, isrc?.takeIf { it.isNotBlank() }?.let { "isrc:" + it.uppercase() })

    private fun clean(s: String) = s.replace(Regex("[\\t\\n\\r\\u001F]+"), " ").trim()
    private fun line(k: Known) = (listOf(k.at.toString(), k.secs.toString(), k.ids.joinToString(" ") { clean(it).replace(" ", "") }, clean(k.title), clean(k.artist), clean(k.album)) +
        k.set.map { (t, v) -> t + "=" + clean(v) }).joinToString("\t")

    fun parse(text: String): List<Known> {
        val all = text.lines().mapNotNull { l ->
            val p = l.split('\t'); if (p.size < 6 || p[3].isBlank()) return@mapNotNull null
            Known(p[3], p[4], p[5], p[1].toIntOrNull() ?: 0, p[2].split(' ').filter { it.isNotEmpty() },
                p.drop(6).mapNotNull { x -> x.indexOf('=').takeIf { it > 0 }?.let { x.substring(0, it) to x.substring(it + 1) } }.filter { it.first in TAGS }.toMap(), p[0].toLongOrNull() ?: 0)
        }
        // (two devices each noted the same song: the later note)
        val out = ArrayList<Known>()
        for (k in all.sortedByDescending { it.at }) if (out.none { same(it, k) }) out += k
        return out.asReversed()
    }
    fun write(all: List<Known>): String = all.takeLast(MAX).joinToString("\n") { line(it) }

    private fun near(a: Int, b: Int) = a <= 0 || b <= 0 || kotlin.math.abs(a - b) <= 4
    /** The same song: an id in common, or the same name on the same album; never two songs of clearly different lengths. */
    private fun same(a: Known, b: Known) = near(a.secs, b.secs) &&
        (a.ids.any { it in b.ids } || (a.key == b.key && PlaysApart.albumKey(a.album) == PlaysApart.albumKey(b.album)))

    /** new noted: over what was noted of the same song (was: how it was named before), its earlier changes kept. */
    fun add(all: List<Known>, new: Known, was: Known = new): List<Known> {
        val old = all.filter { same(it, was) || same(it, new) }
        val set = LinkedHashMap<String, String>()
        old.forEach { set += it.set }; set += new.set
        return (all - old.toSet()) + new.copy(set = set, secs = if (new.secs > 0) new.secs else old.lastOrNull()?.secs ?: 0,
            ids = (new.ids + old.flatMap { it.ids }.asReversed()).distinct().take(8))
    }

    /** What is remembered of a song by its ids, or by any of its names ([names]: title to artist, as services have it and
     *  as it counts for you): null when nothing is, or when it can't be told which of two songs of one name it is. */
    fun find(all: List<Known>, ids: List<String>, names: List<Pair<String, String>>, album: String, secs: Double): Known? {
        val s = Math.round(secs).toInt()
        all.lastOrNull { k -> k.ids.any { it in ids } && near(k.secs, s) }?.let { return it }
        val keys = names.filter { it.first.isNotBlank() && it.second.isNotBlank() }.map { songPickKey(it.first, it.second) to versions(it.first) }.toSet()
        // (by its name only with a length to tell it by: a live take or a remix is another recording)
        val fit = all.filter { k -> k.secs > 0 && s > 0 && near(k.secs, s) && (k.key to versions(k.title)) in keys }
        if (fit.size < 2) return fit.firstOrNull()
        val a = PlaysApart.albumKey(album)
        return fit.singleOrNull { PlaysApart.albumKey(it.album) == a }
    }
    private fun versions(title: String): Set<String> = SONG_VERSION.findAll(title).map { it.value.lowercase() }.toSet()

    /** The tags to put into a file just downloaded: file is what it came with. known: what is remembered of it (null:
     *  nothing); counts: the song your plays under its name count for ("This is a song of mine", or a song renamed), whose
     *  artist it is given when the title is the same (null: none). */
    fun changes(file: Map<String, String>, known: Known?, counts: Pair<String, String>?): Map<String, String> {
        val want = LinkedHashMap<String, String>()
        if (counts != null && counts.second.isNotBlank() && norm(cleanTitle(counts.first)) == norm(cleanTitle(file["title"].orEmpty()))) want["artist"] = counts.second
        known?.set?.let { want += it }
        return want.filter { (k, v) -> v.isNotBlank() && v != file[k].orEmpty() }
    }

    fun told(title: String, artist: String, album: String) = "“$title” is as you had it: $artist" + if (album.isBlank()) "" else " · $album"

    /** The names a song's plays came under that nothing says are its (they were found by its name and length, which goes
     *  with the song when it is deleted): written down as it, so they come back to it. played: every name in your histories;
     *  counted: the names the last count has a song of its own under; noted: the names a note is kept for already. */
    fun lostNames(title: String, artist: String, played: Collection<Pair<String, String>>, counted: Set<Pair<String, String>>, noted: Set<String>): Map<String, String> {
        if (artist.isBlank() || title.isBlank()) return emptyMap()
        val own = statsKey(title, artist); val v = versions(title)
        return played.filter { (t, a) -> a.isNotBlank() && statsKey(t, a).let { it.first == own.first && it != own && it !in counted } && versions(t) == v && songPickKey(t, a) !in noted }
            .associate { (t, a) -> songPickKey(t, a) to "$title\u0000$artist" }
    }
}
