package org.omarchy.music

import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo

/** A song's audio on YouTube Music, for when Tidal has no FLAC of it (NewPipe's extractor
 *  finds the address): the best YouTube has (see [best]). A song from another service is found by a search first. */
object YouTubeAudio {
    private var started = false

    private object Net : Downloader() {
        override fun execute(request: org.schabi.newpipe.extractor.downloader.Request): Response {
            val body = request.dataToSend()?.toRequestBody()
            val b = Request.Builder().url(request.url()).method(request.httpMethod(), body)
            for ((k, values) in request.headers()) { b.removeHeader(k); values.forEach { b.addHeader(k, it) } }
            if (request.headers().keys.none { it.equals("User-Agent", true) }) b.header("User-Agent", DESKTOP_UA)
            HTTP.newCall(b.build()).execute().use { r ->
                return Response(r.code, r.message, r.headers.toMultimap(), r.body?.string(), r.request.url.toString())
            }
        }
    }

    /** (blocking) (address, "Opus 160 kbps"), or null if YouTube Music hasn't got it. */
    fun find(t: Track): Pair<String, String>? {
        val vid = if (t.source == "ytm") t.id else search(t) ?: return null
        return audio(vid)
    }

    /** YouTube's audio-only streams of a video, the best first: the highest bitrate (Opus ~160 kbps, itag 251; AAC
     *  256 kbps, itag 141, where YouTube offers it; else AAC 128 kbps, itag 140). Only the song's own sound: not a dubbed
     *  or described language track, nor the quieter "stable volume" (DRC) copy YouTube also offers. */
    private fun best(vid: String, waits: List<Long> = emptyList()): List<AudioStream> {
        for (ms in waits) try { return bestNow(vid) } catch (_: TurnedAway) { Thread.sleep(ms) }
        return bestNow(vid)
    }

    /** (9.1) A download asked again when YouTube turns it away: each asking is a new visitor to it, and the next is often let in. */
    private val AGAIN = listOf(2_000L, 6_000L, 15_000L)

    private fun bestNow(vid: String): List<AudioStream> {
        synchronized(this) { if (!started) { NewPipe.init(Net); started = true } }
        val info = try { StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$vid") }
            catch (e: org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException) { logWarn("YouTube", e); throw TurnedAway() }
            // (a web page in place of its answer, or "too many requests": the same, said another way)
            catch (e: org.schabi.newpipe.extractor.exceptions.ReCaptchaException) { logWarn("YouTube", e); throw TurnedAway() }
            catch (e: org.schabi.newpipe.extractor.exceptions.ParsingException) { if (YouTubePieces.turnedAway(e.message)) { logWarn("YouTube", e); throw TurnedAway() } else throw e }
        val all = info.audioStreams.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.content.isNotEmpty() }
        val original = all.filter { it.audioTrackType?.name.let { n -> n == null || n == "ORIGINAL" } }.ifEmpty { all }
        val plain = original.filterNot { isDrc(it) }.ifEmpty { original }
        return plain.sortedWith(compareByDescending<AudioStream> { it.averageBitrate }.thenByDescending { isOpus(it) })
    }

    /** YouTube asks this internet connection to sign in ("confirm you're not a bot"): for a while it gives it no audio at all. */
    class TurnedAway : Exception("YouTube is turning this connection away for now. Try again later")

    private fun isDrc(a: AudioStream) = a.content.contains("drc%3D1") || a.content.contains("drc=1")
    private fun isOpus(a: AudioStream) = a.codec?.startsWith("opus") == true || a.format?.suffix == "opus"
    private fun isAac(a: AudioStream) = a.codec?.startsWith("mp4a") == true || a.format?.suffix == "m4a"
    /** "Opus 160 kbps", "AAC 256 kbps". */
    private fun label(a: AudioStream): String {
        val codec = a.codec?.substringBefore('.')?.let { mapOf("opus" to "Opus", "mp4a" to "AAC")[it] ?: it }
            ?: if (isAac(a)) "AAC" else a.format?.name ?: ""
        return (if (a.averageBitrate > 0) "$codec ${a.averageBitrate} kbps" else codec).trim()
    }

    /** (blocking) The audio of YouTube video vid: (address, "Opus 160 kbps"), or null. */
    fun audio(vid: String): Pair<String, String>? {
        val a = best(vid).firstOrNull() ?: return null
        // YouTube's address answers only a moment after it's made.
        repeat(20) {
            val ok = runCatching {
                HTTP.newCall(Request.Builder().url(a.content).header("Range", "bytes=0-1").build()).execute().use { it.code in 200..206 }
            }.getOrDefault(false)
            if (ok) return a.content to label(a)
            Thread.sleep(500)
        }
        error("YouTube wouldn't send the audio")
    }

    /** A YouTube stream to save: its address, what it is ("Opus 160 kbps") and how it comes: "webm" (Opus, made an
     *  .opus file as it is, no re-encoding) or "m4a" (AAC, kept as it comes). */
    class Pick(val url: String, val label: String, val ext: String)

    /** (blocking) For a download: YouTube's audio, AAC first, then Opus (see [best]), each Opus (WebM) or AAC (M4A) stream
     *  the app can save as it is, so a later one stands in if the first fails. Empty if YouTube Music hasn't got it.
     *  YouTube has no lossless audio: this is the most it has, saved without converting (which would only lose). */
    fun forDownload(t: Track): List<Pick> {
        // (9.1) The song's video; when YouTube won't give that one (taken down, for kids, not in this country), the same
        // song's others
        var last: Exception? = null
        var all: List<AudioStream> = emptyList()
        val tried = HashSet<String>()
        fun look(vid: String) { if (all.isEmpty() && tried.add(vid)) try { all = best(vid, AGAIN) } catch (e: TurnedAway) { throw e } catch (e: Exception) { last = e; logWarn("YouTube audio of $vid", e) } }
        if (t.source == "ytm") look(t.id)
        if (all.isEmpty()) runCatching { searchAll(t) }.getOrElse { throw last ?: it }.take(3).forEach { look(it) }
        if (all.isEmpty()) { last?.let { throw it }; return emptyList() }
        // AAC (.m4a) first: it plays and tags everywhere, as your M4As do (YouTube's best AAC, 256 kbps where offered,
        // else 128). Opus (.opus) only when YouTube has no AAC of it, or the AAC won't come.
        return (all.filter { isAac(it) }.take(1) + all.filter { isOpus(it) }.take(1)).distinct().map { a ->
            Pick(a.content, label(a), if (isAac(a)) "m4a" else "webm")
        }
    }

    private const val PIECE = 1L shl 20
    /** What the Apple Vision app's page says it is: the app YouTube's addresses are asked for as. */
    private const val VISION_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 26_6_0) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"

    /** (blocking) (9.1) Save the audio at url, a megabyte at a time, as YouTube's own player asks for it: the whole file asked
     *  for at once is refused (403) or sent at a crawl. A piece that doesn't come is asked for again, then from a fresh
     *  address (again: made anew, null when it can't be) from where it stopped. */
    fun save(url: String, to: java.io.File, again: () -> String?) {
        var at = 0L; var total = -1L; var tries = 0; var renewed = false; var from = url; var why = ""
        to.outputStream().use { out ->
            while (total < 0 || at < total) {
                val req = Request.Builder().url(from).header("User-Agent", if (tries % 2 == 0) DESKTOP_UA else VISION_UA).header("Range", "bytes=$at-${at + PIECE - 1}").build()
                val got = try {
                    HTTP.newCall(req).execute().use { r ->
                        if (r.code == 206) {
                            val size = YouTubePieces.total(r.header("Content-Range"))
                            if (total >= 0 && size >= 0 && size != total) error("the file changed")   // (a fresh address of another file: not this one's rest)
                            if (size >= 0) total = size
                            val bytes = r.body!!.bytes(); out.write(bytes); at += bytes.size
                            if (size < 0 && bytes.size < PIECE) total = at
                            bytes.isNotEmpty()
                        } else if (r.code == 200 && at == 0L) { at = r.body!!.byteStream().copyTo(out, 1 shl 16); total = at; at > 0 }
                        else { why = "it answered ${r.code}"; false }
                    }
                } catch (e: java.io.IOException) { why = e.message ?: "the connection broke"; false }
                if (got) { tries = 0; continue }
                out.channel.truncate(at); out.channel.position(at)   // (nothing half-come is kept)
                if (++tries >= (if (at == 0L) 12 else 5)) {   // (a new address answers only a moment after it's made)
                    if (renewed) error("YouTube wouldn't send the audio ($why)")
                    renewed = true; tries = 0
                    from = again() ?: error("YouTube wouldn't send the audio ($why)")
                }
                Thread.sleep(500)
            }
        }
    }

    private fun search(t: Track): String? = searchAll(t).firstOrNull()

    /** The videos that are this song, the likeliest first: YouTube Music's songs, else (9.1) an upload that is it. */
    private fun searchAll(t: Track): List<String> {
        val ytm = Music.sources["ytm"] ?: error("YouTube Music isn't connected yet. Try again in a moment")
        val q = "${t.artist.split(",")[0].trim()} ${bareTitle(t.title)}"
        return (YouTubeMatchRules.best(t, ytm.search(q)).ifEmpty { YouTubeMatchRules.best(t, (ytm as? YouTubeMusic)?.videos(q).orEmpty(), video = true) }).map { it.id }
    }
}
