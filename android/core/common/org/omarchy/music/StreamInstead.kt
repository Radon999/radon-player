package org.omarchy.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.omarchy.music.StreamInsteadRules as R

/** (9.0.3, the owner's) Songs deleted from this device to stream them instead ([StreamInsteadRules]): each is looked for
 *  on your streaming service and put in its file's place in your playlists, the queue, your favorites and your library.
 *  The ones not looked for yet (offline, the app closed) are remembered and looked for later. */
object StreamInstead {
    /** A song looked for: its stream (null: no service has it) and the service's name. */
    class Seen(val track: Track?, val from: String)
    private val looked = java.util.concurrent.ConcurrentHashMap<String, Seen>()

    /** (blocking) The song of this file on a streaming service; null when it can't be told now (no connection). */
    fun find(t: Track): Seen? {
        looked[t.id]?.let { return it }
        if (noArtistNamed(t.artist)) return Seen(null, "")   // a file with no tags can't be looked for
        for (key in R.services(Music.sources["tidal"]?.signedIn == true)) {
            val src = Music.sources[key] ?: return null
            val hits = runCatching { src.search("${t.artist} ${bareTitle(withoutTrackNumber(t.title))}".trim()).take(10) }.getOrNull() ?: return null
            R.pick(t, hits)?.let { return Seen(it, src.name).also { s -> looked[t.id] = s } }
        }
        return Seen(null, "").also { looked[t.id] = it }
    }

    private fun waiting() = R.parse(Prefs.text(R.WAITING))
    private fun nowhere() = Prefs.text(R.NOWHERE).lines().filter { it.isNotBlank() }

    /** The songs (ids) you deleted and kept in your playlists: never taken out of them as files gone missing are. */
    fun keptIds(): Set<String> = waiting().mapTo(HashSet()) { it.id } + nowhere()

    /** These songs were deleted, to be streamed. */
    fun of(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        Prefs.setText(R.WAITING, R.write(waiting() + tracks))
        run()
    }

    private var busy = false
    private var again = false
    /** Look for the songs still waiting (after a delete; when your folders are read; when a service is ready). */
    fun run() {
        if (busy) { again = true; return }
        val todo = waiting()
        if (todo.isEmpty() || R.services(Music.sources["tidal"]?.signedIn == true).any { it !in Music.sources }) return
        busy = true
        Music.scope.launch {
            val streamed = ArrayList<String>(); val none = ArrayList<String>()
            var missed = 0   // (one after another that couldn't be looked for: no connection, the rest wait)
            try {
                for (part in todo.chunked(20)) {
                    val seen = withContext(Dispatchers.IO) { part.mapNotNull { t ->
                        if (missed >= 3) null else find(t).also { if (it == null) missed++ else missed = 0 }?.let { t to it } } }
                    put(seen)
                    for ((t, s) in seen) if (s.track != null) streamed += t.title else none += t.title
                    if (missed >= 3) break
                }
            } catch (e: Exception) { Crashes.caught(e) } finally { busy = false }
            R.doneText(streamed, none, todo.size - streamed.size - none.size).takeIf { it.isNotEmpty() }?.let { Music.toast(it) }
            if (again) { again = false; run() }
        }
    }

    /** What was found, put in place. */
    private fun put(seen: List<Pair<Track, Seen>>) {
        if (seen.isEmpty()) return
        val back = Music.local.files.mapTo(HashSet()) { it.id }   // (put back from the Recycle Bin meanwhile: left as it is)
        val swap = seen.filter { it.first.id !in back }.mapNotNull { (t, s) -> s.track?.let { t to R.inPlaceOf(t, it) } }
        val none = seen.filter { it.first.id !in back && it.second.track == null }.map { it.first }
        if (swap.isNotEmpty()) {
            YourFolders.relink(swap.associate { (t, s) -> t.id to s })
            StreamLibrary.keep(swap.map { it.second })
        }
        if (none.isNotEmpty()) {
            Prefs.setText(R.NOWHERE, (nowhere() + none.map { it.id }).distinct().joinToString("\n"))
            val ids = none.mapTo(HashSet()) { it.id }
            Music.unqueueMany(Music.queue.indices.filter { Music.queue[it].id in ids })
        }
        val done = seen.mapTo(HashSet()) { it.first.id }
        Prefs.setText(R.WAITING, R.write(waiting().filter { it.id !in done }))
        // its plays here and its moods go with it
        Music.bg({ swap.forEach { (t, s) -> Music.plays.merge(setOf(t.id), s) }; Moods.adopt(); Unit })
    }
}
