package org.omarchy.music

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import okhttp3.Request

/** (The owner's, 30 Dec 2026: "when you update the app, just like with lyrics cards in the background, it has a bar and can do it in
 *  the background, even if another app is taking the front") The new version's file fetched, saying how far it is. It is some 100 MB
 *  and now goes on while you are elsewhere, so a connection that drops (Wi-Fi left behind, a tunnel) doesn't end it: it goes
 *  on from where it was once there is internet again. What the phone and the PC say about it is here too. */
object UpdateDownload {
    class Cancelled : IOException("cancelled")

    /** The waits before each new try (seconds), while nothing more comes; what came in between starts them over. About three minutes. */
    val WAITS = listOf(2, 4, 8, 15, 30, 30, 45, 45)

    /** What went wrong, in plain words. */
    fun why(e: Throwable): String = "Couldn't update: " + when {
        e is HttpError && e.code == 404 -> "the new version's file isn't there yet. Try again in a few minutes"
        e is HttpError -> "GitHub, where it comes from, had a problem (${e.code}). Try again in a few minutes"
        e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketException || e is java.net.SocketTimeoutException ->
            "there's no internet, or it is too weak. Try again when it's back"
        else -> e.message?.take(120) ?: "something went wrong"
    }

    /** 0 to 1; null while it can't be told (just starting, or a server that doesn't say how big it is). */
    fun part(got: Long, total: Long): Float? = if (total > 0) (got.toDouble() / total).toFloat().coerceIn(0f, 1f) else null

    private fun mb(n: Long) = Math.round(n / 1_000_000.0)
    /** "43% (42 of 97 MB)". */
    fun words(got: Long, total: Long): String = when {
        got <= 0 -> "Starting…"
        total > 0 -> "${(got * 100 / total).coerceIn(0, 100)}% (${mb(got)} of ${mb(total)} MB)"
        else -> "${mb(got)} MB"
    }

    /** (blocking) url into to. progress(got, total, waiting): at each whole percent, and as it waits for the internet; total 0:
     *  not known. stop(): it is given up ([Cancelled]). It is there whole, or this throws. */
    fun fetch(url: String, to: File, stop: () -> Boolean = { false }, waits: List<Int> = WAITS, unit: Long = 1000L,
              progress: (Long, Long, Boolean) -> Unit = { _, _, _ -> }) {
        // (under another name until it is whole: what is left of a download the app was closed in can't be taken for the update)
        val file = File(to.path + ".part")
        file.delete(); to.delete()
        var got = 0L; var total = 0L; var tag: String? = null; var tries = 0; var said = -1L
        fun say() { val p = if (total > 0) got * 100 / total else got / 1_000_000; if (p != said) { said = p; progress(got, total, false) } }
        while (true) {
            if (stop()) { file.delete(); throw Cancelled() }
            val from = got
            try {
                val req = Request.Builder().url(url).header("User-Agent", UA).header("Accept-Encoding", "identity").apply {
                    // The rest only, and only of that same file (else all of it again)
                    if (got > 0) { header("Range", "bytes=$got-"); tag?.let { header("If-Range", it) } }
                }.build()
                HTTP.newCall(req).execute().use { r ->
                    val on = r.code == 206 && r.header("Content-Range").orEmpty().startsWith("bytes $got-")
                    if (!r.isSuccessful || (r.code == 206 && !on)) {
                        if (r.code == 416 || r.code == 206) { got = 0; total = 0; tag = null }   // (not that file any more: from the start)
                        throw HttpError(r.code, "", url)
                    }
                    if (!on) got = 0
                    tag = r.header("ETag")?.takeIf { !it.startsWith("W/") }
                    val size = r.body!!.contentLength()
                    total = if (size >= 0) got + size else 0
                    RandomAccessFile(file, "rw").use { out ->
                        out.setLength(got); out.seek(got)
                        val buf = ByteArray(1 shl 16); val input = r.body!!.byteStream()
                        while (true) {
                            if (stop()) throw Cancelled()
                            val n = input.read(buf); if (n < 0) break
                            out.write(buf, 0, n); got += n; say()
                        }
                    }
                }
                if (total > 0 && got != total) throw IOException("the download was cut short")
                if (!file.renameTo(to)) { file.copyTo(to, overwrite = true); file.delete() }
                return
            } catch (e: Cancelled) { file.delete(); throw e }
            catch (e: IOException) {
                // A plain "no such file" and the like: trying again won't help
                if (e is HttpError && e.code in 400..499 && e.code !in setOf(408, 416, 429)) { file.delete(); throw e }
                if (e.message.orEmpty().contains("ENOSPC") || e.message.orEmpty().contains("No space left", ignoreCase = true)) { file.delete(); throw IOException("there isn't enough room for it", e) }
                if (got > from) tries = 0
                if (tries >= waits.size) { file.delete(); throw e }
                progress(got, total, true); said = -1
                val until = System.nanoTime() + waits[tries++] * unit * 1_000_000
                while (System.nanoTime() < until) { if (stop()) { file.delete(); throw Cancelled() }; Thread.sleep(minOf(200L, unit)) }
            }
        }
    }
}
