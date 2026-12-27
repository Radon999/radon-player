package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistsMatchRulesTest {
    private fun found(url: String) = ArtistPic(url = url, from = "Deezer")
    private fun picked(url: String, at: Double = 0.0) = ArtistPic(url = url, from = "you", mine = true, at = at)

    @Test fun theMainDevicesPictureIsTheOne() {
        val r = ArtistsMatchRules
        assertTrue(r.take(found("a"), found("b"), theyAreMain = true))
        assertFalse("not the other way round", r.take(found("a"), found("b"), theyAreMain = false))
        assertTrue("both picked before the time was noted", r.take(picked("a"), picked("b"), true))
        assertFalse(r.take(picked("a"), picked("b"), false))
        assertTrue("none here", r.take(found("a"), null, true))
        assertFalse("the main device finds its own", r.take(found("a"), null, false))
        assertFalse("it has none: this one's stays", r.take(ArtistPic(), found("b"), true))
        assertFalse("the same already", r.take(found("a"), found("a"), true))
    }

    @Test fun onePickedByHandIsNeverLost() {
        val r = ArtistsMatchRules
        assertFalse("yours, not one the main device found", r.take(found("a"), picked("b"), true))
        assertTrue("…and it goes to the main device", r.take(picked("b"), found("a"), false))
        assertTrue(r.take(picked("b", 20.0), picked("a", 10.0), false))
        assertFalse("the newer one stays", r.take(picked("a", 10.0), picked("b", 20.0), true))
        // both ways round, the two end up with one picture
        for (m in listOf(found("m"), picked("m"), picked("m", 5.0))) for (o in listOf(found("o"), picked("o"), picked("o", 9.0)))
            assertEquals("$m $o", 1, listOf(r.take(m, o, true), r.take(o, m, false)).count { it })
    }

    @Test fun aCreditOfSeveralIsNoArtistOfItsOwn() {
        val listed = setOf("wiz khalifa", "tyler").map { norm(it) }.toSet()
        assertTrue(ArtistsMatchRules.listedAlready("Wiz Khalifa, Made Up", listed))
        assertTrue(ArtistsMatchRules.listedAlready("Wiz Khalifa; Made Up", listed))
        assertFalse(ArtistsMatchRules.listedAlready("Wiz Khalifa", listed))
        assertFalse("a name that stays whole", ArtistsMatchRules.listedAlready("Tyler, The Creator", listed))
        assertFalse("its first artist isn't listed", ArtistsMatchRules.listedAlready("Nobody Known, Wiz Khalifa", listed))
    }

    @Test fun onlyTheMainDevicesNamesAndYourOwn() {
        assertEquals(listOf("Gorillaz", "Only Here"),
            ArtistsMatchRules.asOnMain(listOf("Gorillaz", "Gorillaz Sound System", "Only Here"), setOf(norm("Gorillaz")), setOf(norm("Only Here"))))
        assertEquals("nothing known of the main device", listOf("A"), ArtistsMatchRules.asOnMain(listOf("A"), emptySet(), emptySet()))
    }
}
