package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whose bio an artist's page shows. */
class ArtistBioRulesTest {
    /** The owner's: Forrest had the bio of FØRREST, a band from Kyiv. */
    @Test fun aNameOnlyCloseIsSomeoneElse() {
        assertFalse(ArtistBioRules.same("Forrest", "FØRREST"))
        assertFalse(ArtistBioRules.same("forrest.", "FØRREST"))
        assertFalse(ArtistBioRules.same("Forrest", "Forrest Frank"))
        assertFalse(ArtistBioRules.same("Joji", "Jojinooo"))
        assertFalse("no name", ArtistBioRules.same("", ""))
    }

    @Test fun theSameNameWrittenAnotherWayIsThem() {
        for ((a, b) in listOf("Forrest" to "forrest.", "Beyonce" to "Beyoncé", "Motley Crue" to "Mötley Crüe", "K.Flay" to "KFlay", "Beatles" to "The Beatles",
            "Florence + The Machine" to "Florence and the Machine", "Hoax" to "HOAX (UK)", "MØ" to "Mø", "米津玄師" to "米津玄師", "The The" to "The The", "!!!" to "!!!"))
            assertTrue("$a = $b", ArtistBioRules.same(a, b))
    }

    @Test fun aPickIsReadBack() {
        assertEquals("genius" to "123", ArtistBioRules.read(ArtistBioRules.genius("123")))
        assertEquals("wiki" to "Forrest Frank: singer", ArtistBioRules.read(ArtistBioRules.wikipedia("Forrest Frank: singer")))
        assertNull(ArtistBioRules.read("")); assertNull(ArtistBioRules.read(ArtistBioRules.NONE)); assertNull(ArtistBioRules.read("genius:"))
    }

    @Test fun anOldBioAndANewPickAreReadAgain() {
        assertTrue("from before the rule", ArtistBioRules.again(0, "", ""))
        assertFalse(ArtistBioRules.again(ArtistBioRules.V, "", ""))
        assertTrue("picked", ArtistBioRules.again(ArtistBioRules.V, "", "genius:1"))
        assertTrue("the pick taken back", ArtistBioRules.again(ArtistBioRules.V, "genius:1", ""))
    }
}
