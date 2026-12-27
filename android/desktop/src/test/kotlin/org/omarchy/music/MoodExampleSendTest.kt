package org.omarchy.music

import com.sun.net.httpserver.HttpServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

/** (9.1.2, the owner's) Mood examples moved between the phone and this PC by themselves, through the same request handler
 *  the phone talks to; and My music's count told apart by name. */
class MoodExampleSendTest {
    companion object {
        private const val KEY = "mood-send-test-key"
        private lateinit var server: HttpServer
        private var port = 0

        @BeforeClass @JvmStatic fun start() {
            val ctx = Harness.ctx
            File(ctx.filesDir, "remote-tokens.json").writeText("{\"$KEY\":\"My phone\"}")
            RemoteHost.init(ctx)
            server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 8).apply {
                createContext("/") { ex -> runCatching { RemoteHost.handle(ex) }.onFailure { runCatching { ex.sendResponseHeaders(500, -1); ex.close() } } }
                executor = java.util.concurrent.Executors.newFixedThreadPool(2)
                start()
            }
            port = server.address.port
        }

        @AfterClass @JvmStatic fun stop() { server.stop(0) }
    }

    private fun ask(path: String, body: String? = null, key: String = KEY): Pair<Int, kotlinx.serialization.json.JsonObject> {
        val b = Request.Builder().url("http://127.0.0.1:$port$path").header("Authorization", "Bearer $key")
        if (body != null) b.post(body.toRequestBody("application/json".toMediaType()))
        return HTTP.newCall(b.build()).execute().use { it.code to (JSON.parseToJsonElement(it.body!!.string()) as kotlinx.serialization.json.JsonObject) }
    }
    private fun body(from: String, examples: String = "") = "{\"from\":\"$from\",\"examples\":${kotlinx.serialization.json.JsonPrimitive(examples)}}"

    @Test fun thePhonesComeToThisPcAndThisPcsGoToThePhone() {
        Harness.foldersRead()
        val had = Prefs.text(MoodExampleRules.PREF); val files = Music.local.files
        val song = Track("mood-send-a", "file", "Sent Song", "Mood Send Band", "An Album", 200.0, file = "/mood-send-test/a.flac")
        try {
            Harness.ui { Music.local.files = files + song; Music.musicVersion++ }
            val mine = MoodExampleRules.Example("Kept Here", "PC Band", listOf("Calm"), true, at = 10)
            Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.line(mine))
            val phones = MoodExampleRules.of(song, listOf("Sad"), false, listOf("Happy"), 20)
            val (code, r) = ask("/mood-examples", body("phone", MoodExampleRules.line(phones)))
            assertEquals(200, code); assertEquals(1L, r["new"].long); assertEquals(2L, r["all"].long)
            assertEquals(setOf(mine, phones), MoodExampleRules.all(Prefs.text(MoodExampleRules.PREF)).toSet())
            // its moods are given to the song here, and the file for Claude has it
            val until = System.currentTimeMillis() + 15_000
            while (System.currentTimeMillis() < until && !(MoodExamples.file.isFile && "Sent Song" in MoodExamples.file.readText())) Thread.sleep(100)
            assertTrue("the file for Claude has the phone's example", "Sent Song" in MoodExamples.file.readText())
            assertEquals(listOf("Happy"), MoodExamples.moodsOf(song))
            // again: nothing new
            assertEquals(0L, ask("/mood-examples", body("phone", MoodExampleRules.line(phones))).second["new"].long)

            // tapped here: the phone is told, comes for them, and isn't told again
            assertEquals(false, ask("/sync/wanted").second["moodExamples"].bool)
            Harness.ui { MoodExampleSend.start() }
            assertEquals(true, ask("/sync/wanted").second["moodExamples"].bool)
            val given = ask("/mood-examples", body("pc")).second["examples"].str.orEmpty()
            assertEquals(setOf(mine, phones), MoodExampleRules.all(given).toSet())
            assertEquals(false, ask("/sync/wanted").second["moodExamples"].bool)
            assertEquals(null, MoodExampleSend.busy)
            // nobody else, and nothing it doesn't know
            assertEquals(401, ask("/mood-examples", body("pc"), "not-a-phone").first)
            assertEquals(400, ask("/mood-examples", body("elsewhere")).first)
        } finally {
            Prefs.setText(MoodExampleRules.PREF, had)
            Harness.ui { MoodExampleSend.cancel(); MoodExamples.touched(); Music.local.files = files; Music.musicVersion++ }
        }
    }

    @Test fun theSongsCountedOnOneDeviceOnlyAreNamed() {
        Harness.foldersRead()
        val files = Music.local.files
        val a = Track("apart-a", "file", "On Both", "Apart Band", file = "/apart-test/a.flac")
        try {
            Harness.ui { Music.local.files = files + a; Music.musicVersion++ }
            // the phone's list: this PC's songs, and one streamed song more
            val mine = JSON.parseToJsonElement(LibraryMatch.mine()) as kotlinx.serialization.json.JsonObject
            assertTrue("this PC tells its streamed songs too", "streams" in mine)
            val extra = JSON.encodeToJsonElement(Track.serializer(), Track("ytm-apart", "ytm", "Phone Only", "Apart Band"))
            val streams = kotlinx.serialization.json.JsonArray((mine["streams"] as kotlinx.serialization.json.JsonArray) + extra)
            LibraryMatch.take(kotlinx.serialization.json.JsonObject(mine + ("streams" to streams)).toString(), "My phone")
            assertTrue(LibraryMatch.tally().first, LibraryMatch.tally().first.startsWith("Counted only on My phone: Phone Only · Apart Band (streaming)."))
            // from a version that doesn't say its streamed songs: nothing claimed
            LibraryMatch.take(kotlinx.serialization.json.JsonObject(mine - "streams").toString(), "My phone")
            assertFalse("Counted only" in LibraryMatch.tally().first)
        } finally {
            LibraryMatch.take("{}", "")
            Harness.ui { Music.local.files = files; Music.musicVersion++ }
        }
    }
}
