package org.omarchy.music

import java.text.Normalizer

/** The search box at the top of a long menu (Scenes, Effects, Looks, the visualizer menus…): what you type is looked
 *  for, live, in each choice's name, its description and the section it is in. Every word typed must be there, in any
 *  order; capitals, accents and the ★ of a favourite don't matter. Pure. */
object MenuSearchRules {
    /** A menu this long or longer gets the search box. */
    const val FROM = 9

    fun tidy(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase().replace('★', ' ').replace(Regex("\\s+"), " ").trim()

    fun words(query: String): List<String> = tidy(query).split(' ').filter { it.isNotEmpty() }

    /** Whether a choice (its name and whatever else is said of it) has every word typed. Nothing typed: every choice. */
    fun matches(query: String, vararg texts: String?): Boolean {
        val w = words(query); if (w.isEmpty()) return true
        val hay = tidy(texts.filterNotNull().joinToString(" "))
        return w.all { it in hay }
    }

    /** The choices found, the ones with the words in their name first (then those found by description or section). */
    fun <T> found(query: String, all: List<T>, name: (T) -> String, more: (T) -> String): List<T> {
        if (words(query).isEmpty()) return all
        val (byName, rest) = all.filter { matches(query, name(it), more(it)) }.partition { matches(query, name(it)) }
        return byName + rest
    }
}
