package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Deleting songs: which downloads go, the song playing left, and your own files taken out of your music, the queue
 *  and your playlists once they are gone. No file is deleted here: the songs and the playlist are the test's own. */
class DeletingSongsTest {
    private fun song(id: String, source: String = "ytm") = Track("del-$id", source, "Song $id", "Deleting Test Band")
    private fun mine(id: String) = Track("del-$id", "file", "Song $id", "Deleting Test Band", file = "/deleting-test/$id.flac")

    @Test fun onlyDownloadsGoAndNeverTheSongPlaying() {
        val has = { id: String -> id in setOf("del-a", "del-b", "del-playing") }
        val asked = listOf(song("a"), song("stream"), song("playing"), song("b"))
        val (ids, playing) = DeletingSongs.downloadsToDelete(asked, has, playing = "del-playing")
        assertEquals("the downloads, without the one playing and without the one that is only streamed", listOf("del-a", "del-b"), ids)
        assertTrue("the playing one was asked for: said, and left", playing)
        val (all, none) = DeletingSongs.downloadsToDelete(asked, has, playing = null)
        assertEquals(listOf("del-a", "del-playing", "del-b"), all)
        assertFalse(none)
    }

    /** (9.0.5, the owner's) The song playing, deleted: its file stays while it plays and goes by itself once another song is
     *  on; one you said to keep stays. */
    @Test fun theSongPlayingIsDeletedOnceYouSwitch() {
        Harness.ctx
        val had = Music.local.files
        val (a, b, c) = Harness.files("dellater", 3)
        fun there(t: Track) = java.io.File(t.file!!).exists()
        fun on(i: Int) = Harness.ui { Music.index = i; DeletingSongs.switched() }
        try {
            Harness.ui {
                Music.local.files = had + listOf(a, b, c); Music.musicVersion++
                Music.queue = listOf(a, b, c); Music.index = 0
                DeletingSongs.later(a, everywhere = true)
                assertTrue(DeletingSongs.isWaiting(a.id))
                DeletingSongs.switched()   // (still the same song)
            }
            Thread.sleep(3500)
            assertTrue("not while it plays", there(a)); assertTrue("still waiting", DeletingSongs.isWaiting(a.id))
            on(1)
            Harness.until("its file gone") { !there(a) }
            Harness.until("and a notification says so") { SongNotes.take().any { (t, w) -> t == "Song deleted" && a.title in w } }
            Harness.until("and out of your music") { Harness.ui { Music.local.files.none { it.id == a.id } } }
            Harness.ui {
                assertFalse(DeletingSongs.isWaiting(a.id))
                assertEquals("out of the queue, the song playing still the one playing", b.id, Music.current()?.id)
                assertTrue(Music.queue.none { it.id == a.id })
                DeletingSongs.later(b, everywhere = false); DeletingSongs.keep(b.id)
            }
            Harness.ui { Music.index = Music.queue.indexOfFirst { it.id == c.id }; DeletingSongs.switched() }
            Thread.sleep(3500)
            assertTrue("kept, as you said", there(b))
        } finally {
            Harness.ui { Music.queue = emptyList(); Music.index = -1; Music.local.files = had; Prefs.setText(DeleteLaterRules.PREF, ""); Music.musicVersion++ }
        }
    }

    @Test fun whatWaitsIsRemembered() {
        val x = DeleteLaterRules.Item(mine("later"), everywhere = true); val y = DeleteLaterRules.Item(mine("later2"))
        val kept = DeleteLaterRules.parse(DeleteLaterRules.write(listOf(x, y)))
        assertEquals(listOf(x, y), kept)
        assertEquals("the newest answer counts", listOf(y, x.copy(everywhere = false)), DeleteLaterRules.add(kept, x.copy(everywhere = false)))
        assertEquals(listOf(y), DeleteLaterRules.ready(kept, playing = x.track.id))
        assertEquals("nothing playing: all of them", kept, DeleteLaterRules.ready(kept, playing = null))
        assertEquals(emptyList<DeleteLaterRules.Item>(), DeleteLaterRules.parse("\nnot a song\n"))
    }

    @Test fun whatItSays() {
        assertEquals("Deleted 1 download", DeletingSongs.deletedText(1, "download"))
        assertEquals("Deleted 3 songs", DeletingSongs.deletedText(3, "song"))
    }

    @Test fun aStreamedSongIsNotAFileOfYours() {
        Harness.ctx
        assertNull(DeletingSongs.ownFile(song("stream")))
        assertFalse(DeletingSongs.deletable(song("stream")))
    }

    @Test fun filesThatAreGoneLeaveYourMusicAndYourPlaylists() {
        Harness.ctx
        val had = Music.local.files
        val name = "Deleting test playlist"
        val gone = mine("gone"); val stays = mine("stays")
        try {
            Harness.ui {
                Music.local.files = had + listOf(gone, stays); Music.musicVersion++
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(gone, stays))
                DeletingSongs.filesDeleted(listOf(gone), everywhere = true)
                assertTrue("out of your music", Music.local.files.none { it.id == gone.id })
                assertTrue("the other stays", Music.local.files.any { it.id == stays.id })
                assertEquals("and out of the playlist it was in", listOf(stays.id), Music.lists.get(id)!!.tracks.map { it.id })
            }
        } finally {
            Harness.ui {
                Music.local.files = had
                Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }
                Music.musicVersion++
            }
        }
    }

    /** A service with these songs (null: no connection). */
    private class TestService(var songs: List<Track>?) : Source {
        override val key = "ytm"
        override val name = "The test's service"
        override val hint = ""
        override val signedIn = false
        override fun search(q: String): List<Track> = songs ?: throw java.io.IOException("offline")
        override fun myPlaylists(): List<Album> = emptyList()
        override fun playlist(id: String): List<Track> = emptyList()
        override fun likedIds(): Set<String> = emptySet()
        override fun rate(t: Track, like: Boolean) {}
        override fun album(id: String): List<Track> = emptyList()
        override fun artist(name: String): ArtistInfo = ArtistInfo(name, "", emptyList(), emptyList())
        override fun radio(t: Track): List<Track> = emptyList()
    }

    /** Runs test with service as the only one, and everything put back after it. */
    private fun withService(service: TestService, name: String, test: () -> Unit) {
        Harness.ctx
        val had = Music.local.files; val ytm = Music.sources["ytm"]; val tidal = Music.sources["tidal"]
        val added = Prefs.text(StreamLibraryRules.PREF)
        try {
            Harness.ui { Music.sources.remove("tidal"); Music.sources["ytm"] = service }
            test()
        } finally {
            Harness.ui {
                Music.local.files = had
                if (ytm != null) Music.sources["ytm"] = ytm else Music.sources.remove("ytm")
                if (tidal != null) Music.sources["tidal"] = tidal
                Prefs.setText(StreamLibraryRules.PREF, added)
                Prefs.setText(StreamInsteadRules.WAITING, ""); Prefs.setText(StreamInsteadRules.NOWHERE, "")
                Music.lists.items.filter { it.name == name }.forEach { Music.lists.delete(it.id) }
                Music.musicVersion++
            }
        }
    }
    private fun tracksOf(id: String) = Harness.ui { Music.lists.get(id)!!.tracks }

    /** (9.0.3, the owner's) Deleting a file leaves the song in its playlists, in its place, as a stream, and in the library. */
    @Test fun aDeletedSongStreamsInItsPlaylists() {
        val name = "Deleting test: stream instead"
        val gone = mine("si-gone"); val stays = mine("si-stays")
        val stream = Track("del-si-stream", "ytm", gone.title, gone.artist)
        withService(TestService(listOf(stream)), name) {
            val id = Harness.ui {
                Music.local.files = Music.local.files + listOf(gone, stays); Music.musicVersion++
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(gone, stays))
                Music.setFavorite(listOf(gone), true)
                DeletingSongs.filesDeleted(listOf(gone))
                id
            }
            Harness.until("its stream in its place") { tracksOf(id).map { it.id } == listOf(stream.id, stays.id) }
            Harness.ui {
                val now = Music.lists.get(id)!!.tracks[0]
                assertFalse(now.isFile)
                assertTrue("in your library", StreamLibrary.inLibrary(now))
                assertTrue("and in My music", StreamLibrary.songs().any { it.id == stream.id })
                assertTrue("a favorite still", Music.favorites.has(now))
                assertEquals("which plays as the stream", stream.id, Music.favorites.tracks().first { it.title == gone.title }.id)
                // Remove from My Library: out of the playlist and the favorites too
                assertTrue("the warning names the playlist", name in StreamLibrary.removeAsk(listOf(now)))
                StreamLibrary.remove(listOf(now))
                assertEquals(listOf(stays.id), Music.lists.get(id)!!.tracks.map { it.id })
                assertFalse(StreamLibrary.inLibrary(now)); assertFalse(Music.favorites.has(now))
            }
        }
    }

    /** Offline, it keeps its place and is found later; one no service has keeps its place too. */
    @Test fun offlineItWaitsAndNothingIsLost() {
        val name = "Deleting test: offline"
        val gone = mine("off-gone"); val nowhere = mine("off-nowhere")
        val service = TestService(null)
        withService(service, name) {
            val id = Harness.ui {
                Music.local.files = Music.local.files + listOf(gone, nowhere); Music.musicVersion++
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(gone, nowhere))
                DeletingSongs.filesDeleted(listOf(gone, nowhere))
                id
            }
            Thread.sleep(500)
            assertEquals("both still in the playlist", listOf(gone.id, nowhere.id), tracksOf(id).map { it.id })
            assertEquals(setOf(gone.id, nowhere.id), StreamInstead.keptIds())
            service.songs = listOf(Track("del-off-stream", "ytm", gone.title, gone.artist))
            Harness.ui { StreamInstead.run() }
            Harness.until("the one found") { tracksOf(id).map { it.id } == listOf("del-off-stream", nowhere.id) }
            Harness.until("the other noted") { StreamInstead.keptIds() == setOf(nowhere.id) }
        }
    }

    /** Another copy of the song on this device takes the deleted one's place. */
    @Test fun anotherCopyHereTakesItsPlace() {
        val name = "Deleting test: other copy"
        val gone = mine("copy"); val other = gone.copy(id = "del-copy-2", file = "/deleting-test/other/copy.flac")
        withService(TestService(emptyList()), name) {
            Harness.ui {
                Music.local.files = Music.local.files + listOf(gone, other); Music.musicVersion++
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(gone))
                DeletingSongs.filesDeleted(listOf(gone))
                assertEquals(listOf(other.id), Music.lists.get(id)!!.tracks.map { it.id })
            }
        }
    }

    /** A streamed song put in a playlist is in the library (and My music) by itself. */
    @Test fun aSongInAPlaylistIsInTheLibrary() {
        val name = "Deleting test: library"
        val s = song("in-list")
        withService(TestService(emptyList()), name) {
            Harness.ui {
                assertFalse(StreamLibrary.inLibrary(s))
                val id = Music.lists.create(name).id
                Music.addToPlaylist(id, listOf(s))
                assertTrue(StreamLibrary.inLibrary(s))
                assertTrue(StreamLibrary.songs().any { it.id == s.id })
            }
        }
    }
}
