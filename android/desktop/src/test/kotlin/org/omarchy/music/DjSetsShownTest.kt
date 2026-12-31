package org.omarchy.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.ApplePlayer
import org.omarchy.music.ui.C
import org.omarchy.music.ui.DjSetSong
import org.omarchy.music.ui.QHead
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.djSetRows
import org.omarchy.music.ui.djSetsPlayed

/** (9.2.5) DJ History and DJ Coming Up in the DJ's queue: what they show is what played, what plays next, and what Switch it
 *  up plays. Now playing is drawn with them open: build/shown-dj-history.png and build/shown-dj-coming.png. */
@OptIn(ExperimentalTestApi::class)
class DjSetsShownTest {
    private val engine: FakeEngine by lazy { FakeEngine().also { e -> Harness.ui { Music.player = e } } }
    private fun loaded() = engine.loads.lastOrNull()?.id == Music.current()?.id
    private fun closed() { DjHistory.shown = false; DjHistory.comingShown = false; DjHistory.open = emptySet() }

    @After fun backToUsual() {
        Harness.ui { closed(); Music.djStop(); DjDirector.djNew = true }
        Dj.withNew = false
    }

    private fun nowPlaying(name: String) = Harness.ui {
        val s = ImageComposeScene(920, 1800, Density(2f)) { Box(Modifier.size(460.dp, 900.dp).background(C.bg)) { ApplePlayer(remember { Ui().apply { pane = "queue" } }) } }
        try {
            for (i in 0L..20L) { s.render(i * 50_000_000); Thread.sleep(20) }
            File(System.getProperty("user.dir"), "build").apply { mkdirs() }.resolve("shown-$name.png").writeBytes(s.render(1_100_000_000).encodeToData()!!.bytes)
        } finally { s.close() }
    }

    private fun startDj() {
        Harness.ctx; engine
        val songs = Harness.files("djsets", 120)
        Harness.ui {
            Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off"
            val pl = Music.lists.named("DJ sets") ?: Music.lists.create("DJ sets")
            Music.lists.replaceTracks(pl.id, songs)
            Music.chooseDjVoice(false); Music.djStop(); Music.chooseDjNew(false)
        }
        Harness.until("the DJ free to start") { Music.djBusy == null }
        val loads = engine.loads.size
        Harness.ui { Music.djStart() }
        Harness.until("the DJ's first set playing") { Music.dj.on && engine.loads.size > loads && Music.current()?.dj == 1 && loaded() }
        Harness.until("the next sets picked") { Harness.ui { DjDirector.ahead() }.let { it.queued.isNotEmpty() && it.ready.size == 3 && !it.picking } }
    }

    @Test fun whatPlayedAndWhatComesNext() {
        startDj()
        val before = Harness.ui { djSetsPlayed().size }   // (those of other tests' runs)
        val first = Music.dj.sets.getValue("1")
        assertEquals("the set that's on is written down", first.line, DjHistory.all.last().line)
        // the next set of the queue is the one that plays next, and the one that played is in the history with its line
        val next = Harness.ui { DjDirector.ahead() }.queued.first()
        assertEquals(Music.queue.count { it.dj == 2 }, next.songs)
        Harness.ui { DjDirector.djNextSet() }
        Harness.until("the second set introduced") { Music.dj.shown == "2" && loaded() }
        assertEquals(next.kind, Music.dj.sets.getValue("2").kind)
        val played = Harness.ui { djSetsPlayed() }
        assertEquals(before + 1, played.size)
        assertEquals(first.line, played.first().line)
        assertEquals(Dj.kindName(first.kind), played.first().name)
        // (9.2.6) with its songs, though none but the first was played, and the set to come with the ones it then plays
        assertEquals("every song of the set", Music.queue.filter { it.dj == 1 }.map { it.id }, played.first().songs.map { it.id })
        assertEquals("the songs that were to come", next.list.map { it.id }, Music.queue.filter { it.dj == 2 }.map { it.id })

        // Switch it up plays the one it says it would
        Harness.until("one ready to switch to") { Harness.ui { DjDirector.ahead() }.let { it.switch != null && it.ready.size == 3 && !it.picking } }
        val to = Harness.ui { DjDirector.ahead() }.switch
        assertNotNull(to)
        assertEquals("looking changes nothing", to, Harness.ui { DjDirector.ahead() }.switch)
        nowPlaying("dj-closed")
        Harness.ui { DjHistory.shown = true; DjHistory.flip(played.first().key) }; nowPlaying("dj-history")
        Harness.ui { DjHistory.shown = false; DjHistory.comingShown = true; DjDirector.ahead().let { DjHistory.flip(it.queued.first().key); DjHistory.flip(it.ready.first().key) } }; nowPlaying("dj-coming")
        Harness.ui { closed() }
        val was = Music.dj.shown
        Harness.ui { Music.djSwitch() }
        Harness.until("switched") { Music.dj.shown != was && loaded() }
        assertEquals(to!!.kind to to.detail, Music.dj.sets.getValue(Music.dj.shown!!).let { it.kind to it.detail })
        assertEquals(before + 2, Harness.ui { djSetsPlayed().size })
        assertEquals("the songs Switch it up said it would play", to.list.map { it.id }, Music.queue.filter { it.dj.toString() == Music.dj.shown }.map { it.id })
        // a song of an old set tapped plays, and the DJ goes on
        val old = played.first().songs.last()
        Harness.ui { DjHistory.play(old) }
        Harness.until("the old song playing") { Music.current()?.id == old.id && loaded() }
        assertTrue(Music.dj.on)

        // kept for the next run, and in a backup
        Harness.until("written down") { File(Harness.ctx.filesDir, "dj-history.json").let { it.isFile && first.line.take(12) in it.readText() } }
        assertTrue("dj-history.json" in Backup.HELD)
        // only in the DJ's queue
        Harness.ui { Music.djStop() }
        assertEquals(DjSetRules.Ahead(), Harness.ui { DjDirector.ahead() })
    }

    /** (9.2.7) Skip to this set: one of those made ahead that isn't Switch it up's, then the one in the queue. */
    @Test fun skipToASet() {
        startDj()
        val ahead = Harness.ui { DjDirector.ahead() }
        val third = ahead.ready.last { it != ahead.switch }
        Harness.ui { DjDirector.djSkipTo(third) }
        Harness.until("on to the set picked") { Music.dj.shown != "1" && loaded() }
        assertEquals(third.kind to third.detail, Music.dj.sets.getValue(Music.dj.shown!!).let { it.kind to it.detail })
        assertEquals(third.list.map { it.id }, Music.queue.filter { it.dj.toString() == Music.dj.shown }.map { it.id })
        assertEquals("from its first song", third.list.first().id, Music.current()?.id)
        val left = Harness.ui { DjDirector.ahead() }.ready.map { it.made } + Harness.ui { DjDirector.ahead() }.queued.map { it.list.first().id }
        assertFalse("not to come twice", third.made in left)
        Harness.until("a next set in the queue") { Harness.ui { DjDirector.ahead() }.queued.isNotEmpty() }
        val next = Harness.ui { DjDirector.ahead() }.queued.first()
        Harness.ui { DjDirector.djSkipTo(next) }
        Harness.until("on to the one in the queue") { Music.dj.shown == next.n.toString() && loaded() }
        assertEquals(next.list.first().id, Music.current()?.id)
        // one that has gone meanwhile: nothing changes
        val at = Music.index
        Harness.ui { DjDirector.djSkipTo(third) }
        assertEquals(at, Music.index); assertTrue(Music.dj.on)
    }

    /** (9.2.7) A song further into a set to come, tapped: the set begins there, the songs before it are left out, the rest play,
     *  and the DJ says the set's line, naming none that were left out. */
    @Test fun aSongOfASetToComeTapped() {
        startDj()
        fun begun(set: DjSetRules.Coming, at: Int) {
            val was = Music.dj.shown; val others = Harness.ui { DjDirector.ahead() }.ready.map { it.made } - set.made
            Harness.ui { DjDirector.djSkipTo(set, set.list[at]) }
            Harness.until("the set begun from its song") { Music.dj.shown != was && loaded() }
            assertEquals("the song tapped plays", set.list[at].id, Music.current()?.id)
            val n = Music.dj.shown!!
            assertEquals("the rest of the set after it", set.list.drop(at).map { it.id }, Music.queue.drop(Music.index).takeWhile { it.dj.toString() == n }.map { it.id })
            assertTrue("none of those before it", set.list.take(at).none { g -> Music.queue.any { it.id == g.id && it.dj.toString() == n } })
            val said = Music.dj.sets.getValue(n)
            assertEquals(set.kind to set.detail, said.kind to said.detail)
            assertTrue(said.line.isNotBlank()); assertTrue(n in Music.dj.said)
            set.list.take(at).forEach { assertFalse(said.line, "“${it.title}”" in said.line + said.fact) }
            assertEquals("the line in the history", said.line, DjHistory.all.last().line)
            assertTrue("the others wait still", Harness.ui { DjDirector.ahead() }.let { a -> others.count { o -> a.ready.any { it.made == o } } >= others.size - 1 })
        }
        begun(Harness.ui { DjDirector.ahead() }.ready.first { it.list.size > 2 }, 1)   // one made ahead, its second song
        Harness.until("a next set in the queue") { Harness.ui { DjDirector.ahead() }.queued.isNotEmpty() }
        begun(Harness.ui { DjDirector.ahead() }.queued.first(), 2)                     // the one in the queue, its third
    }

    @Test fun theButtonsOpenAndClose() {
        Harness.ctx
        Harness.ui { closed() }
        fun song(id: String) = Track(id, title = "Song $id", artist = "Band $id")
        val played = listOf(DjSetRules.Played("throwback", "Throwback", "2019", "Back to 2019.", at = 1_700_000_000, n = 1, songs = listOf(song("a"), song("b"))),
            DjSetRules.Played("mix", "Mix", "", "A mix.", at = 1_600_000_000, n = 1))
        val ahead = DjSetRules.Ahead(listOf(DjSetRules.Coming("genre", "Your genre", "indie rock", 2, listOf(song("c"), song("d")))), listOf(DjSetRules.Coming("mood:Happy", "Happy songs", "Happy", 5)), switchAt = 0)
        runComposeUiTest {
            setContent { Box(Modifier.size(460.dp, 900.dp).background(C.bg)) { LazyColumn {
                djSetRows(played, ahead, Color.White, Color.Gray, { t, tap -> DjSetSong(t, remember { Ui() }, tap) }) { t, s, tap -> QHead(t, s, null, onTitle = tap) {} } } } }
            onNodeWithText("Throwback · 2019", substring = true).assertDoesNotExist()
            onNodeWithText("DJ History · 2", substring = true).performClick(); waitForIdle()
            onNodeWithText("Throwback · 2019", substring = true).assertExists()
            onNodeWithText("Back to 2019.").assertExists()
            onNodeWithText("Song a").assertDoesNotExist()
            onNodeWithText("Throwback · 2019", substring = true).performClick(); waitForIdle()
            onNodeWithText("Song a").assertExists(); onNodeWithText("Song b").assertExists()
            onNodeWithText("Throwback · 2019", substring = true).performClick(); waitForIdle()
            onNodeWithText("Song a").assertDoesNotExist()
            onNodeWithText("Mix", substring = true).performClick(); waitForIdle()
            onNodeWithText("Its songs weren't kept", substring = true).assertExists()
            onNodeWithText("DJ Coming Up · 2", substring = true).performClick(); waitForIdle()
            onNodeWithText("1.  Your genre · indie rock", substring = true).assertExists()
            onNodeWithText("2.  Happy songs", substring = true).assertExists()
            onNodeWithText("2 songs, in the queue").assertExists()
            onNodeWithText("1.  Your genre · indie rock", substring = true).performClick(); waitForIdle()
            onNodeWithText("Song c").assertExists(); onNodeWithText("Song d").assertExists()
            onAllNodesWithText("Skip to this set").assertCountEquals(1)   // (the opened set's, not DJ History's)
            onNodeWithText("5 songs, picked and waiting · Switch it up plays this").assertExists()
            onNodeWithText("DJ Coming Up · 2", substring = true).performClick(); waitForIdle()
            onNodeWithText("1.  Your genre · indie rock", substring = true).assertDoesNotExist()
        }
        assertTrue(DjHistory.shown); assertFalse(DjHistory.comingShown)
    }
}
