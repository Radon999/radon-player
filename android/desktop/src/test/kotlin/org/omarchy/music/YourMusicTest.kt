package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Your music as the tabs show it: a song in your folders is one of your songs, its album tag says which tab it is
 *  in, and a tab picked by hand (Tagger > Tab) wins until it is taken back. No file is touched: the songs are the
 *  test's own. */
class YourMusicTest {
    private fun mine(id: String, album: String) =
        Track("ym-$id", "file", "Song $id", "Your Music Test Band", file = "/your-music-test/$id.flac").copy(album = album)

    /** (9.2.8) A release labeled a single with two songs on it is an EP, in the tabs and for each of its songs; one with a
     *  second version of its song stays a single; one put in Singles by hand stays there. */
    @Test fun aSingleWithTwoSongsIsAnEp() {
        Harness.foldersRead()   // (else the read of the folders as the app starts can take the songs of the test away midway)
        val had = Music.local.files
        val two = listOf(mine("two-a", "Your Two - Single"), mine("two-b", "Your Two - Single"))
        val one = listOf(mine("one-a", "Your One - Single").copy(title = "Alone"), mine("one-b", "Your One - Single").copy(title = "Alone (Acoustic)"))
        val album = mine("same-name", "Your One")
        try {
            Harness.ui {
                Music.local.files = had + two + one + album; Music.musicVersion++
                assertEquals(listOf("ep", "ep"), two.map(YourMusic::tabOf))
                assertEquals("ep", YourMusic.releaseKind(two[0].album, two))
                assertEquals("known from one of them", "ep", YourMusic.releaseKind(two[0].album, two.take(1)))
                assertEquals(listOf("single", "single"), one.map(YourMusic::tabOf))
                assertEquals("single", YourMusic.releaseKind(one[0].album, one))
                YourMusic.setTab(two, "single")
                assertEquals("put there by hand", listOf("single", "single"), two.map(YourMusic::tabOf))
                assertEquals("single", YourMusic.releaseKind(two[0].album, two))
            }
        } finally {
            Harness.ui {
                two.forEach { Music.tabPicks.remove(YourMusic.tabKey(it)) }
                Music.local.files = had; Music.musicVersion++; Music.saveState()
            }
        }
    }

    @Test fun theTabASongIsIn() {
        Harness.foldersRead()   // (else the read of the folders as the app starts can take the songs of the test away midway)
        val had = Music.local.files
        val ep = mine("ep", "Your Music Test - EP"); val plain = mine("plain", "Your Music Test Album")
        try {
            Harness.ui {
                Music.local.files = had + listOf(ep, plain); Music.musicVersion++
                assertTrue("a song in your folders is one of your songs", YourMusic.songs().any { it.id == ep.id })
                assertEquals("ep", YourMusic.tabOf(ep))
                assertEquals("album", YourMusic.tabOf(plain))
                assertEquals("ep", YourMusic.releaseKind(ep.album, listOf(ep)))
                assertNull("a stream is not yours: in no tab", YourMusic.tabOf(Track("ym-stream", "tidal", "Stream", "Your Music Test Band")))

                YourMusic.setTab(listOf(plain), "single")
                assertEquals("put there by hand", "single", YourMusic.tabOf(plain))
                assertEquals("single", YourMusic.releaseKind(plain.album, listOf(plain)))
                YourMusic.setTab(listOf(plain), null)
                assertEquals("taken back: where its tags put it", "album", YourMusic.tabOf(plain))
            }
        } finally {
            Harness.ui {
                Music.tabPicks.remove(YourMusic.tabKey(ep)); Music.tabPicks.remove(YourMusic.tabKey(plain))
                Music.local.files = had; Music.musicVersion++; Music.saveState()
            }
        }
    }

    @Test fun yourSongsByAlbumAndByFolderHoldEverySong() {
        Harness.foldersRead()   // (else the read of the folders as the app starts can take the songs of the test away midway)
        val had = Music.local.files
        val a = mine("a", "Your Music Test Album"); val b = mine("b", "Your Music Test Album")
        try {
            Harness.ui {
                Music.local.files = had + listOf(a, b); Music.musicVersion++
                val album = YourMusic.albums().first { (_, songs) -> songs.any { it.id == a.id } }
                assertEquals("Your Music Test Album", album.first.title)
                assertEquals("it says how many songs it has", album.second.size.toString(), album.first.count)
                assertTrue(album.second.any { it.id == b.id })
                assertEquals("every song is in one folder", YourMusic.songs().size, YourMusic.folderSongs().sumOf { it.second.size })
                assertEquals("and under one genre", YourMusic.songs().size, YourMusic.genres().sumOf { it.second.size })
            }
        } finally {
            Harness.ui { Music.local.files = had; Music.musicVersion++ }
        }
    }
}
