package org.omarchy.music

import java.io.File
import java.net.ServerSocket
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The new version's file fetched from a server of the test's own, which cuts the line, changes the file, or says no. */
class UpdateDownloadTest {
    private val data = ByteArray(3_000_000) { (it * 31 + it / 977).toByte() }
    private val asked = java.util.concurrent.CopyOnWriteArrayList<String>()   // each asking's Range ("" for all of it)
    private var server: ServerSocket? = null
    private val file = File.createTempFile("update", ".bin")
    private val half get() = File(file.path + ".part")
    @After fun end() { server?.close(); file.delete(); half.delete() }

    /** answer(the how-manieth asking, from): (code, the file, how many bytes before the line is cut). */
    private fun serve(tag: String = "\"one\"", answer: (Int, Long) -> Triple<Int, ByteArray, Int>): String {
        val s = ServerSocket(0).also { server = it }
        Thread { runCatching { while (true) s.accept().use { c ->
            val head = c.getInputStream().bufferedReader().let { r -> generateSequence { r.readLine()?.takeIf { it.isNotEmpty() } }.toList() }
            val range = head.firstOrNull { it.startsWith("Range:", true) }?.substringAfter("bytes=").orEmpty()
            asked += range
            val from = range.substringBefore('-').toLongOrNull() ?: 0L
            val (code, all, most) = answer(asked.size, from)
            val start = if (code == 206) from.toInt() else 0
            val out = c.getOutputStream()
            out.write(("HTTP/1.1 $code X\r\nETag: $tag\r\nConnection: close\r\n" + (if (code == 206) "Content-Range: bytes $start-${all.size - 1}/${all.size}\r\n" else "") +
                "Content-Length: ${if (code < 300) all.size - start else 0}\r\n\r\n").toByteArray())
            if (code < 300) out.write(all, start, minOf(most, all.size - start))
            out.flush()
        } } }.apply { isDaemon = true }.start()
        return "http://127.0.0.1:${s.localPort}/app"
    }
    private val fast = listOf(1, 1, 1)

    @Test fun itSaysHowFarItIs() {
        val seen = ArrayList<Long>()
        UpdateDownload.fetch(serve { _, _ -> Triple(200, data, Int.MAX_VALUE) }, file, waits = fast, unit = 1) { g, t, _ -> assertFalse("not there under its name before it's whole", file.exists()); assertEquals(data.size.toLong(), t); seen += g * 100 / t }
        assertArrayEquals(data, file.readBytes())
        assertEquals("each percent once, in order", seen.distinct().sorted(), seen); assertEquals(100L, seen.last()); assertTrue(seen.size > 20)
    }

    @Test fun aLineThatDropsGoesOnFromWhereItWas() {
        var waited = 0
        UpdateDownload.fetch(serve { n, _ -> Triple(if (n == 1) 200 else 206, data, if (n < 5) 700_000 else Int.MAX_VALUE) }, file, waits = fast, unit = 1) { _, _, w -> if (w) waited++ }
        assertArrayEquals(data, file.readBytes())
        assertEquals("", asked[0]); assertTrue("only the rest is asked for: $asked", asked.drop(1).all { it.substringBefore('-').toLong() > 0 })
        assertTrue("more drops than tries, as each brought some of it", asked.size > fast.size + 1 && waited == asked.size - 1)
    }

    @Test fun aServerThatStartsOverIsTakenFromTheStart() {
        val other = ByteArray(2_000_000) { 7 }
        UpdateDownload.fetch(serve { n, _ -> if (n == 1) Triple(200, data, 900_000) else Triple(200, other, Int.MAX_VALUE) }, file, waits = fast, unit = 1)
        assertArrayEquals("the new file whole, none of the old one in it", other, file.readBytes())
    }

    @Test fun noInternetIsGivenUpInTheEnd() {
        val url = serve { _, _ -> Triple(200, data, 0) }
        assertTrue(runCatching { UpdateDownload.fetch(url, file, waits = fast, unit = 1) }.isFailure)
        assertEquals(1 + fast.size, asked.size); assertFalse("no half a file left", file.exists() || half.exists())
    }

    @Test fun aFileThatIsntThereIsSaidAtOnce() {
        val e = runCatching { UpdateDownload.fetch(serve { _, _ -> Triple(404, data, 0) }, file, waits = fast, unit = 1) }.exceptionOrNull()
        assertEquals("Couldn't update: the new version's file isn't there yet. Try again in a few minutes", UpdateDownload.why(e!!))
        assertTrue("no internet" in UpdateDownload.why(java.net.UnknownHostException("github.com")))
        assertEquals("Couldn't update: there isn't enough room for it", UpdateDownload.why(java.io.IOException("there isn't enough room for it")))
        assertEquals(404, (e as HttpError).code); assertEquals(1, asked.size)
    }

    @Test fun cancelledItStopsAndLeavesNothing() {
        var stop = false
        val e = runCatching { UpdateDownload.fetch(serve { _, _ -> Triple(200, data, Int.MAX_VALUE) }, file, stop = { stop }, waits = fast, unit = 1) { g, _, _ -> if (g > 500_000) stop = true } }.exceptionOrNull()
        assertTrue("$e", e is UpdateDownload.Cancelled); assertFalse(file.exists() || half.exists())
    }

    @Test fun inWords() {
        assertEquals("Starting…", UpdateDownload.words(0, 97_000_000))
        assertEquals("43% (42 of 97 MB)", UpdateDownload.words(42_000_000, 97_000_000))
        assertEquals("12 MB", UpdateDownload.words(12_000_000, 0))
        assertEquals(0.5f, UpdateDownload.part(50, 100)!!, 0.001f); assertNull(UpdateDownload.part(5, 0))
    }
}
