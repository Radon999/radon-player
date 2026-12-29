package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** (9.1.11) The AI key is moved out of the switches' file into one of its own, which no backup takes. (made-up keys) */
class SignInsApartTest {
    private val dir = java.nio.file.Files.createTempDirectory("radon-signins").toFile()
    private val ctx = Ctx(dir, File(dir, "cache"))
    private fun main() = PrefsStore(ctx, "radon-2")
    private fun own() = PrefsStore(ctx, SignInFiles.PREFS)

    @Test fun theKeyFromBeforeIsMovedAndNothingIsLost() {
        main().apply { put(Moods.AI_KEY, "made-up-key"); put("crossfade", true); put("deezer_cookie", "made-up-arl"); put("dl_quality", "flac16") }
        val all = Prefs.open(main(), own())
        assertEquals(mapOf(Moods.AI_KEY to "made-up-key", "crossfade" to true, "deezer_cookie" to "made-up-arl", "dl_quality" to "flac16"), all)
        assertFalse("not with the switches any more", File(dir, "radon-2.json").readText().contains("made-up"))
        assertEquals("the switches stay where they were", mapOf("crossfade" to true, "dl_quality" to "flac16"), main().load())
        assertEquals(setOf(Moods.AI_KEY, "deezer_cookie"), own().load().keys)
        assertEquals("and the same at the next start", all, Prefs.open(main(), own()))
    }

    @Test fun theOneInItsOwnFileIsTheOneUsed() {
        own().put(Moods.AI_KEY, "made-up-new"); main().put(Moods.AI_KEY, "made-up-old")
        assertEquals("made-up-new", Prefs.open(main(), own())[Moods.AI_KEY])
        assertTrue(main().load().isEmpty())
    }

    @Test fun aKeyThatCouldntBeWrittenStaysWhereItWas() {
        main().put(Moods.AI_KEY, "made-up-key")
        File(dir, "${SignInFiles.PREFS}.json").mkdirs(); File(dir, "${SignInFiles.PREFS}.json/in-the-way").writeText("x")
        assertEquals("made-up-key", Prefs.open(main(), own())[Moods.AI_KEY])
        assertEquals("made-up-key", main().load()[Moods.AI_KEY])
    }

    @Test fun noBackupHasIt() {
        val text = BackupMerge.switchesToSave(mapOf(Moods.AI_KEY to "made-up-key", "crossfade" to true))
        assertFalse("made-up-key" in text); assertTrue("crossfade" in text)
        assertTrue("${SignInFiles.PREFS}.json" in SyncRules.NOT_FILES); assertFalse("${SignInFiles.PREFS}.json" in Backup.HELD)
    }
}
