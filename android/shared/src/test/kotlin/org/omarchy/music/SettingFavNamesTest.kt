package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** A setting starred under a name it had once stays starred under the one it has now. */
class SettingFavNamesTest {
    @Test fun oldNamesAreRead() {
        for (n in listOf("Transfer scenes and effects", "Transfer scenes", "Transfer presets, looks, themes and layouts", "Transfer presets, looks, themes, layouts and effects"))
            assertEquals("Personalization transfer", SettingFavRules.nowCalled(n))
        assertEquals("Multiple queues", SettingFavRules.nowCalled("Queues"))
        assertEquals("Look", SettingFavRules.nowCalled("Look"))
    }
    @Test fun theirInfoIsThere() {
        for (n in listOf("Personalization transfer", "Look's own effects", "Effects", "Scenes from the cover", "Look"))
            assertNotNull(n, SettingInfo.of(n, true))
    }
}
