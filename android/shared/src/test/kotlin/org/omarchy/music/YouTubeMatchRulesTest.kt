package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeMatchRulesTest {
    private fun t(title: String, artist: String, secs: Double, id: String = title) = Track(id, "ytm", title, artist, duration = secs)
    private val song = t("Paper Boats", "Made Up Band, Someone", 200.0)

    @Test fun songs() {
        val found = listOf(t("Paper Boats (Live)", "Made Up Band", 201.0), t("Paper Boats", "Another Singer", 200.0), t("Paper Boats", "Made Up Band", 260.0), t("Paper Boats", "Made Up Band", 202.0, "yes"))
        assertEquals(listOf("yes"), YouTubeMatchRules.best(song, found).map { it.id })
    }
    @Test fun videos() {
        val found = listOf(t("Made Up Band - Paper Boats (Official Video)", "some channel", 203.0, "yes"), t("Paper Boats", "Made Up Band", 200.0, "too"), t("Made Up Band - Paper Boats", "some channel", 0.0, "how long?"),
            t("Made Up Band - Paper Boats (Live)", "some channel", 203.0, "live"), t("Someone Else - Paper Boats", "some channel", 200.0, "cover"), t("Made Up Band - Other Song", "some channel", 200.0, "other"))
        assertEquals(setOf("yes", "too"), YouTubeMatchRules.best(song, found, video = true).map { it.id }.toSet())
        assertEquals("a name in front is only read off a video", emptyList<Track>(), YouTubeMatchRules.best(song, found.take(1)))
    }
}
