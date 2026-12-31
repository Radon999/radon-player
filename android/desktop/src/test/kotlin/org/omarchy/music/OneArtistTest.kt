package org.omarchy.music

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import org.omarchy.music.ui.FavShown
import org.omarchy.music.ui.ShownGroups
import org.omarchy.music.ui.TaggerSheet
import org.omarchy.music.ui.Ui

/** (9.1, the owner's) One main artist: the question at a download, the Tagger's button and its list, and Show › Several artists. */
class OneArtistTest {
    private fun song(name: String, artist: String, albumArtist: String): File? {
        val f = File(File(Harness.ctx.cacheDir, "one-artist").apply { mkdirs() }, "$name.flac")
        val ok = runCatching { ProcessBuilder("ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "sine=d=2", "-metadata", "title=$name", "-metadata", "artist=$artist",
            "-metadata", "album_artist=$albumArtist", "-metadata", "album=Made up", f.path).inheritIO().start().waitFor() == 0 }.getOrDefault(false)
        return f.takeIf { ok }
    }
    private fun entry(id: String, title: String, artist: String, file: String) =
        LibEntry(id = id, source = "td", title = title, artist = artist, album = "Made up", file = file, format = "flac", added = 1.0, duration = 2.0)
    private fun tagsOf(id: String) = Tags.read(Harness.ctx, listOf(Music.lib.items[id]!!.file)).let { it["artist"].orEmpty() to it["albumartist"].orEmpty() }

    @Test fun aDownloadGoesUnderTheOnePicked() {
        Harness.ctx
        val a = song("Asked first", "Ann One, Ben Two, Cy Three", "Ann One"); val b = song("Asked after", "Ann One, Dee Four", "Ann One"); val c = song("Never asked", "Ann One, Dee Four", "Ann One")
        Assume.assumeTrue(a != null && b != null && c != null)
        fun t(id: String, title: String, artist: String) = Track(id, "td", title, artist, album = "Made up", duration = 2.0)
        val one = t("one-a", "Asked first", "Ann One, Ben Two, Cy Three"); val two = t("one-b", "Asked after", "Ann One, Dee Four"); val three = t("one-c", "Never asked", "Ann One")
        try {
            Harness.ui { OneArtist.starting(listOf(one)); assertTrue("off: nothing is asked", OneArtist.asks.isEmpty())
                Prefs.set(OneArtistRules.PREF, true); OneArtist.starting(listOf(one, two, three)) }
            assertEquals(listOf("one-a", "one-b"), Harness.ui { OneArtist.asks.map { it.song.id } })
            // answered while it is still coming in
            Harness.ui { OneArtist.answer("Ann One, Ben Two, Cy Three", "Cy Three") }
            Harness.ui { Music.lib.items["one-a"] = entry("one-a", "Asked first", one.artist, a!!.path); Music.lib.items["one-b"] = entry("one-b", "Asked after", two.artist, b!!.path)
                Music.lib.items["one-c"] = entry("one-c", "Never asked", three.artist, c!!.path); Music.musicVersion++ }
            SongMemory.saved(one)
            Harness.until("the one picked, in both tags") { tagsOf("one-a") == ("Cy Three" to "Cy Three") }
            // answered after it is in
            SongMemory.saved(two); Harness.ui {}; Thread.sleep(300)
            assertEquals("waits for the answer", "Ann One, Dee Four" to "Ann One", tagsOf("one-b"))
            Harness.ui { OneArtist.answer("Ann One, Dee Four", "Dee Four"); assertTrue(OneArtist.asks.isEmpty()) }
            Harness.until("written when answered") { tagsOf("one-b") == ("Dee Four" to "Dee Four") }
            Harness.until("the lists too") { Harness.ui { Music.lib.items["one-b"]?.artist == "Dee Four" } }
            // listed under one of them where it was tapped: that one, unasked
            SongMemory.saved(three)
            Harness.until("the one it was listed under") { tagsOf("one-c") == ("Ann One" to "Ann One") }
            assertTrue(Harness.ui { OneArtist.asks.isEmpty() })
        } finally { Harness.ui { Prefs.set(OneArtistRules.PREF, false); listOf("one-a", "one-b", "one-c").forEach { Music.lib.items.remove(it) }; Music.musicVersion++ } }
    }

    @Test fun showLeavesOnlyTheArtistsUnderSeveralNames() {
        Harness.ctx
        val all = listOf("Solo Only", "Joint One", "Joint One, Joint Two")
        try {
            Harness.ui {
                Music.lib.items["sev-1"] = entry("sev-1", "Alone", "Solo Only", "/music/test/s1.flac"); Music.lib.items["sev-2"] = entry("sev-2", "Together", "Joint One, Joint Two", "/music/test/s2.flac")
                Music.musicVersion++
                assertEquals(all, ShownGroups.artists("artists", all) { it })
                FavShown.set("artists", FavShownRules.SEVERAL)
            }
            Harness.until("only the ones under several") { Harness.ui { ShownGroups.artists("artists", all) { it } } == listOf("Joint One", "Joint One, Joint Two") }
            assertTrue(!Harness.ui { ShownGroups.looking("artists") })
        } finally { Harness.ui { FavShown.set("artists", FavShownRules.ALL); Music.lib.items.remove("sev-1"); Music.lib.items.remove("sev-2"); Music.musicVersion++ } }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun theTaggersListGoesAndOneArtistFillsTheBox() {
        Harness.ctx
        val f = song("Blast (feat. Cy Three)", "Ann One, Ben Two, Cy Three", "Ann One")
        Assume.assumeTrue(f != null)
        val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        Harness.ui { Music.lib.items["tag-a"] = entry("tag-a", "Blast (feat. Cy Three)", "Ann One, Ben Two, Cy Three", f!!.path)
            Music.lib.items["tag-b"] = entry("tag-b", "Another", "Zedd Fifty, Zed Six", "/music/test/z.flac"); Music.musicVersion++ }
        val track = Music.lib.items["tag-a"]!!.track()
        try {
            runComposeUiTest {
                val ui = Ui()
                setContent { TaggerSheet(ui, listOf(track)) }
                fun shows(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
                fun box(i: Int) = onAllNodes(hasSetTextAction())[i]   // Title, Artist, Album, Album artist…
                waitUntil("the tags are read", 8000) { shows("One artist?") }
                assertEquals("beside Artist and Album artist", 2, onAllNodesWithText("One artist?").fetchSemanticsNodes().size)
                box(1).performTextReplacement("Zed")
                waitUntil("the names are listed", 4000) { shows("Zedd Fifty") && shows("Zed Six") }
                ImageIO.write(onAllNodes(isRoot()).onFirst().captureToImage().toAwtImage(), "png", File(out, "card-simplistic-tagger-list.png"))
                onAllNodesWithText("Genre").onFirst().performClick()   // away from the box
                waitUntil("the list goes", 4000) { !shows("Zedd Fifty") }
                box(1).assertTextContains("Zed")
                box(1).performTextReplacement("Zedd")
                waitUntil("typing brings it back", 4000) { shows("Zedd Fifty") }
                onAllNodesWithText("Zedd Fifty").onFirst().performClick()
                waitUntil("a name picked: it goes", 4000) { runCatching { box(1).assertTextContains("Zedd Fifty") }.isSuccess }
                assertTrue(!shows("Zed Six"))
                onAllNodesWithText("One artist?")[1].performClick()
                waitUntil("every artist named", 4000) { shows("Ann One") && shows("Ben Two") && shows("Cy Three") }
                onAllNodes(isRoot()).fetchSemanticsNodes().indices.forEach { i -> runCatching {
                    ImageIO.write(onAllNodes(isRoot())[i].captureToImage().toAwtImage(), "png", File(out, "card-simplistic-tagger-one$i.png")) } }
                onAllNodesWithText("Cy Three").onFirst().performClick()
                waitUntil("it is in the album artist's box", 4000) { runCatching { box(3).assertTextContains("Cy Three") }.isSuccess }
                assertTrue("the list has closed", !shows("Ben Two"))
                box(1).assertTextContains("Zedd Fifty")   // (the artist's own box is left as it was)
            }
        } finally { Harness.ui { Music.lib.items.remove("tag-a"); Music.lib.items.remove("tag-b"); Music.musicVersion++ } }
    }
}
