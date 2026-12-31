package org.omarchy.music

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.2.4, the owner's: "I asked for hands-free to play more Owl City, and it said it couldn't find… I then asked it to
 *  just play Owl City… and it perfectly found") What's said, all the way to the queue: more of an artist of yours is
 *  found however it's said, a song of yours called "More" is still that song, and the DJ busy picking a set is waited
 *  for. The band is made up, so nothing is found on a service. */
class VoiceMoreTest {
    private val engine: FakeEngine by lazy { FakeEngine().also { e -> Harness.ui { Music.player = e } } }
    private val band = "Quillfeather Tandem"
    private val scopeWas = Dj.scope
    private val newWas = Dj.withNew
    private var had = emptyList<Track>()

    private fun ready(size: Int = 8) {
        Harness.ctx
        engine
        val own = Harness.files("vmore$size", size).map { it.copy(artist = band) }
        val more = Harness.files("vmoresong", 1).map { it.copy(title = "More", artist = "Ostrel Vane") }
        val songs = Harness.files("vsongssong", 1).map { it.copy(title = "Songs", artist = "Merrow Lane") }
        val rest = Harness.files("vrest", 6)
        Harness.ui {
            had = Music.local.files
            Music.local.files = had + own + more + songs + rest
            Music.musicVersion++
            Music.lyricsToFiles = false; Music.autoplay = false; Music.repeat = "off"
            Music.chooseDjVoice(false)
            Music.djStop()
            Music.clearQueued()   // (a song still queued by the test before comes along into the next queue)
            Prefs.setText(DjCommandRules.BEHAVIOR_KEY, "")
        }
        // As with the DJ on "Only my songs": your library, and nothing from anywhere else
        Dj.playFrom("your library", own + more + songs + rest, whole = true)
        Dj.withNew = false
    }

    @After fun back() {
        Harness.ui { Music.djStop(); Music.local.files = had; Music.musicVersion++; DjDirector.djBusy = null }
        Dj.playFrom(scopeWas?.first, scopeWas?.second)
        Dj.withNew = newWas
    }

    private fun say(what: String): List<Track> {
        val rest = Harness.files("vrest", 6)
        // (songs queued by the one before stay when something else is played: cleared first)
        Harness.ui { Music.clearQueued(); Music.playFrom(rest, 0, radio = false) }
        Harness.until("the queue as it was") { Music.queue.size == rest.size }
        Harness.ui { VoiceCommands.heard(what) }
        Harness.until("something added for “$what”") { Music.queue.size > rest.size }
        return Music.queue.filter { q -> rest.none { it.id == q.id } }
    }

    /** Ten times over with eight songs of theirs: the later ones are only songs heard lately, and still found. */
    @Test fun moreOfAnArtistIsFoundHoweverItsSaid() {
        ready()
        for (s in listOf("play $band", "play more $band", "play some more $band", "more $band", "play more by $band", "play more songs by $band",
            "play more from $band", "play another song by $band", "play another $band song", "add more $band"))
            assertTrue("“$s” added only theirs", say(s).all { it.artist == band })
    }

    /** "A lot of" them is ten songs, "play" and "more" the small set; with fewer than ten of theirs, all of them. */
    @Test fun aLotOfAnArtistIsTenSongs() {
        ready(14)
        for (s in listOf("play a lot of $band", "play a lot more of $band", "play a lot more songs by $band")) {
            val got = say(s)
            assertTrue("“$s” added only theirs", got.all { it.artist == band })
            assertEquals("“$s”", 10, got.map { it.id }.distinct().size)
        }
        assertTrue("the small set stays small", say("play more $band").size in 1..Dj.SET)
        back(); ready(7)
        assertEquals("all seven of theirs", 7, say("play a lot of $band").size)
    }

    /** (9.2.4, the owner's: "once I finished with Owl City and it got back to the DJ set, it repeated the line") Play now:
     *  the songs asked for go in the middle of the DJ's set; back in it, its line isn't said again, and the next set's is. */
    @Test fun aSetsLineIsSaidOnce() {
        ready(14)
        val sets = Harness.files("vsets", 6).mapIndexed { i, t -> t.copy(dj = if (i < 4) 1 else 2) }
        Harness.ui {
            Prefs.setText(DjCommandRules.BEHAVIOR_KEY, "now")
            Music.playFrom(sets, 0, radio = false)
            DjDirector.dj = Dj.State(on = true, sets = mapOf("1" to Dj.Info("ask", "The first set's line."), "2" to Dj.Info("ask", "The second set's line.")))
        }
        fun on(n: Int) = Harness.until("set $n shown") { DjDirector.dj.shown == n.toString() }
        fun next() { val was = Music.current()?.id; Harness.ui { Music.next() }; Harness.until("the next song") { Music.current()?.id != was && engine.loads.lastOrNull()?.id == Music.current()?.id } }
        next(); on(1)
        val before = DjDirector.introduced
        Harness.ui { VoiceCommands.heard("play a lot of $band") }
        Harness.until("their songs playing at once") { Music.current()?.artist == band }
        on(3)
        assertEquals("the set asked for is introduced", before + 1, DjDirector.introduced)
        assertEquals(10, Music.queue.count { it.dj == 3 })
        while (Music.current()?.dj == 3) next()
        assertEquals("back in the first set, where it was", "file-vsets-3", Music.current()?.id)
        on(1)
        assertEquals("its line isn't said again", before + 1, DjDirector.introduced)
        assertEquals(setOf("1", "3"), DjDirector.dj.said)
        while (Music.current()?.dj == 1) next()
        on(2)
        assertEquals("the next set's line is said", before + 2, DjDirector.introduced)
        assertTrue("2" in DjDirector.dj.said)
        Harness.ui { Prefs.setText(DjCommandRules.BEHAVIOR_KEY, "") }
    }

    @Test fun aSongCalledMoreIsStillThatSong() {
        ready()
        assertEquals(listOf("More"), say("play More by Ostrel Vane").map { it.title })
    }

    @Test fun theDjBusyIsWaitedFor() {
        ready()
        val rest = Harness.files("vrest", 6)
        Harness.ui {
            Music.playFrom(rest, 0, radio = false)
            DjDirector.dj = Dj.State(on = true)
            DjDirector.djBusy = "Picking your next set…"
            VoiceCommands.heard("play more $band")
        }
        Thread.sleep(1200)
        fun asked() = DjDirector.dj.sets.filter { it.value.kind == "ask" }.keys.mapNotNull { it.toIntOrNull() }
        assertTrue("nothing yet", asked().isEmpty())
        Harness.ui { DjDirector.djBusy = null }
        Harness.until("the set asked for") { asked().isNotEmpty() && Music.queue.any { it.dj in asked() } }
        assertTrue("only theirs", Music.queue.filter { it.dj in asked() }.all { it.artist == band })
    }

    /** (9.2.5, the owner's: "play a ton of Owl City, play a bunch of Owl City… so that the command always goes through") */
    @Test fun aLotOfThemSaidOtherWaysIsTenSongs() {
        ready(14)
        for (s in listOf("play a ton of $band", "play a bunch of $band", "give me plenty of $band", "throw on loads of $band", "play a bunch by $band",
            "play as much $band as you can", "play a $band marathon", "keep playing $band"))
            say(s).let { got -> assertTrue("“$s” added only theirs", got.all { it.artist == band }); assertEquals("“$s”", 10, got.size) }
        assertEquals("a number of them", 7, say("play seven songs by $band").size)
    }

    /** (9.2.6, the owner's: "it couldn't find an artist named Hopes… it should understand what artist I'm talking about") */
    @Test fun anArtistHeardALittleWrongIsStillTheirs() {
        ready(14)
        for (s in listOf("play ten songs by quill feather tandom", "play a lot of quilfether tandem", "play 10 songs by quillfeather tandems"))
            say(s).let { got -> assertTrue("“$s” added only theirs", got.all { it.artist == band }); assertEquals("“$s”", 10, got.size) }
        assertEquals("the answer names them as they are", band, HeardNames.right("quilfether tandem"))
        assertEquals(band, HeardNames.right("songs by quilfether tandem"))
        assertEquals("topby:5:$band", HeardNames.right("topby:5:quilfether tandem"))
        for (s in listOf("something chill", "the 90s", "indie rock", band.lowercase(), "taylor swift")) assertEquals(s, HeardNames.right(s))
    }

    /** (9.2.6, the owner's: "I happen to have a song… named Songs… it played that immediately") */
    @Test fun aSongCalledSongsIsNotWhatSongsByMeans() {
        ready(14)
        for (s in listOf("play tin songs by $band", "play teen songs by $band", "play songs by $band", "play 10 songs buy quilfether tandem", "queue songs by quilfether tandem"))
            assertTrue("“$s” added only theirs", say(s).all { it.artist == band })
        assertEquals(listOf("Songs"), say("play the song Songs").map { it.title })
        assertEquals(listOf("Songs"), say("play the song Songs by Merrow Lane").map { it.title })
    }

    /** (9.2.6, the owner's: "Can I ask it to play as many as I want?") */
    @Test fun asManyAsAskedForOrAllOfThem() {
        ready(70)
        assertEquals(60, say("play 60 songs by $band").size)
        assertEquals(70, say("play every song by $band").size)
        assertEquals("no more than there are", 70, say("play 200 songs by $band").size)
    }

    /** A song of yours called what was said is that song. */
    @Test fun aSongCalledThatIsStillFound() {
        ready()
        val song = Harness.files("vmoreton", 1).map { it.copy(title = "A Ton of Feathers", artist = "Ostrel Vane") }
        Harness.ui { Music.local.files = Music.local.files + song; Music.musicVersion++ }
        assertEquals(listOf("A Ton of Feathers"), say("play a ton of feathers").map { it.title })
    }

    private fun undo(what: String) = Harness.ui { VoiceCommands.heard(what) }
    private fun coming() = Music.queue.drop(Music.index + 1).map { it.id }

    /** (9.2.5, the owner's: "undo hands-free queue… remove all songs that have been added to the queue using hands-free and go
     *  back to the normal queue. The current playing song, if it was one, would finish") */
    @Test fun undoHandsFreeQueueLeavesYourOwn() {
        ready(14)
        val rest = Harness.files("vrest", 6)
        say("play a lot of $band")
        val byHand = Harness.files("vhand", 1)
        Harness.ui { Music.listName = "Gym"; Music.enqueue(byHand); VoiceCommands.heard("play More by Ostrel Vane") }
        Harness.until("both asked for") { Music.queue.count { it.handsFree } == 11 }
        assertEquals("the one put in by hand says where from", "Gym", Music.queue.first { it.id == byHand[0].id }.from)
        Harness.ui { Music.next() }
        Harness.until("one of them on") { Music.current()?.handsFree == true }
        val on = Music.current()!!.id
        undo("undo hands-free queue")
        Harness.until("they're gone") { Music.queue.drop(Music.index + 1).none { it.handsFree } }
        assertEquals("it finishes", on, Music.current()?.id)
        assertEquals("then your own, in order", byHand.map { it.id } + rest.drop(1).map { it.id }, coming())
        assertTrue("the queue's own Undo brings them back", "hands-free" in PlaybackCore.undoLabel)
        Harness.ui { Music.undoQueue() }
        assertEquals(10, Music.queue.drop(Music.index + 1).count { it.handsFree })
        Harness.ui { Music.clearQueued() }
    }

    /** In the DJ: the set asked for gives way to the songs it had coming. */
    @Test fun undoHandsFreeQueueGoesBackToTheDjsSet() {
        ready(14)
        val sets = Harness.files("vsets", 6).mapIndexed { i, t -> t.copy(dj = if (i < 4) 1 else 2) }
        Harness.ui {
            Music.playFrom(sets, 0, radio = false)
            DjDirector.dj = Dj.State(on = true, sets = mapOf("1" to Dj.Info("ask", "One."), "2" to Dj.Info("ask", "Two.")))
            VoiceCommands.heard("play a lot of $band")
        }
        Harness.until("the set asked for") { Music.queue.count { it.handsFree } == 10 }
        assertTrue("the DJ's, and asked for", Music.queue.filter { it.handsFree }.all { it.dj == 3 })
        undo("go back to my normal queue")
        Harness.until("they're gone") { Music.queue.none { it.handsFree } }
        assertEquals("the DJ's own songs are back", sets.drop(1).map { it.id }, coming().take(5))
    }
}
