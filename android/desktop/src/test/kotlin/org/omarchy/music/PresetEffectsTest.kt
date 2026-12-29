package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.LookFx
import org.omarchy.music.ui.MyPresets

/** (The owner's, 29 Dec 2026) Effects are part of a preset and saved with it, unless Look's own effects is on then. */
class PresetEffectsTest {
    @Test fun savedWithItUnlessTheLooksOwnAreOn() {
        Harness.ui {
            val own0 = LookFx.ownOn(); val pick0 = Prefs.text(LookFx.PICK); val before = MyPresets.now("before", "mypreset-before-test"); MyPresets.add(before)
            val made = ArrayList<String>()
            try {
                Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "rain;snow")
                val with = MyPresets.save("With effects test").also { made += it.key }
                Prefs.setText(LookFx.PICK, "fog")
                MyPresets.apply(with.key)
                assertFalse(LookFx.ownOn()); assertEquals("its effects are back", setOf("rain", "snow"), LookFx.picked())
                // saved with the look's own on: none of the picked ones are in it
                Prefs.set(LookFx.OWN, true)
                val without = MyPresets.save("Look's own test").also { made += it.key }
                assertEquals("", MyPresets.of(without.key)!!.fx)
                Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "fog")
                MyPresets.apply(without.key)
                assertTrue("the look's own are on", LookFx.ownOn()); assertEquals("and your picks are left alone", setOf("fog"), LookFx.picked())
            } finally {
                MyPresets.apply(before.key); (made + before.key).forEach { MyPresets.delete(it) }
                Prefs.set(LookFx.OWN, own0); Prefs.setText(LookFx.PICK, pick0); Music.applyLook()
            }
        }
    }
}
