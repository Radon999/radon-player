package org.omarchy.music

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile

/** The tags of the song files the tag library has no way into, read and written by hand (9.0.5, the owner's: every kind
 *  of file edited): Opus (.opus, and Opus in an .ogg), whose tags are comments in the file's second packet, and AAC on
 *  its own (.aac), whose tags are an ID3 tag in front, as an MP3's. The sound is copied as it is. The names of the tags are
 *  FileTags' ("title", "artist", "albumartist", "album", "tracknumber", "date", "genre", "mood", "lyrics"); any other
 *  name is kept under that name (MOOD_LYRICS). */
object MoreTags {
    private enum class Kind { OPUS, AAC }

    /** Whether f is one of those. */
    fun has(f: File): Boolean = kind(f) != null

    private val EXTS = setOf("opus", "ogg", "oga", "aac")
    private fun kind(f: File): Kind? = if (f.extension.lowercase() !in EXTS) null else runCatching {
        RandomAccessFile(f, "r").use { r ->
            val b = ByteArray(minOf(300L, r.length()).toInt()); r.readFully(b)
            when {
                b.size >= 36 && ascii(b, 0, 4) == "OggS" -> { val at = 27 + (b[26].toInt() and 255); if (at + 8 <= b.size && ascii(b, at, 8) == "OpusHead") Kind.OPUS else null }
                !f.extension.equals("aac", true) -> null
                else -> {
                    val at = if (b.size >= 10 && ascii(b, 0, 3) == "ID3") id3Size(b) else 0
                    if (at + 2 > r.length()) return@use null
                    r.seek(at.toLong()); val a = r.read(); val c = r.read()
                    if (a == 0xff && (c and 0xf6) == 0xf0) Kind.AAC else null
                }
            }
        }
    }.getOrNull()

    /** (blocking) The file's tags, each by its name ("" when it has none); null when it isn't one of those, or can't be read. */
    fun read(f: File): Map<String, String>? = runCatching {
        when (kind(f)) {
            Kind.OPUS -> { val c = comments(f).list.mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it).uppercase() to l.substring(it + 1) } }
                NAMES.associateWith { k -> val all = c.filter { it.first in vorbis(k) }.map { it.second.trim() }.filter { it.isNotEmpty() }
                    if (k == "artist") all.distinct().joinToString(", ") else all.firstOrNull().orEmpty() } + ("disc" to c.firstOrNull { it.first == "DISCNUMBER" }?.second.orEmpty()) }
            Kind.AAC -> { val t = id3(f)?.first
                NAMES.associateWith { k -> t?.let { get(it, k) }.orEmpty() } + ("disc" to t?.let { x -> x.frames.firstOrNull { it.first == "TPOS" }?.let { text(it.third) } }.orEmpty()) }
            null -> null
        }
    }.getOrNull()

    /** (blocking) The cover inside it; null: none. */
    fun picture(f: File): ByteArray? = runCatching {
        when (kind(f)) {
            Kind.OPUS -> comments(f).list.firstOrNull { it.startsWith("METADATA_BLOCK_PICTURE=", true) }?.substringAfter('=')?.let { p ->
                val b = java.util.Base64.getDecoder().decode(p.trim())
                var i = 4; i += 4 + be(b, i); i += 4 + be(b, i); i += 16
                b.copyOfRange(i + 4, i + 4 + be(b, i)).takeIf { it.isNotEmpty() } }
            Kind.AAC -> id3(f)?.first?.frames?.firstOrNull { it.first == "APIC" }?.let { apic(it.third) }
            null -> null
        }
    }.getOrNull()

    /** (blocking) Changes ("" takes a tag off) and a cover (null: left as it is; empty: taken off) written into f, a copy
     *  of yours. False when it isn't one of those kinds; throws when it couldn't be done (f is then as it was). */
    fun write(f: File, changes: Map<String, String>, jpeg: ByteArray? = null): Boolean {
        val k = kind(f) ?: return false
        val made = File(f.parentFile, "tags-" + f.name)
        try {
            when (k) { Kind.OPUS -> opus(f, made, changes, jpeg); Kind.AAC -> aac(f, made, changes, jpeg) }
            made.copyTo(f, overwrite = true)
        } finally { made.delete() }
        return true
    }

    private val NAMES = listOf("title", "artist", "albumartist", "album", "tracknumber", "date", "genre", "mood", "lyrics")
    private fun ascii(b: ByteArray, at: Int, n: Int) = String(b, at, n, Charsets.ISO_8859_1)
    private fun be(b: ByteArray, i: Int) = ((b[i].toInt() and 255) shl 24) or ((b[i + 1].toInt() and 255) shl 16) or ((b[i + 2].toInt() and 255) shl 8) or (b[i + 3].toInt() and 255)
    private fun le(b: ByteArray, i: Int) = (b[i].toInt() and 255) or ((b[i + 1].toInt() and 255) shl 8) or ((b[i + 2].toInt() and 255) shl 16) or ((b[i + 3].toInt() and 255) shl 24)
    private fun le4(v: Int) = ByteArray(4) { (v shr (8 * it)).toByte() }

    // ---- Opus: its comments, over as many pages as they need, then the sound's pages numbered on from there ----
    /** The comments (each "NAME=value"), who wrote them, what follows them in their packet; and where the sound's pages begin. */
    private class Comments(val vendor: ByteArray, val list: List<String>, val rest: ByteArray, val firstEnd: Long, val soundAt: Long, val serial: Int)

    private fun vorbis(k: String): List<String> = when (k) {
        "albumartist" -> listOf("ALBUMARTIST", "ALBUM ARTIST"); "date" -> listOf("DATE", "YEAR"); "tracknumber" -> listOf("TRACKNUMBER", "TRACK")
        "lyrics" -> listOf("LYRICS", "UNSYNCEDLYRICS"); else -> listOf(k.uppercase())
    }

    private fun comments(f: File): Comments = RandomAccessFile(f, "r").use { r ->
        /** The page at p: its header with its table of pieces, and its body. */
        fun page(p: Long): Pair<ByteArray, ByteArray> {
            val h = ByteArray(27); r.seek(p); r.readFully(h)
            require(ascii(h, 0, 4) == "OggS") { "the file isn't whole" }
            val segs = ByteArray(h[26].toInt() and 255); r.readFully(segs)
            val body = ByteArray(segs.sumOf { it.toInt() and 255 }); r.readFully(body)
            return (h + segs) to body
        }
        val (h0, b0) = page(0)
        val firstEnd = (h0.size + b0.size).toLong(); val serial = le(h0, 14)
        var p = firstEnd; val packet = ByteArrayOutputStream()
        while (true) {
            val (h, b) = page(p)
            require(le(h, 14) == serial) { "it holds more than one stream" }
            p += h.size + b.size
            var at = 0; var done = false
            for (i in 27 until h.size) { val n = h[i].toInt() and 255; if (done) error("its sound doesn't begin where it should"); packet.write(b, at, n); at += n; if (n < 255) done = true }
            if (done) break
        }
        val c = packet.toByteArray()
        require(c.size >= 16 && ascii(c, 0, 8) == "OpusTags") { "its tags aren't where they should be" }
        var i = 8; val vn = le(c, i); val vendor = c.copyOfRange(i + 4, i + 4 + vn); i += 4 + vn
        val n = le(c, i); i += 4
        val list = ArrayList<String>()
        repeat(n) { val s = le(c, i); list += String(c, i + 4, s, Charsets.UTF_8); i += 4 + s }
        Comments(vendor, list, c.copyOfRange(i, c.size), firstEnd, p, serial)
    }

    private fun opus(src: File, out: File, changes: Map<String, String>, jpeg: ByteArray?) {
        val c = comments(src)
        val list = c.list.toMutableList()
        fun name(l: String) = l.substringBefore('=').uppercase()
        for ((k, v) in changes) {
            val names = vorbis(k)
            val at = list.indexOfFirst { name(it) in names }.takeIf { it >= 0 } ?: list.size
            list.removeAll { name(it) in names }
            val values = if (v.isBlank()) emptyList() else if (k == "artist") v.split(",").map { it.trim() }.filter { it.isNotEmpty() } else listOf(v.trim())
            list.addAll(minOf(at, list.size), values.map { names[0] + "=" + it })
        }
        if (jpeg != null) {
            list.removeAll { name(it) in setOf("METADATA_BLOCK_PICTURE", "COVERART", "COVERARTMIME") }
            if (jpeg.isNotEmpty()) list += "METADATA_BLOCK_PICTURE=" + java.util.Base64.getEncoder().encodeToString(OggOpus.pictureBlock(jpeg))
        }
        val packet = ByteArrayOutputStream().apply {
            write("OpusTags".toByteArray()); write(le4(c.vendor.size)); write(c.vendor); write(le4(list.size))
            for (l in list) { val x = l.toByteArray(Charsets.UTF_8); write(le4(x.size)); write(x) }
            // (what follows the comments is kept when it is marked as to be kept; else it is only padding)
            if (c.rest.isNotEmpty() && c.rest[0].toInt() and 1 == 1) write(c.rest)
        }.toByteArray()
        RandomAccessFile(src, "r").use { r ->
            out.outputStream().buffered(1 shl 16).use { o ->
                val head = ByteArray(c.firstEnd.toInt()); r.readFully(head); o.write(head)
                var seq = le(head, 18)
                fun put(page: ByteArray) {
                    seq++
                    le4(seq).copyInto(page, 18); for (k in 22 until 26) page[k] = 0
                    le4(OggOpus.crc(page)).copyInto(page, 22); o.write(page)
                }
                var at = 0; var more = true; var first = true
                while (more) {
                    val segs = ByteArrayOutputStream(); val from = at
                    while (segs.size() < 255) { val n = minOf(255, packet.size - at); segs.write(n); at += n; if (n < 255) { more = false; break } }
                    val h = ByteArray(27); "OggS".toByteArray().copyInto(h); h[5] = if (first) 0 else 1; first = false
                    // (where in the song the last packet ending on the page is: the start; none ends on it: -1)
                    if (more) for (k in 6 until 14) h[k] = -1
                    le4(c.serial).copyInto(h, 14); h[26] = segs.size().toByte()
                    put(h + segs.toByteArray() + packet.copyOfRange(from, at))
                }
                var p = c.soundAt; val len = r.length()
                val h = ByteArray(27)
                while (p + 27 <= len) {
                    r.seek(p); r.readFully(h)
                    require(ascii(h, 0, 4) == "OggS") { "the file isn't whole" }
                    val segs = ByteArray(h[26].toInt() and 255); r.readFully(segs)
                    val n = segs.sumOf { it.toInt() and 255 }
                    require(p + 27 + segs.size + n <= len) { "the file isn't whole" }
                    val page = ByteArray(27 + segs.size + n); h.copyInto(page); segs.copyInto(page, 27); r.readFully(page, 27 + segs.size, n)
                    if (le(page, 14) == c.serial) put(page) else o.write(page)
                    p += page.size
                }
            }
        }
    }

    // ---- AAC on its own: an ID3 tag in front of its frames ----
    private val FRAMES = mapOf("title" to "TIT2", "artist" to "TPE1", "albumartist" to "TPE2", "album" to "TALB", "tracknumber" to "TRCK", "genre" to "TCON")

    private fun id3Size(b: ByteArray): Int = 10 + ((b[6].toInt() and 127) shl 21) + ((b[7].toInt() and 127) shl 14) + ((b[8].toInt() and 127) shl 7) + (b[9].toInt() and 127) +
        (if (b[5].toInt() and 0x10 != 0) 10 else 0)

    /** The tag in front and how many bytes it takes; null: none there. Throws for one the app can't read whole. */
    private fun id3(f: File): Pair<TagWrite.Id3, Int>? = RandomAccessFile(f, "r").use { r ->
        val h = ByteArray(10); if (r.length() < 10) return null; r.readFully(h)
        if (ascii(h, 0, 3) != "ID3") return null
        val n = id3Size(h).toLong().coerceAtMost(r.length()).toInt()
        val b = ByteArray(n); r.seek(0); r.readFully(b)
        TagWrite.parseId3(b) ?: error("its tag is of a kind the app leaves alone")
    }

    private fun text(d: ByteArray): String {
        if (d.isEmpty()) return ""
        val cs = when (d[0].toInt()) { 1 -> Charsets.UTF_16; 2 -> Charsets.UTF_16BE; 3 -> Charsets.UTF_8; else -> Charsets.ISO_8859_1 }
        return String(d, 1, d.size - 1, cs).split('\u0000').map { it.removePrefix("\uFEFF").trim() }.filter { it.isNotEmpty() }.joinToString(", ")
    }

    private fun get(t: TagWrite.Id3, k: String): String = when (k) {
        "date" -> t.frames.firstOrNull { it.first == "TDRC" || it.first == "TYER" }?.let { text(it.third) }
        "mood" -> t.frames.firstOrNull { it.first == "TMOO" }?.let { text(it.third) } ?: TagWrite.named(t, "MOOD")
        "lyrics" -> TagWrite.lyrics(t)
        else -> t.frames.firstOrNull { it.first == FRAMES[k] }?.let { text(it.third) }
    }.orEmpty()

    /** The picture in an APIC frame: past its text's kind, its type, what it is of and what it is called. */
    private fun apic(d: ByteArray): ByteArray? {
        var i = 1; while (i < d.size && d[i].toInt() != 0) i++
        i += 2
        if (d[0].toInt() == 1 || d[0].toInt() == 2) { while (i + 1 < d.size && (d[i].toInt() != 0 || d[i + 1].toInt() != 0)) i += 2; i += 2 }
        else { while (i < d.size && d[i].toInt() != 0) i++; i++ }
        return if (i < d.size) d.copyOfRange(i, d.size) else null
    }

    private fun aac(src: File, out: File, changes: Map<String, String>, jpeg: ByteArray?) {
        val was = id3(src)
        val t = was?.first ?: TagWrite.Id3(4, ArrayList())
        fun put(ids: Set<String>, id: String, data: ByteArray?) {
            val at = t.frames.indexOfFirst { it.first in ids }.takeIf { it >= 0 } ?: t.frames.size
            t.frames.removeAll { it.first in ids }
            if (data != null) t.frames.add(minOf(at, t.frames.size), Triple(id, byteArrayOf(0, 0), data))
        }
        for ((k, v) in changes) when (k) {
            "mood" -> TagWrite.set(t, null, emptyMap(), v)
            "lyrics" -> TagWrite.set(t, v, emptyMap())
            "date" -> put(setOf("TDRC", "TYER"), if (t.major == 4) "TDRC" else "TYER", v.takeIf { it.isNotBlank() }?.let { TagWrite.text(t.major, it.trim()) })
            in FRAMES -> put(setOf(FRAMES.getValue(k)), FRAMES.getValue(k), v.takeIf { it.isNotBlank() }?.let { TagWrite.text(t.major, it.trim()) })
            else -> TagWrite.set(t, null, mapOf(k to v))
        }
        if (jpeg != null) put(setOf("APIC"), "APIC", jpeg.takeIf { it.isNotEmpty() }?.let {
            val png = it.size > 4 && it[0] == 0x89.toByte() && it[1] == 'P'.code.toByte()
            byteArrayOf(0) + (if (png) "image/png" else "image/jpeg").toByteArray() + byteArrayOf(0, 3, 0) + it })
        out.outputStream().buffered(1 shl 16).use { o ->
            if (t.frames.isNotEmpty()) o.write(TagWrite.buildId3(t))
            src.inputStream().use { i -> var skip = (was?.second ?: 0).toLong(); while (skip > 0) { val n = i.skip(skip); if (n <= 0) break; skip -= n }; i.copyTo(o) }
        }
    }
}
