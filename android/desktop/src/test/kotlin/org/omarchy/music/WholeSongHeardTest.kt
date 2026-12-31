package org.omarchy.music

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

/** (The owner's, 29 Dec 2026) A song is always heard whole for its moods, whichever scan it is, never a part of it. A real
 *  file (ffmpeg) that is very quiet for 100 seconds and loud only for its last 40: a minute of its middle has none of that. */
class WholeSongHeardTest {
    private fun ffmpeg(vararg c: String) = runCatching { ProcessBuilder("ffmpeg", *c).redirectErrorStream(true).start().let { p ->
        p.outputStream.close(); p.inputStream.readBytes(); p.waitFor() == 0 } }.getOrDefault(false)

    @Test fun theSoundCheckHearsItToItsEnd() {
        Assume.assumeTrue(ffmpeg("-version"))
        Harness.foldersRead()
        val dir = File(Harness.ctx.filesDir, "whole-song").apply { deleteRecursively(); mkdirs() }
        try {
            val f = File(dir, "loud-end.flac")
            assertTrue(ffmpeg("-y", "-v", "error", "-f", "lavfi", "-i",
                "aevalsrc='if(lt(t,100),0.01*sin(2*PI*200*t),0.6*sin(2*PI*2000*t))':s=44100:d=140", f.path))
            val t = Track("whole-song-file", "file", "Loud End", "Whole Band", "Whole Album", 140.0, file = f.path)
            val s = Moods.soundOrHear(t)
            assertNotNull("it was heard", s); s!!
            assertTrue("its loud end is heard: ${s.loud} dB", s.loud > -20)
            assertTrue("and most of it is quiet: ${s.most} dB", s.most < -35)
            assertTrue("part by part", s.parts && s.sections >= 2)
            assertEquals("heard once, then known", s, Moods.soundOrHear(t))
        } finally { dir.deleteRecursively() }
    }
}
