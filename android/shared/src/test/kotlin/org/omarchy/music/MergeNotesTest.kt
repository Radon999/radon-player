package org.omarchy.music

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class MergeNotesTest {
    private val zero = songPickKey("Zero (From the Original Motion Picture \"Ralph Breaks The Internet\")", "Imagine Dragons")
    private val other = songPickKey("N.P.D", "Some Band")
    private val songs = mapOf(zero to "Zero\u0000Imagine Dragons", other to "NPD\u0000Some Band", songPickKey("Gone", "X") to "")
    private val albums = mapOf(zero + "|*" to "Origins", zero + "|ralph breaks the internet" to "Origins",
        albumPlayKey("Believer", "Imagine Dragons", "Believer - Single") to "Evolve")

    @Test fun `every remembered merge is listed once, with where its plays go`() {
        val l = MergeNotes.list(songs, albums)
        assertEquals(3, l.size)
        val z = l.first { it.key == zero }
        assertEquals("Zero — Imagine Dragons · on Origins", MergeNotes.toName(z))
        assertEquals("zero — imaginedragons", MergeNotes.fromName(z))
        val b = l.first { it.isAlbum }
        assertEquals("counted on Evolve", MergeNotes.toName(b))
        assertTrue("believer" in MergeNotes.fromName(b))
    }

    @Test fun `a note taken away goes with its album notes, the others stay`() {
        val l = MergeNotes.list(songs, albums)
        val (s, a) = MergeNotes.remove(songs, albums, l.filter { it.key == zero })
        assertTrue(zero !in s); assertTrue(other in s)
        assertEquals(1, a.size)   // only Believer's is left
        assertEquals(2, MergeNotes.list(s, a).size)
    }

    @Test fun `an album note alone is taken away alone`() {
        val l = MergeNotes.list(songs, albums)
        val (s, a) = MergeNotes.remove(songs, albums, l.filter { it.isAlbum })
        assertEquals(songs, s); assertEquals(2, a.size)
    }

    @Test fun `nothing picked changes nothing`() {
        assertEquals(songs to albums, MergeNotes.remove(songs, albums, emptyList()))
    }

    @Test fun `a merge's two notes for one album are one row, and go together`() {
        val (_, onto) = StrayPlayRules.merge("I Bet My Life", "Imagine Dragons", "Smoke + Mirrors (Deluxe)", "I Bet My Life", "Imagine Dragons", "Reflections")
        assertEquals(2, onto.size)
        val a = onto.toMap()
        val l = MergeNotes.list(emptyMap(), a)
        assertEquals(1, l.size)
        assertEquals(emptyMap<String, String>(), MergeNotes.remove(emptyMap(), a, l).second)
    }
}
