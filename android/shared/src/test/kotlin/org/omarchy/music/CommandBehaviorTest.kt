package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandBehaviorTest {
    @Test fun twoBehaviorsNamedAsTheOwnerSaid() {
        assertEquals(listOf("next", "now"), DjCommandRules.BEHAVIORS)
        assertEquals("Add next in the queue", DjCommandRules.behaviorName("next"))
        assertEquals("Play now", DjCommandRules.behaviorName("now"))
    }
    @Test fun everyPlayNowLineHasItsUsualOneAndNeverSaysAfter() {
        val now = VoiceReplyRules.LINES.filterKeys { it.endsWith("_now") }
        assertTrue(now.size >= 10)
        for ((k, lines) in now) {
            assertTrue("$k has a usual line", VoiceReplyRules.LINES.containsKey(k.removeSuffix("_now")))
            for (l in lines) assertTrue("$k: $l", !l.contains("after this", ignoreCase = true) && !l.contains("next", ignoreCase = true))
        }
    }
}
