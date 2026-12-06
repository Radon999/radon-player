package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormerNameRulesTest {
    private val R = FormerNameRules
    private val id = "Imagine Dragons"

    @Test fun aRenamedSongKeepsItsPlays() {
        val got = R.renamed(emptyMap(), "Nothing Left to Say / Rocks", id, "Nothing Left To Say", id)
        assertEquals(mapOf(songPickKey("Nothing Left to Say / Rocks", id) to "Nothing Left To Say\u0000$id"), got)
    }

    @Test fun theSameSongByItsKeyNeedsNoNote() {
        assertTrue(R.renamed(emptyMap(), "nothing left to say", id, "Nothing Left To Say", id).isEmpty())
        assertTrue(R.renamed(emptyMap(), "Song", id, "Song", "").isEmpty())
    }

    @Test fun renamedTwiceEveryOldNameFollows() {
        val one = R.renamed(emptyMap(), "A", id, "B", id)
        val two = R.renamed(one, "B", id, "C", id)
        assertEquals("C\u0000$id", two[songPickKey("A", id)]); assertEquals("C\u0000$id", two[songPickKey("B", id)])
    }

    @Test fun namedBackItIsItselfAgain() {
        val one = R.renamed(emptyMap(), "A", id, "B", id)
        val back = R.renamed(one, "B", id, "A", id)
        assertEquals("", back[songPickKey("A", id)]); assertEquals("A\u0000$id", back[songPickKey("B", id)])
    }

    @Test fun theSongThatStayedKeepsThePlaysOfTheWholeSong() {
        val S = SeparatedRules
        fun own(vararg names: String) = names.map { statsKey(it, id) }.toSet().let { s -> { k: Pair<String, String> -> k in s } }
        // Renamed first, then separated (the owner's): the service still plays "Nothing Left To Say / Rocks"
        val a = SeparatedRules.Pair2(id, "Nothing Left To Say", "Rocks", "f:1")
        val pa = S.picks(listOf(a), { "Nothing Left To Say" to id }, own("Nothing Left To Say", "Rocks"))
        assertEquals("Nothing Left To Say\u0000$id", pa[songPickKey("Nothing Left To Say / Rocks", id)])
        assertTrue("never the song itself, nor the new song", songPickKey("Nothing Left To Say", id) !in pa && songPickKey("Rocks", id) !in pa)
        // Separated, then renamed, and not found by its id any more: by the name before the slash
        val b = SeparatedRules.Pair2(id, "Nothing Left to Say / Rocks", "Rocks", "gone")
        assertEquals("Nothing Left to Say", S.stayedGuess(b))
        val pb = S.picks(listOf(b), { null }, own("Nothing Left To Say", "Rocks"))
        assertEquals("Nothing Left to Say\u0000$id", pb[songPickKey("Nothing Left to Say / Rocks", id)])
        // Not renamed at all: its plays are already its own
        assertTrue(S.picks(listOf(b), { "Nothing Left to Say / Rocks" to id }, own("Nothing Left to Say / Rocks", "Rocks")).keys.none { it == songPickKey("Nothing Left to Say / Rocks", id) })
        // The song that stayed isn't here (another device): nothing guessed
        assertTrue(S.picks(listOf(b), { null }, own()).isEmpty())
        assertEquals(null, S.stayedGuess(SeparatedRules.Pair2("Coldplay", "Army of One", "X Marks the Spot")))
    }
}
