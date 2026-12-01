package org.omarchy.music

/** Which of an artist's songs are meant (the dropdown on the Artists tab and on an artist's page, one choice for both):
 *  "all" everything (streaming and yours), "mine" only your music (your downloads and files), "stream" only streaming
 *  (songs of theirs that aren't your music). Pure. */
object ArtistFromRules {
    const val ALL = "all"
    const val MINE = "mine"
    const val STREAM = "stream"
    val NAMES = linkedMapOf(ALL to "Everything (streaming and yours)", MINE to "Only my music (downloaded and local)",
        STREAM to "Only streaming (not my music)")

    /** The choice as kept (nothing kept, or something else: everything). */
    fun of(kept: String): String = kept.takeIf { it in NAMES } ?: ALL

    /** Whether a song belongs with the choice. yours: it's on this device (a file of yours, or a download). */
    fun keeps(from: String, yours: Boolean): Boolean = when (from) { MINE -> yours; STREAM -> !yours; else -> true }

    /** What's said when artists are selected, so it's plain which songs go to a playlist or the queue. */
    fun selecting(from: String): String = when (from) {
        MINE -> "Selecting only your own songs of each artist"
        STREAM -> "Selecting only streaming songs of each artist (none of your own)"
        else -> "Selecting every song of each artist: yours and streaming ones"
    }
}
