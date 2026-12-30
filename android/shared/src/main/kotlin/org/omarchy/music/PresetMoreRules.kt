package org.omarchy.music

/** What else a preset of yours holds (the owner's, 30 Dec 2026: "A preset should be the whole style and look and
 *  everything that comes with it"): Vibrancy, how strong Now playing's visualizers are, the song clip style, and the
 *  colour you set for each of its visualizers (Colours › Each visualizer's own colour). Kept at the end of the preset's
 *  line, a field each, so an older version of the app reads the rest of it as before, and a share code finds a colour you
 *  made. A preset saved before this holds none of them, and leaves yours as they are. Pure. */
object PresetMoreRules {
    /** A clip style that follows the lyrics card's, and a visualizer with no colour of its own set. */
    const val SAME = "="; const val NONE = "-"

    /** null: not held. vibrancy, strength: percent. clip: a style's key ("" the lyrics card's). colours: for the preset's
     *  visualizer, a Dual one's bottom part, and the second one at the bottom ("" none set). */
    data class More(val vibrancy: Int? = null, val strength: Int? = null, val clip: String? = null,
                    val one: String? = null, val part: String? = null, val bottom: String? = null) {
        val empty get() = this == More()
        /** Whether what is on now ([here]) is what this holds. */
        fun matches(here: More?): Boolean = (vibrancy == null || vibrancy == here?.vibrancy) && (strength == null || strength == here?.strength) &&
            (clip == null || clip == here?.clip) && (one == null || one == here?.one) && (part == null || part == here?.part) && (bottom == null || bottom == here?.bottom)
    }

    /** Its fields, as they follow the rest of the preset's line. */
    fun write(m: More): List<String> {
        fun word(v: String?, none: String) = when { v == null -> ""; v.isEmpty() -> none; else -> v.replace('|', '/').replace('\n', ' ') }
        return listOf(m.vibrancy?.toString().orEmpty(), m.strength?.toString().orEmpty(), word(m.clip, SAME), word(m.one, NONE), word(m.part, NONE), word(m.bottom, NONE))
    }
    fun read(f: List<String>): More? {
        fun num(i: Int) = f.getOrNull(i)?.trim()?.toIntOrNull()?.coerceIn(0, 100)
        fun word(i: Int, none: String) = f.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it == none) "" else it }
        return More(num(0), num(1), word(2, SAME), word(3, NONE), word(4, NONE), word(5, NONE)).takeIf { !it.empty }
    }
}
