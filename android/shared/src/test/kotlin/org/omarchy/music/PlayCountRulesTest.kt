package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.PlayExportRules.Counted

/** (The owner's: Radon Player History had 200 plays of a song played 25 times, and 32 of ones hardly played) A play is counted once,
 *  however many times two devices sync and whatever became of the record of the last sync. */
class PlayCountRulesTest {
    private fun plays(count: Int, vararg at: Long) = mapOf("plays.json" to
        """{"t":{"plays":$count,"last":9,"at":[${at.joinToString(",")}]}}""")
    private fun sync(base: Map<String, String>?, a: Map<String, String>, b: Map<String, String>): Map<String, String> =
        SyncMerge.mergeAll(base?.mapValues { JSON.parseToJsonElement(it.value) }, a.mapValues { JSON.parseToJsonElement(it.value) },
            b.mapValues { JSON.parseToJsonElement(it.value) }, true).mapValues { it.value.toString() }
    private fun count(m: Map<String, String>) = JSON.parseToJsonElement(m.getValue("plays.json"))["t"]["plays"].long

    @Test fun syncingWithNoRecordOfTheLastOneAddsNothing() {
        // one play that has lost its time, and three with theirs: it was 1, 2, 4, 8, 16, 32 plays after five syncs
        for (start in listOf(plays(1), plays(4, 1, 2, 3))) {
            var m = start
            repeat(5) { m = sync(null, m, m) }
            assertTrue("${count(start)} became ${count(m)}", count(m)!! <= count(start)!!)
        }
    }

    @Test fun anOldRecordOfTheLastSyncAddsNothing() {
        val old = plays(1, 1); var m = plays(3, 1, 2, 3)
        repeat(6) { m = sync(old, m, m) }
        assertEquals(3L, count(m))
    }

    @Test fun whatEachSidePlayedIsAddedUpOnce() {
        val old = plays(2, 1, 2)
        val m = sync(old, plays(3, 1, 2, 10), plays(4, 1, 2, 20, 21))
        assertEquals(5L, count(m)); assertEquals(5L, count(sync(old, m, plays(4, 1, 2, 20, 21))))
        // a count another device still has doubled doesn't come back
        assertEquals(3L, count(sync(null, plays(3, 1, 2, 3), plays(200, 1, 2, 3))))
    }

    @Test fun skipsKeepWhatHasNoTimeButNeverAddItUp() {
        val e = PlayCountRules.together(Counted(5, listOf(1, 2)), Counted(6, listOf(2, 3, 4)))
        assertEquals(Counted(7, listOf(1, 2, 3, 4)), e)
        assertEquals(e, PlayCountRules.together(e, e)); assertEquals(e, PlayCountRules.together(e, Counted(5, listOf(1, 2))))
    }

    @Test fun aSongPlayedMoreThanTheTimesKept() {
        val a = Counted(700, (201L..700L).toList())
        val b = Counted(703, (204L..703L).toList())
        assertEquals(703, PlayCountRules.together(a, b).count); assertEquals(500, PlayCountRules.together(a, b).times.size)
        assertEquals(705, PlayCountRules.together(Counted(702, (203L..700L).toList() + listOf(801L, 802L)), b).count)
        assertEquals("a play from long ago is in its number already", 700, PlayCountRules.together(a, Counted(2, listOf(5, 6))).count)
        assertEquals(700, PlayCountRules.trusted(a).count)
    }

    private fun h(t: Long, secs: Double) = PlayCountRules.Heard(t, secs)
    @Test fun theDiaryGivesBackTheTimesThatWereLost() {
        // played at 1000 (its time kept, 1100) and at 5000 (lost); 9000 was skipped after a moment
        val d = listOf(h(1000, 200.0), h(5000, 190.0), h(9000, 12.0))
        assertEquals(listOf(1100L, 5100L), PlayCountRules.withDiary(listOf(1100), d, 200.0))
        // again, or after the other device brought the play's own time: still two
        assertEquals(listOf(1100L, 5100L), PlayCountRules.withDiary(listOf(1100, 5100), d, 200.0))
        assertEquals(listOf(1100L, 5107L), PlayCountRules.withDiary(listOf(1100, 5100, 5107), d, 200.0))
        // on repeat, three in a row
        assertEquals(listOf(100L, 300L, 500L), PlayCountRules.withDiary(listOf(300), listOf(h(0, 200.0), h(200, 200.0), h(400, 200.0)), 200.0))
    }

    @Test fun aDoubledCountIsPutRight() {
        // 200 plays, 25 with a time: 25. A song never played by anyone's record: none
        val at = (1L..25L).map { it * 1000 }
        assertEquals(listOf(Counted(25, at)), PlayCountRules.tidy(listOf(Counted(200, at)), emptyList(), 240.0, 0))
        assertEquals(listOf(Counted(0, emptyList())), PlayCountRules.tidy(listOf(Counted(32, emptyList())), emptyList(), 240.0, 0))
        assertNull("nothing to put right", PlayCountRules.tidy(listOf(Counted(25, at)), emptyList(), 240.0, 0))
        // one song kept twice (each device's copy) with the same plays in both: each once; the diary's go to the main one
        assertEquals(listOf(Counted(2, listOf(1000, 2000)), Counted(2, listOf(3000, 90120))),
            PlayCountRules.tidy(listOf(Counted(2, listOf(1000, 2000)), Counted(3, listOf(1000, 2000, 3000))), listOf(h(90000, 240.0)), 240.0, 1))
        assertNull(PlayCountRules.tidy(listOf(Counted(700, (1L..500L).toList())), emptyList(), 240.0, 0))
    }

    @Test fun heardToTheEndGoesByItsTimes() {
        val f = java.io.File(java.nio.file.Files.createTempDirectory("heard-out").toFile(), "skips.json")
        f.writeText("""{"a|b":{"skips":64,"full":96,"last_skip":5,"track":{"id":"t","source":"local","title":"Lantern","artist":"Brindlewood"},"skips_at":[4,5],"full_at":[1,2,3]}}""")
        val s = SongStats(f).also { it.skipsFrom = 1 }
        assertEquals(listOf(2 to 3), s.rows().map { it.second to it.third })
        assertEquals(3, s.kept().single().full)
    }

    @Test fun aSongDraggedToItsEndWasNotHeard() {
        assertTrue(PlayRules.heardToEnd(200.0, 200.0)); assertTrue(!PlayRules.heardToEnd(5.0, 200.0))
        assertTrue("picked up near its end, and heard from there", PlayRules.heardToEnd(48.0, 200.0, 150.0))
        assertTrue(PlayRules.heardToEnd(0.0, 0.0))
    }
}
