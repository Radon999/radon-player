package org.omarchy.music

/** Deleting songs: the app's own downloads (deleted at once), and your own files (Android, or the PC's Recycle Bin,
 *  does it once you say yes). (9.0.3, the owner's) Only the file goes: the song stays in your playlists, your favorites
 *  and your library as a streaming song ([StreamInstead]), unless you said to take it out of them too (everywhere). The
 *  song playing is never deleted. [Music] keeps the names the screens call and hands on. */
object DeletingSongs {
    private fun toast(text: String) = Music.toast(text)

    /** A file of yours the app may ask to have deleted: its address, or null (not a file, one of the app's own
     *  downloads, or one that can't be changed). On the PC: a file of yours it may change (it goes to the Recycle Bin). */
    fun ownFile(t: Track): String? =
        t.file?.takeIf { t.isFile && !Music.lib.has(t.id) &&
            ((it.startsWith("content://media/") && sdkAtLeast(30)) || (!it.startsWith("content:") && FileTags.canWrite(it))) }

    fun deletable(t: Track) = Music.lib.has(t.id) || ownFile(t) != null

    /** Of tracks, the downloads to delete (their ids): the ones that are downloads (has), all but the song playing;
     *  and whether the playing one was among them (then it is said, and left). */
    fun downloadsToDelete(tracks: List<Track>, has: (String) -> Boolean, playing: String?): Pair<List<String>, Boolean> =
        tracks.filter { has(it.id) && it.id != playing }.map { it.id } to tracks.any { it.id == playing && has(it.id) }

    /** What deleting says at the end: n things of a kind ("download", "song"). */
    fun deletedText(n: Int, kind: String): String = "Deleted $n $kind${if (n != 1) "s" else ""}"

    /** Delete the downloads among tracks (the app's own files); your own files are deleted by Android (or the PC) once
     *  you say yes to it, then [filesDeleted]. A download is a service's song already: kept, it just streams again. */
    fun downloads(tracks: List<Track>, everywhere: Boolean = false) {
        val lib = Music.lib
        val (ids, playing) = downloadsToDelete(tracks, { lib.has(it) }, Music.current()?.id)
        if (playing) toast("The playing song is left as it is: skip it first")
        if (ids.isEmpty()) return
        val songs = ids.mapNotNull { lib.items[it]?.track()?.slim() }
        Music.bg({ ids.forEach { lib.remove(it) } }) { _, err ->
            toast(if (err != null) "Couldn't delete them: ${err.message}" else deletedText(ids.size, "download"))
            Music.savedVersion++; Music.musicVersion++
            val gone = songs.filter { !lib.has(it.id) }
            if (everywhere) outOfEverything(gone) else StreamLibrary.keep(gone)
            Music.bg({ Moods.adopt(); Unit })   // its moods go on to its stream
        }
    }

    /** Your own files (tracks) were deleted: out of your music; then out of the queue, your playlists, favorites and
     *  library too (everywhere), or the same song to stream in their place. */
    fun filesDeleted(tracks: List<Track>, everywhere: Boolean = false) {
        if (tracks.isEmpty()) return
        FolderCleanup.afterSongs(tracks)   // their folders, if no music is left in them
        val ids = tracks.map { it.id }.toSet()
        Music.local.files = Music.local.files.filter { it.id !in ids }
        YourFolders.deleted(tracks)
        Music.musicVersion++
        toast(deletedText(ids.size, "song"))
        if (everywhere) { outOfEverything(tracks); return }
        // another copy of the song on this device takes its place; else its stream does
        val copies = tracks.mapNotNull { t -> YourFolders.hereCopy(t)?.takeIf { it.id !in ids }?.let { t.id to it } }.toMap()
        YourFolders.relink(copies)
        if (copies.isNotEmpty()) Music.bg({ copies.forEach { (old, new) -> Music.plays.merge(setOf(old), new.slim()) } })
        StreamInstead.of(tracks.filter { it.id !in copies })
    }

    /** Deleted songs out of the queue, your playlists, your favorites and your library. One you have another copy of
     *  here: only the deleted copy. */
    private fun outOfEverything(tracks: List<Track>) {
        val ids = tracks.mapTo(HashSet()) { it.id }
        Music.unqueueMany(Music.queue.indices.filter { Music.queue[it].id in ids })
        StreamLibrary.takeOut(tracks)
    }
}
