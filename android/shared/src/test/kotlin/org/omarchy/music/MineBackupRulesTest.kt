package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class MineBackupRulesTest {
    @Test fun keepsWhatWasRemovedAndReadsItBack() {
        val s = MineBackupRules.keep("", listOf(MineBackupRules.Mine("close to gold|kflay", "/m/a.flac", picked = "Friendship"),
            MineBackupRules.Mine("x|y", "", soft = "Happy;Party"), MineBackupRules.Mine("z|w", "/m/z.mp3")))
        val back = MineBackupRules.parse(s)
        assertEquals(2, back.size)
        assertEquals("Friendship", back[0].picked)
        assertEquals("Happy;Party", back[1].soft)
    }

    @Test fun anEmptyRemovalKeepsTheOldBackup() {
        val old = MineBackupRules.keep("", listOf(MineBackupRules.Mine("a|b", picked = "Sad")))
        assertEquals(old, MineBackupRules.keep(old, emptyList()))
        val newer = MineBackupRules.keep(old, listOf(MineBackupRules.Mine("c|d", soft = "Calm")))
        assertEquals(listOf("c|d"), MineBackupRules.parse(newer).map { it.song })
    }

    @Test fun junkReadsAsNothing() {
        assertEquals(0, MineBackupRules.parse("not json").size)
        assertEquals(0, MineBackupRules.parse("").size)
    }
}
