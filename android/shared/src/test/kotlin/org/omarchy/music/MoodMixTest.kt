package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoodMixTest {
    @Test fun theSixMixedListsAndTheirNames() {
        assertEquals(listOf("Happy + Bittersweet", "Sad + Bittersweet", "Happy + Bittersweet + Sad", "Energetic + Groovy",
            "Calm + Groovy", "Calm + Energetic + Groovy"), MoodRules.MIXES.map { MoodRules.mixName(it) })
        assertEquals(listOf("Calm", "Groovy"), MoodRules.mixOf("Calm + Groovy"))
        assertNull(MoodRules.mixOf("Calm"))
        for (m in MoodRules.MIXES) for (x in m) assert(x in MoodRules.ALL)
    }

    @Test fun aMixHasEverySongOnceTakenInTurn() {
        val got = MoodRules.mixSongs(listOf(listOf("a", "b", "c"), listOf("b", "d")), { it })
        assertEquals(listOf("a", "b", "d", "c"), got)
    }
}
