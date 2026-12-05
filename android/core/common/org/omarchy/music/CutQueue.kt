package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Queued song cuts (Utilities): songs whose silence you want to cut off but haven't the time for now (select songs ›
 *  Queue a cut), gone through all at once there: each with Listen and Cut…, the same Cut… as in one song's options.
 *  A song that has been cut comes off the list. As Queued lyrics edits; the list is a setting ([CutQueueRules]), so
 *  it goes across with Sync. */
object CutQueue {
    private val R = CutQueueRules
    const val PREF = CutQueueRules.PREF

    fun items(): List<LyricsQueueRules.Item> = R.parse(Prefs.text(PREF))
    private fun save(list: List<LyricsQueueRules.Item>) = Prefs.setText(PREF, R.write(list))

    /** Songs put on the list (once each). Only songs whose file can be cut here: a stream has no file. */
    fun add(tracks: List<Track>) {
        val can = tracks.filter { SongCutter.fileOf(it) != null }
        val (now, new) = R.added(items(), can.map { LyricsQueueRules.Item(it.title, it.artist, it.id, it.source, it.album) })
        if (new > 0) save(now)
        Music.toast(R.addedText(new, tracks.size - can.size))
    }

    fun remove(i: LyricsQueueRules.Item) = save(items().filter { it.key != i.key })
    /** The song was cut: it is done with. */
    fun done(t: Track) { val k = statsKey(t.title, t.artist); if (items().any { it.key == k }) save(items().filter { it.key != k }) }
    fun clear() = Prefs.setText(PREF, "")

    /** A song on the list as the screen shows it: your copy of it (null: not among your songs here), and whether its
     *  file can be cut on this device. */
    class Shown(val item: LyricsQueueRules.Item, val track: Track?, val canCut: Boolean)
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
                items().map { i -> val mine = index[i.key]; Shown(i, mine, mine != null && SongCutter.fileOf(mine) != null) }
            }) { list, _ ->
                building = false
                if (list != null) shown = list
            }
        }
        return shown
    }
}
