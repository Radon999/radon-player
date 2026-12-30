package org.omarchy.music

import androidx.compose.ui.graphics.toAwtImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.*

/** (The owner's, 30 Dec 2026) "A preset should be the whole style and look and everything that comes with it"; a lyrics card
 *  can have the bottom visualizer, as Now playing (or the scene or preset it is in) shows it; and the DJ says nothing about
 *  moods with its Mood sets off. */
class PresetHoldsAllTest {
    private val KEYS = listOf(LookFx.PICK, Vis.NOW, Vis.NOW_BOTTOM, Vis.COLOR, Vis.COLOR_FOR, ClipRules.STYLE, MyPresets.PREF)
    private fun kept(block: () -> Unit) {
        Harness.ctx
        Harness.ui {
            val was = Music.look; val text = KEYS.associateWith { Prefs.text(it) }; val own = LookFx.ownOn(); val dual = Prefs.on(Vis.NOW_DUAL)
            val vib = Prefs.num(VibrancyRules.PREF, 0f); val strong = Prefs.num(Vis.NOW_STRENGTH, 0.5f); val around = Around.style(); val card = LyricsCards.picked()
            try { block() } finally {
                text.forEach { (k, v) -> Prefs.setText(k, v) }; Prefs.set(LookFx.OWN, own); Prefs.set(Vis.NOW_DUAL, dual); Around.set(around); LyricsCards.pick(card)
                Prefs.setNum(VibrancyRules.PREF, vib); Prefs.setNum(Vis.NOW_STRENGTH, strong); Music.coverRgb = null; Music.chooseLook(was)
            }
        }
    }

    @Test fun everythingComesBackWithIt() = kept {
        val bottom = Vis.BOTTOM_STYLES.map { it.first }.first { it.isNotBlank() && it != "off" && Vis.isBottomStyle(it) }
        fun wear(vib: Float, strong: Float, colour: String, clip: String, fx: String) {
            Prefs.setNum(VibrancyRules.PREF, vib); Prefs.setNum(Vis.NOW_STRENGTH, strong); Prefs.setText(ClipRules.STYLE, clip)
            Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, fx); Around.set(""); Prefs.setText(Vis.NOW, bottom); Prefs.set(Vis.NOW_DUAL, false); Vis.setColorFor(bottom, colour)
        }
        wear(0.8f, 0.9f, "fire", LyricsCards.SIMPLE, "rain@ff112233;frame@look")
        val p = MyPresets.save("Holds all test")
        assertTrue("it says so", MyPresets.holds(p).let { "Vibrancy at 80%" in it && "strength (90%)" in it && "each with its colour" in it })
        assertEquals("the one in use", p.key, MyPresets.current(listOf(MyPresets.of(p.key)!!))?.key)
        wear(0.1f, 0.3f, "", "", "fog")
        assertNull("something else now", MyPresets.current(listOf(MyPresets.of(p.key)!!)))
        MyPresets.apply(p.key)
        assertEquals(0.8f, Prefs.num(VibrancyRules.PREF, 0f), 0.001f); assertEquals(0.9f, Vis.nowStrength(), 0.001f)
        assertEquals("the visualizer's own colour", "fire", Vis.colorSet(bottom)); assertEquals(LyricsCards.SIMPLE, Prefs.text(ClipRules.STYLE))
        assertEquals("the effects' colours", setOf("rain@ff112233", "frame@look"), Prefs.text(LookFx.PICK).split(";").toSet())
        // left out of the shuffle: those stay
        wear(0.1f, 0.3f, "", "", "fog"); MyPresets.apply(p.key, setOf("look", "visualizer", "viscolor", "card"))
        assertEquals(0.1f, Prefs.num(VibrancyRules.PREF, 0f), 0.001f); assertEquals(0.3f, Vis.nowStrength(), 0.001f); assertEquals("", Vis.colorSet(bottom)); assertEquals("", Prefs.text(ClipRules.STYLE))
        // one saved before a preset held them: yours stay
        val old = MyPresets.line(p).split("|").take(14).joinToString("|"); Prefs.setText(MyPresets.PREF, old)
        MyPresets.apply(p.key); assertEquals(0.1f, Prefs.num(VibrancyRules.PREF, 0f), 0.001f); assertEquals(0.3f, Vis.nowStrength(), 0.001f)
    }

    /** (The owner's, 30 Dec 2026) A card made with a preset of yours on names it, on the Simple look too, where it said "Card style - Default - Simple". */
    @Test fun aCardNamesThePresetYouAreUsing() = kept {
        val v = Prefs.num(NowSizeRules.VIS_PREF, 100f)
        fun says() = LyricsCards.drawn(null).let { c -> if (c == null) MyPresets.shareLabel() else LyricsCards.shareLabel(c, LyricsCards.asSimpleLook(null, false)) }
        try {
            for (look in listOf(Looks.SIMPLISTIC, "ocean")) {
                Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "rain@ff112233;frame@look"); Prefs.setNum(NowSizeRules.VIS_PREF, 100f); LyricsCards.pick(LyricsCards.LOOK); Music.chooseLook(look)
                MyPresets.save("Made-up neon $look")
                assertEquals(look, "Custom - Made-up neon $look - Preset", says())
                // a size, or another card style picked for one card: neither shows on this one
                Prefs.setNum(NowSizeRules.VIS_PREF, 150f); assertEquals("$look, another size", "Custom - Made-up neon $look - Preset", says())
                LyricsCards.pick(LyricsCards.SIMPLE); assertEquals("$look, another card style", "Custom - Made-up neon $look - Preset", says()); LyricsCards.pick(LyricsCards.LOOK)
                Prefs.setText(LookFx.PICK, "fog;rain"); assertFalse("$look, other effects: ${says()}", says().orEmpty().contains("Made-up neon"))
            }
            assertEquals("the style itself, picked", "Card style - Default - Simplistic", LyricsCards.shareLabel(LyricsCards.simple, LyricsCards.asSimpleLook(LyricsCards.simple, false)))
        } finally { Prefs.setNum(NowSizeRules.VIS_PREF, v) }
    }

    /** (The owner's, 30 Dec 2026) The four sizes are part of a preset of yours, this device's apart from the phone's. */
    @Test fun theSizesComeBackWithItToo() = kept {
        val N = NowSizeRules; val A = UiSizeRules
        val all = Prefs.text(A.PREF); val np = Prefs.text(N.PREF); val v = Prefs.num(N.VIS_PREF, 100f); val c = Prefs.num(N.COVER_PREF, 100f)
        fun size(a: Int, n: Int, vis: Int, cover: Int) { Prefs.setText(A.PREF, "$a"); Prefs.setText(N.PREF, "$n"); Prefs.setNum(N.VIS_PREF, vis.toFloat()); Prefs.setNum(N.COVER_PREF, cover.toFloat()) }
        fun sizes() = listOf(A.percent(Prefs.text(A.PREF)), N.percent(Prefs.text(N.PREF)), N.visPercent(Prefs.num(N.VIS_PREF, 100f)), N.coverPercent(Prefs.num(N.COVER_PREF, 100f)))
        try {
            size(125, 90, 150, 60); val p = MyPresets.save("Sizes test")
            assertTrue(MyPresets.holds(p), "everything 125%" in MyPresets.holds(p) && "the album cover 60%" in MyPresets.holds(p))
            assertEquals("the one in use", p.key, MyPresets.current(listOf(MyPresets.of(p.key)!!))?.key)
            size(100, 100, 100, 100); assertNull(MyPresets.current(listOf(MyPresets.of(p.key)!!)))
            MyPresets.apply(p.key); assertEquals(listOf(125, 90, 150, 60), sizes())
            size(100, 100, 100, 100); MyPresets.apply(p.key, setOf("size")); assertEquals("left out of the shuffle", listOf(100, 100, 100, 100), sizes())
            // one saved on the phone: the PC's sizes stay as they are, and saving over it here keeps the phone's in it
            val phone = PresetMoreRules.Sizes(110, 100, 120, 70)
            val line = MyPresets.line(p).split("|").take(PresetMoreRules.AT) + PresetMoreRules.write(MyPresets.of(p.key)!!.more!!.copy(phone = phone, pc = null))
            Prefs.setText(MyPresets.PREF, line.joinToString("|"))
            size(80, 100, 100, 100); MyPresets.apply(p.key); assertEquals("the phone's sizes aren't put on the PC", listOf(80, 100, 100, 100), sizes())
            MyPresets.save("Sizes test", p.key); val m = MyPresets.of(p.key)!!.more!!
            assertEquals(phone, m.phone); assertEquals(PresetMoreRules.Sizes(80, 100, 100, 100), m.pc)
            // shared by code: without them; a ready-made one: yours stay
            assertNull(PresetMoreRules.read(MyPresets.shareLine(MyPresets.of(p.key)!!).split("|").drop(PresetMoreRules.AT))!!.pc)
            MyPresets.apply("preset-1"); assertEquals(listOf(80, 100, 100, 100), sizes())
            // the shuffle borrows them, and gives them back
            size(100, 100, 130, 100); Prefs.setText(MyPresets.BEFORE, "size-pc=100,100,130,100\nsize-phone=250,50,25,30"); Prefs.set(MyPresets.SHUFFLE, true)
            MyPresets.apply(p.key); assertEquals(listOf(80, 100, 100, 100), sizes())
            MyPresets.apply("preset-1"); assertEquals("one without sizes: the ones you had", listOf(100, 100, 130, 100), sizes())
            MyPresets.apply(p.key); MyPresets.setShuffle(false); assertEquals(listOf(100, 100, 130, 100), sizes())
        } finally { Prefs.set(MyPresets.SHUFFLE, false); Prefs.setText(MyPresets.BEFORE, ""); Prefs.setText(A.PREF, all); Prefs.setText(N.PREF, np); Prefs.setNum(N.VIS_PREF, v); Prefs.setNum(N.COVER_PREF, c) }
    }

    @Test fun theBottomVisualizerIsOnTheCardAsNowPlayingHasIt() = kept {
        val out = java.io.File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        // a made-up purple cover, in a made-up song's file
        val dir = kotlin.io.path.createTempDirectory("cardvis").toFile(); val jpg = java.io.File(dir, "c.jpg"); val flac = java.io.File(dir, "song.flac")
        java.awt.image.BufferedImage(400, 400, java.awt.image.BufferedImage.TYPE_INT_RGB).also { b -> val g = b.createGraphics()
            g.paint = java.awt.GradientPaint(0f, 0f, java.awt.Color(0x4A, 0x20, 0x90), 400f, 400f, java.awt.Color(0x80, 0x38, 0xC8)); g.fillRect(0, 0, 400, 400); g.dispose(); javax.imageio.ImageIO.write(b, "jpg", jpg) }
        val made = runCatching { ProcessBuilder("ffmpeg", "-nostdin", "-loglevel", "error", "-y", "-f", "lavfi", "-i", "sine=d=1", "-i", jpg.path, "-map", "0:a", "-map", "1:v", "-c:v", "copy",
            "-disposition:v", "attached_pic", flac.path).inheritIO().start().waitFor() == 0 }.getOrDefault(false)
        val song = Track("test-cardvis", "ytm", "A made-up song", "Nobody").let { if (made) it.copy(file = flac.path) else it }
        val few = listOf("Made-up words go here", "one line under another"); val many = (1..30).map { "A made-up line of words, number $it" }
        val pick = Vis.BOTTOM_STYLES.map { it.first }.let { all -> all.firstOrNull { it == "neon" } ?: all.first { it.isNotBlank() && it != "off" && Vis.isBottomStyle(it) } }
        fun shot(name: String, words: List<String>, style: MyCard?, vis: Boolean) = lyricsCard(words, song, style, false, visualizer = vis).toAwtImage()
            .also { javax.imageio.ImageIO.write(it, "png", java.io.File(out, "card-yourlook-vis-$name.png")) }
        /** how much of the card changed between two rows, which way its colour went, and the colour there now (red, green, blue) */
        fun change(a: java.awt.image.BufferedImage, b: java.awt.image.BufferedImage, from: Int, to: Int): Triple<Double, IntArray, IntArray> {
            var n = 0; val sum = LongArray(3); val now = LongArray(3); var all = 0
            for (y in from until to step 3) for (x in 0 until a.width step 3) { all++; val p = a.getRGB(x, y); val q = b.getRGB(x, y)
                val d = IntArray(3) { i -> (q shr (16 - 8 * i) and 255) - (p shr (16 - 8 * i) and 255) }
                if (d.maxOf { kotlin.math.abs(it) } > 12) { n++; for (i in 0..2) { sum[i] += d[i].toLong(); now[i] += (q shr (16 - 8 * i) and 255).toLong() } } }
            fun mean(s: LongArray) = IntArray(3) { if (n == 0) 0 else (s[it] / n).toInt() }
            return Triple(n.toDouble() / all, mean(sum), mean(now))
        }
        Simplistic.set(false); Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, ""); Around.set(""); Prefs.set(Vis.NOW_DUAL, false); Prefs.setText(Vis.NOW, pick)
        Prefs.setText(Vis.COLOR_FOR, ""); Prefs.setText(Vis.COLOR, "auto"); Prefs.setNum(Vis.NOW_STRENGTH, 1f)
        Music.chooseLook(Looks.SIMPLISTIC); Music.coverRgb = 0x7030C0; Music.applyLook()
        val plain = shot("off", few, null, false); val with = shot("yours", few, null, true)
        val (low, _, tint) = change(plain, with, 1500, 1920)
        assertTrue("drawn along the bottom ($low)", low > 0.03); if (made) assertTrue("in its purple: ${tint.toList()}", tint[2] > tint[0] && tint[0] > tint[1])
        assertEquals("nothing at the top", 0.0, change(plain, with, 0, 900).first, 0.001)
        // behind many words it is there, fainter
        val behind = change(shot("many-off", many, null, false), shot("many", many, null, true), 1500, 1920).first; assertTrue("behind the words too ($behind)", behind > 0.01)
        // none along the bottom: none on the card
        Prefs.setText(Vis.NOW, "off"); assertFalse(CardVis.has(song, null, false))
        // a scene's card has the scene's, whatever yours is
        val scene = CoverSceneRules.ALL.first { it.below != null && it.below != "slim" }
        val sc = LyricsCards.of(LyricsCards.FROM_SCENE + SceneBookRules.defaultKey(scene.name))
        assertNotNull("a scene is a card style", sc); assertTrue(CardVis.has(song, sc, false))
        assertTrue("the scene's own", change(shot("scene-off", few, sc, false), shot("scene", few, sc, true), 1300, 1920).first > 0.01)
        // a preset's card has the preset's, in the preset's colour
        Prefs.setText(Vis.NOW, pick); Vis.setColorFor(pick, "fire"); val p = MyPresets.save("Card visualizer test"); Vis.setColorFor(pick, ""); Prefs.setText(Vis.NOW, "off")
        val pc = LyricsCards.of(LyricsCards.FROM_PRESET + p.key); assertNotNull(pc); assertTrue(CardVis.has(song, pc, false))
        val (some, warm) = change(shot("preset-off", few, pc, false), shot("preset", few, pc, true), 1500, 1920)
        assertTrue("$some", some > 0.03); assertTrue("fire, not purple: ${warm.toList()}", warm[0] > warm[2])
        // in a clip it moves with the sound, and each moment is the same when asked for again
        Prefs.setText(Vis.NOW, pick)
        fun clip() = movingCard(null, 2.0, { fps -> List(fps * 2) { i -> FloatArray(Spectrum.BANDS) { if (i < fps) 0.05f else 0.9f } } }) { l -> lyricsCard(few, song, null, false, l, visualizer = true) }!!
        fun px(f: ClipFrames, i: Int) = f.frame(i).toAwtImage().let { im -> IntArray(im.width * im.height / 4) { k -> im.getRGB(k % (im.width / 2) * 2, k / (im.width / 2) * 2) } }
        val f = clip(); val quiet = px(f, 5); val loud = px(f, f.fps + 20)
        assertTrue("it moves with the sound", quiet.indices.count { quiet[it] != loud[it] } > 500)
        assertTrue("the same again", quiet.contentEquals(px(clip(), 5)))
        dir.deleteRecursively()
    }

    @Test fun theDjSaysNothingAboutMoodsWithMoodSetsOff() {
        Harness.ctx
        val songs = Harness.files("moodtalk", 6); val on = Dj.moodSetsOn; val t = songs[0]
        Harness.ui { Moods.pick(listOf(t), "Bittersweet") }
        Harness.until("it has its mood") { Moods.of(t) == "Bittersweet" }
        val says = Regex("bittersweet|happy and sad|a little sad|energy \\d+ out of", RegexOption.IGNORE_CASE)
        fun heard() = (1..400).mapNotNull { Dj.songComment(t) }.filter { says.containsMatchIn(it) }
        Dj.historyStandIn = { emptyList() }; Dj.retaste(); Dj.playFrom("the mood talk list", songs)
        try {
            Dj.build(kind = "mix")?.let { Dj.discard(it.id) }   // (it reads your taste first)
            Prefs.set(Dj.MOOD_SETS_KEY, true); assertTrue("on: it can say so", heard().isNotEmpty())
            Prefs.set(Dj.MOOD_SETS_KEY, false); assertEquals("off: never", emptyList<String>(), heard())
            assertTrue("and no set goes by a mood", Dj.ORDER.none { it.startsWith("mood") || it in setOf("journey", "samemood", "opposite") })
        } finally { Prefs.set(Dj.MOOD_SETS_KEY, on); Dj.historyStandIn = null; Dj.retaste(); Dj.playFrom(null, null) }
    }
}
