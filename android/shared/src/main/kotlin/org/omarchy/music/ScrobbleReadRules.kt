package org.omarchy.music

/** (8.4.57, the owner's: the DJ used a lot of battery and mobile data) How far back Last.fm is asked for scrobbles when
 *  your history is read again (about every DJ set). Last.fm takes scrobbles up to two weeks late, so the last two weeks
 *  used to be fetched again every time. Now that full look back is done once a day; in between only the last day is
 *  asked for (a scrobble sent a few hours late is still found at once; a later one, at the daily read). Pure. */
object ScrobbleReadRules {
    const val DEEP_EVERY = 86_400L
    const val LATE = 14 * 86_400L
    const val OVERLAP = 86_400L

    /** Whether this read looks back the full two weeks: never read before, or the last full read is a day old. */
    fun deep(until: Long, deep: Long, end: Long): Boolean = until <= 0 || end - deep >= DEEP_EVERY

    /** From when to ask: the period's [start] the first time; else two weeks or a day before what's kept ([until]). */
    fun from(start: Long, until: Long, deep: Long, end: Long): Long =
        if (until <= 0) start else maxOf(start, until - (if (deep(until, deep, end)) LATE else OVERLAP))
}
