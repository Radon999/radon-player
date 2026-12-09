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
}
