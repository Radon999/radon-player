package org.omarchy.music

import kotlinx.serialization.Serializable
import java.io.File

/** A diary of listening, kept on this device from 3.0 on, for Wrapped: each stretch of a song you heard, how long,
 *  where it was played from (a playlist of yours, an album, an artist, a search, the DJ, a radio…), whether that list
 *  was shuffled, which output the sound went to (the car, earbuds, a speaker, the PC) and whether you picked the song
 *  from search results. Music feeds it: [picked] when a list starts playing, [begin] when a song starts, [heard] as it
 *  plays. One line of JSON a song in listen-log.jsonl; the song playing now is kept in listen-open.json till it's done,
 *  so a closed app loses nothing. */
object ListenLog {
    @Serializable
    data class Entry(
        val t: Long,                      // when it started (seconds)
        val secs: Double = 0.0,           // how long it was heard
        val title: String = "", val artist: String = "", val album: String = "", val id: String = "",
        val from: String = "",            // the list's name ("Gym", "Search: daft punk", "Up next")
        val kind: String = "",            // playlist, album, artist, search, dj, radio, other
        val list: String = "",            // a playlist of yours: its id
        val shuffled: Boolean = false,
        val out: String = "",             // the output's name ("Sony WF-1000XM6", "Built-in speaker")
        val outKind: String = "",         // speaker, bluetooth, car, usb, wired…
        val search: Boolean = false,      // picked from search results
        val voice: Boolean = false,       // (8.4.41) asked for by name, hands-free (a song at a time, or multi-queue)
    )

    /** Seconds of a song less than this aren't written down (a tap past it). */
    const val MIN_SECS = 5.0

    private val lock = Any()
    private var open: Entry? = null
    private var savedAt = 0.0
    private var searchPick: String? = null   // the song id you just tapped in search results
    @Volatile private var recovered = false
    private val dir get() = Music.ctx.filesDir
    private val file get() = File(dir, "listen-log.jsonl")
    private val openFile get() = File(dir, "listen-open.json")

    // Songs you put in the queue (or Play next) from search results: they count as searched for when they play, as a
    // song tapped there does. (Many people never tap a search result: it would end the queue they are listening to.)
    // A song counts for the place you took it from. Put in the queue (or Play next) from a playlist, an album, an
    // artist's page or search results, it is that place's when it plays, whatever queue it joined (the DJ's too).
    // Queued twice (from search twice, say): each time counts when it plays, the places in the order they were queued.
    private val queuedFrom = HashMap<String, ArrayDeque<String>>()   // a song (its key): the lists it was queued from
    fun queued(tracks: List<Track>, listName: String) {
        if (listName.isBlank()) return
        synchronized(queuedFrom) {
            if (queuedFrom.size > 2000) queuedFrom.clear()
            for (t in tracks) queuedFrom.getOrPut(songKey(t).toString()) { ArrayDeque() }.addLast(listName)
        }
    }

    // (8.4.41, the owner's: "with hands-free, I almost never use the search bar… if I queue or multi-queue a song with
    // hands-free, it counts towards [Most searched]. If I tell you to play an album, or most played, etc., I don't want
    // it to count") A song asked for by name, hands-free: it counts as searched for when it plays, and as asked for by
    // voice (the DJ's set "Searched & asked for").
    private val voiceAsked = HashMap<String, Int>()   // a song (its key): how many times it was asked for and is still to play
    fun askedByVoice(tracks: List<Track>) = synchronized(voiceAsked) {
        if (voiceAsked.size > 2000) voiceAsked.clear()
        for (t in tracks) voiceAsked.merge(songKey(t).toString(), 1, Int::plus)
    }

    /** (blocking) The songs searched for (the search bar) or asked for by name, hands-free, and how many times each
     *  played that way: (title, artist) by [Stats.statsKey], most first. (8.4.41, the owner's: "the set will also include
     *  songs that you search for often, for people that don't have hands-free enabled") */
    fun voiceCounts(): List<Pair<Pair<String, String>, Int>> = runCatching {
        all().filter { it.search }.groupBy { Stats.statsKey(it.title, it.artist) }.map { (k, l) -> k to l.size }.sortedByDescending { it.second }
    }.getOrDefault(emptyList())

    // Radio and ∞ (autoplay) count only for the songs they themselves put in the queue: not for the song you picked
    // that the radio grew from, nor for anything you chose while a radio happened to be on.
    private val byRadio = HashSet<String>()
    fun radioAdded(tracks: List<Track>) = synchronized(byRadio) {
        if (byRadio.size > 4000) byRadio.clear()
        for (t in tracks) { byRadio += t.id; byRadio += songKey(t).toString() }
    }

    /** A list starts playing at song t (Music.playFrom), from the screen called listName: noted if it's a search. */
    fun picked(t: Track?, listName: String) {
        searchPick = if (t != null && listName.startsWith("Search: ")) t.id else null
    }

    /** A song starts: the one before it is written down, and this one opened with where it's played from now. */
    fun begin(t: Track) { runCatching { start(t) } }

    private fun start(t: Track) {
        if (!recovered) Music.bg({ recover() })
        close()
        // (you put it in the queue from somewhere: that place, whatever is playing around it)
        val key = songKey(t).toString()
        val took = synchronized(queuedFrom) { queuedFrom[key]?.let { q -> q.removeFirstOrNull().also { if (q.isEmpty()) queuedFrom.remove(key) } } }
        val radio = synchronized(byRadio) { byRadio.remove(key) or byRadio.remove(t.id) }
        val from = took ?: Music.queueName.ifEmpty { "Up next" }
        var kind = "other"; var list = ""
        val p = runCatching { Music.lists.all().firstOrNull { it.name == from } }.getOrNull()
        val fromSearch = took?.startsWith("Search: ") == true
        when {
            radio -> kind = "radio"                    // the radio (or ∞) put it there
            fromSearch -> kind = "search"
            took == null && Music.dj.on -> kind = "dj"
            from.startsWith("Search: ") -> kind = "search"
            p != null && p.tracks.any { it.id == t.id || songKey(it) == songKey(t) } -> { kind = "playlist"; list = p.id }
            t.album.isNotBlank() && norm(t.album) == norm(from) -> kind = "album"
            splitArtists(t.artist).any { norm(it) == norm(from) } -> kind = "artist"
        }
        val o = Music.outputNow
        val voice = synchronized(voiceAsked) { voiceAsked[key]?.let { n -> if (n <= 1) voiceAsked.remove(key) else voiceAsked[key] = n - 1; true } ?: false }
        val searched = fromSearch || searchPick == t.id || voice
        if (searched) searchPick = null
        open = Entry(now().toLong(), 0.0, t.title, t.artist, t.album, t.id, from, kind, list, Music.shuffled, o.label, o.kind, searched, voice)
        val k = kind
        Music.bg({ Signals.started(t, k) })   // a new song the DJ or autoplay brought: how it goes is written down
        savedAt = now()
    }

    /** A song left open when the app was closed last time: written down now (once a start). */
    private fun recover() { synchronized(lock) {
        if (recovered) return
        recovered = true
        readText(openFile)?.let { txt -> runCatching { JSON.decodeFromString(Entry.serializer(), txt) }.getOrNull() }?.let { e ->
            // (unless it was written down after all: the app closed between the two)
            val had = runCatching { file.takeIf { it.exists() }?.readLines()?.takeLast(50).orEmpty()
                .any { l -> runCatching { JSON.decodeFromString(Entry.serializer(), l) }.getOrNull()?.let { it.t == e.t && it.id == e.id } == true } }
                .getOrDefault(false)
            if (e.secs >= MIN_SECS && !had) runCatching { file.appendText(JSON.encodeToString(Entry.serializer(), e) + "\n") }
        }
        openFile.delete()
    } }

    /** seconds more of the song playing were heard. The output changed mid-song: the rest counts for the new one. */
    fun heard(seconds: Double) {
        // A song that started without [begin] (picked up where the app left off, then played): opened now
        val cur = runCatching { Music.current() }.getOrNull()
        if (cur != null && open?.id != cur.id) begin(cur)
        val e = open ?: return
        val o = runCatching { Music.outputNow }.getOrNull()
        if (o != null && o.label != e.out) {
            close()
            open = e.copy(t = now().toLong(), secs = 0.0, out = o.label, outKind = o.kind, search = false, voice = false)
        }
        open = open?.let { it.copy(secs = it.secs + seconds) }
        if (now() - savedAt > 30) {   // the song so far, in case the app is closed mid-song
            savedAt = now()
            val snap = open ?: return
            Music.bg({ synchronized(lock) { if (open?.t == snap.t) writeAtomic(openFile, JSON.encodeToString(Entry.serializer(), snap)) } })
        }
    }

    /** The song playing is written down (if it was heard long enough). */
    private fun close() {
        val e = open ?: return
        open = null
        Music.bg({ synchronized(lock) {
            if (e.secs >= MIN_SECS) file.appendText(JSON.encodeToString(Entry.serializer(), e) + "\n")
            openFile.delete()
        } })
    }

    /** (blocking, Sync) The diary as it's kept, every line. */
    fun syncText(): String = synchronized(lock) { readText(file).orEmpty() }

    /** (blocking, Sync) The other device's diary added: each stretch once, however often the two sync. */
    fun mergeIn(other: String) = synchronized(lock) {
        if (other.isBlank()) return@synchronized
        val mine = readText(file).orEmpty()
        val both = SyncMerge.mergeDiary(mine, other)
        if (both != SyncMerge.mergeDiary(mine, "")) writeAtomic(file, both)
    }

    /** (blocking) Everything written down, oldest first, with the song playing now so far. */
    fun all(): List<Entry> = synchronized(lock) {
        if (!recovered && open == null) recover()
        val out = ArrayList<Entry>()
        runCatching {
            if (file.exists()) file.forEachLine { line ->
                if (line.isNotBlank()) runCatching { JSON.decodeFromString(Entry.serializer(), line) }.getOrNull()?.let { out += it }
            }
        }
        open?.takeIf { it.secs >= MIN_SECS }?.let { out += it }
        // Put right as read ([ListenKindRules]): plays written down before the diary told a playlist from the
        // Playlists tab, and an artist's page from a radio
        val inLists = HashMap<String, MutableSet<String>>()   // a song's key: the playlists of yours it is in
        val sizes = HashMap<String, Int>()
        runCatching {
            for (p in Music.lists.all()) { sizes[p.id] = p.tracks.size; for (s in p.tracks) inLists.getOrPut(songKey(s).toString()) { HashSet() } += p.id }
        }
        fun lists(e: Entry): Set<String> = inLists[songKey(Track(e.id, title = e.title, artist = e.artist)).toString()] ?: emptySet()
        val sorted = out.sortedBy { it.t }
        // Each sitting from the Playlists tab (one song after another, under a quarter of an hour between): its playlist
        val sitting = arrayOfNulls<String>(sorted.size)
        var i = 0
        while (i < sorted.size) {
            if (!ListenKindRules.fromPlaylistsTab(sorted[i].kind, sorted[i].from)) { i++; continue }
            var j = i
            while (j + 1 < sorted.size && ListenKindRules.fromPlaylistsTab(sorted[j + 1].kind, sorted[j + 1].from) &&
                sorted[j + 1].t - (sorted[j].t + sorted[j].secs) < 900) j++
            val pick = ListenKindRules.sittingPlaylist((i..j).map { lists(sorted[it]) }) { sizes[it] ?: 0 }
            for (x in i..j) sitting[x] = pick
            i = j + 1
        }
        sorted.mapIndexed { x, e ->
            val (kind, list) = ListenKindRules.fix(e.kind, e.list, e.from, splitArtists(e.artist), e.album,
                sitting[x]?.takeIf { it in lists(e) })
            if (kind == e.kind && list == e.list) e else e.copy(kind = kind, list = list)
        }
    }

    /** (9.2.5) These stretches, a song that went on on another output as one ([ListenKindRules.goesOn]): one a play. */
    fun songs(es: List<Entry>): List<Entry> {
        val out = ArrayList<Entry>(es.size); var last: Entry? = null   // the stretch the one before ended with
        for (e in es) {
            val l = last
            if (l != null && l.title == e.title && l.artist == e.artist && l.id == e.id && ListenKindRules.goesOn(l.t, l.secs, l.out, e.t, e.out))
                out[out.lastIndex] = out.last().let { it.copy(secs = it.secs + e.secs) }
            else out += e
            last = e
        }
        return out
    }

    /** (blocking) When the diary begins (seconds), or 0 when it's empty. */
    fun since(): Long = all().firstOrNull()?.t ?: 0L
}
