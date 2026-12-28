package org.omarchy.music

import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.omarchy.music.DiscordCoverRules as Rules

/** The playing song's cover as an address Discord can show. A streamed song has one; a song of yours has its cover
 *  found online: its album's by name, on Deezer; for sessions and demos the album they belong to (9.1.7, the owner's,
 *  [AlbumCoverRules]), or Genius's; else the song's own ([SongCovers]). Of those that aren't surely right, the one that
 *  looks like the cover in the file goes first. An address that doesn't open isn't given to Discord (it showed a grey
 *  "?"). Nothing is put online for it. */
object DiscordCovers {
    /** What was found for a song ("" nothing) and until when it holds (the clock, ms). */
    private class Got(val url: String, val until: Long)
    private val got = ConcurrentHashMap<String, Got>()
    private val looking = ConcurrentHashMap.newKeySet<String>()

    // (tests swap these: nothing of theirs goes online)
    internal var clock: () -> Long = { System.currentTimeMillis() }
    /** Whether a picture opens at the address; null: the network couldn't say. */
    internal var opens: (String) -> Boolean? = { opensNow(it) }
    internal var fetch: (String) -> ByteArray? = { u -> CoverCache.bytes(u) { httpBytes(it) } }

    internal fun clear() { got.clear(); googled.clear() }
    /** The songs nothing was found for are looked for again now, not in ten minutes (Refresh, under Discord). */
    fun again() { got.values.removeIf { it.url.isEmpty() } }

    private fun fileOf(t: Track): String? = t.file?.takeIf { it.isNotEmpty() } ?: Music.lib.items[t.id]?.file?.takeIf { it.isNotEmpty() }
    private fun thumb(t: Track): String? = Rules.usable(t.thumb) ?: Rules.usable(runCatching { sizedThumb(t.thumb, 640) }.getOrNull())

    // ---- the picture you gave an album yourself (9.1.7, the owner's: DiscordPickRules) ----
    @Volatile private var made: Pair<String, List<DiscordPickRules.Pick>>? = null
    private fun picks(): List<DiscordPickRules.Pick> {
        val text = Prefs.text(DiscordPickRules.PREF)
        made?.takeIf { it.first == text }?.let { return it.second }
        return DiscordPickRules.parse(text).also { made = text to it }
    }
    fun picked(t: Track): String? = DiscordPickRules.find(picks(), t.title, t.artist, t.album)?.url
    /** Whether the songs are one song, or of one album (then one address is for all of them). */
    fun oneAlbum(songs: List<Track>): Boolean = songs.size == 1 || (songs[0].album.isNotBlank() &&
        songs.map { DiscordPickRules.of(it.title, it.album) }.distinct().size == 1)
    /** The songs' album shows this picture ("" for the one the app finds): for each artist of it (a soundtrack has many). */
    fun setPicked(songs: List<Track>, url: String) {
        var all = picks()
        for (t in songs.distinctBy { norm(it.artist) }) all = if (url.isEmpty()) DiscordPickRules.cleared(all, t.title, t.artist, t.album)
            else DiscordPickRules.set(all, DiscordPickRules.Pick(t.artist, t.album, t.title, url, clock()))
        Prefs.setText(DiscordPickRules.PREF, DiscordPickRules.write(all))
    }
    /** (blocking) Why the address can't be used, or "" (a picture opens there). */
    fun check(url: String): String = when (opens(url)) { true -> ""; false -> DiscordPickRules.NO_PICTURE; null -> DiscordPickRules.NO_NET }

    /** (blocking) Covers online to pick from, for a song's album: Deezer's and Genius's by name, then what the cover
     *  picker finds (Google's with your key, Genius's, Wikipedia's). */
    fun choices(t: Track): List<Pictures.Choice> {
        val name = t.album.ifBlank { t.title }; val parent = AlbumCoverRules.parent(t.album)
        val out = ArrayList<Pictures.Choice>()
        for (n in listOf(name, parent).filter { it.isNotEmpty() }) for (genius in listOf(false, true))
            SongCovers.ofAlbum(t.artist, n, genius)?.takeIf { it.isNotEmpty() }?.let { out += Pictures.Choice(it, it, if (genius) "Genius" else "Deezer") }
        for (n in listOf(name, parent).filter { it.isNotEmpty() }) out += runCatching { Pictures.coverChoices(splitArtists(t.artist).firstOrNull() ?: t.artist, n) }.getOrDefault(emptyList())
        return out.filter { Rules.usable(it.url) != null }.distinctBy { it.url }
    }

    /** The address to show for the song, or null (none, or still being looked for: ask again). */
    fun of(t: Track): String? {
        val mine = Rules.usable(picked(t))
        val k = "${t.id}|${norm(t.artist)}|${norm(t.title)}|${t.album}|${t.thumb}|${mine.orEmpty()}"
        val had = got[k]
        if (had != null && clock() < had.until) return had.url.ifEmpty { null }
        if (looking.add(k)) Thread({
            try { got[k] = runCatching { find(t) }.getOrElse { Got("", clock() + Rules.RETRY_MS) } } finally { looking.remove(k) }
        }, "discord-cover").apply { isDaemon = true }.start()
        // The picture you gave it, or a streamed song's own cover, shows at once (it opens nearly always) and is taken back if it doesn't open
        return if (had != null) had.url.ifEmpty { null } else mine ?: thumb(t)
    }

    /** (blocking) */
    private fun find(t: Track): Got {
        var unsure = false   // (something couldn't be asked: what's found holds for ten minutes, not for good)
        fun good(u: String?): String? {
            val a = Rules.usable(u) ?: return null
            return when (opens(a)) { true -> a; false -> null; null -> { unsure = true; null } }
        }
        fun album(name: String, genius: Boolean): String? = if (name.isBlank()) null
            else SongCovers.ofAlbum(t.artist, name, genius).also { if (it == null) unsure = true }
        fun held(u: String) = Got(u, if (unsure || u.isEmpty()) clock() + Rules.RETRY_MS else Long.MAX_VALUE)

        good(picked(t))?.let { return held(it) }
        good(thumb(t))?.let { return held(it) }
        val file = fileOf(t) ?: return held(online(t, ::good).orEmpty())
        good(Pictures.cover(t.artist, t.album.ifEmpty { t.title }))?.let { return held(it) }   // (one you picked, from the web)
        good(album(t.album, false))?.let { return held(it) }
        val parent = AlbumCoverRules.parent(t.album)
        val own by lazy { ownCover(t, file) }
        var first: String? = null
        for (get in listOf({ good(album(parent, false)) }, { good(album(t.album, true)) }, { good(album(parent, true)) }, { online(t, ::good) })) {
            val u = get() ?: continue
            val mine = own ?: return held(u)
            if (runCatching { alike(mine, fetch(u)) }.getOrDefault(false)) return held(u)
            if (first == null) first = u
        }
        // Google's pictures (only with your own key in Settings): one that looks like the cover in the file, else none
        own?.let { mine -> google(t).firstOrNull { runCatching { alike(mine, fetch(it)) }.getOrDefault(false) && good(it) != null } }?.let { return held(it) }
        return held(first.orEmpty())
    }

    private val googled = ConcurrentHashMap<String, List<String>>()   // by album: Google counts every search
    private fun google(t: Track): List<String> = googled.getOrPut(norm(t.artist) + "|" + DiscordPickRules.of(t.title, t.album)) {
        runCatching { Pictures.google("${splitArtists(t.artist).firstOrNull().orEmpty()} ${t.album.ifBlank { t.title }} album cover", 8) }.getOrDefault(emptyList())
            .mapNotNull { Rules.usable(it.url) } }

    /** The song's own cover online. The address kept for it doesn't open any more: looked up anew, once. */
    private fun online(t: Track, good: (String?) -> String?): String? {
        fun look() = SongCovers.look(t.copy(source = if (t.isFile) "lastfm" else t.source))
        val u = look().ifEmpty { return null }
        good(u)?.let { return it }
        if (Rules.usable(u) != null && opens(u) == null) return null
        SongCovers.forget(t.title, t.artist)
        return look().takeIf { it != u }?.let(good)
    }

    /** The song's cover on this device, small, to compare with: the download's, else the one in its file, else its folder's. */
    private fun ownCover(t: Track, file: String): ByteArray? = sequenceOf<() -> ByteArray?>(
        { Music.lib.items[t.id]?.art.orEmpty().takeIf { it.isNotEmpty() && !it.startsWith("http") }?.let { File(it.removePrefix("file:")) }?.takeIf { it.isFile }?.readBytes() },
        { embeddedPicture(Music.ctx, file) },
        { FolderCover.bytes(file, t.album) },
    ).firstNotNullOfOrNull { get -> runCatching { get()?.takeIf { it.isNotEmpty() }?.let { smallJpeg(it, Rules.PX) } }.getOrNull() }

    /** Whether the two show the same picture (another size or another saving of it is the same). */
    private fun alike(own: ByteArray, other: ByteArray?): Boolean {
        val b = smallJpeg(other ?: return false, Rules.PX) ?: return false
        val x = MusicTools.pictureHash(own) ?: return false; val y = MusicTools.pictureHash(b) ?: return false
        return java.lang.Long.bitCount(x xor y) <= COVER_ALIKE
    }

    /** (only its first bytes are read: enough to tell, and next to no data) */
    private fun opensNow(url: String): Boolean? = try {
        HTTP.newCall(Request.Builder().url(url).header("User-Agent", APP_UA).build()).execute().use { r ->
            if (r.code == 429 || r.code >= 500) null
            else Rules.isPicture(r.code, r.header("Content-Type"), r.body?.source()?.let { s -> s.request(12); s.buffer.snapshot(minOf(12L, s.buffer.size).toInt()).toByteArray() } ?: ByteArray(0))
        }
    } catch (_: java.io.IOException) { null }
}
