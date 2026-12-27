package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

/** (9.1.2, the owner's: 3,742 songs on the phone and 3,740 on the PC) The songs counted on one device only, by name. */
class LibraryApartTest {
    private fun s(title: String, artist: String, streamed: Boolean = false) = Track(title + artist + streamed, if (streamed) "ytm" else "file", title, artist)
    private fun apart(a: List<Track>, b: List<Track>) = LibraryMatchRules.apart(a, b, { it.title }, { it.artist }, { it.source != "file" })

    @Test fun theTwoOnThePhoneAreNamed() {
        val both = (1..50).map { s("Song $it", "Artist") }
        val phone = both + s("Extra", "Somebody, Guest", true) + s("Song 3", "Artist", true)
        val a = apart(phone, both)
        assertEquals(listOf("Song 3 · Artist (streaming)", "Extra · Somebody (streaming)"), a.here)
        assertEquals(emptyList<String>(), a.there)
        assertEquals("Counted only on this phone: Song 3 · Artist (streaming), Extra · Somebody (streaming).", LibraryMatchRules.apartShort(a, "phone", "the PC"))
        assertEquals(a.here, apart(both, phone).there)
    }

    @Test fun aSecondCopyAndASongNamedAnotherWay() {
        val a = apart(listOf(s("Ruby", "Twenty One Pilots"), s("Ruby", "Twenty One Pilots"), s("Jon Bellion - Graveyard", "Unknown artist")),
            listOf(s("Ruby", "Twenty One Pilots"), s("Graveyard", "Jon Bellion"), s("Only There", "X")))
        assertEquals(listOf("Ruby · Twenty One Pilots (one more copy)"), a.here)
        assertEquals(listOf("Only There · X (a file)"), a.there)
    }

    @Test fun theSameOnBothSaysNothing() {
        val l = listOf(s("A", "B"), s("C", "D", true))
        assertEquals("", LibraryMatchRules.apartShort(apart(l, l), "PC", "the phone"))
        assertEquals("", LibraryMatchRules.apartText(apart(l, l), "PC", "the phone"))
    }

    @Test fun manyAreCutShortOnTheLine() {
        val a = apart((1..6).map { s("S$it", "A") }, emptyList())
        assertEquals("Counted only on this PC: S1 · A (a file), S2 · A (a file), S3 · A (a file) and 3 more (ⓘ).", LibraryMatchRules.apartShort(a, "PC", "the phone"))
    }
}
