package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.ApplePlayer
import org.omarchy.music.ui.C
import org.omarchy.music.ui.MusicTab
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.queueHistoryButton
import org.omarchy.music.ui.queueHistoryRows
import java.io.File

/** (9.2.4) Queue History, above Your queues, and Radon Player History, at the bottom of Statistics: what they hold, and how
 *  they look (build/shown-queue-history.png, build/shown-radon-history.png). */
@OptIn(ExperimentalTestApi::class)
class HistoryPagesTest {
    private val engine: FakeEngine by lazy { FakeEngine().also { e -> Harness.ui { Music.player = e } } }

    private fun shot(test: ComposeUiTest, name: String) = with(test) {
        val out = File(System.getProperty("user.dir"), "build").apply { mkdirs() }
        javax.imageio.ImageIO.write(onAllNodes(isRoot())[0].captureToImage().toAwtImage(), "png", File(out, "shown-$name.png"))
    }
    /** Now playing with its queue open, drawn as the app draws it. */
    private fun nowPlaying(name: String) = Harness.ui {
        val s = ImageComposeScene(920, 1800, Density(2f)) { Box(Modifier.size(460.dp, 900.dp).background(C.bg)) { ApplePlayer(remember { Ui().apply { pane = "queue" } }) } }
        try {
            for (i in 0L..20L) { s.render(i * 50_000_000); Thread.sleep(20) }
            File(System.getProperty("user.dir"), "build").apply { mkdirs() }.resolve("shown-$name.png").writeBytes(s.render(1_100_000_000).encodeToData()!!.bytes)
        } finally { s.close() }
    }
    private fun go(what: () -> Unit) {
        val n = engine.loads.size
        Harness.ui(what)
        Harness.until("the song loaded") { engine.loads.size > n && engine.loads.last().id == Music.current()?.id }
        Harness.until("it began") { QueueHistory.before.lastOrNull()?.track?.id != Music.current()?.id }
    }
    private fun played() = QueueHistory.before.map { it.track.id }

    @Test fun theQueueRemembersWhatPlayedAndGoesBackToIt() {
        Harness.ctx; engine
        val a = Harness.files("hista", 6); val b = Harness.files("histb", 3)
        val multi = Music.multiQueue
        try {
            Harness.ui { Music.djStop(); Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off"; PlaybackCore.chooseMultiQueue(true); Music.listName = "History one" }
            go { Music.playFrom(a, 0, radio = false) }
            assertTrue("nothing before the first song", played().isEmpty())
            repeat(3) { go { Music.next() } }
            assertEquals(a.take(3).map { it.id }, played())
            // another queue has its own, and the first one's is there again as you go back to it
            Harness.ui { Music.listName = "History two" }
            go { Music.playFrom(b, 0, radio = false) }
            assertTrue(played().isEmpty())
            go { Music.next() }
            assertEquals(listOf(b[0].id), played())
            val first = Music.queues.first { it.name == "History one" }.id
            go { Music.switchQueue(first) }
            assertEquals(a.take(3).map { it.id }, played())
            // the page: shown, a song tapped in it, hidden again
            nowPlaying("queue-history-closed")
            Harness.ui { QueueHistory.shown = true }; nowPlaying("queue-history"); Harness.ui { QueueHistory.shown = false }
            runComposeUiTest {   // (the rows alone: Now playing's own screen is always moving, and a test waits for it to be still)
                val ui = Ui()
                setContent { Box(Modifier.size(460.dp, 900.dp).background(C.bg)) { LazyColumn {
                    queueHistoryButton(QueueHistory.before.size); queueHistoryRows(QueueHistory.before, Music.current(), ui) } } }
                onNodeWithText("Queue History · 3", substring = true).assertExists()
                onNodeWithText("Already played").assertDoesNotExist()
                onNodeWithText("Queue History · 3", substring = true).performClick(); waitForIdle()
                assertTrue(QueueHistory.shown)
                onNodeWithText("Playing now").assertExists()
                onNodeWithText(a[2].title).assertExists()
                val n = engine.loads.size
                onNodeWithText(a[2].title).performClick(); waitForIdle()
                Harness.until("back to the song tapped") { engine.loads.size > n && Music.current()?.id == a[2].id && Music.index == 2 }
                onNodeWithText("Hide history").performClick(); waitForIdle()
                assertFalse(QueueHistory.shown)
                onNodeWithText("Already played").assertDoesNotExist()
            }
            Harness.until("going back is in the history too") { played() == a.take(4).map { it.id } }
            // kept for the next run, and in a backup
            Harness.until("written down") { File(Harness.ctx.filesDir, "queue-history.json").let { it.isFile && a[3].id in it.readText() } }
            assertTrue("queue-history.json" in Backup.HELD)
        } finally { Harness.ui { QueueHistory.shown = false; PlaybackCore.chooseMultiQueue(multi); Music.listName = "" } }
    }

    @Test fun aSongNoLongerInTheQueueIsPlayedAgain() {
        Harness.ctx; engine
        val a = Harness.files("histc", 4)
        Harness.ui { Music.djStop(); Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off"; Music.listName = "History three" }
        go { Music.playFrom(a, 0, radio = false) }
        go { Music.next() }
        val was = QueueHistory.before.single()
        Harness.ui { PlaybackCore.queue = PlaybackCore.queue.drop(1); PlaybackCore.index = 0 }
        go { QueueHistory.goBack(was) }
        assertEquals(listOf(a[1].id, a[0].id, a[2].id, a[3].id), Music.queue.map { it.id })
        assertEquals(1, Music.index)
        Harness.ui { Music.listName = "" }
    }

    @Test fun onlyTheAppsOwnPlaysAreInItsHistory() {
        Harness.ctx
        val now = System.currentTimeMillis() / 1000
        val mine = Harness.files("own", 3).mapIndexed { i, t -> t.copy(artist = if (i < 2) "Brindlewood Choir" else "Ostrel Vane", album = if (i < 2) "First Lanterns" else "Low Tide", duration = 200.0) }
        val had = Music.local.files
        try {
            Harness.ui { Music.local.files = had + mine; Music.musicVersion++ }
            fun e(t: Track, n: Int, vararg daysAgo: Int) = PlayEntry(n, 0.0, t, daysAgo.map { now - it * 86400L })
            val m = RadonPlays.add(listOf(e(mine[0], 3, 1, 2, 20), e(mine[1], 4, 100), e(mine[2], 1, 3)), now)
            assertEquals("every one, most played first", listOf(mine[1].id to 4, mine[0].id to 3, mine[2].id to 1), m.lists["all"]!!.songs.map { it.id to it.plays })
            assertEquals(listOf(mine[0].id to 2, mine[2].id to 1), m.lists["week"]!!.songs.map { it.id to it.plays })
            assertEquals(3, m.lists["month"]!!.songs.first { it.id == mine[0].id }.plays)
            assertEquals(listOf("Brindlewood Choir" to 7, "Ostrel Vane" to 1), m.lists["all"]!!.artists.map { it.name to it.plays })
            assertEquals(listOf("First Lanterns" to 7, "Low Tide" to 1), m.lists["all"]!!.albums.map { it.title to it.plays })
            assertEquals(8, m.plays); assertEquals(now - 100 * 86400L, m.since)
            assertEquals("the week's three plays, 200 seconds each", 600L, m.time["week"]!!.secs)
            // the page itself
            Harness.ui { mine.forEach { t -> repeat(3) { Music.plays.add(t) } }; Music.musicVersion++ }
            runComposeUiTest {
                val ui = Ui().apply { tab = "music"; musicView = RadonPlays.VIEW }
                setContent { Box(Modifier.size(900.dp, 800.dp).background(C.bg)) { MusicTab(ui) } }
                waitUntil(timeoutMillis = 8000) { RadonPlays.made != null && !RadonPlays.busy }
                waitUntil(timeoutMillis = 8000) { onAllNodes(androidx.compose.ui.test.hasText(mine[0].title, substring = true)).fetchSemanticsNodes().isNotEmpty() }
                onNodeWithText("the count the app uses for your stats when Last.fm isn't connected", substring = true).assertExists()
                onNodeWithText("RADON PLAYER HISTORY").assertExists()
                onNodeWithText("Remembered merges").assertDoesNotExist()
                shot(this, "radon-history")
                for (k in listOf("Albums", "Artists", "Songs time", "Moods", "Songs")) { onNodeWithText(k).performClick(); waitForIdle() }
            }
        } finally { Harness.ui { Music.local.files = had; Music.musicVersion++; MostPlayed.enter("top") } }
    }

    /** (9.2.5) A song that went on in the car is one play of it, not two, and no repeat; played again after its end, it is one. */
    @Test fun aSongThatMovedToAnotherOutputIsOnePlay() {
        fun e(t: Long, secs: Double, out: String, title: String = "Lantern One") = ListenLog.Entry(t, secs, title, "Brindlewood Choir", out = out)
        val diary = listOf(e(1000, 100.0, "Phone"), e(1100, 100.0, "Car"), e(1200, 200.0, "Car"), e(1400, 60.0, "Car", "Lantern Two"), e(1460, 90.0, "Phone", "Lantern Two"))
        val songs = ListenLog.songs(diary)
        assertEquals(listOf(200.0, 200.0, 150.0), songs.map { it.secs }); assertEquals(550.0, songs.sumOf { it.secs }, 0.01)
        fun repeats(l: List<ListenLog.Entry>) = RepeatFactsRules.inferred(l.map { RepeatFactsRules.Play(it.title, it.artist, it.t, it.secs) }).map { it.first.t }
        assertEquals("as it was: the move to the car taken for a repeat", listOf(1100L, 1200L, 1460L), repeats(diary))
        assertEquals(listOf(1200L), repeats(songs))
    }

    /** (9.2.5, the owner's: 200 plays of a song played 25 times, 32 of one never played) The counts put right as the app does it. */
    @Test fun countsThatSyncsDoubledArePutRight() {
        Harness.ctx
        fun t(id: String, title: String, album: String = "First Lanterns", secs: Double = 200.0) = Track(id, "tidal", title, "Brindlewood Choir", album = album, duration = secs)
        val at = (1L..25L).map { 1_700_000_000 + it * 9000 }
        fun heard(from: Long, title: String, secs: Double, album: String = "First Lanterns") = ListenLog.Entry(from, secs, title, "Brindlewood Choir", album)
        val p = Plays(Harness.ctx)
        p.items.clear()
        p.items["a"] = PlayEntry(203, 9.0, t("a", "Lantern One"), at)
        p.items["b"] = PlayEntry(32, 8.0, t("b", "Lantern Two"))
        // two songs of one name, one of them without its times: the diary's go to the one on that album
        p.items["c"] = PlayEntry(3, 7.0, t("c", "Clouds", "First Lanterns", 200.0), listOf(1_700_000_100, 1_700_009_100, 1_700_018_100))
        p.items["d"] = PlayEntry(16, 6.0, t("d", "Clouds", "Low Tide", 300.0))
        assertTrue(p.doubtful())
        val diary = listOf(heard(1_700_500_000, "Clouds", 290.0, "Low Tide"), heard(1_700_600_000, "Clouds", 20.0, "Low Tide"))
        assertEquals(203 + 32 + 16 - 25 - 1, p.tidy(diary))
        assertEquals(mapOf("a" to 25, "b" to 0, "c" to 3, "d" to 1), p.items.mapValues { it.value.plays })
        assertFalse(p.doubtful()); assertEquals("again: nothing", 0, p.tidy(diary))
        assertEquals("a song never played isn't in the lists", listOf("a", "c", "d"), p.top().map { it.id })
        // a copy taking another's place keeps the time of every play
        p.merge(setOf("a"), t("e", "Lantern One"))
        assertEquals(25 to at, p.items.getValue("e").let { it.plays to it.at })
        p.retire()
    }
}
