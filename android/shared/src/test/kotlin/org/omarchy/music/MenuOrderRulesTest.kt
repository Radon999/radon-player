package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuOrderRulesTest {
    private val R = MenuOrderRules
    private val stats = listOf("top", "skips", "favorites", "wrapped")

    @Test fun nothingSavedLeavesTheAppsOrder() = assertEquals(stats, R.sorted(stats, emptyList()) { it })

    @Test fun aDropDownIsSortedByYourOrder() =
        assertEquals(listOf("wrapped", "top", "favorites", "skips"), R.sorted(stats, listOf("wrapped", "top", "favorites", "skips")) { it })

    @Test fun anotherDropDownsKeysChangeNothingHere() =
        assertEquals(stats, R.sorted(stats, listOf("eq", "visualizer")) { it })

    @Test fun aNewEntryStaysAfterTheOneItFollows() {
        // "skips" came in a later version: it follows "top" wherever you put "top"
        assertEquals(listOf("wrapped", "favorites", "top", "skips"), R.sorted(stats, listOf("wrapped", "favorites", "top")) { it })
        // a new first entry stays first
        assertEquals(listOf("top", "wrapped", "favorites"), R.sorted(listOf("top", "favorites", "wrapped"), listOf("wrapped", "favorites")) { it })
    }

    @Test fun savingOneDropDownKeepsTheOthers() {
        val now = R.saved(listOf("eq", "visualizer", "top", "skips"), listOf("skips", "top"))
        assertEquals(listOf("eq", "visualizer", "skips", "top"), now)
        assertEquals(now, R.parse(R.write(now)))
    }
}
