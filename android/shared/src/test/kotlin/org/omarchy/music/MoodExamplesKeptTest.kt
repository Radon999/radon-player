package org.omarchy.music

import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.11, the owner's) Every mood example is kept for good: synced between the phone and the PC (both devices' kept,
 *  song by song), and in every backup, the ones moved to the base app and the creator's switch included. */
class MoodExamplesKeptTest {
    private val keys = listOf(MoodExampleRules.PREF, MoodExampleRules.MOVED, "mood_examples_creator")

    @Test fun examplesSync() {
        for (k in keys) assertTrue(k, SyncRules.prefSyncs(k))
        assertTrue(MoodExampleRules.PREF in SyncRules.LINE_SWITCHES)
        assertTrue(MoodExampleRules.MOVED in SyncRules.LINE_SWITCHES)
    }

    @Test fun examplesAreBackedUp() {
        val saved = BackupMerge.switchesToSave(keys.associateWith { "x" as Any })
        for (k in keys) assertTrue(k, "\"$k\"" in saved)
        val back = BackupMerge.switchesToRestore(saved, crossDevice = true)
        for (k in keys) assertTrue(k, k in back)
    }

    @Test fun aMovedExampleStaysYours() {
        // moving to the base app copies them; your own list keeps every one (so the face stays on each song)
        val mine = MoodExampleRules.add("", listOf(MoodExampleRules.Example("Song", "Artist", listOf("Sad"), true, at = 5)))
        val moved = MoodExampleRules.add("", MoodExampleRules.all(mine))
        assertTrue(MoodExampleRules.all(mine).size == 1 && MoodExampleRules.all(moved).size == 1)
    }
}

class MoodExamplesAnyCopyTest {
    private fun ex(title: String, had: List<String>, right: Boolean, should: List<String> = emptyList(), at: Long = 1) =
        MoodExampleRules.Example(title, "Masked Wolf", had, right, should, at)
    private fun MoodExampleRules.Lookup.of(title: String) = moods(Track("x", title = title, artist = "Masked Wolf", album = "Any album", duration = 132.0))

    /** (8.4.11, the owner's Astronaut in the Ocean) the clean copy's moods are the explicit copy's, and the other way round. */
    @Test fun cleanAndExplicitAreOneSong() {
        val m = MoodExampleRules.Lookup(listOf(ex("Astronaut in the Ocean (Clean)", listOf("Energetic", "Sad"), true)))
        org.junit.Assert.assertEquals(listOf("Energetic", "Sad"), m.of("Astronaut in the Ocean"))
        org.junit.Assert.assertEquals(listOf("Energetic", "Sad"), m.of("Astronaut in the Ocean [Explicit]"))
        org.junit.Assert.assertEquals(listOf("Energetic", "Sad"), m.of("Astronaut in the Ocean (Edited)"))
        // an acoustic version is a song of its own
        org.junit.Assert.assertEquals(null, m.of("Astronaut in the Ocean (Acoustic)"))
    }

    /** A wrong one gives the moods you set; the newest example of a song wins. */
    @Test fun wrongGivesWhatYouSetAndNewestWins() {
        val m = MoodExampleRules.Lookup(listOf(
            ex("Song", listOf("Happy"), false, listOf("Sad", "Calm"), at = 1),
            ex("Song (Clean)", listOf("Sad", "Calm"), false, listOf("Bittersweet", "Calm"), at = 2)))
        org.junit.Assert.assertEquals(listOf("Bittersweet", "Calm"), m.of("Song"))
    }
}

/** (8.4.12) A long sync says how long it took and where the time went. */
class SyncTookTest {
    @Test fun saysWhereTheTimeWent() {
        org.junit.Assert.assertEquals("took 6 min 10 s: 4.1 MB sent, the PC worked 5 min of it", SyncRules.tookText(370_000, 4_100_000, 300_000))
        org.junit.Assert.assertEquals("took 45 s: 800 KB sent", SyncRules.tookText(45_000, 800_000, -1))
        org.junit.Assert.assertEquals("the PC worked 2 min on it", SyncRules.tookText(120_000, -1, -1))
    }
}

/** (8.4.12) A sync says each step: looking for the other device, found it, waiting for it, done. */
class SyncStepsTest {
    @Test fun saysEachStep() {
        org.junit.Assert.assertTrue(SyncRules.stepLooking("Desktop").startsWith("Looking for Desktop"))
        org.junit.Assert.assertEquals("Connected to Desktop: sending this phone's side (2.5 MB)…", SyncRules.stepSending("Desktop", 2_500_000))
        org.junit.Assert.assertTrue(SyncRules.stepWorking("Desktop").startsWith("Connected to Desktop"))
        org.junit.Assert.assertTrue(SyncRules.stepPcWorking("Pixel").startsWith("Connected to Pixel"))
    }

    // (8.4.16, the owner's: the PC said it had found the phone while the phone said it was searching) once the phone's side
    // is in, both say "Connected to", and both say the PC's step, from the same numbers
    @Test fun bothSidesSayTheSameStep() {
        val pc = SyncRules.stepPcAt("Pixel", "tags and covers", 80_000, 200_000)
        val phone = SyncRules.stepPcSays("Desktop", "tags and covers", 80_000, 200_000)
        org.junit.Assert.assertEquals("Connected to Pixel: putting the two sides together. Now: tags and covers (1 min 20 s), 3 min 20 s in all…", pc)
        org.junit.Assert.assertEquals("Connected to Desktop: it's putting the two sides together. Now: tags and covers (1 min 20 s), 3 min 20 s in all…", phone)
        org.junit.Assert.assertEquals("the first seconds: no step said", SyncRules.stepWorking("Desktop"), SyncRules.stepPcSays("Desktop", "the PC's files", 2000, 3000))
        org.junit.Assert.assertEquals("an older PC says no step", SyncRules.stepWorking("Desktop"), SyncRules.stepPcSays("Desktop", "", 0, 90_000))
    }

    // (8.4.16, the owner's: "how long should a sync take? give me a time so I know when to cancel") past 5 minutes it says so
    @Test fun tooLongSaysToCancel() {
        org.junit.Assert.assertFalse(SyncRules.stepPcSays("Desktop", "the PC's moods", 60_000, 4 * 60_000).contains("Cancel"))
        org.junit.Assert.assertTrue(SyncRules.stepPcSays("Desktop", "the PC's moods", 60_000, 5 * 60_000).contains("Cancel, then copy Settings › Problems"))
        org.junit.Assert.assertTrue(SyncRules.stepPcAt("Pixel", "the PC's moods", 60_000, 6 * 60_000).contains("Cancel"))
    }
}
