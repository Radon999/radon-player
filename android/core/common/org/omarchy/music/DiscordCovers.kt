package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.omarchy.music.DiscordCoverRules as Rules

/** The playing song's cover as an address Discord can show. A streamed song has one; a song of yours has its cover
 *  looked up online ([SongCovers]). An address that doesn't open isn't given to Discord (it showed a grey "?").
 *  (9.1.6, the owner's) With Upload covers for Discord on, a song with a file has the cover in the file: the address
 *  found is used only when it is the same picture, else the file's own is put online for a day ([Rules]). */
object DiscordCovers {
    private var now by mutableStateOf<Boolean?>(null)
    val on: Boolean get() = now ?: Prefs.on(Rules.PREF)
    fun set(v: Boolean) { Prefs.set(Rules.PREF, v); now = v; again() }
    /** Tried again now, not in ten minutes (the switch turned, or Refresh under Discord). */
    fun again() { problem = ""; restUntil = 0; got.values.removeIf { it.url.isEmpty() } }
    /** Why the last cover couldn't be put online ("" when it could): Settings says it under the switch. */
    var problem by mutableStateOf("")
        private set
    /** After a no from the site nothing is sent to it until then, whatever the song. */
    @Volatile private var restUntil = 0L

    /** What was found for a song ("" nothing) and until when it holds (the clock, ms). */
    private class Got(val url: String, val until: Long)
    private val got = ConcurrentHashMap<String, Got>()
    private val looking = ConcurrentHashMap.newKeySet<String>()
    /** The pictures put online, by what they are: an album's songs share one. */
    private val sent = ConcurrentHashMap<String, Got>()
    private var told = false

    // (tests swap these: nothing of theirs goes online)
    internal var clock: () -> Long = { System.currentTimeMillis() }
    /** Whether a picture opens at the address; null: the network couldn't say. */
    internal var opens: (String) -> Boolean? = { opensNow(it) }
    internal var fetch: (String) -> ByteArray? = { u -> CoverCache.bytes(u) { httpBytes(it) } }
    internal var send: (ByteArray) -> String = { sendNow(it) }

    internal fun clear() { got.clear(); sent.clear(); told = false; problem = ""; restUntil = 0 }

    private fun fileOf(t: Track): String? = t.file?.takeIf { it.isNotEmpty() } ?: Music.lib.items[t.id]?.file?.takeIf { it.isNotEmpty() }
    private fun thumb(t: Track): String? = Rules.usable(t.thumb) ?: Rules.usable(runCatching { sizedThumb(t.thumb, 640) }.getOrNull())

    /** The address to show for the song, or null (none, or still being looked for: ask again). */
    fun of(t: Track): String? {
        val file = if (on) fileOf(t) else null
        val k = "${file.orEmpty()}|${t.id}|${norm(t.artist)}|${norm(t.title)}|${t.thumb}"
        val had = got[k]
        if (had != null && clock() < had.until) return had.url.ifEmpty { null }
        if (looking.add(k)) Thread({
            try { got[k] = runCatching { find(t, file) }.getOrElse { note(it); none() } } finally { looking.remove(k) }
        }, "discord-cover").apply { isDaemon = true }.start()
        // A streamed song's own cover shows at once (it opens nearly always) and is taken back if it doesn't open; an
        // uploaded one keeps showing while it's put there again
        return if (had != null) had.url.ifEmpty { null } else if (file == null) thumb(t) else null
    }

    private fun none() = Got("", clock() + Rules.RETRY_MS)
    private fun keep(u: String) = Got(u, Long.MAX_VALUE)

    /** (blocking) */
    private fun find(t: Track, file: String?): Got {
        val own = file?.let { ownCover(t, it) }
        if (own != null) {
            for (get in listOf({ thumb(t) }, { Rules.usable(Pictures.cover(t.artist, t.album.ifEmpty { t.title })) }, { online(t) })) {
                val u = get() ?: continue
                // (asked of the web itself, not the copy kept here: Discord has no copy)
                if (runCatching { alike(own, fetch(u)) }.getOrDefault(false) && opens(u) == true) return keep(u)
            }
            return upload(own)
        }
        thumb(t)?.let { if (opens(it) != false) return keep(it) }
        val u = online(t) ?: return none()
        when (opens(u)) { true -> return keep(u); null -> return none(); else -> {} }
        // The address kept for it doesn't open any more: looked up anew, once
        SongCovers.forget(t.title, t.artist)
        val again = online(t)?.takeIf { it != u } ?: return none()
        return if (opens(again) == true) keep(again) else none()
    }

    private fun online(t: Track): String? = Rules.usable(SongCovers.look(t.copy(source = if (t.isFile) "lastfm" else t.source)))

    /** The song's cover on this device, small: the one you picked for it, else the one in its file, else its folder's. */
    private fun ownCover(t: Track, file: String): ByteArray? {
        fun kept(u: String): ByteArray? = when {
            u.isEmpty() -> null
            u.startsWith("http") -> fetch(u)
            else -> File(u.removePrefix("file:")).takeIf { it.isFile }?.readBytes()
        }
        return sequenceOf<() -> ByteArray?>(
            { kept(Music.lib.items[t.id]?.art.orEmpty()) },
            { kept(Pictures.cover(t.artist, t.album.ifEmpty { t.title })) },
            { embeddedPicture(Music.ctx, file) },
            { FolderCover.bytes(file, t.album) },
        ).firstNotNullOfOrNull { get -> runCatching { get()?.takeIf { it.isNotEmpty() }?.let { smallJpeg(it, Rules.PX) } }.getOrNull() }
    }

    /** Whether the two show the same picture (another size or another saving of it is the same). */
    private fun alike(own: ByteArray, other: ByteArray?): Boolean {
        val b = smallJpeg(other ?: return false, Rules.PX) ?: return false
        val x = MusicTools.pictureHash(own) ?: return false; val y = MusicTools.pictureHash(b) ?: return false
        return java.lang.Long.bitCount(x xor y) <= COVER_ALIKE
    }

    private fun upload(jpeg: ByteArray): Got = synchronized(sent) {
        val id = java.security.MessageDigest.getInstance("SHA-1").digest(jpeg).joinToString("") { "%02x".format(it) }
        sent[id]?.takeIf { clock() < it.until }?.let { return it }
        if (!on) return none()   // (turned off meanwhile)
        if (clock() < restUntil) return Got("", restUntil)
        val u = try { Rules.uploaded(send(jpeg)) ?: throw HttpError(200, "no address in its answer", Rules.UPLOAD) } catch (e: java.io.IOException) {
            problem = Rules.why(refused = e is HttpError)
            restUntil = clock() + Rules.RETRY_MS
            note(e)
            return Got("", restUntil)
        }
        problem = ""
        Got(u, clock() + Rules.KEEP_MS).also { sent[id] = it }
    }

    /** Said in Settings › Problems, once until the app starts again (the icon shows meanwhile). */
    private fun note(e: Throwable) {
        if (told) return
        told = true
        runCatching { logWarn("A cover for Discord", e as? Exception ?: Exception(e)) }
    }

    private fun sendNow(jpeg: ByteArray): String = http(Rules.UPLOAD, mapOf("User-Agent" to APP_UA), MultipartBody.Builder().setType(MultipartBody.FORM)
        .addFormDataPart("reqtype", "fileupload").addFormDataPart("time", Rules.TIME)
        .addFormDataPart("fileToUpload", "cover.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())).build())

    /** (only its first bytes are read: enough to tell, and next to no data) */
    private fun opensNow(url: String): Boolean? = try {
        HTTP.newCall(Request.Builder().url(url).header("User-Agent", APP_UA).build()).execute().use { r ->
            if (r.code == 429 || r.code >= 500) null
            else Rules.isPicture(r.code, r.header("Content-Type"), r.body?.source()?.let { s -> s.request(12); s.buffer.snapshot(minOf(12L, s.buffer.size).toInt()).toByteArray() } ?: ByteArray(0))
        }
    } catch (_: java.io.IOException) { null }
}
