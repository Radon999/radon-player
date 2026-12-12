package org.omarchy.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MergedAlbumRulesTest {
    private val R = MergedAlbumRules

    @Test fun playsMergedOntoAnAlbumAreTheSongsOnAnyDevice() {
        // merged on the phone, whose copy is on "Outsiders (Sessions)"; the PC's copy is on "Outsiders"
        val notes = mapOf(albumPlayKey("Heart Racing", "Juice WRLD", "Outsiders") to "Outsiders (Sessions)")
        val set = R.merged(notes, emptyMap())
        assertTrue(R.has(set, "Heart Racing", "Juice WRLD", "Outsiders (Sessions)"))
        assertFalse(R.has(set, "Heart Racing", "Juice WRLD", "Goodbye & Good Riddance"))   // never merged: another song's still
        assertFalse(R.has(set, "Lucid Dreams", "Juice WRLD", "Outsiders (Sessions)"))
    }

    @Test fun theNoteForEveryAlbumOfAName() {
        val set = R.merged(mapOf(StrayPlayRules.everyAlbumKey("Glamour of a Food Stamp", "Brick + Mortar") to "Self Care"), emptyMap())
        assertTrue(R.has(set, "Glamour of a Food Stamp", "Brick + Mortar", "Self Care"))
    }

    @Test fun aNameMergedIntoAnotherIsFollowed() {
        val notes = mapOf(albumPlayKey("Nothing Left to Say / Rocks", "Imagine Dragons", "Night Visions") to "Night Visions Live")
        val songs = mapOf(songPickKey("Nothing Left to Say / Rocks", "Imagine Dragons") to "Nothing Left to Say\u0000Imagine Dragons")
        val set = R.merged(notes, songs)
        assertTrue(R.has(set, "Nothing Left to Say", "Imagine Dragons", "Night Visions Live"))
    }

    @Test fun nothingMergedIsNothing() {
        assertFalse(R.has(R.merged(emptyMap(), emptyMap()), "A", "B", "C"))
        assertFalse(R.has(R.merged(mapOf(albumPlayKey("A", "B", "C") to ""), emptyMap()), "A", "B", "C"))   // a note taken away
        assertFalse(R.has(R.merged(mapOf(albumPlayKey("A", "B", "C") to "D"), emptyMap()), "A", "B", ""))
    }
}
