package org.omarchy.music

import java.io.File

/** Editing songs' tags by hand (Edit tags…), the desktop's TAG_FIELDS. Only the FLACs the app
 *  downloaded can be written here: they're the app's own in Music/. Songs of other apps'
 *  (your own files) would need Android to ask you for each one, so they're left alone. */
object Tags {
    val FIELDS = listOf("title" to "Title", "artist" to "Artist", "album" to "Album", "albumartist" to "Album artist",
        "genre" to "Genre", "date" to "Year", "tracknumber" to "Track")

    /** Whether the app can change the file: on the phone the FLACs it downloaded (content:// addresses it made), on the
     *  PC any file of yours it may write, as the Python app. */
    fun writable(file: String) = FileTags.canWrite(file)   // on the phone: only the FLACs it downloaded (any content:// was let through,
                                                            // and a sync then wrote FLAC tags into MP3s and M4As, ruining them)

    /** The FLAC of the song's that can be edited, or null: a download of the app's, or (on the PC) a FLAC of your own. */
    fun editable(t: Track): String? {
        Music.lib.items[t.id]?.let { e -> return e.file.takeIf { e.format == "flac" && writable(it) } }
        return t.file?.takeIf { t.isFile && it.substringAfterLast('.').equals("flac", true) && FileTags.canWrite(it) }
    }

    /** Edit tags… also takes your own MP3, M4A and Ogg files on the PC (their tags through FileTags), as the Python app. */
    fun editableAny(t: Track): String? = editable(t) ?: t.file?.takeIf {
        t.isFile && !Music.lib.has(t.id) && FileTags.OWN_BY_TAGLIB && FileTags.canWrite(it)   // the phone: your own files, with All files access
    } ?: t.file?.takeIf {
        t.isFile && !Music.lib.has(t.id) && !it.startsWith("content:") &&
            it.substringAfterLast('.').lowercase() in setOf("mp3", "m4a", "mp4", "m4b", "alac", "aac", "ogg", "oga", "opus", "wma", "aiff", "aif", "aifc", "wav", "dsf") &&
            FileTags.canWrite(it)
    } ?: Music.lib.items[t.id]?.let { e -> e.file.takeIf { e.format != "flac" && FileTags.canChange(it) } }
        // (9.0.5: a download that isn't a FLAC, an MP3 or an M4A the app saved, was no file at all here: it couldn't be
        // cut ("this one is streamed") or have its tags edited)

    private fun isFlac(ctx: Ctx, uri: String) = runCatching {
        ctx.openIn(uri)!!.use { val b = ByteArray(4); it.read(b) == 4 && String(b, Charsets.ISO_8859_1) == "fLaC" }
    }.getOrDefault(false)

    /** Another format's tags (FileTags) as FLAC comments: KEY -> values, artists one each. */
    private fun asComments(m: Map<String, String>): Map<String, List<String>> = m.entries.associate { (k, v) ->
        k.uppercase() to if (v.isEmpty()) emptyList() else if (k == "artist") v.split(", ").filter { it.isNotBlank() } else listOf(v)
    }

    /** What each field says in the files' comments: null where they disagree. */
    internal fun common(all: List<Map<String, List<String>>>): Map<String, String?> = FIELDS.associate { (k, _) ->
        val each = all.map { c -> (c[k.uppercase()] ?: emptyList()).let { if (k == "artist") it.joinToString(", ") else it.firstOrNull() ?: "" } }
        k to each.distinct().singleOrNull()
    }

    /** The comments to write for changes {field: value}: "" takes one off, artists are one comment each. */
    internal fun comments(changes: Map<String, String>): Map<String, List<String>> = changes.entries.associate { (k, v) ->
        k.uppercase() to when {
            v.isBlank() -> emptyList()
            k == "artist" -> v.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            else -> listOf(v.trim())
        }
    }

    fun read(ctx: Ctx, uris: List<String>): Map<String, String?> = common(uris.map { u ->
        if (FileTags.OWN_BY_TAGLIB && Music.lib.items.values.none { it.file == u }) asComments(FileTags.read(ctx, u) ?: emptyMap())
        else if (!isFlac(ctx, u)) asComments(FileTags.read(ctx, u) ?: emptyMap())
        else runCatching { ctx.openIn(u)!!.buffered().use { Flac.comments(Flac.readHeader(it)) } }
            .getOrDefault(emptyMap())
    })

    /** Write changes into the FLAC at uri (blocking); returns its comments as they are now. */
    fun write(ctx: Ctx, uri: String, changes: Map<String, String>): Map<String, List<String>> {
        TagMatch.touched(uri)   // read again for Tags & covers match
        // The phone: your own file (not a download), in its own format, with All files access
        if (FileTags.OWN_BY_TAGLIB && Music.lib.items.values.none { it.file == uri }) {
            val before = runCatching { FileTags.read(ctx, uri) }.getOrNull()
            if (!FileTags.writeOwn(uri, changes)) error("couldn't write its tags (Settings › Tagger: allow All files access)")
            // Noted for your other device (Sync): the song as it was named before
            before?.let { b -> TagSync.note(b["title"].orEmpty(), b["artist"].orEmpty(), changes) }
            return asComments(FileTags.read(ctx, uri) ?: emptyMap())
        }
        if (!uri.startsWith("content:") && !isFlac(ctx, uri)) {   // an MP3, M4A… of yours on the PC
            val before = runCatching { FileTags.read(ctx, uri) }.getOrNull()
            if (!FileTags.write(ctx, uri, changes)) error("couldn't write its tags")
            before?.let { b -> TagSync.note(b["title"].orEmpty(), b["artist"].orEmpty(), changes) }   // for your other device (Sync)
            return asComments(FileTags.read(ctx, uri) ?: emptyMap())
        }
        // The phone: a download that isn't a FLAC, through the tag library (it notes the change for Sync itself)
        if (!isFlac(ctx, uri) && Music.lib.items.values.any { it.file == uri && it.format != "flac" }) {
            if (!FileTags.write(ctx, uri, changes)) error("couldn't write its tags" + FileTags.whyNot(uri).let { if (it.isEmpty()) "" else ": $it" })
            return asComments(FileTags.read(ctx, uri) ?: emptyMap())
        }
        val cr = ctx
        // Only ever rewritten as a FLAC when it is one: anything else is left exactly as it is
        if (!isFlac(ctx, uri)) error("only FLAC files can have their tags changed here")
        val before = runCatching { cr.openIn(uri)!!.buffered().use { Flac.comments(Flac.readHeader(it)) } }.getOrNull()
        // Made from a copy, checked, then put over the file (SafeWrite): written straight over it, an interruption left
        // half a file
        SafeWrite.edit(ctx, uri, "flac") { copy ->
            val made = File(copy.path + ".new")
            try {
                made.outputStream().buffered().use { Flac.retag(copy, it, comments(changes), null, keepOther = true) }
                made.copyTo(copy, overwrite = true)
            } finally { made.delete() }
        }
        // Noted for your other device (Sync): the song as it was named before
        before?.let { b -> TagSync.note(b["TITLE"]?.firstOrNull().orEmpty(), b["ARTIST"].orEmpty().joinToString(", "), changes) }
        return cr.openIn(uri)!!.buffered().use { Flac.comments(Flac.readHeader(it)) }
    }
}

/** A new album cover (Cover…): written into the album's downloaded FLACs, and shown for every
 *  song of the album, the phone's own and streamed ones too (those files are other apps', so
 *  their own covers stay as they are). */
object Covers {
    /** Which album a song is from: its lead artist and album, tidied; a song without an album is one of its own. */
    internal fun albumKey(t: Track): Pair<String, String> =
        norm(albumOwner(t)) to albumBase(t.album).ifEmpty { "#" + t.id }

    /** Whose album the song is on: its file's album artist where the read of your music found one (a compilation is
     *  then one album, not one for each of its artists), else its own lead artist. */
    internal fun albumOwner(t: Track): String {
        val aa = albumArtistOf(t)
        if (!aa.isNullOrBlank() || t.album.isBlank()) return SongExtraRules.albumOwner(aa, t.artist)
        return SongExtraRules.albumOwner(aa, t.artist, owners()[albumBase(t.album)].orEmpty())
    }

    internal fun albumArtistOf(t: Track) = t.file?.let { f -> runCatching { Music.local.extras[f]?.albumArtist }.getOrNull() }

    // Who each album of yours is by (album -> owner and songs), worked out once for the music as it is now: so a song
    // with a guest and no album artist in its file stays on its album (SongExtraRules.albumOwner).
    @Volatile private var ownersOf: Pair<Any, Map<String, List<Pair<String, Int>>>>? = null
    private fun owners(): Map<String, List<Pair<String, Int>>> {
        val stamp = runCatching { Triple(Music.songsVersion, Music.lib.items.size, Music.local.files.size) }.getOrNull() ?: return emptyMap()
        ownersOf?.let { if (it.first == stamp) return it.second }
        val m = HashMap<String, HashMap<String, Pair<String, Int>>>()
        for (s in runCatching { Music.mySongs() }.getOrDefault(emptyList())) {
            if (s.album.isBlank()) continue
            val o = SongExtraRules.albumOwner(albumArtistOf(s), s.artist)
            m.getOrPut(albumBase(s.album)) { HashMap() }.merge(norm(o), o to 1) { a, _ -> a.first to a.second + 1 }
        }
        return m.filterValues { it.size > 1 }.mapValues { it.value.values.toList() }.also { ownersOf = stamp to it }
    }

    internal fun isJpeg(b: ByteArray) = b.size > 3 && b[0] == 0xff.toByte() && b[1] == 0xd8.toByte() && b[2] == 0xff.toByte()

    /** Picture bytes as a JPEG (FLAC covers here are JPEGs). */
    fun jpeg(b: ByteArray): ByteArray {
        if (isJpeg(b)) return b
        return toJpeg(b) ?: error("that isn't a picture")
    }

    /** Put jpeg in the FLAC at uri (one the app made) as its cover, keeping its tags. */
    fun write(ctx: Ctx, uri: String, jpeg: ByteArray) {
        if (!CoverGuard.allowed()) error("Prevent album cover changes is on")
        TagMatch.touched(uri)
        val cr = ctx
        // A cover only goes into a FLAC: an MP3 or M4A rewritten as one is ruined
        val flac = runCatching { cr.openIn(uri)!!.use { val b = ByteArray(4); it.read(b) == 4 && String(b, Charsets.ISO_8859_1) == "fLaC" } }.getOrDefault(false)
        if (!flac) error("only FLAC files can take a cover here")
        SafeWrite.edit(ctx, uri, "flac") { copy ->   // on a checked copy, then put over the file: never half a file
            val made = File(copy.path + ".new")
            try {
                made.outputStream().buffered().use { Flac.retag(copy, it, emptyMap(), jpeg, keepOther = true) }
                made.copyTo(copy, overwrite = true)
            } finally { made.delete() }
        }
    }
}
