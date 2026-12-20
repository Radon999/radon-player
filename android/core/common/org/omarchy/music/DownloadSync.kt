package org.omarchy.music

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import kotlinx.serialization.Serializable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/** Sync's downloads: each device sends the songs it has downloaded, and the other downloads the ones it hasn't got
 *  (from the service, as any download: tagged, its cover, in My music). Each song is only ever taken once: one you
 *  later delete here isn't downloaded again by the next sync. */
object DownloadSync {
    private val seenFile get() = File(Music.ctx.filesDir, "sync-downloads-seen.json")
    private val setSer = SetSerializer(String.serializer())
    private val listSer = ListSerializer(Track.serializer())

    /** (8.4.25, the owner's) Synced downloads: what the last Sync (or Compare songs) brought over. came: the other
     *  device's downloads this one started downloading (from [from]); went: this device's that the other started (known
     *  on the phone, from the PC's answer; -1 not known). Each Sync puts it back to what it did, 0 when nothing came. */
    @Serializable
    data class Last(val came: Int = 0, val from: String = "", val at: Long = 0, val titles: List<String> = emptyList(),
                    val went: Int = -1, val wentTitles: List<String> = emptyList())

    private val lastFile get() = File(Music.ctx.filesDir, "sync-downloads-last.json")
    @Volatile private var lastNow: Last? = null
    var version by androidx.compose.runtime.mutableIntStateOf(0)
    fun last(): Last? = lastNow ?: readText(lastFile)?.let { runCatching { JSON.decodeFromString(Last.serializer(), it) }.getOrNull() }?.also { lastNow = it }
    private fun keep(l: Last) {
        lastNow = l
        runCatching { writeAtomic(lastFile, JSON.encodeToString(Last.serializer(), l)) }
        Music.scope.launch { version++ }
    }
    /** A Sync or Compare songs that brought nothing over (the other device sent no downloads): back to 0. */
    fun noneCame(from: String) = keep(Last(0, from, System.currentTimeMillis() / 1000))

    /** (the phone) The PC's answer said how many of this phone's downloads it started. */
    fun wentToOther(n: Int, titles: List<String>) { last()?.let { keep(it.copy(went = n, wentTitles = titles)) } }

    /** (blocking) The songs downloaded on this device. */
    fun mine(): String {
        val songs = runCatching { synchronized(Music.lib) { Music.lib.items.values.map { it.track() } } }.getOrDefault(emptyList())
        return JSON.encodeToString(listSer, songs)
    }

    /** (the screen's thread) The other device's downloads: the ones new to this device are downloaded. from: its name.
     *  How many were started. */
    fun take(text: String, from: String): Int = takeTitles(text, from).size

    /** [take], with the titles of the songs started. */
    fun takeTitles(text: String, from: String): List<String> {
        val theirs = runCatching { JSON.decodeFromString(listSer, text) }.getOrNull() ?: return emptyList()
        val seen = (readText(seenFile)?.let { runCatching { JSON.decodeFromString(setSer, it) }.getOrNull() } ?: emptySet()).toHashSet()
        seen += synchronized(Music.lib) { Music.lib.items.keys.toList() }   // this device's own downloads: nothing to take
        val want = ArrayList<Track>()
        for (t in theirs) {
            if (t.id.isEmpty() || !seen.add(t.id)) continue
            if (Music.lib.has(t.id) || runCatching { Music.copiesOf(t) }.getOrDefault(emptyList()).isNotEmpty()) continue
            want += t
        }
        runCatching { writeAtomic(seenFile, JSON.encodeToString(setSer, seen)) }
        if (want.isNotEmpty()) {
            Music.toast("Downloading ${want.size} song${if (want.size != 1) "s" else ""} you downloaded on $from")
            Music.download(want, checked = true)
        }
        val titles = want.map { "${it.title} · ${it.artist.split(",")[0].trim()}" }
        keep(Last(want.size, from, System.currentTimeMillis() / 1000, titles.take(100)))
        return titles
    }
}
