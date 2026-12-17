package org.omarchy.music

import com.sun.net.httpserver.HttpServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** (8.4.16, the owner's: "the sync is still taking forever… ten minutes each time") A big phone's whole side (thousands
 *  of songs, their moods and plays, long playlists, a long listening diary) synced with this PC, through the same
 *  request handler the phone talks to: it's done well inside a minute, and how long each step took is printed. */
class SyncSpeedTest {
    companion object {
        private const val KEY = "sync-speed-test-key"
        private lateinit var server: HttpServer
        private var port = 0

        @BeforeClass @JvmStatic fun start() {
            val ctx = Harness.ctx
            File(ctx.filesDir, "remote-tokens.json").writeText("{\"$KEY\":\"Big phone\"}")
            RemoteHost.init(ctx)
            server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 8).apply {
                createContext("/") { ex -> runCatching { RemoteHost.handle(ex) }.onFailure { runCatching { ex.sendResponseHeaders(500, -1); ex.close() } } }
                executor = java.util.concurrent.Executors.newFixedThreadPool(4)
                start()
            }
            port = server.address.port
        }

        @AfterClass @JvmStatic fun stop() { server.stop(0) }
    }

    private val http = HTTP.newBuilder().readTimeout(5, TimeUnit.MINUTES).writeTimeout(5, TimeUnit.MINUTES).build()

    private fun q(s: String) = "\"" + s.replace("\"", "'") + "\""

    /** The phone's side, as Sync.post sends it. */
    private fun bigSide(made: Long, songs: Int = 6000, extra: Map<String, String> = emptyMap()): ByteArray {
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z ->
            fun put(n: String, t: String) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
            put("sync.json", "{\"app\":\"radon-player\",\"v\":1,\"platform\":\"android\",\"device\":\"Big phone\",\"auto\":false,\"prefer\":\"phone\",\"songs\":false,\"made\":$made,\"fresh\":false,\"got\":\"\"}")
            fun title(i: Int) = "Song number $i (Remix)"
            fun artist(i: Int) = "Artist ${i % 900}, Guest ${i % 13}"
            val track = { i: Int -> "{\"id\":\"file-$i\",\"source\":\"file\",\"title\":${q(title(i))},\"artist\":${q(artist(i))},\"album\":\"Album ${i % 500}\",\"duration\":${180 + i % 120}.0}" }
            put("playlists.json", "[" + (0 until 12).joinToString(",") { p ->
                "{\"id\":\"pl-$p\",\"name\":\"Playlist $p\",\"synced\":true,\"updated\":${1700000000 + p},\"tracks\":[" + (0 until 400).joinToString(",") { track((p * 397 + it) % songs) } + "]}" } + "]")
            put("favorites.json", "{" + (0 until 2500).joinToString(",") { "\"file-$it\":{\"track\":${track(it)},\"at\":${1700000000 + it}}" } + "}")
            put("plays.json", "{" + (0 until songs).joinToString(",") { i ->
                "\"${title(i).lowercase()}|artist ${i % 900}\":{\"plays\":${i % 60},\"at\":[" + (0 until minOf(60, i % 60)).joinToString(",") { "${1700000000 + i * 100 + it}" } + "],\"last\":${1700000000 + i}}" } + "}")
            put("skips.json", "{}"); put("song-speeds.json", "{}"); put("taste.json", "{}"); put("playlist-folders.json", "[]")
            put(SyncRules.MOODS, "[" + (0 until songs).joinToString(",") { i ->
                "{\"title\":${q(title(i))},\"artist\":${q(artist(i))},\"album\":\"Album ${i % 500}\",\"duration\":${180 + i % 120}.0,\"moods\":[\"Happy\",\"Energetic\"],\"sure\":0.8,\"lyrics\":\"Happy 0.7\"}" } + "]")
            put("other-device-songs.json", "{\"from\":\"\",\"at\":1,\"songs\":[" + (0 until songs).joinToString(",") { track(it) } + "]}")
            put("listen-log.jsonl", (0 until 20000).joinToString("") { "{\"t\":${1700000000 + it * 200},\"title\":${q(title(it % songs))},\"artist\":${q(artist(it % songs))},\"secs\":${30 + it % 200},\"out\":\"phone\"}\n" })
            put("downloads.json", "[]")
            for ((n, t) in extra) put(n, t)
        }
        return bo.toByteArray()
    }

    @Test fun aBigPhonesSyncIsDoneInsideAMinute() {
        val made = System.currentTimeMillis() / 1000
        val body = bigSide(made)
        val from = System.currentTimeMillis()
        val req = Request.Builder().url("http://127.0.0.1:$port/sync").header("Authorization", "Bearer $KEY")
            .post(body.toRequestBody("application/zip".toMediaType())).build()
        val (code, text) = http.newCall(req).execute().use { r -> r.code to (if (r.isSuccessful) "" else r.body?.string().orEmpty()) }
        val took = System.currentTimeMillis() - from
        println("SYNC SPEED: a ${body.size / 1000} KB phone side took ${took} ms on the PC")
        assertEquals(text, 200, code)
        assertTrue("a big sync took ${took / 1000} s (over a minute)", took < 60_000)
    }

    /** (8.4.18, the owner's: stuck on "tags and covers" for 15 minutes) The phone's tag changes are put into the files
     *  here after the sync, never while the phone waits: with their writing held for half a minute, the sync is still
     *  done in seconds, and the tags are put in afterwards. */
    @Test fun tagChangesNeverHoldTheSyncUp() {
        val made = System.currentTimeMillis() / 1000 + 7
        val changes = TagChangesSent((0 until 3000).map { TagChange("c$it", 1.7e9 + it, "Song number $it (Remix)", "Artist $it", mapOf("genre" to "Pop")) })
        val gate = java.util.concurrent.CountDownLatch(1)
        TagJob.before = { gate.await(30, TimeUnit.SECONDS) }
        try {
            val body = bigSide(made, songs = 500, extra = mapOf("tag-changes.json" to JSON.encodeToString(TagChangesSent.serializer(), changes)))
            val from = System.currentTimeMillis()
            val req = Request.Builder().url("http://127.0.0.1:$port/sync").header("Authorization", "Bearer $KEY")
                .post(body.toRequestBody("application/zip".toMediaType())).build()
            val code = http.newCall(req).execute().use { it.code }
            val took = System.currentTimeMillis() - from
            assertEquals(200, code)
            assertTrue("the sync waited ${took / 1000} s on the tags", took < 20_000)
            assertTrue("the tags are put in after the sync", TagJob.busy)
        } finally { gate.countDown(); TagJob.before = null }
        val end = System.currentTimeMillis() + 30_000
        while (TagJob.busy && System.currentTimeMillis() < end) Thread.sleep(50)
        assertTrue("…and that finishes", !TagJob.busy)
    }

    @Test fun cancelFromThePhoneOnlyStopsItsOwnSync() {
        val req = Request.Builder().url("http://127.0.0.1:$port/sync/cancel?made=1").header("Authorization", "Bearer $KEY").get().build()
        http.newCall(req).execute().use { r ->
            assertEquals(200, r.code)
            assertTrue("no sync of this phone's going: nothing stopped", r.body!!.string().contains("\"stopped\":false"))
        }
    }
}
