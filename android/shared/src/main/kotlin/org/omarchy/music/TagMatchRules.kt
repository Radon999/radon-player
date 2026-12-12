package org.omarchy.music

/** Tags & covers match: which of the main device's songs a song here goes by, and what is said of the ones left as
 *  they were. */
object TagMatchRules {
    /** One of the main device's songs that fits a song here: its file's name and its album, tidied. */
    data class Theirs(val name: String, val album: String)

    private fun tidy(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")

    /** A song here that several of the main device's songs fit (it has the song on two albums, twice in a folder):
     *  the one it goes by, always the same one, so it isn't changed to one and then back to the other. The one with
     *  the same file name, else the one already on the same album, else the first. -1: none. */
    fun pick(theirs: List<Theirs>, hereName: String, hereAlbum: String): Int {
        if (theirs.isEmpty()) return -1
        theirs.indexOfFirst { it.name.isNotBlank() && it.name == hereName }.let { if (it >= 0) return it }
        theirs.indexOfFirst { it.album.isNotBlank() && tidy(it.album) == tidy(hereAlbum) }.let { if (it >= 0) return it }
        return 0
    }

    /** The changes you made here that still hold the main device's tags off this device's copy: the ones that haven't
     *  gone to it yet. One that has gone across holds nothing off any more, taken there or not (a change the main
     *  device could never make to its copy kept this device's copy different for good). */
    fun waiting(pending: List<TagChange>, sent: Set<String>): List<TagChange> = pending.filter { it.id !in sent }
}
