package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test
import org.omarchy.music.AlbumCoverRules as R

/** (9.1.7, the owner's) Which album's cover an album of sessions or demos shows. */
class AlbumCoverRulesTest {
    @Test fun sessionsAndDemosBelongToTheirAlbum() {
        for ((a, p) in listOf("Smoke + Mirrors - Sessions" to "Smoke + Mirrors", "Smoke and Mirrors Sessions" to "Smoke and Mirrors",
            "Smoke + Mirrors (Demos)" to "Smoke + Mirrors", "Smoke + Mirrors: The Studio Sessions" to "Smoke + Mirrors", "Loom - Sessions" to "Loom",
            "Night Visions Demos" to "Night Visions", "Night Visions [Unreleased]" to "Night Visions", "It's Time EP Sessions" to "It's Time EP",
            "Evolve Sessions Vol. 2" to "Evolve", "Origins - Demos & Outtakes" to "Origins", "Evolve B-Sides" to "Evolve", "Mercury - Act 1 - Sessions" to "Mercury - Act 1"))
            assertEquals(a, p, R.parent(a))
        for (a in listOf("Smoke + Mirrors", "Sessions", "Unreleased", "Demos", "", "The Eras Tour", "Obsession", "Mercury - Act 1", "Democracy")) assertEquals(a, "", R.parent(a))
    }

    /** What Deezer really answers for Smoke + Mirrors (28 Dec 2026). */
    private val deezer = listOf("Lullaby Renditions of Imagine Dragons - Smoke + Mirrors" to "Baby Rockstar", "Smoke + Mirrors (Deluxe)" to "Imagine Dragons",
        "Smoke + Mirrors" to "Imagine Dragons", "Smoke + Mirrors Live (Live At The Air Canada Centre)" to "Imagine Dragons",
        "Reflections (From The Vault Of Smoke + Mirrors)" to "Imagine Dragons", "Deezer Sessions Live" to "Imagine Dragons").map { (t, a) -> R.Found(t, a, "https://e/$t") }

    @Test fun theAlbumIsFoundAmongDeezersAnswers() {
        assertEquals("https://e/Smoke + Mirrors", R.pick("Imagine Dragons", "Smoke + Mirrors", deezer))
        assertEquals("written with and", "https://e/Smoke + Mirrors (Deluxe)", R.pick("Imagine Dragons", "Smoke and Mirrors", deezer))
        assertEquals("only an edition of it", "https://e/Smoke + Mirrors (Deluxe)", R.pick("Imagine Dragons", "Smoke + Mirrors", deezer.filter { "Deluxe" in it.title }))
        assertEquals("sessions aren't taken for another album", null, R.pick("Imagine Dragons", "Smoke + Mirrors - Sessions", deezer))
        assertEquals("someone else's", null, R.pick("Baby Rockstar", "Smoke + Mirrors", deezer))
    }

    @Test fun aBlankPictureIsNone() {
        assertEquals(null, R.pick("A", "B", listOf(R.Found("B", "A", "https://assets.genius.com/images/default_cover_image.png?1"), R.Found("B", "A", "https://cdn/images/cover//1000x1000.jpg"), R.Found("B", "A", ""))))
        assertEquals("a safe address", "https://images.genius.com/x.jpg", R.pick("A", "B", listOf(R.Found("B", "A", "http://images.genius.com/x.jpg"))))
    }
}
