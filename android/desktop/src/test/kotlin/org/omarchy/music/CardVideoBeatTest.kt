package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.omarchy.music.ui.*
import kotlin.math.abs

/** (The owner's, 30 Dec 2026) A lyrics card's video as it comes out, on this computer: 60 pictures a second, and its bars jump
 *  when the beat is heard. The video is read back with ffmpeg: its sound, and how bright its foot is at each picture. */
class CardVideoBeatTest {
    private fun read(vararg c: String): ByteArray = ProcessBuilder(*c).redirectError(ProcessBuilder.Redirect.DISCARD).start().let { p -> p.outputStream.close(); p.inputStream.readBytes() }

    @Test fun theBarsJumpWithTheBeat() {
        Harness.ctx
        val dir = kotlin.io.path.createTempDirectory("cardbeat").toFile(); val wav = java.io.File(dir, "beat.flac")
        val made = runCatching { ProcessBuilder("ffmpeg", "-nostdin", "-v", "error", "-y", "-f", "lavfi", "-i",
            "aevalsrc='0.8*sin(2*PI*90*t)*exp(-12*mod(t,0.5))*gte(t,0.5)+0.004*sin(2*PI*600*t)':d=12:s=44100", wav.path).inheritIO().start().waitFor() == 0 }.getOrDefault(false)
        Assume.assumeTrue("ffmpeg makes the song and reads the video", made)
        val now = Prefs.text(Vis.NOW); val dual = Prefs.on(Vis.NOW_DUAL)
        try {
            Prefs.set(Vis.NOW_DUAL, false); Prefs.setText(Vis.NOW, Vis.BOTTOM_STYLES.map { it.first }.let { all -> if ("bars" in all) "bars" else all.first { Vis.isBottomStyle(it) && it != "off" } })
            val song = Track("test-cardbeat", "ytm", "A made-up song", "Nobody", file = wav.path); val secs = 8.0; val start = 1.25
            val began = System.nanoTime()
            val f = movingCard(null, secs, { fps -> clipLevels(wav.path, start, secs, fps) }) { l -> lyricsCard(listOf("Made-up words"), song, null, false, l, visualizer = true) }!!
            assertEquals(60, f.fps)
            val mp4 = makeClip(lyricsCard(listOf("Made-up words"), song, null, false), null, wav.path, start, secs, "beat test", f)
            println("CARD VIDEO: ${secs.toInt()} s made in %.1f s, ${mp4.length() / 1024} KB".format((System.nanoTime() - began) / 1e9))
            val w = 36; val h = 64
            val pics = read("ffmpeg", "-nostdin", "-v", "error", "-i", mp4.path, "-vf", "scale=$w:$h", "-pix_fmt", "gray", "-f", "rawvideo", "-")
            val n = pics.size / (w * h); assertTrue("all its pictures: $n", abs(n - 480) <= 2)
            val foot = FloatArray(n) { i -> var s = 0L; for (y in h * 3 / 4 until h) for (x in 0 until w) s += pics[(i * h + y) * w + x].toInt() and 0xFF; s.toFloat() }
            val rate = 8000; val pcm = read("ffmpeg", "-nostdin", "-v", "error", "-i", mp4.path, "-ac", "1", "-ar", "$rate", "-f", "s16le", "-")
            val loud = FloatArray(pcm.size / 2 / 16) { i -> (0 until 16).maxOf { k -> val at = 2 * (i * 16 + k); abs(((pcm[at + 1].toInt() shl 8) or (pcm[at].toInt() and 0xFF))) }.toFloat() }   // 500 a second
            /** When it passes half of its rise near a beat. */
            fun rise(x: FloatArray, per: Double, at: Double): Double { val a = ((at - 0.12) * per).toInt(); val b = ((at + 0.2) * per).toInt(); val p = (a until b).map { x[it] }; val half = (p.min() + p.max()) / 2
                val low = p.indices.minByOrNull { if (it < p.size / 2) p[it] else Float.MAX_VALUE }!!; return (a + (low until p.size).first { p[it] > half }) / per }
            val apart = (2..13).map { 0.5 * it - 0.25 }.map { b -> (rise(foot, 60.0, b) - rise(loud, 500.0, b)) * 1000 }
            println("CARD VIDEO: the bars after the beat, ms: ${apart.map { it.toInt() }}")
            assertTrue("with the beat: ${apart.map { it.toInt() }} ms", abs(apart.average()) < 30 && apart.all { abs(it) < 45 })
            assertTrue("and no later at the end than at the start", abs(apart.takeLast(3).average() - apart.take(3).average()) < 15)
            // Made for Facebook (9.2.2): 30 a second, on the beat too, and no bigger jumps than its sixty with half left out, as they do
            val g = movingCard(null, secs, { fps -> clipLevels(wav.path, start, secs, fps) }, shared = true) { l -> lyricsCard(listOf("Made-up words"), song, null, false, l, visualizer = true) }!!
            assertEquals(30, g.fps)
            val them = makeClip(lyricsCard(listOf("Made-up words"), song, null, false), null, wav.path, start, secs, "beat test shared", g)
            val times = String(read("ffmpeg", "-nostdin", "-v", "error", "-i", them.path, "-an", "-f", "framecrc", "-")).lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(",")[2].trim().toLong() }
            assertTrue("240 pictures, evenly apart: ${times.size}", abs(times.size - 240) <= 1 && times.zipWithNext { a, b -> b - a }.distinct().size == 1)
            val pics2 = read("ffmpeg", "-nostdin", "-v", "error", "-i", them.path, "-vf", "scale=$w:$h", "-pix_fmt", "gray", "-f", "rawvideo", "-"); val n2 = pics2.size / (w * h)
            val foot2 = FloatArray(n2) { i -> var s = 0L; for (y in h * 3 / 4 until h) for (x in 0 until w) s += pics2[(i * h + y) * w + x].toInt() and 0xFF; s.toFloat() }
            val apart2 = (2..13).map { 0.5 * it - 0.25 }.map { b -> (rise(foot2, 30.0, b) - rise(loud, 500.0, b)) * 1000 }
            fun most(x: List<Float>) = x.zipWithNext { a, b -> abs(b - a) }.sorted().takeLast(12).average()
            val dropped = most(foot.filterIndexed { i, _ -> i % 2 == 0 }); val blended = most(foot2.toList())
            println("CARD VIDEO FOR FACEBOOK: after the beat, ms: ${apart2.map { it.toInt() }}; the biggest jumps $blended, with half left out $dropped, ${them.length() / 1024} KB")
            assertTrue("with the beat: ${apart2.map { it.toInt() }} ms", abs(apart2.average()) < 35 && apart2.all { abs(it) < 60 })
            assertTrue("smoother: $blended and $dropped", blended < dropped)
        } finally { Prefs.setText(Vis.NOW, now); Prefs.set(Vis.NOW_DUAL, dual); dir.deleteRecursively() }
    }
}
