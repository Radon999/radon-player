package org.omarchy.music

/** (8.4.17, the owner's: "it should be detecting silence in songs and cutting those seconds off… only when gapless is
 *  on… to where there's truly no gap") Gapless's silence cut. Many song files end with seconds of silence after their
 *  last note, and some start with a moment of it: with gapless on, those are skipped as the songs change, so the next
 *  song's first sound follows this one's last. Only the silence at the two ends, never inside a song, and nothing is
 *  changed in the files. The song's sound is looked at a hundredth of a second at a time ([PeakWindows]): the loudest
 *  sample in each. Pure. */
object GapTrimRules {
    /** Each window looked at, seconds. */
    const val WIN_S = 0.01
    /** Silence is quieter than this (-60 dB: nothing you would hear at any volume you'd listen at; the hiss of a 16-bit
     *  file's own silence is far below it). (8.4.20: -54 dB before; a very quiet passage is music, not silence.) */
    const val QUIET = 0.001f
    /** Sound is at least this many windows in a row above [QUIET] (a lone click in the silence isn't the music). */
    const val RUN = 3
    /** (8.4.20, the owner's: "it skips a gap in the middle of the song… only skip if the gap goes all the way to the
     *  next song") The whole song is listened to, start to end, so its true length and the true place of its last sound
     *  are known: only the silence from there to the very end is skipped; any sound after a pause (a hidden song, an
     *  outro after a break) is the song's last sound, and nothing before it is ever cut. Songs longer than this aren't
     *  listened to (and not cut). */
    const val LONGEST_S = 30 * 60
    /** The player's length and the file's own may differ by this much, seconds; more, and the player's clock isn't the
     *  file's (an MP3 whose length is only guessed): nothing is cut, as the cut could land inside the song. */
    const val AGREE_S = 2.0
    /** Left after the last sound, so a note dying away isn't clipped (what's under [QUIET] isn't heard anyway). */
    const val KEEP_END_S = 0.1
    /** Less silence than this is left alone (nothing you'd notice). */
    const val MIN_S = 0.25
    /** The cut is watched closely from this long before it. */
    const val WATCH_S = 1.5

    /** What was found at a song's two ends: seconds of silence before its first sound and after its last, and the
     *  song's own length (all of it heard). null: it couldn't be told (the file couldn't be heard, was silent all
     *  through, or is too long to listen to). */
    data class Ends(val lead: Double?, val trail: Double?, val length: Double? = null)

    private fun loud(peaks: FloatArray, i: Int) = peaks[i] > QUIET

    /** Seconds of silence before the song's first sound. null: no sound at all in [peaks] (one window each [winS]). */
    fun leading(peaks: FloatArray, winS: Double = WIN_S): Double? {
        var run = 0
        for (i in peaks.indices) {
            if (loud(peaks, i)) { run++; if (run >= RUN) return (i - RUN + 1) * winS } else run = 0
        }
        return null
    }

    /** Seconds of silence after the song's last sound. null: no sound at all in [peaks]. */
    fun trailing(peaks: FloatArray, winS: Double = WIN_S): Double? {
        var run = 0
        for (i in peaks.indices.reversed()) {
            if (loud(peaks, i)) { run++; if (run >= RUN) return (peaks.size - (i + RUN)) * winS } else run = 0
        }
        return null
    }

    /** Where the next song starts, ms, when it's put in line: past its silence, when there's enough to cut. */
    fun startMs(lead: Double?): Long = lead?.takeIf { it >= MIN_S }?.let { Math.round(it * 1000) } ?: 0L

    /** When this song is left for the next, seconds into it: just after its last sound, as the whole song heard says
     *  it is. null: no silence to speak of at its end (it plays to its end as usual), it couldn't be told, or the
     *  player's length ([durationS]) isn't the file's (the cut could land inside the song). */
    fun cutAt(durationS: Double, ends: Ends?): Double? {
        val trail = ends?.trail ?: return null
        val length = ends.length ?: return null
        if (durationS <= 0 || Math.abs(durationS - length) > AGREE_S) return null
        val soundEnd = length - trail
        if (trail - KEEP_END_S < MIN_S || soundEnd < GaplessRules.MIN_S) return null
        return soundEnd + KEEP_END_S
    }

    /** For the log: what's cut. */
    fun note(e: Ends): String {
        fun s(x: Double?) = x?.let { "%.2f s".format(java.util.Locale.ROOT, it) } ?: "?"
        return "silence ${s(e.lead)} at the start, ${s(e.trail)} at the end, ${s(e.length)} long"
    }
}

/** The loudest sample in each window of [winS] seconds, as a decoder hands over its sound (interleaved, -1..1), for
 *  [GapTrimRules]: tiny however long the sound is (a hundred numbers a second). */
class PeakWindows(rate: Int, private val channels: Int, winS: Double = GapTrimRules.WIN_S) {
    private val per = maxOf(1, Math.round(rate * winS).toInt()) * maxOf(1, channels)
    private var out = FloatArray(1024)
    private var n = 0
    private var k = 0
    private var peak = 0f
    private val chs = maxOf(1, channels)
    private val rateNow = rate
    private var samples = 0L
    /** Seconds of sound fed so far. */
    val seconds: Double get() = if (rateNow > 0) samples.toDouble() / chs / rateNow else 0.0

    fun feed(buf: FloatArray, count: Int) {
        samples += count
        for (i in 0 until count) {
            val a = buf[i].let { if (it < 0) -it else it }
            if (a > peak) peak = a
            if (++k == per) push()
        }
    }

    private fun push() {
        if (n == out.size) out = out.copyOf(out.size * 2)
        out[n++] = peak; peak = 0f; k = 0
    }

    /** The windows so far (a last part-window included). */
    fun result(): FloatArray { if (k > 0) push(); return out.copyOf(n) }
}
