package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

/** The songs in your folders on the PC, read from the folders (the phone's come from Android's media library):
 *  each file's tags, kept with its last-changed time so only new or changed files are read again. A folder is a path,
 *  or "Music/…" for one in your home folder. */
class LocalFiles(private val ctx: Ctx) {
    private val index = File(ctx.cacheDir, "local.json")
    private val reread = File(ctx.cacheDir, "local.artists")
    private val ser = MapSerializer(String.serializer(), Seen.serializer())

    @Serializable
    data class Seen(val modified: Long, val added: Double, val title: String = "", val artist: String = "", val album: String = "",
                    val duration: Double = 0.0, val genre: String = "", val albumArtist: String = "", val track: Int = 0, val disc: Int = 0)

    @Volatile var files: List<Track> = emptyList()
    @Volatile var paths: Map<String, String> = emptyMap(); private set
    @Volatile var genres: Map<String, String> = emptyMap(); private set
    @Volatile var allPaths: Map<String, String> = emptyMap(); private set
    /** Each song file's album artist, track and disc numbers, as its tags have them. */
    @Volatile var extras: Map<String, SongExtra> = emptyMap()
    @Volatile var scanning = false
    var scanned = 0.0

    init { Logger.getLogger("org.jaudiotagger").level = Level.OFF }

    private val home = File(System.getProperty("user.home"))
    private fun dirOf(folder: String) = File(folder).takeIf { it.isAbsolute } ?: File(home, folder)
    /** A file's folder as the app shows it: "Music/Album/" under your home folder, else its full path. */
    private fun shown(dir: File): String {
        val p = dir.path.replace('\\', '/')
        val h = home.path.replace('\\', '/') + "/"
        return (if (p.startsWith(h)) p.removePrefix(h) else p).trimEnd('/') + "/"
    }

    /** A chosen folder as Choose folders shows it (so one picked in the folder window is ticked there too). */
    fun shownFolder(folder: String): String = shown(dirOf(folder))

    /** The folders to read, each once: the same one written two ways (or under another name for the same place), and one
     *  inside another, are read a single time (8.2: read twice, every song in them was in My music twice). */
    private fun roots(folders: List<String>): List<File> {
        val win = File.separatorChar == '\\'
        fun key(f: File) = (runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)).replace('\\', '/').trimEnd('/').let { if (win) it.lowercase() else it }
        val dirs = folders.map(::dirOf).filter { it.isDirectory }.distinctBy { key(it) }
        return dirs.filter { d -> dirs.none { o -> o !== d && key(d).startsWith(key(o) + "/") } }
    }

    /** (8.2.1) How many of the app's own downloads sit right in each folder, as Choose folders names folders (files: where each download is). */
    fun downloadCounts(files: Collection<String>): Map<String, Int> =
        files.mapNotNull { f -> runCatching { File(f).takeIf { it.isFile }?.parentFile?.let { shown(it) } }.getOrNull() }.groupingBy { it }.eachCount()

    fun folderCounts(): Map<String, Int> = files.groupingBy { paths[it.file] ?: "" }.eachCount()

    fun scan(folders: List<String>, saved: Set<String>): Boolean {
        val seen = readText(index)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() } ?: emptyMap()
        val first = seen.isEmpty()
        // Files read before every artist was kept are read once more (their dates added stay).
        val again = !reread.exists()
        val keep = HashMap<String, Seen>()
        val out = ArrayList<Track>()
        val where = HashMap<String, String>()
        val genre = HashMap<String, String>()
        val extra = HashMap<String, SongExtra>()
        val savedKeys = saved.mapTo(HashSet()) { FileKeys.key(it) }   // (8.4.23) one file however its path is written
        for (folder in roots(folders)) {
            folder.walkTopDown().filter { it.isFile && it.extension.lowercase() in AUDIO }.forEach { f ->
                val path = f.path
                if (path in saved || FileKeys.key(path) in savedKeys || path in keep) return@forEach   // (a file is one song, however it was come by)
                val mod = f.lastModified()
                val old = seen[path]
                if (old != null && old.modified != mod) CoverStamp.changed(path)   // (changed since, here or elsewhere: its cover may be another)
                // (9.0.5: an Opus or AAC file read before the app could read their tags has no length: read again)
                val s = if (old != null && old.modified == mod && !again && (old.duration > 0 || f.extension.lowercase() !in setOf("opus", "ogg", "aac"))) old else read(f, mod, old?.added ?: if (first) mod / 1000.0 else now())
                keep[path] = s
                where[path] = shown(f.parentFile)
                if (s.genre.isNotEmpty()) genre[path] = s.genre
                if (s.albumArtist.isNotEmpty() || s.track > 0 || s.disc > 0) extra[path] = SongExtra(s.albumArtist, s.track, s.disc)
                out += Track(id = "f" + path.hashCode().toUInt().toString(16), source = "file", title = FileNameRules.title(f.nameWithoutExtension, s.title, s.artist), artist = s.artist,
                    album = s.album, duration = s.duration, file = path, added = s.added)
            }
        }
        out.sortBy { norm(it.title) }
        // A file whose tags were edited elsewhere counts as a change too (the lists showed the old words until a restart).
        val changed = out.map { listOf(it.file, it.title, it.artist, it.album) } != files.map { listOf(it.file, it.title, it.artist, it.album) } || extra != extras
        files = out; paths = where; genres = genre; allPaths = where; extras = extra
        if (keep != seen) writeAtomic(index, JSON.encodeToString(ser, keep))
        if (again) runCatching { reread.createNewFile() }
        scanned = now()
        return changed
    }

    /** A song file as a song (one opened with Radon Player, or named on the command line): the one in your music if
     *  it's there, else read now. */
    fun trackOf(path: String): Track? {
        val f = File(path).takeIf { it.isFile && it.extension.lowercase() in AUDIO } ?: return null
        files.firstOrNull { it.file == f.path }?.let { return it }
        val s = read(f, f.lastModified(), now())
        return Track(id = "f" + f.path.hashCode().toUInt().toString(16), source = "file", title = FileNameRules.title(f.nameWithoutExtension, s.title, s.artist), artist = s.artist,
            album = s.album, duration = s.duration, file = f.path, added = s.added)
    }

    /** A file's tags (its name when it has none: "Artist - Title"). */
    private fun read(f: File, mod: Long, added: Double): Seen {
        val (nameArtist, nameTitle) = f.nameWithoutExtension.replace(Regex("^\\d+[ .-]+"), "").split(" - ", limit = 2)
            .let { if (it.size == 2) it[0] to it[1] else "" to it[0] }
        // (9.0.5) Opus and AAC, which the tag library can't read: they were all "Unknown artist", 0:00 long
        MoreTags.read(f)?.let { m ->
            fun tag(k: String) = m[k].orEmpty().trim()
            return Seen(mod, added, tag("title").ifEmpty { nameTitle }, tag("artist").ifEmpty { nameArtist.ifEmpty { "Unknown artist" } }, tag("album"),
                SongCut.length(f, f.extension.lowercase()) ?: 0.0, tag("genre"), tag("albumartist"), SongExtraRules.number(tag("tracknumber")), SongExtraRules.number(tag("disc")))
        }
        return try {
            val a = org.jaudiotagger.audio.AudioFileIO.read(f)
            val t = a.tag
            fun tag(k: org.jaudiotagger.tag.FieldKey) = runCatching { t?.getFirst(k) }.getOrNull().orEmpty().trim()
            Seen(mod, added, tag(org.jaudiotagger.tag.FieldKey.TITLE).ifEmpty { nameTitle },
                artists(t).ifEmpty { nameArtist.ifEmpty { "Unknown artist" } },
                tag(org.jaudiotagger.tag.FieldKey.ALBUM), (a.audioHeader?.trackLength ?: 0).toDouble(), tag(org.jaudiotagger.tag.FieldKey.GENRE),
                tag(org.jaudiotagger.tag.FieldKey.ALBUM_ARTIST), SongExtraRules.number(tag(org.jaudiotagger.tag.FieldKey.TRACK)),
                SongExtraRules.number(tag(org.jaudiotagger.tag.FieldKey.DISC_NO)))
        } catch (e: Exception) {
            Seen(mod, added, nameTitle, nameArtist.ifEmpty { "Unknown artist" })
        }
    }

    /** Every artist a file names ("Post Malone, Swae Lee"): a FLAC keeps one tag an artist, and the first alone lost the rest. */
    private fun artists(t: org.jaudiotagger.tag.Tag?): String =
        runCatching { t?.getAll(org.jaudiotagger.tag.FieldKey.ARTIST) }.getOrNull().orEmpty()
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")

    fun everywhere(): Map<String, Track> = files.associateBy { (paths[it.file] ?: "") + File(it.file ?: "").name }

    companion object {
        val AUDIO = setOf("flac", "mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "wav", "aiff", "aif", "aifc", "wma", "alac", "dsf")
        /** The PC has no media library numbers: a song is its path. */
        fun mediaId(uri: String): String? = uri.takeIf { it.isNotEmpty() }
        const val DOWNLOADS = "Music/Radon Player/"
        fun idOf(uri: String?): String? = uri?.takeIf { it.isNotEmpty() }
    }
}
