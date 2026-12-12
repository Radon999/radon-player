package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class TagMatchRulesTest {
    private fun t(name: String, album: String) = TagMatchRules.Theirs(name, album)

    @Test fun theOnlyOneIsTheOne() = assertEquals(0, TagMatchRules.pick(listOf(t("05 heart racing", "Outsiders (Sessions)")), "heart racing", "Outsiders"))

    @Test fun noneIsNone() = assertEquals(-1, TagMatchRules.pick(emptyList(), "a", "b"))

    @Test fun theSameFileNameFirst() =
        assertEquals(1, TagMatchRules.pick(listOf(t("x", "Outsiders"), t("heart racing", "Outsiders (Sessions)")), "heart racing", "Outsiders"))

    @Test fun elseTheOneOnTheSameAlbum() =
        assertEquals(1, TagMatchRules.pick(listOf(t("x", "Outsiders (Sessions)"), t("y", " outsiders ")), "z", "Outsiders"))

    @Test fun elseTheFirstEveryTime() =
        assertEquals(0, TagMatchRules.pick(listOf(t("x", "A"), t("y", "B")), "z", "C"))

    @Test fun aChangeThatHasGoneAcrossHoldsNothingOff() {
        val a = TagChange("a", 1.0, "Heart Racing", "Juice WRLD", mapOf("album" to "Outsiders"))
        val b = TagChange("b", 2.0, "Other", "X", mapOf("album" to "Y"))
        assertEquals(listOf(a, b), TagMatchRules.waiting(listOf(a, b), emptySet()))
        assertEquals(listOf(b), TagMatchRules.waiting(listOf(a, b), setOf("a")))
    }
}
