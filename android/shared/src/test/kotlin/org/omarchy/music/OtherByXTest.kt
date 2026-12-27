package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.1.3, the owner's) Last Dinosaurs' "Take Your Time" (Wellness) and "Take Your Txme" (WELLNXSS) are two songs. */
class OtherByXTest {
    private fun t(title: String, album: String = "", secs: Double = 233.0, artist: String = "Last Dinosaurs") = Track(title + album, "td", title, artist, album, secs)

    @Test fun twoRecordings() {
        assertTrue(Censored.otherByX("take your time", "take your txme"))
        assertTrue(Censored.otherByX("wellnxss", "wellness"))
        assertFalse(maybeSame(t("Take Your Time", "Wellness"), t("Take Your Txme", "WELLNXSS")))
        assertFalse("whatever album they're tagged with", maybeSame(t("Take Your Time", "Wellness"), t("Take Your Txme", "Wellness")))
        assertFalse(SyncMatchRules.same(t("Take Your Time"), t("Take Your Txme")))
    }

    @Test fun theRightOneIsDownloaded() {
        val x = t("Take Your Txme", "WELLNXSS"); val right = t("Take Your Time", "Wellness", 236.0)
        assertEquals(right, bestMatch(listOf(x, right), "Last Dinosaurs", "Take Your Time", 233))
        assertEquals("none rather than the other", null, bestMatch(listOf(x), "Last Dinosaurs", "Take Your Time", 233))
        assertEquals(x, bestMatch(listOf(x, right), "Last Dinosaurs", "Take Your Txme", 233))
        assertEquals(listOf(right), YouTubeMatchRules.best(t("Take Your Time"), listOf(x, right)))
    }

    @Test fun stillOneSong() {
        assertFalse("censored", Censored.otherByX("fxck it all", "fuck it all"))
        assertFalse("the same", Censored.otherByX("take your txme", "take your txme"))
        assertFalse("a letter wrong", Censored.otherByX("take your tome", "take your time"))
        assertFalse("not a vowel", Censored.otherByX("exit", "edit"))
        assertTrue(maybeSame(t("Take Your Time"), t("Take Your Tme")))
        assertTrue(maybeSame(t("Take Your Time"), t("Take Your Time (Remastered)")))
    }
}
