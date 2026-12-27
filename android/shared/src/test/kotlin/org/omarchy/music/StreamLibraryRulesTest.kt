package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.StreamLibraryRules as R

class StreamLibraryRulesTest {
    private fun t(id: String, title: String, artist: String, file: String? = null, source: String = "td") =
        Track(id, source = source, title = title, artist = artist, file = file)

    @Test
    fun addedSongsAreKeptOnceEachTheLastAddedFirst() {
        var text = R.add("", listOf(t("td1", "Close to Gold", "Hippo Campus")), 100)
        text = R.add(text, listOf(t("yt9", "Close To Gold", "Hippo Campus, Someone"), t("td2", "My Blood", "Twenty One Pilots")), 200)
        val got = R.parse(text)
        assertEquals("the same song from another service is in already", listOf("My Blood", "Close to Gold"), got.map { it.track.title })
        assertEquals("a line a song (synced line by line)", 2, text.lines().size)
        assertTrue("no file is kept", got.all { it.track.file == null })
    }

    @Test
    fun removingTakesOnlyThoseOut() {
        val text = R.add("", listOf(t("a", "One", "X"), t("b", "Two", "Y")), 1)
        assertEquals(listOf("Two"), R.parse(R.remove(text, listOf(t("zz", "One", "X")))).map { it.track.title })
    }

    @Test
    fun brokenLinesAreSkipped() {
        val text = R.add("", listOf(t("a", "One", "X")), 1) + "\nnot json\n\n"
        assertEquals(1, R.parse(text).size)
    }

    @Test
    fun onlyPlaylistsYouMadeCount() {
        assertTrue(R.countsAsLibrary(smart = false, discovery = false, name = "Road trip"))
        assertFalse("smart playlists are worked out", R.countsAsLibrary(smart = true, discovery = false, name = "Chill"))
        assertFalse("discovery playlists are the app's", R.countsAsLibrary(smart = false, discovery = true, name = "Discover X"))
        assertFalse("New releases is the app's", R.countsAsLibrary(smart = false, discovery = false, name = "New releases"))
        assertFalse("Listen later is for trying songs out", R.countsAsLibrary(smart = false, discovery = false, name = "Listen later"))
        assertFalse("Listen later by its id, renamed", R.countsAsLibrary(smart = false, discovery = false, name = "Later", listenLater = true))
    }

    @Test
    fun theStreamedLibraryIsFavoritesPlaylistsAndAddedLessYours() {
        val mine = t("f1", "Owned Song", "A", file = "/music/owned.flac", source = "file")
        val ownedStream = t("td5", "Owned Song", "A")
        val fav = t("td6", "Fav Song", "B")
        val listed = t("td7", "Listed Song", "C")
        val added = t("td8", "Added Song", "D")
        val got = R.streamed(listOf(fav, ownedStream, mine), listOf(listed, fav), listOf(added)) { it.title == "Owned Song" }
        assertEquals(listOf("Added Song", "Fav Song", "Listed Song"), got.map { it.title })
    }

    @Test
    fun moodKeysAreTheSongsAndKeptApart() {
        val k = R.moodKey(t("td1", "Close to Gold (Remastered)", "Hippo Campus"))
        assertTrue(R.isMoodKey(k))
        assertFalse(R.isMoodKey("/music/a.flac"))
        assertFalse(R.isMoodKey("content://media/external/audio/media/5"))
        assertEquals("the same song from another service has the same key", k, R.moodKey(t("yt1", "Close to Gold (Remastered)", "Hippo Campus")))
    }

    @Test
    fun aMoodsFaceShowsOnlyWhenEverySongIsAnExample() {
        assertEquals("every one right: the tick", "right", R.moodFace(listOf(true, true, true)))
        assertEquals("one changed: the face alone", "changed", R.moodFace(listOf(true, false, true)))
        assertEquals("all changed: the face alone", "changed", R.moodFace(listOf(false, false)))
        assertEquals("a song not an example yet: nothing", "", R.moodFace(listOf(true, null, false)))
        assertEquals("an empty mood: nothing", "", R.moodFace(emptyList()))
    }

    @Test
    fun theAddedSongsSyncLineByLine() {
        assertTrue(R.PREF in SyncRules.LINE_SWITCHES)
    }

    @Test
    fun theWaitingTextCounts() {
        assertTrue(StreamMoodsText.waiting(1).startsWith("1 streamed song in your library waits"))
        assertTrue(StreamMoodsText.waiting(3).startsWith("3 streamed songs in your library wait "))
    }

    // (9.0.4, the owner's: two songs of one name each with their own moods, "even the type that doesn't download their music")
    private val old = Track("td-a", source = "td", title = "Clouds", artist = "Made Up Band", album = "First Songs EP", duration = 251.0)
    private val session = Track("td-b", source = "td", title = "Clouds", artist = "Made Up Band", album = "Later Sessions", duration = 198.0)

    @Test
    fun twoSongsOfOneNameAreBothInTheLibrary() {
        assertEquals(listOf(old, session), R.streamed(emptyList(), listOf(old, session, old.copy(id = "yt-a", album = "")), emptyList()) { false })
        val text = R.add(R.add("", listOf(old), 1), listOf(session), 2)
        assertEquals(listOf("td-b", "td-a"), R.parse(text).map { it.track.id })
        assertEquals("only the one taken out goes", listOf("td-b"), R.parse(R.remove(text, listOf(old))).map { it.track.id })
    }

    @Test
    fun theSameSongFromAnotherServiceIsStillOne() {
        assertTrue("no album said", R.same(old, old.copy(id = "yt", album = "", duration = 240.0)))
        assertTrue("no length said", R.same(old, session.copy(duration = 0.0)))
        assertTrue("its single: the same recording", R.same(old, old.copy(album = "Clouds - Single", duration = 252.0)))
        assertTrue("another edition", R.same(old, old.copy(album = "First Songs EP (Deluxe)", duration = 300.0)))
        assertFalse(R.same(old, session))
        assertFalse("albums named by a sign are told apart", R.same(old.copy(album = "+"), session.copy(album = "÷")))
    }

    @Test
    fun eachHasItsOwnMoodKeyAndKeepsIt() {
        val base = R.moodKey(old)
        val nobody = { _: String -> null as R.Copy? }
        assertEquals("one song of that name: the key it always had", base, R.moodKeyIn(old, R.Songs(listOf(old)), nobody))
        val both = R.Songs(listOf(old, session))
        val other = R.moodKeyIn(session, both, nobody)!!
        assertEquals(base, R.moodKeyIn(old, both, nobody))
        assertTrue(other != base && R.isMoodKey(other))
        // the key is the first one's from then on: whichever is listed first, and when only the other is left
        val owned = { k: String -> if (k == base) R.copyOf(old) else null }
        val turned = R.Songs(listOf(session, old))
        assertEquals(base, R.moodKeyIn(old, turned, owned)); assertEquals(other, R.moodKeyIn(session, turned, owned))
        assertEquals(other, R.moodKeyIn(session, R.Songs(listOf(session)), owned))
        // one that isn't in the library has none, though the other of its name is
        assertEquals(null, R.moodKeyIn(session, R.Songs(listOf(old)), owned))
        // another service's copy goes by the song it is in the library
        assertEquals(other, R.moodKeyIn(session.copy(id = "yt", album = "Later Sessions (Deluxe)", duration = 0.0), both, owned) ?: "")
    }
}
