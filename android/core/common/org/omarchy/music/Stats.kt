package org.omarchy.music

import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import java.io.File

/** Every play added up, from wherever you played it: every scrobble on Last.fm (all time), plus
 *  every play in your Spotify and Apple Music imports, and without Last.fm, the plays here. Most played, the Artists tab and the artist pages show these; the desktop adds
 *  them up the same way. Added up again in the background when they're older than [FOR]
 *  seconds or what goes into them changed, and kept between starts. */
object Stats {
    @Serializable
    data class Song(val title: String, val artist: String, val album: String = "", val thumb: String = "",
                    val plays: Int = 0, val lastfm: Int = 0, val spotify: Int = 0, val here: Int = 0, val apple: Int = 0,
                    val deezer: Int = 0)

    @Serializable
    data class ArtistPlays(val name: String, val plays: Int = 0, val lastfm: Int = 0, val spotify: Int = 0,
                           val here: Int = 0, val thumb: String = "", val apple: Int = 0, val deezer: Int = 0)

    /** Listening time over a period: the desktop's ListenTime. */
    @Serializable
    data class Time(val secs: Long = 0, val hours: List<Long> = List(24) { 0L }, val days: List<Long> = List(7) { 0L },
                    val artists: List<Pair<String, Long>> = emptyList(), val albums: List<Triple<String, String, Long>> = emptyList(),
                    val albumKeys: List<String> = emptyList(), val songs: List<SongTime> = emptyList())

    /** A song's listening time (Most played › Songs time). */
    @Serializable
    data class SongTime(val title: String, val artist: String, val album: String = "", val secs: Long = 0)

    /** A song or artist reaching 100, 250, 500, 1,000… plays (at: when it was seen; 0: it already had, at the first count). */
    @Serializable
    data class Milestone(val what: String, val key: String, val name: String, val artist: String, val plays: Int, val at: Long)

    @Serializable
    private data class Saved(val songs: List<Song> = emptyList(), val artists: List<ArtistPlays> = emptyList(),
                             val built: Double = 0.0, val sig: String = "",
                             val periods: Map<String, List<Song>> = emptyMap(),
                             val time: Map<String, Time> = emptyMap(), val milestones: List<Milestone> = emptyList(),
                             // Songs of one name told apart (PlaysApart): "title\u0000artist" (their key) -> versions, the main one first
                             val apart: Map<String, List<List<String>>> = emptyMap(),
                             // when each song was last played, under the key its plays are counted under ("title\u0000artist")
                             val lastAt: Map<String, Long> = emptyMap(),
                             // (9.0.5) the plays just sent to Last.fm that these counts have in them already ([LivePlays])
                             val live: List<Long> = emptyList())

    /** When each song was last played, anywhere (Last.fm, your imports, here), under the very key its plays are counted
     *  under (your merges, your copies' names, the album split: [PlaysApart.playKey] finds your song's). */
    @Volatile var lastAt: Map<Pair<String, String>, Long> = emptyMap()
        private set
    private fun lastOf(saved: Map<String, Long>) = saved.entries.associate { (k, v) -> (k.substringBefore('\u0000') to k.substringAfter('\u0000')) to v }

    private fun apartOf(saved: Map<String, List<List<String>>>) = saved.entries.associate { (k, v) -> k.substringBefore('\u0000') to k.substringAfter('\u0000') to v }

    /** Most played over the last so many days (and all time): the desktop's STATS_PERIODS. */
    val PERIODS = linkedMapOf("week" to 7, "month" to 30, "year" to 365)

    const val FOR = 600          // seconds the counts are good for

    var songs by mutableStateOf(listOf<Song>())            // most played first
        private set
    var artists by mutableStateOf(listOf<ArtistPlays>())   // most played first
        private set
    /** "week", "month", "year" -> songs as [songs], from those days' plays (the ones with a time). */
    var periods by mutableStateOf(mapOf<String, List<Song>>())
        private set
    var time by mutableStateOf(mapOf<String, Time>())   // "week", "month", "year", "all" -> listening time
        private set
    var milestones by mutableStateOf(listOf<Milestone>())   // newest first
        private set
    var busy by mutableStateOf(false)
        private set
    private var built = 0.0
    /** How old the counts are, in seconds (never made: very). */
    val ageS: Double get() = now() - built
    private var sig = ""
    @Volatile private var again = false   // a recount was asked for while one ran
    private lateinit var ctx: Ctx
    private val file get() = File(ctx.filesDir, "stats.json")

    fun init(c: Ctx) {
        ctx = appCtx(c)
        Music.bg({ readText(file)?.let { runCatching { JSON.decodeFromString(Saved.serializer(), it) }.getOrNull() } }) { s, _ ->
            if (s != null && songs.isEmpty()) { songs = s.songs; artists = s.artists; periods = s.periods; built = s.built; sig = s.sig
                time = s.time; milestones = s.milestones; PlaysApart.split = apartOf(s.apart); lastAt = lastOf(s.lastAt); counted += s.live }
            catchUp()
        }
    }

    private fun inputs() = listOf("v13", runCatching { Music.artistPicks.toSortedMap().toString() }.getOrDefault(""),
        runCatching { Music.albumPicks.toSortedMap().toString() }.getOrDefault(""),
        runCatching { YourCopies.picks().toSortedMap().toString() }.getOrDefault(""), if (LastFm.connected) LastFm.user else "", SpotifyHistory.count, OtherPlays.count, AppleHistory.count,
        if (LastFm.connected) 0 else Music.plays.items.values.sumOf { it.plays }).joinToString("|")

    /** Where the counts come from, for the label over Most played. */
    val sources: List<String> get() {
        val top = songs.take(200)
        return listOfNotNull("Last.fm".takeIf { top.any { it.lastfm > 0 } }, "Spotify".takeIf { top.any { it.spotify > 0 } },
            *(if (top.any { it.deezer > 0 }) OtherPlays.names.toTypedArray() else emptyArray<String>()),
            "Apple Music".takeIf { top.any { it.apple > 0 } }, "here".takeIf { top.any { it.here > 0 } })
    }

    /** (9.0.5) How many times the plays were added up again, whether or not that changed anything ([songs] stays the very
     *  same list when it didn't, so it can't be asked), and why the last time failed (null: it didn't). */
    var recounts by mutableStateOf(0)
        private set
    @Volatile var failed: Throwable? = null
        private set
    @Volatile private var quickNext = false

    /** Add them up again, off the main thread, if they're stale. kept: from what this device has already, Last.fm not
     *  asked first (9.0.5: a merge only moves plays that are here, so it never waits for the internet, or fails with it);
     *  Last.fm is then asked as usual the next time they're stale. */
    fun refresh(force: Boolean = false, kept: Boolean = false) {
        if (!::ctx.isInitialized) return
        // Asked for while one is running (a merge made during the recount of the merge before it): run once that one
        // is done. It was dropped, so the second merge changed nothing on the screen until something else recounted.
        if (busy) { if (force) { if (!again) quickNext = kept else if (!kept) quickNext = false; again = true }; return }
        if (!(force || sig != inputs() || now() - built > FOR)) return
        busy = true
        val was = built
        Music.bg({ build(kept) }) { s, err ->
            busy = false
            failed = err; recounts++
            if (again) { again = false; val quick = quickNext; Music.scope.launch { refresh(force = true, kept = quick) } }
            if (s != null) {
                songs = s.songs; artists = s.artists; periods = s.periods; built = s.built; sig = s.sig; time = s.time; milestones = s.milestones
                PlaysApart.split = apartOf(s.apart); lastAt = lastOf(s.lastAt)
                counted.clear(); counted += s.live
                if (kept && was > 0) built = was   // (Last.fm is as old as it was)
                runCatching { Music.prunePictures() }
            }
            else {
                built = now() - FOR + 120   // try again in two minutes (not straight away)
                sig = inputs()
                logWarn("stats", err)
            }
            catchUp()   // (a play that came while they were being counted)
            Music.musicVersion++
        }
    }

    /** (blocking) Every play Last.fm has, with the ones just sent that its list doesn't show yet. */
    private fun lastFmPlays(kept: Boolean = false): List<SpotifyHistory.Play> {
        // (9.0.5) Last.fm not answering, or refusing: the plays read from it before, rather than no count at all (every
        // merge, rename and Refresh did nothing until it answered again, and said nothing about it)
        val had = if (kept) Wrapped.keptScrobbles(ctx) else emptyList()
        val rows = had.ifEmpty { try { Wrapped.allScrobbles(ctx) } catch (e: Exception) {
            logWarn("stats: Last.fm", e); Wrapped.keptScrobbles(ctx).ifEmpty { throw e } } }
        val read = rows.map { SpotifyHistory.Play(it.t, it.artist, it.title, it.album) }
        val new = LivePlays.notIn(read.mapTo(HashSet(read.size * 2)) { it.t })
        return if (new.isEmpty()) read else read + new.map { SpotifyHistory.Play(it.t, it.artist, it.title, it.album) }
    }

    /** The live plays that are in the counts shown (their times). (the main thread) */
    private val counted = HashSet<Long>()
    /** The live plays the counts shown haven't got: counted now. (the main thread) */
    private fun catchUp() {
        Music.bg({ LivePlays.all() }) { l, _ -> if (!l.isNullOrEmpty() && LastFm.connected) addLive(l) }
    }

    /** (9.0.5, the owner's: "I let it go entirely through, it still did not count as a play") A play just sent to Last.fm:
     *  counted at once, for the very song and artist it will be when the plays are next added up. */
    fun heard(play: LivePlayRules.Live) {
        if (!::ctx.isInitialized || !LastFm.connected || !LivePlays.add(play)) return
        Music.scope.launch { addLive(listOf(play)) }
    }

    /** (the main thread) These plays added to the counts shown. */
    private fun addLive(sent: List<LivePlayRules.Live>) {
        val plays = sent.filter { it.t !in counted }
        if (plays.isEmpty()) return
        if (built <= 0.0) return   // (nothing read or added up yet: they're in the first count, or added once it's read)
        if (busy) return   // (they're in the count that's running, or added right after it: [catchUp])
        val was = songs; val people = artists; val some = periods; val split = PlaysApart.split; val last = lastAt; val at = built
        Music.bg({ plusPlays(was, people, some, split, last, plays) }) { r, _ ->
            if (r == null) return@bg
            // (the counts changed meanwhile: added up anew, or another play: on top of those)
            if (built != at || songs !== was) { if (built == at) addLive(plays); return@bg }
            plays.forEach { counted += it.t }
            if (r.split != null) PlaysApart.split = r.split
            songs = r.songs; artists = r.artists; periods = r.periods; lastAt = r.lastAt
            Music.musicVersion++
        }
    }

    internal class Plus(val songs: List<Song>, val artists: List<ArtistPlays>, val periods: Map<String, List<Song>>,
                        val split: Map<Pair<String, String>, List<List<String>>>?, val lastAt: Map<Pair<String, String>, Long>)

    /** (blocking) The counts with these plays in them: each one more play of its song (by its album: [PlaysApart]) and of its
     *  artist, all time and in the periods; a song or artist never played before comes in. */
    internal fun plusPlays(songs0: List<Song>, artists0: List<ArtistPlays>, periods0: Map<String, List<Song>>,
                           split0: Map<Pair<String, String>, List<List<String>>>, lastAt0: Map<Pair<String, String>, Long>,
                           plays: List<LivePlayRules.Live>, asYours: (String, String) -> Pair<String, String>? = YourCopies.renamer()): Plus {
        var songs = songs0; var artists = artists0; var periods = periods0; var split = split0; val lastAt = HashMap(lastAt0)
        for (p in plays) {
            val (t, a) = sameSong(p.title, p.artist).let { asYours(it.first, it.second) ?: it }.let { (x, y) ->
                x to (runCatching { Music.artistPicks[pairKey(y)] }.getOrNull()?.ifEmpty { null } ?: y) }
            val on = onto(p.title, p.artist, p.album)
            // (a song with no plays so far: its album is its main one from here on, as when they're all added up)
            val k0 = statsKey(t, a)
            if (k0 !in split && on.isNotBlank() && !PlaysApart.ownSingle(p.title, on)) split = split + (k0 to listOf(listOf(PlaysApart.albumKey(on))))
            val (sk, ak) = countKeys(asYours, split)(p.title, p.artist, p.album)
            fun List<Song>.plus1(): List<Song> {
                val i = indexOfFirst { it.title.isNotEmpty() && statsKey(it.title, it.artist).first == sk.first &&
                    PlaysApart.key(statsKey(it.title, it.artist), it.title, it.artist, it.album, split) == sk }
                val now = if (i >= 0) toMutableList().also { l -> l[i] = l[i].copy(plays = l[i].plays + 1, lastfm = l[i].lastfm + 1) }
                    else this + Song(t, a, on, plays = 1, lastfm = 1)
                return now.sortedByDescending { it.plays }
            }
            songs = songs.plus1()
            periods = periods.mapValues { (_, l) -> l.plus1() }
            val i = artists.indexOfFirst { resolvedKey(it.name) == ak }
            artists = (if (i >= 0) artists.toMutableList().also { l -> l[i] = l[i].copy(plays = l[i].plays + 1, lastfm = l[i].lastfm + 1) }
                else artists + ArtistPlays(resolver()(a).ifEmpty { leadArtist(a).ifEmpty { a } }, plays = 1, lastfm = 1)).sortedByDescending { it.plays }
            lastAt.merge(sk, p.t) { x, y -> maxOf(x, y) }
        }
        return Plus(songs, artists, periods, split.takeIf { it !== split0 }, lastAt)
    }

    private fun build(kept: Boolean = false): Saved {
        val sig = inputs()
        val fm = LastFm.connected
        val scrobbles = if (fm) lastFmPlays(kept) else emptyList()
        val here = if (fm) emptyList() else Music.plays.items.values.map { it.track to it.plays }
        // (the plays here with their times, for the periods and the listening times: without Last.fm they are the only
        // record of what you played in this app, and they were left out of both)
        val hereEntries = if (fm) emptyList() else Music.plays.items.values.toList()
        val hereTimed = hereEntries.flatMap { e -> e.at.map { SpotifyHistory.Play(it, e.track.artist, e.track.title, e.track.album) } }
        // Spotify's and Apple Music's imports: every play in them (from 30 seconds, as Spotify counts a
        // stream), added to Last.fm's, even where Spotify scrobbled to Last.fm too.
        val spotify = SpotifyHistory.plays; val apple = AppleHistory.timed(); val deezer = OtherPlays.all
        // A song a history has under someone who isn't on your file of it (an unreleased song under an uploader's name):
        // its plays are your file's, under its own name and artist. Worked out once per song.
        val asYours = YourCopies.renamer()
        // Every song by its album too (PlaysApart): a play is a song's only when its title, artist and album are the song's
        val (s, a, apart) = combine(scrobbles, spotify, here, apple, AppleHistory.rows.filter { it.t <= 0 }, deezer, asYours)
        val mains = apart.mapValues { it.value[0][0] }
        // This week's, month's and year's: the plays with a time (scrobbles, Spotify's, Apple Music's timed ones).
        val thumbs = s.associate { statsKey(it.title, it.artist) to it.thumb }
        val periods = PERIODS.mapValues { (_, days) ->
            val start = (now() - days * 86400L).toLong()
            combine(scrobbles.filter { it.t >= start }, spotify.filter { it.t >= start },
                hereEntries.mapNotNull { e -> e.at.count { it >= start }.takeIf { it > 0 }?.let { e.track to it } }, apple.filter { it.t >= start },
                deezer = deezer.filter { it.t >= start }, asYours = asYours, mains = mains).first   // (every song: past 5,000 a year's artist and mood totals had come out short)
                .map { if (it.thumb.isEmpty()) it.copy(thumb = thumbs[statsKey(it.title, it.artist)] ?: "") else it }
        }
        // (9.0.4) two songs of one name: each its own time, by its own length
        val names = runCatching { SongsApart.of(apart) }.getOrDefault(NamesApart())
        val lengths = runCatching { Music.mySongs().filter { it.duration > 0 }.associate { names.key(it) to it.duration } }.getOrDefault(emptyMap())
        val time = listenTime(scrobbles + spotify + apple + deezer + hereTimed, lengths, names)
        // Each milestone dated by the play that got it there (Wrapped shows a year's).
        val timedPlays = scrobbles + spotify + apple + deezer + hereTimed
        // (each play under the very key it was counted under: your merges, your copies' names, the album it's on, the
        // artist it's counted for. They were grouped by the plays' own names, so a merged song's or artist's times were
        // short and its milestones came out undated, or dated today)
        val keys = countKeys(asYours, apart)
        val songTimes = HashMap<Pair<String, String>, MutableList<Long>>(); val artistTimes = HashMap<String, MutableList<Long>>()
        for (p in timedPlays) {
            if (p.t <= 0) continue
            val (sk, ak) = keys(p.title, p.artist, p.album)
            songTimes.getOrPut(sk) { ArrayList() } += p.t
            artistTimes.getOrPut(ak) { ArrayList() } += p.t
        }
        val out = Saved(s, a, now(), sig, periods, time, newMilestones(s, a, milestones, songTimes, artistTimes, apart),
            apart.entries.associate { (k, v) -> "${k.first}\u0000${k.second}" to v },
            songTimes.entries.associate { (k, ts) -> "${k.first}\u0000${k.second}" to ts.max() },
            if (fm) scrobbles.mapTo(HashSet()) { it.t }.let { have -> LivePlays.all().map { it.t }.filter { it in have } } else emptyList())
        writeAtomic(file, JSON.encodeToString(Saved.serializer(), out))
        return out
    }

    /** (blocking) For Remembered merges: under each of these notes' keys (a song's [songPickKey], a song on an album's
     *  [albumPlayKey], or a song's every-album key), the name its plays really have (the one most of them carry) and how
     *  many plays there are, read from every source as it is before any merge. */
    fun namesUnder(keys: Set<String>): Map<String, Pair<String, Int>> {
        if (keys.isEmpty()) return emptyMap()
        val fm = LastFm.connected
        val plays = (if (fm) lastFmPlays(kept = true) else emptyList()) +
            SpotifyHistory.plays + AppleHistory.timed() + OtherPlays.all
        val counted = HashMap<Triple<String, String, String>, Int>()
        for (p in plays) counted.merge(Triple(p.title, p.artist, p.album), 1, Int::plus)
        for (r in AppleHistory.rows) if (r.t <= 0) counted.merge(Triple(r.title, r.artist, r.album), r.count, Int::plus)
        if (!fm) for (e in Music.plays.items.values) counted.merge(Triple(e.track.title, e.track.artist, e.track.album), e.plays, Int::plus)
        val names = HashMap<String, HashMap<String, Int>>()
        for ((k, n) in counted) {
            val (title, artist, album) = k
            if (title.isBlank()) continue
            val song = songPickKey(title, artist)
            for (key in listOf(song, song + "|*", albumPlayKey(title, artist, album))) if (key in keys)
                names.getOrPut(key) { HashMap() }.merge(if (key == song || key.endsWith("|*")) "$title — $artist" else "$title — $artist (on $album)", n, Int::plus)
        }
        return names.mapValues { (_, m) -> m.maxByOrNull { it.value }!!.key to m.values.sum() }
    }

    /** (blocking) Every name (title, artist) a play has in your histories, as they have it. */
    fun playedNames(): Set<Pair<String, String>> {
        val out = HashSet<Pair<String, String>>()
        if (LastFm.connected) lastFmPlays(kept = true).forEach { out += it.title to it.artist }
        for (l in listOf(SpotifyHistory.plays, AppleHistory.timed(), OtherPlays.all)) l.forEach { out += it.title to it.artist }
        AppleHistory.rows.forEach { out += it.title to it.artist }
        return out
    }

    /** Whether the plays are being added up now (a merge's recount). */
    val counting: Boolean get() = busy

    /** The key of one count for [rawGroups]: its song (as counted) and its album as plays are grouped ("" for none). */
    fun groupKey(title: String, artist: String, albumKey: String) = statsKey(title, artist).let { "${it.first}|${it.second}|$albumKey" }

    /** (blocking) Every play as your histories have it (its own name, artist and album, and how many), under the count
     *  it is added to now ([groupKey]), after your merges, your copies' names and your artist merges. A count shows
     *  the name it ends up with; a merge has to be written under the names the plays came with, and Duplicates says
     *  from these why a merged row is still there. */
    fun rawGroups(): Map<String, Map<Triple<String, String, String>, Int>> {
        val fm = LastFm.connected
        val plays = (if (fm) lastFmPlays(kept = true) else emptyList()) +
            SpotifyHistory.plays + AppleHistory.timed() + OtherPlays.all
        val counted = HashMap<Triple<String, String, String>, Int>()
        for (p in plays) counted.merge(Triple(p.title, p.artist, p.album), 1, Int::plus)
        for (r in AppleHistory.rows) if (r.t <= 0) counted.merge(Triple(r.title, r.artist, r.album), r.count, Int::plus)
        if (!fm) for (e in Music.plays.items.values) counted.merge(Triple(e.track.title, e.track.artist, e.track.album), e.plays, Int::plus)
        val asYours = runCatching { YourCopies.renamer() }.getOrNull()
        val picks = runCatching { Music.artistPicks }.getOrDefault(emptyMap())
        fun moved(a: String) = if (picks.isEmpty()) a else picks[pairKey(a)]?.ifEmpty { null } ?: a
        val out = HashMap<String, HashMap<Triple<String, String, String>, Int>>()
        for ((k, n) in counted) {
            val (title, artist, album) = k
            if (title.isBlank() || artist.isBlank() || n <= 0) continue
            val (t, a) = sameSong(title, artist).let { asYours?.invoke(it.first, it.second) ?: it }
            val on = onto(title, artist, album)
            val v = if (PlaysApart.ownSingle(title, on)) "" else PlaysApart.albumKey(on)
            out.getOrPut(groupKey(t, moved(a), v)) { HashMap() }.merge(k, n, Int::plus)
        }
        return out
    }

    /** The song and the album a play counts for now, after your merges (for [rawGroups]' readers). */
    fun countsAs(title: String, artist: String, album: String): Triple<String, String, String> =
        sameSong(title, artist).let { Triple(it.first, it.second, onto(title, artist, album)) }

    private class Counts(val title: String, val artist: String, var album: String, var thumb: String) {
        var lastfm = 0; var spotify = 0; var here = 0; var apple = 0; var deezer = 0
        val plays get() = lastfm + spotify + here + apple + deezer
        fun add(o: Counts) { lastfm += o.lastfm; spotify += o.spotify; here += o.here; apple += o.apple; deezer += o.deezer; if (thumb.isEmpty()) thumb = o.thumb }
    }

    val MILESTONES = listOf(100, 250, 500, 1000, 2500, 5000, 10000, 25000, 50000, 100000)

    /** When a play count got to level: times are the plays with a time; the rest of total (plays with no time) count
     *  as before them all (0). Null: not yet. */
    internal fun reachedAt(total: Int, times: List<Long>, level: Int): Long? {
        if (total < level) return null
        var got = total - times.size
        if (got >= level) return 0
        for (t in times.sorted()) { got++; if (got >= level) return t }
        return 0
    }

    /** Milestones: a song or artist reaching 100, 250, 500, 1,000… plays, each with when it got there (from the plays'
     *  own times, so Wrapped can show a year's). One reached by plays with no time is dated now, or 0 on the first count. */
    internal fun newMilestones(songs: List<Song>, artists: List<ArtistPlays>, old: List<Milestone>,
                               songTimes: Map<Pair<String, String>, List<Long>> = emptyMap(),
                               artistTimes: Map<String, List<Long>> = emptyMap(),
                               apart: Map<Pair<String, String>, List<List<String>>> = emptyMap()): List<Milestone> {
        val seen = old.associateBy { Triple(it.what, it.key, it.plays) }
        val first = old.isEmpty()
        val nowS = now().toLong()
        val out = ArrayList<Milestone>()
        fun check(what: String, key: String, name: String, artist: String, plays: Int, times: List<Long>) {
            for (level in MILESTONES) {
                var at = reachedAt(plays, times, level) ?: return
                if (at == 0L && !first) at = seen[Triple(what, key, level)]?.at ?: nowS
                out += Milestone(what, key, name, artist, level, at)
            }
        }
        // Every song and artist: one under the first level (100 plays) has none, so this is all that reached one
        songs.filter { it.plays >= MILESTONES.first() }.forEach {
            // (a song of one name on two albums: each its own, PlaysApart)
            val k = PlaysApart.key(statsKey(it.title, it.artist), it.title, it.artist, it.album, apart)
            check("song", k.toList().joinToString("|"), it.title, it.artist, it.plays, songTimes[k].orEmpty())
        }
        artists.filter { it.plays >= MILESTONES.first() }.forEach {
            check("artist", artistKey(it.name), it.name, "", it.plays, (artistTimes[resolvedKey(it.name)] ?: artistTimes[artistKey(it.name)]).orEmpty())
        }
        return out.sortedWith(compareBy({ -it.at }, { -it.plays }))
    }

    /** The milestones you haven't hidden from your stats (a song, its artist or the artist hidden: left out). */
    fun shownMilestones(): List<Milestone> = if (!StatHides.any) milestones else milestones.filter {
        if (it.what == "artist") !StatHides.artist(it.name) else !StatHides.play(it.name, it.artist, "")
    }

    /** The milestones reached from start to end (start 0: ever), the highest of each song's and artist's, biggest first. */
    fun periodMilestones(start: Long, end: Long, n: Int = 6): List<Milestone> =
        shownMilestones().filter { if (start == 0L) true else it.at in start until end }
            .groupBy { it.what to it.key }.values.map { g -> g.maxBy { it.plays } }
            .sortedWith(compareBy({ -it.plays }, { it.what != "artist" }, { -it.at })).take(n)

    /** Listening time over each period (and all time): a play's length is what Spotify or Apple say it played, else the
     *  song's own length (your copy), else 3½ minutes. */
    internal fun listenTime(plays: List<SpotifyHistory.Play>, lengths: Map<Pair<String, String>, Double>,
                            names: NamesApart = NamesApart()): Map<String, Time> {
        val resolve = resolver()
        val since = PERIODS.mapValues { (_, d) -> now() - d * 86400L } + ("all" to 0.0)
        class Acc { var secs = 0.0; val hours = DoubleArray(24); val days = DoubleArray(7)
            val artists = HashMap<String, Double>(); val albums = HashMap<String, Double>(); val names = HashMap<String, Any>()
            val songs = HashMap<Pair<String, String>, Double>(); val songNames = HashMap<Pair<String, String>, SongTime>()
            val called = HashMap<String, HashMap<String, Int>>() }
        val acc = since.mapValues { Acc() }
        for (p0 in plays) {
            if (p0.t <= 0) continue
            val p = sameSong(p0.title, p0.artist).let { (t, a) -> p0.copy(title = t, artist = a, album = onto(p0.title, p0.artist, p0.album)) }
            val sk = names.key(p.title, p.artist, p.album)
            val secs = if (p.ms > 30_000) p.ms / 1000.0 else lengths[sk] ?: 210.0
            val lead = resolve(p.artist).ifEmpty { splitArtists(p.artist).firstOrNull() ?: p.artist }; val ak = resolvedKey(lead)
            val (base, ed) = albumEdition(p.album)
            val bk = if (p.album.isNotBlank()) norm(cleanTitle(base)) + "|" + ak else ""
            val d = java.time.Instant.ofEpochSecond(p.t).atZone(java.time.ZoneId.systemDefault())
            for ((k, start) in since) {
                if (p.t < start) continue
                val x = acc[k]!!
                x.secs += secs; x.hours[d.hour] += secs; x.days[d.dayOfWeek.value - 1] += secs
                x.artists.merge(ak, secs, Double::plus); x.names.putIfAbsent(ak, lead)
                x.called.getOrPut(ak) { HashMap() }.merge(lead, 1, Int::plus)
                x.songs.merge(sk, secs, Double::plus); x.songNames.putIfAbsent(sk, SongTime(p.title, p.artist, p.album))
                if (bk.isNotEmpty()) {
                    x.albums.merge(bk, secs, Double::plus)
                    if (ed.isNotEmpty() || bk !in x.names) x.names[bk] = p.album to lead
                }
            }
        }
        for (x in acc.values) for ((ak, names) in x.called) x.names[ak] = names.maxByOrNull { it.value }?.key ?: x.names[ak] as String
        return acc.mapValues { (_, x) ->
            Time(x.secs.toLong(), x.hours.map { it.toLong() }, x.days.map { it.toLong() },
                x.artists.entries.sortedByDescending { it.value }.take(300).map { (x.names[it.key] as String) to it.value.toLong() },
                x.albums.entries.sortedByDescending { it.value }.take(300).map { e ->
                    val n = x.names[e.key] as Pair<*, *>; Triple(n.first as String, n.second as String, e.value.toLong()) },
                x.albums.entries.sortedByDescending { it.value }.take(300).map { it.key },
                x.songs.entries.sortedByDescending { it.value }.take(500).map { x.songNames[it.key]!!.copy(secs = it.value.toLong()) })
        }
    }

    /** A song across Last.fm, Spotify, Apple Music and here: its name and lead artist, tidied
     *  (feat., & and x credits, remaster notes left out). The desktop's stats_key. */
    fun statsKey(title: String, artist: String): Pair<String, String> = org.omarchy.music.statsKey(title, artist)

    private fun MutableMap<Pair<String, String>, Counts>.count(title: String, artist: String, album: String, thumb: String,
                                                                 n: Int, source: String, key: Pair<String, String>? = null) {
        if (title.isBlank() || artist.isBlank() || n <= 0) return
        val c = getOrPut(key ?: statsKey(title, artist)) { Counts(title, artist, album, thumb) }
        when (source) { "lastfm" -> c.lastfm += n; "spotify" -> c.spotify += n; "apple" -> c.apple += n; "deezer" -> c.deezer += n; else -> c.here += n }
        if (c.album.isEmpty()) c.album = album
        if (c.thumb.isEmpty()) c.thumb = thumb
    }

    /** The counts from each source, put together: (songs, artists, each song's albums), most played first.
     *  Every play counts for its song on its album (PlaysApart): one name and artist on two albums is two songs, each
     *  with its own plays. The album played most (mains' for it, when given: the all-time one, for a period) keeps the
     *  song's own key, with the plays that came with no album. An album's editions are one album ([albumBase]). */
    internal fun combine(scrobbles: List<SpotifyHistory.Play>, spotify: List<SpotifyHistory.Play>, here: List<Pair<Track, Int>>,
                         apple: List<SpotifyHistory.Play> = emptyList(),
                         appleTotals: List<AppleHistory.Row> = emptyList(),
                         deezer: List<SpotifyHistory.Play> = emptyList(),
                         asYours: (String, String) -> Pair<String, String>? = { _, _ -> null },
                         mains: Map<Pair<String, String>, String> = emptyMap()): Triple<List<Song>, List<ArtistPlays>, Map<Pair<String, String>, List<List<String>>>> {
        val songs = LinkedHashMap<Pair<String, String>, Counts>()
        val albumsOf = HashMap<Pair<String, String>, LinkedHashSet<String>>()   // each song's albums, as its plays have them
        // An artist you merged into another (Merge into…, Similar artists): their songs' plays go with them too.
        val picks = runCatching { Music.artistPicks }.getOrDefault(emptyMap())
        fun moved(a: String) = if (picks.isEmpty()) a else picks[pairKey(a)]?.ifEmpty { null } ?: a
        // A song you merged into another (Duplicates in Most played): counted as that one.
        fun add(title: String, artist: String, album: String, thumb: String, n: Int, source: String) {
            val (t, a) = sameSong(title, artist).let { asYours(it.first, it.second) ?: it }
            val on = onto(title, artist, album)
            val k0 = statsKey(t, moved(a))
            // (a single named after the song itself is no album to keep it apart by: its plays are the song's own)
            val v = if (PlaysApart.ownSingle(title, on)) "" else PlaysApart.albumKey(on)
            if (v.isNotEmpty()) albumsOf.getOrPut(k0) { LinkedHashSet() } += v
            songs.count(t, moved(a), on, thumb, n, source, if (v.isNotEmpty()) apartKey(k0, v) else k0)
        }
        for (p in scrobbles) add(p.title, p.artist, p.album, "", 1, "lastfm")
        for ((t, n) in here) add(t.title, t.artist, t.album, t.thumb, n, "here")
        for (p in spotify) add(p.title, p.artist, p.album, "", 1, "spotify")
        for (p in apple) add(p.title, p.artist, p.album, "", 1, "apple")
        for (p in deezer) add(p.title, p.artist, p.album, "", 1, "deezer")
        // A library's counts: Apple's all-time total for a song, past the Apple plays counted already.
        for (r in appleTotals) { val (t, a) = sameSong(r.title, r.artist).let { asYours(it.first, it.second) ?: it }
            add(r.title, r.artist, r.album, "", r.count - (songs[statsKey(t, moved(a))]?.apple ?: 0), "apple") }
        // Each song told apart: the main version (the one played most) takes the song's own key, with the plays whose
        // album isn't known; the others keep theirs
        val apart = HashMap<Pair<String, String>, List<List<String>>>()
        for ((k0, albums) in albumsOf) {
            // the main album: the all-time one (a period's), else the one played most here
            val main = mains[k0] ?: albums.maxBy { songs[apartKey(k0, it)]?.plays ?: -1 }
            songs.remove(apartKey(k0, main))?.let { mine -> songs.remove(k0)?.let { mine.add(it) }; songs[k0] = mine }
            apart[k0] = listOf(listOf(main)) + albums.filter { it != main }.map { listOf(it) }
        }
        val artists = LinkedHashMap<Pair<String, String>, Counts>()
        val called = HashMap<Pair<String, String>, HashMap<String, Int>>()
        val resolve = resolver()
        for (s in songs.values) {
            val lead = resolve(s.artist).ifEmpty { leadArtist(s.artist).ifEmpty { s.artist } }
            artists.count(lead, lead, "", s.thumb, s.lastfm, "lastfm", artistsKey(lead))
            artists.count(lead, lead, "", s.thumb, s.spotify, "spotify", artistsKey(lead))
            artists.count(lead, lead, "", s.thumb, s.here, "here", artistsKey(lead))
            artists.count(lead, lead, "", s.thumb, s.apple, "apple", artistsKey(lead))
            artists.count(lead, lead, "", s.thumb, s.deezer, "deezer", artistsKey(lead))
            artists[artistsKey(lead)]?.let { if (it.thumb.isEmpty()) it.thumb = s.thumb }
            called.getOrPut(artistsKey(lead)) { HashMap() }.merge(lead, s.plays, Int::plus)
        }
        // "Quinn XCII & Jeremy Zucker" is Quinn XCII's: named as they are on their own.
        return Triple(songs.values.sortedByDescending { it.plays }.map { Song(it.title, it.artist, it.album, it.thumb, it.plays, it.lastfm, it.spotify, it.here, it.apple, it.deezer) },
            artists.entries.sortedByDescending { it.value.plays }.map { (k, it) ->
                ArtistPlays(called[k]?.maxByOrNull { e -> e.value }?.key ?: it.title, it.plays, it.lastfm, it.spotify, it.here, it.thumb, it.apple, it.deezer) },
            apart)
    }

    private fun apartKey(k: Pair<String, String>, version: String) = k.first to k.second + "\u0001" + version

    /** (title, artist, album) of a play -> the keys combine counts it under: its song's (after your Duplicates merges,
     *  your copies' names, your artist merges, the album split) and its artist's. For the milestones' dates. */
    internal fun countKeys(asYours: (String, String) -> Pair<String, String>?, apart: Map<Pair<String, String>, List<List<String>>>):
            (String, String, String) -> Pair<Pair<String, String>, String> {
        val picks = runCatching { Music.artistPicks }.getOrDefault(emptyMap())
        fun moved(a: String) = if (picks.isEmpty()) a else picks[pairKey(a)]?.ifEmpty { null } ?: a
        val resolve = resolver()
        val seen = HashMap<Triple<String, String, String>, Pair<Pair<String, String>, String>>()
        return { title, artist, album -> seen.getOrPut(Triple(title, artist, album)) {
            val (t, a0) = sameSong(title, artist).let { asYours(it.first, it.second) ?: it }
            val a = moved(a0)
            val song = PlaysApart.key(statsKey(t, a), t, a, onto(title, artist, album), apart)
            val lead = resolve(a).ifEmpty { leadArtist(a).ifEmpty { a } }
            song to resolvedKey(lead)
        } }
    }

    /** The song a song's plays count as: the one you merged it into (Duplicates in Most played), else itself. */
    private fun sameSong(title: String, artist: String): Pair<String, String> {
        val picks = runCatching { YourCopies.picks() }.getOrElse { runCatching { Music.songPicks }.getOrDefault(emptyMap()) }
        var t = title; var a = artist
        repeat(5) {
            val p = picks[statsKey(t, a).let { "${it.first}|${it.second}" }]?.takeIf { it.isNotEmpty() } ?: return t to a
            val (pt, pa) = p.split("\u0000").let { (it.getOrNull(0) ?: t) to (it.getOrNull(1) ?: a) }
            t = pt; a = pa
        }
        return t to a
    }

    /** The album a song's plays count for: the one you put a single's (an EP's) plays on (Plays on singles and albums). */
    private fun onto(title: String, artist: String, album: String): String {
        if (album.isBlank()) return album
        val picks = runCatching { Music.albumPicks }.getOrDefault(emptyMap())
        return picks[albumPlayKey(title, artist, album)]?.ifEmpty { null }
            // (the album as the plays are grouped: every edition and spelling of it, StrayPlayRules.albumGroupKey)
            ?: picks[StrayPlayRules.albumGroupKey(title, artist, album)]?.ifEmpty { null }
            // (another name for a song of yours, merged in Plays not in your music: every play under it, whatever its album)
            ?: picks[StrayPlayRules.everyAlbumKey(title, artist)]?.ifEmpty { null } ?: album
    }

    /** Whose plays a credit's are (Music.artistResolver; in the JVM tests, one made from no songs). */
    private fun resolver(): (String) -> String = runCatching { Music.artistResolver() }.getOrElse { artistResolver(emptyList(), emptyMap()) }

    /** The key an artist's plays are added up under in combine's count (a pair kept as a pair is its own). */
    private fun artistsKey(name: String) = "" to resolvedKey(name)

    private fun leadArtist(a: String) = a.split(Regex(",|;| feat\\.? | ft\\.? | featuring | with ")).map { it.trim() }
        .firstOrNull { it.isNotEmpty() && !it.equals("unknown artist", true) } ?: ""

    /** Artist name's songs (theirs or with them), most played first. */
    fun artistSongs(name: String): List<Song> {
        val n = norm(name)
        return songs.filter { s -> creditNames(s.artist, name) || s.artist.split(Regex("&| x ")).any { norm(it) == n } }
    }

    fun artist(name: String): ArtistPlays? = norm(name).let { n -> artists.firstOrNull { norm(it.name) == n } }
}
