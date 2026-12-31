package org.omarchy.music

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.MoodExampleWarnRules as R
import org.omarchy.music.ui.FavShown
import org.omarchy.music.ui.MoodExampleWarnRow
import org.omarchy.music.ui.Ui

/** (9.1.6, the owner's) In the app itself: the warning that more than 50 of your songs aren't a mood example yet. */
class MoodExampleWarnAppTest {
    @Test fun pastFiftySongsWithoutAnExampleANotificationSaysSo() {
        Harness.ctx
        val files = Music.local.files; val had = Prefs.text(MoodExampleRules.PREF)
        val songs = Harness.files("warn", 52).map { it.copy(album = "Warn Album", duration = 200.0) }
        fun have(n: Int) = Harness.ui { Music.local.files = songs.take(n); Music.musicVersion++ }
        fun examples(l: List<Track>) = Harness.ui {
            Prefs.setText(MoodExampleRules.PREF, l.joinToString("\n") { MoodExampleRules.line(MoodExampleRules.of(it, listOf("Calm"), true, at = 5)) })
            MoodExamples.touched()
        }
        try {
            have(51); SongNotes.take()
            assertFalse("off until it's turned on", MoodExampleWarn.on)
            assertFalse(MoodExampleWarn.check())
            assertEquals(emptyList<Pair<String, String>>(), SongNotes.take())

            have(50)
            Harness.ui { MoodExampleWarn.set(true) }
            assertEquals(50, MoodExampleWarn.songs().size)
            assertFalse("fifty is fine", MoodExampleWarn.check("2027-01-02"))
            Thread.sleep(300); assertEquals(emptyList<Pair<String, String>>(), SongNotes.take())

            have(51)
            assertTrue("one more: said", MoodExampleWarn.check("2027-01-02"))
            assertEquals(listOf(R.note(51)), SongNotes.take())
            assertFalse("once a day", MoodExampleWarn.check("2027-01-02"))
            assertTrue("and again the next", MoodExampleWarn.check("2027-01-03"))

            picture("on")
            // two get their example: under fifty again, and going over once more is said at once
            examples(songs.take(2))
            assertEquals(49, MoodExampleWarn.songs().size)
            assertFalse(MoodExampleWarn.check("2027-01-03"))
            examples(songs.take(1)); have(52)
            SongNotes.take()
            assertTrue(MoodExampleWarn.check("2027-01-03"))
            assertEquals(listOf(R.note(51)), SongNotes.take())
            // the same songs as Show › Not a mood example yet lists in My music
            FavShown.set("warn-test", FavShownRules.NO_EXAMPLE)
            assertEquals(Harness.ui { FavShown.only("warn-test", Music.mySongs() + StreamLibrary.songs()) }.map { it.id }.toSet(),
                MoodExampleWarn.songs().map { it.id }.toSet())

            Harness.ui { MoodExampleWarn.set(false) }
            assertFalse(MoodExampleWarn.check("2027-01-09"))
            picture("off")
            // turned on with too many already: said straight away
            SongNotes.take()
            Harness.ui { MoodExampleWarn.set(true) }
            Harness.until("said as it's turned on") { SongNotes.take().any { it == R.note(51) } }
        } finally {
            FavShown.set("warn-test", FavShownRules.ALL)
            Prefs.setText(MoodExampleRules.PREF, had)
            Harness.ui { MoodExampleWarn.set(false); MoodExamples.touched(); Music.local.files = files; Music.musicVersion++ }
        }
    }

    /** How the row looks (kept for the checks: build/shown-example-warning-*.png). */
    private fun picture(name: String) {
        val scene = Harness.ui { androidx.compose.ui.ImageComposeScene(900, 220) { MoodExampleWarnRow(Ui()) } }
        try {
            Harness.ui { scene.render(0) }; Thread.sleep(700)
            val img = Harness.ui { scene.render(700_000_000); scene.render(1_400_000_000) }
            File("build").mkdirs(); File("build/shown-example-warning-$name.png").writeBytes(img.encodeToData()!!.bytes)
        } finally { Harness.ui { scene.close() } }
    }
}
