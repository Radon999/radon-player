package org.omarchy.music

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** (9.1.9, the owner's) What Last.fm says of an artist (their tags: genres and moods), kept on the device: used for a month
 *  without asking again, and for as long as it takes while Last.fm can't be reached. (Your scrobbles are kept by
 *  [Wrapped], a file a year; the artists like an artist by the DJ.) In a backup too. */
object LastFmKept {
    @Serializable private data class Kept(val at: Long, val tags: List<Pair<String, Int>> = emptyList())
    private val MAP by lazy { MapSerializer(String.serializer(), Kept.serializer()) }
    private const val MOST = 800
    const val FILE = "lastfm-tags.json"
    private val file get() = File(Music.ctx.filesDir, FILE)
    private var kept: HashMap<String, Kept>? = null

    private fun all(): HashMap<String, Kept> = kept ?: HashMap<String, Kept>().also { m ->
        readText(file)?.let { runCatching { JSON.decodeFromString(MAP, it) }.getOrNull() }?.let { m.putAll(it) }
        kept = m
    }

    /** (blocking) An artist's tags on Last.fm, each with how much it counts (empty: it has none); null when they were
     *  never got and Last.fm can't be reached. */
    fun tags(artist: String): List<Pair<String, Int>>? {
        val k = artist.trim().lowercase()
        if (k.isEmpty()) return emptyList()
        val had = synchronized(this) { all()[k] }
        if (had != null && LastFmKeepRules.fresh(had.at, now().toLong(), had.tags.isEmpty())) return had.tags
        if (LastFm.key.isEmpty() || LastFm.away) return had?.tags
        val got = try { LastFm.artistTags(artist) } catch (e: Exception) {
            if (e is LastFmError && e.code == 6) emptyList() else return had?.tags   // (6: it doesn't know the artist)
        }
        synchronized(this) {
            val m = all()
            m[k] = Kept(now().toLong(), got)
            if (m.size > MOST) m.entries.sortedBy { it.value.at }.take(m.size - MOST).map { it.key }.forEach { m.remove(it) }
            runCatching { writeAtomic(file, JSON.encodeToString(MAP, m)) }
        }
        return got
    }

    /** In a test: read from the file again, as after a start. */
    internal fun forget() = synchronized(this) { kept = null }
}
