package org.omarchy.music

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Artists tab the same on both devices: pictures and names from the main one (ArtistsMatch). */
class ArtistsMatchTest {
    private fun jpeg(n: Int) = ByteArray(1500) { (it % n).toByte() }.also { it[0] = 0xFF.toByte(); it[1] = 0xD8.toByte(); it[2] = 0xFF.toByte() }

    @Test fun anArtistGetsTheMainDevicesPicture() {
        val c = Harness.ctx
        val k = norm("Made Up Yung"); val yours = setOf(k)
        Pictures.takeSent(c, mapOf(k to ArtistPic("https://example.com/here.jpg", "Deezer")), true, yours) { null }
        assertEquals(1, Pictures.takeSent(c, mapOf(k to ArtistPic("https://example.com/right.jpg", "you", mine = true)), true, yours) { null })
        assertEquals("https://example.com/right.jpg", Pictures.known("Made Up Yung")!!.image)
        assertTrue("not looked for again", Pictures.settled(Pictures.known("Made Up Yung")))
        assertEquals("the same one is no change", 0, Pictures.takeSent(c, mapOf(k to ArtistPic("https://example.com/right.jpg", "you", mine = true)), true, yours) { null })
        // one picked here since stays, and goes to the main device
        Pictures.chooseArtist("Made Up Yung", "https://example.com/mine.jpg")
        assertEquals(0, Pictures.takeSent(c, mapOf(k to ArtistPic("https://example.com/right.jpg", "you", mine = true)), true, yours) { null })
        assertEquals("https://example.com/mine.jpg", Pictures.toSend(false).getValue(k).first.url)
        assertTrue(Pictures.toSend(false).getValue(k).first.at > 0)
        assertEquals("an artist that isn't yours here", 0, Pictures.takeSent(c, mapOf(norm("Nobody Here") to ArtistPic("https://example.com/n.jpg")), true, yours) { null })
    }

    @Test fun aPictureThatIsAFileGoesAcrossOnce() {
        val c = Harness.ctx
        val f = File(c.filesDir, "picked-artist.jpg").apply { writeBytes(jpeg(7)) }
        Pictures.chooseArtist("Made Up Filed", f.path)
        val sent = ArtistsMatch.out(true, emptyMap(), fresh = true)
        val p = sent.artists.getValue(norm("Made Up Filed"))
        assertTrue(p.url.isEmpty() && p.pic in sent.pics)
        assertFalse("sent already in this run", p.pic in ArtistsMatch.out(true, emptyMap(), fresh = false).pics)
        assertFalse("the other device has it", p.pic in ArtistsMatch.out(true, mapOf("pic#${p.pic}" to p.pic), fresh = true).pics)
        // taken by another artist here, as the other device would: the picture kept, under the mark it came with
        val k = norm("Made Up Other")
        assertEquals("the picture didn't come: nothing is changed", 0, Pictures.takeSent(c, mapOf(k to p), true, setOf(k)) { null })
        assertEquals(1, Pictures.takeSent(c, mapOf(k to p), true, setOf(k)) { m -> java.util.Base64.getDecoder().decode(sent.pics.getValue(m)) })
        assertEquals(jpeg(7).toList(), File(Pictures.known("Made Up Other")!!.image).readBytes().toList())
        assertTrue(p.pic in Pictures.marksHere(c))
        assertEquals("sent back as the same picture", p.pic, Pictures.toSend(true).getValue(k).first.pic)
    }

    @Test fun aBackupKeepsWhenAPictureWasPicked() {
        Harness.ctx
        Pictures.chooseArtist("Made Up Kept", "https://example.com/kept.jpg")
        val at = Pictures.known("Made Up Kept")!!.at
        val (text, _) = Pictures.picked()
        Pictures.chooseArtist("Made Up Kept", "https://example.com/other.jpg")
        Pictures.takePicked(Harness.ctx, text, emptyMap())
        assertEquals("https://example.com/kept.jpg", Pictures.known("Made Up Kept")!!.image)
        assertEquals(at, Pictures.known("Made Up Kept")!!.at, 0.0)
    }

    private fun song(id: String, artist: String) = Track(id = id, source = "file", title = "Song $id", artist = artist, album = "Made Up", duration = 200.0, file = "/made-up/$id.flac")

    @Test fun aCreditOfSeveralIsNotListedBesideItsArtist() {
        Harness.ctx
        assertEquals(listOf("Wiz Made Up"), ArtistSongs.others(listOf(song("a", "Wiz Made Up, Someone"), song("b", "Wiz Made Up")), emptySet(), emptyMap()) { emptyList() })
        assertEquals("he is among the most played", emptyList<String>(), ArtistSongs.others(listOf(song("a", "Wiz Made Up, Someone")), setOf(norm("Wiz Made Up")), emptyMap()) { emptyList() })
    }

    @Test fun theNamesAreTheMainDevices() {
        Harness.ctx
        val on = Prefs.on(TagMatch.ON); val main = Prefs.text(TagMatch.MAIN, "pc")
        try {
            Prefs.set(TagMatch.ON, true); Prefs.setText(TagMatch.MAIN, if (TagMatch.here == "pc") "phone" else "pc")
            val both = song("c", "Gorillaz Made Up Sound"); val mine = song("d", "Only On This One")
            ArtistsMatch.takeNames(listOf("Gorillaz Made Up"), listOf(both to both.file!!))
            val names = listOf("Gorillaz Made Up", "Gorillaz Made Up Sound", "Only On This One")
            assertEquals(listOf("Gorillaz Made Up", "Only On This One"), ArtistsMatch.shown(names, listOf(both, mine)))
            // given another artist here since: listed at once, before the next sync
            val now = both.copy(artist = "Newly Named")
            assertEquals(listOf("Newly Named"), ArtistsMatch.shown(listOf("Newly Named"), listOf(now, mine)))
            Prefs.setText(TagMatch.MAIN, TagMatch.here)
            assertEquals("the main device lists its own", names, ArtistsMatch.shown(names, listOf(both, mine)))
        } finally { Prefs.set(TagMatch.ON, on); Prefs.setText(TagMatch.MAIN, main) }
    }
}
