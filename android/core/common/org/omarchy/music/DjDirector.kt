package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The DJ's own part (docs/rebuild/RADON_REBUILD_PLAN.md, Phase 8): starting and stopping it, its sets one after
 *  another, the sets made ahead, its lines and its voice over the music. Taken out of [Music] piece by piece with
 *  nothing behaving differently; [Music] keeps every name the rest of the app uses and hands on to here. What a set
 *  is made of (the kinds, their rules, the lines' words) is [Dj]'s and the shared code's.
 *
 *  It reaches playback only through [PlaybackCore], and playback knows of it only [PlaybackCore.DjSide]. Of [Music]
 *  it asks the app's own things: your music, the settings, the player (its volume, turned down under the voice),
 *  notes to you.
 *
 *  Everything here runs on the app's main thread, as [Music] does. */
object DjDirector {
    // ---- what the screens show (Compose state, so a change redraws) ----
    var dj by mutableStateOf(Dj.State())          // the DJ: on, its sets' kinds and lines, the one shown
    var djBusy by mutableStateOf<String?>(null)   // the DJ picking a set: what it's doing
    var djNew by mutableStateOf(true)             // the DJ brings new songs too, or only yours

    /** Only my songs (off), or new ones too (on): the DJ starts again with it. */
    fun chooseDjNew(on: Boolean) {
        djNew = on; Dj.withNew = on; saveState()
        if (dj.on) djStart() else dj = dj.copy(from = DJ_LIBRARY)
    }

    /** Which songs a set may have when it's queued: with new music off, only yours (a file, or a download); else any.
     *  Set building uses the same rule (Dj.playable), before the line is written, so the DJ never names a song the
     *  queue then leaves out. */
    private fun queueable(t: Track) = djNew || t.isFile || lib.has(t.id) || StreamLibrary.inLibrary(t)   // (8.4.27) Only my library: streamed songs in it too
    init { Dj.playable = { queueable(it) } }

    // ---- what it asks of the app ([Music]) ----
    private val lists get() = Music.lists
    private val local get() = Music.local
    private val lib get() = Music.lib
    private fun mySongs() = Music.mySongs()
    private fun librarySongs() = Music.librarySongs()
    private fun localsOf(tracks: List<Track>) = Music.localsOf(tracks)
    private fun saveState() = Music.saveState()
    private val scope get() = Music.scope
    private val player get() = Music.player
    private val cast get() = Music.cast
    private fun bitPerfectNow() = Music.bitPerfectNow() && !Voice.outputLent
    private fun toast(text: String) = Music.toast(text)
    private fun <T> bg(work: () -> T, done: (T?, Throwable?) -> Unit = { _, _ -> }) = Music.bg(work, done)

    // ---- what it asks of playback ([PlaybackCore]) ----
    private var queue: List<Track> get() = PlaybackCore.queue; set(v) { PlaybackCore.queue = v }
    private var index: Int get() = PlaybackCore.index; set(v) { PlaybackCore.index = v }
    private fun current() = PlaybackCore.current()
    private var repeat: String get() = PlaybackCore.repeat; set(v) { PlaybackCore.repeat = v }
    private var radioFrom: String? get() = PlaybackCore.radioFrom; set(v) { PlaybackCore.radioFrom = v }
    private var context: Int get() = PlaybackCore.context; set(v) { PlaybackCore.context = v }
    private fun playFrom(tracks: List<Track>, i: Int, radio: Boolean) = PlaybackCore.playFrom(tracks, i, radio)
    private fun loadCurrent() = PlaybackCore.loadCurrent()
    private fun afterQueueChange() = PlaybackCore.afterQueueChange()
    private fun doneAdvancing() = PlaybackCore.doneAdvancing()
    private fun next() = PlaybackCore.next()
    private var advancing: Boolean get() = PlaybackCore.advancing; set(v) { PlaybackCore.advancing = v }
    private val loadedFor get() = PlaybackCore.loadedFor
    private val streaming get() = PlaybackCore.streaming
    private fun step(what: String) = PlaybackCore.step(what)

    // ---- what it shows, and what it plays from ----
    /** What the DJ screen shows: the phone's DJ, or the desktop's while it's the remote. */
    fun shownDj(): Dj.Shown {
        if (Remote.active) return Remote.status.dj
        val shown = dj.sets[dj.shown].takeIf { dj.on }
        return Dj.Shown(dj.on, djBusy ?: "", shown?.kind ?: "", shown?.line ?: "", dj.sets.mapValues { it.value.kind }, djFromName(dj.from), shown?.fact ?: "")
    }

    /** What the DJ plays from, as [Dj.From] keeps it: (name, songs), or null if it's gone. */
    fun djSource(f: Dj.From?): Pair<String, List<Track>>? = when (f?.kind) {
        "library" -> LIBRARY to librarySongs()
        "playlist" -> lists.get(f.id)?.let { it.name to it.tracks }
        "folder" -> djFromName(f) to mySongs().filter { (local.paths[it.file] ?: "").startsWith(f.path) }
        "mine" -> "your music" to mySongs()
        "songs" -> djFromName(f) to f.songs
        else -> null
    }

    fun djFromName(f: Dj.From?): String = when (f?.kind) {
        null, "all" -> ""
        "library" -> LIBRARY
        "playlist" -> lists.get(f.id)?.name ?: "a playlist that's gone"
        "folder" -> f.path.trimEnd('/').substringAfterLast('/').ifEmpty { f.path }
        "mine" -> "your music"
        else -> f.name.ifEmpty { "these songs" }
    }

    /** What the DJ always plays from: every song of yours, in one group (see [librarySongs]). */
    val DJ_LIBRARY = Dj.From("library")
    private const val LIBRARY = "your library"

    // ---- starting and stopping ----
    /** The DJ playing from your library (after a restart, say). */
    private fun djReady() {
        if (Dj.scope != null) return
        djLibrary()?.takeIf { it.second.isNotEmpty() }?.let { Dj.playFrom(it.first, it.second, whole = true) }
    }

    /** What the DJ plays from: your library. With Only my songs, only the songs you have yourself (no streams), from
     *  the start: before, a set was made from them all, its line written, and the streams only then left out (djTag),
     *  so the DJ could name a song that wasn't in its set. */
    private fun djLibrary(): Pair<String, List<Track>>? = djSource(DJ_LIBRARY)?.let { (name, songs) ->
        name to if (djNew) songs else songs.filter { queueable(it) } }

    private fun coming() = queue.drop(maxOf(0, index)).map { songKey(it) }.toSet()

    /** Whether a set not yet queued has a song that mustn't come again now: one the DJ played lately, one still to come
     *  in the queue, or one in another set made ahead (apart from itself). Asked each time such a set is about to be
     *  kept or used: it was picked against the queue as it was then (a set queued, a song added, Switch it up, an
     *  ask since). Either of a song's two keys counts, as in the DJ's memory. */
    private fun clashes(set: Dj.Built): Boolean = Dj.anyUsed(set.songs,
        Dj.keysOf(queue.drop(maxOf(0, index))) + Dj.keysOf(djSpares.filter { it.id != set.id }.flatMap { it.songs }))
    /** Sets kept though they clash (a library too small to do better): not asked again. */
    private val djForced = HashSet<Long>()

    /** Start the DJ: a first set of what you've had on repeat (or whatever it can make). from: what it
     *  plays from; Dj.From("all") for everything; null for what it played from last. */
    fun djStart(from: Dj.From? = null, afterSong: Boolean = false) {
        if (Remote.active) { Remote.djStart(from); return }
        if (djBusy != null) return
        if (repeat == "all") { repeat = "off"; saveState() }   // the DJ goes on to its next set (Repeat one still works)
        Dj.withNew = djNew
        // (8.4) the microphone ready for answers (the phone, started now while you're tapping in the app; Linux: the model)
        if (djVoice && djAnswer) runCatching { Voice.keepListening(true) }
        // Always your whole library, as one group of songs (whatever it was asked to play from before)
        val src = DJ_LIBRARY
        run {
            val got = djLibrary()
            if (got == null || got.second.isEmpty()) {
                toast("There are no songs in your library for the DJ to play")
                return
            }
            Dj.playFrom(got.first, got.second, whole = true)
        }
        // Made ahead (djWarm): the first set at once, its line made too
        // (and none of its songs played since it was made: a run started by asking, or one begun as it was being made)
        djFirst?.takeIf { it.src == src && it.withNew == djNew && now() - it.at < FIRST_FRESH && !Dj.stale(it.set) &&
                (it.played == Dj.playedTimes || !clashes(it.set)) }?.let { w ->
            djFirst = null
            djBegin(w.set, src, afterSong)
            return
        }
        djBusy = Dj.scope?.let { "Picking your first set from ${it.first}…" } ?: "Picking your first set…"
        bg({ Dj.build(first = true) }) { res, err ->
            djBusy = null
            if (res == null) {
                toast(if (err == null) "The DJ couldn't find songs yet. Play a few, or connect Last.fm." else "The DJ couldn't start: ${err.message?.take(100)}")
                return@bg
            }
            djBegin(res, src, afterSong)
        }
    }

    /** afterSong (8.4.33, hands-free "Hey DJ, start the DJ"): the song that's on (and any you queued) play out first. */
    private fun djBegin(res: Dj.Built, src: Dj.From?, afterSong: Boolean = false) {
        Prefs.setText(DJ_USED, (System.currentTimeMillis() / 1000).toString())
        // A new run of the DJ, its sets numbered from one again: what it said in the middle of the last run's sets is
        // forgotten (kept, set 1, 2, 3… of every later run never got a remark: on the phone, where the app lives for
        // days, the early sets of each session went silent)
        djCommented.clear(); djComments.clear()
        dj = Dj.State(from = src)
        offByYou(false)
        val cur = current()
        if (afterSong && cur != null && !PlaybackCore.ended) {
            val keep = queue.take(index + 1) + queue.drop(index + 1).filter { it.queued }
            queue = keep + djTag(res, after = keep.last())
            dj = dj.copy(on = true)
            afterQueueChange()
        } else {
            playFrom(djTag(res), 0, radio = false)
            dj = dj.copy(on = true)
            djAnnounce(current())
        }
        // Its next set behind it at once (its first song loaded before the DJ was on, so it didn't ask): the set made
        // ahead, queued the moment it is there. (Both were picked at the same moment before, neither knowing the
        // other's songs: the second and third sets could share songs, or be of one kind.)
        djBehind = true
        djMakeSpare()
        if (djBehind && (djSpares.isNotEmpty() || !djSpareBusy)) { djBehind = false; djMore() }   // (one ready already, or none being made)
    }
    private var djBehind = false
    private var spareRetries = 0

    /** (8.4.33) The DJ stopped by you (Stop the DJ, or other songs picked), as against off by something else. */
    private const val OFF_BY_YOU = "dj_off_by_you"
    private fun offByYou(on: Boolean) { val v = if (on) "yes" else "no"; if (Prefs.text(OFF_BY_YOU) != v) Prefs.setText(OFF_BY_YOU, v) }

    fun djStop() {
        if (Remote.active) { Remote.cmd("dj", "do" to "stop"); return }
        step("the DJ stopped: Stop the DJ"); offByYou(true)
        dj = dj.copy(on = false)
        djMicSync()
        djSpares.forEach { Dj.discard(it.id) }   // never played: their kinds and facts keep their turn
        djSpares.clear(); djSpareJob++; djSpareBusy = false; djBehind = false; moreRetries = 0; spareRetries = 0; djForced.clear()
        scope.launch(Dispatchers.Main) { delay(3000); runCatching { if (djScreen) djWarm() } }   // ready for next time (with its screen still open)
        saveState()
    }

    /** The set's songs marked as set n of the DJ's (n: the next number), with its line. */
    private fun djTag(made: Dj.Built, after: Track? = null): List<Track> {
        // Made ahead, maybe in another part of the day: its hello is for now. Queued behind a song (after): the thread
        // from that song to its first one, when their tags share one (the same artist, genre or decade).
        val fresh = Dj.asOfNow(made)
        val b = Dj.bridged(fresh, after)
        val n = (dj.sets.keys.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0) + 1
        var sets = dj.sets + (n.toString() to Dj.Info(b.kind, b.line, b.fact, b.detail, b.line.removeSuffix(fresh.line)))
        if (sets.size > 30) sets = sets - sets.keys.minBy { it.toInt() }
        dj = dj.copy(sets = sets, said = dj.said.filterTo(HashSet()) { it in sets })
        val songs = localsOf(b.songs)   // your own copies (Dj.build has found them already: this is quick)
            // Only my songs: never a stream, whatever the set found (Dj.build has kept them out already, see queueable)
            .filter { queueable(it) }
            // (two songs of the set that are one copy of yours, a stream and your file of it: once)
            .distinctBy { it.id }.let(StreamLibraryRules::once)
        Dj.played(b.songs + songs)   // none again for the next 300 songs
        Dj.commit(b.id)   // it's played: its kind has had its turn, its fact is told (held till now, see Dj.Hold)
        Dj.queuedAs(b.id, n)
        return songs.map { it.copy(dj = n) }
    }

    // ---- the first set, made ahead ----
    /** The DJ's first set, made ahead while it's off (with its line), so tapping DJ starts it at once. */
    private class Warm(val src: Dj.From?, val withNew: Boolean, val set: Dj.Built, val at: Double, val played: Int)   // played: Dj.playedTimes when it was made
    private var djFirst: Warm? = null
    /** (the tests) Whether a first set is made ahead and waiting. */
    val firstReady: Boolean get() = djFirst != null
    private var djWarming = false
    private const val FIRST_FRESH = 30 * 60.0   // a first set made ahead is good for half an hour

    /** Whether the first set is made ahead at all: off in the tests but the one about it (made ahead three seconds after
     *  any stop, it put your whole library in place of the songs another test had given the DJ: a mood set then found
     *  none of its songs, and that test failed now and then). */
    @Volatile var warmAhead = true
    /** When the DJ was last started (this device's own): the first set is only made ahead, every ten minutes the app is
     *  open, for someone who uses the DJ. It was made (radio look-ups, the voice's line and all) for everyone. */
    private const val DJ_USED = "sync_dj_used_at"
    private fun usedLately() = (System.currentTimeMillis() / 1000 - (Prefs.text(DJ_USED).toLongOrNull() ?: 0L)) < 21 * 86_400L

    /** (the tests) What the last try at making the first set ahead did. */
    @Volatile var warmNote = "not tried"
    /** (9.0, the owner's) The DJ's screen is open: only then is the first set made ahead (opening it makes one at once). */
    @Volatile var djScreen = false
        private set
    fun djScreenShown(shown: Boolean) {
        djScreen = shown
        if (shown) runCatching { djWarm() }
    }
    /** Make the first set ahead (when the DJ is off and there's none fresh): from where it played from last. */
    fun djWarm() {
        if (!warmAhead || !usedLately()) { warmNote = "off (made ahead $warmAhead, DJ used lately ${usedLately()})"; return }
        if (dj.on || Remote.active || djBusy != null || djWarming) { warmNote = "busy (on ${dj.on}, remote ${Remote.active}, ${djBusy}, warming $djWarming)"; return }
        if (djFirst?.let { now() - it.at < FIRST_FRESH - 120 && it.withNew == djNew } == true) { warmNote = "one fresh already"; return }
        val src = DJ_LIBRARY
        val withNew = djNew
        runCatching {
            Dj.withNew = withNew
            val got = djLibrary() ?: run { warmNote = "no library"; return }
            if (got.second.isEmpty()) { warmNote = "an empty library"; return }
            Dj.playFrom(got.first, got.second, whole = true)
        }.onFailure { warmNote = "failed: $it"; return }
        djWarming = true; warmNote = "building"
        bg({ Dj.build(first = true) }) { res, _ ->
            djWarming = false
            warmNote = if (res == null) "built nothing" else if (dj.on) "built, but the DJ was on" else "made"
            if (res == null || dj.on) { res?.let { Dj.discard(it.id) }; return@bg }
            djFirst?.let { Dj.discard(it.set.id) }   // the one it takes the place of was never played
            djFirst = Warm(src, withNew, res, now(), Dj.playedTimes)
            djPrepareLine(res)
        }
    }

    // ---- the next set, and switching ----
    /** You skipped (or a song ended) at the end of the DJ's queue while its next set was still being picked: it
     *  goes on to that set as soon as it's ready (never to ∞'s radio, which isn't the DJ's). */
    private var djWaiting = false

    /** The DJ's next set after the queue: as a set begins that is the last one queued (so it's there long before you
     *  could skip to it), and when you skip past the end. A set made ahead is queued at once; you waiting at the end
     *  (djWaiting) take one even while another set is being picked, and even one made in another part of the day (its
     *  hello is made for now), rather than wait half a minute with the old song playing on. */
    private fun djMore() {
        if (djMoreBusy && !djWaiting) return
        djReady()
        // A set made ahead: queued at once (its line is made already)
        if (dj.on) djSpare(urgent = djWaiting)?.let { spare ->
            djSpares.remove(spare)
            val wait = djWaiting; djWaiting = false
            if (wait && djBusy == WAITING) djBusy = null
            val songs = djTag(spare, queue.lastOrNull())
            queue = queue + songs
            afterQueueChange()
            djPrepare(songs)   // its line as it'll be said now (a thread from the song before may have been added)
            djFillSpares()
            if (wait && songs.isNotEmpty() && index + 1 < queue.size) { index++; loadCurrent() }
            return
        }
        // You're waiting and none is ready: the set being picked, or the next one made ahead, goes on the moment it's
        // there (and the DJ's screen says it's picking)
        if (djWaiting && djBusy == null) djBusy = WAITING
        if (djMoreBusy) return
        // (picked quietly in the background: Switch it up and asking stay free meanwhile)
        djMoreBusy = true
        val ctxNow = context
        val avoid = djKind()
        val coming = coming() + djSpares.flatMap { b -> b.songs.map { songKey(it) } }
        bg({ Dj.build(avoid = avoid, coming = coming) }) { res, _ ->
            djMoreBusy = false
            if (djBusy == WAITING) djBusy = null
            val wait = djWaiting; djWaiting = false
            // Picked while another set was queued or made ahead (a skip to the next song as the DJ began): one that shares
            // songs with them isn't queued; picked again, twice at most
            if (res != null && ctxNow == context && dj.on && moreRetries < 2 && clashes(res)) {
                moreRetries++; Dj.discard(res.id); djWaiting = wait; djMore(); return@bg
            }
            moreRetries = 0
            if (res != null && ctxNow == context && dj.on) {
                val songs = djTag(res, queue.lastOrNull())
                queue = queue + songs
                afterQueueChange()
                djPrepare(songs)
                djFillSpares()
                if (wait && songs.isNotEmpty() && index + 1 < queue.size) { index++; loadCurrent() }   // on to it: the DJ introduces it
            } else if (wait && dj.on && djRetried < 2) {
                // Nothing came (a slow lookup, no network for a moment): try again rather than stop
                djRetried++
                djWaiting = true
                scope.launch(Dispatchers.Main) { delay(3000); if (djWaiting && dj.on) djMore() }
            } else if (wait) { djRetried = 0; doneAdvancing(); player?.pause(); toast("The DJ couldn't pick its next set. Tap Play to try again.") }
            if (res != null && !(ctxNow == context && dj.on)) Dj.discard(res.id)   // made, but not queued after all
            if (res != null) djRetried = 0
        }
    }
    private var djRetried = 0
    private var moreRetries = 0
    private var djMoreBusy by mutableStateOf(false)   // the next set being picked for the queue
    private const val WAITING = "Picking the next set…"

    private fun djKind() = dj.sets[current()?.dj.toString()]?.kind

    /** Now playing's ⏭ set button: on to the DJ's next set now (the first song of the next set queued; with none queued
     *  yet, a new one), skipping the rest of this one. The DJ introduces it as usual. */
    fun djNextSet() {
        if (Remote.active) { Remote.cmd("dj", "do" to "switch"); return }
        val now = current()?.dj ?: 0
        val at = (index + 1 until queue.size).firstOrNull { queue[it].dj > 0 && queue[it].dj != now }
        if (at == null) { djSwitch(); return }
        djHush()
        index = at
        loadCurrent()
    }

    /** (9.2.7, the owner's) DJ Coming Up's Skip to this set: on to that one now, past the rest of this set and any before it.
     *  One in the queue: from its first song. One made ahead: in place of the rest of this set, as Switch it up puts it; the
     *  others made ahead stay ready for after it.
     *  from: one of its songs that was tapped. The set begins there, as a queue does: the songs of it before that one are left
     *  out, those after it play, and the DJ says the set's line (without what it said of the ones left out). */
    fun djSkipTo(set: DjSetRules.Coming, from: Track? = null) {
        if (!dj.on || Remote.active) return
        if (set.n > 0) {
            val at = (index + 1 until queue.size).firstOrNull { queue[it].dj == set.n }
            if (at == null) { toast("That set isn't in the queue any more"); return }
            val start = if (from == null) at else (at until queue.size).firstOrNull { queue[it].dj == set.n && queue[it].id == from.id }
            if (start == null) { toast("That song isn't in the queue any more"); return }
            djHush()
            if (start > at) {
                val n = set.n.toString()
                val gone = queue.subList(at, start).filter { it.dj == set.n }
                val left = queue.drop(start).filter { it.dj == set.n }
                dj.sets[n]?.let { if (n !in dj.said) dj = dj.copy(sets = dj.sets + (n to Dj.startingAt(it, gone, left))) }
                queue = queue.filterIndexed { i, t -> i !in at until start || t.dj != set.n }
                index = start - gone.size
            } else index = at
            loadCurrent()
            return
        }
        val spare = djSpares.firstOrNull { it.id == set.made }
        val start = if (from == null) 0 else spare?.songs?.indexOfFirst { it.id == from.id } ?: -1
        if (spare == null || start < 0) { toast("That set isn't ready any more. Pick another."); return }
        if (djBusy == WAITING) djBusy = null
        djBusy?.let { toast("The DJ is busy: $it"); return }
        djSpares.remove(spare)
        djWaiting = false
        djHush()
        val left = spare.songs.drop(start)
        val said = Dj.startingAt(Dj.Info(spare.kind, spare.line, spare.fact, spare.detail), spare.songs.take(start), left)
        djSwitchTo(spare.copy(songs = left, line = said.line, fact = said.fact, opener = spare.opener.takeIf { said.line.startsWith(it) }.orEmpty()))
    }

    /** (8.4.34) What you type or say in the DJ tab's ask box: with the DJ on, its next set (after the song that's on);
     *  with it off, the DJ starts with it. */
    fun djAskBox(ask: String) {
        if (dj.on && !Remote.active) djSetAfter(null, ask) { res ->
            toast(if (res == null) "The DJ found nothing for “${ask.trim()}”. Try an artist, a genre, a decade or a vibe."
                  else if (VoiceCommands.playNow) "“${ask.trim()}”: playing now." else "“${ask.trim()}”: the DJ's next set, after this song.")
        } else djSwitch(ask)
    }

    /** Switch it up (or play what you asked for): a new set now, in place of the rest of this one. */
    fun djSwitch(ask: String? = null) {
        if (Remote.active) { if (ask != null) Remote.cmd("dj", "do" to "ask", "text" to ask) else Remote.cmd("dj", "do" to "switch"); return }
        if (djBusy != null) return
        if (!dj.on && ask == null) { djStart(); return }
        djReady()
        // Switch it up: the set made ahead, at once (its line made ahead too), when there is one
        if (ask == null) djSpare()?.let { spare ->
            djSpares.remove(spare)
            djWaiting = false
            djSwitchTo(spare)   // and the spares are made again (none of them repeats it)
            return
        }
        djBusy = if (ask != null) "Looking for ${ask.trim()}…" else "Switching it up…"
        val avoid = djKind()
        val coming = coming()
        bg({ if (ask != null) Dj.ask(ask) else Dj.build(avoid = avoid, coming = coming) }) { res, err ->
            djBusy = null
            djWaiting = false
            if (res == null) {
                toast(if (ask != null) "The DJ found nothing for “${ask.trim()}”. Try an artist, a genre, a decade or a vibe."
                      else "The DJ has nothing else right now" + (err?.let { ": ${it.message?.take(80)}" } ?: "."))
                return@bg
            }
            djSwitchTo(res)
        }
    }

    /** A new set now, in place of the rest of this one. */
    private fun djSwitchTo(res: Dj.Built) {
        if (!dj.on) dj = Dj.State(on = true, from = dj.from)
        offByYou(false)
        val queued = queue.drop(index + 1).filter { it.queued }
        val keep = if (current() != null) queue.take(index + 1) else emptyList()
        // (never the song playing or one you queued yourself, a second time: an ask can find those)
        val stays = Dj.keysOf(listOfNotNull(current()) + queued)
        val songs = djTag(res).filter { t -> TrackKey.of(t).let { it.song !in stays && it.stats !in stays } }
        djFirst?.let { Dj.discard(it.set.id); djFirst = null }   // a first set made ahead is from before this run
        queue = keep + queued + songs
        index = keep.size + queued.size
        radioFrom = null
        context++
        loadCurrent()
        djFillSpares()   // one more made ahead in place of this one (the others stay ready)
    }

    // ---- the sets made ahead ----
    /** Sets made ahead for Switch it up and the set button (each with its line made too), so switching is instant
     *  however fast you go: [SPARES] are kept ready, made one after another in the background and made again after
     *  each new set, so they never repeat what's coming. */
    private val djSpares = androidx.compose.runtime.mutableStateListOf<Dj.Built>()   // (state: DJ Coming Up shows them)

    /** (9.2.5, the owner's: DJ Coming Up) The sets to come: those in the queue already, then the ones made ahead. Those are for
     *  both the queue's next set and Switch it up, each taking the first of another kind than the one that's on. Nothing is
     *  let go by looking: the same choice as [djSpare]. */
    fun ahead(): DjSetRules.Ahead {
        fun coming(kind: String, detail: String, songs: List<Track>, n: Int = 0, made: Long = 0) =
            DjSetRules.Coming(kind, Dj.kindName(kind) ?: "", detail, songs.size, songs, n, made)
        if (!dj.on || Remote.active) return DjSetRules.Ahead()
        val rest = queue.drop(index + 1)
        val queued = DjSetRules.queued(rest.map { it.dj }, current()?.dj?.takeIf { it > 0 } ?: dj.shown?.toIntOrNull() ?: 0)
            .mapNotNull { (n, _) -> dj.sets[n.toString()]?.let { coming(it.kind, it.detail, rest.filter { t -> t.dj == n }, n = n) } }
        val ready = djSpares.filter { !Dj.stale(it) && (it.id in djForced || !clashes(it)) }
        val next = ready.indexOfFirst { it.kind != djKind() }.takeIf { it >= 0 } ?: if (ready.isEmpty()) -1 else 0
        return DjSetRules.Ahead(queued, ready.map { coming(it.kind, it.detail, it.songs, made = it.id) }, next,
            picking = djMoreBusy || djSpareBusy)
    }

    /** A set kept ready, to play now: of another kind than the one playing, if there is one. A set of what you play at
     *  this time of day that was made in another part of the day is let go first (it's no longer this time of day),
     *  unless you're waiting for a set now (urgent) and it's all there is: then it plays, its hello made for now. */
    private fun djSpare(urgent: Boolean = false): Dj.Built? {
        val fresh = djSpares.filter { !Dj.stale(it) }
        if (urgent && fresh.isEmpty()) return djSpares.firstOrNull()
        djSpares.filter { Dj.stale(it) }.forEach { Dj.discard(it.id); djSpares.remove(it) }
        // One with a song played or queued since it was made (you asked for something, added a song, switched) is let
        // go too: used, it repeated that song
        val clean = fresh.filter { it.id in djForced || !clashes(it) }
        (fresh - clean.toSet()).forEach { Dj.discard(it.id); djSpares.remove(it) }
        return clean.firstOrNull { it.kind != djKind() } ?: clean.firstOrNull()
    }
    private var djSpareJob = 0
    private var djSpareBusy by mutableStateOf(false)
    private const val SPARES = 3

    private fun djMakeSpare() {
        spareRetries = 0; djForced.clear()
        if (!dj.on || Remote.active) return
        djSpares.forEach { Dj.discard(it.id) }
        djSpares.clear()
        djSpareJob++
        djSpareBusy = false
        djFillSpares()
    }

    /** One more set ahead, until there are [SPARES]. */
    private fun djFillSpares() {
        if (!dj.on || Remote.active || djSpareBusy || djSpares.size >= SPARES) return
        djSpareBusy = true
        val mine = djSpareJob
        // Not what's coming, nor what the other spares have; a kind other than the last one's
        val avoid = djSpares.lastOrNull()?.kind ?: djKind()
        val coming = coming() + djSpares.flatMap { b -> b.songs.map { songKey(it) } }
        bg({ Dj.build(avoid = avoid, coming = coming) }) { res, _ ->
            if (mine != djSpareJob) { res?.let { Dj.discard(it.id) }; return@bg }   // started again meanwhile
            djSpareBusy = false
            if (res == null || !dj.on) { res?.let { Dj.discard(it.id) }; if (djBehind && dj.on) { djBehind = false; djMore() }; return@bg }
            // What's coming changed while it was being picked (Switch it up, a set queued meanwhile) and it has some of
            // the same songs: not kept, and picked again against what's coming now (a few times at most). Kept, the set
            // after next repeated songs of the next one.
            if (clashes(res)) {
                if (spareRetries < 3) { spareRetries++; Dj.discard(res.id); djFillSpares(); return@bg }
                djForced += res.id   // (a library too small to do better: kept as it is)
            }
            spareRetries = 0
            djSpares += res
            // (9.0, the owner's: "the DJ voice lines to be made once and only when about to be needed") a spare set's
            // line isn't made as speech here any more: spares are often dropped unplayed, and the line can change when
            // the set is queued (a thread from the song before), so it was made twice. It's made when the set is queued
            // (djPrepare), a whole set before it's said. The first set's line is still made ahead, so the DJ starts at once.
            if (djWaiting || djBehind) { djBehind = false; djMore() }   // you skipped past the end with nothing ready (or the DJ just began): this one, now
            djFillSpares()
        }
    }

    /** A set's line, made now (the same words it'll say). */
    private fun djPrepareLine(res: Dj.Built) {
        if (!djVoice) return
        val line = djLines.getOrPut(res.line + "\n" + res.fact) {
            Spoken.humanize(res.line) + if (res.fact.isNotEmpty()) " " + Spoken.humanize(res.fact, filler = 0.0) else "" }
        Voice.prepare(djClean(line))
        Dj.voiced(res.id)
    }

    // ---- a set begins, and a word between songs ----
    /** (tests) How many times a set has been introduced (its line said, or shown with the voice off). */
    var introduced = 0
        private set

    /** A set begins: its line, where you see it. */
    private fun djAnnounce(t: Track?) {
        val n = t?.dj?.toString() ?: return
        val set = dj.sets[n]
        if (!dj.on || set == null) return
        if (n == dj.shown) {   // a song in the middle of the set: now and then a word about it, once a set at most
            val c = djComments.remove(t.id)
            if (!c.isNullOrEmpty() && djCommented.add(n)) { djSay(c); Dj.commentSaid(t) }
            else if (!djMoodQuestion()) djOpenQuestion(t, n)
            djCommentAhead()
            return
        }
        // (9.2.4, the owner's: "once it says the line for the set one time, it doesn't repeat it… it would simply just keep
        // playing what was in that set") back in a set after songs you asked for in the middle of it: nothing said again
        if (n in dj.said) {
            step("back in the DJ's set $n: its line was said already")
            dj = dj.copy(shown = n)
            djCommentAhead()
            return
        }
        dj = dj.copy(shown = n, said = dj.said + listOfNotNull(dj.shown, n))
        DjHistory.began(t.dj, set, DjSetRules.songsOf(queue, index, t.dj))
        Dj.announced(t.dj ?: 0)
        introduced++
        // (the line used to pop up at the bottom of the screen as well: taken out, it is heard, and it is on the DJ's screen)
        djCommentAhead()
        // Said the way a person talks (numbers in words, no symbols, contractions): Spoken, whatever the voice
        djSay(djLine(n) ?: return)
    }

    // What the DJ says before a song in the middle of a set (a milestone this play reaches, now and then something
    // about the song), worked out and its voice made while the song before it plays. "" for nothing.
    private val djComments = HashMap<String, String>()
    private val djCommented = HashSet<String>()   // the sets (their numbers) the DJ already spoke in the middle of

    private fun djCommentAhead() {
        if (!djVoice || !Voice.canSpeak || Remote.active) return
        val cur = current() ?: return
        val nxt = queue.getOrNull(index + 1) ?: return
        val n = nxt.dj.toString()
        if (nxt.dj <= 0 || nxt.dj != cur.dj || n in djCommented || nxt.id in djComments) return
        if (djComments.size > 50) djComments.clear()
        val c = Dj.songComment(nxt)?.let { Spoken.humanize(it, filler = 0.0) }.orEmpty()   // made once, so what's made ahead is what's said
        djComments[nxt.id] = c
        if (c.isNotEmpty()) Voice.prepare(djClean(c))
    }

    // ---- its voice ----
    /** The DJ talks (Settings in the DJ: Voice): it says its line, the song waiting until it's done. In the natural
     *  voice once it's fetched; else Windows' own on the PC, Android's on the phone. */
    val djVoice get() = Prefs.text("dj_voice") != "off"
    fun chooseDjVoice(on: Boolean) { Prefs.setText("dj_voice", if (on) "on" else "off"); if (!on) djHush() }
    var djTalking by mutableStateOf(false)
        private set

    /** The DJ says text over the music, like a radio DJ: the song never waits or starts again; it's turned down (ducked)
     *  while she talks and comes back up when she's done. Bit-perfect to a USB DAC, her voice is mixed into the stream with
     *  the music turned down under it (see UsbDirect.speak). A line whose voice isn't ready soon is left unsaid. */
    private fun djSay(text: String) {
        if (!djVoice || !Voice.canSpeak || Remote.active || text.isBlank()) return
        if (player == null) return
        val mine = ++djTurn
        step("the DJ has a line (${text.length} letters)")
        lastDjLine = text
        djSaidAt = now()
        var started = false
        Voice.say(djClean(text), onStart = {
            if (djTurn == mine) { started = true; djTalking = true; djSaidAt = now(); step("the DJ's voice began"); djDuck(true) }
        }) { djDone(mine) }
        // A voice that hasn't begun within a while (being made, a slow network) is let go; one that hasn't finished
        // long after it should have is cut short. The music never waits either way.
        scope.launch(Dispatchers.Main) { delay(15_000L); if (djTurn == mine && !started) Voice.hush() }
        val most = 25_000L + text.length * 90L
        scope.launch(Dispatchers.Main) { delay(most); if (djTurn == mine && djTalking) { Voice.hush(); djDone(mine) } }
    }

    /** How loud the music is under the DJ's voice (of its usual). */
    private const val DUCK = 0.25f
    private var ducked = false
    private var duckJob: kotlinx.coroutines.Job? = null

    /** The music turned down under the DJ (on) or back up (off), over a moment. Bit-perfect, the DAC's stream does it
     *  itself as it mixes her voice in. */
    private fun djDuck(on: Boolean) {
        val p = player ?: return
        if (on == ducked) return
        ducked = on
        SoundLog.note(if (on) "the DJ talks: music down" else "the DJ is done: music up")
        duckJob?.cancel()
        if (bitPerfectNow()) { if (!on) p.volume = 1f; return }
        val from = p.volume; val to = if (on) DUCK else 1f
        duckJob = scope.launch {
            for (i in 1..32) { delay(10); p.volume = from + (to - from) * i / 32 }   // 320 ms, in steps too small to hear
        }
    }

    private fun djClean(text: String) = text.replace("“", "").replace("”", "")

    /** What the DJ says when set n begins (its line, then its fact). */
    private fun djLine(n: String): String? = dj.sets[n]?.let { set ->
        djLines.getOrPut(set.line + "\n" + set.fact) {   // made once (its fillers are picked at random), so the line made ahead is the one said
            if (djLines.size > 20) djLines.keys.firstOrNull()?.let { djLines.remove(it) }
            Spoken.humanize(set.line) + if (set.fact.isNotEmpty()) " " + Spoken.humanize(set.fact, filler = 0.0) else "" } }
    private val djLines = LinkedHashMap<String, String>()

    /** The next set's line made ahead (while this set plays), so the DJ says it the moment the set begins. */
    private fun djPrepare(songs: List<Track>) {
        if (!djVoice || Remote.active) return
        val n = songs.firstOrNull()?.dj?.toString() ?: return
        djLine(n)?.let { Voice.prepare(djClean(it)) }
    }

    private var djTurn = 0L          // each line the DJ says (a line that's done late, after a newer one began, is ignored)
    private var lastDjLine = ""
    private var djSaidAt = 0.0

    /** Done talking (line mine): the set's first song from its very start (if it's still loading, it starts by itself when ready). */
    private fun djDone(mine: Long) {
        if (mine != djTurn || !djTalking) return
        djTalking = false
        djDuck(false)   // the music back up, where it is
    }

    /** The DJ stops talking (Play, Pause, a skip): the music goes on. */
    fun djHush() {
        if (!djTalking) return
        djTalking = false
        Voice.hush()
        djDuck(false)
    }

    // ---- (8.4, the owner's) asking you ----
    private var askedAt = 0.0

    /** Answer the DJ by voice: after a question, a beep and a few seconds of listening (on unless you turn it off). */
    val djAnswer get() = Prefs.on("dj_answer", true)
    fun chooseDjAnswer(on: Boolean) { Prefs.set("dj_answer", on); djMicSync() }
    /** The microphone kept ready for answers (the phone: a quiet notification) while the DJ plays with Answer by voice on;
     *  off otherwise. Best called while the app is on screen (Android only lets it start then). */
    fun djMicSync() { runCatching { Voice.keepListening((dj.on && djVoice && djAnswer) || WakeWord.on) } }

    /** The same mood three songs running or more (sad, calm, or loud ones): the DJ asks if you'd like a change, at most
     *  every half hour. */
    private fun djMoodQuestion(): Boolean {
        // (8.4.39, the owner's: "with answer by voice off, it is still asking me… Even though I can't possibly respond")
        // only with Answer by voice on
        if (!djAnswer) return false
        if (!djVoice || !Voice.canSpeak || Remote.active || djTalking || now() - askedAt < 1800 || !Dj.moodSetsOn) return false
        val (mood, n) = MoodSetRules.runAny(queue.take(index + 1).takeLast(5).map { runCatching { Moods.all(it) }.getOrDefault(emptyList()) }) ?: return false
        val other = when (mood) { "Sad", "Bittersweet", "Calm", "Dreamy" -> "mood:Happy"; "Energetic", "Focus" -> "mood:Calm"; else -> return false }
        askedAt = now()
        djAsk(Dj.runQuestion(mood, n, other.removePrefix("mood:")), other)
        return true
    }

    private val askedSets = HashSet<String>()
    private var setsUnasked = 0
    /** (8.4.32, the owner's: "I haven't heard a beep that allows me to ask it something") As each set's last song
     *  begins, the DJ asks what you'd like next: a beep, and you just say it (an artist, a mood, anything you'd ask
     *  for). No, or nothing heard: the next set as planned. Only with Answer by voice on, once a set. */
    private fun djOpenQuestion(t: Track, set: String) {
        if (!djVoice || !djAnswer || !Voice.canSpeak || Remote.active || djTalking) return
        if (queue.getOrNull(index + 1)?.dj == t.dj) return   // not the set's last song yet
        if (!askedSets.add(set)) return
        // (8.4.32, the owner's) every set, every 2 or every 3 (DJ tab)
        setsUnasked++
        if (setsUnasked < Prefs.text(DjCommandRules.EVERY_KEY).toIntOrNull()?.coerceIn(1, 3).let { it ?: 1 }) return
        setsUnasked = 0
        askedAt = now()   // (no mood question straight after)
        step("the DJ asks what you'd like next")
        djAsk(Dj.openQuestion(), OPEN)
    }
    /** (8.4.32) The song you named, found (yours first, else your streaming service's) and put next; the DJ says so and
     *  asks "Anything else?" (or says it couldn't find it). */
    private fun djAddNext(a: DjCommandRules.AddNext) {
        step("the DJ was asked to add a song next")
        bg({ findSong(a) }) { t, _ ->
            if (!dj.on) return@bg
            if (t == null) { djSay(Spoken.humanize(Dj.addNotFound(a.title, a.artist), filler = 0.0)); return@bg }
            ListenLog.askedByVoice(listOf(t))   // (8.4.41) a song asked for by name
            Music.enqueue(listOf(t), "next", handsFree = true)
            djAsk(Dj.addedNext(t), OPEN + "2")
        }
    }

    /** (blocking) The song asked for: your own copy when the name and artist fit it, else the best fit on Tidal (or
     *  YouTube Music without Tidal), as your own copy if you have one. */
    fun findSong(a: DjCommandRules.AddNext): Track? {
        // (8.4.35, the owner's: "songs that you ask for it to play… should only be getting gathered from songs that are
        // in your library or on the device, never random streaming songs") yours only: on the device and in your
        // library; the title as said (numbers either way), then the artist said or the one sounding most like it
        val mine = (runCatching { mySongs() }.getOrDefault(emptyList()) + runCatching { StreamLibrary.songs() }.getOrDefault(emptyList()))
            .distinctBy { it.id }
        val i = LibraryFind.best(a.title, a.artist, mine.map { LibraryFind.Song(it.title, it.artist) })
        step("looked for \"${a.title.take(40)}\" by \"${a.artist.take(40)}\" in ${mine.size} songs of yours: " + (i?.let { "${mine[it].title} by ${mine[it].artist}" } ?: "none"))
        return i?.let { mine[it] }
    }

    /** (8.4.32) What you asked for after a question, as the next set: after the song that's on (and any you queued),
     *  not in place of it. */
    private fun djAskNext(text0: String) = bg({ HeardNames.right(text0) }) { r, _ -> djAskHeard(r ?: text0) }
    private fun djAskHeard(text: String) = djSetAfter(null, text, handsFree = true) { res ->
        djSay(Spoken.humanize(if (res == null) Dj.askNothing(text.trim()) else if (VoiceCommands.playNow) Dj.askNow() else Dj.askQueued(), filler = 0.0))
    }

    /** (8.4.33, the owner's: hands-free) A set of kind, or of what was asked (ask), or one of the DJ's choosing (both
     *  null), as the DJ's next set: after the song that's on and any you queued, never cutting it (that's its load
     *  time too). done(the set, or null: nothing found, or the DJ off or busy). */
    fun djSetAfter(kind: String?, ask: String?, lead: String? = null, n: Int = 0, handsFree: Boolean = false, done: (Dj.Built?) -> Unit) {
        if (djBusy != null || !dj.on || Remote.active) { done(null); return }
        djBusy = if (ask != null) "Looking for ${ask.trim()}…" else "Picking your next set…"
        val coming = coming()
        val avoid = current()?.dj?.let { dj.sets[it.toString()]?.kind }
        val not = listOfNotNull(current()) + queue.drop(index + 1).filter { it.queued }
        bg({ if (ask != null) Dj.ask(ask, n, not) else Dj.build(kind = kind, avoid = if (kind == null) avoid else null, coming = coming) }) { res0, _ ->
            djBusy = null
            if (!dj.on || res0 == null) { done(null); return@bg }
            val res = if (lead != null) res0.copy(line = lead + " " + res0.line) else res0
            val keep = queue.take(index + 1)
            val queued = queue.drop(index + 1).filter { it.queued }
            val stays = Dj.keysOf(keep.takeLast(1) + queued)
            val songs = djTag(res, after = (keep + queued).lastOrNull()).filter { t -> TrackKey.of(t).let { it.song !in stays && it.stats !in stays } }
                .let { l -> if (handsFree) l.map { it.copy(handsFree = true) } else l }
            if (songs.isEmpty()) { done(null); return@bg }
            // (8.4.35, the owner's: "if I were in the DJ and I added something and it played immediately… once those
            // songs finish, it would still continue the DJ's original list") Command behavior: Play now. The set at
            // once, and after it the rest of the DJ's list as it was
            if (VoiceCommands.playNow && current() != null) {
                val ids = songs.mapTo(HashSet()) { it.id }
                if (handsFree) PlaybackCore.setAside { it.id in ids }
                queue = keep + songs + queue.drop(index + 1).filter { it.id !in ids }
                afterQueueChange()
                done(res)
                PlaybackCore.next(byUser = false)
                return@bg
            }
            if (handsFree) PlaybackCore.setAside { !it.queued }   // (what "undo hands-free queue" brings back)
            queue = keep + queued + songs
            afterQueueChange()
            done(res)
        }
    }

    /** (8.4.33) The name of the DJ's set that's on ("Throwbacks"), or null. */
    fun djWhatSet(): String? = current()?.dj?.takeIf { it > 0 }?.let { dj.sets[it.toString()]?.kind }?.let { k ->
        when {
            k.startsWith("mostplayedby:") -> "your most played " + k.substringAfter(':')
            k.startsWith("topby:") -> k.removePrefix("topby:").let { "your top " + it.substringBefore(':') + " " + it.substringAfter(':') }
            k.startsWith("loopsby:") -> "your most replayed " + k.substringAfter(':')
            else -> Dj.kindName(k)
        }
    }

    /** (8.4.33) A hands-free reply said in the DJ's voice (the one chosen in the DJ tab), in the DJ or not. false: it
     *  can't be said (the voice off, or not ready on this device). */
    fun voiceSay(text: String): Boolean {
        if (!djVoice || !Voice.canSpeak || Remote.active || player == null || text.isBlank()) return false
        djSay(Spoken.humanize(text, filler = 0.0))
        return true
    }

    /** (8.4.33) After a wake word: the music paused, a beep, and a few seconds of listening (at least 5), then the
     *  music on again. done(what was heard). */
    fun voiceListen(resume: Boolean = false, done: (String?) -> Unit) {
        hearing++
        val hold = askPause()
        // (8.4.34) woken by Pause then Next: the music you paused for it plays again after
        if (resume && pausedForAsk == 0L && player != null) pausedForAsk = hold
        Voice.answer { heard -> scope.launch(Dispatchers.Main) { hearing--; askResume(hold); done(heard) } }
    }

    /** (8.4.36) How many listenings (after a wake word, or for an answer) are on now. */
    @Volatile var hearing = 0

    // (8.4.33, the owner's: "when it is waiting for a response from the user, I want to make sure that music is paused…
    // and played again once the response is given") The DJ asking you something, or listening after "Hey DJ": the music
    // is paused from the question until you've answered (or the listening is over), then goes on from where it was.
    // Lines that aren't questions (a set's line, a reply) are still said over the music, turned down.
    private var askHolds = 0L
    private var pausedForAsk = 0L   // the hold that paused the music (0: none)

    /** The music paused for a question (only if it's playing: music you paused stays paused). Returns this hold. */
    private fun askPause(): Long {
        val mine = ++askHolds
        val p = player ?: return mine
        if (pausedForAsk == 0L && (p.isPlaying || p.playWhenReady)) {
            pausedForAsk = mine
            duckJob?.cancel()
            p.pause()
            step("the DJ asks you: music paused")
            // never left paused: back on after a minute, whatever happened to the question
            scope.launch(Dispatchers.Main) { delay(60_000); if (pausedForAsk == mine) askResume(mine) }
        }
        return mine
    }

    /** The music back on after the question it was paused for (as loud as it was: up unless the DJ is talking). */
    private fun askResume(hold: Long) {
        if (pausedForAsk == 0L || pausedForAsk != hold) return
        pausedForAsk = 0L
        val p = player ?: return
        if (!djTalking) { ducked = false; if (!bitPerfectNow()) p.volume = 1f }
        if (!p.isPlaying) p.play()
        step("the DJ heard you: music on")
    }

    /** (8.4.33) A question said (or shown, without the voice), then a beep and a few seconds of listening, the music
     *  paused meanwhile. done(what was heard, or null). */
    fun voiceAsk(question: String, done: (String?) -> Unit) {
        hearing++
        val hold = askPause()   // (the owner's) paused while the DJ asks you, and until you answer
        val spoke = voiceSay(question)
        if (!spoke) toast(question)
        val mine = djTurn
        scope.launch(Dispatchers.Main) {
            delay(if (spoke) 800 else 300)
            var waited = 0
            while (djTalking && waited < 25_000) { delay(200); waited += 200 }
            if (djTurn != mine) { hearing--; askResume(hold); done(null); return@launch }
            Voice.answer { heard -> scope.launch(Dispatchers.Main) { hearing--; askResume(hold); done(heard) } }
        }
    }

    /** What an open question's yes brings: nothing of its own (the DJ asks what, then). */
    private const val OPEN = "open"

    /** The DJ asks something; with Answer by voice on, once she's done, a beep and a few seconds of listening (the music
     *  turned down meanwhile), without bringing the app to the front. Yes: a set of yesKind; no: on as before; anything
     *  else: asked for as a request. Nothing heard: on as before. */
    private fun djAsk(question: String, yesKind: String) {
        // (8.4.39, the owner's) never a question you can't answer: with Answer by voice off, none is asked
        if (!djAnswer) { step("a question left unasked: Answer by voice is off"); return }
        // (8.4.33, the owner's) with Answer by voice on, the music is paused from the question until you've answered
        // (it played on under the question and the next song began before "yes" could be said)
        val hold = if (djAnswer && djVoice && Voice.canSpeak && !Remote.active) askPause() else 0L
        djSay(Spoken.humanize(question, filler = 0.0))
        val mine = djTurn
        scope.launch(Dispatchers.Main) {
            delay(800)
            var waited = 0
            while (djTalking && waited < 25_000) { delay(200); waited += 200 }
            if (djTurn != mine || !dj.on) { askResume(hold); return@launch }   // something else was said since
            Voice.answer { heard -> scope.launch(Dispatchers.Main) { askResume(hold); djHeard(heard, yesKind) } }
        }
    }

    private fun djHeard(text: String?, yesKind: String) {
        if (text == null || !dj.on) return
        step("the DJ heard an answer (${text.length} letters)")
        // (8.4.32, the owner's) "Add Ashtray by Hippo Campus next": that song next, then "Anything else?"
        DjCommandRules.addNext(text)?.let { djAddNext(it); return }
        val said = MoodSetRules.answer(text)
        // (8.4.33) a hands-free command said as the answer ("skip set", "like this song", "louder"): done as one
        if (said != "yes" && said != "no") {
            val cmd = VoiceCommandRules.parse(text)
            if (cmd.kind !in setOf("ask", "unknown", "set", "surprise", "switch", "play")) { VoiceCommands.run(cmd); return }
        }
        // (8.4.32) the open question: what you said is what you asked for; a bare yes, and the DJ asks what
        if (yesKind == OPEN) when {
            said == "no" -> djSay(Spoken.humanize(Dj.openNoLine(), filler = 0.0))
            said == "yes" && text.trim().split(Regex("\\s+")).size <= 2 -> djAsk(Dj.openWhat(), OPEN + "2")
            else -> djWants(text)
        } else if (yesKind == OPEN + "2") { if (said != "no") djWants(text) else djSay(Spoken.humanize(Dj.openNoLine(), filler = 0.0)) }
        else when (said) {
            // (8.4.34, the owner's: "in the DJ it also just puts those things next") a yes: that set next, not now
            "yes" -> djSetAfter(yesKind, null, lead = Dj.answerLine(true)) { res ->
                djSay(Spoken.humanize(if (res == null) Dj.answerLine(false) else if (VoiceCommands.playNow) Dj.askNow() else Dj.askQueued(), filler = 0.0)) }
            "no" -> djSay(Spoken.humanize(Dj.answerLine(false), filler = 0.0))
            else -> djWants(text)   // (8.4.34) what you asked for comes next, not in place of the song that's on
        }
    }

    /** (8.4.34, the owner's: "give me a happy set… it would then make the next set that plays a happy one… it wouldn't
     *  skip to it immediately") An answer that asks for something: a set ("something like focus", "a happy set") or a
     *  song by name, read as the hands-free commands are, as the next set (after the song that's on); anything else
     *  asked of the DJ as its next set. */
    private fun djWants(text: String) {
        val c = VoiceCommandRules.parse(text)
        when {
            c.kind == "set" || c.kind == "surprise" || c.kind == "switch" -> VoiceCommands.run(c)
            c.kind == "ask" && c.b == "title" -> VoiceCommands.run(c)
            c.kind == "ask" -> djAskNext(c.a)
            else -> djAskNext(text)
        }
    }

    // ---- as playback sees it ----
    /** The DJ, as the playback service ([PlaybackCore]) sees it: all it knows of the DJ. */
    val side: PlaybackCore.DjSide = object : PlaybackCore.DjSide {
        override val on: Boolean get() = dj.on
        override val talking: Boolean get() = djTalking
        override val busy: String? get() = djBusy
        override val musicDucked: Boolean get() = ducked
        override val duckVolume: Float get() = DUCK
        override fun talksBefore(t: Track, next: Track) = dj.on && djVoice && ((next.dj > 0 && next.dj != t.dj) || !djComments[next.id].isNullOrEmpty())
        override fun otherSongsPicked() { step("the DJ stopped: other songs were picked"); offByYou(true); dj = dj.copy(on = false); djMicSync() }
        override fun backOnIfDropped(): Boolean {
            if (dj.on || Remote.active || Prefs.text(OFF_BY_YOU) != "no" || !DjRewindRules.djsQueue(queue.map { it.dj }, index)) return false
            step("the DJ was off without being stopped: back on, its queue goes on")
            dj = dj.copy(on = true); djMicSync()
            return true
        }
        override fun hush() = djHush()
        override val waiting: Boolean get() = djWaiting
        // The next set queued as soon as the last one queued begins (not two songs before the end: skipping through a
        // set got there before it was picked, and the old song played on until it was)
        override fun songLoading(t: Track) {
            // A song of your own played in the DJ's run (queued by you): remembered as the DJ's are, so its next sets
            // don't bring it straight back
            if (dj.on && t.dj == 0) runCatching { Dj.played(listOf(t)) }
            // (8.4.38, the owner's: "I told it to play a song… the set change took over, removing the song from the queue
            // and playing the new set. It should have played that song I added first") A song is on now (one you added
            // while the DJ waited for its next set): nobody's waiting, so the set, once there, goes after it and doesn't
            // jump over it
            if (djWaiting) { djWaiting = false; if (djBusy == WAITING) djBusy = null }
            djAnnounce(t)
            if (index >= queue.size - 2 || (t.dj > 0 && queue.lastOrNull()?.dj == t.dj)) djMore()
        }
        override fun queueRanOut() { djWaiting = true; djMore() }
        override fun songEnded() = djKeepGoing()
        override fun thinned() { if (dj.on && !djWaiting && index >= queue.size - 2) djMore() }
        override fun loopRemark(t: Track, kind: String, run: Int, total: Int) {
            if (dj.on) djSay(Spoken.humanize(Dj.loopLine(kind, t, run, total), filler = 0.0))
        }
    }

    /** Play (the app's own, the headphones, the car, the lock screen, the notification), the DJ's part of it, so the DJ
     *  is never left stuck: talking that never came, a set it was still picking, a set it hadn't introduced yet.
     *  True: the DJ saw to it; false: Play does what it always does. */
    fun djPlay(p: Engine): Boolean {
        if (djTalking) djHush()   // she stops; the music (never stopped for her) carries on
        if (dj.on && current() != null && p.state == Engine.ENDED && index + 1 >= queue.size) {
            djWaiting = true; advancing = true; djMore(); return true
        }
        // A new set that never got its line (the skip landed while it was loading): its line, then the song
        current()?.dj?.takeIf { it > 0 && dj.on && it.toString() != dj.shown && dj.sets[it.toString()] != null }?.let {
            if (p.state == Engine.IDLE || !p.hasItem) loadCurrent() else { djAnnounce(current()); p.play() }
            return true
        }
        return false
    }

    /** The DJ never just stops after a song: if, a few seconds after one ran out, the player is still at an end (the
     *  next set being picked never came, a stream couldn't be got back, the next song never started), with no line
     *  being said and no set still being picked, on it goes: the next song (a new set at the end of the queue), or the
     *  song it moved to, loaded again. A pause mid-song is yours, and is left alone. */
    private fun djKeepGoing() {
        val at = index
        scope.launch(Dispatchers.Main) {
            for (i in 0 until 8) {
                delay(5000)
                val p = player ?: return@launch
                if (!dj.on || Remote.active || cast != null) return@launch
                if (djTalking || djBusy != null) continue   // a line being said, or the next set being picked: more time
                if (index != at && loadedFor != current()?.id && i < 7) continue   // the next song still being got (a slow stream)
                if (index == at && streaming && i < 2) continue   // a stream that broke being got back
                if (!(p.state == Engine.ENDED || p.state == Engine.IDLE || !p.hasItem)) return@launch   // playing, or paused by you
                step("the DJ's watchdog went on (state ${p.state}, hasItem ${p.hasItem})")
                SoundLog.note("DJ: the music had stopped after a song (${if (index == at) "still on it" else "the next one hadn't started"}); went on")
                if (index == at) next() else loadCurrent()
                return@launch
            }
        }
    }
}
