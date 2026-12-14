package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class CardFavRulesTest {
    @Test fun favouritePresetsAndScenesAreFavouriteCardsToo() {
        val all = CardFavRules.all(setOf("card-3", "from-preset:preset-9"), setOf("preset-9", "mypreset-a"), setOf("d:Eclipse", "c:s3"))
        assertEquals(listOf("card-3", "from-preset:preset-9", "from-preset:mypreset-a", "from-scene:d:Eclipse", "from-scene:c:s3"), all.toList())
    }
    @Test fun takenOffInTheCardMenuIsTakenOffWhereItCameFrom() {
        val (own, presets, scenes) = CardFavRules.without(listOf("card-3", "from-preset:preset-9", "from-scene:d:Eclipse"),
            setOf("card-3", "card-4", "from-preset:preset-9"), setOf("preset-9", "preset-2"), setOf("d:Eclipse", "c:s3"))
        assertEquals(setOf("card-4"), own); assertEquals(setOf("preset-2"), presets); assertEquals(setOf("c:s3"), scenes)
    }
    @Test fun yourLookSaysWhatItIs() {
        assertEquals("Your look", CardFavRules.lookLabel(null))
        assertEquals("Your look: Eclipse", CardFavRules.lookLabel("Eclipse"))
    }
    @Test fun aCardInAStyleFromTheMenuSaysWhatItIs() {
        val R = ShareLabelRules
        assertEquals("Preset - Default - Aurora", R.style("from-preset:preset-4", "Aurora"))
        assertEquals("Preset - Custom - Mine", R.style("from-preset:mypreset-abc", "Mine"))
        assertEquals("Scene - Default - Eclipse", R.style("from-scene:d:Eclipse", "Eclipse"))
        assertEquals("Energy scene - Custom - Rave", R.style("from-scene:c:s3", "Rave", energy = true))
        assertEquals("Card style - Default - Synthwave", R.style("card-1", "Synthwave"))
        assertEquals("Card style - Custom - Mine", R.style("mycard-x1", "Mine"))
        assertEquals(null, R.style("mycard-x1", " "))
    }
}
