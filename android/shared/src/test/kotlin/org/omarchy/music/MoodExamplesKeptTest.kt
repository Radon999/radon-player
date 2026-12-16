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
