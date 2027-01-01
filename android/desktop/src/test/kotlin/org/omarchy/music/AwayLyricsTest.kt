package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.omarchy.music.ui.LyricsTab
import org.omarchy.music.ui.Ui

/** (1 Jan 2027, the owner's) Timed lyrics while one device plays for the other: each asks the one that has the song's file
 *  (build/shown-away-lyrics.png). Every word here is made up. */
@OptIn(ExperimentalTestApi::class)
class AwayLyricsTest {
    private val lrc = (0..9).joinToString("\n") { "[00:${"%02d".format(it * 5)}.00]Made up line number $it" }
    private val got = Lyrics.Got(synced = lrc, synced_from = "the file")

    /** The other device, answering /lyrics only, as it does; what it was asked is in asked. */
    private fun other(body: String?, run: (String, List<String>) -> Unit) {
        val asked = CopyOnWriteArrayList<String>()
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        s.createContext("/") { ex ->
            val lyrics = ex.requestURI.path.startsWith("/lyrics")
            if (lyrics) asked += ex.requestURI.toString()
            val b = (if (lyrics) body else null)?.toByteArray()
            ex.sendResponseHeaders(if (b == null) 404 else 200, b?.size?.toLong() ?: -1L)
            b?.let { d -> ex.responseBody.use { it.write(d) } }; ex.close()
        }
        s.start()
        try { run("127.0.0.1:${s.address.port}", asked) } finally { s.stop(0) }
    }

    @Test fun thePhonesSongOnThePc() {
        val c = Harness.ctx
        other(AwayLyrics.said(got)) { at, asked ->
            val t = Track("ph4101", "file", "Invented Away One", "Nobody Atall", "", 60.0, file = "http://$at/song/4101?k=abc")
            assertTrue(AwayLyrics.isAway(t))
            assertEquals(10, Lyrics.parseLrc(Lyrics.get(c, t)?.synced).size)
            assertEquals(lrc, Lyrics.timed(c, t))
            assertEquals("/lyrics/4101?k=abc", asked.first())
        }
    }

    @Test fun thePcsSongInThePhonesLyricsTab() {
        val c = Harness.ctx
        val mode = Music.lyricsMode
        other(AwayLyrics.said(got)) { at, asked ->
            val t = Track("pcfile 7", "file", "Invented Away Two", "Nobody Atall", "", 60.0, file = "D:\\Music\\away two.flac")
            try {
                Harness.ui { Music.lyricsMode = "synced"
                    Remote.forTest(File(c.filesDir, "remote-lyrics-test.json"), Remote.Status(t, true, 21.0, 60.0, queue = listOf(t), index = 0), at) }
                runComposeUiTest {
                    setContent { Box(Modifier.size(420.dp, 620.dp).background(Color(0xFF181818))) { LyricsTab(Ui()) } }
                    waitUntil("the timed lines", 15_000) { onAllNodesWithText("Made up line number 4").fetchSemanticsNodes().isNotEmpty() }
                    waitForIdle()
                    assertTrue(onAllNodesWithText("TIMED · THE FILE").fetchSemanticsNodes().isNotEmpty())
                    assertTrue("its file isn't here to edit", onAllNodesWithText("Edit").fetchSemanticsNodes().isEmpty())
                    javax.imageio.ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(File(System.getProperty("user.dir"), "build").apply { mkdirs() }, "shown-away-lyrics.png"))
                }
                assertEquals("/lyrics?id=pcfile+7", asked.first())
            } finally { Harness.ui { Remote.forget(); Music.lyricsMode = mode } }
        }
    }

    /** The other device too old to say, or not answering: your own copy's, here. */
    @Test fun yourOwnCopyWhenTheOtherCantSay() {
        val dir = File(Harness.ctx.filesDir, "away-lyrics").apply { deleteRecursively(); mkdirs() }
        val f = File(dir, "away three.flac")
        Assume.assumeTrue(runCatching { ProcessBuilder("ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "sine=duration=3", "-metadata", "LYRICS=$lrc", f.path)
            .redirectErrorStream(true).start().let { it.outputStream.close(); it.inputStream.readBytes(); it.waitFor() == 0 } }.getOrDefault(false))
        Harness.foldersRead()
        val files = Music.local.files
        val mine = Track("away-mine", "file", "Invented Away Three", "Nobody Atall", "Low Tide", 60.0, file = f.path)
        try {
            Harness.ui { Music.local.files = files + mine; Music.musicVersion++ }
            other(null) { at, asked ->
                val g = Lyrics.get(Harness.ctx, mine.copy(id = "ph4103", file = "http://$at/song/4103?k=abc"))
                assertEquals(1, asked.size)
                assertEquals(10, Lyrics.parseLrc(g?.synced).size)
            }
        } finally { Harness.ui { Music.local.files = files; Music.musicVersion++ }; dir.deleteRecursively() }
    }

    /** This PC as the phone asks it: only a paired phone, only songs of its queue. */
    @Test fun thePcSaysItsSongsLyrics() {
        val c = Harness.ctx
        val was = Prefs.on("phone_remote"); val q = PlaybackCore.queue; val i = PlaybackCore.index
        val t = Track("away-stream-4", "ytm", "Invented Away Four", "Nobody Atall", "", 60.0)
        Remote.forTest(File(c.filesDir, "remote-lyrics-test2.json"))
        try {
            LyricsScan.keepStreamed(t, got)
            Harness.ui { RemoteHost.init(c); RemoteHost.setOn(true); PlaybackCore.queue = listOf(t); PlaybackCore.index = 0 }
            Harness.ui { Remote.pair("127.0.0.1:${RemoteHost.PORT}", RemoteHost.code) {} }
            Harness.until("paired") { Remote.paired }
            val at = "http://127.0.0.1:${RemoteHost.PORT}/lyrics?id="
            assertEquals(lrc, JSON.decodeFromString(Lyrics.Got.serializer(), http(at + t.id, Remote.headers())).synced)
            assertEquals(404, (runCatching { http(at + "another", Remote.headers()) }.exceptionOrNull() as HttpError).code)
            assertEquals(401, (runCatching { http(at + t.id) }.exceptionOrNull() as HttpError).code)
            assertFalse("not away: it plays here", AwayLyrics.isAway(t))
            assertNull(PhoneShare.ownSong(t))
        } finally {
            Harness.ui { Remote.forget(); RemoteHost.phones.keys.toList().forEach { RemoteHost.forget(it) }; RemoteHost.setOn(was); PlaybackCore.queue = q; PlaybackCore.index = i }
        }
    }
}
