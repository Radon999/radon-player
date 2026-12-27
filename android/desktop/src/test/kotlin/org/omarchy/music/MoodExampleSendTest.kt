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

    /** (9.1.3, the owner's) Check phone and PC: the songs whose moods differ named on both; Make them match gives them the
     *  leading device's (this PC's own when it follows; the phone's are handed to it when the PC leads). */
    @Test fun moodsAreCheckedSongBySongAndMadeToMatch() {
        val songs = Harness.files("moodcheck", 2).map { it.copy(album = "Check Album", duration = 200.0) }
        val files = Music.local.files
        val hadOn = Prefs.on(MoodMatch.ON); val hadMain = Prefs.text(MoodMatch.MAIN, "pc"); val hadTags = TagMatch.on
        val list = kotlinx.serialization.builtins.ListSerializer(MoodBackupSong.serializer())
        fun phone(vararg moods: List<String>) = JSON.encodeToString(list, songs.zip(moods).map { (t, m) -> MoodBackupSong(t.title, t.artist, t.album, t.duration, m, 0.9) })
        fun check(phones: String, fix: Boolean, main: String): MoodCheckRules.Found {
            val (code, r) = ask("/mood-check", "{\"songs\":$phones,\"fix\":$fix,\"main\":\"$main\"}")
            assertEquals(r.toString(), 200, code)
            val f = JSON.decodeFromJsonElement(MoodCheckRules.Found.serializer(), r["found"]!!)
            return f.copy(rows = f.rows.filter { "Filed moodcheck" in it.song })   // (other tests' songs may be here too)
        }
        fun here(t: Track) = Moods.shownList().first { it.first == t.file }.second.moods
        assertFalse("Tags match is off in the tests", hadTags)
        try {
            Harness.ui { Music.local.files = files + songs; Music.musicVersion++ }
            Prefs.set(MoodMatch.ON, true); Prefs.setText(MoodMatch.MAIN, "phone")   // the phone leads: this PC follows
            val phones = phone(listOf("Happy", "Energetic"), listOf("Calm"))
            val f = check(phones, false, "phone")
            assertEquals(2, f.rows.size); assertEquals(2, f.fixable); assertEquals(emptyList<String>(), here(songs[0]))   // only looked
            val fixed = check(phones, true, "phone")
            assertEquals(MoodCheckRules.text(fixed), 0, fixed.rows.size)
            assertEquals(listOf("Happy", "Energetic"), here(songs[0])); assertEquals(listOf("Calm"), here(songs[1]))
            // this PC leads: the phone's odd one out is told what it should have, and nothing changes here
            Prefs.setText(MoodMatch.MAIN, "pc")
            Moods.takeMain(songs.map { t -> t.file!! to MoodBackupSong(t.title, t.artist, moods = here(t)) })
            val before = songs.map { here(it) }
            val odd = check(phone(before[0], before[1] + "Groovy"), true, "pc")
            assertEquals(MoodCheckRules.text(odd), 1, odd.rows.size)
            assertEquals(1, odd.rows[0].at); assertEquals(before[1], odd.rows[0].give!!.moods); assertEquals(before, songs.map { here(it) })
            // the two not agreeing on which one leads: named, but not put right
            assertEquals(0, check(phone(before[0], before[1] + "Groovy"), true, "phone").fixable)
            // tapped here: the phone is told, once
            assertEquals("", ask("/sync/wanted").second["moodCheck"].str)
            Harness.ui { MoodCheck.start() }
            assertEquals("check", ask("/sync/wanted").second["moodCheck"].str)
            check(phone(before[0], before[1] + "Groovy"), false, "pc")
            Harness.until("the answer is shown here too") { MoodCheck.busy == null && (MoodCheck.found?.rows?.any { "Filed moodcheck 2" in it.song } == true) }
            assertEquals("", ask("/sync/wanted").second["moodCheck"].str)
            assertEquals(401, ask("/mood-check", "{\"songs\":[]}", "not-a-phone").first)
            assertEquals(400, ask("/mood-check", "{}").first)
            // how it looks (kept for the checks: build/shown-mood-check.png)
            assertTrue(MoodCheck.possible)
            val scene = Harness.ui { androidx.compose.ui.ImageComposeScene(900, 420) { org.omarchy.music.ui.MoodPairCheck() } }
            try {
                val img = Harness.ui { scene.render(0); scene.render(500_000_000) }
                File("build").mkdirs(); File("build/shown-mood-check.png").writeBytes(img.encodeToData()!!.bytes)
            } finally { Harness.ui { scene.close() } }
        } finally {
            Prefs.set(MoodMatch.ON, hadOn); Prefs.setText(MoodMatch.MAIN, hadMain)
            Harness.ui { MoodCheck.cancel(); Music.local.files = files; Music.musicVersion++ }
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
