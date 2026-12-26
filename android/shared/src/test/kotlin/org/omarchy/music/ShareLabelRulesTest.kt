package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareLabelRulesTest {
    @Test fun aSceneOrAPresetIsNamedWithWhoseItIs() {
        assertEquals("Scene - Default - Embers", ShareLabelRules.label("Embers", false, "Follows the cover", false))
        assertEquals("Scene - Custom - Quiet night", ShareLabelRules.label("Quiet night", true, null, false))
        assertEquals("Preset - Default - Northern lights", ShareLabelRules.label(null, false, "Northern lights", false))
        assertEquals("Preset - Custom - Mine", ShareLabelRules.label("", false, "Mine", true))
        assertNull("neither on: nothing is said", ShareLabelRules.label(null, false, null, false))
    }

    /** (8.4.53) A scene copied from a ready-made preset, still following it, is that Default one, not yours. */
    @Test fun aCopyOfAReadyMadePresetIsDefault() {
        assertEquals(false, ShareLabelRules.sceneIsYours("preset-97"))
        assertEquals(true, ShareLabelRules.sceneIsYours("mypreset-abc"))
        assertEquals(true, ShareLabelRules.sceneIsYours(""))
        assertEquals("Scene - Default - Fire mountain",
            ShareLabelRules.label("Fire mountain", ShareLabelRules.sceneIsYours("preset-97"), null, false))
        assertEquals("Scene - Default - Fire mountain", ShareLabelRules.style(CardFavRules.FROM_SCENE + "Fire mountain", "Fire mountain"))
        assertEquals("Scene - Custom - My own", ShareLabelRules.style(CardFavRules.FROM_SCENE + "c:s3", "My own"))
    }
}
