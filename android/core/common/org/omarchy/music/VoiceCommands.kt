package org.omarchy.music

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omarchy.music.VoiceCommandRules.Cmd

/** (8.4.33, the owner's) Hands-free: a command said after "Hey DJ, listen" (VoiceCommandRules reads it), carried
 *  out, and answered in the DJ's voice ("Okay, it's up next"; VoiceReplyRules has the replies).
 *
 *  The owner's rules:
 *  - In the DJ, a set asked for comes after the song that's on, never cutting it (that's its load time too).
 *  - Anywhere else, everything is ADDED to the queue, right after the song that's on: the queue is never replaced.
 *    "Play <song> by <artist>" puts it right after the song that's on (8.4.34: it skipped to it before).
 *  - A set never has a song played in the last 300 (the DJ's own rule), in the DJ and in any other queue.
 *  - Nothing is ever deleted, and nothing needs the screen.
 *  - "Skip set", "switch it up", "what set is this", "be quiet" and "stop the DJ" are only for the DJ. */
object VoiceCommands {
    private val inDj get() = DjDirector.dj.on
    private fun cur(): Track? = Music.current()

    // ---- (8.4.36, the owner's) "…and keep listening", and multi-queue ----
    /** Multi-queue: the songs named so far (null: not in multi-queue). */
    private var multi: MutableList<MultiQueueRules.Ask>? = null
    private var multiMisses = 0
    @Volatile private var replies = 0

    /** What was heard (the wake word and all), done. null: nothing heard. */
    fun heard(said: String?) {
        val m = multi
        // (8.4.36, the owner's) "cancel": nothing done; in multi-queue, the list dropped
        if (!said.isNullOrBlank() && MultiQueueRules.cancel(said)) {
            PlaybackCore.step("hands-free: cancelled")
            if (m != null) { multi = null; reply("multi_cancelled") } else reply("cancelled")
            return
        }
        if (m != null) { multiHeard(m, said); return }
        // (9.0.1, the owner's: "it should only beep once when it fails, and that would be at the end") nothing was said
        if (said.isNullOrBlank()) { PlaybackCore.step("hands-free: nothing heard after the beep"); Thread({ runCatching { Voice.beep() } }, "beep").apply { isDaemon = true }.start(); return }
        // "multi-queue (play Drew by Hoax…)": song after song, until "stop listening"
        MultiQueueRules.start(said)?.let { rest ->
            PlaybackCore.step("hands-free: multi-queue")
            multi = mutableListOf(); multiMisses = 0
            if (rest.isNotBlank()) { multiHeard(multi!!, rest); return }
            reply("multi_start"); again(); return
        }
        val (what, keep) = MultiQueueRules.keepListening(said)
        // "stop listening" (after "…and keep listening"): nothing more
        val (before, stopped) = MultiQueueRules.stop(what)
        if (stopped && before.isBlank() && !what.trim().equals("stop", true)) { reply("stop_listening"); return }
        if (what.isBlank()) { if (keep) again(); return }
        run1(what)
        if (keep) again()
    }

    /** In multi-queue: the songs said, gathered; "stop listening" (or nothing heard twice): all of them queued. */
    private fun multiHeard(m: MutableList<MultiQueueRules.Ask>, said: String?) {
        if (said.isNullOrBlank()) {
            if (++multiMisses >= 2) multiDone(m) else again(wait = false)
            return
        }
        multiMisses = 0
        val (before, stopped) = MultiQueueRules.stop(said)
        val got = MultiQueueRules.songs(before)
        m += got
        PlaybackCore.step("multi-queue heard \"${said.take(80)}\": " + got.joinToString { it.title + (if (it.artist.isNotBlank()) " / " + it.artist else "") })
        if (stopped) multiDone(m) else again(wait = false)
    }

    /** The songs named in multi-queue, found among yours and added to the queue in order, never played at once
     *  (whatever Command behaviors says). */
    private fun multiDone(m: List<MultiQueueRules.Ask>) {
        multi = null
        if (m.isEmpty()) { reply("multi_none"); return }
        bg({
            m.map { a -> a to DjDirector.findSong(DjCommandRules.AddNext(a.title, a.artist)) }
        }) { res ->
            val found = res.orEmpty().mapNotNull { it.second }.distinctBy { it.id }
            val missed = res.orEmpty().filter { it.second == null }.map { (a, _) -> a.title + if (a.artist.isNotBlank()) " by " + a.artist else "" }
            // (8.4.41, the owner's) songs asked for one by one: Most searched (Wrapped) and the DJ's "Searched & asked for"
            if (found.isNotEmpty()) { ListenLog.askedByVoice(found); addNext(found, now = false) }
            when {
                found.isEmpty() -> reply("multi_none")
                found.size == 1 -> reply("multi_one", found[0])
                else -> reply("multi_done", n = found.size)
            }
            if (missed.isNotEmpty() && found.isNotEmpty()) Music.scope.launch {
                delay(800)
                var w = 0
                while (DjDirector.djTalking && w < 15_000) { delay(200); w += 200 }
                reply("multi_missed", name = orList(missed))
            }
        }
    }

    /** Another beep and listening: once the reply is said (wait) and nothing else is listening. */
    private fun again(wait: Boolean = true) {
        val before = replies
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
            delay(if (wait) 1200 else 300)
            var w = 0
            while ((wait && replies == before || DjDirector.djTalking || DjDirector.hearing > 0) && w < 25_000) { delay(200); w += 200 }
            WakeWord.listenAgain()
        }
    }

    /** What was heard and what was answered, kept on this device. (9.2.4: in Settings › Details too: the steps are only
     *  kept while a song is changing, so what was misheard couldn't be read anywhere.) */
    private fun noted(what: String) { PlaybackCore.step(what); SoundLog.note(what) }

    private fun run1(said: String) {
        val c = VoiceCommandRules.parse(said)
        // (8.4.35) what was heard and how it was taken, in the steps and in Settings › Details ("Sound lately"), to see what it misheard
        noted("hands-free heard \"${said.take(80)}\": ${c.kind}" + (if (c.a.isNotBlank()) " ${c.a.take(40)}" else "") + (if (c.b.isNotBlank()) " / ${c.b.take(40)}" else ""))
        Music.scope.launch { run(c) }
    }

    /** The reply for key, one of its lines (none twice running), names filled in. */
    private fun line(key: String, song: String = "", artist: String = "", name: String = "", n: Int = 0): String =
        VoiceReplyRules.fill(Dj.line(key, VoiceReplyRules.LINES[key].orEmpty()), saidTitle(song), artist, name, n)

    /** Said in the DJ's voice; shown instead when the voice is off. */
    /** (8.4.35, the owner's) DJ tab › Command behavior is Play now: what's asked for plays at once, not after this song. */
    val playNow get() = Prefs.text(DjCommandRules.BEHAVIOR_KEY) == "now"

    private fun reply(key: String, song: String = "", artist: String = "", name: String = "", n: Int = 0) {
        // (Play now) the line that says it's playing now, where there is one
        val k = if (playNow && VoiceReplyRules.LINES.containsKey(key + "_now")) key + "_now" else key
        val text = line(k, song, artist, name, n)
        replies++
        if (text.isBlank()) return
        // (8.4.36, the owner's: "It should always give an answer after a command, so I know that the command worked and
        // that it got the correct song") said in the DJ's voice; when it can't be (the voice off, or not ready), a "done"
        // sound and the words on screen; either way noted in Settings › Problems
        if (DjDirector.voiceSay(text)) noted("hands-free answer: \"${text.take(80)}\"")
        else { noted("hands-free answer (the voice can't say it: a sound): \"${text.take(80)}\""); Voice.confirm(); Music.toast(text) }
    }
    private fun reply(key: String, t: Track, name: String = "", n: Int = 0) =
        reply(key, t.title, WholeArtists.lead(t.artist), name, n)

    private fun <T> bg(work: () -> T, done: (T?) -> Unit) = Music.bg(work) { r, _ -> done(r) }

    /** The song's own copy (the one its moods, marks and queues go by), else the song. */
    private fun own(t: Track): Track = runCatching { YourCopies.moodSong(t) }.getOrNull() ?: t

    /** Songs added right after the one that's on (or played, with nothing on). */
    private fun addNext(songs: List<Track>, now: Boolean = true) {
        if (songs.isEmpty()) return
        val had = Music.current() != null
        Music.enqueue(songs, "next", handsFree = true)
        // (8.4.35, the owner's: "instead of adding it next in the queue, it will immediately play. But… it still keeps
        // you in the current queue") Play now: on to the first of them at once; the rest of the queue still follows
        if (now && playNow && had) PlaybackCore.next(byUser = false)
    }

    // ---- the sleep timer and mute ----
    private var sleepJob: Job? = null
    private var beforeMute = 0.5f

    fun run(c: Cmd) {
        if (c.djOnly && !inDj) { reply("not_in_dj"); return }
        val t = cur()
        // The commands about the song that's on need one
        if (t == null && c.kind in SONG_KINDS) { reply("nothing_playing"); return }
        when (c.kind) {
            // ---- only in the DJ ----
            "skip_set" -> { Music.djNextSet(); reply("skip_set") }
            "switch" -> whenFree { DjDirector.djSetAfter(null, null) { res -> if (res != null) reply("switch") else reply("not_found", name = "a new set") } }
            "what_set" -> DjDirector.djWhatSet()?.let { reply("what_set", name = it) } ?: reply("no_info")
            "quiet" -> { Music.djHush(); Music.toast(line("quiet")) }
            "dj_stop" -> { reply("dj_stop"); Music.djStop() }
            // ---- the DJ, from anywhere ----
            "dj_start" -> if (inDj) reply("set_dj", name = "the DJ") else { DjDirector.djStart(afterSong = !playNow); reply("dj_start") }
            // ---- playing ----
            "pause" -> { if (!Music.paused) Music.togglePause(); reply("pause") }
            "play" -> { if (Music.paused) Music.togglePause(); reply("play") }
            "next" -> { Music.next(); reply("next") }
            "prev" -> { Music.previous(); reply("prev") }
            "restart" -> { Music.seek(0.0); reply("restart") }
            "seek" -> {
                val to = (Music.livePosition() + c.n).coerceAtLeast(0.0)
                Music.seek(to)
                reply(if (c.n >= 0) "seek_ahead" else "seek_back", n = kotlin.math.abs(c.n))
            }
            "skip_n" -> {
                val q = PlaybackCore.queue; val i = PlaybackCore.index
                if (i + 1 >= q.size) reply("nothing_next")
                else { Music.playIndex(minOf(i + c.n, q.size - 1)); reply("skip_n", n = c.n) }
            }
            "remove_next" -> {
                val i = PlaybackCore.index + 1
                val n = PlaybackCore.queue.getOrNull(i)
                if (n == null) reply("nothing_next") else { reply("remove_next", n); Music.unqueueMany(listOf(i)) }
            }
            "undo_hands" -> {
                added.clear()   // (their sets are over: nothing to say about them any more)
                when (val n = PlaybackCore.undoHandsFree()) { 0 -> reply("undo_hands_none"); 1 -> reply("undo_hands_one"); else -> reply("undo_hands", n = n) }
            }
            "volume" -> { org.omarchy.music.ui.SysVolume.set(c.n / 100f); reply("volume", n = c.n) }
            "volume_up" -> { val v = org.omarchy.music.ui.SysVolume.get(); org.omarchy.music.ui.SysVolume.set((v + 0.1f).coerceAtMost(1f)); reply("volume_up") }
            "volume_down" -> { val v = org.omarchy.music.ui.SysVolume.get(); org.omarchy.music.ui.SysVolume.set((v - 0.1f).coerceAtLeast(0.05f)); reply("volume_down") }
            "mute" -> {
                reply("mute")
                Music.scope.launch {
                    delay(2500)   // (after the reply's been heard)
                    val v = org.omarchy.music.ui.SysVolume.get()
                    if (v > 0f) beforeMute = v
                    org.omarchy.music.ui.SysVolume.set(0f)
                }
            }
            "unmute" -> { org.omarchy.music.ui.SysVolume.set(beforeMute.coerceAtLeast(0.1f)); reply("unmute") }
            "sleep" -> {
                sleepJob?.cancel()
                sleepJob = Music.scope.launch {
                    delay(c.n * 60_000L)
                    if (!Music.paused) Music.togglePause()
                }
                reply("sleep", n = c.n)
            }
            "sleep_off" -> { sleepJob?.cancel(); sleepJob = null; reply("sleep_off") }
            // ---- the queue ----
            "reshuffle", "shuffle_on" -> if (inDj) reply("shuffle_dj") else { Music.shuffle(); reply(c.kind) }
            "shuffle_off" -> { PlaybackCore.shuffled = false; Music.saveState(); reply("shuffle_off") }
            "repeat_all" -> if (inDj) reply("repeat_dj") else { PlaybackCore.repeat = "all"; Music.saveState(); reply("repeat_all") }
            "repeat_one" -> { PlaybackCore.repeat = "one"; Music.saveState(); reply("repeat_one") }
            "repeat_off" -> { PlaybackCore.repeat = "off"; Music.saveState(); reply("repeat_off") }
            // ---- asking ----
            "what_playing" -> reply("what_playing", t!!)
            "whats_next" -> PlaybackCore.queue.getOrNull(PlaybackCore.index + 1)?.let { reply("whats_next", it) } ?: reply("nothing_next")
            "what_album" -> t!!.album.takeIf { it.isNotBlank() }?.let { reply("what_album", t, name = albumEdition(it).first) } ?: reply("no_info")
            "what_year" -> Dj.yearOf(t!!)?.let { reply("what_year", t, n = it) } ?: reply("no_info")
            "what_tempo" -> runCatching { Moods.sound(own(t!!))?.bpm }.getOrNull()?.takeIf { it > 0 }
                ?.let { reply("what_tempo", t!!, n = Math.round(it).toInt()) } ?: reply("no_info")
            "time_left" -> {
                val left = (t!!.duration - Music.livePosition()).toInt()
                if (t.duration <= 0 || left < 0) reply("no_info") else reply("time_left", t, name = VoiceReplyRules.duration(left))
            }
            "queue_left" -> {
                val n = (PlaybackCore.queue.size - PlaybackCore.index - 1).coerceAtLeast(0)
                if (n == 0) reply("nothing_next") else reply("queue_left", n = n)
            }
            "what_mood" -> {
                val moods = runCatching { Moods.all(own(t!!)) }.getOrDefault(emptyList())
                if (moods.isEmpty()) reply("no_mood") else reply("what_mood", t!!, name = andList(moods))
            }
            "about" -> {
                // (8.4.42) never which part is happy and which sad ("an upbeat tune over sad lyrics")
                val meaning = runCatching { Moods.soundAndWords(own(t!!)).third }.getOrDefault("").takeIf { !MoodRules.splitsHappySad(it) }.orEmpty()
                if (meaning.isBlank()) reply("no_info") else if (!DjDirector.voiceSay(meaning)) Music.toast(meaning)
            }
            "play_count" -> {
                val n = runCatching { Music.playCounts()[PlaysApart.playKey(t!!)] }.getOrNull() ?: 0
                if (n <= 0) reply("play_count_none") else reply("play_count", t!!, n = n)
            }
            // ---- this song: moods and the correction queues ----
            "mood_right" -> { MoodExamples.markRight(listOf(own(t!!))); reply("mood_right") }
            "mood_wrong", "queue_mood" -> { MoodQueue.add(listOf(own(t!!))); reply(c.kind) }
            "not_mood" -> {
                val o = own(t!!)
                val had = runCatching { Moods.all(o) }.getOrDefault(emptyList())
                if (c.a !in had) reply("cant")
                else {
                    val left = had - c.a
                    if (left.isNotEmpty()) MoodExamples.markWrong(listOf(o to left)) else MoodQueue.add(listOf(o))
                    reply("not_mood", name = c.a)
                }
            }
            "queue_lyrics" -> { LyricsQueue.add(listOf(own(t!!))); reply("queue_lyrics") }
            "queue_clean" -> { VersionQueue.add(listOf(own(t!!))); reply("queue_clean") }
            "queue_cut" -> { CutQueue.add(listOf(own(t!!)), separate = false); reply("queue_cut") }
            "queue_colour" -> { SceneFixQueue.add(listOf(own(t!!))); reply("queue_colour") }
            "soundtrack" -> { Soundtracks.markSongs(listOf(own(t!!)), true); reply("soundtrack") }
            "not_soundtrack" -> { Soundtracks.markSongs(listOf(own(t!!)), false); reply("not_soundtrack") }
            // ---- this song: keeping it ----
            "like" -> { Music.setFavorite(listOf(t!!), true); reply("like") }
            "unlike" -> { Music.setFavorite(listOf(t!!), false); reply("unlike") }
            "later" -> { ListenLater.add(listOf(t!!)); reply("later") }
            "library" -> { StreamLibrary.notYours(listOf(t!!)).takeIf { it.isNotEmpty() }?.let { StreamLibrary.add(it) }; reply("library") }
            "download" -> { Music.download(listOf(t!!)); reply("download", t) }
            "follow" -> {
                val who = c.a.ifBlank { t?.let { WholeArtists.lead(it.artist) }.orEmpty() }
                if (who.isBlank()) reply("nothing_playing") else { Follows.follow(listOf(who)); reply("follow", artist = who) }
            }
            "more_like" -> { Signals.thumb(t!!, true); reply("more_like") }
            "less_like" -> { Signals.thumb(t!!, false); reply("less_like") }
            "never" -> { Signals.noAuto(t!!, true); reply("never"); Music.next() }
            "to_playlist" -> toPlaylist(t!!, c.a)
            // ---- songs, albums, playlists ----
            "play_song", "add_next", "add_end" -> song(c)
            "add_title" -> byTitle(c.a, if (c.n == 1) "end" else "next", orAsk = false)
            "again_later" -> { Music.enqueue(listOf(t!!), "queue", handsFree = true); reply("again_later") }
            "this_album" -> thisAlbum(t!!)
            "this_artist" -> thisArtist(t!!)
            "album" -> album(c.a, c.b)
            "playlist" -> playlist(c.a, c.n == 1)
            "favorites" -> {
                val songs = runCatching { Music.favorites.tracks() }.getOrDefault(emptyList()).shuffled().take(100)
                if (songs.isEmpty()) reply("not_found", name = "your favorites") else { addNext(songs); reply("favorites") }
            }
            "play_later" -> {
                val songs = runCatching { ListenLater.tracks() }.getOrDefault(emptyList())
                if (songs.isEmpty()) reply("not_found", name = "listen later songs") else { addNext(songs); reply("play_later") }
            }
            "radio" -> bg({ Music.radioTracks(t!!).filter { it.id != t.id }.take(25) }) { songs ->
                if (songs.isNullOrEmpty()) reply("not_found", name = "songs like this") else addSet(songs, "songs like this one")
            }
            // ---- sets ----
            "set" -> set(c.a, null)
            "ask" -> when (c.b) {
                "title" -> byTitle(c.a, "play", orAsk = true)
                // (9.2.4) more of an artist (a genre, a vibe), unless a song of yours is called just that
                "more" -> byTitle("more ${c.a}", "play", orAsk = true, instead = c.a)
                "more_by" -> byTitle("more", "play", orAsk = true, instead = c.a, by = c.a)
                // (9.2.4) a lot of them: ten songs (or as many as was said), unless a song of yours is called what was said
                "lot" -> byTitle(c.title, "play", orAsk = true, instead = c.a, n = c.n)
                "lot_by" -> byTitle(c.title, "play", orAsk = true, instead = c.a, by = c.a, n = c.n)
                else -> set(null, c.a)
            }
            "by_who" -> DjDirector.voiceAsk(line("by_who")) { heard ->
                val who = heard?.let { VoiceCommandRules.whoSaid(it) }.orEmpty()
                when {
                    heard != null && MultiQueueRules.cancel(heard) -> reply("cancelled")
                    who.isEmpty() -> reply("which_unclear")
                    // (the whole of it said again: as a command)
                    else -> VoiceCommandRules.parse(heard!!).let { again -> if (again.kind == "ask" && again.b.startsWith("lot")) set(null, again.a, n = again.n) else set(null, who, n = c.n) }
                }
            }
            "surprise" -> set(null, null, "surprise")
            else -> reply("unknown")
        }
    }

    // ---- (8.4.33, the owner's) a set added outside the DJ: how many songs, and when it's over ----
    /** A set added to a queue outside the DJ: its songs (as queued: your own copies), and whether one has played yet. */
    private class Added(val name: String, val ids: Set<String>, var begun: Boolean = false)
    private val added = ArrayList<Added>()
    private var watching: Job? = null

    /** The set's songs added after the song that's on; the DJ says how many, and later, once its last song has played,
     *  that it's over and the queue goes back to what you had (so a song after it isn't taken for part of it). Not in
     *  the DJ (its sets are said as they begin), and not for a single song. */
    private fun addSet(songs: List<Track>, name: String) {
        val mine = runCatching { Music.localsOf(songs) }.getOrDefault(songs).distinctBy { it.id }
        addNext(songs)
        val n = mine.size
        if (n == 1) reply("set_count_one", name = name) else reply("set_count", name = name, n = n)
        if (n < 2) return
        added.removeAll { a -> a.ids.any { it in mine.map { t -> t.id } } }   // (a song in two sets: the newest has it)
        added += Added(name, mine.map { it.id }.toSet())
        if (watching?.isActive != true) watching = Music.scope.launch { watch() }
    }

    /** Every second while a set is waiting: as the song that's on leaves a set's songs for another, the set is over. */
    private suspend fun watch() {
        while (added.isNotEmpty()) {
            delay(1000)
            if (inDj) { added.clear(); break }   // the DJ took over: it says its own sets
            val cur = Music.current()
            val q = PlaybackCore.queue.map { it.id }.toSet()
            for (a in added.toList()) {
                val inIt = cur != null && cur.id in a.ids
                when {
                    inIt -> a.begun = true
                    !a.begun && a.ids.none { it in q } -> added.remove(a)   // taken out of the queue before it played
                    a.begun && (cur == null || PlaybackCore.ended) -> { added.remove(a); reply("set_done_last", name = a.name) }
                    a.begun -> { added.remove(a); reply("set_done", name = a.name) }
                }
            }
        }
    }

    /** The commands about the song that's on. */
    private val SONG_KINDS = setOf("what_playing", "what_album", "what_year", "what_tempo", "time_left", "what_mood", "about",
        "play_count", "mood_right", "mood_wrong", "queue_mood", "not_mood", "queue_lyrics", "queue_clean", "queue_cut",
        "queue_colour", "soundtrack", "not_soundtrack", "like", "unlike", "later", "library", "download", "more_like",
        "less_like", "never", "to_playlist", "again_later", "this_album", "this_artist", "radio", "restart", "seek")

    private fun andList(xs: List<String>) = if (xs.size <= 1) xs.joinToString() else xs.dropLast(1).joinToString(", ") + " and " + xs.last()

    /** A set (kind), or what was asked (ask), or one of the DJ's choosing. In the DJ: its next set, after this song. Elsewhere:
     *  added after this song (none of the last 300 songs played), the queue kept. n: that many songs of what was asked. */
    private fun set(kind: String?, ask: String?, key: String? = null, n: Int = 0) {
        // (9.2.6) an artist's name heard a little wrong is put right first, so the answer says the one that plays
        bg({ (ask ?: kind)?.let { HeardNames.right(it) } }) { r -> if (ask != null) setNow(kind, r ?: ask, key, n) else setNow(r ?: kind, null, key, n) }
    }
    private fun setNow(kind: String?, ask: String?, key: String?, n: Int) {
        val name = setName(kind, ask)
        if (inDj) {
            whenFree {
                DjDirector.djSetAfter(kind, ask, n = n, handsFree = true) { res ->
                    if (res == null) reply("not_found", name = name)
                    else reply(key ?: if (ask != null) "ask_dj" else "set_dj", name = name)
                }
            }
            return
        }
        val not = listOfNotNull(Music.current()) + PlaybackCore.queue.drop(PlaybackCore.index + 1).filter { it.queued }
        bg({ if (ask != null) Dj.ask(ask, n, not) else Dj.build(kind = kind) }) { b ->
            if (b == null || b.songs.isEmpty()) { reply("not_found", name = name); return@bg }
            Dj.usedOutside(b)
            addSet(b.songs, name)
        }
    }

    /** (9.2.4) Once the DJ isn't picking a set (20 seconds at most): asked while it was, it said it couldn't find it. */
    private fun whenFree(then: () -> Unit) {
        if (DjDirector.djBusy == null) { then(); return }
        PlaybackCore.step("hands-free: the DJ is picking a set, waiting for it")
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
            var w = 0
            while (DjDirector.djBusy != null && w < 20_000) { delay(200); w += 200 }
            then()
        }
    }

    private fun setName(kind: String?, ask: String?): String = when {
        ask != null -> ask.trim()
        kind == null -> "something new"
        kind.startsWith("mostplayedby:") -> "your most played " + kind.substringAfter(':')
        kind.startsWith("topby:") -> kind.removePrefix("topby:").let { "your top " + it.substringBefore(':') + " " + it.substringAfter(':') }
        kind.startsWith("loopsby:") -> "your most replayed " + kind.substringAfter(':')
        kind == "repeat" -> "what you've been listening to lately"
        else -> Dj.kindName(kind) ?: "that set"
    }

    /** "Play / add <song> by <artist> (next / at the end)": found among yours only (the device and your library). */
    private fun song(c: Cmd) {
        bg({ DjDirector.findSong(DjCommandRules.AddNext(c.a, c.b)) }) { s ->
            // (9.2.6) "<something misheard> songs by …", and no song of yours is called that: songs by them
            if (s == null && c.b.isNotBlank() && Regex("(?:^| )(?:songs|tracks|music)$").containsMatchIn(c.a)) { set(null, "songs by " + c.b); return@bg }
            if (s == null) { reply("not_found", name = c.a + if (c.b.isNotBlank()) " by " + c.b else ""); return@bg }
            place(s, when (c.kind) { "add_end" -> "end"; "add_next" -> "next"; else -> "play" })
        }
    }

    /** A song found, put where asked: "end" (the end of the queue), else (8.4.34, the owner's: "make sure that it does
     *  not skip the current playing song… it puts it next… and the DJ says… playing it after this song") right after the
     *  song that's on, "play" included; with nothing on, it plays. */
    private fun place(s: Track, how: String) {
        // (8.4.41, the owner's) a song asked for by name: Most searched (Wrapped) and the DJ's "Searched & asked for" (not
        // an album, a playlist or a set: those aren't songs asked for one by one)
        ListenLog.askedByVoice(listOf(s))
        when (how) {
            "end" -> { Music.enqueue(listOf(s), "queue", handsFree = true); reply("add_end", s) }
            else -> {
                val had = Music.current()
                addNext(listOf(s), now = how == "play")   // ("add <song> next" is always next)
                if (had == null || (how == "play" && playNow)) reply("play_song", s) else reply(if (how == "play") "play_after" else "add_next", s)
            }
        }
    }

    /** (8.4.34, the owner's: "if I ask you to play a song but don't give you an artist name… if there are multiple
     *  artists that have the same song name, which artist? It will name them out… if there is only one artist… it would
     *  just play the song") A song by its name alone: every song of that name of yours (the device and your library),
     *  one per artist. One: placed as asked. Several: the DJ names their artists and asks which, then listens. None:
     *  with orAsk ("play Radiohead", "play indie rock"), the words are asked of the DJ as a set; else not found. A name
     *  that's one of your artists' is taken as the artist (orAsk). (9.2.4) instead: what's asked of the DJ when no
     *  song is called exactly title ("more Owl City": Owl City); by: only that artist's songs are looked at. */
    private fun byTitle(title: String, how: String, orAsk: Boolean, instead: String? = null, by: String? = null, n: Int = 0) {
        bg({ songsTitled(title, orAsk, near = instead == null, by = by) }) { found ->
            val songs = found.orEmpty()
            when {
                songs.isEmpty() -> if (orAsk) set(null, instead ?: title, n = n) else reply("not_found", name = title)
                songs.size == 1 -> place(songs[0], how)
                else -> {
                    val names = songs.map { WholeArtists.lead(it.artist) }
                    DjDirector.voiceAsk(line("which_artist", song = songs[0].title, name = orList(names))) { heard ->
                        if (heard != null && MultiQueueRules.cancel(heard)) { reply("cancelled"); return@voiceAsk }
                        val i = heard?.let { VoiceCommandRules.whichOne(it, names) }
                        if (i == null) reply("which_unclear") else place(songs[i], how)
                    }
                }
            }
        }
    }

    /** (blocking) The songs of yours called title, one per artist (at most 5)
     *  (as your copy when you have it). Empty when title is one of your artists (with artistToo). */
    private fun songsTitled(title: String, artistToo: Boolean, near: Boolean = true, by: String? = null): List<Track> {
        // (8.4.34, the owner's) numbers either way: "5" is "Five"
        val want = SpokenNumbers.key(cleanTitle(title))
        if (want.isEmpty()) return emptyList()
        fun same(t: Track) = SpokenNumbers.key(cleanTitle(t.title)) == want
        // (8.4.35, the owner's) yours only (on the device and in your library), never your streaming service's others
        val mine = (runCatching { Music.mySongs() }.getOrDefault(emptyList()) + runCatching { StreamLibrary.songs() }.getOrDefault(emptyList()))
            .distinctBy { it.id }.filter { by == null || Music.creditsArtist(it, by) }
        if (artistToo && mine.any { SpokenNumbers.key(WholeArtists.lead(it.artist)) == want }) return emptyList()
        val own = mine.filter { same(it) || LibraryFind.titleKey(it.title) == LibraryFind.titleKey(title) }
            // (9.0.2, the owner's) none of just that title: the ones nearly it ("an american dream": Un-American Dream)
            .ifEmpty { if (near) LibraryFind.nearTitles(title, mine.map { LibraryFind.Song(it.title, it.artist) }).map { mine[it] } else emptyList() }
        PlaybackCore.step("songs of yours called \"${title.take(40)}\": ${own.size}")
        return own.distinctBy { norm(WholeArtists.lead(it.artist)) }.take(5)
    }

    private fun orList(xs: List<String>) = if (xs.size <= 1) xs.joinToString() else xs.dropLast(1).joinToString(", ") + " or " + xs.last()

    /** The rest of this song's album (your copy of it), after this song. */
    private fun thisAlbum(t: Track) {
        bg({
            val songs = runCatching { Music.albums() }.getOrDefault(emptyList()).firstOrNull { (_, ts) -> ts.any { Music.sameAlbum(it, t) } }?.second.orEmpty()
            val at = songs.indexOfFirst { it.title.equals(t.title, true) }
            (if (at >= 0) songs.drop(at + 1) else songs).filter { it.id != t.id }
        }) { songs ->
            if (songs.isNullOrEmpty()) reply("not_found", name = "the rest of this album") else { addNext(songs); reply("this_album") }
        }
    }

    /** More of this song's (lead) artist, of your songs, after this one. */
    private fun thisArtist(t: Track) {
        val who = WholeArtists.lead(t.artist)
        bg({
            val keys = runCatching { Dj.used }.getOrDefault(emptySet())   // (none of the last 300 played, when there are enough)
            val all = Music.mySongs().filter { it.id != t.id && Music.creditsArtist(it, who) }.let(StreamLibraryRules::once)
            val fresh = all.filter { !(TrackKey.of(it) inAny keys) }
            (if (fresh.size >= 5) fresh else all).shuffled().take(15)
        }) { songs ->
            if (songs.isNullOrEmpty()) reply("not_found", name = "more by $who") else addSet(songs, "more $who")
        }
    }

    /** An album of yours by name, after this song. (8.4.34, the owner's: "the same
     *  for if you ask it to play an album… if you don't give the name of the artist, it would ask you which one. Or if
     *  there was no duplicate, it would play the only album under that name.") With no artist said, every album of that
     *  name, one per artist: one is played; several, the DJ names their artists and asks which. */
    private fun album(title: String, artist: String) {
        bg({ albumsCalled(title, artist) }) { found ->
            val all = found.orEmpty()
            when {
                all.isEmpty() -> reply("not_found", name = title)
                all.size == 1 || artist.isNotBlank() -> queueAlbum(all[0])
                else -> {
                    val names = all.map { it.artist }
                    DjDirector.voiceAsk(line("which_album", song = all[0].title, name = orList(names))) { heard ->
                        val i = heard?.let { VoiceCommandRules.whichOne(it, names) }
                        if (i == null) reply("which_unclear") else queueAlbum(all[i])
                    }
                }
            }
        }
    }

    /** An album found: its name, its artist, and (blocking) its songs. */
    private class FoundAlbum(val title: String, val artist: String, val songs: () -> List<Track>)

    /** (blocking) The albums of yours called title (by artist, when said), one per
     *  artist, at most 5. */
    private fun albumsCalled(title: String, artist: String): List<FoundAlbum> {
        // (8.4.34, the owner's) numbers either way: words compared as digits
        fun sw(x: String) = searchWords(SpokenNumbers.digits(x))
        val words = sw(title)
        if (words.isEmpty()) return emptyList()
        val want = SpokenNumbers.key(cleanTitle(title))
        val aw = sw(artist)
        fun byArtist(name: String) = aw.isEmpty() || aw.all { it in sw(name) }
        val out = ArrayList<FoundAlbum>()
        // yours: the same name exactly first, else one holding every word said
        val mine = runCatching { Music.albums() }.getOrDefault(emptyList()).filter { (a, ts) -> ts.isNotEmpty() && byArtist(ts[0].artist) }
        val exact = mine.filter { (a, _) -> SpokenNumbers.key(cleanTitle(a.title)) == want }
        for ((a, ts) in exact.ifEmpty { mine.filter { (a, _) -> sw(a.title).containsAll(words) } })
            out += FoundAlbum(a.title, WholeArtists.lead(ts[0].artist)) { ts }
        // (8.4.35, the owner's) yours only: never an album of your streaming service's you haven't got
        return out.filter { it.artist.isNotBlank() || out.size == 1 }.distinctBy { norm(it.artist) }.take(5)
    }

    private fun queueAlbum(a: FoundAlbum) {
        bg({ val got = a.songs(); runCatching { Music.localsOf(got) }.getOrDefault(got) }) { songs ->
            if (songs.isNullOrEmpty()) reply("not_found", name = a.title)
            else { addNext(songs); reply("album", name = a.title) }
        }
    }

    /** A playlist of yours by name (shuffled, if said), after this song. */
    private fun playlist(said: String, shuffle: Boolean) {
        val lists = runCatching { Music.lists.all() }.getOrDefault(emptyList())
        val i = VoiceCommandRules.bestName(said, lists.map { it.name })
        val p = i?.let { lists[it] }
        if (p == null || p.tracks.isEmpty()) { reply("no_playlist", name = said); return }
        addNext(if (shuffle) p.tracks.shuffled() else p.tracks)
        reply("playlist", name = p.name)
    }

    /** This song into a playlist: the one named, or (none named) the DJ asks which and listens. */
    private fun toPlaylist(t: Track, named: String) {
        if (named.isBlank()) {
            DjDirector.voiceAsk(line("which_playlist")) { heard ->
                if (heard.isNullOrBlank()) return@voiceAsk
                toPlaylist(t, VoiceCommandRules.clean(heard).ifBlank { heard })
            }
            return
        }
        val lists = runCatching { Music.lists.all() }.getOrDefault(emptyList()).filter { it.discovery == null }
        val p = VoiceCommandRules.bestName(named, lists.map { it.name })?.let { lists[it] }
        if (p == null) { reply("no_playlist", name = named); return }
        val key = TrackKey.of(t)
        if (p.tracks.any { TrackKey.of(it).let { k -> k.song == key.song || k.stats == key.stats } }) { reply("already_in", name = p.name); return }
        Music.addToPlaylist(p.id, listOf(t))
        reply("to_playlist", name = p.name)
    }
}
