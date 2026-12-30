package org.omarchy.music

import kotlinx.serialization.Serializable

/** (9.2.5, the owner's) DJ History and DJ Coming Up, in the DJ's queue: the sets that have played, with what the DJ said and
 *  what kind each was, and the sets that come next. */
object DjSetRules {
    /** A set that played: its kind ("throwback"), that kind's name ("Throwback"), which one of its kind it was ("2019"), what
     *  the DJ said, and when it began (seconds). n: its number in that run of the DJ. */
    @Serializable
    data class Played(val kind: String, val name: String, val detail: String, val line: String, val fact: String = "", val at: Long = 0, val n: Int = 0)

    /** A set to come. songs: how many of its songs are still to play. */
    data class Coming(val kind: String, val name: String, val detail: String, val songs: Int)

    /** What there is to come: queued behind this set; made ahead for after those; switchAt: which of those ready Switch it up would
     *  play now (-1: none made ahead, so it would pick one); picking: more are being picked. */
    data class Ahead(val queued: List<Coming> = emptyList(), val ready: List<Coming> = emptyList(), val switchAt: Int = -1, val picking: Boolean = false) {
        val size get() = queued.size + ready.size
        val switch: Coming? get() = ready.getOrNull(switchAt)

        /** What the i-th of them all says under its name. */
        fun note(i: Int): String = (queued.getOrNull(i) ?: ready[i - queued.size]).let { count(it.songs) } +
            if (i < queued.size) ", in the queue" else ", picked and waiting" + if (i - queued.size == switchAt) " · Switch it up plays this" else ""
    }

    /** How many sets are remembered. */
    const val KEEP = 200

    /** One more. The same set of the same run again (gone back to) isn't a second one. */
    fun plus(list: List<Played>, one: Played): List<Played> {
        val last = list.lastOrNull()
        if (last != null && last.n == one.n && last.kind == one.kind && last.line == one.line) return list
        return (list + one).takeLast(KEEP)
    }

    /** The heading of a set: "Throwback · 2019", "Your genre · indie rock", "Happy songs" (its name says it all). */
    fun title(name: String, detail: String): String = when {
        detail.isBlank() -> name
        name.isBlank() -> detail.replaceFirstChar { it.uppercase() }
        name.equals("$detail songs", ignoreCase = true) -> name
        else -> "$name · $detail"
    }

    /** The kinds asked for with an artist in them ("mostplayedby:Owl City"), which had no name. */
    fun named(kind: String): String? = when (kind.substringBefore(':', "")) {
        "mostplayedby" -> "Most played"
        "topby" -> "Top songs"
        "loopsby" -> "Most repeated"
        else -> null
    }

    fun count(n: Int): String = if (n == 1) "1 song" else "$n songs"

    /** The sets still to play in the queue, from the DJ's number on each song ([songs], from the one after the song that's on):
     *  in order, each once, with how many songs it has left. now: the set that's on. */
    fun queued(songs: List<Int>, now: Int): List<Pair<Int, Int>> =
        songs.filter { it > 0 && it != now }.groupingBy { it }.eachCount().toList()
}
