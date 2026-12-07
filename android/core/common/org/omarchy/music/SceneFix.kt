package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Scene colour correction (a song's options): the colour a song's cover is taken for, put right by hand
 *  ([SceneFixRules]). Scenes from the cover and the Now playing look use the corrected colour for the song (and the rest
 *  of its album) in place of what the app read off the cover. */
object SceneFix {
    private val R = SceneFixRules
    /** Changes with every correction: what follows the cover's colour looks again. */
    var version by mutableStateOf(0)
        private set
    private var cached: Pair<String, Map<String, SceneFixRules.Fix>>? = null
    private fun all(): Map<String, SceneFixRules.Fix> {
        val text = Prefs.text(R.PREF)
        cached?.let { if (it.first == text) return it.second }
        return R.parse(text).also { cached = text to it }
    }

    fun keyOf(t: Track): String {
        val album = runCatching { Covers.albumKey(t) }.getOrNull()
        return R.key(album?.first.orEmpty(), if (t.album.isBlank()) "" else album?.second ?: albumBase(t.album), t.title, t.artist)
    }
    /** What this song was corrected to (null: nothing, the cover is read). */
    fun of(t: Track): SceneFixRules.Fix? { val m = all(); return if (m.isEmpty()) null else m[keyOf(t)] }
    /** The colour to take for this song's cover (0xRRGGBB), when it was corrected. */
    fun rgbOf(t: Track): Int? = of(t)?.let { R.rgb(it.primary) }
    /** The colours of its backdrop, top to bottom, when it was corrected with sub-colours. */
    fun bandsOf(t: Track): List<Int>? = of(t)?.bands

    fun set(t: Track, slot: SceneFixRules.Fix?) {
        Prefs.setText(R.PREF, R.set(Prefs.text(R.PREF), keyOf(t), slot))
        version++
        SceneFixQueue.done(t)   // (it was waiting in Queued colour corrections: done with)
        Music.toast(R.saidText(t.title, slot, t.album.isNotBlank()))
    }
}

/** Queued colour corrections (Utilities): songs whose scene colour you want to correct but haven't the time for now
 *  (select songs › Queue a colour correction), gone through all at once there. As Queued song cuts; the list is a
 *  setting, so it goes across with Sync. */
object SceneFixQueue {
    private val R = SceneFixRules
    const val PREF = SceneFixRules.QUEUE

    fun items(): List<LyricsQueueRules.Item> = LyricsQueueRules.parse(Prefs.text(PREF))
    private fun save(list: List<LyricsQueueRules.Item>) = Prefs.setText(PREF, LyricsQueueRules.write(list))

    fun add(tracks: List<Track>) {
        val (now, new) = LyricsQueueRules.added(items(), tracks.map { LyricsQueueRules.Item(it.title, it.artist, it.id, it.source, it.album) })
        if (new > 0) save(now)
        Music.toast(R.addedText(new))
    }
    fun remove(i: LyricsQueueRules.Item) { items().let { l -> if (l.any { it.key == i.key }) save(l.filter { it.key != i.key }) } }
    fun done(t: Track) = remove(LyricsQueueRules.Item(t.title, t.artist))
    fun clear() = Prefs.setText(PREF, "")

    /** A song on the list as the screen shows it: the song (your copy of it when you have one, else as it was queued),
     *  whether it is yours, and the colour it is corrected to already (null: none). */
    class Shown(val item: LyricsQueueRules.Item, val track: Track, val yours: Boolean, val corrected: SceneFixRules.Fix?)
    var shown by mutableStateOf<List<Shown>?>(null)
        private set
    private var shownFor: Any? = null
    private var building = false

    /** The list as the screen shows it, worked out off the screen's thread, again when stamp changes. null: not yet. */
    fun shownNow(stamp: Any): List<Shown>? {
        if (stamp != shownFor && !building) {
            shownFor = stamp; building = true
            Music.bg({
                val index = runCatching { Music.songIndex() }.getOrDefault(emptyMap())
                items().map { i ->
                    val mine = index[i.key]
                    val t = mine ?: Track(i.id.ifEmpty { "cq-" + i.key.first + "|" + i.key.second }, i.source.ifEmpty { "lastfm" }, i.title, i.artist, album = i.album)
                    Shown(i, t, mine != null, SceneFix.of(t))
                }
            }) { list, _ ->
                building = false
                if (list != null) shown = list
            }
        }
        return shown
    }
}
