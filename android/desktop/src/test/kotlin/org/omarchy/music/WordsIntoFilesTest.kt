package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File

/** (9.1.3, the owner's) What the words say, read on the other device, written into the files here; and the song in the
 *  player, which was left out in silence every time, said and written once it's out of the player. Real files (ffmpeg). */
class WordsIntoFilesTest {
    private fun ffmpeg(vararg c: String) = runCatching { ProcessBuilder("ffmpeg", *c).redirectErrorStream(true).start().let { p ->
        p.outputStream.close(); p.inputStream.readBytes(); p.waitFor() == 0 } }.getOrDefault(false)
    private fun tags(t: Track) = File(t.file!!).inputStream().use { MoodTag.readTags(it, setOf(MoodTag.MOOD, MoodTag.MOOD_LYRICS)) }.orEmpty()

    @Test fun theyGoInAndTheOneInThePlayerGoesInAfter() {
        Assume.assumeTrue(ffmpeg("-version"))
        Harness.foldersRead()
        val dir = File(Harness.ctx.filesDir, "words-into-files").apply { deleteRecursively(); mkdirs() }
        val songs = listOf("flac", "mp3", "flac").mapIndexed { i, k ->
            val f = File(dir, "words-$i.$k")
            assertTrue(ffmpeg("-y", "-v", "error", "-f", "lavfi", "-i", "sine=frequency=${300 + i * 100}:duration=3", "-ac", "2", f.path))
            Track("words-file-$i", "file", "Worded $i", "Worded Band $i", "Worded Album $i", 3.0, file = f.path)
        }
        val reading = LyricsReading(mood = "Happy", confidence = 0.8, by = "words").tag()
        val files = Music.local.files; val free = Moods.FREE_MS
        try {
            Moods.FREE_MS = 200L
            Harness.ui { Music.local.files = files + songs; Music.musicVersion++; Music.queue = listOf(songs[0]); Music.index = 0; PlaybackCore.loadedFor = songs[0].id }
            // brought from the other device (as a backup's are): in the app, not in the files
            val before = Moods.counts().wordsToWrite
            Moods.restoreLater(JSON.encodeToString(kotlinx.serialization.builtins.ListSerializer(MoodBackupSong.serializer()),
                songs.map { MoodBackupSong(it.title, it.artist, it.album, it.duration, listOf("Happy", "Energetic"), 0.9, lyrics = reading) }))
            Moods.auto()
            Harness.until("the readings are in the app") { Moods.counts().wordsToWrite == before + 3 && Moods.looking == null }
            assertTrue(songs.all { tags(it).isEmpty() })

            // the moods: two at once, the paused song in the player not yet
            Harness.until("nothing else is going") { !Moods.writing }
            Harness.ui { Moods.writeFiles(scannedOnly = true) }
            Harness.until("the moods are written") { !Moods.writing && songs.drop(1).all { tags(it)[MoodTag.MOOD] == "Happy;Energetic" } }
            assertEquals("the one in the player is left alone", null, tags(songs[0])[MoodTag.MOOD])
            // the words
            Harness.ui { Moods.writeWordsRead() }
            Harness.until("the words are written") { !Moods.writing && songs.drop(1).all { tags(it)[MoodTag.MOOD_LYRICS] == reading } }
            assertTrue("the one in the player is left alone", tags(songs[0]).isEmpty())
            assertEquals(before + 1, Moods.counts().wordsToWrite)
            // it's out of the player: both go in by themselves, and its moods stay what they were
            Harness.ui { Music.queue = emptyList(); Music.index = -1; PlaybackCore.loadedFor = null }
            Harness.until("the last one's are written") { tags(songs[0]) == mapOf(MoodTag.MOOD to "Happy;Energetic", MoodTag.MOOD_LYRICS to reading) }
            Harness.until("counted") { Moods.counts().wordsToWrite == before }
            for (t in songs) {
                assertEquals(listOf("Happy", "Energetic"), Moods.shownList().first { it.first == t.file }.second.moods)
                assertTrue("${t.title} still plays", ffmpeg("-v", "error", "-xerror", "-i", t.file!!, "-map", "0:a", "-f", "null", "-"))
            }
        } finally {
            Moods.FREE_MS = free
            Harness.ui { Music.queue = emptyList(); Music.index = -1; PlaybackCore.loadedFor = null; Music.local.files = files; Music.musicVersion++ }
            dir.deleteRecursively()
        }
    }
}
