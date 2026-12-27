package org.omarchy.music

/** Plays not in your music › Duplicates: which of your songs a counted song you haven't got may be (one you renamed,
 *  the same song on another album), always by the same artist, for you to say whether they are one. A
 *  version (live, remix, acoustic…) is never offered for the song itself, nor the song for its version. */
object StrayPlayRules {
    const val APART = "The same song, counted apart (another album or edition)"
    const val WRITTEN = "The same name, written another way"
    const val SIMILAR = "A similar name, by the same artist"

    /** One of your songs it may be ([at]: its place in the list given to [Index]) and why. */
    class Found(val at: Int, val why: String)

    /** Your songs (name, artist), made ready to look through. */
    class Index(names: List<Pair<String, String>>) {
        val keys = names.map { statsKey(it.first, it.second) }
        val loose = names.map { looseTitle(it.first) }
        val titles = names.map { it.first }
        val versions = names.map { CopyRules.versionWords(it.first) }
        val byLoose = names.indices.groupBy { loose[it] }
        val byArtist = names.indices.groupBy { keys[it].second }
    }

    /** Your songs the counted song (title, artist) may be, the surest first, at most [max]. */
    fun find(ix: Index, title: String, artist: String, max: Int = 4): List<Found> {
        val k = statsKey(title, artist); val l = looseTitle(title); val v = CopyRules.versionWords(title)
        val out = LinkedHashMap<Int, String>()
        val theirs = ix.byArtist[k.second].orEmpty()
        for (i in theirs) if (ix.keys[i] == k && ix.versions[i] == v) out.putIfAbsent(i, APART)
        // (only the same artist's: the same name under another artist is nearly always another song, rightly counted
        // for its own artist, and filled the list. The owner's rule, 5.3.29.)
        if (l.length >= 2) for (i in ix.byLoose[l].orEmpty()) if (ix.versions[i] == v && ix.keys[i].second == k.second && !apartByDash(ix.titles[i], title)) out.putIfAbsent(i, WRITTEN)
        for (i in theirs) if (ix.versions[i] == v && similar(l, ix.loose[i]) && !apartByDash(ix.titles[i], title)) out.putIfAbsent(i, SIMILAR)
        return out.entries.take(max).map { Found(it.key, it.value) }
    }

    /** Two names (letters only) close enough to be one song renamed: one holds the other (and is at most twice as
     *  long), or they differ by a letter or two (one in five). */
    fun similar(a: String, b: String): Boolean {
        if (a == b) return a.length >= 2
        if (a.length < 4 || b.length < 4) return false
        val (s, g) = if (a.length <= b.length) a to b else b to a
        if (s.length >= 5 && g.contains(s) && s.length * 2 >= g.length) return true
        if (s.length < 5 || g.length - s.length > 2) return false
        return distance(a, b) <= maxOf(1, s.length / 5)
    }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    /** What a merge writes down for one counted song (title, artist, album) that is your song (mine…): the song it
     *  counts as (null: the same name and artist already) and the album its plays go on (null: the same album, or
     *  either has none). A song's plays are its album's too (PlaysApart), so both are needed for the plays to carry. */
    fun merge(title: String, artist: String, album: String, mineTitle: String, mineArtist: String, mineAlbum: String): Pair<Pair<String, String>?, List<Pair<String, String>>> {
        val song = if (songPickKey(title, artist) == songPickKey(mineTitle, mineArtist)) null else songPickKey(title, artist) to "$mineTitle\u0000$mineArtist"
        val onto = ArrayList<Pair<String, String>>()
        if (album.isNotBlank() && mineAlbum.isNotBlank() && PlaysApart.albumKey(album) != PlaysApart.albumKey(mineAlbum)) {
            onto += albumPlayKey(title, artist, album) to mineAlbum
            // The row merged is every play on that album, whichever edition or spelling each play has it under
            // ("Posthumous", "Posthumous (Deluxe)"): the note by the album's own key carries them all. (Only the first
            // spelling's plays went over before, and the rest stayed in the list.)
            albumGroupKey(title, artist, album).let { if (it != albumPlayKey(title, artist, album)) onto += it to mineAlbum }
        }
        // Another name for your song (not only another album of the same name): every play under that name is your
        // song's from now on, whichever album a history puts it on, so the duplicate can't come back with a new play
        if (song != null && mineAlbum.isNotBlank()) onto += everyAlbumKey(title, artist) to mineAlbum
        return song to onto
    }

    /** Whether the notes already count your song's own name (mine: its [songPickKey]) as one of the names now being
     *  merged into it (strays). That happens when a song of yours once had the other name and was named back outside
     *  Edit tags: the old note says "this name is that one", the merge says the opposite, and the two together only
     *  swapped the plays, so the duplicate never left. The merge then takes the old note away. */
    fun circles(picks: Map<String, String>, mine: String, strays: Set<String>): Boolean {
        var k = mine
        repeat(6) {
            val v = picks[k]?.takeIf { it.isNotEmpty() } ?: return false
            k = v.split("\u0000").let { songPickKey(it[0], it.getOrElse(1) { "" }) }
            if (k in strays) return true
            if (k == mine) return false
        }
        return false
    }

    /** One of the names the plays of a row have in your histories ([plays] of them), with what the merges make of it
     *  now: whether it counts as your song's name ([named]) and the album its plays are put on ([toAlbum]). */
    class Raw(val title: String, val artist: String, val album: String, val plays: Int, val named: Boolean, val toAlbum: String)

    /** Why a row merged into your song (on mineAlbum) is still in Duplicates after the plays were added up again, in
     *  plain words. */
    fun whyStuck(raw: List<Raw>, mineAlbum: String): String {
        val head = "Merged before, and still here. "
        if (raw.isEmpty()) return head + "The app couldn't find these plays in your histories under any name it can follow, so the merge had nothing to move. It can't be merged; Hide puts it away."
        val target = PlaysApart.albumKey(mineAlbum)
        val noAlbum = raw.filter { it.album.isBlank() }
        val missed = raw.filter { it.album.isNotBlank() && (!it.named || (target.isNotEmpty() && PlaysApart.albumKey(it.toAlbum) != target)) }
        fun say(r: Raw) = "“${r.title} — ${r.artist}”" + (if (r.album.isNotBlank()) " on “${r.album}”" else "") + " (%,d)".format(r.plays)
        if (missed.isNotEmpty()) return head + "Your histories have these plays as " + missed.sortedByDescending { it.plays }.take(3).joinToString(", ") { say(it) } +
            (if (missed.size > 3) " and %,d more names".format(missed.size - 3) else "") +
            ", which the merge didn't reach. Merge it once more: it is now written down under each of those names too. If it is still here after that, it can't be merged."
        if (noAlbum.size == raw.size) return head + "These plays came with no album name (" + noAlbum.sortedByDescending { it.plays }.take(2).joinToString(", ") { say(it) } +
            "), and the app keeps them on the album the song is played most on. A merge has no album to move them from, so it can't be merged; Hide puts it away."
        return head + "The merge is written down and these plays are sent to “$mineAlbum”, but the song there isn't taking them" +
            " (your file is matched to another album or name than the one shown). It can't be merged for now; Hide puts it away."
    }

    /** The note for a song's plays on an album, by the album as plays are grouped ([PlaysApart.albumKey]: its editions one). */
    fun albumGroupKey(title: String, artist: String, album: String) = songPickKey(title, artist) + "|" + PlaysApart.albumKey(album)

    /** The note that puts a name's plays on one album whatever album they came with (see [merge]). */
    fun everyAlbumKey(title: String, artist: String) = songPickKey(title, artist) + "|*"
}
