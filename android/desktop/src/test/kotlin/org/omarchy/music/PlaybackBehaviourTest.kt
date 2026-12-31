package org.omarchy.music

import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A player that plays nothing: it notes what it was told (the songs loaded, play and pause, its volume), for the
 *  tests. While it "plays", its place in the song moves on with the clock, as a real player's does, up to the song's
 *  length (it never says the song ended by itself: [end] does). Crossfade's second player is another of these. */
class FakeEngine : Engine {
    class Load(val id: String, val uri: String, val startMs: Long)
    val loads = CopyOnWriteArrayList<Load>()
    /** The second players asked of this one (crossfade's ending song), and where each was to start. */
    val tails = CopyOnWriteArrayList<FakeEngine>()
    @Volatile var startedAt = 0L
    @Volatile var released = false
    @Volatile var loudest = 0f   // the loudest it was ever set
    @Volatile var pauses = 0
    @Volatile override var durationMs = 0L
    @Volatile override var state = Engine.IDLE
    @Volatile private var uri: String? = null
    @Volatile private var base = 0L                       // where it was when the clock was last set
    @Volatile private var since = System.nanoTime()
    @Volatile private var playing = false
    private var sounding: (() -> Unit)? = null

    override var positionMs: Long
        get() {
            val p = if (isPlaying) base + (System.nanoTime() - since) / 1_000_000 else base
            return if (durationMs > 0) minOf(p, durationMs) else p
        }
        set(v) { base = v; since = System.nanoTime() }
    override var playWhenReady: Boolean
        get() = playing
        set(v) { val at = positionMs; playing = v; positionMs = at }   // the clock starts, or stops, from here
    @Volatile private var vol = 1f
    override var volume: Float
        get() = vol
        set(v) { vol = v; if (v > loudest) loudest = v }
    override val isPlaying get() = playing && state == Engine.READY
    override val hasItem get() = uri != null
    override val currentUri get() = uri
    override val audioRate = 0
    override val audioBits = 0
    override fun play() { playWhenReady = true; sounding?.let { s -> sounding = null; s() } }
    override fun pause() { pauses++; playWhenReady = false }
    override fun seekTo(ms: Long) { positionMs = ms }
    override fun load(item: PlayItem, startMs: Long) {
        loads += Load(item.id, item.uri, startMs); uri = item.uri; durationMs = 0; state = Engine.READY; positionMs = startMs
    }
    override fun setSpeed(speed: Float, pitch: Float) {}
    override fun tail(uri: String, startMs: Long): Engine? = FakeEngine().also {
        it.uri = uri; it.durationMs = durationMs; it.state = Engine.READY; it.positionMs = startMs; it.startedAt = startMs; tails += it
    }
    override fun onceSounding(run: () -> Unit) { sounding = run }
    override fun release() { released = true; playing = false }
    /** The song ran out, as a real player says it. */
    fun end() { state = Engine.ENDED }

    // (8.4.16) the player's own gapless, as ExoPlayer's and mpv's playlists do it (only when [native] is on)
    @Volatile var native = false
    @Volatile var queued: PlayItem? = null
    private var queuedStarted: (() -> Unit)? = null
    @Volatile var queuedStartMs = 0L
    @Volatile var skips = 0
    override fun queueNext(item: PlayItem?, startMs: Long): Boolean { if (!native) return false; queued = item; queuedStartMs = startMs; if (atOnce && item != null) moveOnByItself(); return true }
    @Volatile var atOnce = false   // it goes on to the song in line the very moment it's put there
    override fun skipToQueued(): Boolean { if (queued == null) return false; skips++; moveOnByItself(); return true }
    override fun onQueuedStarted(run: (() -> Unit)?) { queuedStarted = run }
    /** This song ran out and the player went straight on to the one in line, by itself (no load, no ENDED). */
    fun moveOnByItself() {
        val q = queued ?: return
        queued = null; uri = q.uri; durationMs = 0; positionMs = queuedStartMs; queuedStartMs = 0
        val run = queuedStarted
        java.awt.EventQueue.invokeLater { run?.invoke() }
    }
}

/** How the queue and the player behave today, pinned before they're taken out of Music into a service of their own
 *  (docs/rebuild/RADON_REBUILD_PLAN.md, section 2.1 and Phase 9). Songs here are files of the test's own (empty:
 *  nothing is decoded), so nothing is looked up on a service. */
class PlaybackBehaviourTest {
    private val engine: FakeEngine by lazy { FakeEngine().also { e -> ui { Music.player = e } } }

    /** On the app's own thread, as the screens call it. */
    private fun <T> ui(block: () -> T): T = runBlocking(Dispatchers.Main) { block() }

    private fun until(what: String, ms: Long = 8000, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { if (ok()) return; Thread.sleep(25) }
        throw AssertionError("waited ${ms / 1000} s for: $what (loaded: ${engine.loads.map { it.id }}, index ${Music.index}, at ${engine.positionMs} ms, heard ${PlaybackCore.heardOfThis} s)")
    }

    private fun files(tag: String, n: Int = 3, album: String = ""): List<Track> {
        val dir = File(Harness.ctx.filesDir, "songs-$tag").apply { mkdirs() }
        return (1..n).map { i ->
            val f = File(dir, "$tag-$i.flac").apply { writeBytes(ByteArray(0)) }
            Track("file-$tag-$i", "file", "Played $tag $i", "Band $tag", album = album, file = f.path)
        }
    }

    private fun start(tag: String, at: Int = 0, album: String = ""): List<Track> {
        Harness.ctx
        engine   // the player, once
        val songs = files(tag, album = album)
        ui {
            Music.lyricsToFiles = false   // no lyrics looked up for a test's songs
            Music.autoplay = false        // nor a radio at the end of the queue
            Music.repeat = "off"
            Music.playFrom(songs, at, radio = false)
        }
        until("the song at $at loaded") { engine.loads.lastOrNull()?.id == songs[at].id }
        return songs
    }

    @Test fun playingASongLoadsItAndPlays() {
        val songs = start("first")
        assertEquals(0, Music.index)
        assertEquals(songs.map { it.id }, Music.queue.map { it.id })
        assertEquals(songs[0].file, engine.loads.last().uri)
        assertEquals(0L, engine.loads.last().startMs)
        assertTrue(engine.playWhenReady)
    }

    /** Pause on these devices: paused as the sound comes to a device picked, on again by itself as it soon moves to one
     *  that isn't, and played there when you press Play. */
    @Test fun theMusicPausesOnADevicePickedAndGoesOnElsewhere() {
        start("pauseon")
        val buds = Outputs.Out("bt:Test Buds", "Test Buds", "bluetooth"); val box = Outputs.Out("bt:Test Box", "Test Box", "bluetooth")
        val was = Prefs.text(Prefs.PAUSE_ON)
        try {
            ui {
                Prefs.setText(Prefs.PAUSE_ON, "")
                assertTrue("nothing is picked on the PC at first", PauseOn.picked().isEmpty())
                PauseOn.pick("Test Box", true)
                PauseOn.look(buds)
                assertTrue("plays on where nothing is picked", engine.playWhenReady)
                PauseOn.look(box)
                assertFalse("paused on the one picked", engine.playWhenReady)
                PauseOn.look(buds)
            }
            until("on again on the other") { engine.playWhenReady }
            ui {
                PauseOn.look(box)
                assertFalse(engine.playWhenReady)
                Music.paused = true; engine.play(); Music.paused = false   // Play pressed there
                PauseOn.look(box)
                assertTrue("plays there once Play is pressed", engine.playWhenReady)
            }
        } finally { ui { PauseOn.look(buds); Prefs.setText(Prefs.PAUSE_ON, was) } }
    }

    @Test fun nextPlaysTheNextSong() {
        val songs = start("next")
        ui { Music.next() }
        until("the second song loaded") { engine.loads.lastOrNull()?.id == songs[1].id }
        assertEquals(1, Music.index)
    }

    /** Skipping on while a song is still being got: the one skipped past is never loaded into the player. */
    @Test fun aSongSkippedWhileItLoadsIsNeverLoaded() {
        val songs = start("skip")
        ui { Music.next(); Music.next() }   // both before the second song's load came back
        until("the third song loaded") { engine.loads.lastOrNull()?.id == songs[2].id }
        assertEquals(2, Music.index)
        assertFalse(engine.loads.any { it.id == songs[1].id })
    }

    /** The last song ends, with no Repeat, no Autoplay and no other queue: the player is paused and stays on it. */
    @Test fun theQueueEndingStopsThePlayer() {
        val songs = start("end", at = 2)
        val pausesBefore = engine.pauses
        engine.end()
        ui { Music.engineEnded() }
        until("the player paused") { engine.pauses > pausesBefore }
        assertEquals(2, Music.index)
        assertEquals(songs[2].id, engine.loads.last().id)
        assertFalse(engine.playWhenReady)
    }

    /** Previous, more than 10 seconds into a song: the song from its start again, not the one before. */
    @Test fun previousWellIntoASongStartsItAgain() {
        start("back-late", at = 1)
        val loads = engine.loads.size
        engine.positionMs = 30_000
        ui { Music.position = 30.0; Music.previous() }
        assertTrue("back at its start (${engine.positionMs} ms)", engine.positionMs < 2000)
        assertEquals(1, Music.index)
        assertEquals("nothing new is loaded", loads, engine.loads.size)
    }

    /** Crossfade: a few seconds before a song's end a second player gets the ending ready; at the fade it takes the
     *  ending over (so there's no gap), the next song comes in in the main player, the ending fades out in its own and
     *  is let go, and the next song ends up at full volume. */
    @Test fun crossfadeFadesTheEndingOutInAPlayerOfItsOwnWhileTheNextComesIn() {
        val songs = start("fade")
        try {
            ui { Prefs.set(Prefs.CROSSFADE, true); Prefs.setNum(Prefs.CROSSFADE_SECS, 2f) }
            engine.durationMs = 60_000
            engine.positionMs = 56_500   // a second and a half before the fade (the last 2 seconds)
            until("a second player got the ending ready") { engine.tails.size == 1 }
            val ending = engine.tails[0]
            assertEquals(songs[0].file, ending.currentUri)
            assertEquals("ready where the fade begins", 58_000L, ending.startedAt)
            until("the next song loaded", 20_000) { engine.loads.lastOrNull()?.id == songs[1].id }
            assertEquals(1, Music.index)
            until("the ending's player was let go", 20_000) { ending.released }
            assertTrue("the ending was heard in its own player (loudest ${ending.loudest})", ending.loudest > 0.5f)
            until("the next song at full volume") { engine.volume == 1f }
            assertEquals("one second player, no more", 1, engine.tails.size)
        } finally { ui { Prefs.set(Prefs.CROSSFADE, false) } }
    }

    /** No crossfade on Repeat one, nor with bit-perfect on: no second player is ever asked for. */
    @Test fun noCrossfadeOnRepeatOneOrWithBitPerfect() {
        start("nofade")
        try {
            ui { Prefs.set(Prefs.CROSSFADE, true); Prefs.setNum(Prefs.CROSSFADE_SECS, 2f); Music.repeat = "one" }
            engine.durationMs = 60_000
            engine.positionMs = 56_500
            Thread.sleep(1500)
            assertTrue("Repeat one", engine.tails.isEmpty())
            ui { Music.repeat = "off"; Music.bitPerfect = true }
            engine.positionMs = 56_500
            Thread.sleep(1500)
            assertTrue("bit-perfect", engine.tails.isEmpty())
        } finally { ui { Music.bitPerfect = false; Music.repeat = "off"; Prefs.set(Prefs.CROSSFADE, false) } }
    }

    /** Previous, in a song's first 10 seconds: the song before it. */
    @Test fun previousAtASongsStartGoesToTheSongBefore() {
        val songs = start("back-early", at = 1)
        engine.positionMs = 2_000
        ui { Music.position = 2.0; Music.previous() }
        until("the song before loaded") { engine.loads.lastOrNull()?.id == songs[0].id }
        assertEquals(0, Music.index)
    }

    /** Repeat all: after the last song, the first again. */
    @Test fun repeatAllGoesRoundToTheFirstSong() {
        val songs = start("round", at = 2)
        ui { Music.repeat = "all" }
        engine.end()
        ui { Music.engineEnded() }
        until("the first song loaded") { engine.loads.lastOrNull()?.id == songs[0].id }
        assertEquals(0, Music.index)
        ui { Music.repeat = "off" }
    }

    /** (8.4.15, the owner's: gapless did nothing) Gapless: the next song is got ready in a second player, paused at its
     *  start, and it's that player that sounds when this song ends, even when the player says the song is over before
     *  the length it gave (a file a little shorter than it says): before, the usual change went first and the next song
     *  was loaded again, with its gap, and the one gapless had ready was thrown away. */
    @Test fun gaplessStartsTheNextSongFromItsSecondPlayerWhenThePlayerSaysTheSongEnded() {
        val songs = start("gapless")
        try {
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, true) }
            engine.durationMs = 60_000
            engine.positionMs = 54_000   // six seconds before the end
            until("a second player got the next song ready") { engine.tails.size == 1 }
            val next = engine.tails[0]
            assertEquals(songs[1].file, next.currentUri)
            assertEquals("ready at its very start", 0L, next.startedAt)
            assertFalse("paused till this song ends", next.isPlaying)
            // the player says it's over half a second before the length it gave
            until("near the end", 10_000) { engine.positionMs >= 59_500 }
            engine.end(); ui { Music.engineEnded() }
            until("the next song sounds from the second player") { next.isPlaying && next.loudest == 1f }
            until("the main player moved on to it", 10_000) { engine.loads.lastOrNull()?.id == songs[1].id }
            assertEquals(1, Music.index)
            assertEquals("the next song loaded once (not again the usual way)", 1, engine.loads.count { it.id == songs[1].id })
            until("the second player let go, the main one at full volume", 15_000) { next.released && engine.volume == 1f }
            assertEquals("one second player, no more", 1, engine.tails.size)
        } finally { ui { Prefs.set(Prefs.GAPLESS, false) } }
    }

    /** (8.4.16, the owner's: "gapless is still not working") Gapless with a player that can put the next song in line
     *  (the phone's ExoPlayer and the PC's mpv both can): near the end the next song goes in line in the player itself,
     *  the player goes on to it with no gap, and the app moves on with it without loading it again (a load is the gap). */
    @Test fun gaplessPutsTheNextSongInLineInThePlayerAndNeverLoadsItAgain() {
        val songs = start("native gapless")
        try {
            engine.native = true
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, true) }
            engine.durationMs = 60_000
            engine.positionMs = 50_000   // ten seconds before the end: nothing in line yet
            Thread.sleep(1500)
            assertEquals("not yet: only near the end", null, engine.queued)
            engine.positionMs = 54_000   // six seconds before the end
            until("the next song in line in the player") { engine.queued?.id == songs[1].id }
            assertEquals(songs[1].file, engine.queued?.uri)
            assertTrue("no second player", engine.tails.isEmpty())
            val loadsBefore = engine.loads.size
            engine.moveOnByItself()
            until("the app moved on with the player", 10_000) { Music.index == 1 }
            Thread.sleep(1500)
            assertEquals("the next song never loaded (that would be the gap)", loadsBefore, engine.loads.size)
            assertEquals(songs[1].id, Music.current()?.id)
            assertTrue("still playing", engine.playWhenReady)
        } finally { ui { Prefs.set(Prefs.GAPLESS, false) } }
    }

    /** (9.1.11) The player going on to the next song the very moment it's put in line: the app goes with it. It listened
     *  for that only after putting the song in line, so it could miss it and stay on the song before. */
    @Test fun gaplessFollowsAPlayerThatMovesOnAtOnce() {
        val songs = start("native at once")
        try {
            engine.native = true; engine.atOnce = true
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, true) }
            val loadsBefore = engine.loads.size
            engine.durationMs = 60_000
            engine.positionMs = 54_000
            until("the app moved on with the player", 10_000) { Music.index == 1 }
            assertEquals(songs[1].id, Music.current()?.id)
            Thread.sleep(500)
            assertEquals("never loaded again", loadsBefore, engine.loads.size)
        } finally { engine.atOnce = false; ui { Prefs.set(Prefs.GAPLESS, false) } }
    }

    /** (8.4.17, the owner's: "it should be detecting silence in songs and cutting those seconds off… to where there's
     *  truly no gap") A song with 8 seconds of silence after its last note, and a next one with 2 before its first: with
     *  gapless on, the next goes in line to start at its first sound, and the moment this one's last sound is out the
     *  player goes straight to it, the 8 seconds never played. */
    @Test fun gaplessCutsTheSilenceAtTheEndAndTheStart() {
        val songs = start("gapless silence cut")
        val was = GapEnds.of
        try {
            GapEnds.of = { path -> if (path == songs[1].file) GapTrimRules.Ends(2.0, 0.0, 60.0) else GapTrimRules.Ends(0.0, 8.0, 60.0) }
            engine.native = true
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, true) }
            engine.durationMs = 60_000
            engine.positionMs = 40_000   // the sound ends at 52.1 s: the next goes in line from 44.1 s
            Thread.sleep(1500)
            assertEquals("not yet", null, engine.queued)
            engine.positionMs = 46_000
            until("the next song in line, from its first sound") { engine.queued?.id == songs[1].id }
            assertEquals(2000L, engine.queuedStartMs)
            assertEquals("the player hasn't been told to go on yet", 0, engine.skips)
            engine.positionMs = 51_000
            until("the player went straight on at the last sound", 10_000) { Music.index == 1 }
            assertEquals(1, engine.skips)
            assertTrue("well before the song's own end", engine.positionMs < 10_000)
        } finally { GapEnds.of = was; ui { Prefs.set(Prefs.GAPLESS, false) } }
    }

    /** (8.4.19, the owner's) Smart transitions on and the next song from the same album: Gapless goes the Normal way,
     *  nothing put in line and no silence cut, so the album's own transition is kept. */
    @Test fun smartTransitionsKeepGaplessOffInsideAnAlbum() {
        val songs = start("album flows", album = "One album")
        val was = GapEnds.of
        try {
            GapEnds.of = { GapTrimRules.Ends(2.0, 8.0, 60.0) }
            engine.native = true
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, true); Prefs.set(Prefs.SMART_TRANSITIONS, true) }
            engine.durationMs = 60_000
            engine.positionMs = 50_000
            Thread.sleep(3500)
            assertEquals("nothing in line", null, engine.queued)
            assertEquals("nothing cut", 0, engine.skips)
            assertEquals(songs[0].id, Music.current()?.id)
        } finally { GapEnds.of = was; ui { Prefs.set(Prefs.GAPLESS, false) } }
    }

    /** With gapless off, the silence is played as it is in the file: nothing is cut. */
    @Test fun noSilenceCutWithGaplessOff() {
        val songs = start("no silence cut")
        val was = GapEnds.of
        try {
            GapEnds.of = { GapTrimRules.Ends(2.0, 8.0, 60.0) }
            engine.native = true
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, false) }
            engine.durationMs = 60_000
            engine.positionMs = 51_000
            Thread.sleep(3000)
            assertEquals(0, engine.skips)
            assertEquals(songs[0].id, Music.current()?.id)
        } finally { GapEnds.of = was }
    }

    /** Skipping after the next song went in line: it's taken out of the player's line, and the song you skipped to plays. */
    @Test fun gaplessTakesTheSongOutOfLineWhenYouSkip() {
        val songs = start("native gapless skip")
        try {
            engine.native = true
            ui { Prefs.set(Prefs.CROSSFADE, false); Prefs.set(Prefs.GAPLESS, true) }
            engine.durationMs = 60_000
            engine.positionMs = 54_000
            until("the next song in line in the player") { engine.queued?.id == songs[1].id }
            ui { Music.playIndex(2) }
            until("the song skipped to loaded") { engine.loads.lastOrNull()?.id == songs[2].id }
            engine.durationMs = 60_000; engine.positionMs = 10_000
            until("out of line again") { engine.queued == null }
        } finally { ui { Prefs.set(Prefs.GAPLESS, false) } }
    }

    /** A song that reaches its end but whose player never says so (it sits there, "playing", not moving): after a
     *  few seconds the app moves on by itself. */
    @Test fun aSongStuckAtItsEndMovesOnByItself() {
        val songs = start("stuck")
        engine.durationMs = 200_000
        engine.positionMs = 199_800   // in its last second and a half, and it stays there
        until("the app moved on to the next song") { engine.loads.lastOrNull()?.id == songs[1].id }
        assertEquals(1, Music.index)
    }

    /** A song that plays to its end is counted as heard to the end, not as skipped. */
    @Test fun aSongThatEndsIsCountedAsHeardOut() {
        val songs = start("heard", at = 2)
        engine.durationMs = 3000
        until("most of it heard") { ui { PlaybackCore.heardOfThis >= 1.6 } }
        engine.end()
        ui { Music.engineEnded() }
        until("it was counted") { Music.songStats.rows().any { it.first.title == songs[2].title && it.second == 0 && it.third == 1 } }
    }

    /** (9.2.5) A song dragged to its end wasn't heard to it, and it's no skip either. */
    @Test fun aSongDraggedToItsEndIsNotHeardOut() {
        val songs = start("dragged", at = 1)
        engine.durationMs = 200_000
        until("a second heard") { ui { PlaybackCore.heardOfThis >= 1.0 } }
        engine.positionMs = 199_900
        engine.end()
        ui { Music.position = 199.9; Music.engineEnded() }
        until("the next song loaded") { engine.loads.lastOrNull()?.id == songs[2].id }
        Thread.sleep(800)   // (it would have been written by now)
        assertEquals(null, Music.songStats.rows().firstOrNull { it.first.title == songs[1].title }?.let { it.second to it.third })
    }

    /** Repeat one: the song that ended is loaded again, from its very start. */
    @Test fun repeatOnePlaysTheSongAgainFromItsStart() {
        val songs = start("again", at = 1)
        val loadsBefore = engine.loads.size
        ui { Music.repeat = "one" }
        engine.positionMs = 180_000
        engine.end()
        ui { Music.engineEnded() }
        until("the song loaded again") { engine.loads.size > loadsBefore }
        assertEquals(1, Music.index)
        assertEquals(songs[1].id, engine.loads.last().id)
        assertEquals(0L, engine.loads.last().startMs)
        ui { Music.repeat = "off" }
    }

    /** A song counts as played (Recently played, Most played) once half of it has been heard, not before. */
    @Test fun aPlayCountsOnceHalfTheSongIsHeard() {
        val songs = start("half")
        engine.durationMs = 6000
        fun counted() = ui { Music.plays.items.values.any { it.track.title == songs[0].title } }
        Thread.sleep(1200)
        assertFalse("not a second into a six-second song", counted())
        until("it counted as played") { counted() }
        assertTrue("only once half of it was heard (at ${engine.positionMs} ms)", engine.positionMs >= 2700)
    }

    /** Going on from a song part way through is a skip; from its last seconds, it isn't (it was as good as heard). */
    @Test fun leavingASongPartWayIsASkipButNotInItsLastSeconds() {
        val songs = start("skips")
        fun skips(t: Track) = Music.songStats.rows().firstOrNull { it.first.title == t.title }?.second ?: 0
        engine.durationMs = 200_000
        // (9.1.5) The app frozen for two seconds, as a busy computer does: its clock takes that for a jump along the song,
        // not for listening, so where the song is says nothing of what was heard. Next pressed then was no skip, and
        // these checks failed now and then: they wait for what a skip goes by.
        ui { Thread.sleep(2000) }
        until("a second and a half of the first heard") { ui { PlaybackCore.heardOfThis >= 1.5 } }
        ui { Music.next() }
        until("the second song loaded") { engine.loads.lastOrNull()?.id == songs[1].id }
        until("the first counted as skipped") { skips(songs[0]) == 1 }
        // The second: left a second before its end
        engine.durationMs = 200_000
        until("a second and a half of the second heard") { ui { PlaybackCore.heardOfThis >= 1.5 } }
        engine.positionMs = 199_000
        ui { Music.position = 199.0; Music.next() }
        until("the third song loaded") { engine.loads.lastOrNull()?.id == songs[2].id }
        Thread.sleep(800)   // (a skip would have been written by now)
        assertEquals("left in its last second: no skip", 0, skips(songs[1]))
        assertEquals(1, skips(songs[0]))
    }

    /** Going back to the song before (Previous in a song's first seconds) is not a skip of the one you left. */
    @Test fun goingBackToTheSongBeforeIsNotASkip() {
        val songs = start("back-skip", at = 1)
        engine.durationMs = 200_000
        until("a second and a half heard") { ui { PlaybackCore.heardOfThis >= 1.5 } }
        ui { Music.previous() }
        until("the song before loaded") { engine.loads.lastOrNull()?.id == songs[0].id }
        Thread.sleep(800)   // (a skip would have been written by now)
        assertEquals(0, Music.songStats.rows().firstOrNull { it.first.title == songs[1].title }?.second ?: 0)
        assertEquals(0, Music.index)
    }

    /** The app's switches as the tests want them, with a stand-in for the services (what a song that isn't a file
     *  plays from, or the error getting it). */
    private fun withServices(standIn: (Track) -> Downloader.Ready, run: () -> Unit) {
        Harness.ctx; engine
        ui { Music.dl.standIn = standIn; Music.keepPlayed = false; Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off" }
        try { run() } finally { ui { Music.dl.standIn = null } }
    }

    /** A song that can't be got (not on the service, no network): said so, and after a moment the next one plays. It
     *  never reaches the player. */
    @Test fun aSongThatCantBeGotIsSkippedAfterAMoment() {
        val f = files("fail")
        val gone = Track("gone-1", "tidal", "Gone song", "Nobody")
        withServices({ t -> if (t.id == "gone-1") error("not there") else Downloader.Ready("http://test/${t.id}") }) {
            ui { Music.playFrom(listOf(f[0], gone, f[1]), 0, radio = false) }
            until("the first song loaded") { engine.loads.lastOrNull()?.id == f[0].id }
            val asked = System.currentTimeMillis()
            ui { Music.next() }
            until("it went on to the song after") { engine.loads.lastOrNull()?.id == f[1].id }
            assertTrue("after a moment, not at once (${System.currentTimeMillis() - asked} ms)", System.currentTimeMillis() - asked >= 1300)
            assertFalse(engine.loads.any { it.id == "gone-1" })
            assertEquals(2, Music.index)
        }
    }

    /** A stream that stops short of the song's end (the network went): looked up again and played on from the same
     *  place, once. If it breaks again, the next song. */
    @Test fun aStreamThatBreaksIsGotBackOnceFromTheSamePlace() {
        val f = files("stream")
        val live = Track("live-1", "tidal", "Live song", "Somebody")
        val asked = java.util.concurrent.atomic.AtomicInteger()
        withServices({ t -> Downloader.Ready("http://test/${t.id}/${asked.incrementAndGet()}") }) {
            ui { Music.playFrom(listOf(live, f[0]), 0, radio = false) }
            until("the stream loaded") { engine.loads.lastOrNull()?.id == "live-1" }
            engine.durationMs = 200_000; engine.positionMs = 50_000
            until("the app knows where the song is") { ui { Music.position >= 49.0 && Music.duration >= 199.0 } }
            val before = engine.loads.count { it.id == "live-1" }
            engine.end()
            ui { Music.engineEnded() }
            until("the stream was got back") { engine.loads.count { it.id == "live-1" } == before + 1 }
            assertTrue("from where it broke (${engine.loads.last().startMs} ms)", engine.loads.last().startMs in 49_000L..53_000L)
            assertTrue("another address than the one that broke", engine.loads.last().uri != engine.loads.first { it.id == "live-1" }.uri)
            assertEquals(0, Music.index)
            assertTrue(engine.playWhenReady)
            // It breaks again: given up, the next song
            engine.durationMs = 200_000
            until("playing on") { ui { Music.position >= 49.0 && Music.duration >= 199.0 } }
            engine.end()
            ui { Music.engineEnded() }
            until("the next song loaded") { engine.loads.lastOrNull()?.id == f[0].id }
            assertEquals(1, Music.index)
        }
    }

    /** Queues: picking songs from another list keeps the queue you were in, where you were in it; going back takes
     *  it up from there (and keeps the other); and a queue that ends goes on with your other one. */
    @Test fun theQueueYouLeaveIsKeptAndTakenUpWhereYouLeftIt() {
        Harness.ctx; engine
        val a = files("qa"); val b = files("qb")
        try {
            ui {
                Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off"; Music.multiQueue = true
                Music.listName = "List A"; Music.playFrom(a, 1, radio = false)
            }
            until("A's second song loaded") { engine.loads.lastOrNull()?.id == a[1].id }
            engine.positionMs = 42_000
            ui { Music.listName = "List B"; Music.playFrom(b, 0, radio = false) }
            until("B's first song loaded") { engine.loads.lastOrNull()?.id == b[0].id }
            val kept = ui { Music.queues.firstOrNull { it.name == "List A" } } ?: throw AssertionError("List A wasn't kept: ${Music.queues.map { it.name }}")
            assertEquals(a.map { it.id }, kept.tracks.map { it.id })
            assertEquals(1, kept.index)
            assertTrue("where it was left (${kept.position} s)", kept.position >= 42.0 && kept.position < 50.0)
            assertEquals("List B", Music.queueName)
            // Back to A: its second song, from where it was left; B is kept now
            ui { Music.switchQueue(kept.id) }
            until("A's second song again, from where it was") { engine.loads.last().let { it.id == a[1].id && it.startMs >= 42_000 } }
            assertEquals(1, Music.index)
            assertEquals("List A", Music.queueName)
            assertTrue(ui { Music.queues.any { it.name == "List B" } && Music.queues.none { it.name == "List A" } })
            // A runs out: B goes on
            ui { Music.playIndex(2) }
            until("A's last song loaded") { engine.loads.lastOrNull()?.id == a[2].id }
            engine.end()
            ui { Music.engineEnded() }
            until("B went on") { engine.loads.lastOrNull()?.id == b[0].id }
            assertEquals("List B", Music.queueName)
        } finally {
            ui { Music.removeOtherQueues(); Music.listName = "" }
        }
    }
}
