package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import java.io.DataInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.C
import org.omarchy.music.ui.NowVisOver
import org.omarchy.music.ui.Vis
import org.omarchy.music.ui.VisState

/** (9.2.2) What is drawn at every frame stays quick: no function of the effects or visualizers is too long to be compiled (Java stops at
 *  8,000 bytes, Android at 10,000 instructions: longer ones are worked out the slow way for good, as drawVis and eight more were),
 *  a look is put on in one go, and a switch only redraws what reads it. */
class DrawnEachFrameTest {
    /** The functions of a class file, each with the length of its code. */
    private fun methods(d: DataInputStream): List<Pair<String, Int>> {
        d.readInt(); d.readInt()
        val n = d.readUnsignedShort(); val utf = arrayOfNulls<String>(n)
        var i = 1
        while (i < n) {
            when (val tag = d.readUnsignedByte()) {
                1 -> utf[i] = d.readUTF()
                3, 4, 9, 10, 11, 12, 17, 18 -> d.readInt()
                5, 6 -> { d.readLong(); i++ }
                7, 8, 16, 19, 20 -> d.readUnsignedShort()
                15 -> { d.readUnsignedByte(); d.readUnsignedShort() }
                else -> error("tag $tag")
            }
            i++
        }
        d.readUnsignedShort(); d.readUnsignedShort(); d.readUnsignedShort()
        repeat(d.readUnsignedShort()) { d.readUnsignedShort() }
        val out = ArrayList<Pair<String, Int>>()
        for (kind in 0..1) repeat(d.readUnsignedShort()) {
            d.readUnsignedShort(); val name = utf[d.readUnsignedShort()].orEmpty(); d.readUnsignedShort()
            repeat(d.readUnsignedShort()) {
                val attr = utf[d.readUnsignedShort()]; val len = d.readInt(); val b = ByteArray(len); d.readFully(b)
                if (kind == 1 && attr == "Code") out += name to java.nio.ByteBuffer.wrap(b).getInt(4)
            }
        }
        return out
    }

    @Test fun nothingDrawnEachFrameIsTooLongToBeCompiled() {
        val at = Class.forName("org.omarchy.music.ui.EffectsKt").getResource("EffectsKt.class")!!
        val all = ArrayList<Triple<String, String, Int>>()
        fun take(name: String, s: java.io.InputStream) = methods(DataInputStream(s.buffered())).forEach { (m, n) -> all += Triple(name, m, n) }
        if (at.protocol == "file") File(at.toURI()).parentFile.listFiles()!!.filter { it.name.endsWith(".class") }.forEach { f -> f.inputStream().use { take(f.name, it) } }
        else java.util.jar.JarFile((at.openConnection() as java.net.JarURLConnection).jarFile.name).use { j ->
            j.entries().asSequence().filter { it.name.startsWith("org/omarchy/music/ui/") && it.name.endsWith(".class") }.forEach { e -> j.getInputStream(e).use { take(e.name.substringAfterLast('/'), it) } } }
        val drawn = all.filter { (_, m, _) -> m.startsWith("drawFx") || m.startsWith("drawVis") || m.startsWith("drawAround") || m == "drawSlim" }
        assertTrue("the drawing functions were found: ${drawn.size}", drawn.size > 40)
        println("LONGEST DRAWN: " + drawn.sortedByDescending { it.third }.take(12).joinToString { "${it.second} ${it.third}" })
        println("LONGEST SCREENS: " + all.sortedByDescending { it.third }.take(12).joinToString { "${it.first} ${it.second} ${it.third}" })
        assertEquals("too long to be compiled", emptyList<String>(), drawn.filter { it.third >= 8000 }.map { "${it.first} ${it.second} ${it.third}" })
    }

    /** What reads it is told only of what is another value in the end. */
    private fun told(read: () -> Unit, change: () -> Unit): Boolean {
        val seen = HashSet<Any>(); var hit = false
        Snapshot.sendApplyNotifications()
        val snap = Snapshot.takeSnapshot { seen += it }
        try { snap.enter { read() } } finally { snap.dispose() }
        val h = Snapshot.registerApplyObserver { set, _ -> if (set.any { it in seen }) hit = true }
        try { change(); Snapshot.sendApplyNotifications() } finally { h.dispose() }
        return hit
    }

    /** (The one over the cover is worked out once and shown twice: the first try at that went round in circles and stopped the app, and
     *  only the build's pictures of the app showed it.) */
    @Test fun everyVisualizerOverTheCoverIsDrawn() {
        val bad = ArrayList<String>()
        for (style in Vis.MIDDLE_STYLES.map { it.first }) runCatching {
            val seen = listOf(0.2f, 1f).map { strength ->
                val s = VisState().also { v -> for (i in v.levels.indices) { v.levels[i] = 0.7f; v.peaks[i] = 0.8f }; v.hist.forEach { h -> h.fill(0.6f) } }
                val scene = Harness.ui { ImageComposeScene(300, 300, Density(1f)) { Box(Modifier.fillMaxSize().background(Color.Black)) { NowVisOver(style, s, Color.Red, strength, Modifier.fillMaxSize()) } } }
                try {
                    val img = Harness.ui { scene.render(0L); scene.render(40_000_000L).toComposeImageBitmap().toAwtImage() }
                    var lit = 0L; for (y in 0 until 300) for (x in 0 until 300) { val p = img.getRGB(x, y); lit += (p shr 16 and 255) + (p shr 8 and 255) + (p and 255) }
                    lit
                } finally { Harness.ui { scene.close() } }
            }
            if (seen[0] == 0L) bad += "$style: nothing drawn"
            if (seen[1] <= seen[0]) bad += "$style: no brighter at full strength $seen"
        }.onFailure { bad += "$style: $it" }
        assertEquals("", bad.joinToString("; ").take(1500))
    }

    @Test fun aLookIsPutOnInOneGo() = Harness.ui {
        val was = C.accent; val other = was.copy(alpha = 0.5f)
        try {
            assertTrue("another colour is shown", told({ C.accent }) { C.together { C.accent = other } })
            assertEquals(other, C.accent)
            var inside = other
            assertEquals("set to something else on the way and back: nothing is drawn again", false,
                told({ C.accent }) { C.together { C.accent = was; inside = C.accent; C.accent = other } })
            assertEquals("while it is put on, what was just set is what is read", was, inside)
            runCatching { C.together { C.accent = was; error("made up") } }
            assertEquals("one that fails half way doesn't leave the colours stuck", was, C.accent)
            C.accent = other; assertEquals(other, C.accent)
        } finally { C.accent = was }
    }

    @Test fun aSwitchRedrawsOnlyWhatReadsIt() = Harness.ui {
        val a = "test_drawn_a"; val b = "test_drawn_b"
        try {
            Prefs.setText(a, "one")
            assertTrue("its own change is seen", told({ Prefs.text(a) }) { Prefs.setText(a, "two") })
            assertEquals("another's isn't", false, told({ Prefs.text(a) }) { Prefs.setText(b, "x") })
            assertEquals("nor the same again", false, told({ Prefs.text(a) }) { Prefs.setText(a, "two") })
            assertTrue("one never set is seen when it is", told({ Prefs.on("test_drawn_c") }) { Prefs.set("test_drawn_c", true) })
            assertTrue("and taken away", told({ Prefs.text(a) }) { Prefs.unset(a) })
            assertTrue("all of them: any change", told({ Prefs.all() }) { Prefs.setText(b, "y") })
        } finally { listOf(a, b, "test_drawn_c").forEach { Prefs.unset(it) } }
    }

    @Test fun switchesChangedQuicklyAreAllInTheFile() {
        val dir = java.nio.file.Files.createTempDirectory("radon-soon").toFile()
        val s = PrefsStore(Ctx(dir, File(dir, "cache").apply { mkdirs() }), "switches")
        for (i in 0..300) s.put("slider", i.toFloat())
        s.put("on", true)
        val until = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < until && !(File(dir, "switches.json").takeIf { it.exists() }?.readText() ?: "").contains("\"on\"")) Thread.sleep(30)
        val text = File(dir, "switches.json").readText()
        assertTrue(text, text.contains("300.0") && text.contains("\"on\":true"))
    }
}
