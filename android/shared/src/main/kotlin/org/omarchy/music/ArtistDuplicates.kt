package org.omarchy.music

/**
 * Duplicates on an artist's page (8.4.48, the owner's: "I only want to show the Genius ones if they aren't on the app…
 * If there's a deluxe edition of the album, just hide the regular version of it"). Which releases are left out until
 * Duplicates is pressed:
 *  - one only Genius lists, when the page already has that release under a name close enough (the same words once the
 *    artist's name and words like Live, Single, Series are set aside, or one name's words all in the other's, and
 *    not years apart): "Warped Tour Bootleg Series: Avenged Sevenfold (Live)" is "Warped Tour Bootleg Single";
 *  - the regular one, when the same release (same kind) is there as a deluxe, expanded, complete… edition;
 *  - the same release listed twice with nothing between them (the first is kept: yours first, then the service's).
 */
object ArtistDuplicates {
    data class Release(val title: String, val sub: String = "", val kind: String = "album", val genius: Boolean = false, val yours: Boolean = false)

    private val BIGGER = Regex("""\b(deluxe|expanded|complete|special|anniversary|extended|super|collector'?s?|platinum|tour edition|bonus)\b""", RegexOption.IGNORE_CASE)
    private val LOOSE = setOf("the", "a", "an", "of", "and", "live", "single", "singles", "ep", "series", "edition", "version",
        "deluxe", "expanded", "remastered", "remaster", "explicit", "clean", "feat", "ft", "featuring", "vol", "volume", "part", "pt", "in", "on", "at")

    fun year(sub: String): Int? = Regex("""\b(19|20)\d\d\b""").find(sub)?.value?.toInt()

    /** A name's words, set aside what doesn't tell two releases apart (and the artist's own name). */
    fun words(title: String, artist: String = ""): Set<String> {
        val skip = norm(artist).split(" ").filter { it.isNotEmpty() }.toSet()
        return norm(title.replace("&", " and ")).split(" ")
            .map { if (it.length > 4 && it.endsWith("s")) it.dropLast(1) else it }
            .filter { it.isNotEmpty() && it !in LOOSE && it !in skip }.toSet()
    }

    /** Whether a Genius release is one the page already has. */
    fun sameRelease(genius: Release, other: Release, artist: String = ""): Boolean {
        if (albumBase(genius.title).let { it.isNotEmpty() && it == albumBase(other.title) }) return true
        val y1 = year(genius.sub); val y2 = year(other.sub)
        if (y1 != null && y2 != null && kotlin.math.abs(y1 - y2) > 1) return false
        val a = words(genius.title, artist); val b = words(other.title, artist)
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        val (small, big) = if (a.size <= b.size) a to b else b to a
        return small.size >= 2 && big.containsAll(small)
    }

    /** The places (in the list given) of the releases that are duplicates. */
    fun hidden(list: List<Release>, artist: String = ""): Set<Int> {
        val out = HashSet<Int>()
        // the regular edition when a bigger one of the same release (and kind) is there; the same one twice
        list.indices.filter { !list[it].genius }.groupBy { albumBase(list[it].title) to list[it].kind }.forEach { (key, idx) ->
            if (key.first.isEmpty() || idx.size < 2) return@forEach
            val big = idx.filter { BIGGER.containsMatchIn(list[it].title) }
            if (big.isNotEmpty()) {
                out += idx - big.toSet()
                // two bigger ones of the same name: one is enough
                big.groupBy { norm(list[it].title) }.values.forEach { same -> out += same.sortedBy { if (list[it].yours) 0 else 1 }.drop(1) }
            } else idx.groupBy { norm(list[it].title) }.values.forEach { same -> out += same.sortedBy { if (list[it].yours) 0 else 1 }.drop(1) }
        }
        // a Genius one the page has under another name (or one Genius lists twice)
        val kept = list.indices.filter { !list[it].genius }
        val geniusSeen = ArrayList<Int>()
        for (g in list.indices.filter { list[it].genius }) {
            if (kept.any { sameRelease(list[g], list[it], artist) } || geniusSeen.any { sameRelease(list[g], list[it], artist) }) out += g
            else geniusSeen += g
        }
        return out
    }
}
