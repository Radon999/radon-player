package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File

/** (9.1.6, the owner's) The cover Discord is given for a song of yours. Nothing here goes online. */
class DiscordCoversTest {
    /** A picture of soft shapes, the same for the same seed at every size. */
    private fun picture(seed: Int, side: Int = 600, type: String = "jpg"): ByteArray {
        val r = java.util.Random(seed * 7919L); val img = BufferedImage(side, side, BufferedImage.TYPE_INT_RGB)
        val waves = List(5) { doubleArrayOf(r.nextDouble() * 5 - 2.5, r.nextDouble() * 5 - 2.5, r.nextDouble() * 6.28) }
        for (y in 0 until side) for (x in 0 until side) {
            val v = 128 + waves.sumOf { (a, b, c) -> 24 * Math.cos(6.28 * (a * x + b * y) / side + c) }
            img.setRGB(x, y, Color(v.toInt().coerceIn(0, 255), (v * 0.8).toInt().coerceIn(0, 255), (255 - v).toInt().coerceIn(0, 255)).rgb)
        }
        return ByteArrayOutputStream().also { javax.imageio.ImageIO.write(img, type, it) }.toByteArray()
    }

    private class Web { val pages = HashMap<String, ByteArray>(); val dead = HashSet<String>(); val sent = ArrayList<ByteArray>(); var down = false; var refuses = false; var time = 1_000_000L }

    /** With the web made up: what Deezer answers for any song is [found]. */
    private fun with(found: String?, work: (Web) -> Unit) {
        Harness.ctx
        val w = Web(); val c = DiscordCovers
        val clock = c.clock; val opens = c.opens; val fetch = c.fetch; val send = c.send
        val look = SongCovers.fetch; val service = SongCovers.fromService; val last = SongCovers.lastFmInfo
        try {
            c.clear()
            c.clock = { w.time }; c.opens = { u -> if (w.down) null else u in w.pages && u !in w.dead }
            c.fetch = { u -> w.pages[u] }
            c.send = { b -> if (w.refuses) throw HttpError(412, "Invalid uploader", DiscordCoverRules.UPLOAD); if (w.down) throw java.io.IOException("no network"); w.sent += b
                val u = "https://litter.catbox.moe/up${w.sent.size}.jpg"; w.pages[u] = b; u }
            SongCovers.fromService = { null }; SongCovers.lastFmInfo = { _, _ -> null }
            SongCovers.fetch = { u, _ -> JSON.parseToJsonElement(if ("deezer" !in u || found == null) "{}" else {
                val q = java.net.URLDecoder.decode(u, "UTF-8"); val n = Regex("Unheard (\\w+)").find(q)?.groupValues?.get(1).orEmpty()
                """{"data":[{"title":"Unheard $n","artist":{"name":"Nobody $n"},"album":{"title":"X","cover_xl":"$found"}}]}""" }) }
            work(w)
        } finally {
            Harness.ui { c.set(false) }; c.clear()
            c.clock = clock; c.opens = opens; c.fetch = fetch; c.send = send
            SongCovers.fetch = look; SongCovers.fromService = service; SongCovers.lastFmInfo = last
        }
    }

    private fun song(n: String, cover: ByteArray?): Track {
        val dir = File(Harness.ctx.filesDir, "discord-$n").apply { mkdirs() }
        cover?.let { File(dir, "cover.jpg").writeBytes(it) }
        return Track("file-discord-$n", "file", "Unheard $n", "Nobody $n", file = File(dir, "$n.flac").apply { writeBytes(ByteArray(0)) }.path)
    }
    private fun shown(t: Track, want: String?) = Harness.until("$want for ${t.title}, not ${DiscordCovers.of(t)}") { DiscordCovers.of(t) == want }
    /** Still nothing after a look has had the time to end. */
    private fun nothing(t: Track) { DiscordCovers.of(t); Thread.sleep(500); assertEquals(null, DiscordCovers.of(t)) }

    @Test fun offNothingIsUploaded() = with(null) { w ->
        assertFalse(DiscordCovers.on)
        nothing(song("a", picture(1))); assertTrue(w.sent.isEmpty())
    }

    @Test fun aSongThatIsntOnlineShowsTheCoverOfItsFile() = with(null) { w ->
        Harness.ui { DiscordCovers.set(true) }
        val t = song("b", picture(2, 1500, "png"))
        shown(t, "https://litter.catbox.moe/up1.jpg")
        val img = javax.imageio.ImageIO.read(w.sent[0].inputStream())
        assertEquals("made small", 512, img.width); assertTrue("a JPEG", w.sent[0][0] == 0xff.toByte() && w.sent[0].size < 200_000)
        // the album's other song: the same picture isn't sent twice
        shown(t.copy(id = "file-discord-b2", title = "Unheard b2"), "https://litter.catbox.moe/up1.jpg"); assertEquals(1, w.sent.size)
        // it runs out: put there again
        w.time += DiscordCoverRules.KEEP_MS + 1
        assertEquals("the old one meanwhile", "https://litter.catbox.moe/up1.jpg", DiscordCovers.of(t))
        shown(t, "https://litter.catbox.moe/up2.jpg")
    }

    @Test fun theSamePictureOnlineIsUsedWithNothingUploaded() = with("https://e.cdn/c.jpg") { w ->
        w.pages["https://e.cdn/c.jpg"] = picture(3, 1000)
        Harness.ui { DiscordCovers.set(true) }
        shown(song("c", picture(3, 400, "png")), "https://e.cdn/c.jpg"); assertTrue(w.sent.isEmpty())
    }

    @Test fun anotherPictureOnlineIsntShownForYours() = with("https://e.cdn/d.jpg") { w ->
        w.pages["https://e.cdn/d.jpg"] = picture(4)
        val t = song("d", picture(5))
        shown(t, "https://e.cdn/d.jpg"); assertTrue("off: the one found, as before", w.sent.isEmpty())
        Harness.ui { DiscordCovers.set(true) }
        shown(t, "https://litter.catbox.moe/up1.jpg")
    }

    @Test fun anAddressThatDoesntOpenIsntGivenToDiscord() = with("https://e.cdn/gone.jpg") { w ->
        w.dead += "https://e.cdn/gone.jpg"; w.pages["https://e.cdn/gone.jpg"] = picture(6)
        nothing(song("e", picture(6)))
        // a streamed song's own cover shows at once, and is taken back
        val s = Track("s-gone", "ytm", "Unheard s", "Nobody s", thumb = "https://i.cdn/s.jpg")
        assertEquals("https://i.cdn/s.jpg", DiscordCovers.of(s)); shown(s, null)
    }

    @Test fun theSiteDownShowsTheIconAndTriesAgainLater() = with(null) { w ->
        Harness.ui { DiscordCovers.set(true) }
        w.down = true
        val t = song("f", picture(7)); nothing(t)
        w.down = false; nothing(t)
        w.time += DiscordCoverRules.RETRY_MS + 1
        shown(t, "https://litter.catbox.moe/up1.jpg")
    }

    /** (it refuses some connections: this is what it answers then) Said under the switch, and not asked again for each song. */
    @Test fun aSiteThatRefusesIsSaidAndLeftAlone() = with(null) { w ->
        Harness.ui { DiscordCovers.set(true) }
        w.refuses = true
        nothing(song("g", picture(8))); assertEquals(DiscordCoverRules.why(true), DiscordCovers.problem)
        row("refused")
        w.refuses = false
        val h = song("h", picture(9)); nothing(h); assertTrue("left alone for ten minutes", w.sent.isEmpty())
        w.time += DiscordCoverRules.RETRY_MS + 1
        shown(h, "https://litter.catbox.moe/up1.jpg"); assertEquals("", DiscordCovers.problem)
    }

    /** How the row looks (kept for the checks: build/shown-discord-covers-*.png). */
    @Test fun theSwitchTurnsItOn() = with(null) { _ ->
        for (v in listOf(false, true)) {
            Harness.ui { DiscordCovers.set(v) }
            assertEquals(v, Prefs.on(DiscordCoverRules.PREF))
            row(if (v) "on" else "off")
        }
    }

    private fun row(name: String) {
        val scene = Harness.ui { androidx.compose.ui.ImageComposeScene(900, 120) { org.omarchy.music.ui.DiscordCoverLine() } }
        try {
            Harness.ui { scene.render(0) }; Thread.sleep(500)
            val img = Harness.ui { scene.render(700_000_000); scene.render(1_400_000_000) }
            File("build").mkdirs(); File("build/shown-discord-covers-$name.png").writeBytes(img.encodeToData()!!.bytes)
        } finally { Harness.ui { scene.close() } }
    }
}
