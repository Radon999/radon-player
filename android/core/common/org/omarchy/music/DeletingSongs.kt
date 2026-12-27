package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.omarchy.music.DeleteLaterRules as Later

/** Deleting songs: the app's own downloads (deleted at once), and your own files (Android, or the PC's Recycle Bin,
 *  does it once you say yes). (9.0.3, the owner's) Only the file goes: the song stays in your playlists, your favorites
 *  and your library as a streaming song ([StreamInstead]), unless you said to take it out of them too (everywhere). The
 *  song playing is deleted once you've switched to another ([later]). [Music] keeps the names the screens call and hands on. */
object DeletingSongs {
    private fun toast(text: String) = Music.toast(text)

    /** A file of yours the app may ask to have deleted: its address, or null (not a file, one of the app's own
     *  downloads, or one that can't be changed). On the PC: a file of yours it may change (it goes to the Recycle Bin). */
    fun ownFile(t: Track): String? =
        t.file?.takeIf { t.isFile && !Music.lib.has(t.id) &&
            ((it.startsWith("content://media/") && sdkAtLeast(30)) || (!it.startsWith("content:") && FileTags.canWrite(it))) }

    fun deletable(t: Track) = Music.lib.has(t.id) || ownFile(t) != null

    /** Of tracks, the downloads to delete (their ids): the ones that are downloads (has), all but the song playing;
     *  and whether the playing one was among them (then it waits: [later]). */
    fun downloadsToDelete(tracks: List<Track>, has: (String) -> Boolean, playing: String?): Pair<List<String>, Boolean> =
        tracks.filter { has(it.id) && it.id != playing }.map { it.id } to tracks.any { it.id == playing && has(it.id) }

    /** What deleting says at the end: n things of a kind ("download", "song"). */
    fun deletedText(n: Int, kind: String): String = "Deleted $n $kind${if (n != 1) "s" else ""}"

    /** Delete the downloads among tracks (the app's own files); your own files are deleted by Android (or the PC) once
     *  you say yes to it, then [filesDeleted]. A download is a service's song already: kept, it just streams again. */
    fun downloads(tracks: List<Track>, everywhere: Boolean = false, note: Boolean = false) {   // note: a notification says it's done
        val lib = Music.lib
        val (ids, playing) = downloadsToDelete(tracks, { lib.has(it) }, Music.current()?.id)
        if (playing) tracks.first { it.id == Music.current()?.id }.let { later(it, everywhere) }
        if (ids.isEmpty()) return
        val songs = ids.mapNotNull { lib.items[it]?.track()?.slim() }
        val files = ids.associateWith { lib.items[it]?.file.orEmpty() }
        SongMemory.deleting(songs)
        Music.bg({ ids.forEach { lib.remove(it) }; if (note) ids.filter { files[it]!!.isNotEmpty() && Music.ctx.uriExists(files[it]!!) } else emptyList() }) { left, err ->
            toast(if (err != null) "Couldn't delete them: ${err.message}" else deletedText(ids.size, "download"))
            Music.savedVersion++; Music.musicVersion++
            val gone = songs.filter { !lib.has(it.id) }
            if (everywhere) outOfEverything(gone) else StreamLibrary.keep(gone)
            Music.bg({ Moods.adopt(); Unit })   // its moods go on to its stream
            if (note) {
                val still = songs.filter { lib.has(it.id) || it.id in left.orEmpty() }
                sayGone(songs - still.toSet()); sayLeft(still)
            }
        }
    }

    /** Your own files (tracks) were deleted: out of your music; then out of the queue, your playlists, favorites and
     *  library too (everywhere), or the same song to stream in their place. */
    fun filesDeleted(tracks: List<Track>, everywhere: Boolean = false) {
        if (tracks.isEmpty()) return
        SongMemory.deleting(tracks)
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

    /** (9.0.5, the owner's: "just like when saving a lyrics card, I'd like it to give me a notification that confirms when
     *  the song gets deleted") Songs that waited for you to switch are really gone now (or couldn't be). */
    private fun sayGone(songs: List<Track>) { if (songs.isNotEmpty()) Later.goneNote(songs.map { it.title }, device).let { (a, b) -> SongNotes.say(a, b) } }
    private fun sayLeft(songs: List<Track>) { if (songs.isNotEmpty()) Later.leftNote(songs.map { it.title }, device).let { (a, b) -> SongNotes.say(a, b) } }
    private val device get() = if (platformName == "android") "phone" else "PC"

    /** (9.0.5) The other device asked for these songs of this one's to be deleted (Other device's songs › Delete from…): a
     *  download or a file of yours, as if deleted here. What became of each, by its id: [SongDeleteRules]. */
    suspend fun fromAfar(items: List<Pair<Track, Boolean>>): Map<String, String> = withContext(Dispatchers.Main) {
        val out = HashMap<String, String>(); val gone = ArrayList<Pair<Track, Boolean>>(); val ask = ArrayList<Pair<Track, Boolean>>()
        for ((t, all) in items) {
            if (Music.current()?.id == t.id) { later(t, all); out[t.id] = SongDeleteRules.WAITING; continue }
            if (Music.lib.has(t.id)) {
                val e = Music.lib.items[t.id]; val f = e?.file.orEmpty(); val song = e?.track()?.slim() ?: t.slim()
                SongMemory.deleting(listOf(song))
                val still = withContext(Dispatchers.IO) { runCatching { Music.lib.remove(t.id) }; f.isNotEmpty() && Music.ctx.uriExists(f) }
                if (all) outOfEverything(listOf(song)) else StreamLibrary.keep(listOf(song))
                out[t.id] = if (still) "its file couldn't be deleted there" else SongDeleteRules.GONE
                Music.savedVersion++; Music.musicVersion++
                continue
            }
            val f = ownFile(t)
            if (f == null) { out[t.id] = "that file can't be changed there"; continue }
            if (onlyAsked()) { ask += t to all; out[t.id] = SongDeleteRules.WAITING; continue }   // Android asks on this phone
            val ok = withContext(Dispatchers.IO) { runCatching { removeOwnFile(Music.ctx, f) }.getOrDefault(false) }
            if (ok) gone += t to all
            out[t.id] = if (ok) SongDeleteRules.GONE else "its file couldn't be deleted there"
        }
        gone.groupBy { it.second }.forEach { (all, l) -> filesDeleted(l.map { it.first }, all) }
        if (ask.isNotEmpty()) { ask.forEach { (t, all) -> save(Later.add(waiting(), Later.Item(t.slim(), all))) }; switched() }
        Music.bg({ Moods.adopt(); Unit })
        out
    }

    // ---- the song playing: once you've switched to another ----
    private fun waiting() = Later.parse(Prefs.text(Later.PREF))
    private fun save(items: List<Later.Item>) = Prefs.setText(Later.PREF, Later.write(items))
    private fun forget(items: List<Later.Item>) = save(Later.without(waiting(), items.mapTo(HashSet()) { it.track.id }))

    /** t is playing: it is deleted (a download, or a file of yours) as soon as another song is on. */
    fun later(t: Track, everywhere: Boolean) {
        save(Later.add(waiting(), Later.Item(t.slim(), everywhere)))
        Music.offers.trySend(Triple(Later.said(t.title), "Keep it") { keep(t.id) })
    }
    /** …you'd rather keep it. */
    fun keep(id: String) {
        val t = waiting().firstOrNull { it.track.id == id }?.track ?: return
        save(Later.without(waiting(), setOf(id)))
        toast("“${t.title}” is kept")
    }
    fun isWaiting(id: String) = waiting().any { it.track.id == id }

    /** The rest of what waits for a song to stop playing (Duplicates' Remove, Replace's old version), until the app closes. */
    private val afterPlaying = LinkedHashMap<String, () -> Unit>()
    /** (the main thread) work, once the song id isn't the one playing. */
    fun whenSwitched(id: String, work: () -> Unit) { afterPlaying[id] = work }

    private var looking = false
    /** (the main thread) Another song is on, or your folders were read (the app's start): what waited is deleted, once the
     *  player has let its file go (a crossfade's ending still plays from it). */
    fun switched() {
        if (looking || (afterPlaying.isEmpty() && Prefs.text(Later.PREF).isBlank())) return
        looking = true
        Music.scope.launch(Dispatchers.Main) {
            try {
                delay(2500)
                var waited = 0
                while (PlaybackCore.tailSounding && waited++ < 60) delay(1000)
            } finally { looking = false }
            deleteWaiting()
        }
    }

    private suspend fun deleteWaiting() {
        if (Remote.active) return   // the phone as the PC's remote: when this device plays again
        val playing = Music.current()?.id
        afterPlaying.keys.filter { it != playing }.mapNotNull { afterPlaying.remove(it) }.forEach { work -> runCatching(work).onFailure { Crashes.caught(it) } }
        val ready = Later.ready(waiting(), playing)
        if (ready.isEmpty()) return
        val (saved, others) = ready.partition { Music.lib.has(it.track.id) }
        forget(saved)
        saved.groupBy { it.everywhere }.forEach { (all, l) -> downloads(l.map { it.track }, all, note = true) }
        val (files, none) = others.partition { ownFile(it.track) != null }
        forget(none)   // gone already, or not the app's to delete
        if (files.isEmpty()) return
        val gone = ArrayList<Later.Item>()
        for (turn in 1..3) {   // (Windows: a file still being let go)
            for (i in files) if (i !in gone && Music.current()?.id != i.track.id &&
                withContext(Dispatchers.IO) { runCatching { removeOwnFile(Music.ctx, i.track.file!!) }.getOrDefault(false) }) gone += i
            if (gone.size == files.size || onlyAsked()) break
            delay(4000)
        }
        forget(gone)
        gone.groupBy { it.everywhere }.forEach { (all, l) -> filesDeleted(l.map { it.track }, all) }
        sayGone(gone.map { it.track })
        val left = files.filter { it !in gone && it.track.id != Music.current()?.id }
        if (left.isEmpty()) return
        if (onlyAsked()) { toAsk = left; return }   // Android deletes them once you say yes
        forget(left)
        toast("“${left[0].track.title}” couldn't be deleted: its file is still there")
        sayLeft(left.map { it.track })
    }
    /** Android lets the app delete your own files by itself only with All files access; without it, it asks you. */
    private fun onlyAsked() = platformName == "android" && !Music.canWriteOwnFiles()

    /** Files of yours that waited, which Android now asks you about (the screens ask, once the app is on the screen). */
    var toAsk by mutableStateOf<List<Later.Item>>(emptyList())
        private set
    /** Android's answer for them. */
    fun answered(items: List<Later.Item>, ok: Boolean) {
        toAsk = emptyList()
        forget(items)
        if (ok) { items.groupBy { it.everywhere }.forEach { (all, l) -> filesDeleted(l.map { it.track }, all) }; sayGone(items.map { it.track }) }
        else items.firstOrNull()?.let { toast("“${it.track.title}” is kept") }
    }

    /** Deleted songs out of the queue, your playlists, your favorites and your library. One you have another copy of
     *  here: only the deleted copy. */
    private fun outOfEverything(tracks: List<Track>) {
        val ids = tracks.mapTo(HashSet()) { it.id }
        Music.unqueueMany(Music.queue.indices.filter { Music.queue[it].id in ids })
        StreamLibrary.takeOut(tracks)
    }
}
