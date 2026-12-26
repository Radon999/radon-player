package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** (8.4.57, the owner's: the DJ used a lot of mobile data; "keep those for a few days") What the DJ looks up on the
 *  services to make its sets (the songs like a song, an artist's top songs), kept on the device for a few days
 *  ([KeptLookupRules]): each was asked for again for every set, the spare sets that are never played too. Only an
 *  answer with songs in it is kept (one that failed is asked again next time). */
object DjKept {
    @Serializable
    private data class Kept(val at: Long, val name: String = "", val songs: List<Track> = emptyList())
    private val MAP by lazy { MapSerializer(String.serializer(), Kept.serializer()) }
    private val file get() = java.io.File(Music.ctx.filesDir, "dj-lookups.json")
    private val kept = HashMap<String, Kept>()
    private var loaded = false

    private fun load() {
        if (loaded) return
        loaded = true
        runCatching { readText(file)?.let { JSON.decodeFromString(MAP, it) } }.getOrNull()?.let { kept.putAll(it) }
    }

    /** (blocking) The answer kept under [key] while it's fresh, else [ask]ed for now (and kept when it has songs):
     *  a name (an artist's, as the service writes it; "" for none) and the songs. */
    fun songs(key: String, ask: () -> Pair<String, List<Track>>?): Pair<String, List<Track>>? {
        // (the tests' stand-in services answer differently from test to test: nothing is kept there)
        if (runCatching { Music.dl.standIn }.getOrNull() != null) return ask()
        val now = now().toLong()
        synchronized(kept) {
            load()
            kept[key]?.takeIf { KeptLookupRules.fresh(it.at, now) }?.let { return it.name to it.songs }
        }
        val got = ask() ?: return null
        if (got.second.isEmpty()) return got
        synchronized(kept) {
            kept[key] = Kept(now, got.first, got.second)
            val stay = KeptLookupRules.keep(kept.map { it.key to it.value.at }, now)
            kept.keys.retainAll(stay)
            runCatching { writeAtomic(file, JSON.encodeToString(MAP, kept.toMap())) }
        }
        return got
    }
}
