package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Lists as their Sort says, for the screens that are built apart from the page (a playlist open, the lists of playlists,
 *  Most played): sorted once and kept until the list, the sort or what it goes by changes. A sort that needs something
 *  looked up for each song (plays, year, energy…) is worked out away from the screen: the list stays as it was until then. */
object SortedLists {
    private class Made(val items: List<*>, val sort: String, val stamp: List<Any?>, val out: List<*>)
    private val made = LinkedHashMap<String, Made>()
    private val busy = HashMap<String, Made>()   // being worked out (out: not yet)
    private var version by mutableStateOf(0)
    private const val KEEP = 40

    private fun same(a: List<*>, b: List<*>) = a === b || a.size == b.size && a.indices.all { a[it] === b[it] || a[it] == b[it] }

    /** (the main thread) items as sort says; key: which list it is; extra: whatever else the outcome goes by; away: worked
     *  out away from the screen (work reads your whole music, say). */
    @Suppress("UNCHECKED_CAST")
    fun <T> of(key: String, items: List<T>, sort: String, extra: Any? = null, away: Boolean = sortNeedsFacts(sort), work: (SortData) -> List<T>): List<T> {
        if (sort == "order" || items.size < 2) return items
        version
        val stamp = if (sort == "random") emptyList() else PlaySorts.stamp(sort) + extra
        val had = made[key]
        val sameList = had != null && same(had.items, items)
        if (had != null && sameList && had.sort == sort && had.stamp == stamp) return had.out as List<T>
        fun keep(out: List<T>) { made.remove(key); made[key] = Made(items, sort, stamp, out); while (made.size > KEEP) made.remove(made.keys.first()) }
        if (!away) return runCatching { work(SortData.NONE) }.getOrDefault(items).also { keep(it) }
        val now = busy[key]
        if (now == null || now.sort != sort || now.stamp != stamp || !same(now.items, items)) {
            val job = Made(items, sort, stamp, emptyList<T>())
            busy[key] = job
            Music.bg({ work(PlaySorts.data(sort)) }) { out, _ ->
                if (busy[key] !== job) return@bg   // another sort picked, or the list changed, since
                busy.remove(key)
                keep(out ?: items)
                version++
            }
        }
        return if (sameList) had!!.out as List<T> else items
    }
}
