package org.omarchy.music

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.0.4, the owner's) What is added up by name (last played, listening time, repeats, the DJ's counts) is each song's
 *  own when one artist has two songs of one name. Made-up songs. */
class NamesApartTest {
    private val old = Track("a", source = "file", title = "Clouds", artist = "Made Up Band", album = "First Songs EP", duration = 251.0, file = "/m/a.flac")
    private val session = Track("b", source = "file", title = "Clouds", artist = "Made Up Band", album = "Later Sessions", duration = 198.0, file = "/m/b.flac")
    private val single = old.copy(id = "c", album = "Best Of", duration = 252.0)      // the same recording on a compilation
    private val base = statsKey("Clouds", "Made Up Band")

    @Test fun onlyTwoSongsAreToldApart() {
        assertTrue("one song on two albums is one", NamesApart(listOf(old, single)).empty)
        assertTrue("one whose length isn't known can't be told", NamesApart(listOf(old, session.copy(duration = 0.0))).empty)
        val one = NamesApart(listOf(old))
        assertEquals(base, one.key(session)); assertNull(one.song("Clouds", "Made Up Band", "Later Sessions"))
        val two = NamesApart(listOf(old, single, session), main = { it.id == "a" })
        assertEquals("the one played most has the plain key", base, two.key(old))
        assertEquals("the compilation's copy is that song", base, two.key(single))
        assertTrue(two.key(session) != base)
        assertEquals(base, NamesApart.plain(two.key(session)))
        assertEquals("a play that names its album", two.key(session), two.key("Clouds", "Made Up Band", "Later Sessions"))
        assertEquals("one that names none is the main one's", base, two.key("Clouds", "Made Up Band", ""))
        assertEquals("b", two.song("Clouds", "Made Up Band", "Later Sessions")?.id)
        assertEquals("b", two.of(two.key(session))?.id); assertEquals("a", two.of(base)?.id)
        assertEquals("another artist's song of that name is left as it is", statsKey("Clouds", "Somebody"), two.key("Clouds", "Somebody", "Later Sessions"))
        assertEquals("the other way round", base, NamesApart(listOf(old, session), main = { it.id == "b" }).key(session))
    }

    @Test fun theDjCountsEachOnItsOwn() {
        val apart = NamesApart(listOf(old, session), main = { it.id == "a" })
        val zone = ZoneId.of("UTC"); val now = LocalDate.of(2026, 12, 27).atStartOfDay(zone).toEpochSecond()
        val plays = List(5) { Heard(now - 400 * 86_400L - it, "Made Up Band", "Clouds", "First Songs EP") } + Heard(now - 60, "Made Up Band", "Clouds", "Later Sessions")
        val c = TasteRules.count(plays, now, 12, LocalDate.of(2026, 12, 27), zone, { apart.key(it.title, it.artist, it.album) }) { emptyList() }
        assertEquals(5, c.count[apart.key(old)]); assertEquals(1, c.count[apart.key(session)])
        assertEquals("not played lately, though the other was", now - 400 * 86_400L, c.last[apart.key(old)])
        assertEquals(now - 60, c.last[apart.key(session)])
    }

    @Test fun eachHasItsOwnRepeats() {
        var s = RepeatLoopRules.Saved()
        repeat(3) { s = RepeatLoopRules.add(s, old, "2026-12-01", 1) }
        repeat(2) { s = RepeatLoopRules.add(s, session, "2026-12-02", 2) }
        assertEquals("a run is one song's", 2, s.run)
        s = RepeatLoopRules.add(s, single, "2026-12-03", 3)
        assertEquals(4, RepeatLoopRules.of(s, old)?.n); assertEquals(2, RepeatLoopRules.of(s, session)?.n)
        assertEquals(listOf(4, 2), RepeatLoopRules.top(s).map { it.second })
        val sum = RepeatFactsRules.summary(s, "", "", 10)!!
        assertEquals("the month's most repeated is one song's count, not both's", 4, sum.months.single().third)
    }

    @Test fun theRepeatsInAHistoryAreEachSongsToo() {
        val apart = NamesApart(listOf(old, session), main = { it.id == "a" })
        fun play(t: Long, album: String) = RepeatFactsRules.Play("Clouds", "Made Up Band", t, 200.0, album)
        val plays = listOf(play(1000, "First Songs EP"), play(1200, "First Songs EP"), play(1400, "Later Sessions"), play(1600, "Later Sessions"), play(1800, "Later Sessions"))
        val (songs, _) = RepeatLoopRules.fromHistory(listOf(plays), { "2025-01-01" }, { 9 }, "", apart)
        assertEquals("one after the other is no repeat", 3, songs.values.sumOf { it.n })
        val kept = RepeatLoopRules.Saved(imports = songs)
        val all = RepeatLoopRules.all(kept)
        assertEquals(1, RepeatLoopRules.of(all, old)?.n); assertEquals(2, RepeatLoopRules.of(all, session)?.n)
        // counted here since, the other one first: each is added to its own
        var s = RepeatLoopRules.add(kept, session, "2026-12-01", 5); s = RepeatLoopRules.add(s, old, "2026-12-02", 6)
        val both = RepeatLoopRules.all(s)
        assertEquals(2, both.songs.size)
        assertEquals(2, RepeatLoopRules.of(both, old)?.n); assertEquals(3, RepeatLoopRules.of(both, session)?.n)
        // only the second one in the history: it's found, and the first has none
        val only = RepeatLoopRules.all(RepeatLoopRules.Saved(imports = RepeatLoopRules.fromHistory(listOf(plays.drop(2)), { "2025-01-01" }, { 9 }, "", apart).first))
        assertEquals(2, RepeatLoopRules.of(only, session)?.n); assertNull(RepeatLoopRules.of(only, old))
        // a history from before this (no album kept): it goes to the first of the two, never to both
        val before = RepeatLoopRules.all(s.copy(imports = RepeatLoopRules.fromHistory(listOf(plays), { "2025-01-01" }, { 9 }, "").first))
        assertEquals("four in the history (as it was counted), two here", 6, before.songs.values.sumOf { it.n })
    }

    @Test fun aStreamThatIsAnotherSongStaysInMostPlayed() {
        data class Row(val id: String, val yours: Boolean, val other: Boolean = false)
        fun ids(rows: List<Row>) = MostPlayedRules.oneEach(rows, { it.yours }, { base }, { it.id }, { null }, { it.other }).map { it.id }
        assertEquals(listOf("file", "other song"), ids(listOf(Row("file", true), Row("same song", false), Row("other song", false, other = true))))
    }
}
