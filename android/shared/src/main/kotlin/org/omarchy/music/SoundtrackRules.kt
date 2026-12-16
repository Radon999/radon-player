package org.omarchy.music

/** Soundtracks (the Music menu's tab): a game's, a film's or a show's. An album is one when its name says so
 *  ("soundtrack" anywhere in it, or "OST" as a word of its own), or when you marked it one; never when you said it
 *  isn't (an album only named like one). */
object SoundtrackRules {
    private val OST = Regex("(?i)(?<![\\p{L}\\p{N}])o\\.?s\\.?t\\.?(?![\\p{L}\\p{N}])")

    /** Whether the album's name says it's a soundtrack. */
    fun named(title: String): Boolean = title.contains("soundtrack", ignoreCase = true) || OST.containsMatchIn(title)

    /** An album's key for your marks: its name and its lead artist, tidied (one album whatever its capitals). */
    fun key(title: String, artist: String): String = norm(title) + "\u0000" + norm(artist)

    fun isSoundtrack(title: String, artist: String, marked: Collection<String>, not: Collection<String>): Boolean {
        val k = key(title, artist)
        return k !in not && (k in marked || named(title))
    }

    /** The two lists after you mark an album ([on]) or say it isn't one: (marked, not). Marking one whose name says it
     *  already only takes it off "not"; saying one isn't, that you had marked, only takes the mark off. */
    fun mark(title: String, artist: String, on: Boolean, marked: List<String>, not: List<String>): Pair<List<String>, List<String>> {
        val k = key(title, artist)
        return if (on) (if (named(title)) marked - k else (marked - k) + k) to (not - k)
        else (marked - k) to (if (named(title)) (not - k) + k else not - k)
    }

    // (8.4.13, the owner's) Songs marked one by one (a song's options, one song or several picked): a song from a game's
    // or a film's soundtrack that sits in its own artist's folder and album (Infotain Me, from LittleBigPlanet). Kept
    // by its title and lead artist, tidied (statsKey), so the phone and the PC know it whatever their files are called.

    /** A song's key for the songs you marked. */
    fun songKey(title: String, artist: String): String = statsKey(title, artist).let { it.first + "\u0000" + it.second }

    /** The marked songs after marking these keys ([on]) or taking their marks off; each key once, in the order marked. */
    fun markSongs(keys: Collection<String>, on: Boolean, marked: List<String>): List<String> =
        if (on) (marked + keys).distinct() else marked - keys.toSet()

    /** What the song options say: "Not a soundtrack" when every song picked is marked one by one, else "Mark as …". */
    fun songLabel(count: Int, allMarked: Boolean): String =
        if (allMarked) (if (count == 1) "Not a soundtrack" else "Not soundtracks") else (if (count == 1) "Mark as a soundtrack" else "Mark as soundtracks")
}
