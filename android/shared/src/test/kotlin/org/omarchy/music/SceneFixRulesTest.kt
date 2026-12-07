package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SceneFixRulesTest {
    private val R = SceneFixRules

    @Test fun aColourPickedIsTakenAsThatColour() {
        // (the app uses the picked colour's own colour for the cover: it must be read as that colour, each of the seventeen)
        for (i in 0 until R.COUNT) assertEquals(R.name(i), i, CoverSceneRules.slot(R.rgb(i)))
        assertEquals(17, R.COUNT)
        assertEquals("Red", R.takenAs(0xD8201C)); assertNull(R.takenAs(null))
    }
    @Test fun aCorrectionIsKeptChangedAndTakenAway() {
        var s = R.set("", "a:saint motel|voyeur", 4)
        s = R.set(s, "s:infotain me|saint motel", 16)
        assertEquals(mapOf("a:saint motel|voyeur" to 4, "s:infotain me|saint motel" to 16), R.parse(s))
        s = R.set(s, "a:saint motel|voyeur", 2)
        assertEquals(2, R.parse(s)["a:saint motel|voyeur"]); assertEquals(2, R.parse(s).size)
        s = R.set(s, "a:saint motel|voyeur", null)
        assertEquals(mapOf("s:infotain me|saint motel" to 16), R.parse(s))
        assertEquals("", R.set(s, "s:infotain me|saint motel", null))
    }
    @Test fun twoDevicesLinesTogetherTheLaterCounts() {
        assertEquals(mapOf("a:x|y" to 7), R.parse("a:x|y\t3\na:x|y\t7"))
        assertEquals(emptyMap<String, Int>(), R.parse("nonsense\na:x|y\t99\n\t4"))
    }
    @Test fun anAlbumsSongsShareTheCorrectionASongWithNoAlbumHasItsOwn() {
        assertEquals(R.key("saint motel", "voyeur", "Cold Cold Man", "Saint Motel"), R.key("saint motel", "voyeur", "Puzzle Pieces", "Saint Motel"))
        assertEquals("s:" + statsKey("Lone", "Other Voices").let { it.first + "|" + it.second }, R.key("other voices", "", "Lone", "Other Voices"))
    }
    @Test fun whatIsSaid() {
        assertEquals("“Infotain Me” is taken as Very pale from now on, with the rest of its album", R.saidText("Infotain Me", 4, true))
        assertEquals("“Lone” is taken as Pink from now on", R.saidText("Lone", 16, false))
        assertEquals("1 song put in Queued colour corrections (Utilities)", R.addedText(1)); assertEquals("Already in Queued colour corrections", R.addedText(0))
        assertEquals("Saint Motel · corrected to Very pale", R.rowText("Saint Motel", 4, true))
    }
}
