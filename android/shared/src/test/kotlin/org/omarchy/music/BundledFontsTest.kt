package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BundledFontsTest {
    @Test fun aThemeHasTwentyFontsToChooseFrom() {
        assertEquals(20, ThemeSpecRules.FONTS.size)
        assertEquals(20, ThemeSpecRules.FONTS.map { it.first }.distinct().size)
        assertEquals(20, ThemeSpecRules.FONTS.map { it.second }.distinct().size)
    }

    @Test fun everyFontsFilesAreInTheApp() {
        val dir = listOf("../core/fonts-assets", "core/fonts-assets").map { File(it) }.firstOrNull { it.isDirectory } ?: return
        for (f in BundledFonts.ALL) for ((path, _) in BundledFonts.files(f)) {
            val file = File(dir, path)
            assertTrue("$path is missing", file.isFile && file.length() > 10_000)
        }
        assertTrue(File(dir, "fonts/LICENSES.txt").readText().contains("SIL Open Font License"))
        // (and no file left over that no font names)
        assertEquals(19, BundledFonts.ALL.size)
        val named = BundledFonts.ALL.flatMap { f -> BundledFonts.files(f).map { it.first.substringAfter('/') } }.toSet() + "LICENSES.txt"
        assertEquals(emptyList<String>(), File(dir, "fonts").list()!!.filter { it !in named })
    }

    /** Themes made before name "serif", "mono" and "cursive": those keys are still fonts, now ones the app brings. */
    @Test fun olderThemesFontsAreStillFonts() {
        for (k in listOf("sans", "serif", "mono", "cursive")) assertTrue(k, ThemeSpecRules.FONTS.any { it.first == k })
        assertEquals("fonts/lora-regular.ttf", BundledFonts.files(BundledFonts.of("serif")!!).first().first)
    }

    @Test fun aThemeKeepsABroughtFontThroughItsCode() {
        val s = ThemeSpec(key = ThemeSpecRules.PREFIX + "x", name = "Mine", font = "poppins", titleFont = "pacifico")
        val back = ThemeSpecRules.decode(ThemeSpecRules.encode(s))
        assertEquals("poppins", back?.font); assertEquals("pacifico", back?.titleFont)
    }
}
