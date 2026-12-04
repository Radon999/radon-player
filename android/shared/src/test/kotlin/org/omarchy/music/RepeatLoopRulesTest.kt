package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** Repeats: a song let play again with Repeat one, counted. */
class RepeatLoopRulesTest {
    private val a = Track("1", title = "1997", artist = "Saint Motel")
    private val b = Track("2", title = "Blood", artist = "K.Flay")

    @Test fun eachTimeASongPlaysAgainIsOneRepeatAndTheLongestRunIsKept() {
        var s = RepeatLoopRules.Saved()
        repeat(3) { s = RepeatLoopRules.add(s, a, "2026-11-17", 100) }
        s = RepeatLoopRules.broke(s)
        s = RepeatLoopRules.add(s, a, "2026-11-18", 200)
        s = RepeatLoopRules.add(s, b, "2026-11-18", 300)
        val top = RepeatLoopRules.top(s)
        assertEquals(listOf("1997" to 4, "Blood" to 1), top.map { it.first.track.title to it.second })
        assertEquals("three in a row, then one more another day", 3, top[0].first.best)
        assertEquals(5, RepeatLoopRules.total(s))
        assertEquals("only since a day", listOf("Blood" to 1, "1997" to 1), RepeatLoopRules.top(s, "2026-11-18").map { it.first.track.title to it.second })
    }

    @Test fun aSongsOtherCopyIsTheSameSong() {
        var s = RepeatLoopRules.add(RepeatLoopRules.Saved(), b, "2026-11-18", 1)
        s = RepeatLoopRules.add(s, Track("9", source = "file", title = "Blood", artist = "KFlay"), "2026-11-18", 2)
        assertEquals(1, s.songs.size); assertEquals(2, RepeatLoopRules.total(s))
    }

    @Test fun inWords() {
        assertEquals("#1 · 50 · 12 in a row", RepeatLoopRules.line(1, 50, 12))
        assertEquals("#2 · 1", RepeatLoopRules.line(2, 1, 1))
        assertEquals("2 songs let play again 5 times with Repeat one", RepeatLoopRules.summary(2, 5))
        assertEquals("1,204 plays", RepeatLoopRules.plays(1204)); assertEquals("", RepeatLoopRules.plays(0))
    }

    @Test fun onlyASongLetPlayAgainMoreThanOnceInThoseDaysIsOnRepeat() {
        fun t(n: String) = Track(n, title = n, artist = "A")
        var s = RepeatLoopRules.Saved()
        // "Old": five times, long ago. "Once": a single repeat this month. "Twice" and "Often": really on repeat this month.
        repeat(5) { s = RepeatLoopRules.add(s, t("Old"), "2026-01-0${it + 1}", 1L) }
        s = RepeatLoopRules.add(s, t("Once"), "2026-11-20", 2L)
        s = RepeatLoopRules.add(s, t("Old"), "2026-11-21", 3L)
        repeat(2) { s = RepeatLoopRules.add(s, t("Twice"), "2026-11-22", 4L) }
        repeat(4) { s = RepeatLoopRules.add(s, t("Often"), "2026-11-2${it + 3}", 5L) }
        // this month: not the one repeated once, nor the old favourite that came round once more
        assertEquals(listOf("Often" to 4, "Twice" to 2), RepeatLoopRules.onRepeat(s, since = "2026-11-05").map { it.first.track.title to it.second })
        // ever: the old favourite counts with all its days
        assertEquals(listOf("Old" to 6, "Often" to 4, "Twice" to 2), RepeatLoopRules.onRepeat(s).map { it.first.track.title to it.second })
        // a time long ago: only what was repeated then
        assertEquals(listOf("Old" to 5), RepeatLoopRules.onRepeat(s, since = "2026-01-01", until = "2026-02-01").map { it.first.track.title to it.second })
        // every one of them is in the Repeats tab's list for those days, with the same count
        val tab = RepeatLoopRules.top(s, "2026-11-05").associate { it.first.track.title to it.second }
        for ((l, n) in RepeatLoopRules.onRepeat(s, since = "2026-11-05")) assertEquals(n, tab[l.track.title])
    }
}
