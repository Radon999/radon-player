package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The kinds of set that go by every song you've played and by your own songs' genres, playing from everything:
 *  rediscover, most played, your genre. The songs played here and the songs saved are the test's own, put in for the
 *  test and taken out after it. */
class DjLastKindsTest {
    private val day = 86_400L

    private fun song(group: String, i: Int) = Track("lastkinds-${group.lowercase()}-$i", "ytm", "$group song $i", "$group band $i")

    /** With songs played here (each with how often) and a listening history of the test's own. */
    private fun <T> withPlayed(played: List<Pair<Track, Int>>, history: List<Heard>, block: () -> T): T {
        Harness.ctx
        assertTrue("nothing is counted for Most played in a test", Stats.songs.isEmpty())
        Harness.ui { for ((t, n) in played) Music.plays.items[t.id] = PlayEntry(n, 0.0, t) }
        Dj.playFrom(null, null)   // from everything
        Dj.historyStandIn = { history }
        Dj.retaste()
        try { return block() } finally {
            Dj.historyStandIn = null
            Harness.ui { for ((t, _) in played) Music.plays.items.remove(t.id) }
            Dj.retaste()
        }
    }

    private fun only(kind: String, vararg groups: String, check: (Dj.Built) -> Unit = {}) {
        repeat(8) {
            val b = Dj.build(kind = kind)
            assertNotNull("a $kind set can be made", b)
            try {
                assertEquals(kind, b!!.kind)
                assertTrue("${b.songs.size} songs", b.songs.size in 3..Dj.SET)
                assertTrue("$kind: ${b.songs.map { it.title }}", b.songs.all { s -> groups.any { s.title.startsWith("$it song") } })
                assertEquals("no song twice", b.songs.size, b.songs.map { songKey(it) }.toSet().size)
                check(b)
            } finally { Dj.discard(b!!.id) }
        }
    }

    /** Songs played a lot but not for months, songs played a lot these days, songs played twice long ago, and songs
     *  played here once that the history knows nothing of. */
    private fun <T> withOldAndNew(block: () -> T): T {
        val now = System.currentTimeMillis() / 1000
        val shelved = (1..8).map { song("Shelved", it) }; val current = (1..8).map { song("Current", it) }
        val twice = (1..4).map { song("Twice", it) }; val unheard = (1..4).map { song("Unheard", it) }
        val history = ArrayList<Heard>()
        for (t in shelved) for (k in 0..4) history += Heard(now - (100 + 10 * k) * day, t.artist, t.title)
        for (t in current) for (k in 2..6) history += Heard(now - k * day, t.artist, t.title)
        for (t in twice) for (k in 0..1) history += Heard(now - (200 + k) * day, t.artist, t.title)
        return withPlayed(shelved.map { it to 5 } + current.map { it to 5 } + twice.map { it to 2 } + unheard.map { it to 1 }, history, block)
    }

    @Test fun rediscoverIsWhatYouPlayedALotButNotForThreeMonths() = withOldAndNew { only("rediscover", "Shelved") }

    @Test fun mostPlayedFromEverythingIsOnlySongsYourListeningHasPlaysOf() = withOldAndNew { only("mostplayed", "Shelved", "Current", "Twice") }

    @Test fun yourGenreIsYourOwnSongsOfAGenreYouPlayAndNeverOneWithTooFewSongs() {
        Harness.ctx
        fun saved(group: String, i: Int, genre: String) = LibEntry(id = "lastkinds-${group.lowercase()}-$i", source = "ytm",
            title = "$group song $i", artist = "$group band $i", file = "/music/test/lastkinds-${group.lowercase()}-$i.flac",
            format = "flac", added = 1.0, genre = genre)
        val gaze = (1..8).map { saved("Gaze", it, "Shoegaze") }; val polka = (1..2).map { saved("Polka", it, "Polka") }
        val now = System.currentTimeMillis() / 1000
        val history = (gaze + polka).flatMap { e -> (2..4).map { k -> Heard(now - k * day, e.artist, e.title) } }
        Harness.ui { for (e in gaze + polka) Music.lib.items[e.id] = e }
        try {
            withPlayed(emptyList(), history) {
                only("genre", "Gaze") { b -> assertTrue(b.line, b.line.lowercase().contains("shoegaze")) }
            }
        } finally { Harness.ui { for (e in gaze + polka) Music.lib.items.remove(e.id) }; Dj.retaste() }
    }

    /** (The owner's, 30 Dec 2026) Alternative is what's played most: every other genre still has its set before it comes back. */
    @Test fun theGenresTakeTurns() {
        Harness.ctx
        val groups = mapOf("Alt" to "Alternative", "Jazzy" to "Jazz", "Folky" to "Folk", "Metals" to "Metal", "Poppy" to "Pop")
        fun saved(group: String, i: Int) = LibEntry(id = "turns-${group.lowercase()}-$i", source = "ytm", title = "$group song $i", artist = "$group band $i",
            file = "/music/test/turns-${group.lowercase()}-$i.flac", format = "flac", added = 1.0, genre = groups.getValue(group))
        val mine = groups.keys.flatMap { g -> (1..8).map { saved(g, it) } }
        val now = System.currentTimeMillis() / 1000
        val history = mine.filter { it.genre == "Alternative" }.flatMap { e -> (2..9).map { k -> Heard(now - k * day, e.artist, e.title) } }
        Harness.ui { for (e in mine) Music.lib.items[e.id] = e }
        try {
            withPlayed(emptyList(), history) {
                val turns = List(groups.size * 2) {
                    val b = Dj.build(kind = "genre")!!
                    val g = groups.entries.single { (k, _) -> b.songs.all { s -> s.title.startsWith("$k song") } }.value
                    assertTrue(b.line, b.line.lowercase().contains(g.lowercase()))
                    if (g != "Alternative") assertTrue("not played a lot lately: ${b.line}", "lately" !in b.line)
                    Dj.commit(b.id); g
                }
                assertEquals("$turns", groups.values.toSet(), turns.take(groups.size).toSet())
                assertEquals("the same turns again", turns.take(groups.size), turns.drop(groups.size))
                // a set let go unplayed doesn't use up a turn
                val b = Dj.build(kind = "genre")!!; Dj.discard(b.id); val c = Dj.build(kind = "genre")!!
                assertEquals(b.songs[0].title.substringBefore(" song"), c.songs[0].title.substringBefore(" song")); Dj.discard(c.id)
            }
        } finally { Harness.ui { for (e in mine) Music.lib.items.remove(e.id) }; Dj.retaste() }
    }

    /** (The owner's, 30 Dec 2026) "even after a restart, the DJ remembers… every set it's gone through": the app closed and
     *  opened again after every set, the kinds still all have their turn before one comes back, and no song does. */
    @Test fun aRestartDoesntStartTheKindsOver() {
        Harness.ctx
        val songs = Harness.files("restart", 90)
        Dj.historyStandIn = { emptyList() }; Dj.retaste(); Dj.playFrom("the restart list", songs)
        fun written() = PrefsStore(Harness.ctx, "radon-2").load()   // (what a new start of the app reads)
        fun next(): Dj.Built {
            val b = Dj.build()!!; Dj.commit(b.id)
            Harness.until("${b.kind} is written down") { NoRepeat.decode(written()["dj_kind_history"] as? String ?: "").lastOrNull() == b.kind }
            Dj.asAfterRestart(); return b
        }
        try {
            // until one comes back: that many kinds can be made of these songs
            val kinds = ArrayList<String>()
            while (kinds.size < 60) { val k = next().kind; if (k in kinds) break; kinds += k }
            assertTrue("several kinds: $kinds", kinds.size in 2..59)   // (of songs with no tags and never played: a mix, and the ones not played yet)
            val after = List(kinds.size * 5) { next().kind }
            for (round in after.chunked(kinds.size)) assertEquals("each once, though the app was closed after every one: $after", round.size, round.toSet().size)
            // the songs of a set played stay out too
            val b = Dj.build()!!; Dj.commit(b.id); Dj.played(b.songs)
            Harness.until("its songs are written down") { b.songs.all { t -> TrackKey.of(t).entry() in (written()["dj_recent_songs"] as? String ?: "").split('\n') } }
            Dj.asAfterRestart(); Dj.loadRecent()
            assertTrue("remembered", b.songs.all { Dj.anyUsed(listOf(it)) })
        } finally { Dj.historyStandIn = null; Dj.playFrom(null, null); Dj.retaste() }
    }
}
