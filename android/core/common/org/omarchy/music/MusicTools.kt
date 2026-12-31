package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.omarchy.music.ui.decodeImage
import org.omarchy.music.ui.fullFolderPath
import org.omarchy.music.ui.pixelsOf

/** The Python app's tools on your songs' files, on both: Fix albums and artists, Live in song names, Empty folders and
 *  the folders they all leave alone. The logic is in Fixup.kt, LiveNames.kt and EmptyFolders.kt; this reads the files,
 *  asks Deezer, and writes, moves and tidies. On the phone only the app's own downloads can change (FileTags). */
object MusicTools {
    /** Folders no scan here touches or moves songs into (Settings › Your music › Folders to leave alone). */
    var skip by mutableStateOf(listOf<String>())
        private set
    /** The live songs you chose to keep as they are. */
    private var liveKept = setOf<String>()
    /** The soundtrack-named songs you chose to keep as they are. */
    private var movieKept = setOf<String>()
    /** The songs alone in their album you chose to keep in it. */
    private var loneKept = setOf<String>()

    fun init() {
        skip = Prefs.text("fixup_skip").split('\n').filter { it.isNotBlank() }
        liveKept = Prefs.text("live_kept").split('\n').filter { it.isNotBlank() }.toSet()
        movieKept = Prefs.text("movie_kept").split('\n').filter { it.isNotBlank() }.toSet()
        loneKept = Prefs.text("lone_kept").split('\n').filter { it.isNotBlank() }.toSet()
    }

    fun chooseSkip(folders: List<String>) {
        skip = fixupSkipList(folders.map { n(it) })
        Prefs.setText("fixup_skip", skip.joinToString("\n"))
    }

    /** A path as the tools compare them: forward slashes. */
    private fun n(p: String) = p.replace('\\', '/')

    /** Your music folders as full paths. */
    fun roots(): List<String> = Music.folders.map { n(fullFolderPath(it.trimEnd('/'))) }

    /** A song's file as the scans name it (its real path, so Folders to leave alone works on the phone, where a song's
     *  address isn't a path) -> the address it is written through. */
    private val addr = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** The address to write a scan's file through. */
    private fun at(file: String): String = addr[file] ?: file

    /** (blocking) Your songs' files the tools may change, with their tags. */
    fun songs(progress: (String) -> Unit = {}): List<FixupSong> {
        val files = Music.mySongs().mapNotNull { it.file ?: Music.lib.items[it.id]?.file }.filter { FileTags.canWrite(it) }.distinct()
        return files.mapIndexedNotNull { i, f ->
            if (i % 50 == 0) progress("Reading your songs' tags… ${i + 1} of ${files.size}")
            val t = FileTags.read(Music.ctx, f) ?: return@mapIndexedNotNull null
            val path = if (f.startsWith("content:")) runCatching { FileTags.pathOf(f) }.getOrNull() ?: f else f
            addr[n(path)] = f
            FixupSong(n(path), t["title"].orEmpty().ifEmpty { f.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.') },
                t["artist"].orEmpty().ifEmpty { "Unknown artist" }, t["albumartist"].orEmpty(), t["album"].orEmpty(),
                t["tracknumber"].orEmpty(), t["date"].orEmpty())
        }
    }

    private fun deezer(url: String) = runCatching { Pictures.deezerPace(); httpJson(url) }.getOrNull()

    /** An album's songs on Deezer as {clean title: track number}, or null if it isn't there. */
    private fun deezerTracklist(artist: String, album: String): Map<String, Int>? {
        val q = "artist:\"$artist\" album:\"$album\""
        val best = deezer("https://api.deezer.com/search/album?q=${enc(q)}&limit=5")["data"].list
            .firstOrNull { norm(it["title"].str ?: "") == norm(album) } ?: return null
        val tracks = deezer("https://api.deezer.com/album/${best["id"].long}/tracks?limit=200")["data"].list
        val out = LinkedHashMap<String, Int>()
        tracks.forEachIndexed { i, tr ->
            val k = tr["track_position"].long?.toInt() ?: (i + 1)
            out.putIfAbsent(norm(cleanTitle(tr["title"].str ?: "")), k)
            out.putIfAbsent(norm(cleanTitle(tr["title_short"].str ?: "")), k)
        }
        out.remove("")
        return out.ifEmpty { null }
    }

    private fun lead(a: String) = a.split(Regex(",|;| feat\\.? | ft\\.? | featuring | with | & ")).firstOrNull()?.trim().orEmpty()

    /** Every album on Deezer the song is on (its single too), best match first. */
    private fun deezerSongAlbums(artist: String, title: String): List<String> {
        val q = "artist:\"${lead(artist).ifEmpty { artist }}\" track:\"${bareTitle(title).ifEmpty { title }}\""
        val out = ArrayList<String>()
        for (d in deezer("https://api.deezer.com/search?q=${enc(q)}&limit=25")["data"].list) {
            val a = d["artist"]["name"].str ?: ""
            val s = minOf(similar(norm(cleanTitle(d["title"].str ?: "")), norm(cleanTitle(title))),
                maxOf(similar(norm(lead(a)), norm(lead(artist))), similar(norm(a), norm(artist))))
            val name = d["album"]["title"].str ?: ""
            if (s >= 0.85 && name.isNotEmpty() && name !in out) out += name
        }
        return out
    }

    /** A picture's look as 64 bits (a difference hash at 9×8, in grey): covers that look alike have bits nearly the same. */
    internal fun pictureHash(data: ByteArray): Long? = runCatching {
        val img = decodeImage(data) ?: return null
        val (px, w, h) = pixelsOf(img)
        val grey = Array(8) { y -> IntArray(9) { x ->
            val p = px[(y * h / 8).coerceAtMost(h - 1) * w + (x * w / 9).coerceAtMost(w - 1)]
            ((p shr 16) and 0xff) * 30 + ((p shr 8) and 0xff) * 59 + (p and 0xff) * 11
        } }
        val flat = grey.flatMap { it.toList() }
        val mean = flat.average()
        if (flat.sumOf { (it - mean) * (it - mean) } / flat.size < 600.0 * 600.0) return null   // nearly blank
        var bits = 0L
        for (y in 0 until 8) for (x in 0 until 8) bits = (bits shl 1) or (if (grey[y][x] > grey[y][x + 1]) 1L else 0L)
        bits
    }.getOrNull()

    /** (blocking) What Fix albums and artists would change, and your songs; how many were left alone. */
    fun fixupScan(progress: (String) -> Unit): Triple<List<FixupChange>, List<FixupSong>, Int> {
        val songs = songs(progress)
        val looked = HashMap<Pair<String, String>, Map<String, Int>?>()
        val found = HashMap<Pair<String, String>, List<String>?>()
        progress("Looking for split albums, editions and singles…")
        val plan = fixupPlan(songs,
            tracklist = { a, al -> looked.getOrPut(norm(a) to norm(al)) { progress("Looking up “$al”…"); runCatching { deezerTracklist(a, al) }.getOrNull() } },
            findAlbum = { a, t -> found.getOrPut(norm(a) to norm(t)) { progress("Looking up “$t”…"); runCatching { deezerSongAlbums(a, t) }.getOrNull() } },
            coverOf = { f -> FileTags.cover(Music.ctx, at(f))?.let { pictureHash(it) } })
        val (kept, skipped) = fixupKept(plan, skip)
        return Triple(kept.filter { !ScanIgnore.has("fixup", ScanIgnore.fixupKey(it)) }, songs, skipped)
    }

    /** (blocking) Write the changes picked into the files; a single with no cover of its own gets its album's. Lines on what failed. */
    fun fixupApply(changes: List<FixupChange>): Pair<Int, List<String>> {
        var done = 0; val failed = ArrayList<String>()
        for (c in changes) {
            if (TagSync.write(Music.ctx, at(c.file), c.new)) {
                done++
                // A download of the app's shows what its library entry says (not its file's tags): the fix goes there
                // too, so it shows, and stays after a rescan and a restart.
                if ("artist" in c.new || "album" in c.new) Music.lib.items.values.filter { n(it.file) == n(at(c.file)) }.forEach { e ->
                    Music.lib.update(e.id) { it.copy(artist = c.new["artist"] ?: it.artist, album = c.new["album"] ?: it.album) }
                    Music.scope.launch(Dispatchers.Main) { Music.savedVersion++ }
                }
            } else failed += "${c.file.substringAfterLast('/')}: couldn't write its tags"
            c.cover?.let { from ->
                if (!FileTags.hasCover(Music.ctx, at(c.file))) FileTags.cover(Music.ctx, at(from))?.let { FileTags.writeCover(Music.ctx, at(c.file), Covers.jpeg(it)) }
            }
        }
        return done to failed
    }

    /** Where the changed songs' files would go (the PC: Artist/Album folders as yours are). */
    fun fixupMovesFor(changes: List<FixupChange>, songs: List<FixupSong>) =
        if (!FileTags.canMove) emptyList() else fixupMoves(changes, songs, roots(), skip, { FileTags.exists(it) }, { FileTags.subfolders(it) })

    /** (blocking) Move songs, then keep them where they were: the queue and playlists. (moved, what failed). */
    fun moveFiles(moves: List<Pair<String, String>>): Pair<Int, List<String>> {
        val moved = HashMap<String, String>(); val failed = ArrayList<String>()
        for ((src, dest) in moves) {
            // (the phone: moved through its own address, which a move keeps; the PC: by its path)
            val addrOf = at(src)
            val to = FileTags.move(Music.ctx, addrOf, dest)
            if (to != null) moved[n(addrOf)] = to else failed += "${src.substringAfterLast('/')}: couldn't move it"
        }
        if (moved.isNotEmpty()) Music.scope.launch(Dispatchers.Main) { Music.filesMoved(moved) }
        FolderCleanup.after(moved.keys.map { it.substringBeforeLast('/') })   // the folders they left, if no music is left there
        return moved.size to failed
    }

    fun liveFound(songs: List<FixupSong>) = liveNamesFound(songs, skip, liveKept).filter { !ScanIgnore.has("live", ScanIgnore.fileKey(it.file)) }

    /** (blocking) The live names picked made plain; the others remembered as kept. */
    fun liveApply(found: List<LiveName>, picked: List<FixupPick>): Int {
        val (renames, keep) = liveNamesApply(found, picked)
        var done = 0
        for ((f, title) in renames) if (TagSync.write(Music.ctx, at(f), mapOf("title" to title))) done++
        liveKept = liveKept + keep
        Prefs.setText("live_kept", liveKept.joinToString("\n"))
        return done
    }

    /** Fix genre names: one genre spelt more than one way. keep: the name most of its songs have; songs: name -> its songs' files. */
    class GenreGroup(val keep: String, val others: List<String>, val songs: Map<String, List<String>>) {
        val names get() = listOf(keep) + others
        fun count(name: String) = songs[name]?.size ?: 0
    }

    /** (blocking) The genres spelt more than one way among the songs the tools may change (none in Folders to leave alone). */
    fun genreFound(): List<GenreGroup> {
        val files = HashMap<String, MutableList<String>>()
        for (t in Music.mySongs()) {
            val f = t.file ?: Music.lib.items[t.id]?.file ?: continue
            if (!FileTags.canWrite(f) || inFolders(n(f), skip)) continue
            files.getOrPut(Music.genreTagOf(t)) { ArrayList() } += f   // (the tag as it is: this one writes them)
        }
        return genreDupes(files.mapValues { it.value.distinct().size }).filter { !ScanIgnore.has("genres", genreKey(it.first)) }
            .map { (keep, others) -> GenreGroup(keep, others, (listOf(keep) + others).associateWith { files[it].orEmpty().distinct() }) }
    }

    /** (blocking) Each group's songs given the name picked for it (null: left as they are); how many songs changed. */
    fun genreApply(found: List<GenreGroup>, picked: List<String?>): Int {
        var done = 0
        for ((g, name) in found.zip(picked)) {
            if (name.isNullOrBlank()) continue
            for (n in g.names) if (n != name) for (f in g.songs[n].orEmpty()) if (TagSync.write(Music.ctx, at(f), mapOf("genre" to name))) done++
        }
        return done
    }

    fun movieFound(songs: List<FixupSong>) = namesFound(songs, skip, movieKept, ::movieName).filter { !ScanIgnore.has("movie", ScanIgnore.fileKey(it.file)) }

    /** (blocking) The soundtrack notes picked taken off the names; the others remembered as kept. */
    fun movieApply(found: List<LiveName>, picked: List<FixupPick>): Int {
        val (renames, keep) = liveNamesApply(found, picked)
        var done = 0
        for ((f, title) in renames) if (TagSync.write(Music.ctx, at(f), mapOf("title" to title))) done++
        movieKept = movieKept + keep
        Prefs.setText("movie_kept", movieKept.joinToString("\n"))
        return done
    }

    /** Songs alone in their album or EP (the only one of it you have, the album not named for it): each as (file, album
     *  now, "song · artist", the song's name to make the album), so it becomes a single. Kept ones aren't offered again. */
    fun loneFound(songs: List<FixupSong>): List<LiveName> {
        val counts = Music.mySongs().filter { it.album.isNotBlank() }.groupingBy { Covers.albumKey(it) }.eachCount()
        val seen = HashSet<String>()
        val out = ArrayList<LiveName>()
        for (s in songs) {
            if (s.file.isEmpty() || !seen.add(s.file) || inFolders(s.file, skip) || liveKeptKey(s.file) in loneKept || ScanIgnore.has("lone", ScanIgnore.fileKey(s.file))) continue
            if (s.album.isBlank() || isSingle(s.album, s.title) || albumBase(s.album) == albumBase(s.title)) continue
            val n = counts[Covers.albumKey(Track("", title = s.title, artist = s.artist, album = s.album))] ?: 1
            if (n > 1) continue
            out += LiveName(s.file, s.album, "${s.title} · ${s.artist}", s.title.trim())
        }
        return out.sortedWith(compareBy({ norm(it.artist.substringAfter(" · ")) }, { norm(it.title) }))
    }

    /** (blocking) The lone songs picked get their own name as their album; the others remembered as kept. */
    fun loneApply(found: List<LiveName>, picked: List<FixupPick>): Int {
        val (renames, keep) = liveNamesApply(found, picked)
        var done = 0
        for ((f, album) in renames) if (TagSync.write(Music.ctx, at(f), mapOf("album" to album))) done++
        loneKept = loneKept + keep
        Prefs.setText("lone_kept", loneKept.joinToString("\n"))
        return done
    }

    /** (blocking) Your songs that show no cover (no saved or picked cover, no service picture, none in the file),
     *  by album, the artists' order. */
    fun noCovers(progress: (String) -> Unit = {}): List<List<Track>> {
        val songs = Music.mySongs()
        val bare = songs.filterIndexed { i, t ->
            if (i % 50 == 0) progress("Looking at your covers… ${i + 1} of ${songs.size}")
            val saved = Music.lib.items[t.id]?.art?.takeIf { it.isNotEmpty() && java.io.File(it).exists() } != null
            val picked = Pictures.cover(t.artist, t.album.ifEmpty { t.title }).isNotEmpty() ||
                Pictures.oldCover(t.artist, t.album.ifEmpty { t.title }).isNotEmpty()
            !saved && !picked && t.thumb.isEmpty() && (t.file == null || !runCatching { FileTags.hasCover(Music.ctx, t.file!!) }.getOrDefault(false))
        }
        return bare.groupBy { Covers.albumKey(it) }.values.filter { g -> !ScanIgnore.has("nocover", ScanIgnore.albumKey(g[0].artist, g[0].album.ifEmpty { g[0].title })) }.sortedWith(compareBy({ norm(it[0].artist) }, { norm(it[0].album) }))
    }

    /** (blocking) Folders in your music folders with no songs left in them. */
    fun emptyScan(): List<EmptyFolder> {
        if (!FileTags.canListFolders) return emptyList()
        val (files, dirs) = FileTags.listTree(roots())
        return emptyFoldersOffered(emptyFolders(roots(), files, dirs), skip).filter { !ScanIgnore.has("empty", it.folder) }
    }

    /** (blocking) The folders picked, into the Recycle Bin, if they still have no songs. How many went. */
    fun emptyRemove(folders: List<EmptyFolder>): Int {
        val gone = folders.filter { f ->
            val (now, _) = FileTags.listTree(listOf(f.folder))
            !hasMusic(now.keys.map { it.substringAfterLast('/') }) && FileTags.removeFolder(f.folder)
        }
        FolderCleanup.after(gone.map { n(it.folder).trimEnd('/').substringBeforeLast('/') })   // the folders above, if that left them bare
        return gone.size
    }
}
