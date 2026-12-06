package org.omarchy.music

/** A time typed in place of a slider (tap the time beside a Starts or Ends slider: Cut/Separate…, a lyrics card's
 *  sound, a song's clip): "1:23", "1:23.4", "83.4", "83" (seconds alone), "1:02:03". A comma for the point is fine. */
object TimeTypedRules {
    const val HINT = "minutes:seconds, like 3:25.4"

    /** The seconds typed; null when it isn't a time. */
    fun parse(text: String): Double? {
        val parts = text.trim().replace(',', '.').split(':').map { it.trim() }
        if (parts.isEmpty() || parts.size > 3 || parts.any { it.isEmpty() }) return null
        val whole = parts.dropLast(1).map { it.toIntOrNull()?.takeIf { n -> n >= 0 } ?: return null }
        val secs = parts.last().toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() } ?: return null
        if (whole.isNotEmpty() && secs >= 60) return null          // (3:75 is no time)
        if (whole.size == 2 && whole[1] >= 60) return null
        return whole.fold(0.0) { a, n -> a * 60 + n } * 60 + secs
    }

    /** What is said under the box: the time read back, or why it can't be used (longest: the song's length, 0 unknown). */
    fun says(text: String, longest: Double): String {
        val s = parse(text) ?: return if (text.isBlank()) "Type a time: $HINT" else "That isn't a time: $HINT"
        return if (longest > 0 && s > longest + 0.05) "The song is only ${CutRules.clock(longest)} long" else CutRules.clock(s)
    }
    fun ok(text: String, longest: Double): Boolean = parse(text)?.let { longest <= 0 || it <= longest + 0.05 } == true
}
