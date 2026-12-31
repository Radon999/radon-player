package org.omarchy.music

import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tags in the files the tag library has no way into: Opus and AAC. The sound is made up: any bytes will do. */
class MoreTagsTest {
    private fun le(v: Int) = ByteArray(4) { (v shr (8 * it)).toByte() }
    private fun page(seq: Int, flags: Int, body: ByteArray, serial: Int = 77): ByteArray {
        require(body.size < 255)
        val p = "OggS".toByteArray() + byteArrayOf(0, flags.toByte()) + ByteArray(8) { if (it == 0) seq.toByte() else 0 } + le(serial) + le(seq) + ByteArray(4) + byteArrayOf(1, body.size.toByte()) + body
        le(OggOpus.crc(p)).copyInto(p, 22)
        return p
    }
    private fun sound(i: Int) = ByteArray(200) { (it * 3 + i).toByte() }
    private fun opus(): File {
        val head = "OpusHead".toByteArray() + byteArrayOf(1, 2, 0, 0, -128, -69, 0, 0, 0, 0, 0)
        val tags = "OpusTags".toByteArray() + le(3) + "abc".toByteArray() + le(2) + "TITLE=Old".let { le(it.length) + it.toByteArray() } + "MINE=kept".let { le(it.length) + it.toByteArray() }
        return File.createTempFile("more-tags", ".opus").apply { deleteOnExit()
            writeBytes(page(0, 2, head) + page(1, 0, tags) + page(2, 0, sound(1)) + page(3, 0, sound(2)) + page(4, 4, sound(3))) }
    }
    /** Every page: its number, whether its sum is right, and its body. */
    private fun pages(f: File): List<Triple<Int, Boolean, ByteArray>> {
        val b = f.readBytes(); var i = 0; val out = ArrayList<Triple<Int, Boolean, ByteArray>>()
        fun int(at: Int) = (0 until 4).sumOf { (b[at + it].toInt() and 255) shl (8 * it) }
        while (i < b.size) {
            val n = b[i + 26].toInt() and 255; val len = (0 until n).sumOf { b[i + 27 + it].toInt() and 255 }
            val all = b.copyOfRange(i, i + 27 + n + len); val sum = int(i + 22); for (k in 22 until 26) all[k] = 0
            out += Triple(int(i + 18), OggOpus.crc(all) == sum, b.copyOfRange(i + 27 + n, i + 27 + n + len)); i += all.size
        }
        return out
    }
    private val changes = mapOf("title" to "Ünï “t”", "artist" to "A One, B Two", "albumartist" to "AA", "album" to "Alb", "tracknumber" to "3", "date" to "2020",
        "genre" to "Pop", "mood" to "Happy;Chill", "MOOD_LYRICS" to "Sad")

    @Test fun anOpusFilesTagsOverAsManyPagesAsTheyNeed() {
        val f = opus(); val pic = ByteArray(200_000) { (it % 251).toByte() }.also { it[0] = -1; it[1] = 0xD8.toByte() }
        assertTrue(MoreTags.has(f)); assertEquals("Old", MoreTags.read(f)!!["title"])
        val words = "la la la\n".repeat(20_000).trim()
        assertTrue(MoreTags.write(f, changes + ("lyrics" to words), pic))
        val r = MoreTags.read(f)!!
        for ((k, v) in changes) if (k != "MOOD_LYRICS") assertEquals(k, v, r[k])
        assertEquals(words, r["lyrics"]); assertArrayEquals(pic, MoreTags.picture(f))
        assertTrue("a tag that isn't the app's stays", String(f.readBytes(), Charsets.ISO_8859_1).contains("MINE=kept"))
        val p = pages(f)
        assertEquals("numbered one after another", p.indices.toList(), p.map { it.first }); assertTrue(p.all { it.second })
        assertEquals("the sound as it was", (1..3).map { sound(it).toList() }, p.takeLast(3).map { it.third.toList() })
        // …and shorter again: a tag taken off, the picture left alone
        MoreTags.write(f, mapOf("lyrics" to "", "genre" to ""))
        assertEquals("", MoreTags.read(f)!!["genre"]); assertEquals("Alb", MoreTags.read(f)!!["album"]); assertArrayEquals(pic, MoreTags.picture(f))
        MoreTags.write(f, emptyMap(), ByteArray(0)); assertNull(MoreTags.picture(f))
        assertEquals(5, pages(f).size)
    }

    @Test fun anAacFilesTagsStandInFrontOfItsSound() {
        val sound = ByteArrayOutputStream().apply { repeat(5) { write(byteArrayOf(-1, -15)); write(sound(it)) } }.toByteArray()
        val f = File.createTempFile("more-tags", ".aac").apply { deleteOnExit(); writeBytes(sound) }
        assertTrue(MoreTags.has(f)); assertEquals("", MoreTags.read(f)!!["title"]); assertNull(MoreTags.picture(f))
        val pic = byteArrayOf(-1, -40, 1, 2, 3)
        assertTrue(MoreTags.write(f, changes + ("lyrics" to "one\ntwo"), pic))
        val r = MoreTags.read(f)!!
        for ((k, v) in changes) if (k != "MOOD_LYRICS") assertEquals(k, v, r[k])
        assertEquals("one\ntwo", r["lyrics"]); assertArrayEquals(pic, MoreTags.picture(f))
        assertArrayEquals("the sound as it was", sound, f.readBytes().takeLast(sound.size).toByteArray())
        MoreTags.write(f, mapOf("title" to "")); assertEquals("", MoreTags.read(f)!!["title"]); assertEquals("Alb", MoreTags.read(f)!!["album"])
    }

    @Test fun anyOtherFileIsLeftAlone() {
        val f = File.createTempFile("more-tags", ".mp3").apply { deleteOnExit(); writeBytes(ByteArray(400) { 7 }) }
        assertFalse(MoreTags.has(f)); assertNull(MoreTags.read(f)); assertFalse(MoreTags.write(f, changes))
        assertArrayEquals(ByteArray(400) { 7 }, f.readBytes())
    }
}
