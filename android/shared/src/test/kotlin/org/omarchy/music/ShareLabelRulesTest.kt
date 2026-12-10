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
}
