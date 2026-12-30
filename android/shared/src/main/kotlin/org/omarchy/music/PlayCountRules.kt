package org.omarchy.music

/** (9.2.5, the owner's: "there are plays on songs that I 100% haven't played this much… it definitely duplicated") The
 *  plays the app counts itself ([PlayEntry]), kept right however often two devices sync.
 *
 *  Every play has the time it happened, and has had since version 1.4.2. A sync added the two devices' COUNTS together,
 *  less what they had at the last one; with no good record of the last one (a backup or an undo put back, a phone out of
 *  memory reading it, an answer the phone never noted) the same plays were added again at each sync: one play became 2, 4, 8,
 *  16, 32. The times themselves can't be added twice: the same second is the same play. So a count now IS its times, here,
 *  in a sync and in an import; and what was doubled before is put right from them and from the listening diary. */
object PlayCountRules {
    /** How many times are kept for one song (the latest). A song with fewer has the time of every play. */
    const val CAP = 500

    /** A count as far as it can be believed: its times. One at the cap keeps its number, for the times that fell off. */
    fun trusted(count: Int, times: List<Long>, cap: Int = CAP): PlayExportRules.Counted {
        val t = times.distinct().sorted()
        return PlayExportRules.Counted(if (t.size >= cap) maxOf(count, t.size) else t.size, t)
    }
    fun trusted(c: PlayExportRules.Counted, cap: Int = CAP) = trusted(c.count, c.times, cap)

    /** Two devices' counts of one thing as one, needing nothing about the last time: each side's count and what only the other
     *  has, whichever comes to more. Done again, or the other way round, it's the same. Times older than the ones a side at
     *  its cap still has are in that side's number already. What has no time is never added up, the larger lot counts. */
    fun together(a: PlayExportRules.Counted, b: PlayExportRules.Counted, cap: Int = CAP): PlayExportRules.Counted {
        fun more(x: PlayExportRules.Counted, y: PlayExportRules.Counted): Int {
            val has = x.times.toHashSet(); val from = if (x.times.size >= cap) x.times.min() else Long.MIN_VALUE
            return maxOf(x.count, x.times.size) + y.times.distinct().count { it !in has && it > from }
        }
        return PlayExportRules.Counted(maxOf(more(a, b), more(b, a)), (a.times + b.times).distinct().sorted().takeLast(cap))
    }

    /** A stretch of the diary: when the song started (seconds) and how long it was heard. */
    data class Heard(val t: Long, val secs: Double)

    /** When a play the diary alone knows of counted: as it was half heard, as the app counts it. The same on every device. */
    private fun half(h: Heard, length: Double) = h.t + (if (length > 0) length / 2 else 30.0).toLong()

    /** One song's times put right: [times] as kept, and a time for each stretch of the diary that was a play and has none (a
     *  song replaced by another copy of it lost its times). A play with both its own time and the diary's is one. */
    fun withDiary(times: List<Long>, diary: List<Heard>, length: Double): List<Long> {
        val out = java.util.TreeSet(times)
        val heard = diary.sortedBy { it.t }
        for ((i, h) in heard.withIndex()) {
            // until the song started again (or half a day: it can be paused for long)
            val end = minOf(heard.getOrNull(i + 1)?.t ?: Long.MAX_VALUE, h.t + h.secs.toLong() + 12 * 3600)
            if (end <= h.t) continue
            val made = half(h, length)
            val own = out.subSet(h.t, end).any { it != made }
            if (own) { if (made < end) out.remove(made) }
            else if (PlayRules.countsAsPlay(h.secs, length, 30.0)) out += made
        }
        return out.toList()
    }

    /** One song's entries (each its count and times: a song has one for each copy of it, and each device's own), put right
     *  together: a time that is in more than one stays in the first, and the diary's go to [main]. null: nothing to change. */
    fun tidy(entries: List<PlayExportRules.Counted>, diary: List<Heard>, length: Double, main: Int, cap: Int = CAP): List<PlayExportRules.Counted>? {
        if (entries.any { it.times.size >= cap }) return null   // (its times aren't all here any more: left as it is)
        val all = entries.flatMap { it.times }.distinct()
        val right = withDiary(all, diary, length).toHashSet()
        val seen = HashSet<Long>()
        val out = entries.map { e -> e.times.distinct().sorted().filter { it in right && seen.add(it) } }.toMutableList()
        out[main] = (out[main] + (right - seen)).sorted()
        return out.map { PlayExportRules.Counted(it.size, it.takeLast(cap)) }.takeIf { it != entries }
    }
}
