package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Your copy of a song: a song named by Last.fm, an import or a service is your own file of it when you have one.
 *  The saved songs are the test's own, put in for the test and taken out after it. */
class YourCopiesTest {
    private fun saved(id: String, title: String, artist: String, album: String, format: String) = LibEntry(id = "copies-$id",
        source = "ytm", title = title, artist = artist, album = album, file = "/music/test/copies-$id.$format", format = format, added = 1.0)

    private fun <T> withSaved(vararg entries: LibEntry, block: () -> T): T {
        Harness.ctx
        Harness.ui { for (e in entries) Music.lib.items[e.id] = e; Music.musicVersion++ }
        try { return block() } finally { Harness.ui { for (e in entries) Music.lib.items.remove(e.id); Music.musicVersion++ } }
    }

    @Test fun ofTwoCopiesTheOneOnTheSameAlbumComesFirstThenTheFlac() = withSaved(
        saved("mp3", "Copy Song", "Copy Band", "First Record", "mp3"), saved("flac", "Copy Song", "Copy Band", "Second Record", "flac")) {
        val mine = Music.songIndex()
        assertEquals("the one on the album named", "copies-mp3", Music.fmSong("Copy Song", "Copy Band", "", mine, album = "First Record").id)
        assertEquals("no album named: the FLAC", "copies-flac", Music.fmSong("Copy Song", "Copy Band", "", mine).id)
        assertEquals("an album you don't have it on: the FLAC", "copies-flac", Music.fmSong("Copy Song", "Copy Band", "", mine, album = "Some Other Record").id)
    }

    @Test fun aSongSaysWhetherItIsOnThisDevice() = withSaved(saved("here", "Here Song", "Here Band", "Here Record", "flac")) {
        assertTrue("a history's song you have: on this device", org.omarchy.music.ui.onThisDevice(Music.localOf(Track("repeat:h", title = "Here Song", artist = "Here Band"))))
        assertTrue("a history's song you haven't got: a stream", !org.omarchy.music.ui.onThisDevice(Music.localOf(Track("repeat:s", title = "Nowhere Song", artist = "Here Band"))))
    }

    @Test fun aSongAHistoryHasUnderAnotherArtistIsYourFileByTheLengthItsPlaysRanTo() = withSaved(
        saved("len", "Console Song", "First Rapper", "Console Record", "flac").copy(duration = 165.8),
        saved("len2", "Console Song", "Somebody Else", "Other Record", "mp3").copy(duration = 155.0)) {
        val asked = Track("repeat:c", title = "Console Song", artist = "Second Rapper")   // (Repeats keeps no length)
        assertEquals("no history tells its length: left alone", "repeat:c", Music.mineOf(asked).id)
        HistoryLengths.standIn = mapOf(statsKey("Console Song", "Second Rapper") to 165.8)
        try {
            Harness.ui { Music.musicVersion++ }
            assertEquals("its plays ran to your file's length", "copies-len", Music.mineOf(asked).id)
        } finally { HistoryLengths.standIn = null }
    }

    @Test fun aSongNamedByEveryoneOnItIsYourFileTaggedWithOneOfThem() = withSaved(
        saved("ott", "Credit Song", "Second Singer", "Credit Record", "flac"), saved("duo", "Duo Song", "First Half & Other Half", "Duo Record", "flac")) {
        assertEquals("your file names only the second artist", "copies-ott", Music.mineOf(Track("repeat:x", title = "Credit Song", artist = "First Band & Second Singer")).id)
        assertEquals("and with dots in the name", "copies-ott", Music.mineOf(Track("repeat:y", title = "Credit Song", artist = "First Band, Second.Singer")).id)
        assertEquals("your file names both, the history only the second", "copies-duo", Music.mineOf(Track("repeat:z", title = "Duo Song", artist = "Other Half")).id)
        assertEquals("another artist's song of the same name stays as it is", "repeat:w", Music.mineOf(Track("repeat:w", title = "Credit Song", artist = "Somebody Else & Another")).id)
    }

    @Test fun aSongNamedUnderSomeoneElseIsYourOnlyFileOfThatNameAndLength() = withSaved(
        saved("unrel", "Vault Song", "Real Singer", "Sessions", "flac").copy(duration = 120.12),
        saved("twin1", "Twin Song", "Twin One", "A", "flac").copy(duration = 200.0), saved("twin2", "Twin Song", "Twin Two", "B", "flac").copy(duration = 200.4)) {
        assertEquals("the same name and length", "copies-unrel", Music.mineOf(Track("repeat:u", title = "Vault Song", artist = "Some Uploader", duration = 120.0)).id)
        assertEquals("another length: another song of that name", "repeat:v", Music.mineOf(Track("repeat:v", title = "Vault Song", artist = "Some Uploader", duration = 187.0)).id)
        assertEquals("no length known: left alone", "repeat:n", Music.mineOf(Track("repeat:n", title = "Vault Song", artist = "Some Uploader")).id)
        assertEquals("two of yours fit: neither", "repeat:t", Music.mineOf(Track("repeat:t", title = "Twin Song", artist = "Some Uploader", duration = 200.2)).id)
        assertEquals("under its own name already: nothing to move", null, YourCopies.namedOtherwise("Vault Song", "Real Singer"))
        assertEquals("not yours: nothing to move", null, YourCopies.namedOtherwise("Vault Song", "Some Uploader"))   // (no length known for it)
        val play = SpotifyHistory.Play(1, "Some Uploader", "Vault Song", "", 120_000)
        val (songs, artists) = Stats.combine(emptyList(), emptyList(), emptyList(), apple = listOf(play, play),
            asYours = { t, a -> if (a == "Some Uploader") "Vault Song" to "Real Singer" else null })
        assertEquals("its plays are your file's artist's", listOf("Real Singer" to 2), songs.map { it.artist to it.plays })
        assertEquals(listOf("Real Singer"), artists.map { it.name })
        assertEquals("what plays is never picked by length alone", "svc-u", Music.localOf(Track("svc-u", "ytm", "Vault Song", "Some Uploader", duration = 120.0)).id)
    }

    @Test fun aSongYouSayIsYoursIsYourFileUntilYouUndoIt() = withSaved(
        saved("said", "Real Name", "Real Singer", "Sessions", "wav"), saved("bare", "No One's Song", "Unknown artist", "x", "wav")) {
        val other = Track("repeat:s", title = "Another Name Entirely", artist = "Some Uploader")
        val mine = Music.mySongs().first { it.id == "copies-said" }
        try {
            assertEquals(true, Harness.ui { YourCopies.link(other, mine) })
            assertEquals("shown as your file", "copies-said", Music.mineOf(other).id)
            assertEquals("its plays are your file's artist's", "Real Name" to "Real Singer", YourCopies.renamer()("Another Name Entirely", "Some Uploader"))
            assertEquals(1, YourCopies.linkedTo(mine).size)
            assertEquals("a service's song is never swapped by it", "svc-s", Music.localOf(Track("svc-s", "ytm", "Another Name Entirely", "Some Uploader")).id)
            Harness.ui { YourCopies.unlink(mine) }
            assertEquals("undone", "repeat:s", Music.mineOf(other).id)
            assertEquals("a file with no artist can't take plays", false, Harness.ui { YourCopies.link(other, Music.mySongs().first { it.id == "copies-bare" }) })
        } finally { Harness.ui { YourCopies.unlink(mine) } }
    }

    @Test fun aSongYouDontHaveIsLeftToBeFoundOnAService() {
        Harness.ctx
        val t = Music.fmSong("Nobody Has This One", "No One At All", "", Music.songIndex())
        assertEquals("lastfm", t.source)
        assertTrue(t.id, t.id.startsWith("lfm-"))
        assertEquals("the same song gets the same name each time", t.id, Music.fmSong("Nobody Has This One", "No One At All", "", Music.songIndex()).id)
    }

    @Test fun aServicesSongPlaysFromYourCopyButALiveVersionIsNotYourStudioCopy() = withSaved(
        saved("stage", "Stage Song", "Stage Band", "Stage Record", "flac")) {
        assertEquals("copies-stage", Music.localOf(Track("svc-studio", "ytm", "Stage Song", "Stage Band")).id)
        assertEquals("svc-live", Music.localOf(Track("svc-live", "ytm", "Stage Song (Live)", "Stage Band")).id)
        assertEquals("another artist's song of the same name", "svc-other", Music.localOf(Track("svc-other", "ytm", "Stage Song", "Someone Else")).id)
    }

    /** (9.0.4, the owner's) Your copy always comes first, but one song isn't taken for another of the same name: only when
     *  both the album and the length are known, and both are another. */
    @Test fun yourCopyComesFirstButNotForAnotherSongOfItsName() = withSaved(
        saved("clouds", "Clouds", "Two Clouds Band", "First Songs EP", "flac").copy(duration = 251.0)) {
        fun service(id: String, album: String, secs: Double) = Track(id, "td", "Clouds", "Two Clouds Band", album, secs)
        assertEquals("the same album", "copies-clouds", Music.localOf(service("s1", "First Songs EP", 240.0)).id)
        assertEquals("another album, the same length", "copies-clouds", Music.localOf(service("s2", "Best Of", 253.0)).id)
        assertEquals("no album said", "copies-clouds", Music.localOf(service("s3", "", 198.0)).id)
        assertEquals("no length said", "copies-clouds", Music.localOf(service("s4", "Later Sessions", 0.0)).id)
        val other = service("s5", "Later Sessions", 198.0)
        assertEquals("the other song plays as itself", "s5", Music.localOf(other).id)
        assertEquals("and is shown as itself", "s5", Music.mineOf(other).id)
        assertEquals("on its artist's page too", "s5", Music.yourCopies(listOf(other)).single().id)
        assertEquals("and can be downloaded", null, Copies.ownCopy(other))
        // starred on its own, and put in the library beside your file
        val added = Prefs.text(StreamLibraryRules.PREF)
        try {
            Harness.ui { Music.favorites.set(listOf(other), true); Music.musicVersion++ }
            assertTrue(Music.favorites.has(other)); assertTrue(!Music.favorites.has(Music.mySongs().first { it.id == "copies-clouds" }))
            assertTrue(StreamLibrary.inLibrary(other)); assertTrue(StreamLibrary.songs().any { it.id == "s5" })
            assertEquals("s5", YourCopies.moodSong(other)?.id)
        } finally { Prefs.setText(StreamLibraryRules.PREF, added); Harness.ui { Music.favorites.set(listOf(other), false); Music.musicVersion++ } }
    }

    /** (9.0.4, the owner's) What you do with one of two songs of one name is never taken for the other: its skips in the
     *  first seconds (the DJ leaves a song out after two) and what you said of it. */
    @Test fun whatTheDjKnowsOfOneIsntTheOthers() = withSaved(
        saved("first", "Two Of Them", "Same Name Band", "First Songs EP", "flac").copy(duration = 251.0),
        saved("later", "Two Of Them", "Same Name Band", "Later Sessions", "flac").copy(duration = 198.0)) {
        val first = Music.mySongs().first { it.id == "copies-first" }; val later = Music.mySongs().first { it.id == "copies-later" }
        try {
            repeat(2) { Signals.leftAt(first, 4.0) }
            assertTrue("skipped at once twice: left out for a while", !Signals.songMay(first))
            assertTrue("the other one may still be played", Signals.songMay(later))
            Harness.ui { Signals.thumb(later, true) }
            assertEquals(1, SignalRules.thumb(Signals.of(later))); assertEquals(0, SignalRules.thumb(Signals.of(first)))
            Signals.reload()
            assertEquals(1, SignalRules.thumb(Signals.of(later))); assertEquals(2, Signals.of(first)!!.early.size)
            repeat(3) { Music.songStats.skipped(first) }; Music.songStats.heardOut(later)
            assertEquals(3 to 0, Music.songStats.get(first)); assertEquals(0 to 1, Music.songStats.get(later))
        } finally { Harness.ui { Signals.thumb(later, null) } }
    }

    /** (9.0.4, the owner's) When one of two songs of one name was last played, how often the DJ says it was, its repeats
     *  and the plays another device's history brings are its own. */
    @Test fun whatIsCountedOfOneIsntTheOthers() = withSaved(
        saved("first", "Counted Twice", "Same Name Band", "First Songs EP", "flac").copy(duration = 251.0),
        saved("later", "Counted Twice", "Same Name Band", "Later Sessions", "flac").copy(duration = 198.0)) {
        val first = Music.mySongs().first { it.id == "copies-first" }; val later = Music.mySongs().first { it.id == "copies-later" }
        val nowS = System.currentTimeMillis() / 1000
        val was = Music.plays.items.keys.toSet()
        TasteService.historyStandIn = { List(3) { Heard(nowS - 90 * 86_400L - it, "Same Name Band", "Counted Twice", "First Songs EP") } +
            Heard(nowS - 60, "Same Name Band", "Counted Twice", "Later Sessions") }
        TasteService.clear()
        try {
            val taste = TasteService.get()
            assertEquals(3, taste.playsOf(first)); assertEquals(1, taste.playsOf(later))
            assertEquals("not made recent by the other one", nowS - 90 * 86_400L, TasteService.lastHeardOf()(first))
            assertEquals(nowS - 60, TasteService.lastHeardOf()(later))
            assertEquals("Sort › Recently played", nowS - 90 * 86_400L, PlaySorts.data("played").last(first))
            assertEquals("both are songs the DJ knows of", setOf("copies-first", "copies-later"), taste.all.filter { it.title == "Counted Twice" }.map { it.id }.toSet())
            assertEquals("each as itself in what you played lately", listOf("copies-later"), taste.recent.filter { it.title == "Counted Twice" }.map { it.id })
            assertEquals("never repeated", null, RepeatLoops.of(later))
            repeat(2) { RepeatLoops.again(first) }; RepeatLoops.moved(); RepeatLoops.again(later)
            assertEquals(2, RepeatLoops.of(first)?.n); assertEquals(1, RepeatLoops.of(later)?.n)
            // the other device's history: both come under one made-up id, as the file names a song only by its name
            fun theirs(t: Track, n: Int) = PlayEntry(n, 1000.0, Track("imp:counted", "lastfm", t.title, t.artist, album = t.album, duration = t.duration), List(n) { 1000L + it + t.duration.toLong() })
            Music.plays.mergeIn(listOf(theirs(first, 5), theirs(later, 2)))
            fun here(t: Track) = Music.plays.items.values.filter { it.track.title == t.title && it.track.album == t.album }.sumOf { it.plays }
            assertEquals(5, here(first)); assertEquals(2, here(later))
            Music.plays.mergeIn(listOf(theirs(first, 5), theirs(later, 2)))
            assertEquals("brought in again: nothing twice", 5 to 2, here(first) to here(later))
        } finally {
            Music.plays.items.keys.filter { it !in was }.forEach { Music.plays.items.remove(it) }
            TasteService.historyStandIn = null; TasteService.clear()
        }
    }

    /** (9.1.3, the owner's) A streamed album whose songs are all named "Meteora - …", one of them yours: every row was that one. */
    @Test fun anAlbumsNameBeforeEverySongDoesntMakeThemOneSong() = withSaved(
        saved("dash", "Dashrecord - Don't Stay", "Dash Band", "Dashrecord", "flac"), saved("plain", "Plain Song", "Dash Band", "Dashrecord", "flac")) {
        fun of(title: String) = Music.localOf(Track("dash-stream", "tidal", title, "Dash Band", "Dashrecord 20th Anniversary Edition")).let { it.id to it.title }
        assertEquals("copies-dash", of("Dashrecord - Don't Stay").first)
        for (t in listOf("Dashrecord - Numb", "Dashrecord - From the Inside", "Dashrecord - Session")) assertEquals("dash-stream" to t, of(t))
        assertEquals("a song's release after the dash: still yours", "copies-plain", of("Plain Song - From the Film").first)
    }

    /** (9.1.3, the owner's) "Meteora - Don't Stay" on the streamed album is your "Don't Stay", and the other way round. */
    @Test fun aSongNamedWithItsAlbumInFrontIsYourSongWithoutIt() = withSaved(
        saved("bare", "Don't Dash", "Dash Band", "Dashrecord", "flac"), saved("long", "Dashrecord - Nobody", "Dash Band", "Dashrecord", "flac")) {
        val album = "Dashrecord 20th Anniversary Edition"
        fun of(title: String) = Track("dash-stream", "tidal", title, "Dash Band", album)
        assertEquals("copies-bare", Music.localOf(of("Dashrecord - Don't Dash")).id)
        assertEquals("and it isn't downloaded a second time", "copies-bare", Copies.ownCopy(of("Dashrecord - Don't Dash"))?.id)
        assertEquals("copies-bare", Music.fmSong("Dashrecord - Don't Dash", "Dash Band", "", Music.songIndex(), album).id)
        assertEquals("copies-long", Music.localOf(of("Nobody")).id)
        for (t in listOf("Dashrecord - Numb", "Don't Dash (Live in Texas)")) assertEquals("dash-stream", Music.localOf(of(t)).id)
    }
}
