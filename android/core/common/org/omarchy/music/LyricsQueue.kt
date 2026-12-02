package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Queued lyrics edits (Utilities): songs put aside to fix their lyrics later (selecting songs › Queue a lyrics edit, say
 *  when you notice a song's lyrics are wrong and haven't the time), gone through all at once there: each with its
 *  lyrics to edit and Save, which writes them as the Lyrics tab's Edit does ([LyricsScan.edit]). As Queued mood edits
 *  and Queued clean/explicit changes. The list is a setting ([LyricsQueueRules]), so it goes across with Sync. */
object LyricsQueue {
    private val R = LyricsQueueRules
    const val PREF = LyricsQueueRules.PREF

    fun items(): List<LyricsQueueRules.Item> = R.parse(Prefs.text(PREF))
    private fun save(list: List<LyricsQueueRules.Item>) = Prefs.setText(PREF, R.write(list))

    /** Songs put on the list (once each). */
    fun add(tracks: List<Track>) {
        val (now, new) = R.added(items(), tracks.map { LyricsQueueRules.Item(it.title, it.artist, it.id, it.source, it.album) })
        save(now)
        Music.toast(R.addedText(new))
    }

    fun remove(i: LyricsQueueRules.Item) = save(items().filter { it.key != i.key })
    fun clear() = Prefs.setText(PREF, "")

    // ---- what the screen shows ----
    /** A song on the list as the screen shows it: the song to edit (your own copy of it when you have one, else the
     *  song as it was queued: a streamed song's lyrics are kept in the app), whether it's yours, and what it has now. */
    class Shown(val item: LyricsQueueRules.Item, val track: Track, val yours: Boolean, val has: String)
    var shown by mutableStateOf<List<Shown>?>(null)
        private set
    private var shownFor: Any? = null
    private var building = false

    /** The list as the screen shows it, worked out off the screen's thread (each song's copy is looked for among all your
     *  songs, and its lyrics may be read from its file), again when stamp changes. null: not worked out yet. */
    fun shownNow(stamp: Any): List<Shown>? {
        if (stamp != shownFor && !building) {
            shownFor = stamp; building = true
            Music.bg({
                val index = runCatching { Music.songIndex() }.getOrDefault(emptyMap())
                items().map { i ->
                    val mine = index[i.key]
                    val t = mine ?: Track(i.id.ifEmpty { "lq-" + i.key.first + "|" + i.key.second }, i.source.ifEmpty { "lastfm" }, i.title, i.artist, album = i.album)
                    val g = runCatching { LyricsScan.here(t) }.getOrNull()
                    val timed = g?.synced?.let { Lyrics.parseLrc(it).isNotEmpty() } == true
                    val words = !g?.plain.isNullOrBlank()
                    Shown(i, t, mine != null, R.has(timed, words, (if (timed) g?.synced_from else g?.plain_from).orEmpty()))
                }
            }) { list, _ ->
                building = false
                if (list != null) shown = list
            }
        }
        return shown
    }

    /** (blocking) The song's lyrics as they'd be edited: its timed lines when it has them (the app's own mark left out,
     *  kept apart to put back), else its words; "" when it has none. (the text, the mark's lines). */
    fun textOf(t: Track): Pair<String, List<String>> {
        val g = runCatching { LyricsScan.here(t) }.getOrNull() ?: runCatching { Lyrics.get(Music.ctx, t) }.getOrNull() ?: return "" to emptyList()
        val synced = g.synced?.takeIf { Lyrics.parseLrc(it).isNotEmpty() }
        if (synced != null) {
            val mark = synced.lines().filter { it.trim().startsWith("[re:Radon Player") }
            return synced.lines().filterNot { it.trim().startsWith("[re:Radon Player") }.joinToString("\n").trim() to mark
        }
        return g.plain.orEmpty().trim() to emptyList()
    }

    /** The lyrics you typed saved for the song (as the Lyrics tab's Edit saves them), and the song is off the list. */
    fun write(i: LyricsQueueRules.Item, t: Track, text: String, mark: List<String>, done: (Boolean) -> Unit = {}) {
        val body = if (mark.isNotEmpty() && Lyrics.parseLrc(text).isNotEmpty()) (mark + text.trim()).joinToString("\n") else text
        if (body.isBlank()) { Music.toast("Nothing to save: type the lyrics first"); done(false); return }
        LyricsScan.edit(t, body) { ok -> if (ok) remove(i); done(ok) }
    }
}
