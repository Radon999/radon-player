package org.omarchy.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.LocalSolid
import org.omarchy.music.ui.LookFx
import org.omarchy.music.ui.Looks
import org.omarchy.music.ui.LyricsCards
import org.omarchy.music.ui.MenuGroups
import org.omarchy.music.ui.Simplistic
import org.omarchy.music.ui.SimplisticBackdrop
import org.omarchy.music.ui.SongClips
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.WS
import org.omarchy.music.ui.lyricsCard
import org.omarchy.music.ui.pickLook

/** (9.1) Simplistic mode: what is yours stays yours while it is on, nothing of the look or its effects is drawn, and the
 *  cards made in it are pictures of the cover blurred with a frosted panel (kept for the checks: build/card-simplistic-*.png). */
class SimplisticTest {
    @Test fun yoursIsKeptAndBackWhenItIsOff() {
        Harness.ctx
        val was = Music.look
        Harness.ui {
            Simplistic.set(false)
            Music.chooseLook("neon-tokyo"); Music.applyLook()
            assertTrue(C.glow); assertTrue(C.gradient != null); assertFalse(C.glass)
            val accent = C.accent
            Simplistic.set(true)
            assertTrue(C.glass); assertFalse(C.glow); assertFalse(C.stars); assertTrue(C.fx.isEmpty()); assertEquals(null, C.gradient)
            assertEquals("your look is only not used", "neon-tokyo", Music.look); assertEquals("nowplaying", Music.lookNow)
            assertTrue("cards on a page are see-through", C.card.alpha < 0.3f); assertEquals("menus and dialogs are not", 1f, C.light.alpha)
            Music.coverRgb = 0xC03040; Music.applyLook(); assertTrue("the cover's colour", C.bg.red > C.bg.blue)
            Simplistic.set(false)
            assertFalse(C.glass); assertEquals(accent, C.accent); assertTrue(C.glow); assertEquals(1f, C.card.alpha)
            Music.coverRgb = null; Music.chooseLook(was)
        }
    }

    /** (9.1.12, the owner's: "I want the simplistic mode look to be possible with effects, with visualizers, and all") */
    @Test fun asALookYourEffectsAreOverIt() {
        Harness.ctx
        val was = Music.look; val own = Prefs.on(LookFx.OWN, true); val pick = Prefs.text(LookFx.PICK)
        Harness.ui { try {
            Simplistic.set(false); Prefs.setText(LookFx.PICK, "twinkle;stars"); Prefs.set(LookFx.OWN, false)
            Music.chooseLook("apple-dark"); Music.chooseLook(Looks.NOW_PLAYING); Music.coverRgb = 0xC03040; Music.applyLook()
            Music.chooseLook(Looks.SIMPLISTIC)
            assertEquals("the cover's colour is known already, so it isn't lost until the next song", 0xC03040, Music.coverRgb)
            assertEquals("screens go by the cover, as in the mode", Looks.NOW_PLAYING, Music.lookNow)
            assertTrue(C.glass); assertTrue(C.bg.red > C.bg.blue); assertEquals(setOf("twinkle"), C.fx); assertTrue(C.stars); assertEquals(null, C.gradient)
            assertEquals("Simple", Looks.ALL.first { it.first == Looks.SIMPLISTIC }.second); assertTrue("it says it follows the cover", "album cover" in Looks.describe(Looks.SIMPLISTIC))
            // cards in Your look: Simplistic with those effects; the Now playing style and a style of its own stay what they are
            val card = LyricsCards.drawn(null)
            assertEquals(LyricsCards.SIMPLE, card?.key); assertEquals(setOf("twinkle"), card?.fx); assertEquals(null, LyricsCards.drawn(null, now = true))
            assertTrue("the Simplistic style itself has none", LyricsCards.of(LyricsCards.SIMPLE)!!.fx.isEmpty())
            // the mode over it takes them away, and gives them back
            Simplistic.set(true); assertTrue(C.glass); assertTrue(C.fx.isEmpty()); assertFalse(C.stars); assertTrue(LyricsCards.drawn(null)!!.fx.isEmpty())
            Simplistic.set(false); assertTrue(C.glass); assertEquals(setOf("twinkle"), C.fx)
            Music.chooseLook("apple"); assertFalse(C.glass); assertTrue(C.isLight); assertEquals(null, Music.coverRgb)
            assertTrue("it is one to pick, not one to fall back to", Looks.known(Looks.SIMPLISTIC) && !Looks.knownFallback(Looks.SIMPLISTIC))
        } finally { Prefs.setText(LookFx.PICK, pick); Prefs.set(LookFx.OWN, own); Music.coverRgb = null; Music.chooseLook(was) } }
    }

    /** (9.1.12, the owner's: "it will ask you if you want it to be the see-through window or if you want it to be solid, for PC") */
    @Test fun pickingTheLookAsksWhichWindowOnThePc() {
        Harness.ctx
        val was = Music.look; val could = Simplistic.canSeeThrough; val kept = Ui.kept
        Harness.ui { try {
            Simplistic.set(false); Music.chooseLook("apple-dark"); val ui = Ui()
            Simplistic.canSeeThrough = true
            pickLook(ui, "apple"); assertEquals("only this look asks", null, ui.choices); assertEquals("apple", Music.look)
            pickLook(ui, Looks.SIMPLISTIC); assertEquals("nothing until you answer", "apple", Music.look)
            val (see, solid) = ui.choices!!.second; assertTrue(see.first.startsWith("See-through")); assertTrue(solid.first.startsWith("Solid"))
            solid.second(); assertEquals(Looks.SIMPLISTIC, Music.look); assertFalse(Simplistic.glassy); assertTrue("the mode's own is as it was", Simplistic.sees(true))
            see.second(); assertTrue(Simplistic.glassy)
            Simplistic.setSees(true, false); assertTrue("the mode's switch doesn't touch the look's", Simplistic.glassy)
            Simplistic.set(true); assertFalse(Simplistic.glassy); Simplistic.set(false); assertTrue(Simplistic.glassy)
            // where a window can't be see-through (the phone, Linux) there is nothing to ask
            Simplistic.canSeeThrough = false; Music.chooseLook("apple-dark"); ui.choices = null
            pickLook(ui, Looks.SIMPLISTIC); assertEquals(null, ui.choices); assertEquals(Looks.SIMPLISTIC, Music.look); assertFalse(Simplistic.glassy)
        } finally { Prefs.set(SimplisticRules.SEE, true); Prefs.set(SimplisticRules.SEE_LOOK, true); Simplistic.canSeeThrough = could; Ui.kept = kept; Music.chooseLook(was) } }
    }

    /** Vibrancy makes the look's background stronger too, never brighter: white writing still reads on it. */
    @Test fun vibrancyIsOnTheLooksBackground() {
        Harness.ctx
        val cover = java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB).also { b -> for (x in 0..7) for (y in 0..7) b.setRGB(x, y, 0x5070A0) }
        val plain = Simplistic.backdropOf(cover.toComposeImageBitmap()); val a = plain.toAwtImage().getRGB(20, 20); val b = Simplistic.vivid(plain, 1f).toAwtImage().getRGB(20, 20)
        assertTrue("more colour: ${Integer.toHexString(a)} ${Integer.toHexString(b)}", (b and 255) - (b shr 16 and 255) > (a and 255) - (a shr 16 and 255))
        assertTrue(SimplisticRules.luminance(b) <= SimplisticRules.luminance(a) + 0.002)
    }

    @Test fun itIsAStyleUnderBasicsEverywhere() {
        Harness.ctx
        val k = LyricsCards.SIMPLE
        assertTrue(LyricsCards.menu().any { it.first == k && it.second == "Simplistic" }); assertEquals("Basics", MenuGroups.card(k))
        assertTrue(WS.STYLES.any { it.first == k && it.second == "Simplistic" }); assertEquals("Basics", MenuGroups.wrapped(k))
        assertTrue("it isn't one to start your own from", LyricsCards.all().none { it.key == k })
        assertEquals("Card style - Default - Simplistic", LyricsCards.shareLabel(LyricsCards.simple))
        val picked = LyricsCards.picked(); LyricsCards.pick(k); assertEquals(k, LyricsCards.picked()); assertEquals(k, SongClips.style()); LyricsCards.pick(picked)
        // Your look and Now playing are drawn as it while the mode is on, a style of its own stays what it is
        assertEquals(null, LyricsCards.drawn(null))
        Harness.ui { Simplistic.set(true) }
        assertEquals(k, LyricsCards.drawn(null)?.key); assertEquals("card-5", LyricsCards.drawn(LyricsCards.of("card-5"))?.key)
        Harness.ui { Simplistic.set(false) }
    }

    @Test fun theCardsAreDrawn() {
        Harness.ctx
        val out = java.io.File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        // a cover of two colours and a circle, in a song's own file when ffmpeg is here to make one
        val art = java.awt.image.BufferedImage(500, 500, java.awt.image.BufferedImage.TYPE_INT_RGB).also { b -> val g = b.createGraphics()
            g.paint = java.awt.GradientPaint(0f, 0f, java.awt.Color(0x2B, 0x7A, 0xC8), 500f, 500f, java.awt.Color(0xE8, 0x60, 0x3A)); g.fillRect(0, 0, 500, 500)
            g.color = java.awt.Color(0xFF, 0xE0, 0x90); g.fillOval(150, 150, 200, 200); g.dispose() }
        val dir = kotlin.io.path.createTempDirectory("simplistic").toFile(); val jpg = java.io.File(dir, "c.jpg"); javax.imageio.ImageIO.write(art, "jpg", jpg)
        val flac = java.io.File(dir, "song.flac")
        val made = runCatching { ProcessBuilder("ffmpeg", "-loglevel", "error", "-y", "-f", "lavfi", "-i", "sine=d=1", "-i", jpg.path, "-map", "0:a", "-map", "1:v", "-c:v", "copy",
            "-disposition:v", "attached_pic", flac.path).inheritIO().start().waitFor() == 0 }.getOrDefault(false)
        val song = Track("test-simplistic", "ytm", "A made-up song", "Nobody").let { if (made) it.copy(file = flac.path) else it }
        Harness.ui {
            val card = lyricsCard(listOf("Made-up words go here", "one line under another", "and nothing moves behind them"), song, LyricsCards.simple, false).toAwtImage()
            val clip = SongClips.card(song, LyricsCards.SIMPLE, 10.0, 25.0, 0.4f).first.toAwtImage()
            javax.imageio.ImageIO.write(card, "png", java.io.File(out, "card-simplistic-lyrics.png")); javax.imageio.ImageIO.write(clip, "png", java.io.File(out, "card-simplistic-clip.png"))
            // the frosted panel is lighter than what is round it; the background is never so bright that white is lost on it
            fun lum(x: Int, y: Int) = SimplisticRules.luminance(card.getRGB(x, y))
            assertTrue(lum(70, 900) > lum(20, 900))
            for (y in 0 until 1920 step 40) assertTrue(lum(10, y) < 0.2)
            if (made) { val a = card.getRGB(5, 1500); val b = card.getRGB(1075, 20); assertTrue("the cover's colours, not one grey", a != b) }
        }
        dir.deleteRecursively()
    }

    /** In the PC's see-through window the background takes the place of a page under it, and lets the desktop through. */
    @Test fun aSeeThroughWindowShowsWhatIsBehindItAndNotThePageUnder() {
        Harness.ctx
        val cover = java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB).also { b -> for (x in 0..7) for (y in 0..7) b.setRGB(x, y, 0x3060C0) }
        assertEquals(SimplisticRules.SIDE, Simplistic.backdropOf(cover.toComposeImageBitmap()).width)
        fun shot(solid: Float) = Harness.ui {
            val scene = ImageComposeScene(200, 150) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().background(Color.Red))   // the page under
                    CompositionLocalProvider(LocalSolid provides solid) { SimplisticBackdrop() }
                }
            }
            try { scene.render(0).toComposeImageBitmap().toAwtImage().getRGB(100, 75) } finally { scene.close() }
        }
        val whole = shot(1f); assertEquals(255, whole ushr 24); assertTrue("the page under is covered", (whole shr 16 and 255) < 90)
        val through = shot(0.6f); assertTrue("let through: ${through ushr 24}", (through ushr 24) in 145..160)
    }
}
