package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalSendRulesTest {
    private val R = PersonalSendRules

    @Test fun `each group has its own keys and none in common`() {
        assertTrue("cover_scenes_mine" in R.keys(R.SCENES)); assertTrue("hidden_fav_effects" in R.keys(R.SCENES))
        assertTrue("preset_edits" in R.keys(R.PRESETS)); assertTrue("ui_themes_mine" in R.keys(R.PRESETS))
        assertTrue(R.keys(R.SCENES).intersect(R.keys(R.PRESETS).toSet()).isEmpty())
        assertTrue(R.keys("other").isEmpty()); assertFalse(R.known("other"))
    }

    @Test fun `what each device wears now is never part of it`() {
        val all = R.keys(R.SCENES) + R.keys(R.PRESETS)
        for (k in listOf("ui_theme", "ui_layout", "look_fx_own", "look_fx_pick", "np_cover_scene", "ui_size")) assertFalse(k, k in all)
    }

    @Test fun `the main device gives every key, empty for the unset ones`() {
        val g = R.given(R.SCENES) { if (it == "fav_effects") "rain;snow" else "" }
        assertEquals(R.keys(R.SCENES).toSet(), g.keys); assertEquals("rain;snow", g["fav_effects"]); assertEquals("", g["cover_scenes_mine"])
    }

    @Test fun `only the group's keys are taken`() {
        val t = R.taken(R.SCENES, mapOf("fav_effects" to "rain", "ui_theme" to "glass", "my_presets" to "p1|x"), "")
        assertEquals(mapOf("fav_effects" to "rain"), t)
    }

    @Test fun `one deleted here that comes from the main device is no longer deleted`() {
        val t = R.taken(R.PRESETS, mapOf("my_presets" to "p1|Mine\np2|Other", "fav_presets" to "p1"), "p1\nold-look")
        assertEquals("old-look", t[R.GONE]); assertEquals("p1|Mine\np2|Other", t["my_presets"])
        // nothing of what came was deleted here: the list is left alone
        assertNull(R.taken(R.PRESETS, mapOf("my_presets" to "p2|Other"), "p1")[R.GONE])
    }

    @Test fun `the PC's ask is read back, and nothing else is`() {
        assertEquals(R.SCENES to "pc", R.asked(R.ask(R.SCENES, "pc")))
        assertEquals(R.PRESETS to "phone", R.asked("presets|phone"))
        assertNull(R.asked("")); assertNull(R.asked(null)); assertNull(R.asked("presets|tablet")); assertNull(R.asked("all|pc"))
    }
}
