package org.omarchy.music

/** Separate (Cut/Separate…, a song's options, with Separate ticked): one file that holds two songs (a hidden track
 *  after a long silence, say) made into two files. One part stays the song it was, with its name and so its plays; the
 *  other becomes a song of its own with every tag of the first but its name, which you give, and starts with no plays.
 *  What lies between the two parts (the silence) is thrown away. [SongCut] does the cutting. Pure. */
object SeparateRules {
    /** What is asked before the file is separated. */
    const val CONFIRM = "Are you sure you want to separate this track? It is permanent. Once applied the two songs can't be joined " +
        "back together, and anything between them is gone for good. Make sure everything is correct before applying."

    /** Each part is at least this long. */
    const val LEAST = CutRules.LEAST

    /** Whether a song is long enough to make two of. */
    fun can(song: Double) = song >= LEAST * 2

    /** Where the first part ends and the second starts, put right: both inside the song, each part at least [LEAST]
     *  long, and the first's end not after the second's start. moved: which was just moved ("first" or "second"). */
    fun bounds(firstEnds: Double, secondStarts: Double, song: Double, moved: String = "first"): Pair<Double, Double> {
        if (!can(song)) return 0.0 to song.coerceAtLeast(0.0)
        var a = firstEnds.coerceIn(LEAST, song - LEAST); var b = secondStarts.coerceIn(LEAST, song - LEAST)
        if (a > b) { if (moved == "first") b = a else a = b }
        return a to b
    }

    /** Where two songs in one file are parted: the longest silence that isn't at either end, as (where the first's sound
     *  ends, where the second's begins), a second left after the first for its last note and a quarter before the
     *  second. null: no silence of [atLeast] seconds between two stretches of sound. samples: one channel (-1..1). */
    fun gap(samples: FloatArray, rate: Int, atLeast: Double = 2.0, quiet: Float = 0.002f): Pair<Double, Double>? {
        if (rate <= 0 || samples.isEmpty()) return null
        val win = maxOf(1, rate / 20)
        fun loud(w: Int): Boolean { val a = w * win; val b = minOf(samples.size, a + win); for (i in a until b) if (samples[i] > quiet || samples[i] < -quiet) return true; return false }
        val n = (samples.size + win - 1) / win
        var first = 0; while (first < n && !loud(first)) first++
        var last = n - 1; while (last > first && !loud(last)) last--
        var bestAt = -1; var bestLen = 0; var run = 0
        for (w in first..last) {
            if (!loud(w)) run++ else { if (run > bestLen) { bestLen = run; bestAt = w - run }; run = 0 }
        }
        val song = samples.size.toDouble() / rate
        if (bestAt < 0 || bestLen.toDouble() * win / rate < atLeast) return null
        val a = bestAt.toDouble() * win / rate; val b = (bestAt + bestLen).toDouble() * win / rate
        val endOfFirst = minOf(a + 1.0, b)
        val startOfSecond = maxOf(b - 0.25, endOfFirst)
        return bounds(endOfFirst, startOfSecond, song).takeIf { can(song) }
    }

    /** What separating would do, in words. newIsSecond: the second part becomes the new song (else the first). */
    fun summary(title: String, firstEnds: Double, secondStarts: Double, song: Double, newIsSecond: Boolean): String {
        if (!can(song)) return "This song is too short to separate."
        val first = CutRules.clock(firstEnds); val second = CutRules.clock(song - secondStarts)
        val gone = secondStarts - firstEnds
        val between = if (gone >= 0.1) " The %.1f seconds between them are thrown away.".format(java.util.Locale.ROOT, gone) else ""
        return if (newIsSecond) "“$title” keeps its first $first and its plays. The last $second become a new song.$between"
            else "“$title” keeps its last $second and its plays. The first $first become a new song.$between"
    }

    /** The name first offered for the new song. */
    fun firstName(title: String, newIsSecond: Boolean) = title.trim() + if (newIsSecond) " (hidden track)" else " (intro)"

    /** Why the name typed can't be used ("": it can). It can't be the song's own name: by the same artist that would be
     *  the same song to the statistics, and the new one would take the old one's plays. */
    fun nameProblem(name: String, title: String): String = when {
        name.isBlank() -> "Give the new song a name"
        statsKey(name, "x") == statsKey(title, "x") -> "Give it a name of its own: with the same name the two would share their plays"
        else -> ""
    }

    private val BAD = Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]")
    /** The new song's file name, by the file it came from ("07 Army of One.flac", "X&Y" -> "07 X&Y.flac": the number in
     *  front kept, so it sorts where the first did), one that isn't in taken (the names in that folder, any case). */
    fun fileName(from: String, name: String, taken: Set<String>): String {
        val ext = from.substringAfterLast('.', "")
        val lead = Regex("^(\\d{1,3}(?:-\\d{1,3})?[ ._-]+)").find(from)?.value.orEmpty()
        val base = (lead + BAD.replace(name, " ").replace(Regex("\\s+"), " ").trim().trimEnd('.')).take(120).ifBlank { "Separated song" }
        val have = taken.mapTo(HashSet()) { it.lowercase() }
        fun full(b: String) = if (ext.isEmpty()) b else "$b.$ext"
        if (full(base).lowercase() !in have) return full(base)
        var i = 2
        while (full("$base ($i)").lowercase() in have) i++
        return full("$base ($i)")
    }

    fun doneText(title: String, name: String, waits: Boolean) =
        if (waits) "Separated: “$name” is a song of its own now. “$title” is playing, so its file is shortened as soon as it has finished"
        else "Separated: “$name” is a song of its own now, and “$title” is shorter"
}
