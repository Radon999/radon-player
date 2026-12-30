package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalSendRulesTest {
    private val R = PersonalSendRules

    @Test fun `all of Personalization goes, what is worn now too`() {
        for (k in listOf("my_presets", "my_vis_styles", "my_lyric_cards", "fav_effects", "hidden_fav_effects", "fav_blend_colours", "ui_theme", "ui_layout", "look_fx_own", "look_fx_pick",
            "vibrancy", "np_cover_scene", "cover_scenes_mine", "np_vis_around", "preset_shuffle", "preset_time_morning", "look_playlists", "song_menu_hidden", "menu_hidden", "clip_length"))
            assertTrue(k, k in R.KEYS)
        assertEquals("each once", R.KEYS.size, R.KEYS.toSet().size)
        assertTrue(R.known("all")); assertFalse("the two groups of before", R.known("scenes"))
    }

    @Test fun `nothing else does`() {
        for (k in listOf("ui_size", "np_size", "np_vis_size", "np_cover_size", "crossfade", "fav_settings", "mood_examples") + R.PC_ONLY + R.MERGED) assertFalse(k, k in R.KEYS)
        for (k in R.KEYS) assertFalse(k, BackupMerge.isSignIn(k))
    }

    @Test fun `the main device gives every key, nothing for the unset ones`() {
        val g = R.given(mapOf("cover_scenes_fav" to "rain;snow", "look_fx_own" to false, "vibrancy" to 1f, "ui_size" to 2f))
        assertEquals(R.KEYS.toSet(), g.keys); assertEquals("rain;snow", g["cover_scenes_fav"]); assertEquals(false, g["look_fx_own"]); assertEquals(1f, g["vibrancy"])
        assertNull(g["cover_scenes_mine"]); assertFalse("ui_size" in g)
    }

    @Test fun `only Personalization's keys are taken, unset ones unset, ones not sent left`() {
        val t = R.taken(mapOf("cover_scenes_fav" to "rain", "ui_theme" to null, "ui_size" to 2f), "")
        assertEquals(mapOf("cover_scenes_fav" to "rain", "ui_theme" to null), t)
    }

    @Test fun `one deleted here that comes from the main device is no longer deleted`() {
        val t = R.taken(mapOf("my_presets" to "p1|Mine\np2|Other", "fav_presets" to "p1"), "p1\nold-look")
        assertEquals("old-look", t[R.GONE]); assertEquals("p1|Mine\np2|Other", t["my_presets"])
        // nothing of what came was deleted here: the list is left alone
        assertFalse(R.GONE in R.taken(mapOf("my_presets" to "p2|Other"), "p1"))
    }

    @Test fun `the PC's ask is read back, and nothing else is`() {
        assertEquals("pc", R.asked(R.ask("pc"))); assertEquals("phone", R.asked("all|phone"))
        assertNull(R.asked("")); assertNull(R.asked(null)); assertNull(R.asked("all|tablet")); assertNull(R.asked("scenes|pc"))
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
        assertFalse(SceneFixRules.PREF in R.given(mapOf(SceneFixRules.PREF to "x")))
        assertFalse(SceneFixRules.PREF in R.taken(mapOf(SceneFixRules.PREF to "album a\t3"), ""))
    }

    @Test fun `the songs put aside to correct are both lists, each song once`() {
        val q = LyricsQueueRules.parse(R.merged(SceneFixRules.QUEUE, "One\tA\nTwo\tB", "Two\tB\nThree\tC"))
        assertEquals(listOf("One", "Two", "Three"), q.map { it.title })
    }
}
