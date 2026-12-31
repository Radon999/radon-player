package org.omarchy.music

import java.io.IOException
import java.net.URLDecoder
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PicturesTest {
    private val geniusArtists = """{"response":{"sections":[{"hits":[
        {"result":{"id":1,"name":"Joji","image_url":"https://images.genius.com/joji.png","url":"https://genius.com/artists/Joji"}},
        {"result":{"id":2,"name":"Jojinooo","image_url":"https://assets.genius.com/images/default_cover_image.png"}}]}]}}"""
    private val geniusBio = """{"response":{"artist":{"description":{"plain":"Joji makes music."}}}}"""
    private val geniusAlbums = """{"response":{"sections":[{"hits":[
        {"result":{"name":"Nectar","cover_art_url":"https://images.genius.com/nectar.png","artist":{"name":"Joji"}}},
        {"result":{"name":"Joji - Nectar (Traducción al Español)","cover_art_url":"https://images.genius.com/es.png",
                   "artist":{"name":"Genius Traducciones al Español"}}}]}]}}"""
    private val wikiArtist = """{"query":{"pages":{
        "9":{"index":2,"title":"Joji (disambiguation)","pageprops":{"disambiguation":""}},
        "7":{"index":1,"title":"Joji (musician)","extract":"George Miller, known as Joji, is a singer.",
             "original":{"source":"https://upload.wikimedia.org/joji.png"},
             "pageprops":{"wikibase-shortdesc":"Japanese-Australian musician"}}}}}"""
    private val wikiAlbum = """{"query":{"pages":{"5":{"index":1,"title":"Nectar (Joji album)","extract":"Nectar is an album.",
        "pageprops":{"wikibase-shortdesc":"2020 studio album by Joji","page_image":"Joji_-_Nectar.png"}}}}}"""
    private val wikiFile = """{"query":{"pages":{"-1":{"imageinfo":[{"url":"https://upload.wikimedia.org/nectar.png"}]}}}}"""
    private val google = """{"items":[{"link":"https://example.com/g1.jpg","image":{"thumbnailLink":"https://example.com/t1.jpg"}},
        {"link":"https://example.com/g2.jpg"}]}"""

    private var down = setOf<String>()
    private var deezerOn = false
    private var deezerBusy = false
    private val calls = ArrayList<String>()
    private var keys = mapOf<String, String>()

    private fun answer(url: String): JsonElement {
        calls += url
        if (down.any { it in url.substringAfter("//").substringBefore("/") }) throw IOException("unreachable")
        val u = URLDecoder.decode(url, "UTF-8")
        return JSON.parseToJsonElement(when {
            "api.deezer.com" in url && deezerBusy -> """{"error":{"type":"Exception","message":"busy","code":100}}"""
            "api.deezer.com" in url -> if (deezerOn) """{"data":[{"name":"Joji","picture_xl":"https://cdn-images.dzcdn.net/images/artist/j/1000x1000.jpg"}]}""" else """{"data":[]}"""
            "googleapis" in url -> google
            "/api/search/artist" in url -> geniusArtists
            "/api/search/album" in url -> geniusAlbums
            "/api/artists/" in url -> geniusBio
            "prop=imageinfo" in u -> wikiFile
            Regex("gsrsearch=[^&]*album").containsMatchIn(u) -> wikiAlbum
            else -> wikiArtist
        })
    }

    @Before fun setUp() {
        Pictures.fetch = { url, _ -> answer(url) }
        Pictures.keys = { keys }
        Pictures.bioPick = { bioPick }
    }
    private var bioPick = ""

    /** (9.0.5) Forrest had the bio of FØRREST, a band from Kyiv: a name only close to theirs is someone else's. */
    @Test fun aBioOfSomeoneElseIsNotShown() {
        val a = Pictures.artist("Jojii", refresh = true)
        assertEquals("" to "", a.bio to a.image)
    }

    @Test fun theBioYouPickedIsShown() {
        assertEquals("Wikipedia", Pictures.artist("Joji", refresh = true).bioFrom)
        assertTrue("nothing changed: not asked again", !Pictures.checkBio("Joji"))
        bioPick = ArtistBioRules.genius("1")
        assertTrue(Pictures.checkBio("Joji"))
        assertEquals("Joji makes music." to "Genius", Pictures.known("Joji")!!.let { it.bio to it.bioFrom })
        assertEquals("and kept when they're looked up again", "Genius", Pictures.artist("Joji", refresh = true).bioFrom)
        bioPick = ArtistBioRules.wikipedia("Joji (musician)")
        assertTrue(Pictures.checkBio("Joji"))
        assertEquals("Wikipedia", Pictures.known("Joji")!!.bioFrom)
        down = setOf("genius"); bioPick = ArtistBioRules.genius("1")
        assertTrue("out of reach: what's kept stays", !Pictures.checkBio("Joji"))
        assertEquals("Wikipedia", Pictures.known("Joji")!!.bioFrom)
        bioPick = ArtistBioRules.NONE
        assertTrue(Pictures.checkBio("Joji"))
        assertEquals("", Pictures.known("Joji")!!.bio)
    }

    @Test fun biosToPickFrom() {
        val got = Pictures.bioChoices("Joji")
        assertEquals(listOf("wiki:Joji (musician)", "genius:1", "genius:2"), got.map { it.pick })
        assertTrue(got.all { it.text.isNotEmpty() })
    }

    @Test fun withoutAGoogleKeyGeniusThenWikipedia() {
        val a = Pictures.artist("Joji", refresh = true)
        assertEquals("https://images.genius.com/joji.png" to "Genius", a.image to a.imageFrom)
        assertEquals("Wikipedia", a.bioFrom)
        assertTrue(a.bio.startsWith("George Miller"))
        assertTrue(calls.none { "googleapis" in it })
    }

    @Test fun googleFirstWithAKey() {
        keys = mapOf("google_key" to "k", "google_cx" to "cx")
        val a = Pictures.artist("Joji", refresh = true)
        assertEquals("https://example.com/g1.jpg" to "Google", a.image to a.imageFrom)
    }

    @Test fun aServiceThatIsDownIsSkipped() {
        keys = mapOf("google_key" to "k", "google_cx" to "cx")
        down = setOf("googleapis", "genius")
        val a = Pictures.artist("Joji", refresh = true)
        assertEquals("https://upload.wikimedia.org/joji.png" to "Wikipedia", a.image to a.imageFrom)
        down = setOf("wikipedia")
        val b = Pictures.artist("Joji", refresh = true)
        assertEquals("Joji makes music." to "Genius", b.bio to b.bioFrom)
    }

    @Test fun keptAndAskedOnce() {
        Pictures.artist("Kept Artist", refresh = true)
        val n = calls.size
        Pictures.artist("KEPT artist")
        assertEquals(n, calls.size)
    }

    @Test fun coverChoicesInOrder() {
        keys = mapOf("google_key" to "k", "google_cx" to "cx")
        val got = Pictures.coverChoices("Joji", "Nectar (Deluxe)")
        assertEquals(listOf("Google" to "https://example.com/g1.jpg", "Google" to "https://example.com/g2.jpg",
            "Genius" to "https://images.genius.com/nectar.png", "Wikipedia" to "https://upload.wikimedia.org/nectar.png"),
            got.map { it.from to it.url })
        Pictures.chooseCover("Joji, Rei", "Nectar", got[2].url)
        assertEquals("https://images.genius.com/nectar.png", Pictures.cover("joji", "Nectar (Deluxe Edition)"))
    }

    @Test fun aFileThatIsAnotherArtistsCoverIsNotShown() {
        // One scratch file picked for two artists' albums (the old PC app's): shown for neither.
        val scratch = "file:///C:/omarchy-music/cache/single-cover.jpg"
        Pictures.chooseCover("Trust Sigrid", "Their Album", scratch)
        Pictures.chooseCover("Trust AJR", "The Maybe Man", scratch)
        assertEquals("", Pictures.cover("Trust Sigrid", "Their Album"))
        assertEquals("", Pictures.cover("Trust AJR", "The Maybe Man"))
        // Its own picture again: shown, and the other's file is only its own now.
        Pictures.chooseCover("Trust Sigrid", "Their Album", "/covers/sigrid.jpg")
        assertEquals("/covers/sigrid.jpg", Pictures.cover("Trust Sigrid", "Their Album"))
        assertEquals(scratch, Pictures.cover("Trust AJR", "The Maybe Man"))
    }

    @Test fun biosLosePronunciationGuides() {
        assertEquals("Björk is a singer.\nMore.", Pictures.wikiText("Björk  ( BYURK, Icelandic: [pjœr̥k]; born 1965) is a singer.\nMore."))
        assertEquals("Tame Impala is a project.", Pictures.wikiText("Tame Impala ( TAYM im-PAHL-ə) is a project."))
        val keep = "Mac Miller (January 19, 1992 – September 7, 2018) was a rapper."
        assertEquals(keep, Pictures.wikiText(keep))
    }

    @Test fun deezerFirst() {
        deezerOn = true
        try {
            val a = Pictures.artist("Joji", refresh = true)
            assertEquals("https://cdn-images.dzcdn.net/images/artist/j/1000x1000.jpg" to "Deezer", a.image to a.imageFrom)
            assertTrue(a.bio.isNotEmpty())
        } finally { deezerOn = false }
    }

    /** Deezer busy: not kept as "no picture" for two weeks, asked again soon; old misses (before pacing) again once. */
    @Test fun deezerBusyIsAskedAgain() {
        deezerBusy = true
        try {
            val a = Pictures.artist("Sleep Token", refresh = true)
            assertTrue(a.failed)
            assertTrue(Pictures.settled(a))
            assertTrue(!Pictures.settled(a.copy(t = a.t - 3601)))
        } finally { deezerBusy = false }
        assertTrue(!Pictures.settled(Pictures.Artist(v = 2, t = System.currentTimeMillis() / 1000.0)))
        assertTrue(Pictures.settled(Pictures.Artist(image = "https://x/a.jpg", v = 2, t = 1.0)))
    }
}
