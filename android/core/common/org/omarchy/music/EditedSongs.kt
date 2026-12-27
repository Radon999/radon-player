package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omarchy.music.EditedRules as R

/** The songs whose files you changed ([EditedRules]): their tags, cover or lyrics, a cut, a tool's fixes you picked. What
 *  the app writes on its own (moods, lyrics as songs play, a sync's changes, a new download's tags) isn't noted. */
object EditedSongs {
    /** Changes when a change is noted (for what is shown from it). */
    var version by mutableStateOf(0)
        private set
    private val waiting = ArrayList<R.Edit>()
    @Volatile private var made: Triple<String, String, Map<String, Long>>? = null
    @Volatile private var byFile: Pair<List<Track>, Map<String, Track>>? = null

    /** (any thread) These songs' files were just changed, and they are called this now. */
    fun note(songs: List<Track>) {
        val at = now().toLong()
        val new = songs.filter { it.title.isNotBlank() }.map { R.Edit(at, it.id, it.title, it.artist, it.album) }
        if (new.isEmpty()) return
        val first = synchronized(waiting) { waiting.isEmpty().also { waiting += new } }
        if (first) Music.scope.launch(Dispatchers.Main) { delay(300); keep() }   // (a tool's hundred songs: written down once)
    }
    fun note(t: Track) = note(listOf(t))

    /** (any thread) The file at uri was changed: its song, with what was changed of its name. */
    fun file(uri: String, changes: Map<String, String>) {
        val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        val files = byFile?.takeIf { it.first === songs }?.second ?: HashMap<String, Track>().also { m ->
            songs.forEach { t -> (t.file ?: Music.lib.items[t.id]?.file)?.let { m[FileKeys.key(it)] = t } }; byFile = songs to m }
        val t = files[FileKeys.key(uri)] ?: return
        note(t.copy(title = changes["title"]?.ifBlank { null } ?: t.title, artist = changes["artist"]?.ifBlank { null } ?: t.artist, album = changes["album"] ?: t.album))
    }

    private fun keep() {
        val new = synchronized(waiting) { waiting.toList().also { waiting.clear() } }
        if (new.isEmpty()) return
        Prefs.setText(R.PREF, R.write(R.add(all(), new, now().toLong())))
        version++
    }

    /** What is noted; before anything is, the songs whose tags you changed since 9.1, which [SongMemory] has the days of. */
    private fun all(): List<R.Edit> = R.parse(Prefs.text(R.PREF)).ifEmpty { SongMemory.edits() }

    /** When you last changed the song's file (seconds; 0: not that the app knows). */
    fun at(t: Track): Long {
        val text = Prefs.text(R.PREF); val before = if (text.isBlank()) Prefs.text(SongMemoryRules.PREF) else ""
        val times = made?.takeIf { it.first === text && it.second === before }?.third ?: R.times(all()).also { made = Triple(text, before, it) }   // (asked for each song of a list)
        if (times.isEmpty()) return 0
        return maxOf(times[t.id] ?: 0, times[R.keyOf(t.title, t.artist, t.album)] ?: 0)
    }
}
