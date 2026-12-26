package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.0.1) One artist under several of a service's profiles is listed once in a search. */
class SearchArtistRulesTest {
    @Test fun theSameArtistIsListedOnce() {
        val found = listOf("Cal Scruby", "Cal Scrubby", "Lil Scrappy", "Calboy", "Cal Scruby", "Kal Banx")
        assertEquals(listOf("Cal Scruby", "Lil Scrappy", "Calboy", "Kal Banx"), SearchArtistRules.once(found) { it })
    }

    @Test fun shortNamesThatDifferByADoubledLetterAreTwoArtists() =
        assertEquals(listOf("Ana", "Anna", "Mika", "Mikka"), SearchArtistRules.once(listOf("Ana", "Anna", "Mika", "Mikka")) { it })

    @Test fun caseAndMarksDoNotMakeAnother() =
        assertEquals(listOf("Beyoncé"), SearchArtistRules.once(listOf("Beyoncé", "BEYONCE")) { it })
}
