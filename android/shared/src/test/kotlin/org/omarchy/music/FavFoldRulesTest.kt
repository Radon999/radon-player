package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavFoldRulesTest {
    private val R = FavFoldRules
    private val favs = linkedSetOf("Auto mono", "Shuffle", "Look", "Theme")

    @Test fun makeNameFillAndKeep() {
        var f = R.added(emptyList(), "  Car  ")
        f = R.added(f, "Looks")
        f = R.toggled(f, "Car", "Auto mono"); f = R.toggled(f, "Looks", "Look"); f = R.toggled(f, "Looks", "Theme")
        assertEquals(listOf(FavFoldRules.Fold("Car", listOf("Auto mono")), FavFoldRules.Fold("Looks", listOf("Look", "Theme"))), f)
        assertEquals(f, R.parse(R.write(f)))
        assertEquals(setOf("Shuffle"), R.loose(f, favs))
        assertEquals("Looks", R.foldOf(f, "Theme")); assertNull(R.foldOf(f, "Shuffle"))
    }

    @Test fun aSettingIsInOneDropDownOnly() {
        var f = R.added(R.added(emptyList(), "A"), "B")
        f = R.toggled(f, "A", "Look"); f = R.toggled(f, "B", "Look")
        assertEquals(listOf(FavFoldRules.Fold("A", emptyList()), FavFoldRules.Fold("B", listOf("Look"))), f)
        f = R.toggled(f, "B", "Look")
        assertEquals(emptySet<String>(), f.flatMap { it.items }.toSet())
    }

    @Test fun namesAreTidiedAndNeverTwice() {
        val f = R.added(emptyList(), "Car")
        assertEquals(f, R.added(f, "car")); assertEquals(f, R.added(f, "   "))
        assertEquals("Car", R.nameFor(f, "Car", renaming = "Car"))
        assertEquals(listOf(FavFoldRules.Fold("Drive", emptyList())), R.renamed(f, "Car", "Drive"))
        assertEquals(40, R.nameFor(emptyList(), "x".repeat(90))!!.length)
    }

    @Test fun unstarredRemovedMovedDeleted() {
        var f = R.toggled(R.added(R.added(emptyList(), "A"), "B"), "A", "Look")
        assertEquals(emptySet<String>(), R.shown(f[0], setOf("Theme")))   // not starred any more: not shown
        assertEquals(emptyList<String>(), R.without(f, "Look")[0].items)
        assertEquals(listOf("B", "A"), R.moved(f, "A", 1).map { it.name })
        assertEquals(f, R.moved(f, "A", -1))
        f = R.removed(f, "A")
        assertEquals(listOf("B"), f.map { it.name })
        assertEquals(setOf("Look"), R.loose(f, setOf("Look")))   // its settings are loose again
    }

    @Test fun badTextIsRead() {
        assertEquals(listOf(FavFoldRules.Fold("A", listOf("x", "y")), FavFoldRules.Fold("B", emptyList())), R.parse("A\tx\ty\n\n\tz\nB\tx\na\tq"))
    }
}
