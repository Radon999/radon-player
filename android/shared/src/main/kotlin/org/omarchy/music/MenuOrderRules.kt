package org.omarchy.music

/** The ☰ menu's Change order: your own order of the entries inside each of its drop-downs. One list of entry keys is
 *  kept; each drop-down is sorted by it on its own, so an entry never leaves its drop-down. Pure. */
object MenuOrderRules {
    const val PREF = "drawer_order"

    fun parse(text: String): List<String> = text.split(';').filter { it.isNotBlank() }
    fun write(keys: List<String>): String = keys.distinct().joinToString(";")

    /** One drop-down's entries in your order: the ones you placed as you put them; one not placed (a new entry of a
     *  later version) stays right after the entry it follows in the app's own order. */
    fun <T> sorted(entries: List<T>, saved: List<String>, key: (T) -> String): List<T> {
        val at = saved.withIndex().associate { it.value to it.index }
        if (entries.none { key(it) in at }) return entries
        var last = -1.0; var step = 0
        val rank = entries.map { e ->
            val i = at[key(e)]
            if (i != null) { last = i.toDouble(); step = 0; last } else { step++; last + step / 1000.0 }
        }
        return entries.indices.sortedBy { rank[it] }.map { entries[it] }
    }

    /** The whole saved order after one drop-down (its keys before: was) was put in a new order (now). */
    fun saved(before: List<String>, now: List<String>): List<String> = before.filter { it !in now } + now
}
