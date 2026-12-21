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
}
