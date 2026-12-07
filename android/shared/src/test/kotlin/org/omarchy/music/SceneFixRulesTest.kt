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
        var s = R.set("", "a:saint motel|voyeur", SceneFixRules.Fix(4))
        s = R.set(s, "s:infotain me|ochre", R.fix(4, listOf(16, 11)))
        assertEquals(mapOf("a:saint motel|voyeur" to SceneFixRules.Fix(4), "s:infotain me|ochre" to SceneFixRules.Fix(4, listOf(16, 11))), R.parse(s))
        s = R.set(s, "a:saint motel|voyeur", SceneFixRules.Fix(2))
        assertEquals(SceneFixRules.Fix(2), R.parse(s)["a:saint motel|voyeur"]); assertEquals(2, R.parse(s).size)
        s = R.set(s, "a:saint motel|voyeur", null)
        assertEquals(mapOf("s:infotain me|ochre" to SceneFixRules.Fix(4, listOf(16, 11))), R.parse(s))
        assertEquals("", R.set(s, "s:infotain me|ochre", null))
    }
    @Test fun twoDevicesLinesTogetherTheLaterCounts() {
        assertEquals(mapOf("a:x|y" to SceneFixRules.Fix(7)), R.parse("a:x|y\t3\na:x|y\t7"))
        assertEquals(emptyMap<String, SceneFixRules.Fix>(), R.parse("nonsense\na:x|y\t99\n\t4\na:x|y\t3,x"))
    }
    @Test fun subColoursAreUpToTwoEachOnceNeverTheMainOne() {
        assertEquals(SceneFixRules.Fix(4, listOf(16, 11)), R.fix(4, listOf(4, 16, 16, 11, 5)))
        assertEquals(listOf(16), R.toggled(emptyList(), 16, 4)); assertEquals(emptyList<Int>(), R.toggled(listOf(16), 16, 4))
        assertEquals("the main colour is never a sub-colour", emptyList<Int>(), R.toggled(emptyList(), 4, 4))
        assertEquals("no room for a third", listOf(16, 11), R.toggled(listOf(16, 11), 5, 4))
        // the backdrop: the main colour, then the sub-colours, top to bottom; none without sub-colours (the cover's own stay)
        assertEquals(listOf(R.rgb(4), R.rgb(16), R.rgb(11)), SceneFixRules.Fix(4, listOf(16, 11)).bands); assertNull(SceneFixRules.Fix(4).bands)
        assertEquals("Very pale, with Pink and Teal", SceneFixRules.Fix(4, listOf(16, 11)).said)
    }
    @Test fun anAlbumsSongsShareTheCorrectionASongWithNoAlbumHasItsOwn() {
        assertEquals(R.key("saint motel", "voyeur", "Cold Cold Man", "Saint Motel"), R.key("saint motel", "voyeur", "Puzzle Pieces", "Saint Motel"))
        assertEquals("s:" + statsKey("Lone", "Other Voices").let { it.first + "|" + it.second }, R.key("other voices", "", "Lone", "Other Voices"))
    }
    @Test fun whatIsSaid() {
        assertEquals("“Infotain Me” is taken as Very pale from now on, with the rest of its album", R.saidText("Infotain Me", SceneFixRules.Fix(4), true))
        assertEquals("“Lone” is taken as Pink from now on", R.saidText("Lone", SceneFixRules.Fix(16), false))
        assertEquals("1 song put in Queued colour corrections (Utilities)", R.addedText(1)); assertEquals("Already in Queued colour corrections", R.addedText(0))
        assertEquals("Saint Motel · corrected to Very pale", R.rowText("Saint Motel", SceneFixRules.Fix(4), true))
    }
}
