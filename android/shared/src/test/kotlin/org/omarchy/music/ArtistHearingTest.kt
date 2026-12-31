package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistHearingTest {
    private val names = listOf("Hoax", "Hozier", "half•alive", "Owl City", "Imagine Dragons", "Radiohead", "Hippo Campus", "Maroon 5", "Beach House",
        "Muse", "The Killers", "Coldplay", "Oasis", "Hollywood Undead", "The Hoosiers", "Hot Chip", "Drake", "Juice WRLD", "K.Flay", "Kygo",
        "Phoenix", "Foals", "Cage The Elephant", "Twenty One Pilots", "AJR", "Joywave", "Grouplove", "Bad Suns", "Young the Giant", "Weezer",
        "Linkin Park", "Bastille", "Vance Joy", "Hopsin", "Halsey", "Haim", "Queen", "Keane", "Train", "Lorde", "Glass Animals", "Tame Impala")
    private val mine = names.mapIndexed { i, n -> ArtistHearing.Artist(n, 100 - i) }
    private fun meant(s: String) = ArtistHearing.meant(s, mine)?.name

    /** (the owner's: "it kept saying that it couldn't find an artist named Hopes") */
    @Test fun hoaxHoweverItIsHeard() {
        for (s in listOf("hopes", "hooks", "hokes", "hoaks", "oaks", "hoax's", "hoags", "hoaxes"))
            assertEquals("“$s” (${ArtistHearing.sounds(s)}, ${ArtistHearing.sounds("Hoax")}: ${ArtistHearing.alike(s, "Hoax")})", "Hoax", meant(s))
    }

    @Test fun othersHeardALittleOff() {
        assertEquals("Hozier", meant("hosier"))
        assertEquals("Radiohead", meant("radio head"))
        assertEquals("half•alive", meant("have alive"))
        assertEquals("Phoenix", meant("fenix"))
        assertEquals("Kygo", meant("kaigo"))
        assertEquals("Joywave", meant("joy waves"))
        assertEquals("Bastille", meant("bast eel"))
        assertEquals("Imagine Dragons", meant("imagined dragons"))
    }

    /** One of yours as said stays what was said, and a name (or anything else) that sounds like none of yours too. */
    @Test fun whatWasHeardRightIsLeftAlone() {
        for (s in names + listOf("imagine", "killers", "maroon five")) assertNull(s, meant(s))
        for (s in listOf("taylor swift", "brake", "metallica", "the beatles", "eminem", "adele", "nirvana", "green day", "bruno mars", "ed sheeran", "u2", "abba",
            "kendrick lamar", "billie eilish", "paramore", "blink 182", "fall out boy", "the weeknd", "post malone", "daft punk", "gorillaz", "arctic monkeys",
            "indie rock", "jazz", "hip hop", "country", "something for a rainy day", "road trip", "lo-fi beats", "metal", "house", "techno", "christmas", "workout"))
            assertNull("“$s” was taken for ${meant(s)}", meant(s))
    }

    @Test fun ofTwoAsAlikeTheOneYouPlay() {
        val two = listOf(ArtistHearing.Artist("Hoaks", 1), ArtistHearing.Artist("Hoax", 50))
        assertEquals("Hoax", ArtistHearing.meant("hopes", two)?.name)
    }

    /** The listener's other guesses: one that names an artist of yours, when the first names one who isn't. */
    @Test fun theGuessThatNamesOneOfYours() {
        val few = listOf(ArtistHearing.Artist("Hoax", 5), ArtistHearing.Artist("Owl City", 5))
        assertEquals("play 10 songs by hoax", ArtistHearing.pick(listOf("play 10 songs by half alive", "play 10 songs by hoax"), few))
        assertEquals("play 10 songs by owl city", ArtistHearing.pick(listOf("play 10 songs by owl city", "play 10 songs by hoax"), few))
        assertEquals("pause", ArtistHearing.pick(listOf("pause", "play songs by hoax"), few))
        assertEquals("play 10 songs by half alive", ArtistHearing.pick(listOf("play 10 songs by half alive", "play 10 songs by have alive"), few))
        assertEquals("play songs by hoax", ArtistHearing.pick(listOf("play songs by hopes", "play songs by hoax"), few))
        for (s in listOf("songs by Hoax", "from Hoax", "Hoax", "music by Hoax")) assertEquals("Hoax", ArtistHearing.asked(s))
        assertNull(ArtistHearing.pick(emptyList(), few))
        assertTrue(ArtistHearing.isOne("Owl City", few)); assertFalse(ArtistHearing.isOne("owl", listOf(ArtistHearing.Artist("Howls"))))
    }
}
