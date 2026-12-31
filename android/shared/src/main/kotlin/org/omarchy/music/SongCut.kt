package org.omarchy.music

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile

/** Cut (a song's options): the start or the end of a song's file taken off for good, the sound that stays not touched
 *  at all. Nothing is decoded or encoded again: a file's sound is a row of small frames, each a fraction of a second,
 *  and the ones outside the part kept are left out of the new file. So a FLAC stays bit for bit what it was, an MP3
 *  loses no quality, and the cut falls on a frame's edge (within a few hundredths of a second of the place asked for).
 *  The tags and the cover in the file stay as they are; what the file says about its own length is put right.
 *
 *  FLAC, MP3, WAV, M4A (AAC and ALAC), AAC, Ogg Vorbis, Opus, AIFF and DSF, the same on the phone and the PC. (The PC
 *  cuts what is left, WMA and files built in a way this doesn't know, with ffmpeg; the phone has no ffmpeg.) */
object SongCut {
    /** The kinds cut here, by a file's ending. */
    val KINDS = setOf("flac", "mp3", "wav", "m4a", "mp4", "m4b", "alac", "aac", "ogg", "opus", "oga", "aiff", "aif", "aifc", "dsf")
    fun can(ext: String): Boolean = ext.lowercase() in KINDS

    class CantCut(what: String) : RuntimeException(what)

    /** (blocking) The part of src from [from] to [to] seconds written to out as a file of the same kind. Returns how
     *  long the new file is, in seconds. Throws [CantCut] when the file can't be read as its kind (nothing is then
     *  worth keeping of out). */
    fun cut(src: File, out: File, ext: String, from: Double, to: Double): Double {
        if (!(to > from) || from < 0) throw CantCut("there is nothing between those two places")
        return RandomAccessFile(src, "r").use { r ->
            val w = Win(r)
            out.outputStream().buffered(1 shl 16).use { o ->
                when (kindOf(w, ext)) {
                    "flac" -> flac(w, o, from, to)
                    "mp3" -> mp3(w, o, from, to)
                    "wav" -> wav(w, o, from, to)
                    "mp4" -> mp4(w, o, from, to)
                    "aac" -> adts(w, o, from, to)
                    "ogg" -> ogg(w, o, from, to)
                    "aiff" -> aiff(w, o, from, to)
                    "dsf" -> dsf(w, o, from, to)
                    else -> throw CantCut("a .$ext file can't be cut here")
                }
            }
        }
    }

    /** (blocking) How long the file's sound is as its frames say, in seconds; null when it can't be read as its kind. */
    fun length(src: File, ext: String): Double? = runCatching {
        RandomAccessFile(src, "r").use { r ->
            val w = Win(r)
            when (kindOf(w, ext)) {
                "flac" -> flacRead(w).let { f -> f.frames.sumOf { it.block.toLong() }.toDouble() / f.rate }
                "mp3" -> mp3Read(w).let { m -> m.frames.size.toDouble() * m.spf / m.rate }
                "wav" -> wavRead(w).let { v -> (v.dataLen / v.align).toDouble() / v.rate }
                "mp4" -> mp4Read(w).let { m -> (m.deltas.sumOf { it.toLong() } - m.priming).toDouble() / m.scale }
                "aac" -> adtsRead(w).let { a -> a.frames.size.toDouble() * a.spf / a.rate }
                "ogg" -> oggRead(w).let { g -> (g.ends.last() - g.pre).toDouble() / g.rate }
                "aiff" -> aiffRead(w).let { a -> a.frames / a.rate }
                "dsf" -> dsfRead(w).let { d -> d.samples.toDouble() / d.rate }
                else -> null
            }
        }
    }.getOrNull()

    // ---- reading a file a piece at a time (a song can be a hundred megabytes: never all in memory) ----
    private class Win(val r: RandomAccessFile) {
        val len: Long = r.length()
        private val buf = ByteArray(1 shl 18)
        private var at = 0L
        private var n = 0
        fun u(p: Long): Int {
            if (p < at || p >= at + n) fill(p)
            return buf[(p - at).toInt()].toInt() and 255
        }
        private fun fill(p: Long) {
            if (p < 0 || p >= len) throw CantCut("the file ends before it should")
            at = p; n = 0
            r.seek(p)
            val want = minOf(buf.size.toLong(), len - p).toInt()
            while (n < want) { val got = r.read(buf, n, want - n); if (got <= 0) break; n += got }
            if (n <= 0) throw CantCut("the file couldn't be read")
        }
        fun bytes(p: Long, count: Int): ByteArray {
            if (p < 0 || count < 0 || p + count > len) throw CantCut("the file ends before it should")
            val b = ByteArray(count); r.seek(p); r.readFully(b); at = 0; n = 0; return b
        }
        fun copy(from: Long, to: Long, o: OutputStream) {
            if (to <= from) return
            if (from < 0 || to > len) throw CantCut("the file ends before it should")
            val b = ByteArray(1 shl 16); r.seek(from); var left = to - from
            while (left > 0) { val got = r.read(b, 0, minOf(b.size.toLong(), left).toInt()); if (got <= 0) throw CantCut("the file couldn't be read"); o.write(b, 0, got); left -= got }
            at = 0; n = 0
        }
        fun text(p: Long, count: Int): String = if (p < 0 || p + count > len) "" else String(ByteArray(count) { u(p + it).toByte() }, Charsets.ISO_8859_1)
        fun be(p: Long, count: Int): Long { var v = 0L; for (i in 0 until count) v = (v shl 8) or u(p + i).toLong(); return v }
        fun le(p: Long, count: Int): Long { var v = 0L; for (i in 0 until count) v = v or (u(p + i).toLong() shl (8 * i)); return v }
    }

    /** The kind of file it is, by how it begins (a song is now and then named as another kind than it is), else by its ending. */
    private fun kindOf(w: Win, ext: String): String = when {
        w.len < 12 -> ""
        w.text(4, 4) == "ftyp" -> "mp4"
        w.text(0, 4) == "OggS" -> "ogg"
        w.text(0, 4) == "fLaC" -> "flac"
        w.text(0, 4) == "RIFF" -> "wav"
        w.text(0, 4) == "FORM" -> "aiff"
        w.text(0, 4) == "DSD " -> "dsf"
        else -> when (ext.lowercase()) {
            "flac" -> "flac"; "mp3" -> "mp3"; "wav" -> "wav"; "aac" -> "aac"; "m4a", "mp4", "m4b", "alac" -> "mp4"
            "ogg", "opus", "oga" -> "ogg"; "aiff", "aif", "aifc" -> "aiff"; "dsf" -> "dsf"; else -> ""
        }
    }

    /** The size of an ID3v2 tag at p (0: none there). */
    private fun id3Size(w: Win, p: Long): Long {
        if (p + 10 > w.len || w.text(p, 3) != "ID3") return 0
        val s = (w.u(p + 6) and 127 shl 21) or (w.u(p + 7) and 127 shl 14) or (w.u(p + 8) and 127 shl 7) or (w.u(p + 9) and 127)
        return 10L + s + if (w.u(p + 5) and 0x10 != 0) 10 else 0
    }

    /** The first and last of the frames to keep: the ones whose middle lies in the part asked for. starts: where each
     *  frame begins in the song, in samples; sizes: how many samples each holds. */
    private fun keep(starts: LongArray, sizes: IntArray, from: Double, to: Double, rate: Int): IntRange {
        val a = (from * rate).toLong(); val b = (to * rate).toLong()
        var first = -1; var last = -1
        for (i in starts.indices) {
            val mid = starts[i] + sizes[i] / 2
            if (mid >= a && mid < b) { if (first < 0) first = i; last = i }
        }
        if (first < 0) throw CantCut("nothing of the song would be left")
        return first..last
    }

    // ---- FLAC ----
    private class FFrame(val start: Long, var end: Long, val headLen: Int, val block: Int, val number: Long, val numLen: Int, val at: Long)
    private class FlacFile(val blocksAt: Long, val blocks: List<Triple<Int, Long, Int>>, val audioAt: Long, val audioEnd: Long,
                           val rate: Int, val variable: Boolean, val frames: List<FFrame>)

    private val CRC8 = IntArray(256) { i -> var c = i; repeat(8) { c = if (c and 0x80 != 0) (c shl 1) xor 0x07 else c shl 1 }; c and 0xff }
    private val CRC16 = IntArray(256) { i -> var c = i shl 8; repeat(8) { c = if (c and 0x8000 != 0) (c shl 1) xor 0x8005 else c shl 1 }; c and 0xffff }
    private fun crc16(c: Int, b: Int) = ((c shl 8) xor CRC16[((c shr 8) xor b) and 0xff]) and 0xffff

    private class FHead(val len: Int, val block: Int, val variable: Boolean, val number: Long, val numLen: Int)

    /** A frame's header at p, or null when what is there isn't one (its own check, CRC-8, has to agree). */
    private fun flacHead(w: Win, p: Long): FHead? {
        if (p + 6 > w.len) return null
        if (w.u(p) != 0xff || (w.u(p + 1) and 0xfe) != 0xf8) return null
        val b2 = w.u(p + 2); val b3 = w.u(p + 3)
        val bs = b2 shr 4; val sr = b2 and 15
        if (bs == 0 || sr == 15 || (b3 shr 4) >= 11 || ((b3 shr 1) and 7) == 3 || (b3 and 1) != 0) return null
        val x = w.u(p + 4)
        val numLen = when { x < 0x80 -> 1; x < 0xc0 -> return null; x < 0xe0 -> 2; x < 0xf0 -> 3; x < 0xf8 -> 4; x < 0xfc -> 5; x < 0xfe -> 6; x == 0xfe -> 7; else -> return null }
        if (p + 4 + numLen > w.len) return null
        var number = if (numLen == 1) x.toLong() else (x and (0x7f shr numLen)).toLong()
        for (i in 1 until numLen) { val c = w.u(p + 4 + i); if ((c and 0xc0) != 0x80) return null; number = (number shl 6) or (c and 0x3f).toLong() }
        var q = p + 4 + numLen
        if (q + 3 > w.len) return null
        val block = when (bs) {
            1 -> 192
            in 2..5 -> 576 shl (bs - 2)
            6 -> { val v = w.u(q) + 1; q += 1; v }
            7 -> { val v = (w.be(q, 2).toInt()) + 1; q += 2; v }
            else -> 256 shl (bs - 8)
        }
        if (sr == 12) q += 1 else if (sr == 13 || sr == 14) q += 2
        if (q >= w.len) return null
        var c = 0
        var i = p
        while (i < q) { c = CRC8[c xor w.u(i)]; i++ }
        if (c != w.u(q)) return null
        return FHead((q - p).toInt() + 1, block, (w.u(p + 1) and 1) != 0, number, numLen)
    }

    private fun flacRead(w: Win): FlacFile {
        var p = id3Size(w, 0)
        if (w.text(p, 4) != "fLaC") throw CantCut("it isn't a FLAC file inside")
        val blocksAt = p + 4
        p = blocksAt
        val blocks = ArrayList<Triple<Int, Long, Int>>()   // its kind, where its content begins, how long that is
        var rate = 0
        while (true) {
            if (p + 4 > w.len) throw CantCut("the file ends in the middle of its tags")
            val h = w.u(p); val size = w.be(p + 1, 3).toInt()
            if (p + 4 + size > w.len) throw CantCut("the file ends in the middle of its tags")
            blocks += Triple(h and 0x7f, p + 4, size)
            if ((h and 0x7f) == 0) { if (size != 34) throw CantCut("the file's own description isn't as it should be"); rate = (w.be(p + 4 + 10, 3) shr 4).toInt() }
            p += 4 + size
            if (h and 0x80 != 0) break
            if (blocks.size > 4096) throw CantCut("the file's tags can't be read")
        }
        if (rate <= 0 || blocks.firstOrNull()?.first != 0) throw CantCut("the file's own description isn't as it should be")
        val audioAt = p
        // (an ID3v1 tag some taggers put after a FLAC's sound)
        val audioEnd = if (w.len - 128 > audioAt && w.text(w.len - 128, 3) == "TAG") w.len - 128 else w.len
        val first = flacHead(w, audioAt) ?: throw CantCut("its sound doesn't begin where it should")
        val frames = ArrayList<FFrame>()
        var s = audioAt; var h: FHead = first
        var at = if (first.variable) first.number else first.number * first.block
        while (true) {
            // Where this frame ends: at the next frame's header (one that follows on from this one, and before which this
            // frame's own check, CRC-16, comes out right), or at the end of the sound
            val expect = if (h.variable) h.number + h.block else h.number + 1
            var c0 = 0; var c1 = 0; var c2 = 0   // the check over the frame up to here, up to one byte back, up to two back
            var i = s
            var end = -1L; var next: FHead? = null
            while (i < audioEnd) {
                if (i >= s + h.len + 2 && w.u(i) == 0xff && i + 1 < audioEnd && (w.u(i + 1) and 0xfe) == 0xf8 && c2 == w.be(i - 2, 2).toInt()) {
                    val nh = flacHead(w, i)
                    if (nh != null && nh.variable == h.variable && nh.number == expect) { end = i; next = nh; break }
                }
                c2 = c1; c1 = c0; c0 = crc16(c0, w.u(i)); i++
            }
            if (end < 0) {
                if (i - s < h.len + 2 || c2 != w.be(audioEnd - 2, 2).toInt()) throw CantCut("its sound can't be followed to the end (the file may be damaged)")
                end = audioEnd
            }
            frames += FFrame(s, end, h.len, h.block, h.number, h.numLen, at)
            at += h.block
            if (next == null) break
            s = end; h = next
        }
        return FlacFile(blocksAt, blocks, audioAt, audioEnd, rate, first.variable, frames)
    }

    /** A frame's number as FLAC writes it (the way UTF-8 writes a letter, carried on to 36 bits). */
    private fun flacNumber(v: Long): ByteArray {
        if (v < 0x80) return byteArrayOf(v.toByte())
        val n = when { v < 0x800 -> 2; v < 0x10000 -> 3; v < 0x200000 -> 4; v < 0x4000000 -> 5; v < 0x80000000L -> 6; else -> 7 }
        val b = ByteArray(n)
        var x = v
        for (i in n - 1 downTo 1) { b[i] = (0x80 or (x and 0x3f).toInt()).toByte(); x = x shr 6 }
        b[0] = (((0xff00 shr n) and 0xff) or x.toInt()).toByte()
        return b
    }

    private fun flac(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val f = flacRead(w)
        val range = keep(LongArray(f.frames.size) { f.frames[it].at - f.frames[0].at }, IntArray(f.frames.size) { f.frames[it].block }, from, to, f.rate)
        val kept = f.frames.subList(range.first, range.last + 1)
        val total = kept.sumOf { it.block.toLong() }
        w.copy(0, f.blocksAt, o)
        // Its blocks: the description with the new length (and no fingerprint of the sound: that was of the whole
        // song's), no seek table (it pointed into the old file; players do without), the rest as they are
        val out = f.blocks.filter { it.first != 3 }
        for ((n, b) in out.withIndex()) {
            val (kind, at, size) = b
            o.write(kind or (if (n == out.size - 1) 0x80 else 0))
            o.write(size shr 16); o.write(size shr 8); o.write(size)
            if (kind == 0) {
                val d = w.bytes(at, 34)
                d[13] = ((d[13].toInt() and 0xf0) or ((total shr 32).toInt() and 0x0f)).toByte()
                d[14] = (total shr 24).toByte(); d[15] = (total shr 16).toByte(); d[16] = (total shr 8).toByte(); d[17] = total.toByte()
                for (i in 18 until 34) d[i] = 0
                o.write(d)
            } else w.copy(at, at + size, o)
        }
        // Its frames. Each says which one it is, counted from the start: with the start cut off they are counted again
        // from nought (and each one's two checks worked out again), or a player would take the song for damaged.
        val base = kept[0].number   // (the first frame's number, or with frames of any size the first sample's)
        if (base == 0L) w.copy(kept.first().start, kept.last().end, o)
        else for (fr in kept) {
            val all = w.bytes(fr.start, (fr.end - fr.start).toInt())
            val num = flacNumber(fr.number - base)
            val head = ByteArray(4 + num.size + (fr.headLen - 4 - fr.numLen))
            System.arraycopy(all, 0, head, 0, 4)
            System.arraycopy(num, 0, head, 4, num.size)
            System.arraycopy(all, 4 + fr.numLen, head, 4 + num.size, fr.headLen - 4 - fr.numLen - 1)
            var c = 0
            for (i in 0 until head.size - 1) c = CRC8[c xor (head[i].toInt() and 255)]
            head[head.size - 1] = c.toByte()
            var k = 0
            for (x in head) k = crc16(k, x.toInt() and 255)
            for (i in fr.headLen until all.size - 2) k = crc16(k, all[i].toInt() and 255)
            o.write(head); o.write(all, fr.headLen, all.size - 2 - fr.headLen); o.write(k shr 8); o.write(k)
        }
        w.copy(f.audioEnd, w.len, o)
        return total.toDouble() / f.rate
    }

    // ---- MP3 ----
    private class MHead(val size: Int, val ver: Int, val layer: Int, val rate: Int, val spf: Int, val mono: Boolean)
    private class Mp3File(val firstAt: Long, val info: LongRange?, val infoKind: String, val infoOff: Int, val frames: List<LongRange>,
                          val audioEnd: Long, val rate: Int, val spf: Int)

    private val BR_V1 = arrayOf(intArrayOf(0, 32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448),
        intArrayOf(0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384), intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320))
    private val BR_V2 = arrayOf(intArrayOf(0, 32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256),
        intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160), intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160))
    private val RATES = intArrayOf(44100, 48000, 32000)

    private fun mp3Head(w: Win, p: Long): MHead? {
        if (p + 4 > w.len) return null
        if (w.u(p) != 0xff) return null
        val b1 = w.u(p + 1); val b2 = w.u(p + 2)
        if ((b1 and 0xe0) != 0xe0) return null
        val ver = (b1 shr 3) and 3; val lay = (b1 shr 1) and 3
        if (ver == 1 || lay == 0) return null
        val bri = b2 shr 4; val sri = (b2 shr 2) and 3; val pad = (b2 shr 1) and 1
        if (bri == 0 || bri == 15 || sri == 3) return null
        val layer = 4 - lay   // 1, 2 or 3
        val br = (if (ver == 3) BR_V1 else BR_V2)[layer - 1][bri] * 1000
        val rate = RATES[sri] / (if (ver == 3) 1 else if (ver == 2) 2 else 4)
        val size = when (layer) { 1 -> (12 * br / rate + pad) * 4; 2 -> 144 * br / rate + pad; else -> (if (ver == 3) 144 else 72) * br / rate + pad }
        val spf = when (layer) { 1 -> 384; 2 -> 1152; else -> if (ver == 3) 1152 else 576 }
        if (size < 24) return null
        return MHead(size, ver, layer, rate, spf, (w.u(p + 3) shr 6) == 3)
    }
    private fun same(a: MHead, b: MHead) = a.ver == b.ver && a.layer == b.layer && a.rate == b.rate

    /** Whether what follows the sound from p is a tag (ID3v1, APE, Lyrics3, or an ID3v2 put at the end). */
    private fun trailer(w: Win, p: Long) = w.text(p, 3) == "TAG" || w.text(p, 8) == "APETAGEX" || w.text(p, 11) == "LYRICSBEGIN" || w.text(p, 3) == "ID3" || w.text(p, 3) == "3DI"

    private fun mp3Read(w: Win): Mp3File {
        var p = 0L
        while (true) { val s = id3Size(w, p); if (s <= 0) break; p += s }
        if (p >= w.len) throw CantCut("there is no sound in the file")
        // The first frame: a header that the next frame follows on from (a stray 0xFF in padding isn't one)
        fun real(q: Long): MHead? { val h = mp3Head(w, q) ?: return null; val n = mp3Head(w, q + h.size); return if (n != null && same(h, n)) h else null }
        var q = p; var first: MHead? = null
        val lookTo = minOf(w.len - 4, p + (1 shl 20))
        while (q < lookTo) { if (w.u(q) == 0xff) { first = real(q); if (first != null) break }; q++ }
        val h0 = first ?: throw CantCut("it isn't an MP3 file inside")
        val firstAt = q
        // Its first frame may be a note about the song and not sound (Xing/Info, VBRI): how many frames and bytes follow
        var info: LongRange? = null; var kind = ""; var off = 0
        val xo = if (h0.ver == 3) (if (h0.mono) 21 else 36) else (if (h0.mono) 13 else 21)
        if (h0.size >= xo + 16 && (w.text(q + xo, 4) == "Xing" || w.text(q + xo, 4) == "Info")) { kind = "xing"; off = xo }
        else if (h0.size >= 36 + 26 && w.text(q + 36, 4) == "VBRI") { kind = "vbri"; off = 36 }
        if (kind.isNotEmpty()) { info = q until q + h0.size; q += h0.size }
        val frames = ArrayList<LongRange>()
        while (q + 4 <= w.len) {
            val h = mp3Head(w, q)?.takeIf { same(it, h0) }
            if (h != null && q + h.size <= w.len) { frames += q until q + h.size; q += h.size; continue }
            if (trailer(w, q)) break
            // Not a frame and not a tag: something stray between frames. It stays with the frame before it, and the frames
            // go on from the next real one (if there is one near)
            var r = q + 1; var found = -1L
            val to = minOf(w.len - 4, q + (1 shl 16))
            while (r < to) { if (w.u(r) == 0xff && real(r)?.let { same(it, h0) } == true) { found = r; break }; if (trailer(w, r)) break; r++ }
            if (found < 0 || frames.isEmpty()) break
            frames[frames.size - 1] = frames.last().first until found
            q = found
        }
        if (frames.isEmpty()) throw CantCut("there is no sound in the file")
        // What follows the sound and is kept: a tag (where the frames stopped, or an ID3v1 in the file's last 128 bytes)
        val soundEnd = frames.last().last + 1
        val tail = if (q < w.len && q >= soundEnd && trailer(w, q)) q else if (w.len - 128 >= soundEnd && w.text(w.len - 128, 3) == "TAG") w.len - 128 else w.len
        return Mp3File(firstAt, info, kind, off, frames, tail, h0.rate, h0.spf)
    }

    private fun mp3(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val m = mp3Read(w)
        val range = keep(LongArray(m.frames.size) { it.toLong() * m.spf }, IntArray(m.frames.size) { m.spf }, from, to, m.rate)
        val kept = m.frames.subList(range.first, range.last + 1)
        val start = kept.first().first; val end = kept.last().last + 1
        w.copy(0, m.firstAt, o)   // the tags and cover in front
        m.info?.let { r ->
            // The note about the song, with what is true of it now: how many frames, how many bytes, and where each
            // hundredth of the song lies (what a player goes by to show its length and to jump about in it)
            val b = w.bytes(r.first, (r.last - r.first + 1).toInt())
            fun put(at: Int, v: Long) { if (at + 4 <= b.size) { b[at] = (v shr 24).toByte(); b[at + 1] = (v shr 16).toByte(); b[at + 2] = (v shr 8).toByte(); b[at + 3] = v.toByte() } }
            val bytes = b.size + (end - start)
            if (m.infoKind == "xing") {
                val flags = (b[m.infoOff + 7].toInt() and 255)
                var at = m.infoOff + 8
                if (flags and 1 != 0) { put(at, kept.size.toLong()); at += 4 }
                if (flags and 2 != 0) { put(at, bytes); at += 4 }
                if (flags and 4 != 0 && at + 100 <= b.size) for (i in 0 until 100) {
                    val fr = kept[minOf(kept.size - 1, (i.toLong() * kept.size / 100).toInt())]
                    b[at + i] = minOf(255L, (b.size + (fr.first - start)) * 256 / bytes).toByte()
                }
            } else { put(m.infoOff + 10, bytes); put(m.infoOff + 14, kept.size.toLong()) }
            o.write(b)
        }
        w.copy(start, end, o)
        w.copy(m.audioEnd, w.len, o)   // the tags after the sound
        return kept.size.toDouble() * m.spf / m.rate
    }

    // ---- WAV ----
    private class WavFile(val dataAt: Long, val dataLen: Long, val after: Long, val rate: Int, val align: Int, val factAt: Long)

    private fun wavRead(w: Win): WavFile {
        if (w.text(0, 4) != "RIFF" || w.text(8, 4) != "WAVE") throw CantCut("it isn't a WAV file inside")
        var p = 12L; var rate = 0; var align = 0; var kind = 0; var fact = -1L
        while (p + 8 <= w.len) {
            val id = w.text(p, 4); val size = w.le(p + 4, 4)
            if (id == "fmt ") {
                kind = w.le(p + 8, 2).toInt(); rate = w.le(p + 12, 4).toInt(); align = w.le(p + 20, 2).toInt()
            } else if (id == "fact" && size >= 4) fact = p + 8
            else if (id == "data") {
                if (rate <= 0 || align <= 0) throw CantCut("the file doesn't say what its sound is")
                if (kind != 1 && kind != 3 && kind != 0xfffe) throw CantCut("its sound is packed in a way that can't be cut here")
                val there = w.len - (p + 8)
                val len = (if (size <= 0 || size > there) there else size).let { it - it % align }   // (a recording left open says 0, or more than there is)
                val next = p + 8 + (if (size <= 0 || size > there) there else size + (size and 1))
                return WavFile(p + 8, len, minOf(next, w.len), rate, align, fact)
            }
            p += 8 + size + (size and 1)
        }
        throw CantCut("there is no sound in the file")
    }

    private fun wav(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val v = wavRead(w)
        val all = v.dataLen / v.align
        val a = minOf(all, Math.round(from * v.rate)); val b = minOf(all, Math.round(to * v.rate))
        if (b <= a) throw CantCut("nothing of the song would be left")
        val len = (b - a) * v.align
        val rest = w.len - v.after
        fun le4(x: Long) = byteArrayOf(x.toByte(), (x shr 8).toByte(), (x shr 16).toByte(), (x shr 24).toByte())
        val head = w.bytes(0, (v.dataAt - 8).toInt())
        val riff = (v.dataAt - 8) + len + (len and 1) + rest   // everything after the first eight bytes
        System.arraycopy(le4(riff), 0, head, 4, 4)
        if (v.factAt in 0 until v.dataAt - 12) System.arraycopy(le4(b - a), 0, head, v.factAt.toInt(), 4)
        o.write(head)
        o.write("data".toByteArray(Charsets.ISO_8859_1)); o.write(le4(len))
        w.copy(v.dataAt + a * v.align, v.dataAt + b * v.align, o)
        if (len and 1 == 1L) o.write(0)
        w.copy(v.after, w.len, o)
        return (b - a).toDouble() / v.rate
    }

    // ---- AAC on its own (.aac): a row of frames, each with a small header saying how long it is ----
    private class AdtsFile(val firstAt: Long, val frames: List<LongRange>, val tail: Long, val rate: Int, val spf: Int)
    private val ADTS_RATES = intArrayOf(96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350)

    private fun adtsLen(w: Win, p: Long): Int {
        if (p + 7 > w.len || w.u(p) != 0xff || (w.u(p + 1) and 0xf6) != 0xf0) return 0
        if (((w.u(p + 2) shr 2) and 15) > 12) return 0
        val len = ((w.u(p + 3) and 3) shl 11) or (w.u(p + 4) shl 3) or (w.u(p + 5) shr 5)
        return if (len < 7) 0 else len
    }

    private fun adtsRead(w: Win): AdtsFile {
        var p = 0L
        while (true) { val s = id3Size(w, p); if (s <= 0) break; p += s }
        var q = p; var found = false
        val lookTo = minOf(w.len - 7, p + (1 shl 20))
        while (q < lookTo) { val l = adtsLen(w, q); if (l > 0 && (q + l == w.len || adtsLen(w, q + l) > 0)) { found = true; break }; q++ }
        if (!found) throw CantCut("it isn't an AAC file inside")
        val firstAt = q
        val rate = ADTS_RATES[(w.u(q + 2) shr 2) and 15]
        val spf = 1024 * ((w.u(q + 6) and 3) + 1)
        val frames = ArrayList<LongRange>()
        while (true) { val l = adtsLen(w, q); if (l <= 0 || q + l > w.len) break; frames += q until q + l; q += l }
        if (frames.isEmpty()) throw CantCut("there is no sound in the file")
        val end = frames.last().last + 1
        val tail = if (w.len - 128 >= end && w.text(w.len - 128, 3) == "TAG") w.len - 128 else w.len
        return AdtsFile(firstAt, frames, tail, rate, spf)
    }

    private fun adts(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val a = adtsRead(w)
        val range = keep(LongArray(a.frames.size) { it.toLong() * a.spf }, IntArray(a.frames.size) { a.spf }, from, to, a.rate)
        w.copy(0, a.firstAt, o)
        w.copy(a.frames[range.first].first, a.frames[range.last].last + 1, o)
        w.copy(a.tail, w.len, o)
        return (range.last - range.first + 1).toDouble() * a.spf / a.rate
    }

    // ---- AIFF: as a WAV, its numbers the other way round ----
    private class AiffFile(val chunks: List<Triple<String, Long, Long>>, val dataAt: Long, val dataLen: Long, val rate: Double, val align: Int, val frames: Long)

    private fun aiffRead(w: Win): AiffFile {
        if (w.text(0, 4) != "FORM" || (w.text(8, 4) != "AIFF" && w.text(8, 4) != "AIFC")) throw CantCut("it isn't an AIFF file inside")
        val chunks = ArrayList<Triple<String, Long, Long>>()   // its name, where it begins, how long its content is
        var p = 12L
        while (p + 8 <= w.len) {
            val size = minOf(w.be(p + 4, 4), w.len - (p + 8))
            chunks += Triple(w.text(p, 4), p, size)
            p += 8 + size + (size and 1)
        }
        val c = chunks.firstOrNull { it.first == "COMM" && it.third >= 18 }?.second ?: throw CantCut("the file doesn't say what its sound is")
        val s = chunks.firstOrNull { it.first == "SSND" && it.third >= 8 } ?: throw CantCut("there is no sound in the file")
        if (w.text(8, 4) == "AIFC" && w.text(c + 26, 4) !in setOf("NONE", "sowt", "fl32", "fl64", "raw ", "twos")) throw CantCut("its sound is packed in a way that can't be cut here")
        if (w.be(s.second + 8, 4) != 0L) throw CantCut("its sound is laid out in a way that can't be cut here")
        val ch = w.be(c + 8, 2).toInt(); val frames = w.be(c + 10, 4); val bits = w.be(c + 14, 2).toInt()
        val exp = (((w.u(c + 16) and 0x7f) shl 8) or w.u(c + 17)) - 16383
        val mant = w.be(c + 18, 8)
        val rate = (mant ushr 1).toDouble() * 2.0 * Math.pow(2.0, (exp - 63).toDouble())
        val align = ch * ((bits + 7) / 8)
        if (align <= 0 || rate < 1000 || rate > 1e7) throw CantCut("the file doesn't say what its sound is")
        val there = (s.third - 8) / align
        return AiffFile(chunks, s.second + 16, minOf(frames, there) * align, rate, align, minOf(frames, there))
    }

    private fun aiff(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val f = aiffRead(w)
        val a = minOf(f.frames, Math.round(from * f.rate)); val b = minOf(f.frames, Math.round(to * f.rate))
        if (b <= a) throw CantCut("nothing of the song would be left")
        val len = (b - a) * f.align
        fun be4(x: Long) = byteArrayOf((x shr 24).toByte(), (x shr 16).toByte(), (x shr 8).toByte(), x.toByte())
        var total = 4L
        for ((id, _, size) in f.chunks) total += 8 + (if (id == "SSND") 8 + len else size).let { it + (it and 1) }
        o.write("FORM".toByteArray(Charsets.ISO_8859_1)); o.write(be4(total)); o.write(w.bytes(8, 4))
        var sound = false
        for ((id, at, size) in f.chunks) {
            if (id == "SSND" && !sound) {
                sound = true
                o.write(w.bytes(at, 4)); o.write(be4(8 + len)); o.write(w.bytes(at + 8, 8))
                w.copy(f.dataAt + a * f.align, f.dataAt + b * f.align, o)
                if (len and 1 == 1L) o.write(0)
            } else {
                val all = w.bytes(at, (8 + size).toInt())
                if (id == "COMM") System.arraycopy(be4(b - a), 0, all, 10, 4)
                o.write(all)
                if (size and 1 == 1L) o.write(0)
            }
        }
        return (b - a) / f.rate
    }

    // ---- DSF (DSD): blocks of 4096 bytes a channel, one channel after another ----
    private class DsfFile(val dataAt: Long, val blocks: Long, val block: Int, val ch: Int, val rate: Int, val samples: Long, val tagAt: Long)

    private fun dsfRead(w: Win): DsfFile {
        if (w.text(0, 4) != "DSD " || w.text(28, 4) != "fmt " || w.le(32, 8) != 52L || w.text(80, 4) != "data") throw CantCut("it isn't a DSF file inside")
        val ch = w.le(52, 4).toInt(); val rate = w.le(56, 4).toInt(); val bits = w.le(60, 4).toInt()
        val samples = w.le(64, 8); val block = w.le(72, 4).toInt()
        if (ch <= 0 || rate <= 0 || block <= 0 || (bits != 1 && bits != 8)) throw CantCut("the file doesn't say what its sound is")
        val tag = w.le(20, 8).let { if (it in 92 until w.len) it else 0L }
        val dataLen = minOf(w.le(84, 8) - 12, (if (tag > 0) tag else w.len) - 92)
        val blocks = dataLen / (block.toLong() * ch)
        if (blocks <= 0) throw CantCut("there is no sound in the file")
        return DsfFile(92, blocks, block, ch, rate, minOf(samples, blocks * block * 8), tag)
    }

    private fun dsf(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val d = dsfRead(w)
        val per = d.block * 8L   // samples of one channel in a block
        val a = minOf(d.blocks, Math.round(from * d.rate / per)); val b = minOf(d.blocks, Math.round(to * d.rate / per).coerceAtLeast(a + 1))
        if (b <= a) throw CantCut("nothing of the song would be left")
        val samples = minOf(d.samples, b * per) - a * per
        if (samples <= 0) throw CantCut("nothing of the song would be left")
        val len = (b - a) * d.block * d.ch
        val tagLen = if (d.tagAt > 0) w.len - d.tagAt else 0
        fun le8(x: Long) = ByteArray(8) { (x shr (8 * it)).toByte() }
        val head = w.bytes(0, 92)
        System.arraycopy(le8(92 + len + tagLen), 0, head, 12, 8)
        System.arraycopy(le8(if (tagLen > 0) 92 + len else 0), 0, head, 20, 8)
        System.arraycopy(le8(samples), 0, head, 64, 8)
        System.arraycopy(le8(len + 12), 0, head, 84, 8)
        o.write(head)
        val frame = d.block.toLong() * d.ch
        w.copy(d.dataAt + a * frame, d.dataAt + b * frame, o)
        if (tagLen > 0) w.copy(d.tagAt, w.len, o)
        return samples.toDouble() / d.rate
    }

    // ---- Ogg (Vorbis, Opus): pages, each saying where in the song its last sound ends ----
    private class OPage(val at: Long, val size: Int, val granule: Long, val continued: Boolean, val open: Boolean, val packets: Int)
    private class OggFile(val pages: List<OPage>, val first: Int, val rate: Int, val pre: Long, val ends: LongArray)

    private val OGG_CRC = IntArray(256) { i -> var r = i shl 24; repeat(8) { r = if (r < 0) (r shl 1) xor 0x04c11db7 else r shl 1 }; r }
    private fun oggCrc(b: ByteArray): Int { var c = 0; for (x in b) c = (c shl 8) xor OGG_CRC[((c ushr 24) xor (x.toInt() and 255)) and 255]; return c }

    private fun oggRead(w: Win): OggFile {
        val pages = ArrayList<OPage>()
        var p = 0L; var serial = -1L
        while (p + 27 <= w.len && w.text(p, 4) == "OggS") {
            val n = w.u(p + 26)
            if (p + 27 + n > w.len) break
            var body = 0; var packets = 0; var last = 0
            for (i in 0 until n) { last = w.u(p + 27 + i); body += last; if (last < 255) packets++ }
            val size = 27 + n + body
            if (p + size > w.len) break
            val ser = w.le(p + 14, 4)
            if (serial < 0) serial = ser else if (ser != serial) throw CantCut("it holds more than one stream, which can't be cut here")
            pages += OPage(p, size, w.le(p + 6, 8), (w.u(p + 5) and 1) != 0, n > 0 && last == 255, packets)
            p += size
        }
        if (pages.isEmpty()) throw CantCut("it isn't an Ogg file inside")
        val body = pages[0].at + 27 + w.u(pages[0].at + 26)
        val rate: Int; val pre: Long; val heads: Int
        if (w.u(body) == 1 && w.text(body + 1, 6) == "vorbis") { rate = w.le(body + 12, 4).toInt(); pre = 0; heads = 3 }
        else if (w.text(body, 8) == "OpusHead") { rate = 48000; pre = w.le(body + 10, 2); heads = 2 }
        else throw CantCut("its sound is of a kind that can't be cut here")
        if (rate <= 0) throw CantCut("the file doesn't say what its sound is")
        // The pages that describe the stream (and hold its tags) come first; the sound starts on a page of its own after them
        var done = 0; var first = -1
        for ((i, pg) in pages.withIndex()) { done += pg.packets; if (done >= heads) { if (done > heads) throw CantCut("its sound doesn't begin where it should"); first = i + 1; break } }
        if (first < 0 || first >= pages.size) throw CantCut("there is no sound in the file")
        val ends = LongArray(pages.size - first)
        var at = 0L
        for (i in ends.indices) { val g = pages[first + i].granule; if (g >= 0) at = maxOf(at, g); ends[i] = at }
        return OggFile(pages, first, rate, pre, ends)
    }

    private fun ogg(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val g = oggRead(w)
        val n = g.ends.size
        val starts = LongArray(n) { if (it == 0) 0 else g.ends[it - 1] }
        val shift = g.pre.toDouble() / g.rate   // (Opus counts a little lead-in before the song)
        val range = keep(starts, IntArray(n) { (g.ends[it] - starts[it]).toInt() }, if (from <= 0) 0.0 else from + shift, to + shift, g.rate)
        var a = range.first; var b = range.last
        // Never from the middle of a piece of sound that began on the page before, nor ending on one that goes on
        while (a < b && g.pages[g.first + a].continued) a++
        while (b > a && g.pages[g.first + b].open) b--
        val less = starts[a]
        w.copy(0, g.pages[g.first].at, o)
        var seq = w.le(g.pages[g.first - 1].at + 18, 4)
        for (i in a..b) {
            val pg = g.pages[g.first + i]
            val x = w.bytes(pg.at, pg.size)
            x[5] = ((x[5].toInt() and 0xfb) or (if (i == b) 4 else 0)).toByte()   // the last page says it is the last
            if (pg.granule >= 0) { val v = pg.granule - less; for (k in 0 until 8) x[6 + k] = (v shr (8 * k)).toByte() }
            seq++
            for (k in 0 until 4) x[18 + k] = (seq shr (8 * k)).toByte()
            for (k in 22 until 26) x[k] = 0
            val c = oggCrc(x)
            for (k in 0 until 4) x[22 + k] = (c ushr (8 * k)).toByte()
            o.write(x)
        }
        return (g.ends[b] - less - g.pre).coerceAtLeast(0).toDouble() / g.rate
    }

    // ---- M4A / MP4 (AAC, ALAC): the sound in one part, a table of where each piece of it lies in another ----
    private class A(val type: String, val at: Int, val head: Int, val size: Int)
    private class Mp4File(val ftyp: LongRange?, val moov: ByteArray, val trak: A, val scale: Int, val movieScale: Int, val priming: Long, val hasEdit: Boolean,
                          val sizes: IntArray, val offs: LongArray, val deltas: IntArray, val uniform: Int)

    private fun b4(b: ByteArray, at: Int): Long = ((b[at].toLong() and 255) shl 24) or ((b[at + 1].toLong() and 255) shl 16) or ((b[at + 2].toLong() and 255) shl 8) or (b[at + 3].toLong() and 255)
    private fun b8(b: ByteArray, at: Int): Long = (b4(b, at) shl 32) or b4(b, at + 4)
    private fun name(b: ByteArray, at: Int) = String(b, at, 4, Charsets.ISO_8859_1)
    private fun kids(b: ByteArray, from: Int, to: Int): List<A> {
        val out = ArrayList<A>(); var p = from
        while (p + 8 <= to) {
            var size = b4(b, p); var head = 8
            if (size == 1L) { if (p + 16 > to) break; size = b8(b, p + 8); head = 16 } else if (size == 0L) size = (to - p).toLong()
            if (size < head || p + size > to) throw CantCut("the file's parts don't add up (it may be damaged)")
            out += A(name(b, p + 4), p, head, size.toInt()); p += size.toInt()
        }
        return out
    }
    private fun kid(b: ByteArray, a: A, type: String): A? = kids(b, a.at + a.head, a.at + a.size).firstOrNull { it.type == type }

    private class Out { val o = ByteArrayOutputStream()
        fun u32(v: Long) { o.write((v shr 24).toInt()); o.write((v shr 16).toInt()); o.write((v shr 8).toInt()); o.write(v.toInt()) }
        fun u64(v: Long) { u32(v ushr 32); u32(v and 0xffffffffL) }
        fun bytes() : ByteArray = o.toByteArray() }
    private fun atom(type: String, body: ByteArray): ByteArray {
        val x = Out(); x.u32(body.size + 8L); x.o.write(type.toByteArray(Charsets.ISO_8859_1)); x.o.write(body); return x.bytes()
    }

    private fun mp4Read(w: Win): Mp4File {
        var p = 0L; var ftyp: LongRange? = null; var moovAt = -1L; var moovSize = 0L
        while (p + 8 <= w.len) {
            var size = w.be(p, 4); var head = 8
            if (size == 1L) { size = w.be(p + 8, 8); head = 16 } else if (size == 0L) size = w.len - p
            if (size < head || p + size > w.len) { if (moovAt >= 0) break; throw CantCut("the file's parts don't add up (it may be damaged)") }
            when (w.text(p + 4, 4)) {
                "ftyp" -> ftyp = p until p + size
                "moov" -> { moovAt = p; moovSize = size }
                "moof" -> throw CantCut("it is laid out in pieces (a stream's file), which can't be cut here")
            }
            p += size
        }
        if (moovAt < 0 || moovSize > 300_000_000L) throw CantCut("the file's table of its sound can't be found")
        val m = w.bytes(moovAt, moovSize.toInt())
        val moov = kids(m, 0, m.size).first()
        val traks = kids(m, moov.at + moov.head, moov.at + moov.size).filter { it.type == "trak" }
        if (traks.size != 1) throw CantCut("it holds more than its sound (chapters, a video), which can't be cut here")
        val trak = traks[0]
        val mvhd = kid(m, moov, "mvhd") ?: throw CantCut("the file's table of its sound can't be read")
        val movieScale = (if (m[mvhd.at + 8].toInt() == 1) b4(m, mvhd.at + 28) else b4(m, mvhd.at + 20)).toInt()
        val mdia = kid(m, trak, "mdia") ?: throw CantCut("the file's table of its sound can't be read")
        val hdlr = kid(m, mdia, "hdlr")
        if (hdlr == null || name(m, hdlr.at + 16) != "soun") throw CantCut("it isn't a sound file inside")
        val mdhd = kid(m, mdia, "mdhd") ?: throw CantCut("the file's table of its sound can't be read")
        val scale = (if (m[mdhd.at + 8].toInt() == 1) b4(m, mdhd.at + 28) else b4(m, mdhd.at + 20)).toInt()
        val stbl = kid(m, mdia, "minf")?.let { kid(m, it, "stbl") } ?: throw CantCut("the file's table of its sound can't be read")
        if (scale <= 0 || movieScale <= 0) throw CantCut("the file doesn't say what its sound is")
        if (kid(m, stbl, "ctts") != null || kid(m, stbl, "stz2") != null) throw CantCut("its table of sound is of a kind that can't be cut here")
        val stsz = kid(m, stbl, "stsz") ?: throw CantCut("the file's table of its sound can't be read")
        val uniform = b4(m, stsz.at + 12).toInt(); val n = b4(m, stsz.at + 16).toInt()
        if (n <= 0 || n > 50_000_000) throw CantCut("there is no sound in the file")
        val sizes = IntArray(n) { if (uniform != 0) uniform else b4(m, stsz.at + 20 + 4 * it).toInt() }
        // which pieces lie one after another in each run ("chunk"), and where each run begins
        val stsc = kid(m, stbl, "stsc") ?: throw CantCut("the file's table of its sound can't be read")
        val co = kid(m, stbl, "stco") ?: kid(m, stbl, "co64") ?: throw CantCut("the file's table of its sound can't be read")
        val chunks = b4(m, co.at + 12).toInt()
        fun chunkAt(i: Int) = if (co.type == "stco") b4(m, co.at + 16 + 4 * i) else b8(m, co.at + 16 + 8 * i)
        val runs = b4(m, stsc.at + 12).toInt()
        val offs = LongArray(n)
        var s = 0
        for (r in 0 until runs) {
            val firstChunk = b4(m, stsc.at + 16 + 12 * r).toInt(); val per = b4(m, stsc.at + 20 + 12 * r).toInt()
            if (b4(m, stsc.at + 24 + 12 * r) != 1L) throw CantCut("its sound changes kind part way, which can't be cut here")
            val until = if (r + 1 < runs) b4(m, stsc.at + 16 + 12 * (r + 1)).toInt() else chunks + 1
            for (c in firstChunk until until) {
                if (c - 1 >= chunks) break
                var at = chunkAt(c - 1)
                for (k in 0 until per) { if (s >= n) break; offs[s] = at; at += sizes[s]; s++ }
            }
        }
        if (s != n) throw CantCut("the file's table of its sound doesn't add up")
        val stts = kid(m, stbl, "stts") ?: throw CantCut("the file's table of its sound can't be read")
        val deltas = IntArray(n); var d = 0
        for (r in 0 until b4(m, stts.at + 12).toInt()) { val count = b4(m, stts.at + 16 + 8 * r).toInt(); val delta = b4(m, stts.at + 20 + 8 * r).toInt(); for (k in 0 until count) { if (d < n) deltas[d++] = delta } }
        if (d != n) throw CantCut("the file's table of its sound doesn't add up")
        // A lead-in the encoder made, skipped when played (an edit list of one entry says how much)
        var priming = 0L; var hasEdit = false
        kid(m, trak, "edts")?.let { e -> hasEdit = true; kid(m, e, "elst")?.let { l ->
            val v1 = m[l.at + 8].toInt() == 1
            if (b4(m, l.at + 12) == 1L) { val t = if (v1) b8(m, l.at + 24) else b4(m, l.at + 20).let { if (it >= 0x80000000L) -1L else it }; if (t > 0) priming = t }
        } }
        return Mp4File(ftyp, m, trak, scale, movieScale, priming, hasEdit, sizes, offs, deltas, uniform)
    }

    private fun mp4(w: Win, o: OutputStream, from: Double, to: Double): Double {
        val f = mp4Read(w)
        val m = f.moov
        val n = f.sizes.size
        val starts = LongArray(n); var t = -f.priming
        for (i in 0 until n) { starts[i] = t; t += f.deltas[i] }
        val range = keep(starts, f.deltas, from, to, f.scale).let { if (from <= 0) 0..it.last else it }   // (the lead-in stays with a start that isn't cut)
        val a = range.first; val b = range.last; val count = b - a + 1
        val priming = if (a == 0) f.priming else 0L
        var media = 0L; var data = 0L
        for (i in a..b) { media += f.deltas[i]; data += f.sizes[i] }
        val shown = (media - priming).coerceAtLeast(0)                 // what is heard, in the sound's own time
        val movie = shown * f.movieScale / f.scale                     // and in the file's
        val per = 32                                                   // pieces in a run
        val runs = (count + per - 1) / per
        val big = (f.ftyp?.let { it.last - it.first + 1 } ?: 0) + m.size + data + 64 > 0xfffffff0L

        fun timed(x: A, value: Long): ByteArray {   // mvhd, tkhd, mdhd with a new length
            val c = m.copyOfRange(x.at, x.at + x.size)
            val v1 = c[8].toInt() == 1
            val at = when (x.type) { "tkhd" -> if (v1) 36 else 28; else -> if (v1) 32 else 24 }
            if (v1) for (k in 0 until 8) c[at + k] = (value shr (8 * (7 - k))).toByte() else for (k in 0 until 4) c[at + k] = (minOf(value, 0xffffffffL) shr (8 * (3 - k))).toByte()
            return c
        }
        fun build(base: Long): ByteArray {
            fun part(x: A, path: String): ByteArray {
                when (path) {
                    "moov/mvhd" -> return timed(x, movie)
                    "moov/trak/tkhd" -> return timed(x, movie)
                    "moov/trak/mdia/mdhd" -> return timed(x, media)
                    "moov/trak/edts" -> { val e = Out(); e.u32(0); e.u32(1); e.u32(minOf(movie, 0xffffffffL)); e.u32(priming); e.u32(0x10000); return atom("edts", atom("elst", e.bytes())) }
                    "moov/trak/mdia/minf/stbl/stss", "moov/trak/mdia/minf/stbl/sbgp", "moov/trak/mdia/minf/stbl/sgpd", "moov/trak/mdia/minf/stbl/sdtp" -> return ByteArray(0)
                    "moov/trak/mdia/minf/stbl/stts" -> {
                        val e = Out(); val rows = ArrayList<Pair<Int, Int>>()
                        for (i in a..b) { val l = rows.lastOrNull(); if (l != null && l.second == f.deltas[i]) rows[rows.size - 1] = (l.first + 1) to l.second else rows += 1 to f.deltas[i] }
                        e.u32(0); e.u32(rows.size.toLong()); for ((c, dl) in rows) { e.u32(c.toLong()); e.u32(dl.toLong()) }
                        return atom("stts", e.bytes())
                    }
                    "moov/trak/mdia/minf/stbl/stsz" -> {
                        val e = Out(); e.u32(0); e.u32(f.uniform.toLong()); e.u32(count.toLong())
                        if (f.uniform == 0) for (i in a..b) e.u32(f.sizes[i].toLong())
                        return atom("stsz", e.bytes())
                    }
                    "moov/trak/mdia/minf/stbl/stsc" -> {
                        val e = Out(); val rest = count - (runs - 1) * per
                        e.u32(0)
                        if (runs == 1 || rest == per) { e.u32(1); e.u32(1); e.u32(minOf(count, per).toLong()); e.u32(1) }
                        else { e.u32(2); e.u32(1); e.u32(per.toLong()); e.u32(1); e.u32(runs.toLong()); e.u32(rest.toLong()); e.u32(1) }
                        return atom("stsc", e.bytes())
                    }
                    "moov/trak/mdia/minf/stbl/stco", "moov/trak/mdia/minf/stbl/co64" -> {
                        val e = Out(); e.u32(0); e.u32(runs.toLong())
                        var at = base
                        for (i in 0 until count) { if (i % per == 0) { if (big) e.u64(at) else e.u32(at) }; at += f.sizes[a + i] }
                        return atom(if (big) "co64" else "stco", e.bytes())
                    }
                    "moov", "moov/trak", "moov/trak/mdia", "moov/trak/mdia/minf", "moov/trak/mdia/minf/stbl" -> {
                        val e = ByteArrayOutputStream()
                        for (k in kids(m, x.at + x.head, x.at + x.size)) e.write(part(k, path + "/" + k.type))
                        return atom(x.type, e.toByteArray())
                    }
                    else -> return m.copyOfRange(x.at, x.at + x.size)
                }
            }
            return part(kids(m, 0, m.size).first(), "moov")
        }
        val ftypLen = f.ftyp?.let { it.last - it.first + 1 } ?: 0L
        val mdatHead = if (data + 8 > 0xffffffffL) 16 else 8
        val moov = build(ftypLen + build(0).size + mdatHead)
        f.ftyp?.let { w.copy(it.first, it.last + 1, o) }
        o.write(moov)
        val h = Out()
        if (mdatHead == 16) { h.u32(1); h.o.write("mdat".toByteArray(Charsets.ISO_8859_1)); h.u64(data + 16) } else { h.u32(data + 8); h.o.write("mdat".toByteArray(Charsets.ISO_8859_1)) }
        o.write(h.bytes())
        // the pieces kept, one stretch of the old file after another
        var i = a
        while (i <= b) {
            val start = f.offs[i]; var end = start + f.sizes[i]; var j = i + 1
            while (j <= b && f.offs[j] == end) { end += f.sizes[j]; j++ }
            w.copy(start, end, o)
            i = j
        }
        return shown.toDouble() / f.scale
    }
}
