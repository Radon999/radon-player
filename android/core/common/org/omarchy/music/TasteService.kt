package org.omarchy.music

/** What your listening adds up to (the plan's TasteService): every play there is (Last.fm's scrobbles and your imports;
 *  the plays here only without any) counted once into one picture that is never changed after it's made, and kept:
 *  given as it is for ten minutes, then still given at once while a new one is made behind; only past half an hour
 *  (or the first time) does the asker wait. The DJ makes its sets and facts from it; sorting by Recently played,
 *  smart playlists and the mood pages read it too. The counting itself is [TasteRules]. */
object TasteService {
    /** all: your most played songs of all time; recent: of the last 30 days; hour: what you play around this
     *  hour; years: each year's most played; last: when you last played each song (stats key); artists: the
     *  ones you've played most lately; moods: the moods (Moods) of what you played
     *  in the last 30 days, and moodHour of what you play around this hour, each with how many plays. */
    class Taste(val mine: Map<Pair<String, String>, Track>, val recent: List<Track>, val all: List<Track>,
                val artists: List<String>, val last: Map<Pair<String, String>, Long>,
                val hour: List<Track> = emptyList(), val years: Map<Int, List<Track>> = emptyMap(),
                val facts: Facts = Facts(),
                val moods: Map<String, Int> = emptyMap(), val moodHour: Map<String, Int> = emptyMap(),
                val moodPlays: List<MoodPlay> = emptyList(),
                val dayAgo: Map<Int, List<Track>> = emptyMap(), val streak: List<Pair<Track, Int>> = emptyList(),
                /** Your habits: what you play after what, the artists you play together, phases, times of day ([HabitRules]). */
                val habits: Habits? = null,
                /** (9.0.4) Whose a play is, of two songs of one name: what [last] and the facts keep each song under. */
                val apart: NamesApart = NamesApart()) {
        /** When you last played it (seconds; 0: never), and how often you did. */
        fun lastOf(t: Track): Long = last[apart.key(t)] ?: 0L
        fun playsOf(t: Track): Int = facts.count[apart.key(t)] ?: 0
    }

    /** What the DJ knows to tell you about: every song's plays and first play, your artists all told and this month,
     *  the hours you listen at, how many plays in all, each year's number one and plays, the moods of this month's plays. */
    class Facts(val count: Map<Pair<String, String>, Int> = emptyMap(), val first: Map<Pair<String, String>, Long> = emptyMap(),
                val artistAll: Map<String, Int> = emptyMap(), val artistMonth: Map<String, Int> = emptyMap(),
                val hours: IntArray = IntArray(24), val total: Int = 0, val yearTop: Map<Int, Pair<Heard, Int>> = emptyMap(),
                val since: Long = 0, val moodMonth: Map<String, Int> = emptyMap(), val yearPlays: Map<Int, Int> = emptyMap(),
                val artistFirst: Map<String, Long> = emptyMap(), val monthPlays: Int = 0,
                /** This calendar month: each artist's plays, each mood's, and the song played most (as named, its plays). */
                val calArtist: Map<String, Int> = emptyMap(), val calMood: Map<String, Int> = emptyMap(), val calTop: Pair<Heard, Int>? = null,
                /** Each song's plays that have a time (the ones [first] is told from). A song with more plays in [count]
                 *  than here has older plays with no date (an import's totals): when it was first played isn't known. */
                val timed: Map<Pair<String, String>, Int> = emptyMap())

    /** When the picture was last made (seconds): a play counted here since then isn't in its numbers yet. */
    @Volatile var builtAt = 0L
        private set

    private val kept = KeptFresh(600.0, 1800.0, inBackground = { work -> kotlin.concurrent.thread(isDaemon = true, name = "dj-taste") { work() } }) { build() }

    /** The picture there is now, without waiting for one (null before the first was made). */
    val current: Taste? get() = kept.current

    /** (blocking) What you play, read again every ten minutes. */
    fun get(): Taste = kept.get()

    /** In a test: made again at the next asking (after the plays were changed). */
    fun clear() = kept.clear()

    /** In a test: the plays it goes by, in place of Last.fm, the imports and the plays here (null in the app). */
    @Volatile var historyStandIn: (() -> List<Heard>)? = null

    /** (blocking) Every play it goes by: your Last.fm scrobbles and your imports; the plays here only without any. */
    private fun history(): List<Heard> {
        historyStandIn?.let { return it() }
        // Last.fm's scrobbles and your imports (Spotify, Apple Music, Deezer, YouTube Music, Tidal): what every count,
        // set and fact is made from. The plays here only when there's none of those at all (a fallback).
        val out = ArrayList<Heard>()
        if (LastFm.connected) runCatching { runCatching { Wrapped.allScrobbles(Music.ctx) }.getOrElse { Wrapped.keptScrobbles(Music.ctx) }.forEach { out += Heard(it.t, it.artist, it.title, it.album) } }
        for (p in SpotifyHistory.plays + OtherPlays.all + AppleHistory.timed()) out += Heard(p.t, p.artist, p.title, p.album)
        // Last.fm connected: it is the account of everything you play (the plays here are in it). Not connected: the
        // app's own account of your plays, with your imports. (They were left out whenever there was an import at all,
        // so with an import and no Last.fm nothing played in the app ever counted for the DJ.)
        if (!LastFm.connected || out.isEmpty()) out += herePlays()
        return out
    }

    /** The plays here (the app's own diary of when you played what). */
    private fun herePlays(): List<Heard> = runCatching {
        Music.plays.items.values.toList().flatMap { e -> e.at.map { Heard(it, e.track.artist, e.track.title, e.track.album) } }
    }.getOrDefault(emptyList())

    /** (blocking) Every play (Last.fm, your imports, the plays here) of a song of yours whose mood is known, oldest
     *  first, read again every ten minutes. Counted by [MoodTally] for the DJ's mood facts. */
    fun moodPlays(): List<MoodPlay> = get().moodPlays

    /** Your copy of the song a [MoodPlay.song] names (title and artist key), or null. */
    fun moodSong(song: String): Track? {
        val parts = song.split("\t")
        if (parts.size != 2) return null
        val taste = current ?: get(); val k = parts[0] to parts[1]
        return taste.apart.of(k) ?: taste.mine[k]
    }

    /** (blocking) When you last played each song (seconds), by its key ([Taste.apart]). */
    fun lastHeard(): Map<Pair<String, String>, Long> = get().last
    /** (blocking) The same, asked by the song: for Sort › Recently played. */
    fun lastHeardOf(): (Track) -> Long = get().let { t -> { t.lastOf(it) } }

    private fun build(): Taste {
        val mine = Music.songIndex()
        val nowS = now().toLong()
        val zone = java.time.ZoneId.systemDefault()
        val h = java.time.LocalTime.now().hour
        val heard = history()
        val habits = runCatching { HabitRules.count(heard, nowS) { t -> java.time.Instant.ofEpochSecond(t).atZone(zone).hour } }.getOrNull()
        val apart = runCatching { SongsApart.fresh() }.getOrDefault(NamesApart())
        val c = TasteRules.count(heard, nowS, h, java.time.LocalDate.now(zone), zone, { apart.key(it.title, it.artist, it.album) }) { k -> (apart.of(k) ?: mine[k])?.let { runCatching { Moods.all(it) }.getOrNull() }.orEmpty() }
        val names = c.names; val last = c.last; val recent = c.recent; val hour = c.hour; val years = c.years; val artists = c.artists
        val count = c.count; val first = c.first; val artistAll = c.artistAll; val artistMonth = c.artistMonth; val hours = c.hours
        val total = c.total; val since = c.since; val moodPlays = c.moodPlays; val moodMonth = c.moodMonth; val moodHour = c.moodHour
        val dayAgo = c.dayAgo; val days = c.days; val artistFirst = c.artistFirst; val monthPlays = c.monthPlays
        // All time, an artist's and a song's plays are Most played's (Stats): Last.fm and your Spotify, Apple Music,
        // Deezer, YouTube Music and Tidal imports (with or without a time), an artist's under one name. The plays here
        // only count when there's nothing from those at all.
        val lastFm = LastFm.connected
        fun outside(all: Int, here: Int) = TasteRules.outside(all, here, lastFm)
        if (Stats.artists.isNotEmpty()) { artistAll.clear(); Stats.artists.forEach { val n = outside(it.plays, it.here); if (n > 0) artistAll.merge(it.name, n, Int::plus) } }
        val timed = HashMap(count)   // (before Most played's totals come in: the plays with a time)
        val statSongs = HashMap<Pair<String, String>, Int>()
        Stats.songs.forEach { statSongs.merge(apart.key(it.title, it.artist, it.album), outside(it.plays, it.here), Int::plus) }
        statSongs.forEach { (k, n) -> if (n > (count[k] ?: 0)) count[k] = n }
        // When you last played a song: the plays here too (not counted anywhere), so one you played a minute ago,
        // before Last.fm has it, isn't picked again straight away
        for (p in herePlays()) { val k = apart.key(p.title, p.artist, p.album); if (p.t > (last[k] ?: 0L)) last[k] = p.t }
        val yearTop = years.mapNotNull { (y, c) -> c.maxByOrNull { it.value }?.let { (k, n) -> y to (names.getValue(k) to n) } }.toMap()
        val calTop = c.calSongs.maxByOrNull { it.value }?.let { (k, n) -> names[k]?.let { it to n } }
        val facts = Facts(count, first, artistAll, artistMonth, hours, total, yearTop, if (since == Long.MAX_VALUE) 0 else since, moodMonth,
            years.mapValues { it.value.values.sum() }, artistFirst, monthPlays, c.calArtist, c.calMood, calTop, timed)
        builtAt = nowS
        fun songOf(k: Pair<String, String>): Track = apart.of(k) ?: names.getValue(k).let { p -> Music.fmSong(p.title, p.artist, "", mine) }
        fun songs(c: Map<Pair<String, String>, Int>, n: Int) = c.entries.sortedByDescending { it.value }.take(n)
            .map { (k, v) -> songOf(k).copy(plays = v) }
        // Every song: all you've played, most played first, then every song of yours you haven't played yet
        var all = runCatching { MostPlayed.songs() }.getOrDefault(emptyList())
        if (all.isEmpty()) all = Music.plays.items.values.sortedByDescending { it.plays }.map { it.track.copy(plays = it.plays) }
        val inAll = StreamLibraryRules.Songs(all)   // (9.0.4: a second song of one name is a song of yours too)
        all = all + runCatching { Music.mySongs() }.getOrDefault(emptyList()).filter { inAll.add(it) }
        var top = artists.entries.sortedByDescending { it.value }.map { it.key }.filter { it.isNotEmpty() }.take(20)
        val rec = songs(recent, 60)
        if (top.isEmpty()) top = (rec + all).map { it.artist.split(",")[0].trim() }.filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(20).map { it.key }
        val streak = days.filter { it.value.size >= 4 }.entries.sortedByDescending { it.value.size * 1000 + (recent[it.key] ?: 0) }.take(40)
            .map { (k, ds) -> songOf(k).copy(plays = count[k] ?: 0) to ds.size }
        return Taste(mine, rec, all, top, last, songs(hour, 120),
            years.filter { it.value.values.sum() >= 30 }.mapValues { songs(it.value, 60) }, facts, moodMonth, moodHour,
            moodPlays.sortedBy { it.t }, dayAgo.filter { it.value.values.sum() >= 8 }.mapValues { songs(it.value, 40) }, streak, habits, apart)
    }
}
