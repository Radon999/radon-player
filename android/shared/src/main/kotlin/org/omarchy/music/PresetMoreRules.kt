package org.omarchy.music

/** What else a preset of yours holds (the owner's, 30 Dec 2026: "A preset should be the whole style and look and
 *  everything that comes with it"): Vibrancy, how strong Now playing's visualizers are, the song clip style, and the
 *  colour you set for each of its visualizers (Colours › Each visualizer's own colour). Kept at the end of the preset's
 *  line, a field each, so an older version of the app reads the rest of it as before, and a share code finds a colour you
 *  made. A preset saved before this holds none of them, and leaves yours as they are.
 *  And the sizes (the owner's, 30 Dec 2026: "I want these to be a part of presets as well"): the phone's and the PC's
 *  apart, as a size is each device's own; putting a preset on changes only the sizes of the device it is put on. Pure. */
object PresetMoreRules {
    /** A clip style that follows the lyrics card's, and a visualizer with no colour of its own set. */
    const val SAME = "="; const val NONE = "-"

    /** Size of everything, Size of Now playing, Now playing visualizer size and Album cover size: per cent. */
    data class Sizes(val all: Int = 100, val now: Int = 100, val vis: Int = 100, val cover: Int = 100) {
        fun write() = "$all,$now,$vis,$cover"
        companion object {
            /** null: not sizes. Each kept within what its setting can be. */
            fun read(text: String?): Sizes? {
                val n = text?.split(',')?.map { it.trim().toIntOrNull() ?: return null } ?: return null
                if (n.size != 4) return null
                return Sizes(UiSizeRules.percent("${n[0]}"), NowSizeRules.percent("${n[1]}"), NowSizeRules.visPercent(n[2].toFloat()), NowSizeRules.coverPercent(n[3].toFloat()))
            }
        }
    }

    /** null: not held. phone, pc: the sizes on each of the two. vibrancy, strength: percent. clip: a style's key ("" the lyrics card's). colours: for the preset's
     *  visualizer, a Dual one's bottom part, and the second one at the bottom ("" none set). */
    data class More(val vibrancy: Int? = null, val strength: Int? = null, val clip: String? = null,
                    val one: String? = null, val part: String? = null, val bottom: String? = null,
                    val phone: Sizes? = null, val pc: Sizes? = null) {
        fun sizes(onPhone: Boolean): Sizes? = if (onPhone) phone else pc
        /** Saved over a preset that held [was]: the other device's sizes in it stay (this one doesn't know them). */
        fun over(was: More?): More = copy(phone = phone ?: was?.phone, pc = pc ?: was?.pc)
        val empty get() = this == More()
        /** Only what a card shows: not the sizes, nor the clip style. */
        fun onCard(): More = copy(clip = null, phone = null, pc = null)
        /** Whether what is on now ([here]) is what this holds (the sizes: this device's, the only ones [here] has). */
        fun matches(here: More?): Boolean = (vibrancy == null || vibrancy == here?.vibrancy) && (strength == null || strength == here?.strength) &&
            (clip == null || clip == here?.clip) && (one == null || one == here?.one) && (part == null || part == here?.part) && (bottom == null || bottom == here?.bottom) &&
            (phone == null || here?.phone == null || phone == here.phone) && (pc == null || here?.pc == null || pc == here.pc)
    }

    /** Where these fields start in a preset's line, and how many come before the sizes. */
    const val AT = 15; private const val BEFORE_SIZES = 6
    /** A preset's line for a share code: without the sizes, which are for your screens and not for theirs. */
    fun withoutSizes(line: String): String = line.split('|').take(AT + BEFORE_SIZES).joinToString("|")

    /** Its fields, as they follow the rest of the preset's line. */
    fun write(m: More): List<String> {
        fun word(v: String?, none: String) = when { v == null -> ""; v.isEmpty() -> none; else -> v.replace('|', '/').replace('\n', ' ') }
        return listOf(m.vibrancy?.toString().orEmpty(), m.strength?.toString().orEmpty(), word(m.clip, SAME), word(m.one, NONE), word(m.part, NONE), word(m.bottom, NONE)) +
            (if (m.phone == null && m.pc == null) emptyList() else listOf(m.phone?.write().orEmpty(), m.pc?.write().orEmpty()))
    }
    fun read(f: List<String>): More? {
        fun num(i: Int) = f.getOrNull(i)?.trim()?.toIntOrNull()?.coerceIn(0, 100)
        fun word(i: Int, none: String) = f.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it == none) "" else it }
        return More(num(0), num(1), word(2, SAME), word(3, NONE), word(4, NONE), word(5, NONE), Sizes.read(f.getOrNull(6)), Sizes.read(f.getOrNull(7))).takeIf { !it.empty }
    }
}
