package org.omarchy.music

/** How long a song is after it was cut or separated here, remembered on this device: the phone's own list of songs
 *  can go on giving the length the file had (until it reads the file again, or while the cut waits for the song to
 *  finish playing), and the song showed its old length. A line a song: its id and its seconds. Never synced (ids are
 *  each device's own). */
object CutLengthRules {
    const val PREF = "cut_lengths"
    const val MOST = 500

    fun parse(text: String): Map<String, Double> = LinkedHashMap<String, Double>().also { m ->
        text.lines().forEach { l -> val f = l.split('\t'); f.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0 && f[0].isNotEmpty() }?.let { m[f[0]] = it } }
    }
    fun write(m: Map<String, Double>) = m.entries.toList().takeLast(MOST).joinToString("\n") { it.key + "\t" + "%.2f".format(java.util.Locale.ROOT, it.value) }
    fun added(m: Map<String, Double>, id: String, secs: Double): Map<String, Double> = LinkedHashMap(m).also { it.remove(id); if (secs > 0) it[id] = secs }

    /** Correct the length (one song's options): what is said once the file has been read (exact: what its frames
     *  add up to; null: a kind of file that can't be read that way here). */
    fun fixText(title: String, shown: Double, exact: Double?): String = when {
        exact == null || exact <= 0 -> "“$title”: this kind of file's length can't be read here"
        kotlin.math.abs(exact - shown) < 1.0 -> "“$title” is ${CutRules.clock(exact).substringBefore('.')} long: its length was right"
        else -> "“$title”: ${CutRules.clock(shown).substringBefore('.')} corrected to ${CutRules.clock(exact).substringBefore('.')}"
    }
    fun wrong(shown: Double, exact: Double?) = exact != null && exact > 0 && kotlin.math.abs(exact - shown) >= 1.0

    /** The length to show: the one remembered when the device still says the song is longer than it was cut to
     *  (a second's difference is the same length); else the device's own (a file changed since is its own length). */
    fun shown(stored: Double, cut: Double?): Double = if (cut != null && kotlin.math.abs(stored - cut) > 1.0) cut else stored
}
