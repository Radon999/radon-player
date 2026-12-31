package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import java.awt.image.BufferedImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.AroundTheCover
import org.omarchy.music.ui.LookEffects
import org.omarchy.music.ui.LookFx
import org.omarchy.music.ui.QHead
import org.omarchy.music.ui.Themes
import org.omarchy.music.ui.VisState
import org.omarchy.music.ui.lyricsCard
import org.omarchy.music.ui.movingCard

/** (The owner's, 30 Dec 2026) Neon frame follows the screen's round corners and is thick enough to be seen; Your queues'
 *  heading isn't cut by a theme of round corners. */
class EdgeAndHeadingTest {
    private fun shot(w: Int, h: Int, d: Float, name: String?, content: @androidx.compose.runtime.Composable () -> Unit): BufferedImage = Harness.ui {
        val s = ImageComposeScene(w, h, Density(d), content = content)
        try { s.render(0); s.render(100_000_000).toComposeImageBitmap().toAwtImage() } finally { s.close() }
    }.also { if (name != null) javax.imageio.ImageIO.write(it, "png", File(System.getProperty("user.dir"), "build").apply { mkdirs() }.let { d2 -> File(d2, "card-yourlook-$name.png") }) }
    private fun light(i: BufferedImage, x: Int, y: Int) = i.getRGB(x, y).let { ((it shr 16 and 255) + (it shr 8 and 255) + (it and 255)) / 3 }

    private fun frame(edge: FloatArray?, name: String?, w: Int = 1080, h: Int = 2340, d: Float = 3f, fx: String = "frame") = shot(w, h, d, name) {
        Box(Modifier.fillMaxSize().background(Color.Black)) { LookEffects(setOf(fx), accent = Color(0xFFE0E0E0), fg = Color.White, bg = Color.Black, look = Color(0xFFE0E0E0), edge = edge) } }

    @Test fun theNeonFrameFollowsTheScreensCorners() {
        Harness.ctx
        val r = 120f; val i = frame(floatArrayOf(r, r, r, r), "frame-round"); val w = i.width; val h = i.height
        // The sides: bright from the very edge in, and the same on all four
        for ((n, p) in listOf("left" to { k: Int -> light(i, k, h / 2) }, "right" to { k: Int -> light(i, w - 1 - k, h / 2) },
                "top" to { k: Int -> light(i, w / 2, k) }, "bottom" to { k: Int -> light(i, w / 2, h - 1 - k) })) {
            assertTrue("$n: nothing dark at the very edge (${p(0)})", p(0) > 150)
            val thick = (0 until 40).count { p(it) > 150 }; assertTrue("$n: thick enough to see, and no more ($thick px of ${w})", thick in 8..14)
            assertTrue("$n: a glow in from it", p(18) in 8..140); assertTrue("$n: and dark again further in (${p(60)})", p(60) < 6)
        }
        // The corners: the line is on the round edge itself, at every angle, and nothing is outside it
        for ((cx, cy, sx, sy) in listOf(listOf(r, r, -1f, -1f), listOf(w - r, r, 1f, -1f), listOf(w - r, h - r, 1f, 1f), listOf(r, h - r, -1f, 1f))) for (deg in listOf(10, 30, 45, 60, 80)) {
            val a = Math.toRadians(deg.toDouble()); fun at(q: Float) = light(i, (cx + sx * q * Math.cos(a)).toInt().coerceIn(0, w - 1), (cy + sy * q * Math.sin(a)).toInt().coerceIn(0, h - 1))
            assertTrue("on the edge at $deg", at(r - 5f) > 150)
            if (deg in 30..60) assertTrue("nothing past it at $deg", at(r + 6f) < 6)
        }
        val sq = frame(null, "frame-square"); assertTrue("a square screen's corner is filled", light(sq, 1, 1) > 150)
        // A window with only its bottom corners round (the PC's)
        val pc = frame(floatArrayOf(0f, 0f, 16f, 16f), "frame-pc", 1600, 1000, 1f)
        assertTrue(light(pc, 1, 1) > 150); assertTrue(light(pc, 1, 998) < 6); assertTrue(light(pc, 0, 500) > 150)
        // In a menu's small picture it is thinner
        val small = frame(null, "frame-menu", 200, 300, 2f); val t = (0 until 40).count { light(small, it, 150) > 150 }; assertTrue("$t", t in 1..4)
        frame(floatArrayOf(r, r, r, r), "frame-pulsing", fx = "beat-frame").let { assertTrue("Pulsing frame too", light(it, 3, 3) < 6) }
    }

    /** (The owner's, 9.2.1: "The big, thick line should stay how it is… The actual neon frame around the album cover shouldn't
     *  be lifting and moving off of it", and its faint outline "shouldn't be detaching at all, just moving with the music") In a
     *  loud song, its bass at the top all the time: the bright line stays on the cover, and its glow swells out with each beat. */
    @Test fun theNeonFrameRoundTheCoverBumpsWithTheMusic() {
        Harness.ctx
        val s = VisState(); val n = s.levels.size
        fun at(t: Float) = Math.exp(-((t % 0.5f) / 0.12f).toDouble()).toFloat().let { b -> FloatArray(n) { i -> if (i < n / 3) 1f else (0.75f - 0.55f * i / n) * (0.55f + 0.45f * b * (0.6f + 0.4f * kotlin.math.sin(i * 0.9f + (t * 2).toInt() * 2.1f))) } }
        fun far(i: BufferedImage, from: Int): List<Int> = (0 until 360 step 5).map { a -> val r = Math.toRadians(a.toDouble())   // how far from the cover's edge it is that light, all round
            (170 downTo 96).firstOrNull { d -> light(i, (200 + d * Math.cos(r)).toInt(), (200 + d * Math.sin(r)).toInt()) > from }?.minus(100) ?: -1 }
        val lines = ArrayList<Int>()
        val outs = ArrayList<Int>(); var t = 0f; var f = 0
        while (t < 4f) { s.step(at(t), false, 1f / 60f); t += 1f / 60f; f++
            if (t > 3f && f % 3 == 0) { val name = "neonring-$f".takeIf { outs.size in listOf(0, 1, 3, 6, 9) }
                val pic = shot(400, 400, 1f, name) { Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    AroundTheCover("ar-neon", s, Color.White, 1f, Dp(200f), Dp(100f)) } }
                lines += far(pic, 170); val glow = far(pic, 20); outs += glow.max()
                glow.forEachIndexed { k, d -> val a = Math.toRadians(k * 5.0)   // (joined to the line all the way out: no gap)
                    for (x in 104..100 + d) assertTrue("a gap at $x, ${k * 5} degrees", light(pic, (200 + x * Math.cos(a)).toInt(), (200 + x * Math.sin(a)).toInt()) > 14) } } }
        assertTrue("the bright line never leaves the cover: $lines", lines.all { it in 3..7 })
        assertTrue("the glow comes back in: $outs", outs.min() <= 14); assertTrue("and moves out: $outs", outs.max() >= 18); assertTrue("not off the screen: $outs", outs.max() <= 40)
    }

    @Test fun yourQueuesHeadingIsWhole() {
        Harness.ctx
        val was = Prefs.text(Themes.PREF)
        try { for (theme in listOf("standard", "rounded")) {
            Harness.ui { Prefs.setText(Themes.PREF, theme) }
            fun head(tap: Boolean, name: String? = null) = shot(800, 140, 2f, name) { Box(Modifier.fillMaxSize().background(Color(0xFF500010))) {
                QHead("Your queues \u00B7 2  \u25BE", "Tap one to switch", "Remove all others", onTitle = if (tap) ({}) else null) {} } }
            val plain = head(false); val tap = head(true, "queues-$theme")
            var differ = 0; for (x in 0 until plain.width) for (y in 0 until plain.height) if (plain.getRGB(x, y) != tap.getRGB(x, y)) differ++
            assertEquals("in $theme, nothing of it is cut", 0, differ)
        } } finally { Harness.ui { Prefs.setText(Themes.PREF, was) } }
    }

    /** (The owner's, 9.2.1: "look at the bottom part of the screen, specifically in the left and right corner… It is kind of bugging
     *  out", and the top ones) A card's video is drawn while the app draws the Neon frame with the screen's round corners. */
    @Test fun aCardsVideoKeepsItsOwnCornersWhileTheScreenIsDrawn() {
        Harness.ctx
        val texts = listOf(LookFx.PICK).associateWith { Prefs.text(it) }; val own = LookFx.ownOn(); val look = Music.look
        val stop = java.util.concurrent.atomic.AtomicBoolean(false); val drawn = java.util.concurrent.atomic.AtomicInteger(0)
        try {
            Harness.ui { Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "frame;notes"); Music.applyLook() }
            val f = movingCard(null, 2.0) { l -> lyricsCard(listOf("Made-up words"), Track("test-corners", "ytm", "A made-up song", "Nobody"), null, false, l) }!!
            // the app's screen, over and over on its own thread, as it is while a card is saved
            val round = floatArrayOf(110f, 110f, 110f, 110f)
            val app = Harness.ui { ImageComposeScene(400, 800, Density(1f)) { Box(Modifier.fillMaxSize().background(Color.Black)) { LookEffects(setOf("frame", "notes"), edge = round) } } }
            val screen = Thread { var t = 0L; while (!stop.get()) { t += 16_000_000; Harness.ui { app.render(t) }; drawn.incrementAndGet() }; Harness.ui { app.close() } }.apply { isDaemon = true; start() }
            val corners = HashSet<List<Int>>()
            for (i in 0 until f.fps * 2) { val p = f.frame(i).toAwtImage(); corners += listOf(4 to 4, f.w - 5 to 4, 4 to f.h - 5, f.w - 5 to f.h - 5).map { (x, y) -> p.getRGB(x, y) } }
            assertTrue("the screen was drawn meanwhile: ${drawn.get()}", drawn.get() > 20)
            assertEquals("every picture has the same corners", 1, corners.size)
            stop.set(true); screen.join(5000)
        } finally { stop.set(true); Harness.ui { texts.forEach { (k, v) -> Prefs.setText(k, v) }; Prefs.set(LookFx.OWN, own); Music.chooseLook(look); Music.applyLook() } }
    }
}
