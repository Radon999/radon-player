package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File

/** (The owner's, 30 Dec 2026) The new mood scan on real files: a song heard before it is heard once more by Scan moods, with
 *  nothing reset and its words' reading kept; one with an example is left alone; and what the main device isn't sure of is
 *  in Check these on the device that follows it. */
class NewMoodScanTest {
    private fun ffmpeg(vararg c: String) = runCatching { ProcessBuilder("ffmpeg", *c).redirectErrorStream(true).start().let { p ->
        p.outputStream.close(); p.inputStream.readBytes(); p.waitFor() == 0 } }.getOrDefault(false)
    private fun made(dir: File, n: Int): List<Track> = (0 until n).map { i ->
        val f = File(dir, "new-scan-$i.flac")
        assertTrue(ffmpeg("-y", "-v", "error", "-f", "lavfi", "-i", "sine=frequency=${200 + i * 90}:beep_factor=4:duration=24", "-ac", "2", "-ar", "44100", f.path))
        Track("new-scan-$i", "file", "Heard Once $i", "New Scan Band $i", "Scan Album $i", 24.0, file = f.path)
    }
    private val reading = LyricsReading(mood = "Sad", confidence = 0.9, by = "ai", valence = -0.7, energy = 0.2, scores = mapOf("Sad" to 0.9)).tag()
    private fun sent(t: Track, unsure: String = "") = MoodBackupSong(t.title, t.artist, t.album, t.duration, listOf("Happy", "Energetic"), 0.4, full = true,
        sound = SoundFeatures(loud = -12.0, range = 6.0, bpm = 100.0, beat = 0.3, bright = 1500.0, onsets = 2.0), lyrics = reading, unsure = unsure)
    private fun text(l: List<MoodBackupSong>) = JSON.encodeToString(kotlinx.serialization.builtins.ListSerializer(MoodBackupSong.serializer()), l)
    private fun kept(t: Track) = JSON.decodeFromString(kotlinx.serialization.builtins.ListSerializer(MoodBackupSong.serializer()), Moods.backup(true)).first { it.title == t.title }

    @Test fun songsHeardBeforeAreHeardOnceMoreAndNothingElse() {
        Assume.assumeTrue(ffmpeg("-version"))
        Harness.foldersRead()
        val dir = File(Harness.ctx.filesDir, "new-mood-scan").apply { deleteRecursively(); mkdirs() }
        val songs = made(dir, 3); val files = Music.local.files; val had = Prefs.text(MoodExampleRules.PREF)
        try {
            Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.line(MoodExampleRules.of(songs[2], listOf("Calm"), true, at = 30)))
            Harness.ui { Music.local.files = songs; MoodExamples.touched(); Music.musicVersion++ }
            Moods.restoreLater(text(songs.map { sent(it) }))
            Moods.auto()
            Harness.until("the older scan's are in the app") { kept(songs[0]).lyrics == reading && kept(songs[1]).lyrics == reading && Moods.looking == null }
            assertEquals("", kept(songs[0]).sound!!.ear)
            assertEquals("the two without an example", 2, Moods.toHearAgain())
            assertEquals(2, Moods.scanLeft().first)
            Harness.until("nothing else is going") { !Moods.writing && !Moods.busy }
            Harness.ui { Moods.scan() }
            Harness.until("both are heard again") { Moods.reading == null && !Moods.busy && songs.take(2).all { kept(it).sound?.ear?.isNotEmpty() == true } }
            for (t in songs.take(2)) {
                val k = kept(t)
                assertEquals("its words' reading is kept", reading, k.lyrics)
                assertEquals(SongEar.NAMES.size, EarCode.read(k.sound!!.ear)!!.size)
                assertEquals("${k.moods}", 1, k.moods.count { it in MoodRules.AXIS })
                assertTrue(Moods.byModel(t))
                assertEquals(k.moods.joinToString(";"), File(t.file!!).inputStream().use { MoodTag.readTags(it, setOf(MoodTag.MOOD)) }.orEmpty()[MoodTag.MOOD])
            }
            assertEquals("the example is left alone", listOf("Calm"), kept(songs[2]).moods)
            assertEquals("", kept(songs[2]).sound!!.ear)
            assertEquals(0, Moods.toHearAgain()); assertEquals(0, Moods.scanLeft().first); assertFalse(Moods.rescanDue())
        } finally {
            Moods.stop(); Harness.until("stopped") { !Moods.busy }
            Prefs.setText(MoodExampleRules.PREF, had)
            Harness.ui { Music.local.files = files; MoodExamples.touched(); Music.musicVersion++ }
            dir.deleteRecursively()
        }
    }

    @Test fun whatTheMainDeviceIsntSureOfIsInCheckTheseHereToo() {
        val songs = Harness.files("newscan-follow", 3).map { it.copy(album = "Follow Album", duration = 200.0) }
        val files = Music.local.files; val had = Prefs.text(MoodExampleRules.PREF)
        val hadOn = Prefs.on(MoodMatch.ON); val hadMain = Prefs.text(MoodMatch.MAIN, "pc")
        fun list() = Moods.checkThese().filter { it.first.album == "Follow Album" }
        try {
            Harness.ui { Music.local.files = files + songs; Music.musicVersion++ }
            Prefs.set(MoodMatch.ON, true); Prefs.setText(MoodMatch.MAIN, "phone")   // the other device leads
            val before = Moods.toHearAgain()
            Moods.takeMain(listOf(songs[0].file!! to sent(songs[0], "not sure if it is Calm or Groovy"), songs[1].file!! to sent(songs[1]),
                songs[2].file!! to sent(songs[2], "not sure whether it is Sad").copy(sure = 0.2)))
            Harness.until("the two it isn't sure of, the least sure first") { list().map { it.first.title } == listOf(songs[2].title, songs[0].title) }
            assertEquals("not sure if it is Calm or Groovy", Moods.doubtWhy(list()[1].second))
            assertEquals("nothing is heard again here", before, Moods.toHearAgain())
            // Looks right: an example, and off the list
            Harness.ui { MoodExamples.markRight(listOf(songs[2])) }
            Harness.until("off the list") { list().map { it.first.title } == listOf(songs[0].title) }
            assertEquals(listOf("Happy", "Energetic"), MoodExamples.moodsOf(songs[2]))
        } finally {
            Prefs.set(MoodMatch.ON, hadOn); Prefs.setText(MoodMatch.MAIN, hadMain); Prefs.setText(MoodExampleRules.PREF, had)
            Harness.ui { Music.local.files = files; MoodExamples.touched(); Music.musicVersion++ }
        }
    }
}
