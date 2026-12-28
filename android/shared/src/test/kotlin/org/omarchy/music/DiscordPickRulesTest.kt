package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.DiscordPickRules as R

/** (9.1.7, the owner's) The picture given to Discord by hand: once for an album. */
class DiscordPickRulesTest {
    private fun at(url: String, album: String = "Smoke + Mirrors - Sessions", artist: String = "Imagine Dragons", title: String = "Despair", t: Long = 1) = R.Pick(artist, album, title, url, t)
    private fun url(p: List<R.Pick>, title: String, artist: String = "Imagine Dragons", album: String = "Smoke + Mirrors - Sessions") = R.find(p, title, artist, album)?.url

    @Test fun oneSongsAddressIsTheWholeAlbums() {
        val p = R.set(emptyList(), at("https://e/a.jpg"))
        assertEquals("https://e/a.jpg", url(p, "Despair")); assertEquals("https://e/a.jpg", url(p, "Another song", "Imagine Dragons, X Ambassadors"))
        assertEquals("the released album is another one", null, url(p, "Shots", album = "Smoke + Mirrors"))
        assertEquals(null, url(p, "Despair", "Someone Else"))
        val again = R.set(p, at("https://e/b.jpg", title = "Another song", t = 2)); assertEquals(1, again.size); assertEquals("https://e/b.jpg", url(again, "Despair"))
        assertEquals(emptyList<R.Pick>(), R.cleared(again, "Despair", "Imagine Dragons", "Smoke + Mirrors - Sessions"))
    }

    @Test fun aSongWithNoAlbumIsOnItsOwn() {
        val p = R.set(emptyList(), at("https://e/a.jpg", album = ""))
        assertEquals("https://e/a.jpg", url(p, "Despair", album = "")); assertEquals(null, url(p, "Another song", album = ""))
    }

    @Test fun itIsKeptAndBothDevicesMerge() {
        val p = R.set(emptyList(), at("https://e/a.jpg", t = 5)); assertEquals(p, R.parse(R.write(p)))
        assertEquals(emptyList<R.Pick>(), R.parse("")); assertEquals(emptyList<R.Pick>(), R.parse("a\tb\tc\tfile:/x\t1"))
        assertEquals("the newest of two devices'", "https://e/b.jpg", url(p + at("https://e/b.jpg", t = 9) + at("https://e/c.jpg", t = 7), "Despair"))
        assertTrue(R.PREF in SyncRules.LINE_SWITCHES); assertTrue("it syncs", SyncRules.prefSyncs(R.PREF))
        assertTrue("and is in backups", R.PREF !in BackupMerge.DEVICE_SWITCHES)
    }

    @Test fun whatIsPastedFromGoogle() {
        assertEquals("https://i.scdn.co/x.jpg", R.address("  https://i.scdn.co/x.jpg \n")); assertEquals("https://a.b/x.jpg", R.address("http://a.b/x.jpg"))
        assertEquals("https://upload.site/a%20b.jpg?w=1", R.address("https://www.google.com/imgres?q=smoke&imgurl=https%3A%2F%2Fupload.site%2Fa%2520b.jpg%3Fw%3D1&imgrefurl=https%3A%2F%2Fsite%2Fpage&tbnid=1"))
        assertEquals("https://encrypted-tbn0.gstatic.com/images?q=tbn:abc", R.address("https://encrypted-tbn0.gstatic.com/images?q=tbn:abc"))
        assertEquals(null, R.address("smoke and mirrors")); assertEquals("", R.problem("https://a.b/x.jpg")); assertEquals("", R.problem(""))
        assertTrue("itself" in R.problem("data:image/jpeg;base64,/9j/4AAQ")); assertTrue("https://" in R.problem("smoke"))
        assertTrue("too long" in R.problem("https://a.b/" + "x".repeat(300)))
        assertEquals("https://www.google.com/search?tbm=isch&q=Imagine+Dragons+Smoke+%2B+Mirrors+album+cover", R.search("Imagine Dragons", "Smoke + Mirrors"))
        assertEquals("discord", MenuOptionsRules.idOf(R.OPTION))
    }
}
