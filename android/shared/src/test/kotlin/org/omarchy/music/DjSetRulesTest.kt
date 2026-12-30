package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class DjSetRulesTest {
    private fun set(n: Int, kind: String = "throwback") = DjSetRules.Played(kind, "Throwback", "2019", "Back to 2019.", at = n * 100L, n = n)

    @Test fun theHeadingSaysWhichOneItWas() {
        assertEquals("Throwback · 2019", DjSetRules.title("Throwback", "2019"))
        assertEquals("Your genre · indie rock", DjSetRules.title("Your genre", "indie rock"))
        assertEquals("Happy songs", DjSetRules.title("Happy songs", "Happy"))
        assertEquals("Streaks", DjSetRules.title("Streaks", ""))
        assertEquals("Owl city", DjSetRules.title("", "owl city"))
    }

    @Test fun aSetIsInTheHistoryOnce() {
        val a = DjSetRules.plus(emptyList(), set(1))
        assertSame(a, DjSetRules.plus(a, set(1)))
        assertEquals(listOf(1, 2), DjSetRules.plus(a, set(2)).map { it.n })
        assertEquals("another run's first set", 2, DjSetRules.plus(a, set(1, "decade")).size)
        assertEquals(DjSetRules.KEEP, (1..300).fold(emptyList<DjSetRules.Played>()) { l, n -> DjSetRules.plus(l, set(n)) }.size)
    }

    @Test fun theQueuesSetsInOrderWithTheirSongsLeft() {
        // (a song you queued, 0, isn't a set; nor is what's left of the one that's on)
        assertEquals(listOf(4 to 3, 5 to 1), DjSetRules.queued(listOf(0, 3, 3, 4, 4, 0, 4, 5), now = 3))
        assertEquals(emptyList<Pair<Int, Int>>(), DjSetRules.queued(listOf(3, 3), now = 3))
    }

    @Test fun theOneSwitchItUpPlaysSaysSo() {
        fun set(n: Int) = DjSetRules.Coming("k$n", "Kind $n", "", n)
        val a = DjSetRules.Ahead(listOf(set(6)), listOf(set(5), set(1)), switchAt = 1)
        assertEquals("6 songs, in the queue", a.note(0))
        assertEquals("5 songs, picked and waiting", a.note(1))
        assertEquals("1 song, picked and waiting · Switch it up plays this", a.note(2))
        assertEquals("k1", a.switch!!.kind)
        assertNull(a.copy(switchAt = -1).switch)
    }

    @Test fun kindsAskedForWithAnArtistHaveANameToo() {
        assertEquals("Most played", DjSetRules.named("mostplayedby:Owl City"))
        assertEquals("Top songs", DjSetRules.named("topby:5:Owl City"))
        assertNull(DjSetRules.named("throwback"))
        assertNull(DjSetRules.named("mood:Happy"))
    }
}
