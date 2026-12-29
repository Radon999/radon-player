package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalSendRulesTest {
    private val R = PersonalSendRules

    @Test fun `each group has its own keys and none in common`() {
        assertTrue("cover_scenes_mine" in R.keys(R.SCENES)); assertTrue("effects go with the looks", "hidden_fav_effects" in R.keys(R.PRESETS))
        assertTrue("preset_edits" in R.keys(R.PRESETS)); assertTrue("ui_themes_mine" in R.keys(R.PRESETS))
        assertTrue(R.keys(R.SCENES).intersect(R.keys(R.PRESETS).toSet()).isEmpty())
        assertTrue(R.keys("other").isEmpty()); assertFalse(R.known("other"))
    }

    @Test fun `what each device wears now is never part of it`() {
        val all = R.keys(R.SCENES) + R.keys(R.PRESETS)
        for (k in listOf("ui_theme", "ui_layout", "look_fx_own", "look_fx_pick", "np_cover_scene", "ui_size")) assertFalse(k, k in all)
    }

    @Test fun `the main device gives every key, empty for the unset ones`() {
        val g = R.given(R.SCENES) { if (it == "cover_scenes_fav") "rain;snow" else "" }
        assertEquals(R.keys(R.SCENES).toSet() - R.MERGED, g.keys); assertEquals("rain;snow", g["cover_scenes_fav"]); assertEquals("", g["cover_scenes_mine"])
    }

    @Test fun `only the group's keys are taken`() {
        val t = R.taken(R.SCENES, mapOf("cover_scenes_fav" to "rain", "ui_theme" to "glass", "my_presets" to "p1|x"), "")
        assertEquals(mapOf("cover_scenes_fav" to "rain"), t)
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

    @Test fun `colour corrections of both devices are kept, the main one's where both corrected a song`() {
        val pc = "album a\t3\nalbum b\t5,2"; val phone = "album b\t7\nalbum c\t1"
        val m = SceneFixRules.parse(R.merged(SceneFixRules.PREF, pc, phone))
        assertEquals(setOf("album a", "album b", "album c"), m.keys)
        assertEquals("5,2", m["album b"]!!.text); assertEquals("3", m["album a"]!!.text); assertEquals("1", m["album c"]!!.text)
        // the other way round: the phone's of the song both corrected
        assertEquals("7", SceneFixRules.parse(R.merged(SceneFixRules.PREF, phone, pc))["album b"]!!.text)
        // one side with none loses nothing of the other's
        assertEquals(2, SceneFixRules.parse(R.merged(SceneFixRules.PREF, "", pc)).size)
    }

    @Test fun `corrections are never copied over, only put together`() {
        assertFalse(SceneFixRules.PREF in R.given(R.SCENES) { "x" })
        assertNull(R.taken(R.SCENES, mapOf(SceneFixRules.PREF to "album a\t3"), "")[SceneFixRules.PREF])
        assertEquals(listOf(SceneFixRules.PREF, SceneFixRules.QUEUE), R.mergedKeys(R.SCENES)); assertTrue(R.mergedKeys(R.PRESETS).isEmpty())
    }

    @Test fun `the songs put aside to correct are both lists, each song once`() {
        val q = LyricsQueueRules.parse(R.merged(SceneFixRules.QUEUE, "One\tA\nTwo\tB", "Two\tB\nThree\tC"))
        assertEquals(listOf("One", "Two", "Three"), q.map { it.title })
    }
}
