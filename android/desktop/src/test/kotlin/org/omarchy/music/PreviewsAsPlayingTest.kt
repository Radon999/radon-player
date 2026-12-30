package org.omarchy.music

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.*

/** (The owner's, 30 Dec 2026: "When previewing simplistic mode, it tends to not really show you the color of what the current
 *  song is") Every preview is in the colours the app has with the song that's playing. */
class PreviewsAsPlayingTest {
    private val PREFS = listOf(LookFx.PICK, Vis.NOW, Vis.NOW_BOTTOM, Vis.COLOR, Vis.COLOR_FOR, MyPresets.PREF)
    private fun near(what: String, a: Color, b: Color, by: Int = 3) { val x = a.toArgb(); val y = b.toArgb()
        assertTrue("$what: ${Integer.toHexString(x)} and ${Integer.toHexString(y)}", listOf(24, 16, 8, 0).all { kotlin.math.abs((x shr it and 255) - (y shr it and 255)) <= by }) }

    @Test fun aPreviewIsWhatYouGet() {
        Harness.ctx
        val dir = kotlin.io.path.createTempDirectory("asplaying").toFile()
        val songs = listOf(0xB06010 to 0x6A3000, 0x2040C0 to 0x101860).mapIndexed { i, (a, b) ->
            val img = java.awt.image.BufferedImage(400, 400, java.awt.image.BufferedImage.TYPE_INT_RGB)
            img.createGraphics().also { it.paint = java.awt.GradientPaint(0f, 0f, java.awt.Color(a), 400f, 400f, java.awt.Color(b)); it.fillRect(0, 0, 400, 400); it.dispose() }
            val f = java.io.File(dir, "$i.png"); javax.imageio.ImageIO.write(img, "png", f)
            Track("test-asplaying-$i", "ytm", "Made up $i", "Nobody $i", album = "Made up $i", thumb = f.path)
        }
        val was = Harness.ui { Music.queue to Music.index }; val look = Music.look; val own = LookFx.ownOn(); val dual = Prefs.on(Vis.NOW_DUAL)
        val texts = PREFS.associateWith { Prefs.text(it) }; val vib = Prefs.num(VibrancyRules.PREF, 0f); val around = Around.style(); val rgbs = Music.coverRgb to CoverColour.rgb
        /** a preview, once the cover is read (the colours, red green blue, of all of it, and the picture) */
        fun shot(name: String?, content: @Composable () -> Unit): Triple<Double, Double, Double> {
            val s = Harness.ui { ImageComposeScene(480, 600, Density(2f)) { Box { content() } } }
            try {
                var img = java.awt.image.BufferedImage(1, 1, 1); var at = 0L; val end = System.currentTimeMillis() + 1500
                while (System.currentTimeMillis() < end) { at += 30_000_000; img = Harness.ui { s.render(at).toComposeImageBitmap().toAwtImage() }; Thread.sleep(10) }
                if (name != null) javax.imageio.ImageIO.write(img, "png", java.io.File(System.getProperty("user.dir"), "build").apply { mkdirs() }.let { java.io.File(it, "card-yourlook-$name.png") })
                val sum = DoubleArray(3); var n = 0
                for (y in 0 until img.height step 4) for (x in 0 until img.width step 4) { val p = img.getRGB(x, y); n++; for (i in 0..2) sum[i] += (p shr (16 - 8 * i) and 255) }
                return Triple(sum[0] / n, sum[1] / n, sum[2] / n)
            } finally { Harness.ui { s.close() } }
        }
        // (picking a look forgets the cover's colour until it is read again)
        fun wear(k: String, rgb: Int) { Music.chooseLook(k); Music.coverRgb = rgb; CoverColour.rgb = rgb or (0xFF shl 24); Music.applyLook() }
        fun warm(what: String, t: Triple<Double, Double, Double>) = assertTrue("$what is in the orange cover's colours: $t", t.first > t.second * 1.2 && t.second > t.third * 1.1)
        fun cold(what: String, t: Triple<Double, Double, Double>) = assertTrue("$what is in the blue cover's colours: $t", t.third > t.first * 1.3 && t.third > t.second * 1.2)
        try {
            Harness.ui {
                Simplistic.set(false); Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "facets;notes;frame@look"); Prefs.setText(Vis.COLOR, "auto"); Prefs.setText(Vis.COLOR_FOR, "")
                Around.set(""); Prefs.setText(Vis.NOW, "ar-neon"); Prefs.set(Vis.NOW_DUAL, true); Prefs.setText(Vis.NOW_BOTTOM, "bars")
                Music.queue = songs; Music.index = 0; Music.coverRgb = 0xB06010; CoverColour.rgb = 0xFFB06010.toInt()
                for (v in listOf(0f, 0.5f)) {
                    Prefs.setNum(VibrancyRules.PREF, v)
                    // what a look's preview says before it is put on is what the app has once it is
                    for (k in Looks.ALL.map { it.first }) {
                        val said = SeenLooks.of(k, 0xB06010, v); wear(k, 0xB06010)
                        near("$k's background", said.c.bg, C.bg); near("$k's own colour", said.c.accent, C.accent); near("$k's words", said.c.fg, C.fg); near("$k's quiet words", said.c.muted, C.muted)
                        near("$k's visualizer", said.vis, VIS_NOW); near("$k's effects", said.follow, LookFx.lookColour())
                        if (k == Looks.SIMPLISTIC) near("a pane", said.c.card, C.card)
                        assertEquals("$k's fade", said.c.grad?.map { it.toArgb() }, C.gradient?.map { it.toArgb() })
                    }
                }
                Prefs.setNum(VibrancyRules.PREF, 0f); wear(Looks.SIMPLISTIC, 0xB06010)
            }
            val p = Harness.ui { MyPresets.save("As playing test") }
            // Simple in use, the orange cover playing
            warm("Look › Simple", shot("prev-simple", { LookPreview(Looks.SIMPLISTIC, wide = false, pw = 240.dp, ph = 300.dp) }))
            warm("a preset on Simple", shot("prev-preset", { PresetPreview(p.key) }))
            warm("My music", shot("prev-music", { MusicPagePreview(Looks.SIMPLISTIC) }))
            warm("Effects", shot("prev-fx", { FxPages("rain", setOf("facets", "notes")) }))
            warm("Visualizers", shot("prev-vis", { NowVisPreview("bars") }))
            warm("Themes", shot("prev-theme", { ThemePreview(Themes.STANDARD) }))
            warm("Wrapped's Your look", shot("prev-wrapped", { WrapPages("look") }))
            // another look in use: Simple's and Now playing's are still this song's
            Harness.ui { wear("apple-dark", 0xB06010) }
            warm("Simple from another look", shot("prev-simple-other", { LookPreview(Looks.SIMPLISTIC, wide = false, pw = 240.dp, ph = 300.dp) }))
            warm("Now playing from another look", shot("prev-now-other", { LookPreview(Looks.NOW_PLAYING, wide = false, pw = 240.dp, ph = 300.dp) }))
            // the next song: they follow it
            Harness.ui { Music.index = 1; wear(Looks.SIMPLISTIC, 0x2040C0) }
            cold("the next song", shot("prev-simple-next", { LookPreview(Looks.SIMPLISTIC, wide = false, pw = 240.dp, ph = 300.dp) }))
            cold("a preset with the next song", shot(null, { PresetPreview(p.key) }))
        } finally { Harness.ui {
            Music.queue = was.first; Music.index = was.second; texts.forEach { (k, v) -> Prefs.setText(k, v) }; Prefs.set(LookFx.OWN, own); Prefs.set(Vis.NOW_DUAL, dual); Around.set(around)
            Prefs.setNum(VibrancyRules.PREF, vib); Music.chooseLook(look); Music.coverRgb = rgbs.first; CoverColour.rgb = rgbs.second; Music.applyLook() }
            dir.deleteRecursively() }
    }

    /** (The owner's, 9.2.1: "the previews are working, but for some reason it's showing the vinyl visualizer even though I don't have
     *  that selected at all") Vinyl was picked once; the neon line round the cover took its place, with bars along the bottom. */
    @Test fun aPreviewHasTheVisualizersNowPlayingShows() {
        Harness.ctx
        val texts = listOf(Vis.NOW, Vis.NOW_BOTTOM, Around.PREF, WidgetLook.VIS).associateWith { Prefs.text(it) }; val dual = Prefs.on(Vis.NOW_DUAL)
        fun set(now: String, around: String, two: Boolean, below: String = "bars") = Harness.ui {
            Prefs.setText(Vis.NOW, now); Around.set(around); Prefs.set(Vis.NOW_DUAL, two); Prefs.setText(Vis.NOW_BOTTOM, below); Prefs.setText(WidgetLook.VIS, "") }
        fun shot(name: String?, content: @Composable () -> Unit): java.awt.image.BufferedImage {
            val s = Harness.ui { ImageComposeScene(480, 600, Density(2f)) { Box { content() } } }
            try { var img = java.awt.image.BufferedImage(1, 1, 1)
                for (i in 1..40) img = Harness.ui { s.render(i * 30_000_000L).toComposeImageBitmap().toAwtImage() }
                if (name != null) javax.imageio.ImageIO.write(img, "png", java.io.File(System.getProperty("user.dir"), "build").apply { mkdirs() }.let { java.io.File(it, "card-yourlook-$name.png") })
                return img
            } finally { Harness.ui { s.close() } } }
        /** how much of what is round the cover, and along the bottom, isn't the same (0 to 1) */
        fun apart(a: java.awt.image.BufferedImage, b: java.awt.image.BufferedImage): Double { var n = 0; var d = 0
            for (y in 0 until a.height step 2) for (x in 0 until a.width step 2) if (y > 352 || x < 88 || x > 392) { n++
                if (listOf(16, 8, 0).any { kotlin.math.abs((a.getRGB(x, y) shr it and 255) - (b.getRGB(x, y) shr it and 255)) > 24 }) d++ }
            return d.toDouble() / n }
        try {
            set("vinyl", "ar-neon", true)
            Harness.ui {
                assertEquals(Vis.Shown("ar-neon", "bars"), Vis.onNow()); assertEquals(Vis.Shown("bars"), Vis.onNowNoCover()); assertEquals("the widget", "bars", WidgetLook.pick().main)
            }
            fun look(vis: String?, below: String?, name: String? = null) = shot(name) { LookPreview("apple-dark", wide = false, fx = emptySet(), visStyle = vis, bottom = below, pw = 240.dp, ph = 300.dp) }
            val said = look(null, null, "prev-yourvis"); val right = look("ar-neon", "bars"); val vinyl = look("vinyl", null)
            assertTrue("it is the neon line and the bars: ${apart(said, right)}", apart(said, right) < 0.01)
            assertTrue("and not Vinyl: ${apart(said, vinyl)}", apart(said, vinyl) > 0.05)
            set("vinyl", "ar-neon", false); Harness.ui { assertEquals(Vis.Shown("ar-neon"), Vis.onNow()); assertEquals("off", Vis.onNowNoCover().middle); assertEquals(Vis.style(), WidgetLook.pick().main) }
            set("bars", "ar-neon", false); Harness.ui { assertEquals(Vis.Shown("ar-neon", "bars"), Vis.onNow()) }
            set("off", "ar-neon", false); Harness.ui { assertEquals(Vis.Shown("ar-neon"), Vis.onNow()) }
            // nothing round the cover: as it was
            set("vinyl", "", true); Harness.ui { assertEquals(Vis.Shown("vinyl", "bars"), Vis.onNow()); assertEquals(Vis.onNow(), Vis.onNowNoCover()) }
            set("vinyl", "", false); Harness.ui { assertEquals(Vis.Shown("vinyl"), Vis.onNow()) }
        } finally { Harness.ui { texts.forEach { (k, v) -> Prefs.setText(k, v) }; Prefs.set(Vis.NOW_DUAL, dual) } }
    }
}
