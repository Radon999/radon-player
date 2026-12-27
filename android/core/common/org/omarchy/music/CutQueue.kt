package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Queued song cuts (Utilities): songs you want to cut the silence off, or to separate (part of them made a song of
 *  its own), but haven't the time for now (select songs › Queue a cut/separate, which asks which), gone through all at
 *  once there: each with Listen and Cut/Separate…, the same screen as in one song's options, opened as it was queued.
 *  A song that has been cut or separated comes off the list. As Queued lyrics edits; the two lists are settings
 *  ([CutQueueRules]), so they go across with Sync. */
object CutQueue {
    private val R = CutQueueRules
    const val PREF = CutQueueRules.PREF
    const val SEPARATE = CutQueueRules.SEPARATE

    fun cuts(): List<LyricsQueueRules.Item> = R.parse(Prefs.text(PREF))
    fun separates(): List<LyricsQueueRules.Item> = R.parse(Prefs.text(SEPARATE))
    /** Every song waiting, with whether it is to be separated (the cuts first). */
    fun items(): List<Pair<LyricsQueueRules.Item, Boolean>> = cuts().map { it to false } + separates().map { it to true }
    private fun save(pref: String, list: List<LyricsQueueRules.Item>) = Prefs.setText(pref, R.write(list))

    /** The songs you picked Queue a cut/separate for, while it is asked which (null: nothing asked). */
    var asking by mutableStateOf<List<Track>?>(null)

    /** Songs put on the list (once each; one waiting the other way moves over). Only songs whose file can be cut here:
     *  a stream has no file. */
    fun add(tracks: List<Track>, separate: Boolean) {
        // (9.0.5: your own copy of each, a file or a download: a list or the queue can hold the song as its service has it)
        val mine = tracks.map { YourCopies.ownFile(it) ?: it }
        val can = mine.filter { SongCutter.fileOf(it) != null }
        val streams = mine.count { SongCutter.isStream(it) }
        val into = if (separate) SEPARATE else PREF; val other = if (separate) PREF else SEPARATE
        val songs = can.map { LyricsQueueRules.Item(it.title, it.artist, it.id, it.source, it.album) }
        val (now, new) = R.added(R.parse(Prefs.text(into)), songs)
        if (new > 0) save(into, now)
        val keys = songs.mapTo(HashSet()) { it.key }
        R.parse(Prefs.text(other)).let { o -> if (o.any { it.key in keys }) save(other, o.filter { it.key !in keys }) }
        Music.toast(R.addedText(new, streams, separate, mine.size - can.size - streams,
            mine.firstOrNull { it !in can && !SongCutter.isStream(it) }?.let { SongCutter.whyNot(it) }.orEmpty()))
    }

    fun remove(i: LyricsQueueRules.Item) { for (p in listOf(PREF, SEPARATE)) R.parse(Prefs.text(p)).let { l -> if (l.any { it.key == i.key }) save(p, l.filter { it.key != i.key }) } }
    /** The song was cut or separated: it is done with. */
    fun done(t: Track) = remove(LyricsQueueRules.Item(t.title, t.artist))
    fun clear() { Prefs.setText(PREF, ""); Prefs.setText(SEPARATE, "") }

    /** A song on the list as the screen shows it: your copy of it (null: not among your songs here), whether its
     *  file can be cut on this device, and whether it waits to be separated. */
    class Shown(val item: LyricsQueueRules.Item, val track: Track?, val canCut: Boolean, val separate: Boolean)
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
                items().map { (i, sep) -> val mine = index[i.key]; Shown(i, mine, mine != null && SongCutter.fileOf(mine) != null, sep) }
            }) { list, _ ->
                building = false
                if (list != null) shown = list
            }
        }
        return shown
    }
}
