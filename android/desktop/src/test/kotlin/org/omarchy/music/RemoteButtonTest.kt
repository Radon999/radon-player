package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.Now
import org.omarchy.music.ui.NowTop
import org.omarchy.music.ui.RemoteButton
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.UiLayouts

/** (1 Jan 2027, the owner's) Now playing's computer and remote: the phone's Play on at a tap, against this app's own Phone
 *  remote (build/shown-remote-*.png). */
@OptIn(ExperimentalTestApi::class)
class RemoteButtonTest {
    private val song = Track("remotehold-1", "ytm", "Marrow Lane", "Ambervane", "", 200.0)

    private fun picture(name: String, img: androidx.compose.ui.graphics.ImageBitmap) =
        javax.imageio.ImageIO.write(img.toAwtImage(), "png", File(File(System.getProperty("user.dir"), "build").apply { mkdirs() }, "shown-remote-$name.png"))

    @Test fun aTapPlaysOnThePcAndAnotherComesBack() {
        val c = Harness.ctx
        val was = Prefs.on("phone_remote")
        Remote.forTest(File(c.filesDir, "remote-test.json"))
        try {
            Harness.ui { RemoteHost.init(c); RemoteHost.setOn(true) }
            assertTrue("Phone remote is on", RemoteHost.running)
            runComposeUiTest {
                val ui = Ui()
                setContent { CompositionLocalProvider(LocalDensity provides Density(2.4f)) { Box(Modifier.width(411.dp).background(Color(0xFF181818))) {
                    NowTop(ui, Now(song, true, Remote.active), UiLayouts.current, 411.dp, pc = false) } } }
                fun button(says: String) = onNodeWithContentDescription(says)
                fun settled(what: String, ok: () -> Boolean) { Harness.until(what, ok); waitForIdle() }
                // Not paired yet: to the settings where it's done
                button("Play on the PC").performClick(); waitForIdle()
                assertEquals("accounts", ui.sheet); assertTrue("Remote & sync" in ui.settingsOpen && "sub:Play on your other device" in ui.settingsOpen)
                assertFalse(Remote.on)
                Harness.ui { Remote.pair("127.0.0.1:${RemoteHost.PORT}", RemoteHost.code) {} }
                settled("paired") { Remote.paired }
                assertFalse("pairing alone doesn't switch it on", Remote.on)
                picture("off", onRoot().captureToImage())
                button("Play on the PC").performClick()
                settled("on") { Remote.active }
                assertTrue(Remote.reachable)
                picture("on", onRoot().captureToImage())
                button("Playing on the PC").performClick()
                settled("off") { !Remote.on }
                // The PC off: it stays here
                Harness.ui { RemoteHost.setOn(false) }
                button("Play on the PC").performClick()
                settled("no answer") { !Remote.connecting }
                assertFalse("nothing switched with the PC off", Remote.on); assertTrue("still paired", Remote.paired)
                // …and the PC has forgotten the phone: nothing switched, and pairing starts afresh
                Harness.ui { RemoteHost.setOn(true); RemoteHost.phones.keys.toList().forEach { RemoteHost.forget(it) } }
                button("Play on the PC").performClick()
                settled("forgotten") { !Remote.connecting && !Remote.paired }
                assertFalse(Remote.on)
            }
        } finally {
            Harness.ui { Remote.forget(); RemoteHost.phones.keys.toList().forEach { RemoteHost.forget(it) }; RemoteHost.setOn(was) }
        }
    }

    /** On the PC the same button is Phone remote's switch. */
    @Test fun onThePcItSwitchesPhoneRemote() {
        val c = Harness.ctx
        val was = Prefs.on("phone_remote")
        try {
            Harness.ui { RemoteHost.init(c); RemoteHost.setOn(false) }
            runComposeUiTest {
                setContent { RemoteButton(Ui()) }
                onNodeWithContentDescription("Phone remote off").performClick(); waitForIdle()
                assertTrue(RemoteHost.running)
                onNodeWithContentDescription("Phone remote on").performClick(); waitForIdle()
                assertFalse(RemoteHost.running)
            }
        } finally { Harness.ui { RemoteHost.setOn(was) } }
    }

    /** The whole row fits, each button whole, from a small phone up, with the DJ's two buttons in it as well. */
    @Test fun theRowFitsANarrowPhone() {
        Harness.ctx
        val dj = DjDirector.dj
        try {
            Harness.ui { DjDirector.dj = dj.copy(on = true) }
            runComposeUiTest {
                val ui = Ui(); val widths = listOf(340, 360, 411, 440)
                setContent { Column(Modifier.width(440.dp).background(Color(0xFF181818)), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (w in widths) for (d in listOf(0, 1)) Box(Modifier.width(w.dp).testTag("row-$w-$d")) {
                        NowTop(ui, Now(song.copy(dj = d), true, false), UiLayouts.current, w.dp, pc = false) }
                } }
                waitForIdle()
                for (w in widths) for (d in listOf(0, 1)) {
                    val row = onNodeWithTag("row-$w-$d").fetchSemanticsNode()
                    fun all(n: androidx.compose.ui.semantics.SemanticsNode): List<androidx.compose.ui.semantics.SemanticsNode> = n.children.flatMap { listOf(it) + all(it) }
                    val said = all(row).filter { it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) }
                        .sortedBy { it.boundsInRoot.left }
                    val names = said.map { it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].first() }
                    assertEquals("$w: next to C EQ", names.indexOf("Custom EQ for this song") - 1, names.indexOf("Play on the PC"))
                    assertEquals("$w with $d: the DJ's buttons", d == 1, "Next DJ set" in names)
                    said.zipWithNext { a, b -> assertTrue("$w: ${names[said.indexOf(a)]} runs into the next", a.boundsInRoot.right <= b.boundsInRoot.left + 1f) }
                    assertTrue("$w: ${names.last()} is whole (${said.last().size.width})", said.last().size.width >= 25 * density.density && said.last().boundsInRoot.right <= row.boundsInRoot.right + 0.5f)
                }
                picture("rows", onRoot().captureToImage())
            }
        } finally { Harness.ui { DjDirector.dj = dj } }
    }
}
