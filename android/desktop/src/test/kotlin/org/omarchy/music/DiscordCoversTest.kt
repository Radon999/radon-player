package org.omarchy.music

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Test
import org.omarchy.music.ui.DiscordCoverDialog
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.songOptions

/** The cover Discord is given for a song of yours. Nothing here goes online. */
class DiscordCoversTest {
    /** A picture of soft shapes, the same for the same seed at every size. */
    private fun picture(seed: Int, side: Int = 600, type: String = "jpg"): ByteArray {
        val r = java.util.Random(seed * 7919L); val img = BufferedImage(side, side, BufferedImage.TYPE_INT_RGB)
        val waves = List(5) { doubleArrayOf(r.nextDouble() * 5 - 2.5, r.nextDouble() * 5 - 2.5, r.nextDouble() * 6.28) }
        for (y in 0 until side) for (x in 0 until side) {
            val v = 128 + waves.sumOf { (a, b, c) -> 24 * Math.cos(6.28 * (a * x + b * y) / side + c) }
            img.setRGB(x, y, Color(v.toInt().coerceIn(0, 255), (v * 0.8).toInt().coerceIn(0, 255), (255 - v).toInt().coerceIn(0, 255)).rgb)
        }
        return ByteArrayOutputStream().also { ImageIO.write(img, type, it) }.toByteArray()
    }

    /** The web, made up: albums and songs on Deezer and Genius, and the pictures that open. */
    private class Web { val deezerAlbums = ArrayList<Triple<String, String, String>>(); val geniusAlbums = ArrayList<Triple<String, String, String>>()
        val songs = ArrayList<List<String>>(); val pages = HashMap<String, ByteArray>(); val asked = ArrayList<String>(); var down = false; var time = 1_000_000L }

    private fun with(work: (Web) -> Unit) {
        Harness.ctx
        val w = Web(); val c = DiscordCovers
        val clock = c.clock; val opens = c.opens; val fetch = c.fetch
        val pictures = Pictures.fetch; val look = SongCovers.fetch; val service = SongCovers.fromService; val last = SongCovers.lastFmInfo
        fun q(s: String) = "\"" + s.replace("\"", "\\\"") + "\""
        try {
            c.clear()
            c.clock = { w.time }; c.opens = { u -> if (w.down) null else u in w.pages }; c.fetch = { u -> w.pages[u] }
            Pictures.fetch = { _, _ -> JSON.parseToJsonElement("{}") }; SongCovers.fromService = { null }; SongCovers.lastFmInfo = { _, _ -> null }
            SongCovers.fetch = { u, _ ->
                w.asked += java.net.URLDecoder.decode(u, "UTF-8")
                if (w.down) throw java.io.IOException("no network")
                JSON.parseToJsonElement(when {
                    "deezer.com/search/album" in u -> """{"data":[${w.deezerAlbums.joinToString { (t, a, p) -> """{"title":${q(t)},"artist":{"name":${q(a)}},"cover_xl":${q(p)}}""" }}]}"""
                    "genius.com/api/search/album" in u -> """{"response":{"sections":[{"hits":[${w.geniusAlbums.joinToString { (t, a, p) -> """{"result":{"name":${q(t)},"artist":{"name":${q(a)}},"cover_art_url":${q(p)}}}""" }}]}]}}"""
                    "deezer.com/search/track" in u -> """{"data":[${w.songs.joinToString { (t, a, al, p) -> """{"title":${q(t)},"artist":{"name":${q(a)}},"album":{"title":${q(al)},"cover_xl":${q(p)}}}""" }}]}"""
                    else -> "{}"
                })
            }
            work(w)
        } finally {
            c.clear(); c.clock = clock; c.opens = opens; c.fetch = fetch
            Pictures.fetch = pictures; SongCovers.fetch = look; SongCovers.fromService = service; SongCovers.lastFmInfo = last
        }
    }

    /** A song of yours by a band of the test's own (what's found is kept by artist and album). */
    private fun song(band: String, album: String, cover: ByteArray? = null, title: String = "Despair"): Track {
        val dir = File(Harness.ctx.filesDir, "discord-$band").apply { mkdirs() }
        cover?.let { File(dir, "cover.jpg").writeBytes(it) }
        return Track("file-discord-$band-$title", "file", title, band, album, file = File(dir, "$title.flac").apply { writeBytes(ByteArray(0)) }.path)
    }
    private fun shown(t: Track, want: String?) { DiscordCovers.of(t); Harness.until("$want for ${t.artist}, not ${DiscordCovers.of(t)}") { DiscordCovers.of(t) == want } }
    private fun nothing(t: Track) { DiscordCovers.of(t); Thread.sleep(500); assertEquals(null, DiscordCovers.of(t)) }

    /** The owner's song: on sessions of an album Deezer has, and not on Deezer itself. */
    @Test fun sessionsShowTheCoverOfTheirAlbum() = with { w ->
        w.deezerAlbums += Triple("Smoke + Mirrors Live", "Band One", "https://e/live.jpg"); w.deezerAlbums += Triple("Smoke + Mirrors", "Band One", "https://e/sm.jpg")
        w.pages["https://e/live.jpg"] = picture(1); w.pages["https://e/sm.jpg"] = picture(2)
        shown(song("Band One", "Smoke + Mirrors - Sessions", picture(2, 900, "png")), "https://e/sm.jpg")
        // with another picture in the file it's still the best there is
        w.deezerAlbums += Triple("Smoke + Mirrors", "Band Two", "https://e/sm2.jpg"); w.pages["https://e/sm2.jpg"] = picture(3)
        shown(song("Band Two", "Smoke and Mirrors Sessions", picture(4)), "https://e/sm2.jpg")
    }

    @Test fun theAlbumItselfIsAskedForOnceForAllItsSongs() = with { w ->
        w.deezerAlbums += Triple("Loom", "Band Three", "https://e/loom.jpg"); w.pages["https://e/loom.jpg"] = picture(5)
        shown(song("Band Three", "Loom"), "https://e/loom.jpg"); val n = w.asked.size
        shown(song("Band Three", "Loom", title = "Another"), "https://e/loom.jpg"); assertEquals(n, w.asked.size)
    }

    @Test fun geniusHasTheSessionsOwnCover() = with { w ->
        w.deezerAlbums += Triple("Loom", "Band Four", "https://e/l4.jpg"); w.pages["https://e/l4.jpg"] = picture(6)
        w.geniusAlbums += Triple("Loom - Sessions", "Band Four", "https://g/ls.jpg"); w.pages["https://g/ls.jpg"] = picture(7)
        shown(song("Band Four", "Loom - Sessions", picture(7, 800)), "https://g/ls.jpg")   // it's the one in the file
        // an album no shop sells
        w.geniusAlbums += Triple("Lost Tapes", "Band Five", "https://g/lt.jpg"); w.pages["https://g/lt.jpg"] = picture(8)
        shown(song("Band Five", "Lost Tapes"), "https://g/lt.jpg")
    }

    @Test fun nothingFoundOrAnAddressThatDoesntOpenShowsTheIcon() = with { w ->
        nothing(song("Band Six", "Nowhere - Demos", picture(9)))
        w.deezerAlbums += Triple("Gone", "Band Seven", "https://e/gone.jpg")   // (no picture there)
        nothing(song("Band Seven", "Gone"))
        // a streamed song's own cover shows at once, and is taken back
        val s = Track("s-gone", "ytm", "Despair", "Band Eight", thumb = "https://i.cdn/s.jpg")
        assertEquals("https://i.cdn/s.jpg", DiscordCovers.of(s)); shown(s, null)
    }

    /** The owner's: one address given for an album is every song's of it; taken back, the app finds the cover again. */
    @Test fun thePictureYouGiveAnAlbum() = with { w ->
        val had = Prefs.text(DiscordPickRules.PREF)
        try {
            w.deezerAlbums += Triple("Loom", "Band Ten", "https://e/l10.jpg"); w.pages["https://e/l10.jpg"] = picture(11); w.pages["https://mine/a.jpg"] = picture(12)
            val a = song("Band Ten", "Loom - Sessions"); val b = song("Band Ten", "Loom - Sessions", title = "Another"); val c = song("Band Ten", "Loom", title = "Third")
            shown(a, "https://e/l10.jpg")
            assertEquals("", DiscordCovers.check("https://mine/a.jpg")); assertEquals(DiscordPickRules.NO_PICTURE, DiscordCovers.check("https://mine/page.html"))
            DiscordCovers.setPicked(listOf(a), "https://mine/a.jpg")
            assertEquals("at once", "https://mine/a.jpg", DiscordCovers.of(a)); shown(b, "https://mine/a.jpg"); shown(c, "https://e/l10.jpg")
            assertEquals(true, DiscordCovers.oneAlbum(listOf(a, b))); assertEquals(false, DiscordCovers.oneAlbum(listOf(a, c)))
            w.pages.remove("https://mine/a.jpg"); DiscordCovers.clear(); shown(b, "https://e/l10.jpg")   // the picture is gone from the web
            DiscordCovers.setPicked(listOf(b), ""); assertEquals(null, DiscordCovers.picked(a)); shown(a, "https://e/l10.jpg")
        } finally { Prefs.setText(DiscordPickRules.PREF, had) }
    }

    /** How its window looks (build/shown-discord-cover.png), and that a tap on a found cover chooses it. */
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun itsWindow() = with { w ->
        val had = Prefs.text(DiscordPickRules.PREF)
        try {
            val t = song("Band Eleven", "Smoke + Mirrors - Sessions")
            val files = listOf(13, 14).map { File(Harness.ctx.filesDir, "found-$it.jpg").apply { writeBytes(picture(it)) } }
            w.deezerAlbums += Triple("Smoke + Mirrors", "Band Eleven", "https://e/w.jpg"); w.pages["https://e/w.jpg"] = files[0].readBytes()
            shown(t, "https://e/w.jpg")
            assertEquals(listOf("https://e/w.jpg"), DiscordCovers.choices(t).filter { it.from == "Deezer" }.map { it.url })
            androidx.compose.ui.test.runComposeUiTest {
                val ui = Ui().apply { discordCoverFor = listOf(t) }
                setContent { ui.discordCoverFor?.let { DiscordCoverDialog(ui, it) } }
                fun has(s: String) = onAllNodes(androidx.compose.ui.test.hasText(s)).fetchSemanticsNodes().isNotEmpty()
                waitUntil("the cover found", 15000) { has("Deezer") }
                val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
                onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().indices.last().let { i ->
                    ImageIO.write(onAllNodes(androidx.compose.ui.test.isRoot())[i].captureToImage().toAwtImage(), "png", File(out, "shown-discord-cover.png")) }
                onAllNodes(androidx.compose.ui.test.hasText("Deezer"))[0].performClick()
                waitUntil("chosen, and closed", 8000) { ui.discordCoverFor == null }
            }
            assertEquals("https://e/w.jpg", DiscordCovers.picked(t))
        } finally { Prefs.setText(DiscordPickRules.PREF, had) }
    }

    /** It is in a song's Options only while Discord is on. */
    @Test fun itIsInTheOptionsWithDiscordOn() {
        Harness.ctx
        val songs = Harness.files("discordopt", 1); val was = Discord.on
        fun offered(on: Boolean) = Harness.ui { Discord.setOn(on); songOptions(Ui(), songs[0], songs, null).any { it.second == DiscordPickRules.OPTION } }
        try { assertEquals("on", true, offered(true)); assertEquals("off", false, offered(false)) } finally { Harness.ui { Discord.setOn(was) } }
    }

    @Test fun offlineItIsLookedForAgainLater() = with { w ->
        w.down = true
        w.deezerAlbums += Triple("Later", "Band Nine", "https://e/later.jpg"); w.pages["https://e/later.jpg"] = picture(10)
        val t = song("Band Nine", "Later"); nothing(t)
        w.down = false; nothing(t)
        w.time += DiscordCoverRules.RETRY_MS + 1
        shown(t, "https://e/later.jpg")
    }
}
