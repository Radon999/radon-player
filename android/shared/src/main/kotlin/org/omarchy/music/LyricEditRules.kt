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

    /** A line that is sung: words, not a blank line or a heading like "[Chorus]" or "(Verse 2)". */
    private fun sung(line: String): Boolean {
        val l = line.trim()
        return l.isNotEmpty() && !(l.startsWith("[") && l.endsWith("]")) && !(l.startsWith("(") && l.endsWith(")") && l.length < 24)
    }

    /** About when a line of lyrics with no times is sung, worked out from where it stands among the words: the singing
     *  is taken to run from a little into the song (6% of it, 20 seconds at most) to a little before its end (5%),
     *  each sung line taking time by its length. A heading or a blank line goes to the next sung line. It is a guess,
     *  good to within a line or two in most songs (a long solo throws it off); null when there is nothing to go by
     *  (no length, no sung line from there on). */
    fun guessTime(text: String, line: Int, song: Double): Double? {
        if (song < 20) return null
        val lines = text.lines()
        if (line !in lines.indices) return null
        var at = line
        while (at < lines.size && !sung(lines[at])) at++
        if (at >= lines.size) return null
        fun weight(l: String) = 12.0 + l.trim().length
        var before = 0.0; var all = 0.0
        for ((i, l) in lines.withIndex()) if (sung(l)) { val w = weight(l); all += w; if (i < at) before += w }
        if (all <= 0) return null
        val from = minOf(20.0, song * 0.06); val to = song * 0.95
        return from + (to - from) * before / all
    }

    /** Whether the text has any timed line at all (then a tap on a line can play from it). */
    fun timed(text: String): Boolean = text.lineSequence().any { timeOf(it) != null }
}
