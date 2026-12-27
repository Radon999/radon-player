package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class OneArtistRulesTest {
    private val R = OneArtistRules
    @Test fun everyArtistIsOffered() {
        assertEquals(listOf("Cavetown", "beabadoobee"), R.names("Cavetown, beabadoobee"))
        assertEquals(listOf("A One", "B Two", "C Three"), R.names("A One, B Two, C Three"))
        assertEquals(listOf("A One", "B Two", "C Three"), R.names("A One, B Two feat. C Three"))
        assertEquals(listOf("Surfaces", "Quinn XCII"), R.names("Surfaces & Quinn XCII"))
        assertEquals("a duo among others can be picked too", listOf("Hall", "Oates", "Somebody", "Hall & Oates"), R.names("Hall & Oates, Somebody"))
        assertEquals(listOf("Tyler, The Creator", "Kali Uchis"), R.names("Tyler, The Creator, Kali Uchis"))
        assertEquals(listOf("Mumford & Sons", "Baaba Maal"), R.names("Mumford & Sons, Baaba Maal"))
    }
    @Test fun asksOnlyWhenItHasTo() {
        assertEquals(OneArtistRules.Ask("Cavetown, beabadoobee"), R.about("Cavetown, beabadoobee", "Cavetown, beabadoobee", "Cavetown"))
        assertEquals("listed under one of them: that one", OneArtistRules.Write(mapOf("artist" to "Cavetown")), R.about("cavetown", "Cavetown, beabadoobee", "Cavetown"))
        assertEquals(OneArtistRules.Ask("Cavetown, beabadoobee"), R.about("Somebody Else", "Cavetown, beabadoobee", ""))
        assertEquals(OneArtistRules.Write(emptyMap()), R.about("Bad Suns", "Bad Suns", "Bad Suns"))
        assertEquals("a compilation's album artist stays", OneArtistRules.Write(emptyMap()), R.about("Bad Suns", "Bad Suns", "Various Artists"))
        assertEquals(OneArtistRules.Write(mapOf("albumartist" to "Bad Suns")), R.about("Bad Suns", "Bad Suns", "Bad Suns, Other"))
        assertEquals(OneArtistRules.Write(emptyMap()), R.about("x", "Mumford & Sons", "Mumford & Sons"))
    }
    @Test fun theTaggersListHasEveryArtistNamed() {
        assertEquals(listOf("Internet Money", "Trippie Redd", "Diplo", "Juice WRLD"),
            R.named(listOf(Triple("Blastoff (feat. Juice WRLD)", "Internet Money, Trippie Redd, Diplo, Juice WRLD", "Internet Money"))))
        assertEquals("named only in the title", listOf("Internet Money", "Juice WRLD"), R.named(listOf(Triple("Blastoff [ft. Juice WRLD]", "Internet Money", "Various Artists"))))
        assertEquals("most songs' first", listOf("B Two", "A One"), R.named(listOf(Triple("x", "A One, B Two", ""), Triple("y", "B Two", "B Two"))))
        assertEquals(emptyList<String>(), R.named(listOf(Triple("x", "Unknown artist", ""))))
    }
    @Test fun bothTagsAreWritten() {
        assertEquals(mapOf("artist" to "beabadoobee", "albumartist" to "beabadoobee"), R.changes("Cavetown, beabadoobee", "Cavetown", "beabadoobee"))
        assertEquals(mapOf("artist" to "Cavetown"), R.changes("Cavetown, beabadoobee", "Cavetown", "Cavetown"))
        assertEquals(mapOf("artist" to "Cavetown", "albumartist" to "Cavetown"), R.changes("Cavetown, beabadoobee", "", "Cavetown"))
    }
}
