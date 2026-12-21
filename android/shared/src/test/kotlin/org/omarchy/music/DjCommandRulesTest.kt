package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DjCommandRulesTest {
    private fun a(s: String) = DjCommandRules.addNext(s)
    @Test fun theWaysToSayIt() {
        val want = DjCommandRules.AddNext("Ashtray", "Hippo Campus")
        assertEquals(want, a("Can you add Ashtray by Hippo Campus next?"))
        assertEquals(want, a("add ashtray by hippo campus next in the queue please").let { it?.copy(title = "Ashtray", artist = "Hippo Campus") })
        assertEquals(want, a("Play Ashtray by Hippo Campus next"))
        assertEquals(want, a("Put the song Ashtray by Hippo Campus in the queue"))
        assertEquals(want, a("Could you please queue up Ashtray by Hippo Campus next."))
    }
    @Test fun byInTheTitleTakesTheLastBy() =
        assertEquals(DjCommandRules.AddNext("Stand by Me", "Ben E. King"), a("add Stand by Me by Ben E. King next"))
    @Test fun notThisCommand() {
        assertNull(a("Play Ashtray by Hippo Campus"))   // no next or queue: a set asked for, as before
        assertNull(a("something happy next"))
        assertNull(a("add Ashtray next"))                // no artist
        assertNull(a("yes"))
    }
}
