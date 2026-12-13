package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomizeRulesTest {
    @Test fun theButtonSaysWhatIsOnScreen() {
        assertEquals("Customize current preset: Kite beach", CustomizeRules.label("Kite beach", scene = false, energy = false))
        assertEquals("Customize current scene: Eclipse", CustomizeRules.label("Eclipse", scene = true, energy = false))
        assertEquals("Customize current energy scene: Hammock", CustomizeRules.label("Hammock", scene = true, energy = true))
    }
}
