package org.omarchy.music

/** What a song's album artist says about whose song it is (9.1.1, the owner's: three songs set to Atoms for Peace stayed
 *  among Thom Yorke's, whom their files still named as the album artist). The song's own artist comes first. */
object AlbumArtistRules {
    /** Whether the song is somebody else's than its album artist: it names an artist, and not them under another
     *  spelling or a longer name ("Forrest" on Forrest Frank's album is theirs, [SameArtist.alias]). */
    fun someoneElses(artist: String, albumArtist: String): Boolean = !noArtistNamed(artist) && !SameArtist.alias(artist, albumArtist)

    /** The album artist to write along when a song's artist is changed by hand from old to new and the album artist was
     *  left alone: the new artist (the first, of several) when it said the old one, null when it stays as it is. */
    fun follow(old: String, albumArtist: String, new: String): String? {
        if (albumArtist.isBlank() || noArtistNamed(old) || noArtistNamed(new)) return null
        val was = norm(albumArtist)
        if (was != norm(old) && was != norm(creditPieces(old).firstOrNull().orEmpty())) return null
        if (creditNames(new, albumArtist)) return null
        return if (creditsSeveral(new)) creditPieces(new).firstOrNull() else new.trim()
    }
}
