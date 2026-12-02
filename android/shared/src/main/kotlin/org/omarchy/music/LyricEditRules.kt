package org.omarchy.music

/** Editing timed lyrics: a tap on a line plays the song from that line (as a tap on a line of synced lyrics does), so a
 *  line you doubt can be heard and put right there and then. Pure. */
object LyricEditRules {
    private val TIME = Regex("^\\s*\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")

    /** Which line of the text the cursor is on (0: the first). */
    fun lineAt(text: String, cursor: Int): Int {
        val end = cursor.coerceIn(0, text.length)
        var n = 0
        for (i in 0 until end) if (text[i] == '\n') n++
        return n
    }

    /** When a line is sung, from the time it starts with ("[01:23.45] words": 83.45 seconds); null for a line with
     *  none (words alone, a blank line, a tag like [ar:…]). */
    fun timeOf(line: String): Double? {
        val m = TIME.find(line) ?: return null
        val min = m.groupValues[1].toIntOrNull() ?: return null
        val sec = m.groupValues[2].toIntOrNull() ?: return null
        if (sec >= 60) return null
        val frac = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { "0.$it".toDoubleOrNull() } ?: 0.0
        return min * 60 + sec + frac
    }

    /** When the line the cursor is on is sung, or null. */
    fun timeAtCursor(text: String, cursor: Int): Double? = text.lines().getOrNull(lineAt(text, cursor))?.let { timeOf(it) }

    /** Where to start playing for a line: a moment before it, so its first word isn't cut. */
    fun startFor(time: Double): Double = (time - LEAD).coerceAtLeast(0.0)
    const val LEAD = 0.4

    /** Whether the text has any timed line at all (then a tap on a line can play from it). */
    fun timed(text: String): Boolean = text.lineSequence().any { timeOf(it) != null }
}
