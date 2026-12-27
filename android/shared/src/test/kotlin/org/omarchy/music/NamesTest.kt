package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shared names code, as the phone and the PC both use it (the desktop's own tests say the same). */
class NamesTest {
    @Test fun editions() {
        assertEquals("Persona" to "Extended", albumEdition("Persona (Extended)"))
        assertEquals("Moon Music" to "Full Moon Edition", albumEdition("Moon Music (Full Moon Edition)"))
        assertEquals("Hope (Sessions)" to "", albumEdition("Hope (Sessions)"))
    }

    @Test fun singles() {
        assertTrue(isSingle("Talk - Single", "Talk"))
        assertTrue(isSingle("The Search", "The Search"))
        assertFalse(isSingle("Perception", "Leave Me Alone"))
        assertEquals(1, albumKind("South - EP"))
        assertEquals(3, albumKind("Persona (Extended)"))
        assertTrue(isEp("Remote EP"))
    }

    @Test fun liveNames() {
        assertEquals("Song", stripLive("Song (Live)"))
        assertEquals("Song", stripLive("Song - Live at Red Rocks"))
        assertEquals("Live Forever", stripLive("Live Forever"))
        assertTrue(hasLive("Song [Live]"))
    }

    @Test fun movieNames() {
        assertEquals("What Was I Made For?", movieName("What Was I Made For? [From The Motion Picture \"Barbie\"]"))
        assertEquals("Song", movieName("Song (From the Original Motion Picture Soundtrack)"))
        assertEquals("Song", movieName("Song - From the Netflix Series \"Arcane\""))
        assertEquals("Song", movieName("Song (Original Motion Picture Soundtrack)"))
        assertEquals("Song (Live)", movieName("Song (Live) [From “Wicked”]"))
        assertEquals(null, movieName("From Me to You"))
        assertEquals(null, movieName("Song (From Me to You)"))
        assertEquals(null, movieName("Soundtrack 2 My Life"))
        assertEquals(albumBase("÷"), albumBase("÷ (Deluxe)"))
        assertEquals("=", albumBase("= (Tour Edition)"))
        assertTrue(albumBase("÷ (Deluxe)") != albumBase("= (Tour Edition)"))
        assertEquals("mercury act 1", albumBase("Mercury - Act 1"))
        assertEquals(albumBase("South"), albumBase("South - EP"))
        // Every edition of an album is the one album, however it's written: a new edition keeps the old one's plays
        for (e in listOf("Night Visions (Deluxe)", "Night Visions (Deluxe Edition)", "Night Visions [Expanded Edition]",
                "Night Visions (10th Anniversary Edition)", "Night Visions - Anniversary Edition", "Night Visions: 10th Anniversary Edition",
                "Night Visions Deluxe Edition", "Night Visions Deluxe", "Night Visions Super Deluxe", "Night Visions (Remastered)",
                "Night Visions Expanded Edition", "Night Visions: Deluxe"))
            assertEquals(e, albumBase("Night Visions"), albumBase(e))
        assertTrue("a live album isn't an edition", albumBase("Night Visions Live") != albumBase("Night Visions"))
        assertEquals("an album called Deluxe stays itself", "deluxe", albumBase("Deluxe"))
        // and the top albums' edition: the album, and the edition's name to show
        assertEquals("Night Visions" to "Deluxe Edition", albumEdition("Night Visions Deluxe Edition"))
        assertEquals("Night Visions" to "Remastered", albumEdition("Night Visions (Remastered)"))
        assertEquals("Night Visions" to "10th Anniversary Edition", albumEdition("Night Visions: 10th Anniversary Edition"))
        assertEquals(null, movieName("Stay Awake "))   // a space at the end isn't a soundtrack note
        assertEquals(null, movieName("is your bedroom ceiling bored "))
        assertEquals("Lose Yourself", movieName("Lose Yourself (From '8 Mile') "))
    }

    @Test fun fileRenames() {
        assertEquals("C:/M/03 - New Song.flac", renamedFile("C:/M/03 - Old Song.flac", "Old Song", "New Song"))
        assertEquals("C:\\M\\Artist - What_.mp3", renamedFile("C:\\M\\Artist - Who.mp3", "Who", "What?"))
        assertEquals("/m/07 New.flac", renamedFile("/m/07 track7.flac", "Something", "New"))
        assertEquals(null, renamedFile("/m/Same.flac", "Same", "Same"))
    }

    @Test fun matching() {
        assertEquals(norm("Beyoncé"), norm("Beyonce"))
        assertTrue(similar("heavydirtysoul", "heavy dirty soul") > 0.85)
        assertEquals("The Original Motion Picture Soundtrack", albumWithoutPart("The Original Motion Picture Soundtrack: Pt. 2"))
    }

    @Test fun sameSongAnywhere() {
        assertEquals(statsKey("Heavydirtysoul", "Twenty One Pilots"), statsKey("Heavydirtysoul (Remastered)", "twenty one pilots feat. X"))
        assertEquals("kflay", statsKey("Song", "K.Flay").second)
        // Clean and explicit versions are one song: their plays count together
        for (v in listOf("Song (Clean)", "Song [Explicit]", "Song (Clean Version)", "Song (Explicit Version)", "Song (Edited)",
            "Song - Clean", "Song - Explicit Version", "Song (Censored)"))
            assertEquals(v, statsKey("Song", "Artist"), statsKey(v, "Artist"))
        // …but a remix by Clean Bandit, or a song named Come Clean, is its own
        assertFalse(statsKey("Song", "Artist") == statsKey("Song - Clean Bandit Remix", "Artist"))
        assertTrue("clean" in statsKey("Come Clean", "Hilary Duff").first)
        assertFalse(statsKey("Song", "Artist") == statsKey("Song (Dirty South Remix)", "Artist"))
        assertEquals("0:42", fmtTime(42.0))
    }

    /** (9.1.3, the owner's) An album whose every song is named "Meteora - …". */
    @org.junit.Test fun aNameAfterTheDashIsAnotherSong() {
        val a = "Meteora - Don't Stay"
        for (b in listOf("Meteora - Numb", "Meteora - From the Inside", "Meteora – Session", "Meteora - Numb (Live)")) {
            org.junit.Assert.assertTrue(b, apartByDash(a, b) && apartByDash(b, a)) }
        for (b in listOf(a, "Meteora - Dont Stay", "Meteora - Don’t Stay (Live)", "Meteora", "Don't Stay")) org.junit.Assert.assertFalse(b, apartByDash(a, b))
        org.junit.Assert.assertFalse(apartByDash("Song - 2011 Remaster", "Song - Radio Edit"))
        org.junit.Assert.assertFalse(apartByDash("Song", "Song - From the Film"))
        val ix = StrayPlayRules.Index(listOf(a to "Linkin Park"))
        org.junit.Assert.assertTrue(StrayPlayRules.find(ix, "Meteora - Numb", "Linkin Park").isEmpty())
    }

    /** (9.1.3, the owner's) …and one of those songs is yours under its own name, "Don't Stay". */
    @org.junit.Test fun theAlbumsNameInFrontOfATitleIsLeftOut() {
        val ed = "Meteora 20th Anniversary Edition"
        fun same(want: String, title: String, album: String) = org.junit.Assert.assertEquals("$title on $album", want, plainSongName(title, album))
        same("Don't Stay", "Meteora - Don't Stay", ed); same("Numb", "Meteora – Numb", "Meteora"); same("Session", "Meteora - Session", "Meteora (Deluxe)")
        for ((t, a) in listOf("Numb - Live" to "Meteora", "Meteora - Numb" to "", "Meteora - Numb" to "Hybrid Theory", "Meteora" to "Meteora", "Met - Numb" to "Meteora", "Numb" to ed)) same(t, t, a)
        fun song(title: String, album: String) = Track("x", "tidal", title, "Linkin Park", album)
        org.junit.Assert.assertTrue(CopyRules.sameSong(song("Meteora - Don't Stay", ed), song("Don't Stay", "Meteora")))
        org.junit.Assert.assertFalse(CopyRules.sameSong(song("Meteora - Numb", ed), song("Don't Stay", "Meteora")))
        org.junit.Assert.assertFalse(CopyRules.sameSong(song("Don't Stay (Live in Texas)", ed), song("Don't Stay", "Meteora")))
        // …and the artist's
        org.junit.Assert.assertEquals("Meet You on Our Cloud", plainSongName("Jon Bellion - Meet You on Our Cloud", "", "Jon Bellion"))
        org.junit.Assert.assertEquals("Somebody - Meet You", plainSongName("Somebody - Meet You", "", "Jon Bellion"))
        org.junit.Assert.assertTrue(FormerNameRules.wasThis(Track("f1", "file", "Jon Bellion - Meet You on Our Cloud", "Jon Bellion"), Track("f2", "file", "Meet You On Our Cloud", "Jon Bellion")))
        val all = listOf("Foreword", "Don't Stay", "Numb").mapIndexed { i, n -> MissingSong(i + 1, "Meteora - $n", "Meteora - $n", 100 + i * 40) }
        val mine = listOf(song("Don't Stay", ed))
        org.junit.Assert.assertEquals(listOf(1, 3), MissingSongs.from(all, mine, mine).map { it.n })
    }
}
