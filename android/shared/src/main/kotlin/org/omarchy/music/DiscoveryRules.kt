package org.omarchy.music

/** A discovery playlist is made of an artist's songs you haven't got. Which songs count as got is asked each time it
 *  is made. Pure. */
object DiscoveryRules {
    /** Only songs that aren't downloaded or among your files (a song in a playlist that you only stream still comes). */
    const val NOT_DOWNLOADED = "downloads"
    /** Songs you have nowhere: not downloaded, not among your files, and not in any of your playlists or favorites. */
    const val NOWHERE = "nowhere"

    /** The songs counted as got already (their keys): your own, and with [NOWHERE] the ones in your playlists and
     *  favorites too. */
    fun <K> got(own: Set<K>, inLists: Set<K>, which: String): Set<K> = if (which == NOWHERE) own + inLists else own

    fun finding(artist: String, which: String): String =
        if (which == NOWHERE) "Finding $artist's songs you don't have anywhere…" else "Finding $artist's songs you haven't downloaded…"

    fun made(listName: String, n: Int, artist: String, which: String): String = when {
        n > 0 -> "“$listName”: $n song${if (n != 1) "s" else ""} of $artist's " + (if (which == NOWHERE) "you don't have anywhere" else "you haven't downloaded")
        which == NOWHERE -> "Every song of $artist's the services list is downloaded or in one of your playlists already"
        else -> "You have every song of $artist's the services list"
    }
}
