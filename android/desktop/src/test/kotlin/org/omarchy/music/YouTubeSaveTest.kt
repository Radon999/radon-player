package org.omarchy.music

import okhttp3.Request
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** (9.1) A YouTube download comes a piece at a time ([YouTubeAudio.save]). */
class YouTubeSaveTest {
    /** A server like YouTube's: the whole file at once is refused, a piece now and then too, and an address wears out. */
    @Test fun itComesInPiecesAndCarriesOnWhereItStopped() {
        Harness.ctx
        val song = ByteArray(2_600_000) { (it * 31 % 251).toByte() }
        var asked = 0
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { x ->
            asked++
            val range = x.requestHeaders.getFirst("Range")?.removePrefix("bytes=")?.split("-")?.map { it.toLong() }
            val old = x.requestURI.path == "/old"
            if (range == null || (old && range[0] > 0) || asked % 4 == 0) { x.sendResponseHeaders(403, -1); x.close(); return@createContext }
            val end = minOf(range[1], song.size - 1L); val n = (end - range[0] + 1).toInt()
            x.responseHeaders.add("Content-Range", "bytes ${range[0]}-$end/${song.size}")
            x.sendResponseHeaders(206, n.toLong()); x.responseBody.use { it.write(song, range[0].toInt(), n) }
        }
        server.start()
        val f = File.createTempFile("youtube", ".save")
        try {
            val base = "http://127.0.0.1:${server.address.port}"
            var renewed = 0
            YouTubeAudio.save("$base/old", f) { renewed++; "$base/new" }
            assertEquals(1, renewed); assertArrayEquals(song, f.readBytes())
            val e = runCatching { YouTubeAudio.save("$base/old", f) { null } }.exceptionOrNull()
            assertTrue("says why: ${e?.message}", e?.message.orEmpty().contains("403"))
        } finally { server.stop(0); f.delete() }
    }

    /** With the real YouTube, for the checks to read (YouTube turns build servers away now and then: never a failure). */
    @Test fun theRealOne() {
        Harness.ctx
        val said = StringBuilder()
        fun line(s: String) { said.append("YOUTUBE: $s\n") }
        val t = Track("dQw4w9WgXcQ", "ytm", "Never Gonna Give You Up", "Rick Astley", duration = 213.0)
        try {
            val picks = YouTubeAudio.forDownload(t)
            line("streams: " + picks.joinToString { it.label + " " + it.ext })
            for (p in picks) {
                val whole = runCatching { HTTP.newCall(Request.Builder().url(p.url).header("User-Agent", DESKTOP_UA).build()).execute().use { r -> "${r.code}, ${r.body?.contentLength()} bytes" } }.getOrElse { it.toString().take(120) }
                line("${p.ext}, the whole file at once (as before): $whole")
                val f = File.createTempFile("youtube", "." + p.ext); val from = System.currentTimeMillis()
                line("${p.ext}, a piece at a time: " + runCatching { YouTubeAudio.save(p.url, f) { null }; "${f.length()} bytes in ${(System.currentTimeMillis() - from) / 1000.0} s" }.getOrElse { it.toString().take(160) })
                f.delete()
            }
        } catch (e: Exception) { line(e.toString().take(200)) }
        // Whole downloads, as the app makes them: a YouTube result, a song looked up by name, and one there only as an upload
        val ytm = YouTubeMusic(null); Harness.ui { Music.sources["ytm"] = ytm }   // (the tests start no services)
        for (q in listOf("a-ha Take On Me", "jawed Me at the zoo")) line("search “$q”: " + runCatching { "songs " + ytm.search(q).let { l -> "${l.size} " + l.take(3).map { "${it.title} · ${it.artist} · ${it.duration}" } } +
            ", videos " + ytm.videos(q).let { l -> "${l.size} " + l.take(3).map { "${it.title} · ${it.artist} · ${it.duration}" } } }.getOrElse { it.toString().take(200) })
        val asked = listOf(t, Track("yt-check-1", "apple", "Take On Me", "a-ha", duration = 225.0), Track("yt-check-2", "apple", "Me at the zoo", "Jawed Karim", duration = 19.0))
        for (s in asked) {
            val from = System.currentTimeMillis()
            line("“${s.title}”: " + runCatching { val at = Music.dl.download(s); Music.lib.items[s.id]!!.let { "saved, ${it.quality}, ${File(at).length()} bytes in ${(System.currentTimeMillis() - from) / 1000.0} s" } }.getOrElse { it.toString().take(160) })
            Harness.ui { Music.lib.items.remove(s.id)?.let { File(it.file).delete() } }
        }
        File(System.getProperty("user.dir"), "build").apply { mkdirs() }.resolve("youtube-check.txt").writeText(said.toString())
    }
}
