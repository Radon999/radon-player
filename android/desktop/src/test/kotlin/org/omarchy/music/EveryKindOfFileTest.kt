package org.omarchy.music

import java.awt.image.BufferedImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

/** (9.0.5, the owner's: "cutting and separating should be available for any file type… any type of file editing, writing")
 *  Every kind of song file: read, its tags, cover and lyrics written, and the music still there. Made with ffmpeg. */
class EveryKindOfFileTest {
    private fun run(vararg c: String): Pair<Int, String> = ProcessBuilder(*c).redirectErrorStream(true).start().let { p ->
        p.outputStream.close(); val t = p.inputStream.bufferedReader().readText(); p.waitFor() to t }
    private val ffmpeg = runCatching { run("ffmpeg", "-version").first == 0 }.getOrDefault(false)

    @Test fun eachIsReadAndWritten() {
        Assume.assumeTrue(ffmpeg)
        val dir = File(Harness.ctx.cacheDir, "every-kind").apply { deleteRecursively(); mkdirs() }
        val kinds = listOf("flac", "mp3", "m4a", "ogg", "opus", "aac", "wav", "aiff", "wma")
        val wrong = ArrayList<String>()
        val jpeg = java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB), "jpg", it) }.toByteArray()
        val changes = mapOf("title" to "Ünder the Tone", "artist" to "Made Up", "album" to "Tones", "genre" to "Test")
        for (k in kinds) {
            val f = File(dir, "tone.$k")
            val (code, said) = run("ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "sine=frequency=440:duration=3", "-ac", "2", f.path)
            if (code != 0) { wrong += "$k: ffmpeg can't make one here: ${said.take(80)}"; continue }
            fun check(what: String, ok: Boolean) { if (!ok) wrong += "$k: $what" }
            check("can't be cut", SongCut.KINDS.contains(k) || AudioTools.CUTS_ANY)
            check("tags not written", FileTags.write(Harness.ctx, f.path, changes))
            check("cover not written", FileTags.writeCover(Harness.ctx, f.path, jpeg))
            check("lyrics not written", LyricsTags.write(Harness.ctx, f.path, "la la\nla"))
            check("lyrics written over what is there", !LyricsTags.write(Harness.ctx, f.path, "other"))
            val got = FileTags.read(Harness.ctx, f.path).orEmpty()
            for ((t, v) in changes) check("$t is “${got[t]}”", got[t] == v)
            check("no cover", embeddedPicture(Harness.ctx, f.path)?.contentEquals(jpeg) == true)
            val t = Music.local.trackOf(f.path)
            check("listed as ${t?.title} / ${t?.artist}, ${t?.duration} s", t != null && t.title == "Ünder the Tone" && t.artist == "Made Up" && t.duration in 2.0..4.0)
            val (played, err) = run("ffmpeg", "-v", "error", "-xerror", "-i", f.path, "-map", "0:a", "-f", "null", "-")
            check("doesn't play any more: ${err.take(100)}", played == 0 && err.isBlank())
        }
        dir.deleteRecursively()
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test fun onlyAStreamCantBeCut() {
        Harness.ctx
        assertFalse(SongCutter.isStream(Track("f1", "file", "A", "B").copy(file = "/x/a.mp3")))
        assertTrue(SongCutter.isStream(Track("yt1", "ytm", "A", "B")))
    }
}
