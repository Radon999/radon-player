package org.omarchy.music

import kotlinx.serialization.Serializable

/** What the read of your music keeps of a song file besides its title, artist and album: its album's artist (the
 *  tag that makes a compilation one album), and its number and disc on the album. */
@Serializable
data class SongExtra(val albumArtist: String = "", val track: Int = 0, val disc: Int = 0)

/** Pure: how those are read and used. */
object SongExtraRules {
    /** "3", "03/12", " 3 " -> 3; nothing readable -> 0. */
    fun number(text: String?): Int = text?.trim()?.substringBefore('/')?.trim()?.toIntOrNull()?.takeIf { it in 1..9998 } ?: 0

    /** Android's one number for both (disc × 1000 + track): (track, disc). */
    fun fromAndroid(n: Int): Pair<Int, Int> = if (n <= 0) 0 to 0 else (n % 1000) to (n / 1000)

    /** Whose album a song is on: its album's artist when its file names one, else its own lead artist. An album whose
     *  songs are by different artists (a compilation, a soundtrack) is one album under its album artist. */
    fun albumOwner(albumArtist: String?, artist: String): String =
        albumArtist?.trim()?.takeIf { it.isNotEmpty() } ?: artist.split(",")[0].trim()

    /** The same, knowing who the album's songs are by (each owner and how many of its songs): a song whose file names no
     *  album artist, credited to two ("A feat. B", "B & A", "A x B"), is on the album of the one of them most of the album
     *  is by, not on an album of its own with just that song. */
    fun albumOwner(albumArtist: String?, artist: String, owners: List<Pair<String, Int>>): String {
        val own = albumOwner(albumArtist, artist)
        if (!albumArtist.isNullOrBlank() || owners.isEmpty()) return own
        val me = norm(own)
        val mine = owners.firstOrNull { norm(it.first) == me }?.second ?: 0
        return owners.filter { it.second >= mine && norm(it.first) != me && creditNames(artist, it.first) }.maxByOrNull { it.second }?.first ?: own
    }
}
