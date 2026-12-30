package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.Favs
import org.omarchy.music.ui.Hidden
import org.omarchy.music.ui.LookFx
import org.omarchy.music.ui.Looks
import org.omarchy.music.ui.MadeSync
import org.omarchy.music.ui.MyPresets
import org.omarchy.music.ui.Themes
import org.omarchy.music.ui.UiLayouts
import org.omarchy.music.ui.Vis

/** (The owner's, 30 Dec 2026) Personalization transfer: the other device is made just like the main one, and can undo it. */
class PersonalTransferTest {
    @Test fun everyListTheAppKeepsIsInIt() {
        Harness.ctx
        val R = PersonalSendRules
        assertEquals("everything you can make", MadeSync.KEYS.toSet(), R.MADE)
        for (k in Hidden.KINDS) { assertTrue(k, k in R.KEYS); assertTrue(k, PresetEditRules.HIDDEN + k in R.KEYS) }
        for (k in listOf(Favs.LOOK_COLOURS, Favs.BLEND_COLOURS, Themes.PREF, UiLayouts.PREF, LookFx.OWN, LookFx.PICK, Vis.NOW, Vis.NOW_DUAL, Vis.NOW_BOTTOM, Vis.COLOR, Vis.COLOR_FOR,
            Vis.NOW_STRENGTH, MyPresets.SHUFFLE, MyPresets.BEFORE, MyPresets.TOD)) assertTrue(k, k in R.KEYS)
    }

    @Test fun theOtherDeviceEndsUpTheSameAndCanUndo() {
        Harness.ctx
        Harness.ui {
            val start = PersonalSend.mine(); val size = Prefs.num("ui_size", 1f)
            try {
                // the main device
                Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "vignette;frame@look"); Prefs.setNum(VibrancyRules.PREF, 1f)
                Prefs.setText(Favs.EFFECTS, "frame;notes"); Prefs.setText(Vis.NOW_BOTTOM, "wave"); Music.wrappedStyle = "pink"; Music.chooseLook(Looks.SIMPLISTIC)
                val mine = MyPresets.save("Main one's")
                Prefs.unset(ClipRules.LENGTH)
                val main = PersonalSend.mine()
                // the other one, set up another way
                MyPresets.delete(mine.key); val theirs = MyPresets.save("Only here")
                Prefs.setText(LookFx.PICK, "rain"); Prefs.setNum(VibrancyRules.PREF, 0f); Prefs.setText(Favs.EFFECTS, "rain"); Prefs.setNum(ClipRules.LENGTH, 30f)
                Music.wrappedStyle = "classic"; Music.chooseLook(Looks.NOW_PLAYING); Prefs.setNum("ui_size", 1.5f)
                val other = PersonalSend.mine()

                PersonalSend.take(main)
                assertEquals("just as the main one", main, PersonalSend.mine())
                assertEquals(Looks.SIMPLISTIC, Music.look); assertEquals("pink", Music.wrappedStyle); assertTrue(LookFx.follows(LookFx.picked(), "frame") || "frame@look" in Prefs.text(LookFx.PICK))
                assertTrue(MyPresets.mine().any { it.key == mine.key }); assertFalse(MyPresets.mine().any { it.key == theirs.key })
                assertFalse("deleted here once, but the main one has it", mine.key in Prefs.text(PersonalSendRules.GONE).lines())
                assertEquals("the size is each device's own", 1.5f, Prefs.num("ui_size", 1f), 0f)

                assertTrue(PersonalSend.canUndo); PersonalSend.undo()
                assertEquals("back as it was", other, PersonalSend.mine()); assertFalse(PersonalSend.canUndo)
            } finally { PersonalSend.take(start, undo = true); Prefs.setNum("ui_size", size) }
        }
    }
}
