package org.omarchy.music

import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner's rule: whatever goes across in a Sync and is kept in a file is in a backup too. */
class BackupHoldsTest {
    @Test fun everyFileASyncMergesIsInABackup() {
        val synced = SyncRules.FILES + SyncRules.SONG_FILES + listOf(SyncRules.STATE, SyncRules.SWITCHES, SyncRules.MOODS, "listen-log.jsonl", "tag-changes.json")
        val missing = synced.filter { it !in Backup.HELD }
        assertTrue("synced but not backed up: $missing", missing.isEmpty())
    }
    @Test fun whatSyncCarriesInsideTheSettingsIsInABackup() {
        // stat_hides and damaged_left are files of their own on the device
        assertTrue("stat-hides.json" in Backup.HELD); assertTrue("damaged-left-out.json" in Backup.HELD)
    }
}
