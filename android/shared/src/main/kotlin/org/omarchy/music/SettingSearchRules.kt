package org.omarchy.music

/** Settings' own search (6.2.5): what you type is looked for, live, in every setting's name, the section it is in and
 *  what its ⓘ says. Every word typed has to be found; capitals and accents don't matter. A word in the name or the
 *  section counts from its first letter; in the explanation only from three letters on, so "a" doesn't find everything. */
object SettingSearchRules {
    private fun plain(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun words(query: String): List<String> = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun matches(query: String, name: String, where: String = "", about: String = ""): Boolean {
        val w = words(query)
        if (w.isEmpty()) return false
        val top = plain("$name $where"); val text = plain(about)
        return w.all { it in top || (it.length >= 3 && it in text) }
    }
}
