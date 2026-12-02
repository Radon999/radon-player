package org.omarchy.music

/** Queued lyrics edits (Utilities): songs put aside to fix their lyrics later. Kept as a setting, a song a line
 *  ("title<TAB>artist<TAB>id<TAB>source<TAB>album"), so the list goes across with Sync. Pure. */
object LyricsQueueRules {
    const val PREF = "lyrics_queue"

    data class Item(val title: String, val artist: String, val id: String = "", val source: String = "", val album: String = "") {
        val key get() = statsKey(title, artist)
    }

    fun parse(text: String): List<Item> = text.lines().mapNotNull { l ->
        val f = l.split("\t")
        if (f.size < 2 || f[0].isBlank()) null else Item(f[0], f[1], f.getOrNull(2).orEmpty(), f.getOrNull(3).orEmpty(), f.getOrNull(4).orEmpty())
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
    fun write(list: List<Item>): String = list.distinctBy { it.key }.joinToString("\n") {
        listOf(clean(it.title), clean(it.artist), clean(it.id), clean(it.source), clean(it.album)).joinToString("\t") }

    /** The list with these songs put on it (each once: one already there keeps its place), and how many were new. */
    fun added(now: List<Item>, songs: List<Item>): Pair<List<Item>, Int> {
        val have = now.mapTo(HashSet()) { it.key }
        val new = songs.filter { it.title.isNotBlank() }.distinctBy { it.key }.filter { it.key !in have }
        return (now + new) to new.size
    }

    fun addedText(new: Int): String = if (new == 0) "Already in Queued lyrics edits" else
        "%,d song%s put in Queued lyrics edits (Utilities)".format(new, if (new != 1) "s" else "")

    /** What a song has now, in a few words, for its row. */
    fun has(timed: Boolean, words: Boolean, from: String): String = when {
        timed -> "timed lyrics" + from.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        words -> "words, not timed" + from.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        else -> "no lyrics"
    }
}
