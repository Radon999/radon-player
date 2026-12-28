package org.omarchy.music

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** (9.1.9, the owner's) Last.fm out of reach: what was got from it before is used, and what's new is read once it's back.
 *  A stand-in answers for Last.fm; nothing is asked of the real one. */
class LastFmOfflineTest {
    private val asked = AtomicInteger()
    @Volatile private var online = true
    @Volatile private var plays = listOf<Pair<String, Long>>()
    @Volatile private var tags = """{"name":"rock","count":100}"""

    private fun answer(method: String): String = when (method) {
        "user.getInfo" -> """{"user":{"name":"offline-tester","playcount":"${plays.size}","registered":{"unixtime":"${now().toLong() - 3600}"}}}"""
        "user.getRecentTracks" -> """{"recenttracks":{"@attr":{"totalPages":"1","total":"${plays.size}"},"track":[${plays.joinToString(",") { (t, at) ->
            """{"name":"$t","artist":{"#text":"Kept Band"},"album":{"#text":"Kept Album"},"date":{"uts":"$at"}}""" }}]}}"""
        "artist.getTopTags" -> """{"toptags":{"tag":[$tags]}}"""
        "artist.getSimilar" -> """{"similarartists":{"artist":[{"name":"Band Alike","match":"0.9"}]}}"""
        else -> "{}"
    }

    @Before fun start() {
        Harness.ctx
        LastFm.standIn = { method, _ -> asked.incrementAndGet(); if (!online) throw java.io.IOException("no internet") else JSON.parseToJsonElement(answer(method)) }
        LastFm.testAccount("offline-tester")
        Wrapped.forgetProfile()
    }

    @After fun end() { LastFm.testAccount(null); LastFm.standIn = null; Wrapped.forgetProfile() }

    @Test fun yourHistoryIsThereWithNoInternet() {
        val t = now().toLong()
        plays = listOf("First kept song" to t - 1000, "Second kept song" to t - 500)
        assertEquals(2, Wrapped.allScrobbles(Harness.ctx).size)

        // The app started again with no internet
        online = false; Wrapped.forgetProfile()
        assertEquals(listOf("First kept song", "Second kept song"), Wrapped.allScrobbles(Harness.ctx).map { it.title })
        assertTrue(LastFm.away)
        val n = asked.get()
        assertEquals(2, Wrapped.allScrobbles(Harness.ctx).size)
        assertEquals("not asked again at once", n, asked.get())
        // …and the DJ's picture of your listening has them (it had none of Last.fm's offline)
        val stood = TasteService.historyStandIn
        TasteService.historyStandIn = null; TasteService.clear()
        try { assertTrue(Stats.statsKey("First kept song", "Kept Band") in TasteService.get().facts.count) }
        finally { TasteService.historyStandIn = stood; TasteService.clear() }

        // Back online, two minutes later: the new play is read (it wasn't until Wrapped was opened)
        online = true; plays = plays + ("Third new song" to t - 10); LastFm.testLater()
        assertEquals(listOf("First kept song", "Second kept song", "Third new song"), Wrapped.allScrobbles(Harness.ctx).map { it.title })
        assertFalse(LastFm.away)
    }

    @Test fun anArtistsTagsAreKept() {
        assertEquals(listOf("rock" to 100), LastFmKept.tags("Tagged Band"))
        online = false; LastFmKept.forget()   // read from its file, as after a start
        val n = asked.get()
        assertEquals(listOf("rock" to 100), LastFmKept.tags("tagged band"))
        assertEquals(n, asked.get())
        // One never asked about, with no internet: unknown, and not kept as "no tags"
        assertNull(LastFmKept.tags("Never Asked Band"))
        online = true; LastFm.testLater()
        assertEquals(listOf("rock" to 100), LastFmKept.tags("Never Asked Band"))
    }

    @Test fun artistsLikeAnArtistAreKept() {
        val was = Dj.similarStandIn
        Dj.similarStandIn = null
        try {
            assertEquals(listOf("Band Alike"), Dj.similarTo("Liked Band Of The Test").map { it.first })
            online = false
            val n = asked.get()
            assertEquals(listOf("Band Alike"), Dj.similarTo("Liked Band Of The Test").map { it.first })
            assertEquals(n, asked.get())
        } finally { Dj.similarStandIn = was }
    }
}
