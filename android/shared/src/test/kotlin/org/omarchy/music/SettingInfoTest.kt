package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SettingInfoTest {
    @Test fun noSettingIsExplainedTwice() {
        val names = SettingInfo.parts.flatMap { it.keys }
        assertEquals(names.groupBy { it }.filter { it.value.size > 1 }.keys, emptySet<String>())
    }

    @Test fun everyExplanationSaysSomething() {
        for ((name, i) in SettingInfo.all) assertTrue("“$name” is explained in under 80 letters", i.text.trim().length >= 80)
    }

    @Test fun phoneAndPcPartsAreAddedOnTheirOwnSide() {
        val i = SettingInfo.all.entries.firstOrNull { it.value.phone.isNotBlank() } ?: return
        assertTrue(i.value.phone.trim() in SettingInfo.of(i.key, true))
        assertTrue(i.value.phone.trim() !in SettingInfo.of(i.key, false) || i.value.phone.trim() in i.value.text)
    }

    /** Every row of Settings with a plain name has its explanation written (the ⓘ would otherwise show only the row's text). */
    @Test fun everySettingsRowIsExplained() {
        val dir = listOf("../core/common/org/omarchy/music/ui", "core/common/org/omarchy/music/ui").map { File(it) }.firstOrNull { it.isDirectory } ?: return
        val text = dir.listFiles { f -> f.name == "Sheets.kt" || f.name.startsWith("Settings") }!!.joinToString("\n") { it.readText() }
        val named = Regex("""(?<![A-Za-z])Line\("([^"$]+)"\s*,""").findAll(text).map { it.groupValues[1] }.toSet()
        val keyed = Regex("""infoKey = "([^"]+)"""").findAll(text).map { it.groupValues[1] }.toSet()
        val missing = (named + keyed).filter { it !in SettingInfo.all }
        assertTrue("no explanation written for: $missing", missing.size <= ALLOWED_MISSING)
    }
    // (set to 0 once every setting's explanation is written)
    private val ALLOWED_MISSING = 0
}
