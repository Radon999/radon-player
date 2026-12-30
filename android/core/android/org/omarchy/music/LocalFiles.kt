package org.omarchy.music

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/** The songs in your own folders on the phone (Music/ to start; more in the accounts
 *  menu), from Android's media library. Songs in the app's own downloads folder are left
 *  out when the library has them; the rest of them (saved before the app was installed
 *  again) always show. A song that turns up after the first scan was added now; on the
 *  first scan, when it was last written. */
class LocalFiles(private val ctx: Context) {
    private val index = File(ctx.cacheDir, "local.json")
    private val ser = MapSerializer(String.serializer(), Seen.serializer())

    @Serializable
    data class Seen(val modified: Long, val added: Double, val wav: List<String>? = null)   // wav: a WAV's own title, artist, album

    @Volatile var files: List<Track> = emptyList()

    /** A song file of yours by its path (the PC reads any file; here: one the phone's scan knows). */
    fun trackOf(path: String): Track? = files.firstOrNull { it.file == path }
    @Volatile var paths: Map<String, String> = emptyMap()   // a song's address: its folder, as "Music/Album/"
        private set
    /** Every song's genre on the phone, by its media library number (Android 11 and up know them). */
    @Volatile var genres: Map<String, String> = emptyMap()
        private set
    /** Every song's folder on the phone (downloads too), by its media library number. */
    @Volatile var allPaths: Map<String, String> = emptyMap()
        private set
    /** Each song's album artist, track and disc numbers, as the media library has them (by its address). */
    @Volatile var extras: Map<String, SongExtra> = emptyMap()
        private set
    @Volatile var scanning = false
    var scanned = 0.0

    /** A chosen folder as Choose folders shows it. */
    fun shownFolder(folder: String): String = folder.trimEnd('/') + "/"

    /** (8.2.1) How many of the app's own downloads sit right in each folder (files: each download's address), by the
     *  folder the phone's last read of your music saw it in. */
    fun downloadCounts(files: Collection<String>): Map<String, Int> {
        val where = allPaths
        return files.mapNotNull { f -> mediaId(f)?.let { where[it] } }.groupingBy { it }.eachCount()
    }

    /** How many songs sit right in each folder on the phone, as "Music/…/": for picking. */
    fun folderCounts(): Map<String, Int> {
        val out = HashMap<String, Int>()
        query { _, _, path, _ ->
            val p = path.trimEnd('/') + "/"
            if (!p.startsWith(DOWNLOADS)) out[p] = (out[p] ?: 0) + 1
        }
        return out
    }

    @Volatile private var rescued = false

    /** Read the media library again (blocking). Returns whether anything changed. */
    fun scan(folders: List<String>, saved: Set<String>): Boolean {
        // (once a start: songs an old rename left in a folder made of their address come back to their album's)
        if (!rescued) { rescued = true
            FileTags.rescueStrays(ctx).takeIf { it.isNotEmpty() }?.let { Crashes.note("Put back in your music (an old rename had moved ${if (it.size == 1) "it" else "them"} to a wrong folder): " + it.take(8).joinToString("; ")) } }
        val seen = readText(index)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() } ?: emptyMap()
        val first = seen.isEmpty()
        val keep = HashMap<String, Seen>()
        val out = ArrayList<Track>()
        val where = HashMap<String, String>()
        val genre = HashMap<String, String>()
        val everyPath = HashMap<String, String>()
        val extra = HashMap<String, SongExtra>()
        val gCol = if (android.os.Build.VERSION.SDK_INT >= 30) "genre" else null
        val listed = HashSet<String>()
        var leftOut = false
        val each = fun(c: android.database.Cursor, uri: String, path: String, modified: Long) {
            mediaId(uri)?.let { listed += it }
            if (gCol != null) c.getColumnIndex(gCol).takeIf { it >= 0 }?.let { i -> c.getString(i)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { g -> mediaId(uri)?.let { id -> genre[id] = g } } }
            everyPath[mediaId(uri) ?: uri] = path.trimEnd('/') + "/"
            if (mediaId(uri) in saved || (!path.startsWith(DOWNLOADS) && folders.none { path.startsWith(it) })) return
            if (uri in keep) return   // (a file is one song, however many of your folders it is in)
            where[uri] = path.trimEnd('/') + "/"
            runCatching {
                val aa = c.getColumnIndex("album_artist").takeIf { it >= 0 }?.let { c.getString(it) }?.trim().orEmpty()
                val (no, disc) = SongExtraRules.fromAndroid(c.getColumnIndex(MediaStore.Audio.Media.TRACK).takeIf { it >= 0 }?.let { c.getInt(it) } ?: 0)
                if (aa.isNotEmpty() || no > 0 || disc > 0) extra[uri] = SongExtra(aa, no, disc)
            }
            val old = seen[uri]
            if (old != null && old.modified != modified) CoverStamp.changed(uri)   // (changed since, here or elsewhere: its cover may be another)
            val added = old?.added ?: if (first) modified.toDouble() else now()
            // A WAV: Android's library reads no tags from one (its name is the file's, its album the folder's, its artist
            // unknown), so a WAV you tagged went back to "Unknown artist" at the next scan. Its tags are read from the
            // file itself, once each time it changes.
            val name = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME).takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty()
            // (a song the phone leaves out of its music: its names are read from the file too, the phone's may be empty)
            val wav = if (leftOut) old?.wav?.takeIf { old.modified == modified } ?: ownTags(c)
                else if (!name.endsWith(".wav", true)) null
                else old?.wav?.takeIf { old.modified == modified } ?: wavTags(c)
            keep[uri] = Seen(modified, added, wav)
            val t = track(c, uri, added)
            val named = if (leftOut && (t.title == "Unknown" || t.title.isBlank())) t.copy(title = name.substringBeforeLast('.')) else t
            out += if (wav == null) named else named.copy(title = wav.getOrNull(0).orEmpty().ifBlank { named.title },
                artist = wav.getOrNull(1).orEmpty().ifBlank { named.artist }, album = wav.getOrNull(2).orEmpty().ifBlank { named.album })
        }
        query(each)
        // Songs in your folders that the phone's own list of music leaves out (it read the file again after a Cut and no
        // longer counts it as music: “Nothing Left To Say”, 6 Dec 2026, there in the folder and playable, gone from My
        // music): found among all its files, by their kind, and listed as the songs they are.
        leftOut = true
        runCatching { val before = out.size; val why = ArrayList<String>()
            others(listed) { c, uri, path, modified, what -> val n = out.size; each(c, uri, path, modified); if (out.size > n) why += what }
            if (out.size > before && why.sorted().joinToString("|").hashCode().toString() != Prefs.text("left_out_told")) { Prefs.setText("left_out_told", why.sorted().joinToString("|").hashCode().toString())
                Crashes.note("${why.size} song${if (why.size != 1) "s" else ""} in your folders the phone doesn't list as music (shown in My music all the same): " + why.take(8).joinToString("; ")) }
        }
        val changed = out != files || extra != extras   // (a song named anew counts: a WAV whose tags were just written)
        extras = extra
        files = out
        paths = where
        genres = genre
        allPaths = everyPath
        if (keep != seen) writeAtomic(index, JSON.encodeToString(ser, keep))
        scanned = now()
        return changed
    }

    /** A file's title, artist and album as its own tags have them (any kind of song file); null if it can't be read. */
    private fun ownTags(c: android.database.Cursor): List<String>? = runCatching {
        @Suppress("DEPRECATION") val i = c.getColumnIndex(MediaStore.MediaColumns.DATA)
        val path = c.getString(i)?.takeIf { it.isNotBlank() } ?: return@runCatching null
        if (path.endsWith(".wav", true)) return@runCatching wavTags(c)
        val tags = FileTags.read(ctx, path) ?: return@runCatching null
        listOf(tags["title"].orEmpty().trim(), tags["artist"].orEmpty().trim(), tags["album"].orEmpty().trim())
    }.getOrNull()

    /** Every song file the phone knows of that its list of music ([query]) didn't give (listed: the ones it did, by
     *  their numbers): by the file's kind, whatever the phone takes it for. what: its name and how the phone has it. */
    private fun others(listed: Set<String>, each: (android.database.Cursor, String, String, Long, String) -> Unit) {
        if (android.os.Build.VERSION.SDK_INT < 30) return   // (before Android 11 the list of all files has no artist or album to read)
        val kinds = listOf("flac", "mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "wma", "aiff", "aif", "aifc", "wav", "dsf")
        val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.DISPLAY_NAME, @Suppress("DEPRECATION") MediaStore.MediaColumns.DATA,
            MediaStore.Audio.Media.TRACK, "genre", "album_artist", "is_music", "media_type", "mime_type")
        ctx.contentResolver.query(MediaStore.Files.getContentUri("external"), cols,
            kinds.joinToString(" OR ") { "${MediaStore.Audio.Media.DISPLAY_NAME} LIKE ?" }, kinds.map { "%.$it" }.toTypedArray(), null)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            val modCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                if (id.toString() in listed) continue
                // (the same address the phone's music list gives a song: a song that was listed before keeps its plays,
                // its place in playlists and its favorite)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                fun s(col: String) = runCatching { c.getString(c.getColumnIndexOrThrow(col)) }.getOrNull() ?: "none"
                each(c, uri, c.getString(pathCol) ?: "", c.getLong(modCol),
                    "${c.getString(nameCol)} (is_music ${s("is_music")}, media_type ${s("media_type")}, ${s("mime_type")})")
            }
        }
    }

    /** A WAV's title, artist and album as its own tags have them ("" for one it doesn't name); null if the file
     *  can't be read here (then asked again at the next scan). */
    private fun wavTags(c: android.database.Cursor): List<String>? = runCatching {
        @Suppress("DEPRECATION") val i = c.getColumnIndex(MediaStore.MediaColumns.DATA)
        val f = File(c.getString(i)?.takeIf { it.isNotBlank() } ?: return@runCatching null)
        if (!f.canRead()) return@runCatching null
        val tags = WavTags.read(f) ?: return@runCatching null
        listOf(tags["title"].orEmpty().trim(), tags["artist"].orEmpty().trim(), tags["album"].orEmpty().trim())
    }.getOrNull()

    private fun track(c: android.database.Cursor, uri: String, added: Double): Track {
        val title = c.getString(c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)) ?: "Unknown"
        val artist = c.getString(c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST))
            ?.takeIf { it != MediaStore.UNKNOWN_STRING } ?: "Unknown artist"
        val album = c.getString(c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)) ?: ""
        val dur = c.getLong(c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)) / 1000.0
        val id = "f" + uri.hashCode().toUInt().toString(16)
        // (a song cut here: its new length, while the phone's list still gives the old one)
        return Track(id = id, source = "file", title = title, artist = artist,
            album = album, duration = SongCutter.shownLength(id, dur), file = uri, added = added)
    }

    /** Every song on the phone, in your folders or not, by where it is ("Music/Album/01 Song.flac"), for
     *  finding the files a playlist names (blocking). */
    fun everywhere(): Map<String, Track> {
        val out = LinkedHashMap<String, Track>()
        val mine = files.associateBy { it.file }
        query { c, uri, path, modified ->
            val name = c.getString(c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)) ?: return@query
            out[path.trimEnd('/') + "/" + name] = mine[uri] ?: track(c, uri, modified.toDouble())
        }
        return out
    }

    private fun query(each: (android.database.Cursor, String, String, Long) -> Unit) {
        val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.RELATIVE_PATH,
            MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.DISPLAY_NAME, @Suppress("DEPRECATION") MediaStore.MediaColumns.DATA,
            MediaStore.Audio.Media.TRACK) +
            (if (android.os.Build.VERSION.SDK_INT >= 30) arrayOf("genre", "album_artist") else emptyArray())
        ctx.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE")?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            val modCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            while (c.moveToNext()) {
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)).toString()
                each(c, uri, c.getString(pathCol) ?: "", c.getLong(modCol))
            }
        }
    }

    companion object {
        /** The media library's number for a song: the same whichever volume name its address uses. */
        fun mediaId(uri: String) = uri.takeIf { it.startsWith("content://media/") }?.substringAfterLast('/')
        const val DOWNLOADS = "Music/Omarchy Music/"   // where this app saves songs
        fun idOf(uri: String?) = uri?.let { mediaId(it) }
    }
}
