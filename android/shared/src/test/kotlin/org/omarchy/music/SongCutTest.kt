package org.omarchy.music

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random

/** Cut: the start or end of a song's file taken off, the rest not touched. Each kind of file is made here by hand
 *  (a FLAC with its samples written plainly, an MP3 of numbered frames, a WAV), cut, and read back. */
class SongCutTest {
    private fun tmp(ext: String) = File.createTempFile("cut", ".$ext").also { it.deleteOnExit() }
    private fun cut(src: ByteArray, ext: String, from: Double, to: Double): Pair<ByteArray, Double> {
        val a = tmp(ext); val b = tmp(ext)
        a.writeBytes(src)
        val secs = SongCut.cut(a, b, ext, from, to)
        return b.readBytes() to secs
    }

    // ---- FLAC: one channel, 16 bits, 44.1 kHz, frames of 1152 samples written as they are ("verbatim") ----
    private val crc8 = IntArray(256) { i -> var c = i; repeat(8) { c = if (c and 0x80 != 0) (c shl 1) xor 0x07 else c shl 1 }; c and 0xff }
    private val crc16 = IntArray(256) { i -> var c = i shl 8; repeat(8) { c = if (c and 0x8000 != 0) (c shl 1) xor 0x8005 else c shl 1 }; c and 0xffff }
    private fun c8(b: ByteArray, n: Int): Int { var c = 0; for (i in 0 until n) c = crc8[c xor (b[i].toInt() and 255)]; return c }
    private fun c16(b: ByteArray, from: Int, to: Int): Int { var c = 0; for (i in from until to) c = ((c shl 8) xor crc16[((c shr 8) xor (b[i].toInt() and 255)) and 255]) and 0xffff; return c }
    private fun utf(v: Int): ByteArray = when {
        v < 0x80 -> byteArrayOf(v.toByte())
        v < 0x800 -> byteArrayOf((0xc0 or (v shr 6)).toByte(), (0x80 or (v and 0x3f)).toByte())
        else -> byteArrayOf((0xe0 or (v shr 12)).toByte(), (0x80 or ((v shr 6) and 0x3f)).toByte(), (0x80 or (v and 0x3f)).toByte())
    }
    private val BLOCK = 1152

    private fun flacOf(samples: ShortArray, seekTable: Boolean = true, id3v1: Boolean = false): ByteArray {
        val o = ByteArrayOutputStream()
        o.write("fLaC".toByteArray())
        val info = ByteArray(34)
        info[0] = (BLOCK shr 8).toByte(); info[1] = BLOCK.toByte(); info[2] = (BLOCK shr 8).toByte(); info[3] = BLOCK.toByte()
        // 44100 Hz (20 bits), 1 channel (3 bits: 0), 16 bits (5 bits: 15), the number of samples (36 bits)
        val rate = 44100
        info[10] = (rate shr 12).toByte(); info[11] = (rate shr 4).toByte(); info[12] = (((rate and 15) shl 4) or 0).toByte()
        info[13] = (15 shl 4).toByte()
        val n = samples.size
        info[14] = (n shr 24).toByte(); info[15] = (n shr 16).toByte(); info[16] = (n shr 8).toByte(); info[17] = n.toByte()
        for (i in 18 until 34) info[i] = 0x5a   // a fingerprint of the whole song
        o.write(0); o.write(0); o.write(0); o.write(34); o.write(info)
        if (seekTable) { o.write(3); o.write(0); o.write(0); o.write(18); o.write(ByteArray(18) { 1 }) }
        val words = "words kept as they are".toByteArray()
        o.write(0x80 or 4); o.write(0); o.write(0); o.write(words.size); o.write(words)
        var at = 0; var num = 0
        while (at < n) {
            val len = minOf(BLOCK, n - at)
            val f = ByteArrayOutputStream()
            // 576 << 1 = 1152 is size 3; any other size is written out (7: sixteen bits, less one)
            f.write(0xff); f.write(0xf8); f.write(((if (len == BLOCK) 3 else 7) shl 4) or 9); f.write(4 shl 1)
            f.write(utf(num))
            if (len != BLOCK) { f.write((len - 1) shr 8); f.write(len - 1) }
            val head = f.toByteArray()
            f.write(c8(head, head.size))
            f.write(0x02)   // a subframe written as it is
            for (i in at until at + len) { f.write(samples[i].toInt() shr 8); f.write(samples[i].toInt()) }
            val body = f.toByteArray()
            val c = c16(body, 0, body.size)
            o.write(body); o.write(c shr 8); o.write(c)
            at += len; num++
        }
        if (id3v1) { o.write("TAG".toByteArray()); o.write(ByteArray(125) { 7 }) }
        return o.toByteArray()
    }

    /** What a player would make of it: every frame's two checks right, the frames numbered from nought with none
     *  missing, and as many samples as the file says it has. Returns the samples. */
    private fun flacBack(b: ByteArray, wasCut: Boolean = true): ShortArray {
        assertEquals("fLaC", String(b, 0, 4))
        var p = 4; var total = -1L
        while (true) {
            val kind = b[p].toInt() and 0x7f; val last = b[p].toInt() and 0x80 != 0
            val size = ((b[p + 1].toInt() and 255) shl 16) or ((b[p + 2].toInt() and 255) shl 8) or (b[p + 3].toInt() and 255)
            if (kind == 0) {
                total = ((b[p + 4 + 13].toLong() and 15) shl 32) or ((b[p + 4 + 14].toLong() and 255) shl 24) or ((b[p + 4 + 15].toLong() and 255) shl 16) or
                    ((b[p + 4 + 16].toLong() and 255) shl 8) or (b[p + 4 + 17].toLong() and 255)
                if (wasCut) for (i in 18 until 34) assertEquals("no fingerprint of the old sound", 0, b[p + 4 + i].toInt())
            }
            if (wasCut) assertTrue("no seek table into the old file", kind != 3)
            if (kind == 4) assertEquals("words kept as they are", String(b, p + 4, size))
            p += 4 + size
            if (last) break
        }
        val out = ArrayList<Short>(); var num = 0
        val end = if (b.size >= 128 && String(b, b.size - 128, 3) == "TAG") b.size - 128 else b.size
        while (p < end) {
            val s = p
            assertEquals(0xff, b[p].toInt() and 255); assertEquals(0xf8, b[p + 1].toInt() and 255)
            val bs = (b[p + 2].toInt() and 255) shr 4
            var q = p + 4
            val x = b[q].toInt() and 255
            val got = if (x < 0x80) { q += 1; x } else if (x < 0xe0) { q += 2; ((x and 0x1f) shl 6) or (b[q - 1].toInt() and 0x3f) }
                else { q += 3; ((x and 0x0f) shl 12) or ((b[q - 2].toInt() and 0x3f) shl 6) or (b[q - 1].toInt() and 0x3f) }
            assertEquals("frames numbered from nought, none missing", num, got)
            val len = if (bs == 3) BLOCK else { q += 2; (((b[q - 2].toInt() and 255) shl 8) or (b[q - 1].toInt() and 255)) + 1 }
            assertEquals("the header's check", c8(b.copyOfRange(s, q), q - s), b[q].toInt() and 255)
            q += 1
            assertEquals(0x02, b[q].toInt()); q += 1
            for (i in 0 until len) { out += (((b[q].toInt() and 255) shl 8) or (b[q + 1].toInt() and 255)).toShort(); q += 2 }
            assertEquals("the frame's check", c16(b, s, q), ((b[q].toInt() and 255) shl 8) or (b[q + 1].toInt() and 255))
            p = q + 2; num++
        }
        assertEquals("the file says how long it is now", out.size.toLong(), total)
        return out.toShortArray()
    }

    // (random sound: the two bytes a frame starts with turn up inside frames too, and mustn't be taken for a frame)
    private val sound = Random(7).let { r -> ShortArray(BLOCK * 300 + 500) { if (it % 97 == 0) 0xfff8.toShort() else r.nextInt().toShort() } }

    @Test fun aFlacsEndComesOffAndTheRestIsBitForBitTheSame() {
        val src = flacOf(sound)
        assertArrayEquals(sound, flacBack(src, wasCut = false))   // (the file made here reads back whole)
        val (out, secs) = cut(src, "flac", 0.0, 5.0)
        val kept = flacBack(out)
        // to the nearest frame: 5 s is 220500 samples, 191.4 frames of 1152
        assertEquals(191 * BLOCK, kept.size)
        assertArrayEquals(sound.copyOfRange(0, kept.size), kept)
        assertEquals(kept.size / 44100.0, secs, 1e-9)
        // nothing cut from the start: the frames are the very bytes they were
        val was = src.indexOfFirst(0xff, 0xf8, 0x39); val now = out.indexOfFirst(0xff, 0xf8, 0x39)
        val bytes = 191 * (BLOCK * 2 + 4 + 1 + 1 + 1 + 2) + (191 - 128)   // (each frame: its header, a number of one byte, or two from the 128th on, its samples, its checks)
        assertEquals(now + bytes, out.size)
        assertArrayEquals(src.copyOfRange(was, was + bytes), out.copyOfRange(now, now + bytes))
    }

    private fun ByteArray.indexOfFirst(a: Int, b: Int, c: Int): Int {
        for (i in 0 until size - 2) if ((this[i].toInt() and 255) == a && (this[i + 1].toInt() and 255) == b && (this[i + 2].toInt() and 255) == c) return i
        return -1
    }

    @Test fun aFlacsStartComesOffAndItsFramesAreCountedAgainFromNought() {
        val src = flacOf(sound)
        val (out, secs) = cut(src, "flac", 4.0, 1e9)
        val kept = flacBack(out)   // (checks the numbering and every check sum)
        val from = 153 * BLOCK     // 4 s is 176400 samples: 153.1 frames
        assertArrayEquals(sound.copyOfRange(from, sound.size), kept)
        assertEquals(kept.size / 44100.0, secs, 1e-9)
        // both ends, and a tag after the sound stays where it was
        val (mid, _) = cut(flacOf(sound, id3v1 = true), "flac", 4.0, 6.0)
        assertEquals("TAG", String(mid, mid.size - 128, 3))
        val m = flacBack(mid)
        assertArrayEquals(sound.copyOfRange(from, from + m.size), m)
        assertEquals(2.0, m.size / 44100.0, 0.03)
    }

    @Test fun whatIsntTheKindItSaysIsLeftAlone() {
        for (ext in listOf("flac", "mp3", "wav")) {
            val r = runCatching { cut(ByteArray(5000) { 3 }, ext, 0.0, 1.0) }
            assertTrue(ext, r.exceptionOrNull() is SongCut.CantCut)
        }
        assertTrue(runCatching { cut(flacOf(sound), "flac", 500.0, 600.0) }.exceptionOrNull() is SongCut.CantCut)   // nothing would be left
        assertTrue(runCatching { cut(flacOf(sound), "flac", 3.0, 3.0) }.exceptionOrNull() is SongCut.CantCut)
        // a FLAC broken off in the middle of a frame isn't cut (its end can't be followed)
        val broken = flacOf(sound).let { it.copyOf(it.size - 700) }
        assertTrue(runCatching { cut(broken, "flac", 0.0, 2.0) }.exceptionOrNull() is SongCut.CantCut)
        assertTrue(SongCut.can("FLAC")); assertTrue(SongCut.can("mp3")); assertTrue(SongCut.can("m4a")); assertTrue(!SongCut.can("wma"))
    }

    // ---- MP3: 128 kbit/s, 44.1 kHz, stereo: frames of 417 bytes, 1152 samples each ----
    private fun mp3Of(frames: Int, info: Boolean = true): ByteArray {
        val o = ByteArrayOutputStream()
        o.write("ID3".toByteArray()); o.write(byteArrayOf(4, 0, 0, 0, 0, 0, 100)); o.write(ByteArray(100) { 9 })   // a tag of 100 bytes in front
        fun frame(fill: (ByteArray) -> Unit) { val f = ByteArray(417); f[0] = 0xff.toByte(); f[1] = 0xfb.toByte(); f[2] = 0x90.toByte(); f[3] = 0; fill(f); o.write(f) }
        if (info) frame { f ->
            "Xing".toByteArray().copyInto(f, 36); f[36 + 7] = 7   // it says: how many frames, how many bytes, and a table
            val n = frames; f[44] = (n shr 24).toByte(); f[45] = (n shr 16).toByte(); f[46] = (n shr 8).toByte(); f[47] = n.toByte()
            val b = 417 * (frames + 1); f[48] = (b shr 24).toByte(); f[49] = (b shr 16).toByte(); f[50] = (b shr 8).toByte(); f[51] = b.toByte()
            for (i in 0 until 100) f[52 + i] = (i * 256 / 100).toByte()
        }
        for (k in 0 until frames) frame { f -> f[4] = (k shr 8).toByte(); f[5] = k.toByte(); for (i in 6 until 417) f[i] = if (i % 50 == 0) 0xff.toByte() else (k + i).toByte() }
        o.write("TAG".toByteArray()); o.write(ByteArray(125) { 5 })
        return o.toByteArray()
    }
    private fun int(b: ByteArray, at: Int) = ((b[at].toInt() and 255) shl 24) or ((b[at + 1].toInt() and 255) shl 16) or ((b[at + 2].toInt() and 255) shl 8) or (b[at + 3].toInt() and 255)

    @Test fun anMp3KeepsItsTagsAndSaysItsNewLength() {
        val src = mp3Of(1000)   // 26.1 s
        assertEquals(1000 * 1152 / 44100.0, SongCut.length(tmp("mp3").also { it.writeBytes(src) }, "mp3")!!, 1e-9)
        val (out, secs) = cut(src, "mp3", 5.0, 20.0)
        // frames 191 (5 s = 191.4 frames) to 765 (20 s = 765.6): the ones whose middle is inside
        val first = 191; val n = 766 - 191
        assertEquals(n * 1152 / 44100.0, secs, 1e-9)
        assertEquals(110 + 417 + n * 417 + 128, out.size)
        assertArrayEquals(src.copyOfRange(0, 110), out.copyOfRange(0, 110))                      // the tag in front
        assertArrayEquals(src.copyOfRange(src.size - 128, src.size), out.copyOfRange(out.size - 128, out.size))   // and the one behind
        val x = 110
        assertEquals("Xing", String(out, x + 36, 4))
        assertEquals(n, int(out, x + 44)); assertEquals(417 * (n + 1), int(out, x + 48))
        assertEquals(0, out[x + 52].toInt() and 255)
        assertTrue((out[x + 52 + 50].toInt() and 255) in 126..130)   // half way through the song is half way through the file
        // the frames themselves, untouched and in order
        for (k in 0 until n) { val at = 110 + 417 * (k + 1); assertEquals(first + k, ((out[at + 4].toInt() and 255) shl 8) or (out[at + 5].toInt() and 255)) }
        assertArrayEquals(src.copyOfRange(110 + 417 * (1 + first), 110 + 417 * (1 + first + n)), out.copyOfRange(110 + 417, 110 + 417 * (n + 1)))
        // one with no note about itself: the frames alone
        val (bare, s2) = cut(mp3Of(400, info = false), "mp3", 0.0, 3.0)
        assertEquals(110 + 115 * 417 + 128, bare.size)
        assertEquals(115 * 1152 / 44100.0, s2, 1e-9)
    }

    // ---- WAV ----
    private fun le(v: Int, n: Int) = ByteArray(n) { (v shr (8 * it)).toByte() }
    private fun wavOf(samples: Int): ByteArray {
        val o = ByteArrayOutputStream()
        val data = ByteArray(samples * 3) { (it * 7).toByte() }   // one channel, 24 bits: three bytes a sample (an odd number of bytes, at times)
        val list = "LIST".toByteArray() + le(5, 4) + "INFOx".toByteArray() + byteArrayOf(0)
        val fmt = "fmt ".toByteArray() + le(16, 4) + le(1, 2) + le(1, 2) + le(8000, 4) + le(24000, 4) + le(3, 2) + le(24, 2)
        val body = "WAVE".toByteArray() + fmt + "data".toByteArray() + le(data.size, 4) + data + (if (data.size % 2 == 1) byteArrayOf(0) else byteArrayOf()) + list
        o.write("RIFF".toByteArray()); o.write(le(body.size, 4)); o.write(body)
        return o.toByteArray()
    }

    @Test fun aWavIsCutToTheSampleAndKeepsWhatFollowsItsSound() {
        val src = wavOf(8000 * 10 + 1)   // ten seconds and a sample
        val (out, secs) = cut(src, "wav", 1.0, 3.5)
        assertEquals(2.5, secs, 1e-9)
        val n = 20000
        assertEquals(n * 3, (out[40].toInt() and 255) or ((out[41].toInt() and 255) shl 8) or ((out[42].toInt() and 255) shl 16))
        assertEquals(out.size - 8, (out[4].toInt() and 255) or ((out[5].toInt() and 255) shl 8) or ((out[6].toInt() and 255) shl 16))
        assertArrayEquals(src.copyOfRange(44 + 8000 * 3, 44 + 8000 * 3 + n * 3), out.copyOfRange(44, 44 + n * 3))
        assertEquals("LIST", String(out, 44 + n * 3, 4))   // (an even number of bytes: no padding byte needed)
        assertEquals(44 + n * 3 + 14, out.size)
        // to an odd number of bytes: the padding byte is there
        val (odd, _) = cut(src, "wav", 0.0, 0.000125)
        assertEquals("LIST", String(odd, 44 + 3 + 1, 4))
    }
}
