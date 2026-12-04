package org.omarchy.music

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

/** Cut, for the other kinds of song file: M4A, AAC, Ogg (Opus), AIFF and DSF, each made here by hand, cut and read back. */
class SongCutMoreTest {
    private fun tmp(ext: String) = File.createTempFile("cut", ".$ext").also { it.deleteOnExit() }
    private fun cut(src: ByteArray, ext: String, from: Double, to: Double): Pair<ByteArray, Double> {
        val a = tmp(ext); val b = tmp(ext)
        a.writeBytes(src)
        val secs = SongCut.cut(a, b, ext, from, to)
        return b.readBytes() to secs
    }
    private fun be(v: Long, n: Int) = ByteArray(n) { (v shr (8 * (n - 1 - it))).toByte() }
    private fun le(v: Long, n: Int) = ByteArray(n) { (v shr (8 * it)).toByte() }
    private fun rbe(b: ByteArray, at: Int, n: Int): Long { var v = 0L; for (i in 0 until n) v = (v shl 8) or (b[at + i].toLong() and 255); return v }
    private fun rle(b: ByteArray, at: Int, n: Int): Long { var v = 0L; for (i in 0 until n) v = v or ((b[at + i].toLong() and 255) shl (8 * i)); return v }
    private fun find(b: ByteArray, s: String): Int { val x = s.toByteArray(Charsets.ISO_8859_1); outer@ for (i in 0..b.size - x.size) { for (k in x.indices) if (b[i + k] != x[k]) continue@outer; return i }; return -1 }

    // ---- AAC on its own: frames of 300 bytes, 1024 samples each at 44.1 kHz ----
    @Test fun anAacFileLosesWholeFrames() {
        val o = ByteArrayOutputStream()
        for (k in 0 until 500) {
            val f = ByteArray(300) { (k + it).toByte() }
            f[0] = 0xff.toByte(); f[1] = 0xf1.toByte(); f[2] = (1 shl 6 or (4 shl 2)).toByte(); f[3] = (2 shl 6 or (300 shr 11)).toByte()
            f[4] = (300 shr 3).toByte(); f[5] = ((300 and 7) shl 5 or 0x1f).toByte(); f[6] = 0xfc.toByte(); f[7] = (k shr 8).toByte(); f[8] = k.toByte()
            o.write(f)
        }
        val src = o.toByteArray()
        val (out, secs) = cut(src, "aac", 2.0, 8.0)
        // 2 s is frame 86.1, 8 s is 344.5: frames 86 to 344
        assertEquals(259 * 300, out.size)
        assertEquals(259 * 1024 / 44100.0, secs, 1e-9)
        assertArrayEquals(src.copyOfRange(86 * 300, 345 * 300), out)
    }

    // ---- AIFF: two channels, 16 bits, 8000 Hz ----
    @Test fun anAiffIsCutToTheSampleAndSaysItsNewLength() {
        val frames = 8000 * 10
        val data = ByteArray(frames * 4) { (it * 3).toByte() }
        val comm = "COMM".toByteArray() + be(18, 4) + be(2, 2) + be(frames.toLong(), 4) + be(16, 2) + byteArrayOf(0x40, 0x0b, 0xfa.toByte(), 0, 0, 0, 0, 0, 0, 0)   // 8000 as AIFF writes it
        val name = "NAME".toByteArray() + be(3, 4) + "abc".toByteArray() + byteArrayOf(0)
        val ssnd = "SSND".toByteArray() + be(data.size + 8L, 4) + be(0, 4) + be(0, 4) + data
        val body = "AIFF".toByteArray() + comm + name + ssnd
        val src = "FORM".toByteArray() + be(body.size.toLong(), 4) + body
        val (out, secs) = cut(src, "aiff", 1.0, 3.5)
        assertEquals(2.5, secs, 1e-9)
        assertEquals(out.size - 8L, rbe(out, 4, 4))
        val c = find(out, "COMM"); assertEquals(20000L, rbe(out, c + 10, 4))
        assertTrue(find(out, "NAME") > 0)
        val s = find(out, "SSND"); assertEquals(20000L * 4 + 8, rbe(out, s + 4, 4))
        assertArrayEquals(data.copyOfRange(8000 * 4, 8000 * 4 + 20000 * 4), out.copyOfRange(s + 16, s + 16 + 20000 * 4))
        assertEquals(s + 16 + 20000 * 4, out.size)
    }

    // ---- DSF: one channel, blocks of 4096 bytes (32768 one-bit samples) ----
    @Test fun aDsfIsCutByBlocksAndKeepsItsTag() {
        val rate = 2822400; val blocks = 200
        val data = ByteArray(blocks * 4096) { (it / 4096 + it).toByte() }
        val tag = "ID3".toByteArray() + ByteArray(17) { 2 }
        val samples = blocks * 32768L - 1000
        val src = "DSD ".toByteArray() + le(28, 8) + le(92L + data.size + tag.size, 8) + le(92L + data.size, 8) +
            "fmt ".toByteArray() + le(52, 8) + le(1, 4) + le(0, 4) + le(1, 4) + le(1, 4) + le(rate.toLong(), 4) + le(1, 4) + le(samples, 8) + le(4096, 4) + le(0, 4) +
            "data".toByteArray() + le(data.size + 12L, 8) + data + tag
        val (out, secs) = cut(src, "dsf", 0.5, 1.5)
        // half a second is 43.07 blocks, a second and a half 129.2
        val n = 129 - 43
        assertEquals(92 + n * 4096 + tag.size, out.size)
        assertEquals(out.size.toLong(), rle(out, 12, 8)); assertEquals(92L + n * 4096, rle(out, 20, 8))
        assertEquals(n * 32768L, rle(out, 64, 8)); assertEquals(n * 4096L + 12, rle(out, 84, 8))
        assertEquals(n * 32768.0 / rate, secs, 1e-9)
        assertArrayEquals(data.copyOfRange(43 * 4096, 129 * 4096), out.copyOfRange(92, 92 + n * 4096))
        assertArrayEquals(tag, out.copyOfRange(out.size - tag.size, out.size))
        // to the very end: the last block isn't full, and the file says so
        val (rest, _) = cut(src, "dsf", 1.0, 1e9)
        assertEquals(samples - 86 * 32768L, rle(rest, 64, 8))
    }

    // ---- Ogg Opus: pages of one piece of sound each, a fifth of a second (9600 samples at Opus's 48 kHz) ----
    private val crcTable = IntArray(256) { i -> var r = i shl 24; repeat(8) { r = if (r < 0) (r shl 1) xor 0x04c11db7 else r shl 1 }; r }
    private fun crc(b: ByteArray): Int { var c = 0; for (x in b) c = (c shl 8) xor crcTable[((c ushr 24) xor (x.toInt() and 255)) and 255]; return c }
    private fun page(type: Int, granule: Long, seq: Int, body: ByteArray): ByteArray {
        val p = "OggS".toByteArray() + byteArrayOf(0, type.toByte()) + le(granule, 8) + le(77, 4) + le(seq.toLong(), 4) + le(0, 4) + byteArrayOf(1, body.size.toByte()) + body
        val c = crc(p); for (k in 0 until 4) p[22 + k] = (c ushr (8 * k)).toByte()
        return p
    }
    @Test fun anOggIsCutByPagesWhichAreCountedAgain() {
        val o = ByteArrayOutputStream()
        o.write(page(2, 0, 0, "OpusHead".toByteArray() + byteArrayOf(1, 2) + le(312, 2) + le(48000, 4) + byteArrayOf(0, 0, 0)))
        o.write(page(0, 0, 1, "OpusTags".toByteArray() + le(1, 4) + "x".toByteArray() + le(0, 4)))
        val n = 100
        for (k in 0 until n) o.write(page(if (k == n - 1) 4 else 0, 312 + 9600L * (k + 1), 2 + k, ByteArray(40) { (k * 3 + it).toByte() }))
        val src = o.toByteArray()
        val one = 27 + 1 + 40
        val headers = src.size - n * one
        val (out, secs) = cut(src, "opus", 4.0, 10.0)
        // pages 20 to 49 (4 s to 10 s)
        assertEquals(headers + 30 * one, out.size)
        assertArrayEquals(src.copyOfRange(0, headers), out.copyOfRange(0, headers))
        assertEquals(6.0 - 312 / 48000.0, secs, 1e-9)
        for (k in 0 until 30) {
            val at = headers + k * one
            val pg = out.copyOfRange(at, at + one)
            assertEquals("OggS", String(pg, 0, 4))
            assertEquals(if (k == 29) 4 else 0, pg[5].toInt())                 // the last one says it is the last
            assertEquals(9600L * (k + 1), rle(pg, 6, 8))                      // where its sound ends, from the new start
            assertEquals(2L + k, rle(pg, 18, 4))                              // numbered on from the pages before
            val want = rle(pg, 22, 4).toInt(); for (i in 22 until 26) pg[i] = 0
            assertEquals("its check", want, crc(pg))
            assertArrayEquals(ByteArray(40) { ((20 + k) * 3 + it).toByte() }, pg.copyOfRange(28, 68))
        }
        // nothing off the start: the places stay as they were
        val (end, s2) = cut(src, "opus", 0.0, 3.0)
        assertEquals(312 + 9600L, rle(end, headers + 6, 8))
        assertEquals(3.0, s2, 0.01)
    }

    // ---- M4A: 400 pieces of 1024 samples at 44.1 kHz, sizes 100 to 139 bytes, in runs of 7 ----
    private fun atom(type: String, vararg parts: ByteArray): ByteArray { val body = parts.fold(ByteArray(0)) { a, b -> a + b }; return be(body.size + 8L, 4) + type.toByteArray(Charsets.ISO_8859_1) + body }
    private fun kidsOf(b: ByteArray, from: Int, to: Int): Map<String, Pair<Int, Int>> {
        val out = LinkedHashMap<String, Pair<Int, Int>>(); var p = from
        while (p + 8 <= to) { val size = rbe(b, p, 4).toInt(); out[String(b, p + 4, 4, Charsets.ISO_8859_1)] = (p + 8) to (p + size); p += size }
        return out
    }
    private fun path(b: ByteArray, vararg names: String): Pair<Int, Int> { var r = 0 to b.size; for (n in names) r = kidsOf(b, r.first, r.second).getValue(n); return r }

    @Test fun anM4aGetsANewTableOfItsSoundAndKeepsItsTags() {
        val n = 400; val sizes = IntArray(n) { 100 + it % 40 }
        val samples = Array(n) { k -> ByteArray(sizes[k]) { (k * 5 + it).toByte() } }
        val ftyp = atom("ftyp", "M4A ".toByteArray(), be(0, 4), "M4A mp42".toByteArray())
        fun moov(base: Long): ByteArray {
            val chunkOffs = ArrayList<Long>(); var at = base
            for (k in 0 until n) { if (k % 7 == 0) chunkOffs += at; at += sizes[k] }
            val stbl = atom("stbl",
                atom("stsd", be(0, 4), be(1, 4), atom("mp4a", ByteArray(28))),
                atom("stts", be(0, 4), be(1, 4), be(n.toLong(), 4), be(1024, 4)),
                atom("stsc", be(0, 4), be(2, 4), be(1, 4), be(7, 4), be(1, 4), be(58, 4), be(1, 4), be(1, 4)),   // 57 runs of 7, one of 1
                atom("stsz", be(0, 4), be(0, 4), be(n.toLong(), 4), *sizes.map { be(it.toLong(), 4) }.toTypedArray()),
                atom("stco", be(0, 4), be(chunkOffs.size.toLong(), 4), *chunkOffs.map { be(it, 4) }.toTypedArray()))
            val mdia = atom("mdia", atom("mdhd", be(0, 4), be(0, 4), be(0, 4), be(44100, 4), be(n * 1024L, 4), be(0, 4)),
                atom("hdlr", be(0, 4), be(0, 4), "soun".toByteArray(), ByteArray(13)), atom("minf", atom("smhd", ByteArray(8)), stbl))
            val trak = atom("trak", atom("tkhd", be(0, 4), be(0, 4), be(0, 4), be(1, 4), be(0, 4), be((n * 1024L - 2112) * 1000 / 44100, 4), ByteArray(60)),
                atom("edts", atom("elst", be(0, 4), be(1, 4), be((n * 1024L - 2112) * 1000 / 44100, 4), be(2112, 4), be(0x10000, 4))), mdia)
            return atom("moov", atom("mvhd", be(0, 4), be(0, 4), be(0, 4), be(1000, 4), be((n * 1024L - 2112) * 1000 / 44100, 4), ByteArray(80)), trak,
                atom("udta", atom("meta", be(0, 4), atom("ilst", atom("©nam", "the song's name".toByteArray())))))
        }
        val data = samples.fold(ByteArray(0)) { a, b -> a + b }
        // (as most files are: the sound first, its table after it)
        val src = ftyp + atom("mdat", data) + moov(ftyp.size + 8L)
        val f = tmp("m4a").also { it.writeBytes(src) }
        assertEquals((n * 1024 - 2112) / 44100.0, SongCut.length(f, "m4a")!!, 1e-9)

        val (out, secs) = cut(src, "m4a", 2.0, 6.0)
        // a piece is 1024 samples, and the first 2112 are a lead-in that isn't heard: 2 s falls in piece 88, 6 s in piece 260, whose middle is past it
        val a = 88; val b = 259; val count = b - a + 1
        assertEquals(count * 1024 / 44100.0, secs, 1e-9)
        assertTrue(find(out, "the song's name") > 0)
        val (s0, s1) = path(out, "moov", "trak", "mdia", "minf", "stbl")
        val t = kidsOf(out, s0, s1)
        assertTrue("stsd" in t)
        val stsz = t.getValue("stsz").first; assertEquals(count.toLong(), rbe(out, stsz + 8, 4))
        val got = IntArray(count) { rbe(out, stsz + 12 + 4 * it, 4).toInt() }
        assertArrayEquals(sizes.copyOfRange(a, b + 1), got)
        val stts = t.getValue("stts").first; assertEquals(1L, rbe(out, stts + 4, 4)); assertEquals(count.toLong(), rbe(out, stts + 8, 4)); assertEquals(1024L, rbe(out, stts + 12, 4))
        // every piece is where the table says, and is the piece it was
        val stsc = t.getValue("stsc").first; val stco = t.getValue("stco").first
        val runs = rbe(out, stco + 4, 4).toInt(); val per = rbe(out, stsc + 12, 4).toInt()
        var k = 0
        for (r in 0 until runs) {
            var at = rbe(out, stco + 8 + 4 * r, 4).toInt()
            val here = if (r == runs - 1) count - k else per
            repeat(here) { assertArrayEquals("piece ${a + k}", samples[a + k], out.copyOfRange(at, at + got[k])); at += got[k]; k++ }
        }
        assertEquals(count, k)
        // its lengths: the sound's own, and the file's (in thousandths); no lead-in left to skip once the start is cut
        val mdhd = path(out, "moov", "trak", "mdia", "mdhd").first; assertEquals(count * 1024L, rbe(out, mdhd + 16, 4))
        val mvhd = path(out, "moov", "mvhd").first; assertEquals(count * 1024L * 1000 / 44100, rbe(out, mvhd + 16, 4))
        val elst = path(out, "moov", "trak", "edts", "elst").first; assertEquals(0L, rbe(out, elst + 12, 4)); assertEquals(count * 1024L * 1000 / 44100, rbe(out, elst + 8, 4))
        // only the end cut: the lead-in stays, and is still skipped
        val (end, s2) = cut(src, "m4a", 0.0, 6.0)
        assertEquals((260 * 1024 - 2112) / 44100.0, s2, 1e-9)
        val e2 = path(end, "moov", "trak", "edts", "elst").first; assertEquals(2112L, rbe(end, e2 + 12, 4))
    }
}
