package org.omarchy.music

import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File

/** Your songs' files, for the tools that fix them (Fix albums and artists, Live in song names, Empty folders): their
 *  tags read and written (any format, jaudiotagger: as mutagen on the Python app), moved, and empty folders found. */
object FileTags {
    /** On the PC every file of yours can be fixed, moved and tidied. */
    const val canMove = true
    const val canListFolders = true
    /** On the PC your own FLACs keep their own writer (Tags.write); this is the phone's. */
    const val OWN_BY_TAGLIB = false
    fun writeOwn(uri: String, changes: Map<String, String>): Boolean = false
    /** (the phone's: a song's file name when its address is a number; on the PC the address is the path) */
    fun nameOf(uri: String): String? = null
    /** Why this file's tags can't be written, in words ("" when nothing known stands in the way). */
    fun whyNot(uri: String): String = runCatching {
        val f = file(uri)
        if (!f.isFile) "the file isn't there any more (${f.name})" else if (!f.canWrite()) "the file can't be changed: it is read-only or open in another app (${f.name})" else ""
    }.getOrDefault("")

    private val KEYS = mapOf("title" to FieldKey.TITLE, "artist" to FieldKey.ARTIST, "albumartist" to FieldKey.ALBUM_ARTIST,
        "album" to FieldKey.ALBUM, "tracknumber" to FieldKey.TRACK, "date" to FieldKey.YEAR, "genre" to FieldKey.GENRE,
        "mood" to FieldKey.MOOD)   // Moods: Vorbis MOOD, ID3 TMOO, MP4's iTunes MOOD

    private fun file(uri: String) = File(if (uri.startsWith("file:")) java.net.URI(uri).path else uri)
    /** A song's file as a path (the PC's are paths already). */
    fun readAgain(uri: String) {}   // (the PC reads a changed file at its next look through your folders)
    fun pathOf(uri: String): String? = runCatching { file(uri).path }.getOrNull()

    fun canWrite(uri: String) = file(uri).let { it.isFile && it.canWrite() }
    /** Whether the app can change the file at all (the phone tells its downloads apart here; the PC has nothing to). */
    fun canChange(uri: String) = canWrite(uri)

    /** The file's tags (title, artist, albumartist, album, tracknumber, date, genre, mood), or null if unreadable. */
    fun read(ctx: Ctx, uri: String): Map<String, String>? = (if (isWav(uri)) WavTags.read(file(uri)) else MoreTags.read(file(uri))?.filterKeys { it in KEYS }) ?: runCatching {
        val tag = AudioFileIO.read(file(uri)).tag ?: return@runCatching emptyMap()
        KEYS.mapValues { (_, k) -> runCatching { tag.getAll(k).filter { it.isNotBlank() }.joinToString(", ") }.getOrDefault("") }
    }.getOrNull()

    /** The disc the song is on, from its tags ("2", "2/3"); 0 when they don't say or it can't be read. */
    fun disc(ctx: Ctx, uri: String): Int = runCatching {
        if (isWav(uri)) return@runCatching 0
        MoreTags.read(file(uri))?.let { return@runCatching SongExtraRules.number(it["disc"].orEmpty()) }
        val tag = AudioFileIO.read(file(uri)).tag ?: return@runCatching 0
        tag.getFirst(FieldKey.DISC_NO).trim().substringBefore('/').trim().toIntOrNull() ?: 0
    }.getOrDefault(0)

    /** WAVs are tagged by WavTags (their ID3 and LIST INFO chunks), which keeps the studio chunks some have
     *  (bext, regn, DGDA…) that the tag library chokes on. */
    private fun isWav(uri: String) = uri.substringAfterLast('.').equals("wav", true)

    /** A name written into a file that isn't one of your songs yet (Separate's new song, before it is put beside
     *  the first); true if it worked. */
    fun retitleFile(f: File, title: String): Boolean = runCatching {
        if (f.extension.equals("wav", true) && runCatching { WavTags.write(f, mapOf("title" to title)); true }.getOrDefault(false)) return@runCatching true
        if (MoreTags.write(f, mapOf("title" to title))) return@runCatching true
        val af = AudioFileIO.read(f)
        af.tagOrCreateAndSetDefault.setField(FieldKey.TITLE, title)
        af.commit()
        true
    }.getOrDefault(false)

    /** Write changes ("" clears a field); true if it worked. */
    fun write(ctx: Ctx, uri: String, changes: Map<String, String>): Boolean {
        val before = runCatching { read(ctx, uri) }.getOrNull()
        // On a copy, checked, then put over your file (SafeWrite): never half a file, as on the phone
        val real = file(uri)
        val ok = runCatching { SafeWrite.edit(ctx, real.path, real.extension.lowercase()) { f ->
            if (isWav(uri) && runCatching { WavTags.write(f, changes); true }.getOrDefault(false)) return@edit
            if (MoreTags.write(f, changes.filterKeys { it in KEYS })) return@edit   // Opus, AAC: the tag library has no way into them
            val af = AudioFileIO.read(f)
            val tag = af.tagOrCreateAndSetDefault
            for ((k, v) in changes) {
                val key = KEYS[k] ?: continue
                if (v.isEmpty()) tag.deleteField(key) else tag.setField(key, v)
            }
            af.commit()
        }; true }.getOrDefault(false)
        // Noted for your other device (Sync): the song as it was named before
        if (ok && before != null) TagSync.note(before["title"].orEmpty(), before["artist"].orEmpty(), changes)
        return ok
    }

    fun cover(ctx: Ctx, uri: String): ByteArray? = embeddedPicture(ctx, uri)

    fun hasCover(ctx: Ctx, uri: String) = cover(ctx, uri) != null

    fun writeCover(ctx: Ctx, uri: String, jpeg: ByteArray): Boolean = CoverGuard.allowed() &&   // Prevent album cover changes
        runCatching { file(uri).let { real -> SafeWrite.edit(ctx, real.path, real.extension.lowercase()) { f ->
            if (isWav(uri) && runCatching { WavTags.write(f, emptyMap(), jpeg); true }.getOrDefault(false)) return@edit
            if (MoreTags.write(f, emptyMap(), jpeg)) return@edit
            val af = AudioFileIO.read(f)
            val tag = af.tagOrCreateAndSetDefault
            val art = org.jaudiotagger.tag.images.ArtworkFactory.getNew().apply { binaryData = jpeg; mimeType = "image/jpeg"; pictureType = 3 }
            tag.deleteArtworkField(); if (jpeg.isNotEmpty()) tag.setField(art)   // (an empty picture: the cover taken off)
            af.commit()
        } }; true }.getOrDefault(false)

    /** Move a song to dest (its folders made); the new path, or null. A lyrics file beside it goes with it. */
    fun move(ctx: Ctx, src: String, dest: String): String? = runCatching {
        val from = file(src); val to = File(dest)
        to.parentFile?.mkdirs()
        if (to.exists()) error("${to.name} is there already")
        java.nio.file.Files.move(from.toPath(), to.toPath())
        for (ext in listOf("lrc", "txt")) File(from.parentFile, from.nameWithoutExtension + ".$ext").takeIf { it.isFile }
            ?.let { l -> runCatching { java.nio.file.Files.move(l.toPath(), File(to.parentFile, to.nameWithoutExtension + ".$ext").toPath()) } }
        to.path
    }.getOrNull()

    fun exists(path: String) = File(path).exists()
    fun subfolders(folder: String): List<String> = File(folder).listFiles()?.filter { it.isDirectory }?.map { it.name } ?: emptyList()

    /** Every file under the roots with its size, and every folder (for Empty folders). */
    fun listTree(roots: List<String>): Pair<Map<String, Long>, List<String>> {
        val files = LinkedHashMap<String, Long>(); val dirs = ArrayList<String>()
        for (r in roots) File(r).walkTopDown().forEach { f ->
            val p = f.path.replace('\\', '/')
            if (f.isDirectory) dirs += p else files[p] = f.length()
        }
        return files to dirs
    }

    /** A folder and what's left in it, into the Recycle Bin (or deleted where there's none). */
    fun removeFolder(path: String): Boolean = runCatching {
        val f = File(path)
        val d = java.awt.Desktop.getDesktop()
        if (java.awt.Desktop.isDesktopSupported() && d.isSupported(java.awt.Desktop.Action.MOVE_TO_TRASH)) d.moveToTrash(f) else f.deleteRecursively()
    }.getOrDefault(false)

    /** The folder a song's file is in (forward slashes), for tidying after it's gone; null if it has none. */
    fun folderOf(ctx: Ctx, uri: String): String? = runCatching { file(uri).parentFile?.path?.replace('\\', '/') }.getOrNull()

    /** Every file in a folder and below (paths inside it), or null if it isn't there or a part can't be read: then
     *  it's left alone. A link to another folder counts as a file we don't know, which keeps it too. */
    fun filesUnder(folder: String): List<String>? = runCatching {
        val top = File(folder)
        if (!top.isDirectory) return null
        val out = ArrayList<String>()
        fun walk(d: File, rel: String): Boolean {
            val kids = d.listFiles() ?: return false
            for (k in kids) {
                val p = if (rel.isEmpty()) k.name else "$rel/${k.name}"
                if (k.isDirectory && !java.nio.file.Files.isSymbolicLink(k.toPath())) { if (!walk(k, p)) return false } else out += p
            }
            return true
        }
        if (walk(top, "")) out else null
    }.getOrNull()

    /** A folder with no music left, into the Recycle Bin with what's in it. */
    fun cleanFolder(path: String): Boolean = File(path).isDirectory && removeFolder(path)
}
