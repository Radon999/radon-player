package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The queue and what's playing: the playback service (docs/rebuild/RADON_REBUILD_PLAN.md, Phase 9), taken out of
 *  [Music] piece by piece with nothing behaving differently. It owns the queue's own state; [Music] keeps every name
 *  the rest of the app uses and hands on to here. The rules themselves (what comes after a song, what counts as a
 *  play, when a song fades into the next) are in the shared code, each tested alone: [QueueRules], [PlayRules],
 *  [EndWatch], [CrossfadeRules].
 *
 *  What it still asks of [Music]: the app's own things (your music, the services, the settings file, notes to you).
 *  Of the DJ it knows only [DjSide].
 *
 *  Everything here runs on the app's main thread, as [Music] does. */
object PlaybackCore {
    // ---- the queue's own state (what the screens show: Compose state, so a change redraws) ----
    var queue by mutableStateOf(listOf<Track>())
    var index by mutableStateOf(-1)
    // Multiple queues: playing from another list (a folder, an album, an artist, a playlist…) starts a queue
    // of its own; the one you were in is kept, where you were in it, to go back to.
    var queues by mutableStateOf(listOf<SavedQueue>())   // the other queues, the last one used first
    var queueName by mutableStateOf("")
    var queueId = ""
    var multiQueue by mutableStateOf(true)
    var listName = ""   // where songs are picked from now (the screen's name): a new queue is called that
    var repeat by mutableStateOf("off")
    var shuffled = false           // the queue was shuffled: repeat-all shuffles it again
    var radioFrom: String? = null  // the song the queue's radio (∞) grew from
    var context = 0                // goes up when the queue becomes another one: what was being got for the old one is let go
    var ended = false              // the queue ran out (nothing came after its last song)

    fun current(): Track? = queue.getOrNull(index)

    // ---- the DJ, as the queue sees it ----
    /** The DJ's side of playback: all the core knows of the DJ ([Music] has the DJ's own part and answers these). */
    interface DjSide {
        /** The DJ is playing its sets. */
        val on: Boolean
        /** It's saying a line now. */
        val talking: Boolean
        /** It's picking a set: what it's doing, as the DJ screen says it (null: it isn't). */
        val busy: String?
        /** The music is turned down under its voice, and how far (of its usual). */
        val musicDucked: Boolean
        val duckVolume: Float
        /** It will talk as next begins (a new set's line, or a word about the song): t doesn't fade into it. */
        fun talksBefore(t: Track, next: Track): Boolean
        /** A song has started over with Repeat one, and there is something to say about it (RepeatFactsRules.remark). */
        fun loopRemark(t: Track, kind: String, run: Int, total: Int) {}
        /** Other songs were picked, or another queue: the DJ stops. */
        fun otherSongsPicked()
        /** It stops talking (Play, Pause, a skip): the music goes on. */
        fun hush()
        /** A song of the queue is being loaded: a new set's line, a word about the song, the next set asked for. */
        fun songLoading(t: Track)
        /** The DJ's queue has no song after this one: on to its next set, as soon as there is one. */
        fun queueRanOut()
        /** (8.4.33, the owner's) The DJ's queue with the DJ off though you never stopped it (something outside the app
         *  turned it off): it's back on (true), so its queue never runs on into another one. */
        fun backOnIfDropped(): Boolean = false
        /** (8.4.38) The DJ's queue ran out and it's waiting for its next set (nothing playing meanwhile). */
        val waiting: Boolean get() = false
        /** A song ran out by itself: the DJ sees to it that the music goes on. */
        fun songEnded()
        /** (9.2.5) Songs to come were taken out: its next set picked, if few are left. */
        fun thinned() {}
    }
    private object NoDj : DjSide {
        override val on: Boolean get() = false
        override val talking: Boolean get() = false
        override val busy: String? get() = null
        override val musicDucked: Boolean get() = false
        override val duckVolume: Float get() = 1f
        override fun talksBefore(t: Track, next: Track) = false
        override fun otherSongsPicked() {}
        override fun hush() {}
        override fun songLoading(t: Track) {}
        override fun queueRanOut() {}
        override fun songEnded() {}
    }
    var djSide: DjSide = NoDj

    // ---- starting and switching queues ----
    /** Play tracks[i], then the rest of tracks; the songs you queued come first. */
    fun playFrom(tracks: List<Track>, i: Int, radio: Boolean, handsFree: Boolean = false) {
        // SoundCloud is a service of its own: its songs play in a queue of SoundCloud songs only, and other songs never
        // share a queue with them (SoundCloud's rules)
        val tapped = tracks.getOrNull(i)
        if (tapped != null && tracks.any { (it.source == SoundCloud.KEY) != (tapped.source == SoundCloud.KEY) }) {
            val apart = tracks.filter { (it.source == SoundCloud.KEY) == (tapped.source == SoundCloud.KEY) }
            playFrom(apart, apart.indexOf(tapped).coerceAtLeast(0), radio, handsFree); return
        }
        if (Remote.active) { Remote.playFrom(tracks, i, radio); return }
        forgetUndo()
        ListenLog.picked(tracks.getOrNull(i), listName)   // Wrapped's Most searched: a song tapped in search results
        val newQueue = multiQueue && listName.isNotEmpty() && listName != queueName
        if (multiQueue) startQueue(listName)
        else if (listName.isNotEmpty() && listName != queueName) { queueName = listName; queueId = "" }   // (one queue only: it's still called what plays in it)
        val queued = if (newQueue) emptyList() else queue.drop(index + 1).filter { it.queued }
        val all = Music.localsOf(tracks)   // a service's song you have yourself plays from your file or download
        // (8.4.9) …and each song once: one in the list twice (often your file and the service's copy of it) came round again
        // (9.0.5) …and what plays is the very song tapped, never another of its name
        val (picked, at) = QueueRules.tapped(all, i)
        // (picked from this very queue, say: how it got there before is no longer so)
        val mine = if (handsFree || picked.none { it.handsFree || it.from.isNotEmpty() }) picked else picked.map { it.copy(handsFree = false, from = "") }
        queue = mine.take(at + 1) + queued + mine.drop(at + 1)
        index = at
        QueueHistory.startedWith(queue)
        radioFrom = null
        shuffled = false
        if (djSide.on) djSide.otherSongsPicked()   // you picked other songs: the DJ stops
        context++
        loadCurrent()
        if (radio) extendRadio(tracks[i], keepUntil = i)   // the service's song: its own radio
    }

    /** Songs are played from the list called name: if it isn't the queue you're in, that one is kept to come back to. */
    private fun startQueue(name0: String) {
        val name = name0.ifEmpty { queueName.ifEmpty { "Queue" } }
        if (name == queueName && queueId.isNotEmpty()) return
        if (queue.isNotEmpty() && index >= 0 && queueName.isNotEmpty()) {
            val keep = SavedQueue(queueId.ifEmpty { randomHex(6) }, queueName, queue.map { it.copy(queued = false) }, index, Music.livePosition(), now())
            if (queueId.isEmpty()) QueueHistory.named(keep.id)
            queues = QueueRules.putAside(queues, keep, MAX_QUEUES)
        }
        queueId = queues.firstOrNull { it.name == name }?.id ?: randomHex(6)
        queues = queues.filter { it.name != name }
        queueName = name
    }

    /** Go back to one of your other queues, where you left it. */
    fun switchQueue(id: String) {
        val q = queues.firstOrNull { it.id == id } ?: return
        if (Remote.active) { Remote.playFrom(q.tracks, q.index.coerceIn(0, maxOf(0, q.tracks.size - 1)), false); return }
        forgetUndo()
        if (queue.isNotEmpty() && index >= 0) {
            val keep = SavedQueue(queueId.ifEmpty { randomHex(6) }, queueName.ifEmpty { "Queue" }, queue.map { it.copy(queued = false) }, index, Music.livePosition(), now())
            if (queueId.isEmpty()) QueueHistory.named(keep.id)
            // The queue you leave takes the place of the one you go to: the order you put them in stays.
            queues = QueueRules.swap(queues, keep, id)
        } else queues = queues.filter { it.id != id }
        index = q.index.coerceIn(0, maxOf(0, q.tracks.size - 1))
        queue = QueueRules.withoutRepeats(q.tracks, index)   // (8.4.9: a song twice in it, kept from before, once)
        queueName = q.name
        queueId = q.id
        radioFrom = null
        shuffled = false
        if (djSide.on) djSide.otherSongsPicked()
        context++
        resumeAt = q.position
        loadCurrent()
        Music.toast("Back to “${q.name}”")
    }

    /** One of your other queues dragged a number of places up (steps < 0) or down, as far as the list goes. */
    fun dragQueue(id: String, steps: Int) {
        val l = queues.toMutableList()
        val k = l.indexOfFirst { it.id == id }
        if (k < 0 || steps == 0) return
        val q = l.removeAt(k)
        l.add((k + steps).coerceIn(0, l.size), q)
        queues = l
        Music.saveState()
    }

    /** Move one of your other queues up (-1) or down (+1). */
    fun moveQueue(id: String, step: Int) {
        val l = queues.toMutableList()
        val k = l.indexOfFirst { it.id == id }
        if (k < 0 || k + step !in l.indices) return
        l[k] = l[k + step].also { l[k + step] = l[k] }
        queues = l
        Music.saveState()
    }

    fun renameQueue(id: String, name: String) {
        val n = name.trim().ifEmpty { return }
        if (id == queueId || id.isEmpty()) queueName = n else queues = queues.map { if (it.id == id) it.copy(name = n) else it }
        Music.saveState()
    }

    fun deleteQueue(id: String) { queues = queues.filter { it.id != id }; Music.saveState() }
    fun removeOtherQueues() { queues = emptyList(); Music.saveState(); Music.toast("Only this queue is left") }
    fun chooseMultiQueue(on: Boolean) { multiQueue = on; Music.saveState() }

    /** The next of your other queues with songs still to play (the last one used first), or null. */
    fun nextQueue(): SavedQueue? = if (!multiQueue) null else QueueRules.next(queues, queueId)

    // ---- Undo for the queue (QueueUndoRules) ----
    private class Before(val queue: List<Track>, val index: Int, val shuffled: Boolean, val what: String, val n: Int)
    private var befores = listOf<Before>()
    private var keptAt = 0L
    /** What Undo would put back, as the button says it ("": nothing to undo). */
    var undoLabel by mutableStateOf("")
        private set

    /** The queue as it is, kept before a change to it. */
    private fun keepForUndo(what: String, n: Int = 0) {
        if (index !in queue.indices) return
        // One drag is one change, however many places the song passes on its way
        val t = System.currentTimeMillis()
        val sameDrag = what == "move" && befores.lastOrNull()?.what == "move" && t - keptAt < 1500
        keptAt = t
        if (sameDrag) return
        befores = QueueUndoRules.kept(befores, Before(queue, index, shuffled, what, n))
        undoLabel = QueueUndoRules.label(what, n)
    }

    /** Something new was started (a song tapped, another queue): the queues kept are of what played before. */
    private fun forgetUndo() { befores = emptyList(); undoLabel = ""; aside = emptyList() }

    /** The queue put back as it was before your last change to it. The song playing goes on untouched. */
    fun undoQueue() {
        if (Remote.active) { Remote.cmd("undo_queue"); return }   // the phone as the remote: the PC's queue is put back
        val b = befores.lastOrNull() ?: return
        befores = befores.dropLast(1)
        undoLabel = befores.lastOrNull()?.let { QueueUndoRules.label(it.what, it.n) } ?: ""
        val at = QueueUndoRules.indexIn(b.queue.map { it.id }, b.index, current()?.id)
        if (at == null) { forgetUndo(); Music.toast("Nothing to undo: another queue plays now"); return }
        queue = b.queue; index = at; shuffled = b.shuffled
        afterQueueChange()
        Music.toast(QueueUndoRules.done(b.what))
    }

    // ---- what's in the queue ----
    /** "next" plays the songs right after this one, "queue" after the songs you queued before. */
    fun enqueue(tracks: List<Track>, how: String = "queue", handsFree: Boolean = false) {
        val cur = current()
        if (cur != null && tracks.any { (it.source == SoundCloud.KEY) != (cur.source == SoundCloud.KEY) }) {
            Music.toast(if (cur.source == SoundCloud.KEY) "A SoundCloud queue holds SoundCloud songs only: play this to start a queue of its own"
                else "SoundCloud songs play in a queue of their own: play one to start it")
            val fit = tracks.filter { (it.source == SoundCloud.KEY) == (cur.source == SoundCloud.KEY) }
            if (fit.isEmpty()) return
            enqueue(fit, how, handsFree); return
        }
        if (Remote.active) { Remote.enqueue(tracks, how, handsFree); return }
        val ts = Music.localsOf(tracks).map { it.copy(queued = true, handsFree = handsFree, from = if (handsFree) "" else listName) }   // your own copies of the songs you have
        if (ts.isEmpty()) return
        ListenLog.queued(ts, listName)   // (where you took them from: Wrapped counts them as from there)
        if (current() == null) { playFrom(ts, 0, false, handsFree); return }
        keepForUndo("add", ts.size)
        if (handsFree && Prefs.on(Prefs.QUEUE_MOVE)) { val ids = ts.mapTo(HashSet()) { it.id }; setAside { it.id in ids } }
        // Settings › Playback › Move, don't duplicate: a song already waiting further on is moved up, not put in twice
        queue = QueueRules.enqueued(queue, index, ts, next = how == "next", move = Prefs.on(Prefs.QUEUE_MOVE))
        afterQueueChange()
        val many = if (ts.size > 1) "${ts.size} songs" else "“${ts[0].title}”"
        Music.toast(if (ts.size > 1) "$many ${if (how == "next") "play next" else "added to the queue"}"
              else "${if (how == "next") "Playing next" else "Added to the queue"}: $many")
        // (8.4.38, the owner's: a song asked for at the end of a set was dropped for the next set) the DJ waiting for its
        // next set: your song plays now, and the set follows it
        if (ended || (djSide.on && djSide.waiting && index + 1 < queue.size)) next()
    }

    fun unqueueMany(indices: Collection<Int>) {
        if (Remote.active) { Remote.cmd("unqueue", "indices" to indices.toList()); return }
        val drop = indices.filter { it in queue.indices && it != index }.toSet()
        if (drop.isEmpty()) return
        keepForUndo("remove", drop.size)
        val before = drop.count { it < index }
        queue = queue.filterIndexed { i, _ -> i !in drop }
        index -= before
        afterQueueChange()
    }

    /** The queue's Clear: the songs you queued by hand go (what plays on from the list stays). */
    fun clearQueued() {
        if (Remote.active) { Remote.cmd("clear_queued"); return }
        if (queue.drop(index + 1).none { it.queued }) return   // nothing queued by hand: nothing to clear (or to undo)
        keepForUndo("clear")
        queue = queue.take(index + 1) + queue.drop(index + 1).filter { !it.queued }
        afterQueueChange()
    }

    /** What hands-free commands took out of its place ([QueueRules.SetAside]), while songs of theirs are still in the queue. */
    private var aside = emptyList<QueueRules.SetAside>()
    fun setAside(going: (Track) -> Boolean) {
        if (queue.drop(maxOf(0, index)).none { it.handsFree }) aside = emptyList()
        aside = aside + QueueRules.setAside(queue, index, going)
    }

    /** (9.2.5, the owner's) The songs still to come that hands-free commands put in the queue go, and the queue is as it was
     *  without them; the song playing finishes. How many went. */
    fun undoHandsFree(): Int {
        val n = queue.drop(index + 1).count { it.handsFree }
        if (Remote.active) { Remote.cmd("undo_hands_free"); return n }
        if (n == 0) return 0
        keepForUndo("hands_free", n)
        // The DJ's songs that gave way come back only with the DJ on, and nothing it has picked since in their place
        val djs = djSide.on && queue.drop(index + 1).none { it.dj > 0 && !it.handsFree }
        queue = QueueRules.withoutHandsFree(queue, index, aside.filter { it.track.dj == 0 || djs })
        aside = emptyList()
        afterQueueChange()
        djSide.thinned()
        return n
    }

    /** The song at i, dragged to j (both after the one playing). */
    fun moveInQueue(i: Int, j: Int) {
        if (Remote.active) { if (i != j) Remote.cmd("move", "from" to i, "to" to j); return }   // the PC's queue, by its own places
        if (i == j || i !in queue.indices || j !in queue.indices || i <= index || j <= index) return
        keepForUndo("move")
        queue = QueueRules.moved(queue, index, i, j)   // (dragged among the songs you queued: one of them; out of them: the list's)
        afterQueueChange()
    }

    fun playIndex(i: Int) {
        if (Remote.active) { Remote.cmd("play_index", "index" to i); return }
        if (i in queue.indices) { index = i; byYou = true; loadCurrent() }
    }

    /** A song of the queue's history that isn't in the queue any more: put after the song that's on, and played. */
    fun playAgain(t: Track) {
        if (Remote.active || queue.isEmpty()) return
        keepForUndo("add")
        queue = queue.take(index + 1) + t.copy(queued = false) + queue.drop(index + 1)
        playIndex(index + 1)
    }

    fun cycleRepeat() {
        if (Remote.active) { Remote.cmd("repeat"); return }
        // With the DJ: just Repeat one (a song you want again before the DJ goes on) or off; Repeat all means nothing
        // to the DJ, whose sets go on and on
        repeat = if (djSide.on) (if (repeat == "one") "off" else "one") else mapOf("off" to "all", "all" to "one", "one" to "off")[repeat]!!
        Music.saveState()
    }

    /** Shuffle the whole list (the songs already played too): the song playing first, the songs you queued next, in
     *  your order, then all the rest shuffled. (Before, only what was still to come was shuffled: started halfway
     *  down a playlist, the songs above never came.) */
    fun shuffle() {
        if (Remote.active) { Remote.cmd("shuffle"); return }
        if (djSide.on) { Music.toast("The DJ plays each set in its own order, so shuffle isn't used with the DJ"); return }
        if (index !in queue.indices) return
        keepForUndo("shuffle")
        queue = QueueRules.reshuffled(queue, index) { shuffleSongs(it) }
        index = 0
        shuffled = true
        runCatching { TransitionPairs.queued(queue, index) }.getOrNull()?.let { queue = it }   // the song playing keeps its other half next
        afterQueueChange()
    }

    // ---- what's playing (what the screens show) ----
    /** Wakes the clock ([start]) from its rest the moment the music plays again. */
    private val clockWake = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private var pausedState by mutableStateOf(true)
    var paused: Boolean
        get() = pausedState
        set(v) { if (pausedState && !v) PauseOn.played(); pausedState = v; if (!v) clockWake.trySend(Unit) }   // playing again: the clock (see start) at once
    var position by mutableStateOf(0.0)
    var duration by mutableStateOf(0.0)
    var streaming by mutableStateOf(false)
    var resumeAt = 0.0                       // where the next song loaded starts (a queue taken up again, a cast begun)
    var pendingLoad: (() -> Unit)? = null    // a song got before there was a player: into it once there is one
    private var restorePending = false       // the song from last time has to come from a service: wait for the player
    var loadedFor: String? = null            // the song the player has in now (its id)
    private var lastLoaded: Track? = null
    @Volatile private var loadSeq = 0
    /** (9.2.2) When a song was last put on, and whether this one came right after another (you're skipping fast). */
    private var loadAt = 0L
    private const val FAST_MS = 600L
    /** The queue last looked through for a song that is in it twice. */
    private var looked: List<Track>? = null
    private var streamRetry = -1
    private var failedInARow = 0             // songs that couldn't be had, one after another (none played between)
    private var finishing = false            // the song playing ran out on its own (not a skip)
    var goingBack = false                    // Previous: going back isn't skipping
    private var skippedOn = false            // Next, pressed by you: the only way a song is skipped (see noteLeaving)

    /** A song ran out and the next one is on its way: to the notification (and Android) it's still
     *  playing, so the app stays a foreground music player between songs. Were it "ended" for that
     *  moment, Android would take the app out of the foreground, and with the screen off it can't come
     *  back: a minute later Android closed it (the app "crashing" every couple of songs). */
    @Volatile var advancing = false

    // A crossfade under way (see maybeCrossfade): the song fading out, and how the next one comes in
    private var fadingId: String? = null
    private var fadeIn = 0.0
    private var fadeJob: kotlinx.coroutines.Job? = null
    /** A crossfade's ending song is still being read from its file. */
    val tailSounding: Boolean get() = fadingOut != null
    private var fadingOut: Engine? = null   // a crossfade's ending song, fading out in its own player
    private var crossTo: String? = null     // the song a crossfade is bringing in

    // ---- a song change that took too long, written down (Settings › Problems) ----
    // From a song ending by itself to the next one sounding should take a moment. When it takes more than 2.5 seconds
    // (the DJ on the phone stopped after every song heard to its end: the plan's D16), each step it went through and
    // when (milliseconds from the song's end) is noted, so the step that held it up can be read. The first 12 only.
    private var changeAt = 0L
    private val changeSteps = ArrayList<String>()
    private var changeNotes = 0
    private var changeLate = false
    var endHow = ""      // what said the song was over (the player, the watch, a crossfade)
    var fadeNote = ""    // how the last crossfade went, if it gave up

    /** A step of a song change (its own, the DJ's, the phone's player's). */
    fun step(what: String) {
        if (changeAt == 0L) return
        if (changeSteps.size < 60) changeSteps += "${System.currentTimeMillis() - changeAt} $what"
    }
    private fun changeBegins(how: String) {
        changeAt = System.currentTimeMillis(); changeSteps.clear(); changeLate = false
        val p = Music.player
        step("$how${fadeNote.also { fadeNote = "" }}: dj=${djSide.on} song=${index + 1}/${queue.size} at=${"%.1f".format(position)}/${"%.1f".format(duration)} state=${p?.state} " +
            "pwr=${p?.playWhenReady} advancing=$advancing streaming=$streaming fading=${fadingId != null} talking=${djSide.talking} busy=${djSide.busy ?: "-"} loadedFor=${if (loadedFor == current()?.id) "this" else "other"}")
    }
    fun changeWatch(p: Engine?) {
        if (changeAt == 0L) return
        val took = System.currentTimeMillis() - changeAt
        val there = p != null && p.isPlaying && loadedFor == current()?.id && !advancing
        if (!there && took > 20_000 && !changeLate) { changeLate = true; step("still not playing: state=${p?.state} pwr=${p?.playWhenReady} hasItem=${p?.hasItem} advancing=$advancing paused=$paused") }
        if (!there && took < 120_000) return
        // A slow change got there in the end: Sound lately. One that never played is a problem.
        if (took > 2500 || !there) {
            val what = "A song change took ${"%.1f".format(took / 1000.0)} s${if (!there) " and never played" else ""}: " + changeSteps.joinToString(" | ")
            if (!there && changeNotes < 12) { changeNotes++; Crashes.note(what) } else SoundLog.note(what.take(300))
        }
        changeAt = 0L
    }

    // ---- what counts as played ----
    private class Listen(val id: String, val track: Track, var played: Double = 0.0, var counted: Boolean = false,
                         var sent: Boolean = true, val start: Double = now(), val from: Double = 0.0)
    private var listen: Listen? = null
    /** Seconds of the song playing that were really heard (a jump along it isn't): what a play and a skip go by. */
    val heardOfThis: Double get() = listen?.played ?: 0.0

    private fun beginListen(t: Track) {
        listen = Listen(t.id, t, sent = !LastFm.connected, from = position)
        if (!Remote.active) QueueHistory.began(t, index)
        ListenLog.begin(t)   // Wrapped: where it's played from, shuffled or not, on which output
        if (LastFm.connected) Music.bg({ LastFm.nowPlaying(t) })
    }

    /** A song counts as played (Recent, Most played) after PLAY_AFTER seconds; Last.fm gets
     *  it once you've listened to half of it (or four minutes). */
    fun listened(seconds: Double) {
        val ls = listen ?: return
        if (ls.sent && ls.counted) return
        ls.played += seconds
        val dur = duration.takeIf { it > 0 } ?: ls.track.duration
        if (!ls.counted && PlayRules.countsAsPlay(ls.played, dur, PLAY_AFTER.toDouble())) {   // a play: half the song heard
            ls.counted = true
            Music.plays.add(ls.track)
            Music.lib.played(ls.id)
            Music.playBumps++; Music.musicVersion++   // (a play: not a change to your songs, Music.songsVersion)
        }
        if (!ls.sent && PlayRules.scrobbles(ls.played, dur)) {
            ls.sent = true
            val start = ls.start
            Music.bg({ LastFm.scrobble(ls.track, start) })
        }
    }

    /** The song playing is about to change: a skip only when you pressed Next with more than a quarter of a minute of it
     *  left. Not when it ran out, not Previous or going back to an earlier song, not picking another song from a list
     *  (you wanted that one; you weren't turning this one down), and not the app moving on by itself. Before, every
     *  change but Previous counted, so songs you play most (and leave for another you chose) led Most skipped, and so
     *  did every song you had to skip because it had gone silent. */
    private fun noteLeaving() {
        val ls = listen
        val fin = finishing; val back = goingBack; val fwd = skippedOn
        finishing = false; goingBack = false; skippedOn = false
        if (ls == null || fin || back || !fwd) return
        // Next in its first seconds: written down (autoplay and the DJ leave out what you keep skipping straight away)
        val at = position
        Music.bg({ Signals.leftAt(ls.track, at) })
        val dur = duration.takeIf { it > 0 } ?: ls.track.duration
        if (PlayRules.isSkip(ls.played, dur, position, SongStats.SKIP_LEFT.toDouble())) {
            // (the lists that show skips are told once, a moment after the last skip: skipping through songs fast used to
            // have every list worked out again at each one)
            Music.bg({ Music.songStats.skipped(ls.track); Signals.skipped(ls.track) }) { _, _ ->
                skipTold?.cancel()
                skipTold = Music.scope.launch { delay(1200); Music.skipsVersion++ }
            }
        }
    }
    private var skipTold: kotlinx.coroutines.Job? = null

    // ---- the queue's radio (∞) ----
    private fun extendRadio(t: Track, keepUntil: Int? = null) {
        if (djSide.on) return   // the DJ makes its own sets: ∞ never adds to them
        radioFrom = t.id
        val ctxNow = context
        // the radio's songs you have play from your copies, in an order that fits you (Signals: your habits, skips, likes)
        Music.bg({ Signals.rank(t, Music.localsOf(Music.radioTracks(t))) }) { res, err ->
            if (ctxNow != context || err != null || res.isNullOrEmpty()) { if (ended && ctxNow == context) stoppedAtEnd() else if (ended) doneAdvancing(); return@bg }
            var q = queue
            if (keepUntil != null) {
                // A song picked from results: its radio replaces the rest of the results (not your queue).
                val cut = maxOf(keepUntil, index)
                q = q.take(cut + 1) + q.drop(cut + 1).filter { it.queued }
            }
            val ids = q.map { it.id }.toMutableSet()
            val songs = StreamLibraryRules.Songs(q)
            val added = res.filter { ids.add(it.id) && songs.add(it) }
            ListenLog.radioAdded(added)   // (Wrapped: only these are "Radio and ∞")
            q = q + added
            queue = q
            afterQueueChange()
            if (ended && index + 1 < queue.size) next()   // it had stopped at the end: on it goes
            else if (ended) stoppedAtEnd()
        }
    }

    /** ∞: a couple of songs before the end, songs like the last one, so there's no gap. */
    fun autoplaySoon() {
        if (Music.autoplay && !djSide.on && repeat == "off" && queue.isNotEmpty() && queue.size - index <= 2 && radioFrom != queue.last().id)
            extendRadio(queue.last())
    }

    // ---- moving on ----
    /** byUser: you pressed Next (the button, the headphones, the notification, a swipe). Only that can make a skip: the
     *  app moving on by itself (a song that wouldn't load or kept stopping, the queue going on) is no opinion of yours. */
    fun next(byUser: Boolean = false) {
        if (Remote.active) { Remote.cmd("next"); return }
        skippedOn = byUser
        // (8.4.47, the owner's: "if I'm on repeat 1, and then I skip forward, repeat 1 turns off, and it goes back to
        // regular repeat… if I go to the next song, that shows I'm done repeating that song") Back is left alone
        if (byUser && repeat == "one") { repeat = QueueRules.repeatAfterSkip(repeat, djSide.on); Music.saveState() }
        djSide.hush()
        // (8.4.9, the owner's) A song already played (or twice further on) never comes round again before the rest of the
        // list: a song's file moved or swapped for another copy (a FLAC, your own file) made its entries in the queue the
        // same song, and the queue (unlike your playlists) kept both, so it played twice in one go through the list.
        // (9.2.2: only when the queue is another than the one looked through last, and again a moment after a song starts)
        if (!djSide.on && looked !== queue) runCatching { QueueRules.withoutRepeats(queue, index) }.getOrNull()?.let { if (it.size != queue.size) { queue = it; Music.saveState() } }
        // (8.4.33, the owner's: "when you are in the DJ, it never switches queues") a DJ that went off by itself is put back
        if (!djSide.on) djSide.backOnIfDropped()
        looked = if (djSide.on) null else queue
        val other = nextQueue()
        step("next: ${QueueRules.after(index, queue.size, djSide.on, repeat, other != null)}")
        when (QueueRules.after(index, queue.size, djSide.on, repeat, other != null)) {
            QueueRules.After.NEXT_SONG -> { index++; loadCurrent(); autoplaySoon() }
            // The DJ's queue is done (you skipped to its end, or a set ran out): its next set, not ∞'s radio of streams,
            // round again (Repeat all is the DJ's next set) or your next queue
            QueueRules.After.DJ_SET -> djSide.queueRanOut()
            QueueRules.After.ROUND_AGAIN -> {
                if (shuffled) { queue = shuffleSongs(queue, after = current()); afterQueueChange() }   // round again in a new order
                index = 0; loadCurrent()
            }
            QueueRules.After.NEXT_QUEUE -> switchQueue(other!!.id)   // this queue is done: your next one goes on
            QueueRules.After.END -> {
                ended = true; skippedOn = false   // (nothing to go on to: leaving it later for a song you pick is no skip)
                val more = Music.autoplay && repeat == "off" && current() != null
                if (more && advancing) extendRadio(current()!!)   // ∞: songs like it, and on it goes (it stays "playing" meanwhile)
                else {
                    doneAdvancing(); Music.player?.pause()
                    if (more) current()?.let { extendRadio(it) }
                }
            }
        }
    }

    fun previous() {
        djSide.hush()
        if (Remote.active) { Remote.cmd("prev"); return }
        if (QueueRules.previousRestarts(position, index)) {   // ⏮: the start of the song; in its first 10 seconds, the song before
            Music.player?.seekTo(0)
            position = 0.0   // (paused, nothing else moves it: a second ⏮ then went nowhere)
            val t = current()
            if (t != null && listen?.let { it.sent || it.counted } == true) beginListen(t)   // listening again counts again
        } else { index--; goingBack = true; byYou = true; loadCurrent() }
    }

    /** Done moving on (playing the next song, or stopped): the notification gets the player's real state. */
    fun doneAdvancing() {
        if (!advancing) return
        advancing = false
        val p = Music.player ?: return
        if (p.state == Engine.ENDED) p.pause()   // nothing came: it stops, and Android hears it
    }

    /** Nothing came after the last song (autoplay found none, a stream couldn't be got back): stopped, and shown as
     *  stopped, whatever the player says of itself. The PC's player goes idle at a song's end, not "ended": left as
     *  "playing", the song was loaded again twice and called a fault; a stream that couldn't be got back stayed
     *  "moving on" for good, with Play doing nothing. */
    private fun stoppedAtEnd() {
        advancing = false
        Music.player?.pause()
        paused = true
    }

    /** The player says its song ended. Ignored while it's already moving on to another song (after a crossfade the
     *  ending one plays on silently in the player while the next loads, and its end skipped the next song unheard). */
    fun engineEnded() {
        if (advancing && loadedFor != null && loadedFor != current()?.id) { step("the player's ENDED left alone (moving on already)"); return }
        // (8.4.15) gapless is seeing to this song's end: it starts the next song itself, now (before, this went first,
        // loaded the next song the usual way, with its gap, and threw away the one gapless had ready)
        if (gapping != null && gapping == current()?.id) { gapEnded = true; step("the player's ENDED: gapless starts the next song"); return }
        endHow = "the player said ENDED"
        trackEnded()
    }

    fun trackEnded() {
        val faded = "crossfade" in endHow   // (9.0) a crossfade moves on seconds before the song's end: that isn't a stream that broke
        changeBegins(endHow.ifEmpty { "song ended" }); endHow = ""
        // The song ran out silently under a long line: it waits at its start for the DJ (never skipped)
        advancing = true
        if (djSide.on) djSide.songEnded()
        if (!faded && streaming && duration > 0 && position < duration - 5) { step("taken for a stream that broke"); streamBroke(); return }   // the network went away mid-song
        val heard = listen?.let { it.counted || PlayRules.heardToEnd(it.played, duration.takeIf { d -> d > 0 } ?: it.track.duration, it.from) } ?: true
        current()?.let { t -> Music.bg({ if (heard) Music.songStats.heardOut(t); Signals.heardOut(t) }); Music.discovered(t) }
        // (9.0, the owner's) A song that played straight off the network, heard to its end: kept with the songs fetched
        // ahead, from what the player kept of it as it played (the phone's), so playing it again downloads nothing.
        run {
            val t = current() ?: return@run
            val uri = Music.player?.currentUri ?: return@run
            if (CrossfadeRules.streamedDirect(streaming, uri) && Prefs.on(STREAM_AHEAD, true) && !Remote.active && Music.cast == null)
                Music.bg({ Music.dl.keepPlayed(t, uri) })
        }
        finishing = true
        // Repeat one: from its very start, and counted as one repeat of the song (the Repeats tab)
        if (repeat == "one") {
            val again = current(); val said = again?.let { RepeatLoops.again(it) }
            resumeAt = 0.0; position = 0.0; loadCurrent()
            // a word about it: the DJ's when it is on (its run, a milestone, a new longest run), else a note at a milestone
            if (again != null && said != null) {
                if (djSide.on) djSide.loopRemark(again, said.kind, said.run, said.total)
                else if (Prefs.on(RepeatLoops.NOTES, true)) RepeatLoops.note(again, said).takeIf { it.isNotEmpty() }?.let { Music.toast(it) }
            }
        } else { RepeatLoops.moved(); next() }
        if (ended && !(Music.autoplay && repeat == "off")) doneAdvancing()
    }

    fun afterQueueChange() {
        Music.saveState()
        prefetch()
    }

    // ---- loading a song ----
    /** A song passed over because its file was being written. */
    class BeingWritten(what: String) : RuntimeException(what)

    /** (blocking) Up to five seconds for a write to this song's file to end; [BeingWritten] if it hasn't. */
    private fun waitForWrite(file: String?, t: Track) {
        if (file == null || !SafeWrite.isWriting(file)) return
        repeat(50) { Thread.sleep(100); if (!SafeWrite.isWriting(file)) return }
        throw BeingWritten("Skipped “${t.title}”: its file was being changed by a scan or the Tagger at that moment, so it couldn't be played.")
    }

    private class Passed : RuntimeException("skipped past")
    private var repeatsJob: kotlinx.coroutines.Job? = null
    /** The queue looked through in the background for a song that is in it twice, once the skipping is over. */
    private fun repeatsSoon() {
        repeatsJob?.cancel()
        repeatsJob = Music.scope.launch {
            delay(1200)
            val q = queue; val i = index
            if (djSide.on || Remote.active) return@launch
            val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { QueueRules.withoutRepeats(q, i) }.getOrNull() } ?: return@launch
            if (r.size != q.size && queue === q && index == i) { queue = r; looked = r; Music.saveState() }
        }
    }

    // (9.2.4, the owner's: "I want to make sure that the DJ never rewinds") the last song loaded, and where: DjRewindRules
    private var byYou = false          // you went back, or picked a song in the queue
    private var wasId: String? = null
    private var wasAt = -1
    private var wasContext = -1

    /** The DJ sent back by itself: on to the song after the last one played. True: that is seen to (nothing to load here). */
    private fun djSentBack(): Boolean {
        val mine = byYou; byYou = false
        if (!djSide.on || Remote.active) return false
        val last = if (wasContext != context) null else QueueUndoRules.indexIn(queue.map { it.id }, wasAt, wasId)
        val on = DjRewindRules.goesOnAt(true, mine, index, last) ?: return false
        SoundLog.note("the DJ was sent back to song ${index + 1} of its queue from ${wasAt + 1}, not by you: on it goes")
        step("sent back from ${wasAt + 1} to ${index + 1}, not by you: on at ${on + 1}")
        if (on in queue.indices) { index = on; return false }
        index = queue.size - 1
        djSide.queueRanOut()
        return true
    }

    fun loadCurrent(autoplay: Boolean = true) {
        if (djSentBack()) return
        val c = current() ?: return
        step("load “${c.title.take(30)}” play=$autoplay")
        // Settings › Playback › Transition pairs: this song is always followed by its other half, shuffled or not
        if (!Remote.active && repeat != "one") runCatching { TransitionPairs.queued(queue, index) }.getOrNull()?.let { queue = it; Music.saveState() }
        runCatching { AutoMono.check() }   // Songs excluded from Auto mono: this song may be one, or the last one was
        Music.heldTagsSoon()   // the song that was playing: its tag changes, once its file is free
        DeletingSongs.switched()   // …or its file deleted, if you asked for that while it played
        // …and any other change that waited for it to finish (SafeWrite, lyrics), a moment after its file is let go
        Music.scope.launch { delay(2500); Music.bg({ SafeWrite.writeWaiting(Music.ctx); LyricsScan.writeHeld() }) }
        // A song you have yourself (a file or a download) plays from your copy, whatever list it came from (a queue
        // kept from before you had it too): never the service's stream of it.
        if (!Remote.active) Copies.heal(c)   // a download whose file was moved (a tag change): your file of it is found again
        // …and as that copy is today: its file's tags and cover, not what a list kept of it from before it was tagged,
        // moved or downloaded (such a song played from your file while Now playing showed the old names and no cover)
        val seen = looked === queue
        val t0 = if (Remote.active) c else runCatching { PlaySorts.asNow(c) }.getOrElse { Music.localOf(c) }
            .let { n -> if (n === c) c else n.inPlaceOf(c).let { m -> if (m == c) c else m } }
        if (t0 !== c) {
            queue = queue.toMutableList().also { it[index] = t0 }
            if (radioFrom == c.id) radioFrom = t0.id
        }
        val t = t0.copy(queued = false)   // playing now, not waiting in your queue
        if (t0.queued) queue = queue.toMutableList().also { it[index] = t }
        if (seen && looked !== queue) { looked = queue; repeatsSoon() }   // (this song only put as it is today: looked through again when you've stopped skipping)
        if (t.isFile && !Music.fileHere(t)) { Music.standIn(t, autoplay); return }   // the other device's song file (a backup's)
        if (autoplay) noteLeaving()
        finishing = false; goingBack = false; skippedOn = false
        restorePending = false
        ended = false
        listen = null
        // The song before this one is done: its lyrics can go into its file now (never into the one playing).
        lastLoaded?.let { prev -> if (prev.id != t.id) Music.lyricsIntoFile(prev) }
        lastLoaded = t
        wasId = t.id; wasAt = index; wasContext = context
        val seq = ++loadSeq
        val now = System.currentTimeMillis(); val fast = autoplay && now - loadAt < FAST_MS; loadAt = now
        // the lyrics found while it plays, kept for later (not for a song only skipped past)
        if (Music.lyricsToFiles && !Remote.active) Music.scope.launch { delay(700); if (seq == loadSeq) Music.bg({ Lyrics.get(Music.ctx, t) }) }
        val at = resumeAt
        resumeAt = 0.0
        position = at
        duration = t.duration
        val onDisk = Music.lib.has(t.id) || t.isFile
        streaming = !(onDisk || (Music.keepPlayed && Music.autoSaveOk(t)))
        Music.status = if (onDisk) "" else if (Music.keepPlayed) "Downloading FLAC…" else "Loading the stream…"
        val get: () -> Downloader.Ready = if (streaming || onDisk) ({ Music.dl.stream(t) })
            else ({ try { Music.dl.download(t, youtubeToo = false) } catch (_: Exception) {}; Music.dl.stream(t) })   // no FLAC to keep (or saving failed): stream what there is
        // …and a streamed song's cover with it, kept on this device before it starts (the car can't show one that is
        // only an address on the web). Not for a test's stand-in songs.
        // A song whose file is being written at this very moment (a scan's or the Tagger's change being put in) isn't
        // opened half-written: a few seconds are given for the write to end, and if it hasn't the song is passed over
        // (said plainly, and without asking: you may be driving) and plays as ever the next time.
        val file = t.file ?: Music.lib.items[t.id]?.file
        val work: () -> Downloader.Ready = {
            // Skipping fast: the songs only passed over aren't opened, each one's sound, cover and notification for a tenth of a second
            if (fast) { Thread.sleep(200); if (seq != loadSeq) throw Passed() }
            waitForWrite(file, t)
            // (and its picture for the lock screen ready before it starts: taken out of the file as it started, the screen stood still)
            get().also { if (seq == loadSeq && Music.dl.standIn == null) runCatching { if (onDisk) Music.nowArt(t) else NowArt.warm(t) } }
        }
        Music.bg(work) { ready, err ->
            if (seq != loadSeq) return@bg   // you moved on while it loaded
            step(if (err != null || ready == null) "couldn't get it: ${err?.message?.take(60)}" else "got it${if (Music.player == null) " (no player yet)" else ""}")
            Music.status = ""
            if (err != null || ready == null) {
                failedInARow++
                // Song after song that can't be had (no connection, a service turning the app away): it stops after
                // a few instead of skipping through the whole queue, each one flashing by with its own note
                if (autoplay && PlayRules.givesUp(failedInARow)) {
                    failedInARow = 0
                    Music.toast("${PlayRules.FAILS_BEFORE_STOPPING} songs in a row couldn't be played, so the music has stopped. The last: ${err?.message?.take(120)}")
                    paused = true; doneAdvancing()
                    return@bg
                }
                if (err is BeingWritten) Music.toast(err.message ?: "")   // (nothing wrong with the file: it plays as ever the next time)
                else
                Music.toast(if (err is NoLosslessMatch) "Skipped “${t.title}”: ${err.message}" else "Couldn't get “${t.title}”: ${err?.message}")
                if (autoplay) Music.scope.launch { delay(1500); if (seq == loadSeq) next() } else { paused = true; doneAdvancing() }
                return@bg
            }
            failedInARow = 0
            if (!ready.onDisk) streaming = true   // Keep found no FLAC to save: it streams
            val start = { play(t, ready, autoplay, at) }
            if (Music.player == null) pendingLoad = start else start()
            if (autoplay) beginListen(t)
            if (!onDisk && ready.onDisk) Music.savedVersion++   // (it was saved just now; for any other song nothing changed)
            prefetch()
        }
        Music.saveState()
        // Keep a radio going: near the end of the queue, ask for more like the last song.
        if (radioFrom != null && !djSide.on && index >= queue.size - 2) extendRadio(queue.last())
        if (djSide.on) {
            step("the DJ's part begins")
            djSide.songLoading(t)
            step("the DJ's part done")
        }
        Music.waitingCoversSoon(t)   // covers picked while their song played: in now, once the file that was playing is free
    }

    // ---- remembered between runs ----
    /** The queue's part of what the app remembers between runs (state.json: [Music] reads and writes the file, where
     *  it sits among the settings, under the names it always had). */
    class Saved(val queue: List<Track>, val index: Int, val radioFrom: String?, val repeat: String, val shuffled: Boolean,
                val queues: List<SavedQueue>, val queueName: String, val queueId: String, val multiQueue: Boolean)

    /** As it is now, to be written down. */
    fun saved() = Saved(queue, index, radioFrom, repeat, shuffled, queues, queueName, queueId, multiQueue)

    /** What was written down, back in place as the app starts (nothing goes into the player yet: [restored]). */
    fun restore(s: Saved) {
        index = s.index.coerceAtMost(s.queue.size - 1)
        queue = runCatching { QueueRules.withoutRepeats(s.queue, index) }.getOrDefault(s.queue)   // (8.4.9: each song once)
        radioFrom = s.radioFrom
        repeat = s.repeat.takeIf { it in setOf("off", "all", "one") } ?: "off"
        shuffled = s.shuffled
        queues = s.queues
        queueName = s.queueName
        queueId = s.queueId
        multiQueue = s.multiQueue
    }

    /** The rest of what the app remembers is back too: the song from last time goes into the player, not playing, at
     *  the place in it you had got to ([keepPlace]). */
    fun restored() {
        val t = current()
        restoreAt = t?.let { placeFor(it) } ?: 0.0
        if (t != null && (Music.lib.has(t.id) || t.isFile)) { resumeAt = restoreAt; restoreAt = 0.0; loadCurrent(autoplay = false) }
        else if (t != null) restorePending = true   // it has to come from Tidal: wait for the player and the login
    }

    /** Called once the playback service is up: a song restored from Tidal can load now. */
    fun playerReady() {
        if (restorePending) {
            restorePending = false
            resumeAt = restoreAt; restoreAt = 0.0
            loadCurrent(autoplay = false)
        }
    }

    // ---- your place in the song, kept between runs ----
    // FEATURES says the app remembers "your place in the song": it kept the queue and the song, and began the song again
    // from 0:00. A small file of its own (the song, the second), written every 15 seconds while it plays and when it's
    // paused or moved: state.json holds the whole queue, too much to write that often.
    private val placeFile get() = java.io.File(Music.ctx.filesDir, "place.txt")
    private var placeKept = ""
    private var placeAt = 0L
    private var restoreAt = 0.0   // the place to go back to, for a song that waits for its service to load

    /** Where you were in t when the app last ran (0: at its start, another song, or all but over). */
    private fun placeFor(t: Track): Double {
        val l = runCatching { readText(placeFile)?.lines() }.getOrNull() ?: return 0.0
        placeKept = l.joinToString("\n")
        val at = l.getOrNull(1)?.toDoubleOrNull() ?: return 0.0
        return if (l.getOrNull(0) == t.id && PlaceRules.resumes(at, t.duration)) at else 0.0
    }

    private fun keepPlace(playing: Boolean) {
        if (Remote.active || restorePending) return
        val t = current() ?: return
        val now = System.currentTimeMillis()
        val text = "${t.id}\n${position.toInt()}"
        if (text == placeKept || (playing && now - placeAt < PlaceRules.EVERY_MS)) return
        placeKept = text; placeAt = now
        Music.bg({ writeAtomic(placeFile, text) })
    }

    private fun play(t: Track, ready: Downloader.Ready, autoplay: Boolean, startAt: Double = 0.0) {
        val p = Music.player ?: return
        val art = if (Music.cast == null) Music.nowArt(t) else t.thumb.takeIf { it.isNotEmpty() }?.let { sizedThumb(it, 544) }
        // Casting: the device fetches the song itself: a stream as it is, a file of the phone's from here over the network.
        val uri = if (Music.cast != null && !ready.uri.startsWith("http")) PhoneShare.forCast(t, Music.castHost) ?: ready.uri else ready.uri
        val item = PlayItem(uri, t.id, if (ready.isDash) "application/dash+xml" else if (t.source == SoundCloud.KEY) "application/x-mpegURL"
            else if (Music.cast != null) Music.castMime(t, uri) else null,
            t.title, t.artist, t.album, art)
        // (8.4.16) gapless: the player is already playing it (it went on to it by itself): not loaded again
        val already = nativeLoaded == t.id && startAt <= 0.0 && p.hasItem
        nativeLoaded = null
        step(if (already) "already in the player (gapless)" else "into the player (at ${startAt.toInt()} s, play=$autoplay, state before ${p.state})")
        if (!already) p.load(item, (startAt * 1000).toLong())
        loadedFor = t.id
        Music.playbackOf(t).let { (sp, pi) -> p.setSpeed(sp, pi) }
        Music.eqProcessor.songGain = Music.gainOf(t)
        Music.applyEq()   // the song's own EQ on this output, or the usual one
        // Never held for the DJ: she talks over the song, turned down under her (see DjDirector.djSay)
        p.playWhenReady = autoplay
        advancing = false   // buffering for real now
        fadeJob?.cancel()
        if (djSide.musicDucked && !Music.bitPerfectNow()) { fadeIn = 0.0; p.volume = djSide.duckVolume }
        else if (fadeIn < 0 && t.id == crossTo) { fadeIn = 0.0; p.volume = 0f }   // a crossfade brings it up (see Music.maybeCrossfade)
        else if (fadeIn < 0) { fadeIn = 0.0; p.volume = 1f }   // another song than the one it was fading to (a skip)
        else if (fadeIn > 0) {   // crossfading: this one comes up as the last one fades away
            val n = fadeIn; fadeIn = 0.0
            risingUntil = System.currentTimeMillis() + (n * 1000).toLong() + 1500
            p.volume = 0f
            fadeJob = Music.scope.launch {
                val steps = (n * 20).toInt().coerceAtLeast(1)
                for (i in 1..steps) { delay(50); p.volume = kotlin.math.sin(Math.PI / 2 * i / steps).toFloat() }   // …the next comes up
                p.volume = 1f
            }
        } else p.volume = 1f
    }

    /** Settings › Playback › Fetch the next song ahead (on unless switched off). */
    const val STREAM_AHEAD = "stream_ahead"

    /** The next two songs' streams looked up while this one plays, so they start straight away. */
    private fun prefetch() {
        for (k in 1..2) {
            val nxt = queue.getOrNull(index + k) ?: return
            if (Music.lib.has(nxt.id) || nxt.isFile) continue
            if (Music.keepPlayed && Music.autoSaveOk(nxt)) Music.bg({ Music.dl.download(nxt, youtubeToo = false) }) { _, _ -> Music.savedVersion++ }
            // the very next one fetched whole (Fetch the next song ahead), so it starts at once; the one after it only looked up
            else if (k == 1 && Prefs.on(STREAM_AHEAD, true) && !Remote.active) Music.bg({ Music.dl.fetchAhead(nxt) })
            else Music.bg({ Music.dl.stream(nxt) })
        }
    }

    /** Tidal's stream stopped short: look it up again and carry on from the same place, once per song. */
    fun streamBroke() {
        val t = current() ?: return
        if (!streaming) return
        val seq = loadSeq
        val pos = position
        val wasPlaying = Music.player?.playWhenReady == true
        if (streamRetry == seq) {
            Music.toast("Lost the stream of “${t.title}”")
            if (wasPlaying) next() else stoppedAtEnd()
            return
        }
        streamRetry = seq
        Music.dl.forgetStream(t.id)
        Music.bg({ Music.dl.stream(t) }) { ready, err ->
            if (seq != loadSeq) return@bg
            if (err != null || ready == null) { Music.toast("Couldn't get “${t.title}” back: ${err?.message}"); stoppedAtEnd(); return@bg }
            play(t, ready, wasPlaying, pos)
        }
    }

    // ---- the clock ----
    /** Twice a second while music plays (or is about to): where the song is, what counts as played, a crossfade coming
     *  up, a song stuck at its end, a song change that's taking too long. With the music paused for real every one of
     *  those has nothing to do ([PowerRules.clockRests]), so it looks only every two seconds, and Play wakes it at
     *  once: nothing waits on the longer step. Started once, by [Music.init]. */
    /** (9.0) Whether a streamed song's whole copy, being fetched, is still wanted ([StreamStoreRules.stillWanted]). */
    private fun aheadWanted(id: String): Boolean {
        val q = queue; val i = index
        val cur = q.getOrNull(i)?.id
        val wholeOfCurrent = Prefs.on(Prefs.CROSSFADE) && Music.player?.reopensStreams != true
        return StreamStoreRules.stillWanted(id, cur, listOfNotNull(q.getOrNull(i + 1)?.id, q.getOrNull(i + 2)?.id), wholeOfCurrent)
    }

    fun start() {
        runCatching { Music.dl.aheadWanted = { id -> runCatching { aheadWanted(id) }.getOrDefault(true) } }
        Music.scope.launch {
            while (true) {   // the position, and what counts as played
                val p = Music.player
                if (p != null && p.isPlaying) {
                    val now = p.positionMs / 1000.0
                    val moved = now - position
                    position = now
                    if (moved in 0.0..1.5) { listened(moved); ListenLog.heard(moved) }   // (Wrapped's diary of listening time)
                    p.durationMs.takeIf { it > 0 }?.let { duration = maxOf(it / 1000.0, now) }   // a file longer than it says: its bar goes on to its real end
                    // (8.3) a lyrics card of this song is being made: paused before its end or its crossfade (CardHoldRules)
                    val hold = org.omarchy.music.ui.CardHold.forId
                    val stop = if (hold != null && hold == current()?.id && repeat != "one") CardHoldRules.stopAt(duration, Prefs.on(Prefs.CROSSFADE), Prefs.num(Prefs.CROSSFADE_SECS, 6f).toDouble()) else null
                    val held = stop != null && CardHoldRules.step(now, stop, org.omarchy.music.ui.CardHold.armed).let { org.omarchy.music.ui.CardHold.armed = it.second; it.first }
                    if (held) { p.pause(); org.omarchy.music.ui.CardHold.held = true }
                    else { if (org.omarchy.music.ui.CardHold.held) org.omarchy.music.ui.CardHold.held = false; maybeCrossfade(p); maybeGapless(p) }   // (playing again: the note goes)
                }
                // (8.4.13) Paused during a crossfade: the ending song fading out in its own player stops too (it played on
                // to its end while the music was paused)
                if (p != null && !p.playWhenReady && fadingOut != null) fadingOut = null
                if (p != null) keepPlace(p.isPlaying)   // your place in the song, for the next start
                if (p != null) endWatch(p)
                if (p != null) volumeWatch(p)
                if (p != null) idleWatch(p)
                changeWatch(p)
                if (PowerRules.clockRests(p != null, p?.isPlaying == true, p?.playWhenReady == true, paused, advancing, changeAt != 0L))
                    kotlinx.coroutines.withTimeoutOrNull(PowerRules.CLOCK_RESTING_MS) { clockWake.receive() }
                else delay(PowerRules.CLOCK_MS)
            }
        }
    }

    private val endWatcher = EndWatch()

    private var quietSince = 0L
    private var lowSince = 0L
    private var idleSince = 0L
    private var idleHealedFor: String? = null
    private var idleHeals = 0

    /** A song that is meant to be playing while the player has let go of it (it sits idle with the song still loaded
     *  for it, not paused, nothing moving on): heard as the music stopping partway with nothing said, and Play then
     *  started the song from its beginning. After four seconds it is loaded again where it was, and noted (Settings ›
     *  Problems). At most twice a song. */
    /** The player has stopped on a song meant to be playing and [idleWatch] is about to load it again: the phone goes
     *  on telling Android it is busy with music, so it stays the foreground player it must be to carry on in the
     *  background (once let go there, Android said "startForegroundService() not allowed"). */
    fun aboutToReload(): Boolean = current().let { t -> t != null && !paused && loadedFor == t.id && !(idleHealedFor == t.id && idleHeals >= 3) }

    private fun idleWatch(p: Engine) {
        val t = current()
        val stuck = t != null && !paused && !advancing && loadedFor == t.id && p.state == Engine.IDLE && !Remote.active && Music.cast == null
        if (!stuck) { idleSince = 0L; return }
        val now = System.currentTimeMillis()
        if (idleSince == 0L) { idleSince = now; return }
        if (now - idleSince < 4000) return
        idleSince = 0L
        if (idleHealedFor != t.id) { idleHealedFor = t.id; idleHeals = 0 }
        if (idleHeals >= 2) {
            // Loaded again twice and stopped again: this song can't be played right now. Sitting on it meant silence
            // with the seek bar still counting until you skipped it yourself; the next song plays instead (or, with
            // nothing after it, it shows as paused, which is what it is).
            if (idleHeals == 2) {
                idleHeals = 3
                val more = queue.getOrNull(index + 1) != null
                Crashes.note("“${t.title}” stopped again after being loaded twice: " + if (more) "on to the next song" else "nothing after it, so it is paused")
                SoundLog.note("the player kept stopping on this song: " + if (more) "next song" else "paused")
                Music.toast("Couldn't keep “${t.title}” playing" + if (more) ": on to the next song" else "")
                if (more) next() else paused = true
            }
            return
        }
        idleHeals++
        SoundLog.hiccup("the player had stopped mid-song: loaded again at ${position.toInt()}s")
        resumeAt = position
        loadCurrent(autoplay = true)
    }
    private var risingUntil = 0L   // a song coming up from quiet at its start: its volume is on its way until then

    /** A song playing on with no sound: the player's own volume left turned down. A crossfade and the DJ turn it down
     *  and bring it back; if one of them is ever cut short (the song skipped at the wrong moment, the same song next
     *  in the queue) nothing brought it back, and the song went on counting in silence. With nothing fading and the
     *  DJ not talking, a volume still down after four seconds is put back to full, and noted (Settings › Problems). */
    private fun volumeWatch(p: Engine) {
        // Whatever says it is busy: no fade and no line of the DJ's keeps the music down for half a minute. A volume
        // still down after that long with the DJ not talking is put back, and what was holding it is noted.
        val nowMs = System.currentTimeMillis()
        if (p.isPlaying && p.volume < 0.98f && !djSide.talking && !Remote.active && Music.cast == null) {
            if (lowSince == 0L) lowSince = nowMs
            else if (nowMs - lowSince > 30_000) {
                lowSince = 0L
                val why = "volume ${"%.2f".format(p.volume)} for half a minute (turned down for the DJ: ${djSide.musicDucked}, a crossfade's old song still there: ${fadingOut != null}, coming up: $fadeIn)"
                SoundLog.note("“${current()?.title}” at ${p.positionMs / 1000}s: $why: put back to full")
                fadeIn = 0.0
                p.volume = 1f
            }
        } else lowSince = 0L
        // (turned down for the DJ only counts while it is talking: a turn-down that outlived its line is put right too)
        val busy = (djSide.musicDucked && djSide.talking) || fadingOut != null || fadeIn != 0.0 || Remote.active || Music.cast != null || !p.isPlaying || System.currentTimeMillis() < risingUntil
        if (busy || p.volume >= 0.98f) { quietSince = 0L; return }
        val now = System.currentTimeMillis()
        if (quietSince == 0L) { quietSince = now; return }
        if (now - quietSince < 4000) return
        quietSince = 0L
        SoundLog.note("volume found at ${"%.2f".format(p.volume)} with nothing fading: put back to full (“${current()?.title}” at ${p.positionMs / 1000}s)")
        p.volume = 1f
    }

    /** A song that reached its end but never said so (seen with some AAC/M4A files, and with some sound outputs that
     *  never report the last sound played): the player sits at -0:00 "playing" and nothing comes next, or its clock
     *  runs on past the end (with Repeat one it then never started again). Within its last 1.5 seconds, still meant to
     *  be playing, and the position hasn't moved for 2.5 seconds; or 1.5 seconds past its end: it's over, on to the next
     *  (or, on Repeat one, the same song from the start). On both the phone and the PC. */
    private fun endWatch(p: Engine) {
        val t = current()
        // Its length: the player's, or the song's own (its tags', the service's) when that's longer, so a file whose
        // player underestimates its length (a VBR MP3 without its header, a stream) isn't cut short while it still plays.
        val engineMs = p.durationMs
        val songMs = ((t?.duration ?: 0.0) * 1000).toLong()
        val at = p.positionMs
        // The watching itself is EndWatch's (the rules alone, tested by themselves); here, what's done about it
        val verdict = endWatcher.look(System.currentTimeMillis(), engineMs, songMs, at, playWhenReady = p.playWhenReady, advancing = advancing,
            remote = Remote.active, loaded = t != null && loadedFor == t.id, ready = p.state == Engine.READY, buffering = p.state == Engine.BUFFERING,
            idle = p.state == Engine.IDLE, audioPlaying = p.audioPlaying, audioEnded = p.audioEnded)
        when (verdict) {
            EndWatch.Verdict.PLAYING -> {}
            // Its music has all been played out, but the player hasn't said it ended: on to the next, nothing for Problems
            EndWatch.Verdict.AUDIO_DONE -> { advancing = false; endHow = "its music was all played out (the watch)"; trackEnded() }
            EndWatch.Verdict.STUCK, EndWatch.Verdict.PAST -> {
                SoundLog.note("“${t?.title}” ${if (verdict == EndWatch.Verdict.PAST) "ran on past" else "stopped at"} its end without finishing: " +
                    (if (repeat == "one") "played again" else "moved on to the next song") +
                    " (at ${at / 1000.0}s of ${engineMs / 1000.0}s, the song says ${songMs / 1000.0}s, state ${p.state})")
                advancing = false
                endHow = "the watch: $verdict"
                trackEnded()
            }
        }
    }

    // ---- 2.0: song crossfade ----
    private var tail: Engine? = null   // the song ending, ready to carry on fading in a player of its own
    private var tailFor: String? = null
    private var tailSounded: Engine? = null   // the crossfade's second player once it got going (lined up or not, it's handled)

    private fun dropTail() {
        tail?.let { runCatching { it.release() } }
        tail = null; tailFor = null
    }

    /** The song coming after this one: the next in the queue, or (Repeat all, not shuffled) the first again. */
    private fun upNext(): Track? = queue.getOrNull(index + 1)
        ?: if (CrossfadeRules.roundsTo(QueueRules.after(index, queue.size, djSide.on, repeat, nextQueue() != null), shuffled, queue.size)) queue.firstOrNull() else null

    /** Crossfade (Settings › Playback › Between songs): the last seconds of a song fade out while the next fades in. A few seconds
     *  before, a second player gets the song ending ready, paused at the same place; at the fade it takes over from
     *  the same moment (only once it's really playing does this one move on), so there's no gap: the ending song
     *  gets quieter while the next one comes up from quiet, both at once. Not with bit-perfect, Repeat one, streams,
     *  casting, or (Smart transitions) between songs of one album, which flow into each other. When it happens and
     *  when it doesn't are [CrossfadeRules]'; this is the doing of it. */
    private var fetchAsked: String? = null   // the streamed song a whole copy was asked for, for its crossfade
    private fun maybeCrossfade(p: Engine) {
        val t = current()
        // A song streaming straight off the network (the first one you start: the ones after it were fetched whole
        // while the one before played, and play from that): its ending is opened from a copy fetched whole meanwhile,
        // asked for once, here, while it plays. Only with Fetch the next song ahead on (it is that fetching).
        val direct = t != null && CrossfadeRules.streamedDirect(streaming, p.currentUri)
        val whole = if (direct) runCatching { Music.dl.fetchedFile(t!!.id) }.getOrNull() else null
        // (9.0, the owner's: "playback and crossfade share one download") On the phone the player keeps what it
        // streams as it plays, and the ending is opened from that: the song isn't downloaded a second time.
        val reopen = direct && whole == null && p.reopensStreams
        if (direct && whole == null && !reopen && fetchAsked != t.id && Prefs.on(Prefs.CROSSFADE) && Prefs.on(STREAM_AHEAD, true) && !Remote.active && Music.cast == null && repeat != "one") {
            fetchAsked = t.id
            Music.bg({ Music.dl.fetchAhead(t) })
        }
        if (t == null || CrossfadeRules.unavailable(Prefs.on(Prefs.CROSSFADE), Music.bitPerfectNow(), repeat == "one", Remote.active, Music.cast != null, direct && whole == null && !reopen, djSide.musicDucked)) {
            if (tail != null && tailFor != fadingId) dropTail()
            return
        }
        if (fadingId == t.id) return
        if (tailFor != null && tailFor != t.id) dropTail()   // moved on (skipped) before it faded
        val n = Prefs.num(Prefs.CROSSFADE_SECS, 6f).toDouble()
        // (8.4.18, the owner's) Gapless crossfade: the fade ends at the song's last sound, not at the end of its file
        // (the silence after it skipped), and the next song comes in from its first sound
        val blend = Prefs.on(Prefs.GAPLESS)
        if (blend) warmEnds(t)
        val endAt = (if (blend) cutPoint(t) else null) ?: duration
        val fadeAt = CrossfadeRules.fadeAt(endAt, n) ?: return
        val nxt = upNext() ?: return   // (8.4.13: with Repeat all, the last song fades into the first too)
        // A new DJ set next (the DJ talks between them), or the DJ says a word before the next song: no fade
        val djTalks = djSide.talksBefore(t, nxt)
        if (CrossfadeRules.keptApart(Music.sameAlbum(t, nxt), Prefs.on(Prefs.SMART_TRANSITIONS), djTalks, TransitionPairs.unfaded(t, nxt))) return
        // Get the ending ready early: a player of its own, this song, paused near where the fade starts.
        if (CrossfadeRules.getReady(position, fadeAt, tail != null)) {
            val uri = whole ?: p.currentUri ?: return
            runCatching {
                val x = p.tail(uri, (fadeAt * 1000).toLong()) ?: return
                tail = x; tailFor = t.id
            }
            return
        }
        val x = tail ?: return
        if (position < fadeAt) return
        if (x.state != Engine.READY) {   // not ready in time: no crossfade this once, just the usual change
            if (position > duration - 1) dropTail()
            return
        }
        // Take over: the second player plays on from this moment, at this volume; once it's really playing, this one
        // moves on to the next song (coming up from quiet), and the ending fades out over the same seconds.
        fadingId = t.id
        val from = p.volume.coerceAtLeast(0.05f)
        val left = maxOf(1.0, minOf(n, duration - position))
        x.seekTo(p.positionMs + 40)
        // Silent until it's really playing, then the two swap in one go: before, both played the ending at full
        // volume for the moment the second took to start, a doubled (6 dB louder) blip at the start of every crossfade.
        x.volume = 0f
        x.onceSounding {
            tailSounded = x
            if (fadingId != t.id || current()?.id != t.id) { runCatching { x.release() }; return@onceSounding }
            Music.scope.launch {
                // Its sound takes a moment to reach the speakers after it says it's playing: wait for that, then hand
                // over gently, this one going down as the second comes up (an equal-power blend over a third of a
                // second), so there's never a moment of silence (the old instant swap left a short cut) nor both at once.
                delay(200)
                if (fadingId != t.id || current()?.id != t.id) { runCatching { x.release() }; return@launch }
                // It started a moment after it was told to, so it's behind the song as you hear it: handing over then
                // played the last half second or so again (a word heard twice before the fade). Line it up first, still
                // silent; if it can't be lined up, no crossfade this once: the song ends as usual, nothing repeated.
                if (!alignTail(x, t.id)) { fadeNote = " (after a crossfade that couldn't be lined up)"; runCatching { x.release() }; return@launch }
                if (fadingId != t.id || current()?.id != t.id) { runCatching { x.release() }; return@launch }
                val swap = 7
                for (k in 1..swap) {
                    delay(45)
                    val a = (Math.PI / 2 * k / swap)
                    x.volume = from * kotlin.math.sin(a).toFloat()
                    Music.player?.volume = from * kotlin.math.cos(a).toFloat()
                }
                x.volume = from
                Music.player?.volume = 0f   // the second player has it now
                fadeIn = -1.0   // the next song comes in silent; this fade brings it up, in step with the ending
                crossTo = upNext()?.id
                fadingOut = x
                val mark = System.currentTimeMillis()
                endHow = if (blend) "gapless crossfade" else "crossfade"
                if (blend) resumeAt = nextLeadS()   // (the next song from its first sound)
                trackEnded()
                // The ending plays on at full until the next song is really sounding (it takes a moment to load): before,
                // the ending began fading at once while the next only came up once it had loaded, so for that moment
                // both were low, a dip that sounded like a cut.
                val nextId = current()?.id
                var waited = 0
                while (fadingOut === x && current()?.id == nextId && waited < 4000 && !(loadedFor == nextId && Music.player?.isPlaying == true)) { delay(20); waited += 20 }
                if (current()?.id != nextId) fadingOut = null   // skipped meanwhile: the ending stops now
                val left2 = (if (x.durationMs > 0) (x.durationMs - x.positionMs) / 1000.0 else left - (System.currentTimeMillis() - mark) / 1000.0)
                val rest = maxOf(0.6, minOf(n, left2 - 0.1))
                val steps = (rest * 25).toInt().coerceAtLeast(1)
                for (k in 1..steps) {
                    delay(40)
                    if (fadingOut !== x || current()?.id != nextId) break   // stopped (the DJ began talking, or you skipped)
                    val a = Math.PI / 2 * k / steps
                    x.volume = from * kotlin.math.cos(a).toFloat()                    // an equal-power crossfade: as this goes down…
                    if (loadedFor == nextId) Music.player?.volume = kotlin.math.sin(a).toFloat()   // …the next comes up, together
                }
                if (loadedFor == nextId && current()?.id == nextId) Music.player?.volume = 1f
                if (fadingOut === x) fadingOut = null
                runCatching { x.release() }
            }
        }
        x.play()
        tail = null; tailFor = null
        Music.scope.launch {   // if it never got going, move on anyway
            delay(1800)
            if (fadingId == t.id && current()?.id == t.id && tailSounded !== x) { fadeIn = 0.0; runCatching { x.release() }; endHow = "a crossfade whose second player never got going"; trackEnded() }
        }
    }

    /** Puts crossfade's second player (silent) at exactly the place the song is sounding now, so the handover repeats
     *  nothing: it measures how far behind (or ahead) it is, seeks it that far on plus the moment a seek takes, and
     *  measures again, until they're within a few hundredths of a second. false if it can't (the song moved on). */
    private suspend fun alignTail(x: Engine, id: String): Boolean {
        var est = -1L   // how long a seek holds it up, learned from each try
        repeat(6) {
            val d = tailLag(x, id) ?: return false
            if (kotlin.math.abs(d) <= 40) return true
            if (est < 0) est = d.coerceIn(0L, 1500L) else est = (est + d).coerceIn(0L, 1500L)
            val p = Music.player ?: return false
            if (p.durationMs > 0 && p.positionMs + est > p.durationMs - 1500) return false   // too near the end now
            x.seekTo(p.positionMs + est)
        }
        return (tailLag(x, id) ?: return false).let { kotlin.math.abs(it) <= 40 }
    }

    /** How far the second player is behind the song as it sounds (ms; less than 0: ahead), once it's really moving. */
    private suspend fun tailLag(x: Engine, id: String): Long? {
        var waited = 0
        while (true) {
            if (fadingId != id || current()?.id != id) return null
            val a = x.positionMs
            delay(150); waited += 150
            val b = x.positionMs
            if (x.isPlaying && b - a in 90L..260L) break
            if (waited > 2500) return null
        }
        val p = Music.player ?: return null
        if (!p.isPlaying) return null
        val ds = (1..5).map { delay(20); p.positionMs - x.positionMs }.sorted()
        return ds[2]
    }

    // ---- (8.4.13, the owner's) gapless ----
    // Settings › Playback › Between songs › Gapless. Normally the next song is loaded once this one has ended, a moment's
    // gap. Gapless: a few seconds before the end the next song is got ready in a second player, paused at its start;
    // the end is watched closely, and the moment this song's last sound is out the second player starts. Then the main
    // player loads that song too, silent, lines itself up with it and takes over (the same sound, so nothing is heard),
    // and the second player goes. Only songs that can be opened twice (files, downloads, streamed songs fetched whole).
    private var gapNext: Engine? = null     // the next song, ready and paused at its start
    private var gapFor: String? = null      // …while this song plays
    private var gapNextId: String? = null
    private var gapUri: Pair<String, String>? = null   // the next song's address (its id, the address), looked up once
    private var gapAsked: String? = null
    private var gapping: String? = null     // the song whose end gapless is seeing to
    private var gapEnded = false            // …and the player has said it's over (gapless goes on from there)

    private fun dropGap() {
        gapNext?.let { runCatching { it.release() } }
        gapNext = null; gapFor = null; gapNextId = null
    }

    private fun maybeGapless(p: Engine) {
        val t = current()
        // (8.4.19, the owner's) Smart transitions: two songs of one album change the Normal way with Gapless too (as they
        // do with Crossfade and Gapless crossfade), nothing cut between them: the album's own transition is kept
        val nx = upNext()
        val albumFlows = t != null && nx != null && nx.id != t.id && Prefs.on(Prefs.SMART_TRANSITIONS) && Music.sameAlbum(t, nx)
        if (t == null || albumFlows || GaplessRules.unavailable(Prefs.on(Prefs.GAPLESS), Prefs.on(Prefs.CROSSFADE), Music.bitPerfectNow(), repeat == "one", Remote.active, Music.cast != null, djSide.musicDucked)) {
            if (gapping == null) dropGap()
            unqueue(p)
            return
        }
        if (gapping != null) return
        trimWatch(p, t)
        if (nativeNo !== p && gapNative(p, t)) return
        val nxt = upNext()
        if (gapFor != null && (gapFor != t.id || gapNextId != nxt?.id)) dropGap()   // skipped, or the queue changed
        if (nxt == null || nxt.id == t.id || djSide.talksBefore(t, nxt) || duration < GaplessRules.MIN_S) return
        val left = duration - position
        if (left > GaplessRules.READY_S) return
        if (gapNext == null) {
            val uri = gapUri?.takeIf { it.first == nxt.id }?.second
            if (uri == null) {
                if (gapAsked != nxt.id) {
                    gapAsked = nxt.id
                    Music.bg({
                        val n = Music.localOf(nxt)
                        GaplessRules.usable(if (n.isFile) n.file?.takeIf { Music.fileHere(n) } else Music.lib.items[n.id]?.file ?: Music.dl.fetchedFile(n.id))
                    }) { got, _ -> if (got != null) gapUri = nxt.id to got }
                }
                return
            }
            if (left <= GaplessRules.WATCH_S) return   // too late to get it ready: the usual change this once
            runCatching { p.tail(uri, 0)?.let { gapNext = it; gapFor = t.id; gapNextId = nxt.id } }
            return
        }
        val x = gapNext ?: return
        if (left > GaplessRules.WATCH_S || x.state != Engine.READY) return
        gapping = t.id; gapEnded = false
        gapNext = null; gapFor = null; gapNextId = null
        Music.scope.launch {
            try { gapHandOver(x, t, nxt) }
            finally {
                runCatching { x.release() }
                if (gapping == t.id) {
                    gapping = null
                    // the player said it was over, but gapless couldn't go on: the usual change, so the music never stops
                    if (gapEnded && current()?.id == t.id) { gapEnded = false; endHow = "the player said ENDED"; trackEnded() }
                }
                gapEnded = false
            }
        }
    }

    // ---- (8.4.16, the owner's: "gapless is still not working") the player's own gapless ----
    // The second player started at the very end of the song (above) missed its moment as often as not. Now the next
    // song is put in line inside the player itself (ExoPlayer's playlist on the phone, mpv's on the PC), which goes from
    // the last sample of one song to the first of the next with nothing between, as an album is meant to play. When
    // it has moved on, the app moves on with it, without loading the song again. (A player that can't: the old way.)
    private var nativeFor: String? = null     // the song playing, whose next is in line in the player
    private var nativeNext: String? = null    // …and that next song
    private var nativeLoaded: String? = null  // the song the player moved on to by itself: already playing, not loaded again
    private var nativeNo: Engine? = null      // a player that can't put a song in line

    private fun unqueue(p: Engine) {
        if (nativeFor == null) return
        nativeFor = null; nativeNext = null
        runCatching { p.queueNext(null); p.onQueuedStarted(null) }
    }

    /** Puts the next song in line in the player near the end of this one (and takes it out again when you skip or the
     *  queue changes). false: the player can't, so gapless goes the old way. */
    private fun gapNative(p: Engine, t: Track): Boolean {
        val nxt = upNext()
        if (nativeFor != null && (nativeFor != t.id || nativeNext != nxt?.id)) unqueue(p)   // skipped, or the queue changed
        if (nativeFor != null) return true
        if (nxt == null || nxt.id == t.id || djSide.talksBefore(t, nxt) || duration < GaplessRules.MIN_S) return true
        // (8.4.17) "the end" is where this song's sound ends, when the silence after it is cut
        val endAt = cutPoint(t) ?: duration
        if (endAt - position > GaplessRules.READY_S) return true
        val uri = gapUri?.takeIf { it.first == nxt.id }?.second
        if (uri == null) {
            if (gapAsked != nxt.id) {
                gapAsked = nxt.id
                Music.bg({ gapPathOf(nxt) }) { got, _ -> if (got != null) gapUri = nxt.id to got }
            }
            return true
        }
        // (8.4.17) the next song starts past the silence at its start: waited for while there's time to find it
        val ends = endsOf(uri)
        if (ends == null && endAt - position > 3.0) return true
        val from = GapTrimRules.startMs(ends?.lead)
        val art = runCatching { Music.nowArt(nxt) }.getOrNull()
        // (9.1.11) listened for before it's put in line: a player that moved on right between the two wasn't heard, and
        // the app stayed on the song before
        val was = t.id; val nextId = nxt.id
        nativeFor = was; nativeNext = nextId
        p.onQueuedStarted { queuedStarted(was, nextId) }
        if (!runCatching { p.queueNext(PlayItem(uri, nxt.id, null, nxt.title, nxt.artist, nxt.album, art), from) }.getOrDefault(false)) {
            nativeFor = null; nativeNext = null
            runCatching { p.onQueuedStarted(null) }
            nativeNo = p; return false
        }
        if (from > 0) step("gapless: “${nxt.title.take(30)}” starts ${"%.2f".format(java.util.Locale.ROOT, from / 1000.0)} s in, past the silence at its start")
        step("gapless: “${nxt.title.take(30)}” in line in the player")
        return true
    }

    // ---- (8.4.17, the owner's: "it should be detecting silence in songs and cutting those seconds off… only when
    // gapless is on… to where there's truly no gap") gapless's silence cut ----
    // Many song files end with seconds of silence after the last note (and some start with a moment of it); the
    // player's own gapless played all of it. Now, with gapless on, the song's two ends are listened to as it starts
    // (AudioTools.silentEnds: only its first and last seconds, once per file), and the moment its last sound is out the
    // player goes straight to the next song in line, which starts at its first sound. The files aren't changed.
    private val gapEnds = java.util.concurrent.ConcurrentHashMap<String, GapTrimRules.Ends>()
    private val gapEndsAsked = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var gapCur: Pair<String, String?>? = null   // the song playing's file (its id, the file; null: none here)
    private var gapCurAsked: String? = null
    private var cutting: String? = null                 // the song whose end is being cut (watched to the moment)

    /** (blocking) The file of a song gapless can open: yours, a download, a streamed song fetched whole. */
    private fun gapPathOf(t: Track): String? {
        val n = Music.localOf(t)
        return GaplessRules.usable(if (n.isFile) n.file?.takeIf { Music.fileHere(n) } else Music.lib.items[n.id]?.file ?: Music.dl.fetchedFile(n.id))
    }

    /** What's silent at the two ends of the file at [path]; null: not known yet (it's listened to now, once). */
    private fun endsOf(path: String): GapTrimRules.Ends? {
        gapEnds[path]?.let { return it }
        if (gapEndsAsked.add(path)) Music.bg({ GapEnds.of(path) }) { got, _ ->
            if (gapEnds.size > 200) gapEnds.clear()
            gapEnds[path] = got ?: GapTrimRules.Ends(null, null)
            if (got != null && (got.lead != null || got.trail != null)) step("gapless: ${path.substringAfterLast('/').substringAfterLast('\\').take(40)}: ${GapTrimRules.note(got)}")
        }
        return null
    }

    /** Where the song playing is left for the next, seconds: just after its last sound. null: it plays to its end. */
    private fun cutPoint(t: Track): Double? {
        val path = gapCur?.takeIf { it.first == t.id }?.second ?: return null
        return GapTrimRules.cutAt(duration, gapEnds[path])
    }

    /** Listens to the ends of the song playing and the next, and near the cut watches the song to the moment. */
    /** The song playing's two ends, listened to once (and the next song's, ahead). null: not known yet. */
    private fun warmEnds(t: Track): GapTrimRules.Ends? {
        val cur = gapCur?.takeIf { it.first == t.id }
        if (cur == null) {
            if (gapCurAsked != t.id) { gapCurAsked = t.id; Music.bg({ gapPathOf(t) }) { got, _ -> gapCur = t.id to got } }
            return null
        }
        val nxt = upNext()
        if (nxt != null && nxt.id != t.id) {
            val u = gapUri?.takeIf { it.first == nxt.id }?.second
            if (u != null) endsOf(u)
            else if (gapAsked != nxt.id) { gapAsked = nxt.id; Music.bg({ gapPathOf(nxt) }) { got, _ -> if (got != null) gapUri = nxt.id to got } }
        }
        return cur.second?.let { endsOf(it) }
    }

    /** Where the next song starts, seconds: past the silence at its start (0: none, or not known). */
    private fun nextLeadS(): Double = upNext()?.let { n -> gapUri?.takeIf { it.first == n.id }?.second }
        ?.let { GapTrimRules.startMs(gapEnds[it]?.lead) / 1000.0 } ?: 0.0

    private fun trimWatch(p: Engine, t: Track) {
        warmEnds(t) ?: return
        val nxt = upNext()
        val cut = cutPoint(t) ?: return
        if (cutting == t.id && position < cut - GapTrimRules.WATCH_S - 3) cutting = null   // (the song again, from its start)
        if (cutting == t.id || nxt == null || nxt.id == t.id) return
        if (cut - position > GapTrimRules.WATCH_S || position > cut + 1.0) return
        cutting = t.id
        Music.scope.launch {
            var done = false
            try {
                while (true) {
                    if (Music.player !== p || current()?.id != t.id) return@launch
                    if (!p.playWhenReady) { kotlinx.coroutines.delay(100); continue }
                    val left = Math.round(cut * 1000) - p.positionMs
                    if (left > (GapTrimRules.WATCH_S + 1.0) * 1000) return@launch   // gone back in the song: watched again later
                    if (left <= GaplessRules.LEAD_MS) break
                    kotlinx.coroutines.delay((left - GaplessRules.LEAD_MS).coerceIn(5L, 20L))
                }
                done = true
                step("gapless: ${"%.1f".format(java.util.Locale.ROOT, duration - cut)} s of silence at the end of “${t.title.take(30)}” skipped")
                if (nativeFor == t.id && runCatching { p.skipToQueued() }.getOrDefault(false)) return@launch   // the player goes on: queuedStarted
                if (current()?.id == t.id) { endHow = "gapless: the silence at its end skipped"; trackEnded() }
            } finally { if (!done && cutting == t.id) cutting = null }
        }
    }

    /** The player went on by itself to the song in line: the app moves on with it (counted, shown, the DJ told), and the
     *  song isn't loaded again ([play] sees [nativeLoaded]). */
    private fun queuedStarted(was: String, nextId: String) {
        if (nativeFor != was) return
        nativeFor = null; nativeNext = null
        Music.player?.onQueuedStarted(null)
        if (current()?.id != was) return
        nativeLoaded = nextId
        endHow = "gapless (the player's own)"
        trackEnded()
        // (moved on to another song than the one in line, after all: that one is loaded as usual, over it)
        if (current()?.id != nextId) nativeLoaded = null
    }

    /** The speed the song playing goes at (its own playback speed, 1 normally). */
    private fun speedNow(): Float = runCatching { current()?.let { Music.playbackOf(it).first } }.getOrNull() ?: 1f

    private suspend fun gapHandOver(x: Engine, t: Track, nxt: Track) {
        // 1. The very end of this song, watched closely (the time since the player last said where it is counted on)
        var lastPos = -1L; var lastAt = 0L
        while (true) {
            val p = Music.player ?: return
            if (gapping != t.id || current()?.id != t.id) return   // skipped, or the song changed another way: as usual
            if (!p.playWhenReady) { delay(100); lastPos = -1L; continue }   // paused near the end: it waits
            val pos = p.positionMs; val nowMs = System.currentTimeMillis()
            if (pos != lastPos) { lastPos = pos; lastAt = nowMs }
            val remain = if (p.durationMs > 0) GaplessRules.remainNow(p.durationMs, lastPos, nowMs - lastAt, speedNow()) else Long.MAX_VALUE
            if (GaplessRules.startNext(remain, gapEnded || p.audioEnded || p.state == Engine.ENDED)) break
            if (p.durationMs > 0 && p.durationMs - pos > (GaplessRules.WATCH_S * 2000).toLong()) return   // you went back in the song
            delay(if (remain > 400) 40 else 4)
        }
        gapEnded = false
        // 2. The next song sounds at once from the second player; the main one moves on to it, silent
        x.volume = 1f
        x.play()
        crossTo = nxt.id
        fadeIn = -1.0
        resumeAt = 0.4   // where the main player starts it (lined up exactly below)
        endHow = "gapless"
        trackEnded()
        fun pausedNow() = Music.player?.playWhenReady == false
        var waited = 0
        while (current()?.id == nxt.id && !(loadedFor == nxt.id && Music.player?.isPlaying == true) && waited < 5000 && !pausedNow()) { delay(20); waited += 20 }
        val p = Music.player
        if (p == null || current()?.id != nxt.id) return
        // 3. Line the main player up with the second, still silent, then hand over in a third of a second
        val lined = !pausedNow() && waited < 5000 && lineUp(p, x, nxt.id)
        if (!lined || pausedNow()) {   // couldn't (or you paused): the main one goes on from where the second got to
            runCatching { x.pause() }
            if (x.positionMs > 0) p.seekTo(x.positionMs)
            p.volume = 1f
            return
        }
        val swap = 7
        for (k in 1..swap) {
            delay(45)
            val a = Math.PI / 2 * k / swap
            p.volume = kotlin.math.sin(a).toFloat()
            x.volume = kotlin.math.cos(a).toFloat()
        }
        p.volume = 1f
    }

    /** Seeks the main player to where the second is sounding, until they're within a few hundredths of a second. */
    private suspend fun lineUp(p: Engine, x: Engine, id: String): Boolean {
        var est = -1L
        repeat(6) {
            val d = mainLag(p, x, id) ?: return false
            if (kotlin.math.abs(d) <= 40) return true
            est = if (est < 0) d.coerceIn(0L, 1500L) else (est + d).coerceIn(0L, 1500L)
            p.seekTo(x.positionMs + est)
        }
        return (mainLag(p, x, id) ?: return false).let { kotlin.math.abs(it) <= 40 }
    }

    /** How far the main player is behind the second (ms; less than 0: ahead), once it's really moving. */
    private suspend fun mainLag(p: Engine, x: Engine, id: String): Long? {
        var waited = 0
        while (true) {
            if (current()?.id != id || Music.player !== p || !p.playWhenReady) return null
            val a = p.positionMs
            delay(150); waited += 150
            val b = p.positionMs
            if (p.isPlaying && b - a in 90L..260L) break
            if (waited > 2500) return null
        }
        if (!x.isPlaying) return null
        val ds = (1..5).map { delay(20); x.positionMs - p.positionMs }.sorted()
        return ds[2]
    }
}

/** (8.4.17) How gapless's silence cut listens to a song's two ends (the tests put their own in). */
object GapEnds {
    @Volatile var of: (String) -> GapTrimRules.Ends = { AudioTools.silentEnds(it) }
}
