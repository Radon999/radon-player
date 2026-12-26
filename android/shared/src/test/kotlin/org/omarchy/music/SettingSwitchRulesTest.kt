package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.0) Settings' switches as widgets. */
class SettingSwitchRulesTest {
    @Test fun eachPhoneWidgetKeepsItsOwnSetting() {
        assertEquals("phone_widget_switch_7", SettingSwitchRules.widgetKey(7))
        assertEquals("On", SettingSwitchRules.state(true)); assertEquals("Off", SettingSwitchRules.state(false))
    }

    @Test fun thePcsWidgetHoldsSeveral() {
        val keys = SettingSwitchRules.parse("ignore_bt, mono,,ignore_bt")
        assertEquals(listOf("ignore_bt", "mono"), keys)
        assertEquals("ignore_bt,mono,eq", SettingSwitchRules.join(SettingSwitchRules.toggled(keys, "eq")))
        assertEquals(listOf("mono"), SettingSwitchRules.toggled(keys, "ignore_bt"))
    }
}
