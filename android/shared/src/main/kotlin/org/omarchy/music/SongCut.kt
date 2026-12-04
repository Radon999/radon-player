package org.omarchy.music

import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile

/** Cut (a song's options): the start or the end of a song's file taken off for good, the sound that stays not touched
 *  at all. Nothing is decoded or encoded again: a file's sound is a row of small frames, each a fraction of a second,
 *  and the ones outside the part kept are left out of the new file. So a FLAC stays bit for bit what it was, an MP3
 *  loses no quality, and the cut falls on a frame's edge (within a few hundredths of a second of the place asked for).
 *  The tags and the cover in the file stay as they are; what the file says about its own length is put right.
 *
 *  FLAC, MP3 and WAV, the same on the phone and the PC. (The PC cuts the other kinds with ffmpeg; the phone has no
 *  ffmpeg, and can't cut those.) */
object SongCut {
    /** The kinds cut here, by a file's ending. */
    val KINDS = setOf("flac", "mp3", "wav")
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
                when (ext.lowercase()) {
                    "flac" -> flac(w, o, from, to)
                    "mp3" -> mp3(w, o, from, to)
                    "wav" -> wav(w, o, from, to)
                    else -> throw CantCut("a .$ext file can't be cut here")
                }
            }
        }
    }

    /** (blocking) How long the file's sound is as its frames say, in seconds; null when it can't be read as its kind. */
    fun length(src: File, ext: String): Double? = runCatching {
        RandomAccessFile(src, "r").use { r ->
            val w = Win(r)
            when (ext.lowercase()) {
                "flac" -> flacRead(w).let { f -> f.frames.sumOf { it.block.toLong() }.toDouble() / f.rate }
                "mp3" -> mp3Read(w).let { m -> m.frames.size.toDouble() * m.spf / m.rate }
                "wav" -> wavRead(w).let { v -> (v.dataLen / v.align).toDouble() / v.rate }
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
}
