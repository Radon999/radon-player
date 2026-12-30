package org.omarchy.music

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.2.4, the owner's: "after going through a few sets… it rewinded. It played the set that I had already heard first, with
 *  the exact same order of songs… I want to make sure that the DJ never rewinds like this. New things unless the user rewinds
 *  and starts back through the sets") The DJ's queue three sets in, sent back in every way that was found, and going back
 *  yourself still going back. */
class DjNeverRewindsTest {
    private val engine: FakeEngine by lazy { FakeEngine().also { e -> Harness.ui { Music.player = e } } }

    /** Three sets of three, a song asked for (no set of its own) in the second, and that song again before the last one. */
    private fun ready(at: Int): List<Track> {
        Harness.ctx; engine
        val f = Harness.files("rewind", 10); val asked = Harness.files("rewindask", 1)[0]
        val q = f.take(3).map { it.copy(dj = 1) } + f.subList(3, 5).map { it.copy(dj = 2) } + asked + f[5].copy(dj = 2) + f.subList(6, 9).map { it.copy(dj = 3) } + asked + f[9].copy(dj = 3)
        Harness.ui {
            Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off"; Music.chooseDjVoice(false)
            Music.djStop()
            Dj.playFrom("nothing", emptyList(), whole = true)   // (no set of its own made meanwhile)
            Music.playFrom(f.take(1), 0, radio = false)
            PlaybackCore.queue = q; PlaybackCore.index = 0
            DjDirector.dj = Dj.State(on = true, sets = (1..3).associate { "$it" to Dj.Info("ask", "Set $it.") })
        }
        go { Music.playIndex(at) }
        assertEquals(at, Music.index)
        return q
    }
    private val scopeWas = Dj.scope
    private var wakes = false
    @After fun back() {
        Harness.ui { DjDirector.djBusy = null; Music.djStop(); Music.repeat = "off"; Prefs.set(WakeRules.PREF, wakes) }
        Dj.playFrom(scopeWas?.first, scopeWas?.second)
    }

    /** Does it, and waits for the player to have the song the queue is on. */
    private fun go(what: () -> Unit) {
        val n = engine.loads.size
        Harness.ui(what)
        Harness.until("the song loaded") { engine.loads.size > n && engine.loads.last().id == Music.current()?.id }
    }

    @Test fun sentBackByItselfTheDjGoesOn() {
        ready(7)
        go { PlaybackCore.index = 0; Music.loadCurrent() }
        assertEquals("the song after the last one played, not the first set", 8, Music.index)
        go { PlaybackCore.index = 5; Music.loadCurrent() }
        assertEquals(9, Music.index)
        go { Music.next() }
        assertEquals("and on as ever", 10, Music.index)
    }

    @Test fun goingBackYourselfGoesBack() {
        ready(7)
        go { Music.playIndex(0) }
        assertEquals("a song tapped in the queue", 0, Music.index)
        go { Music.next() }
        assertEquals("the sets from there", 1, Music.index)
        go { Music.position = 0.0; engine.seekTo(0); Music.previous() }
        assertEquals("Previous", 0, Music.index)
    }

    /** The song asked for is in the queue twice: Next then Previous on the headphones (the DJ listens) went to its first
     *  place, and the DJ played everything since once more. */
    @Test fun nextThenPreviousStaysWhereYouWere() {
        val q = ready(10)
        assertEquals("the song at 6 again", q[5].id, Music.current()?.id)
        Harness.ui { wakes = WakeWord.on; Prefs.set(WakeRules.PREF, true) }
        Harness.ui { PlaybackCore.paused = false }   // (the test's player never says so itself; paused, Next would ask the DJ)
        go { PlayButtons.next() }
        assertEquals(11, Music.index)
        go { PlayButtons.previous() }
        assertEquals("where you were, not its first place", 10, Music.index)
    }

    /** The DJ turned off by something outside the app, on a song you had asked for: it is back on, not round to the start. */
    @Test fun droppedOnASongYouAskedForItIsBackOn() {
        ready(10)
        go { Prefs.setText("dj_off_by_you", "no"); DjDirector.dj = DjDirector.dj.copy(on = false); Music.repeat = "all"; Music.next() }
        assertTrue("the DJ is on again", Music.dj.on)
        assertEquals("the next song", 11, Music.index)
        Harness.ui { Music.next() }
        Thread.sleep(300)
        assertTrue("not round again (${Music.index})", Music.index >= 11)
    }
}
