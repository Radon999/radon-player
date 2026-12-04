package org.omarchy.music

/** Cut (a song's options, one song at a time): what the screen for it lets you set and what it says. [SongCut] does
 *  the cutting. Pure. */
object CutRules {
    /** What is asked before a file is cut, in the owner's words. */
    const val CONFIRM = "Are you sure you want to cut this track? It is permanent. You will not be able to get the time cut back. " +
        "Make sure to only cut parts of the song out that are silent or unwanted in the track."

    /** At least this much of a song is left (or all of one shorter than this). */
    const val LEAST = 5.0

    /** The part kept, put right: inside the song, its end after its start, and at least [LEAST] seconds long. moved:
     *  which end was just moved ("start" or "end"), which gives way the least. */
    fun bounds(start: Double, end: Double, song: Double, moved: String = "end"): Pair<Double, Double> {
        if (song <= 0) return 0.0 to 0.0
        val least = minOf(LEAST, song)
        var a = start.coerceIn(0.0, song); var b = end.coerceIn(0.0, song)
        if (b - a < least) { if (moved == "start") a = (b - least).coerceAtLeast(0.0).also { b = maxOf(b, it + least) } else b = (a + least).coerceAtMost(song).also { a = minOf(a, it - least) } }
        return a to b
    }

    /** Whether anything would be cut at all (a tenth of a second or more, at either end). */
    fun cuts(start: Double, end: Double, song: Double): Boolean = song > 0 && (start >= 0.1 || end <= song - 0.1)

    /** "3:05", and to the tenth where it matters: "0:07.4". */
    fun clock(secs: Double): String {
        val t = Math.round(secs.coerceAtLeast(0.0) * 10)
        return "%d:%02d.%d".format(t / 600, t / 10 % 60, t % 10)
    }
    private fun span(secs: Double): String {
        val t = Math.round(secs.coerceAtLeast(0.0) * 10)
        return if (t < 600) "%d.%d seconds".format(t / 10, t % 10) else "%d:%02d".format(t / 600, t / 10 % 60)
    }

    /** What the cut would do, in words. */
    fun summary(start: Double, end: Double, song: Double): String {
        if (!cuts(start, end, song)) return "Nothing is cut yet: move a slider, or let the app find the silence."
        val parts = ArrayList<String>()
        if (start >= 0.1) parts += span(start) + " off the start"
        if (end <= song - 0.1) parts += span(song - end) + " off the end"
        return "Takes " + parts.joinToString(" and ") + ". The song will be " + span(end - start).removeSuffix(" seconds").let { if (end - start < 60) "$it seconds" else it } + " long."
    }

    /** Where the silence at a song's two ends stops and starts: (where its sound begins, where it ends), in seconds.
     *  samples: the song in one channel (-1..1), rate of them a second. Silence is quieter than [quiet] (about -54 dB:
     *  nothing you would hear at any volume you'd listen at), looked at a twentieth of a second at a time; a little is
     *  left at each end (a quarter of a second before the first sound, a full second after the last, for a note
     *  dying away). A song that is silent all through is left whole. */
    fun silence(samples: FloatArray, rate: Int, quiet: Float = 0.002f): Pair<Double, Double> {
        val song = if (rate > 0) samples.size.toDouble() / rate else 0.0
        if (rate <= 0 || samples.isEmpty()) return 0.0 to song
        val win = maxOf(1, rate / 20)
        fun loud(w: Int): Boolean { val a = w * win; val b = minOf(samples.size, a + win); for (i in a until b) if (samples[i] > quiet || samples[i] < -quiet) return true; return false }
        val n = (samples.size + win - 1) / win
        var first = 0
        while (first < n && !loud(first)) first++
        if (first >= n) return 0.0 to song
        var last = n - 1
        while (last > first && !loud(last)) last--
        val a = (first.toDouble() * win / rate - 0.25).coerceAtLeast(0.0)
        val b = ((last + 1).toDouble() * win / rate + 1.0).coerceAtMost(song)
        return a to b
    }

    private val STAMP = Regex("([\\[<])(\\d{1,3}):(\\d{2})(?:([.:])(\\d{1,3}))?([\\]>])")

    /** Timed lyrics after the start of their song was cut off: every time in them [by] seconds sooner (never before
     *  nought), so the lines still light up as they are sung. Words alone come back as they are. */
    fun shiftLyrics(text: String, by: Double): String {
        if (by <= 0) return text
        return STAMP.replace(text) { m ->
            val frac = m.groupValues[5]
            val t = m.groupValues[2].toInt() * 60 + m.groupValues[3].toInt() + (if (frac.isEmpty()) 0.0 else "0.$frac".toDouble())
            if (m.groupValues[3].toInt() >= 60) return@replace m.value
            val h = Math.round(maxOf(0.0, t - by) * 100)
            m.groupValues[1] + "%02d:%02d.%02d".format(h / 6000, h / 100 % 60, h % 100) + m.groupValues[6]
        }
    }
}
