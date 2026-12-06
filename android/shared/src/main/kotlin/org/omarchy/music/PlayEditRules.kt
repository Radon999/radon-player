package org.omarchy.music

/** Edit plays… (one song's options): a song's play count put right by hand, for plays nothing here counted: the song
 *  heard in another app or somewhere Last.fm didn't follow, or a song separated before the new song could be given the
 *  plays. Kept as what is added to (or taken off) the plays counted, a line a song, so plays counted later still
 *  count on top; a setting, so it goes across with Sync. All time only: plays added by hand have no dates. */
object PlayEditRules {
    const val PREF = "play_edits"

    /** What the screen says before anything is changed. */
    const val NOTE = "This is only for plays the app couldn't count: you listened to the song in another app or somewhere else and Last.fm " +
        "didn't track it, or you separated the song before Separate could bring its plays along."
    const val HONEST = "Please don't make plays up. There is no point: your statistics are only worth keeping while they are true, " +
        "and cheating your own stats is no fun."

    data class Edit(val artist: String, val title: String, val album: String, val delta: Int)

    private fun tidy(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    fun write(list: List<Edit>) = list.joinToString("\n") { listOf(tidy(it.artist), tidy(it.title), tidy(it.album), it.delta.toString()).joinToString("\t") }
    /** (one line a song: of two for one song, after a sync of both devices' edits, the last is the one) */
    fun parse(text: String): List<Edit> {
        val out = LinkedHashMap<Triple<String, String, String>, Edit>()
        for (l in text.lines()) {
            val f = l.split('\t'); val d = f.getOrNull(3)?.toIntOrNull() ?: continue
            if (f[1].isBlank() || d == 0) continue
            val k = same(f[0], f[1], f[2]); out.remove(k); out[k] = Edit(f[0], f[1], f[2], d)
        }
        return out.values.toList()
    }
    private fun same(artist: String, title: String, album: String) = statsKey(title, artist).let { Triple(it.first, it.second, PlaysApart.albumKey(album)) }

    /** What is added for this song now (0: nothing). */
    fun deltaOf(list: List<Edit>, artist: String, title: String, album: String): Int =
        same(artist, title, album).let { k -> list.lastOrNull { same(it.artist, it.title, it.album) == k }?.delta ?: 0 }

    /** The list with the song's plays made [want], when it shows [shown] now (its edit, if it has one, included). */
    fun set(list: List<Edit>, artist: String, title: String, album: String, shown: Int, want: Int): List<Edit> {
        val k = same(artist, title, album)
        val counted = shown - deltaOf(list, artist, title, album)   // what the app counted itself
        val delta = want.coerceAtLeast(0) - counted
        val rest = list.filter { same(it.artist, it.title, it.album) != k }
        return if (delta == 0) rest else rest + Edit(artist, title, album, delta)
    }

    /** The number typed, or null when it isn't one that can be used. */
    fun typed(text: String): Int? = text.trim().replace(",", "").replace(" ", "").toIntOrNull()?.takeIf { it in 0..1_000_000 }

    /** What the screen says under the box. */
    fun summary(shown: Int, want: Int?, delta: Int): String = when {
        want == null -> "Type how many times you have played it in all"
        want == shown -> if (delta != 0) "%,d now, %s of them by hand".format(shown, signed(delta)) else "%,d now: nothing changes".format(shown)
        else -> "%,d → %,d (%s)".format(shown, want, signed(want - shown))
    }
    private fun signed(n: Int) = (if (n > 0) "+" else "−") + "%,d".format(kotlin.math.abs(n))

    fun doneText(title: String, want: Int) = "“$title”: %,d play%s now".format(want, if (want != 1) "s" else "")
}
