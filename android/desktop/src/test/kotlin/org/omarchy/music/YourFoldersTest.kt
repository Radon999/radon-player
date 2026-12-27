package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Your music folders: a song whose file moved is followed in your playlists, the same song of yours is found for
 *  one that is gone, and a file that isn't here is known not to be. No file is touched: the songs and the playlist
 *  are the test's own. */
class YourFoldersTest {
    private fun mine(id: String, title: String, where: String) =
        Track("yf-$id", "file", title, "Folders Test Band", file = "/your-folders-test/$where/$id.flac")

    @Test fun aMovedSongIsFollowedInYourPlaylists() {
        Harness.ctx
        val name = "Your folders test playlist"
        val old = mine("old", "Moved Song", "before"); val new = mine("new", "Moved Song", "after")
        val other = mine("other", "Other Song", "before")
        try {
            Harness.ui {
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(old, other))
                YourFolders.relink(mapOf(old.id to new))
                val now = Music.lists.get(id)!!.tracks
                assertEquals("the moved one is the new one, in its place; the other is left", listOf(new.id, other.id), now.map { it.id })
                assertEquals(new.file, now[0].file)
            }
        } finally {
            Harness.ui { Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }; Music.musicVersion++ }
        }
    }

    @Test fun theSameSongOfYoursIsFoundForOneThatIsGone() {
        Harness.ctx
        val had = Music.local.files
        val gone = mine("gone", "Found Again Song", "before"); val here = mine("here", "Found Again Song", "after")
        try {
            Harness.ui {
                Music.local.files = had + here; Music.musicVersion++
                assertEquals(here.id, YourFolders.hereCopy(gone)?.id)
                assertNull("no other copy of a song nobody has", YourFolders.hereCopy(mine("none", "A Song Nobody Has Here", "before")))
            }
        } finally {
            Harness.ui { Music.local.files = had; Music.musicVersion++ }
        }
    }

    @Test fun aStreamingSongYouHaveIsYourFileInYourPlaylists() {
        Harness.ctx
        // (the app's first read of the music folders over: it puts what it found in place of the files given here)
        Harness.until("the first read of your folders") { Harness.ui { !Music.local.scanning } }
        val had = Music.local.files
        val name = "Your folders local first playlist"
        val file = mine("lf-file", "Local First Song", "here")
        val stream = Track("yf-lf-stream", "tidal", "Local First Song", "Folders Test Band")
        val other = Track("yf-lf-other", "tidal", "Nobody Has This Song", "Folders Test Band")
        try {
            val id = Harness.ui {
                Music.local.files = had + file; Music.musicVersion++
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(stream, other))
                YourPlaylists.localFirst()
                id
            }
            Thread.sleep(1500); Harness.ui { println("local first: file listed ${Music.local.files.any { it.id == file.id }}, the stream's own copy ${Music.localOf(stream).id}, reading ${Music.local.scanning}, in it ${Music.lists.get(id)?.tracks?.map { it.id }}") }
            Harness.until("the stream swapped for the file") { Harness.ui { Music.lists.get(id)!!.tracks.any { it.id == file.id } } }
            Harness.ui {
                assertEquals("your file in the stream's place; a song you don't have stays a stream", listOf(file.id, other.id), Music.lists.get(id)!!.tracks.map { it.id })
                Music.addToPlaylist(id, listOf(stream))
                assertEquals("adding the stream again adds nothing: your file is in it", 2, Music.lists.get(id)!!.tracks.size)
            }
        } finally {
            Harness.ui { Music.local.files = had; Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }; Music.musicVersion++ }
        }
    }

    /** (9.0.5) A song tagged anew after it was put in a playlist: shown there as its file says now, so its plays (counted
     *  under its album) are its own there too. The playlist itself isn't changed by it: nothing to sync. */
    @Test fun aSongTaggedAnewIsShownSoInYourPlaylists() {
        Harness.ctx
        val had = Music.local.files
        val name = "Your folders retagged playlist"
        val old = mine("rt", "Retagged Song", "here").copy(album = "An EP")
        val now = old.copy(album = "An Album", artist = "Folders Test Band, Guest")
        try {
            val (id, at) = Harness.ui {
                Music.local.files = had + now; Music.musicVersion++
                val p = Music.lists.create(name)
                Music.lists.add(p.id, listOf(old))
                YourFolders.followTags()
                p.id to Music.lists.get(p.id)!!.updated
            }
            Harness.until("the playlist follows the file") { Harness.ui { Music.lists.get(id)!!.tracks[0].album == "An Album" } }
            Harness.ui {
                val p = Music.lists.get(id)!!
                assertEquals(now.artist, p.tracks[0].artist); assertEquals(old.id, p.tracks[0].id)
                assertEquals("not a change to the playlist", at, p.updated, 0.0)
            }
        } finally {
            Harness.ui { Music.local.files = had; Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }; Music.musicVersion++ }
        }
    }

    /** (9.0.5) The phone's file in a synced playlist, here on the PC: one this PC names in its own way is linked to it; one it
     *  hasn't got isn't called here, and one named only by its artist gets its name back from its file's. */
    @Test fun theOtherDevicesFilesAreLinkedOrSaidNotToBeHere() {
        Harness.ctx
        val had = Music.local.files
        val name = "Your folders other device playlist"
        val who = "Folders Test Singer"
        val theirs = Track("yf-o1", "file", "$who - Demo Song [DEMO]", who, file = "/storage/emulated/0/Music/$who - Demo Song [DEMO].mp3", duration = 100.0)
        val nameless = Track("yf-o2", "file", who, who, file = "/storage/emulated/0/Music/Cloud Test Song - $who.mp3", duration = 222.0)
        val here = Track("yf-o3", "file", "Demo Song [DEMO]", who, duration = 100.0,
            file = (if (System.getProperty("os.name").orEmpty().startsWith("Windows")) "C:\\your-folders-test\\" else "/your-folders-test/") + "$who - Demo Song [DEMO].mp3")   // (an address of this PC's own)
        try {
            Harness.ui {
                Music.local.files = had + here; Music.musicVersion++
                val id = Music.lists.create(name).id
                Music.lists.add(id, listOf(theirs, nameless))
                assertFalse(FilesHere.here(theirs)); assertTrue(FilesHere.here(here))
                Prefs.set("adopt_files", true)
                YourFolders.adoptFiles()
                val now = Music.lists.get(id)!!.tracks
                assertEquals("linked to this PC's file of it", here.id, now[0].id)
                assertEquals("named as its file is", "Cloud Test Song", now[1].title)
                assertFalse("and not said to be here", FilesHere.here(now[1]))
            }
        } finally {
            Harness.ui { Prefs.set("adopt_files", false); Music.local.files = had
                Music.lists.all().filter { it.name == name }.forEach { Music.lists.delete(it.id) }; Music.musicVersion++ }
        }
    }

    @Test fun aFileThatIsNotHereIsKnown() {
        Harness.ctx
        assertTrue("a stream has no file to miss", YourFolders.fileHere(Track("yf-stream", "tidal", "Stream", "Folders Test Band")))
        assertFalse(YourFolders.fileHere(mine("missing", "Missing Song", "nowhere")))
    }

    @Test fun choosingTheSameFoldersChangesNothing() {
        Harness.ctx
        Harness.ui {
            val had = Music.folders
            YourFolders.choose(had)
            assertEquals(had, Music.folders)
        }
    }
}
