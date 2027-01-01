package org.omarchy.music

/** (1 Jan 2027, the owner's: Check these had no seek bar) Whether a song in a list is the one the screens show playing. */
object PlayingRules {
    /** [file] and [rowFile]: where each is kept on this device (blank: a stream). [remote]: it plays on the PC, which has a
     *  copy of its own, with an id and a file of its own: the song is known by its name, artist, album and length. Here two
     *  files of yours are two songs in a list (Duplicates), and a stream and your file of it are one. */
    fun same(playing: Track, row: Track, file: String, rowFile: String, remote: Boolean): Boolean {
        if (playing.id == row.id) return true
        if (!remote && file.isNotEmpty() && rowFile.isNotEmpty()) return file == rowFile
        return songKey(playing) == songKey(row) && StreamLibraryRules.fits(playing, row)
    }
}
