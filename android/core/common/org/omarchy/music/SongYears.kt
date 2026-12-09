package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** The year of each of your song files, from its date tag: read once (the first time Show › By decade is used) and
 *  kept, so only new songs are read again. A song with no year in its file, or one you only stream, has none (0). */
object SongYears {
    private val known = ConcurrentHashMap<String, Int>()
    private var loaded = false
    @Volatile private var busy = false
    private val file get() = File(Music.ctx.filesDir, "song-years.json")
    private val ser = MapSerializer(String.serializer(), Int.serializer())

    var version by mutableStateOf(0)   // changes as songs are read
        private set
    var reading by mutableStateOf<Pair<Int, Int>?>(null)   // (read, of) while reading
        private set

    @Synchronized private fun load() {
        if (loaded) return
        loaded = true
        runCatching { JSON.decodeFromString(ser, file.readText()) }.getOrNull()?.let { known.putAll(it) }
    }

    private fun pathOf(own: Track): String? = (Music.lib.items[own.id]?.file ?: own.file)?.takeIf { it.isNotEmpty() && !it.startsWith("http") }

    /** The song's year (0: none known). A file not read yet starts the reading, in the background. */
    fun of(own: Track): Int {
        load()
        val p = pathOf(own) ?: return 0
        known[p]?.let { return it }
        if (!busy) { busy = true; Music.bg({ scan() }) { _, _ -> busy = false } }
        return 0
    }

    /** (blocking) Read the songs not read yet. */
    private fun scan() {
        load()
        val todo = (Music.mySongs().mapNotNull { it.file } + Music.lib.items.values.map { it.file }).distinct()
            .filter { it.isNotEmpty() && !known.containsKey(it) && !it.startsWith("http") }
        if (todo.isEmpty()) return
        var n = 0
        reading = 0 to todo.size
        try {
            for (f in todo) {
                known[f] = runCatching { FavShownRules.yearOf(FileTags.read(Music.ctx, f)?.get("date")) }.getOrDefault(0)
                n++
                if (n % 50 == 0) { reading = n to todo.size; version++ }
            }
        } finally {
            runCatching { writeAtomic(file, JSON.encodeToString(ser, known.toMap())) }
            reading = null
            version++
        }
    }
}
