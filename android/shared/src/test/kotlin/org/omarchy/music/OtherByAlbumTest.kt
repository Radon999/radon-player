package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.3, the owner's) Songs of nearly the same name are told apart by their album, and by nothing else. */
class OtherByAlbumTest {
    private fun t(title: String, album: String = "", secs: Double = 233.0, artist: String = "Last Dinosaurs") = Track(title + album, "td", title, artist, album, secs)

    @Test fun twoAlbumsTwoSongs() {
        val a = t("Take Your Time", "Wellness"); val b = t("Take Your Txme", "WELLNXSS")
        assertFalse(maybeSame(a, b)); assertFalse(maybeSame(b, a))
        assertFalse("a sync brings it over", SyncMatchRules.same(a, b))
    }

    @Test fun nearlyTheSameNameIsStillOneSongOtherwise() {
        assertTrue("one album", maybeSame(t("Take Your Time", "Wellness"), t("Take Your Tme", "Wellness")))
        assertTrue("its editions are one album", maybeSame(t("Take Your Time", "Wellness"), t("Take Your Tme", "Wellness (Deluxe Edition)")))
        assertTrue(maybeSame(t("Take Your Time", "Wellness"), t("Take Your Tme", "Wellness (Special Edition)")))
        assertTrue("no album said", maybeSame(t("Take Your Time", "Wellness"), t("Take Your Tme")))
        assertTrue("its single", maybeSame(t("Take Your Time", "Wellness"), t("Take Your Tme", "Take Your Time - Single")))
        assertTrue(SyncMatchRules.same(t("Take Your Time", "Wellness"), t("Take Your Tme", "Wellness")))
    }

    @Test fun theSameNameIsMatchedAsBefore() {
        assertFalse(otherByAlbum(t("Oxygen", "One"), t("Oxygen", "Two")))
        assertTrue(maybeSame(t("Don't Stop", "One"), t("Dont Stop", "Two")))
        assertTrue(maybeSame(t("Take Your Time", "Wellness"), t("Take Your Time (Remastered)", "Another")))
    }

    @Test fun theOneOnItsAlbumIsDownloaded() {
        val x = t("Take Your Txme", "WELLNXSS"); val right = t("Take Your Time", "Wellness", 236.0)
        assertEquals(right, YouTubeMatchRules.best(t("Take Your Time", "Wellness"), listOf(x, right)).first())
        assertEquals(x, YouTubeMatchRules.best(t("Take Your Txme", "WELLNXSS"), listOf(right, x)).first())
        assertTrue("with nothing better it is still found", YouTubeMatchRules.score(t("Colour", "Red"), t("Color", "Blue")) > 0)
    }
}
