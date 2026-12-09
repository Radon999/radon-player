package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedShareRulesTest {
    private val R = SavedShareRules

    @Test fun aSavedFileIsSortedByItsName() {
        assertEquals("lyrics", R.kind("Believer lyrics.png", false))
        assertEquals("lyrics", R.kind("Believer lyrics (2).png", false))
        assertEquals("card", R.kind("Believer card.png", false))
        assertEquals("card", R.kind("My top albums.png", false))
        assertEquals("clip", R.kind("Believer lyrics.mp4", true))
    }

    @Test fun theTitleDropsTheEndingAndTheCopyNumber() {
        assertEquals("Believer lyrics", R.title("Believer lyrics (3).png"))
        assertEquals("Mr. Brightside card", R.title("Mr. Brightside card.png"))
        assertEquals("1999 (Remastered) card", R.title("1999 (Remastered) card.png"))
    }

    @Test fun eachViewShowsItsOwnKind() {
        assertTrue(R.shows("all", "a.mp4", true))
        assertTrue(R.shows("clip", "a.mp4", true))
        assertFalse(R.shows("card", "a.mp4", true))
        assertTrue(R.shows("lyrics", "a lyrics.png", false))
        assertFalse(R.shows("lyrics", "a card.png", false))
    }

    @Test fun picturesAndVideosAreToldByTheirEnding() {
        assertTrue(R.isVideo("a.MP4")); assertFalse(R.isVideo("a.png"))
        assertTrue(R.isPicture("a.PNG")); assertFalse(R.isPicture("ffmpeg.log"))
    }

    @Test fun headingsCountWhatIsShown() {
        assertEquals("1 CLIP", R.heading("clip", 1))
        assertEquals("12 SAVED", R.heading("all", 12))
        assertEquals("2 LYRICS CARDS", R.heading("lyrics", 2))
    }

    @Test fun threeAcrossOnAPhoneMoreOnAWideWindow() {
        assertEquals(3, R.columns(360f))
        assertEquals(7, R.columns(1000f))
    }
}
