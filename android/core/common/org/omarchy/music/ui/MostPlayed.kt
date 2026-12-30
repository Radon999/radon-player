package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.Album
import org.omarchy.music.Stats
import org.omarchy.music.Music
import org.omarchy.music.Track
import org.omarchy.music.norm

// Most played: time listened, top songs, albums, artists and moods.

/** Milestones: the songs and artists that reached 100, 250, 500, 1,000… plays in the last month. */
@Composable
fun Milestones() {
    val now = org.omarchy.music.now().toLong()
    val recent = org.omarchy.music.Stats.periodMilestones(now - 30 * 86400, now + 1, 5)
    if (recent.isEmpty()) return
    Section("MILESTONES")
    recent.forEach { m ->
        val what = if (m.what == "song") "“${m.name}”" + (if (m.artist.isNotEmpty()) " · ${m.artist}" else "") else m.name
        Text("✦  ${"%,d".format(m.plays)} plays of $what · ${java.time.Instant.ofEpochSecond(m.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()}",
            style = T.body.copy(color = C.accent), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    }
}

/** On this day (Most played, under Milestones): what you were listening to this week one, two, three… years ago, from
 *  your listening history, each year with a Play button. The DJ's "On this day" set is made from the same songs. */
@Composable
fun OnThisDay() {
    val years by androidx.compose.runtime.produceState<List<Pair<Int, List<Track>>>>(emptyList(), Music.musicVersion) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { org.omarchy.music.TasteService.get().dayAgo.entries.sortedBy { it.key }.map { it.key to it.value.distinctBy { t -> t.id }.take(30) }
                .filter { it.second.size >= 3 } }.getOrDefault(emptyList()) }
    }
    if (years.isEmpty()) return
    Section("ON THIS DAY")
    years.forEach { (ago, songs) ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (ago == 1) "A year ago this week" else "$ago years ago this week", style = T.body.copy(color = C.accent))
                Text(songs.take(3).joinToString(" · ") { it.title } + (if (songs.size > 3) " · and %,d more".format(songs.size - 3) else ""), style = T.sub, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            Pill("Play", quiet = true) { Music.playFrom(songs.map { Music.mineOf(it) }, 0, false) }
        }
    }
}

/** "312 h", "4 h 20 min", "45 min". */
/** Settings › Last.fm & your stats › Time choice: listening time in "hours" or "minutes". */
object TimeChoice {
    var unit by mutableStateOf(org.omarchy.music.Prefs.text("time_unit", "hours").ifEmpty { "hours" })
        private set
    fun choose(u: String) { unit = u; org.omarchy.music.Prefs.setText("time_unit", u) }
}

fun fmtHours(secs: Long): String {
    val m = (secs + 30) / 60
    if (TimeChoice.unit == "minutes") return "%,d min".format(m)
    return if (m >= 6000) "%,d h".format(m / 60) else if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
}

/** A song or album of listening time: a song of yours (or one to find) for its cover and to play. */
class TimeItem(val title: String, val artist: String, val secs: Long, val tracks: List<Track>, val key: String)

/** Listening time's songs or albums, each with your songs (or one to find), longest first. The desktop's time_items.
 *  Kept until the listening, your music or the choices change: the list redraws often, and this reads all your songs. */
fun timeItemsOf(what: String, t: org.omarchy.music.Stats.Time, view: String = "top"): List<TimeItem> {
    val stamp = listOf<Any>(what, Music.topPeriod, Music.musicVersion)
    TimeItemsMemo.get(t, stamp)?.let { return it }
    val out = buildTimeItems(what, t, view)
    TimeItemsMemo.put(t, stamp, out)
    return out
}

/** The last listening-time list worked out, per kind (songs, albums), and what it was worked out from. */
private object TimeItemsMemo {
    private class Kept(val t: org.omarchy.music.Stats.Time, val stamp: List<Any>, val items: List<TimeItem>)
    private val kept = HashMap<String, Kept>()
    @Synchronized fun get(t: org.omarchy.music.Stats.Time, stamp: List<Any>): List<TimeItem>? =
        kept[stamp[0] as String]?.takeIf { it.t === t && it.stamp == stamp }?.items
    @Synchronized fun put(t: org.omarchy.music.Stats.Time, stamp: List<Any>, items: List<TimeItem>) { kept[stamp[0] as String] = Kept(t, stamp, items) }
}

private fun buildTimeItems(what: String, t: org.omarchy.music.Stats.Time, view: String): List<TimeItem> {
    val mine = runCatching { Music.songIndex() }.getOrDefault(emptyMap())
    if (what == "songs") {
        // A song you haven't got: the picture its plays came with (Last.fm's), as Most played › Songs shows.
        val pics = HashMap<Pair<String, String>, String>()
        for (s in Stats.periods[Music.topPeriod].orEmpty() + Stats.songs)
            if (s.thumb.isNotEmpty()) pics.putIfAbsent(Stats.statsKey(s.title, s.artist), s.thumb)
        val apart = org.omarchy.music.SongsApart.now   // (9.0.4: two songs of one name, each as itself)
        return t.songs.map { s ->
            val tr = apart.song(s.title, s.artist, s.album) ?: Music.fmSong(s.title, s.artist, pics[Stats.statsKey(s.title, s.artist)].orEmpty(), mine, s.album)
            TimeItem(s.title, s.artist, s.secs, listOf(tr), "s-" + s.title + "|" + s.artist + "|" + s.album)
        }
    }
    val byKey = runCatching { org.omarchy.music.MostPlayed.albumsFor(view, Music.topPeriod) }.getOrDefault(emptyList()).associateBy { it.key }
    return t.albums.mapIndexed { i, (al, ar, v) ->
        val key = t.albumKeys.getOrElse(i) { "" }
        val tracks = byKey[key]?.tracks?.sortedBy { it.title }
            ?: TopArt.myAlbumSongs(al, ar).take(30).ifEmpty { listOf(Music.fmSong(al, ar, "", emptyMap(), al)) }
        TimeItem(al, ar, v, tracks, key.ifEmpty { al })
    }
}

/** Most played's covers, your own first: your copy of the song or album (the cover in its file, else its folder's
 *  cover.jpg; or a cover you saved or picked) when you have one; only else the online picture, which is kept on disk
 *  once loaded (Coil's disk cache on the phone, CoverCache on the PC), so it's never downloaded again. */
object TopArt {
    private var ver = -1
    private var albums: Map<String, List<Track>> = emptyMap()

    /** Goes up as covers are found online, so the rows showing them redraw. */
    var tick by mutableStateOf(0)
        private set

    private fun albumKey(name: String) = norm(org.omarchy.music.cleanTitle(org.omarchy.music.albumEdition(org.omarchy.music.Wrapped.bareRelease(name)).first))

    /** A song of yours (a file, or a download). */
    fun yours(t: Track) = t.isFile || !t.file.isNullOrEmpty() || Music.lib.has(t.id)

    /** Your copy of the song (same title and artist, as Most played matches) when you have one, else the song. */
    fun song(t: Track): Track = if (yours(t)) t else runCatching { Music.mineOf(t) }.getOrNull()?.takeIf { yours(it) } ?: t

    /** Your songs on the album (its name without "- Single", "(Deluxe)"…, by one of its artists), as Wrapped matches. */
    @Synchronized
    fun myAlbumSongs(title: String, artist: String): List<Track> {
        val v = Music.musicVersion
        if (v != ver) {
            val m = HashMap<String, MutableList<Track>>()
            for (s in runCatching { Music.mySongs() }.getOrDefault(emptyList())) if (s.album.isNotBlank()) m.getOrPut(albumKey(s.album)) { ArrayList() } += s
            albums = m
            ver = v
        }
        val theirs = (org.omarchy.music.splitArtists(artist).map { norm(it) } + norm(artist)).filter { it.isNotEmpty() }.toSet()
        val ak = org.omarchy.music.artistKey(artist)
        return albums[albumKey(title)].orEmpty().filter { c ->
            norm(c.artist) in theirs || org.omarchy.music.splitArtists(c.artist).any { norm(it) in theirs } || org.omarchy.music.artistKey(c.artist) == ak
        }.distinctBy { it.id }
    }

    /** The song to show an album's cover from: one of yours on it, else the played song with a picture. */
    fun album(title: String, artist: String, tracks: List<Track>): Track =
        tracks.firstOrNull { yours(it) }
            ?: myAlbumSongs(title, artist).firstOrNull()
            ?: tracks.firstOrNull { it.thumb.isNotEmpty() }
            ?: tracks.firstOrNull() ?: Track("", "lastfm", title, artist, album = title)

    /** A song that isn't yours and has no picture, with the cover looked up for it (else its artist's picture) once
     *  there is one: the row is then drawn again with it. */
    fun withCover(t: Track): Track = if (yours(t) || t.thumb.isNotEmpty()) t
        else org.omarchy.music.SongCovers.shown(t.title, t.artist).let { if (it.isEmpty()) t else t.copy(thumb = it) }

    /** [withCover] for a whole list, kept until the list changes or another cover is found (a list of thousands is
     *  drawn again many times; each row asked afresh made it slow). */
    fun withCovers(list: List<Track>): List<Track> {
        val t = tick
        coversMade?.let { if (it.first === list && it.second == t) return it.third }
        return list.map { withCover(it) }.also { coversMade = Triple(list, t, it) }
    }
    @Volatile private var coversMade: Triple<List<Track>, Int, List<Track>>? = null

    /** The covers of songs that aren't yours and have no picture, looked up online one by one (each shows as it's
     *  found and is remembered, so never looked up again). Run from a list's LaunchedEffect: leaving the list stops it. */
    suspend fun lookUp(make: () -> List<Track>) {
        val todo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { make() }.getOrDefault(emptyList())
                .filter { !yours(it) && it.thumb.isEmpty() && !org.omarchy.music.SongCovers.settled(it.title, it.artist) }
                .distinctBy { org.omarchy.music.songPickKey(it.title, it.artist) }.take(150)
        }
        for (t in todo) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching {
                // Nothing has the song's cover (a demo, a song no shop sells): its artist's picture stands in, so that
                // is looked up too when it never was
                if (org.omarchy.music.SongCovers.look(t).isEmpty()) {
                    val who = org.omarchy.music.ownArtists(t.artist).firstOrNull() ?: t.artist
                    if (who.isNotBlank() && !org.omarchy.music.Pictures.settled(org.omarchy.music.Pictures.known(who))) org.omarchy.music.Pictures.artist(who)
                }
            } }
            tick++
        }
        if (todo.isNotEmpty()) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { org.omarchy.music.SongCovers.flush() } }
    }
}

/** A Most played cover (see [TopArt]); drawn again as covers are found online. */
@Composable
fun topArt(t: Track, px: Int = 226): Any? {
    if (TopArt.tick < 0) return null   // (read so a cover found online shows)
    return artModel(t, px)
}

/** Most played › Songs time, Albums time, Artists time: how long you listened in the period and when, then your songs,
 *  albums or artists by listening time, in the grid (or list) as Most played's others, each with its time showing. */
fun androidx.compose.foundation.lazy.LazyListScope.timeItems(ui: Ui, what: String = "artists") {
    val t = org.omarchy.music.MostPlayed.timeFor(ui.musicView, Music.topPeriod)
    if (t == null || t.secs <= 0) { item { Section("NO LISTENING IN THIS TIME (OR TAP REFRESH)") }; return }
    item {
        Section("${fmtHours(t.secs)} OF MUSIC")
        Bars("By hour of the day", t.hours, List(24) { if (it % 3 == 0) "$it" else "" })
        Bars("By day of the week", t.days, listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"))
    }
    val showTab = topShowTab(ui.musicView, "time_$what")
    if (what == "artists") {
        val artists = ranked(ui, ShownGroups.artists(showTab, t.artists) { it.first }.filter { fits(ui, it.first) && !org.omarchy.music.StatHides.artist(it.first) }) { it.first }
        item {
            Section("${artists.size} ARTISTS · LISTENED TO LONGEST FIRST")
            LaunchedEffect(artists.size, Music.topPeriod) { Music.lookUpArtists(artists.take(400).map { it.first }) }
        }
        shownNote(showTab, "artists", artists)
        laidOutItems(artists, ui, key = { "tta-" + artists[it].first }, names = { artists[it].first }, row = { i ->
            val (n, v) = artists[i]
            PlaylistRow(Album(n, n, fmtHours(v)), artistArt(n, ""), onLongClick = { artistMenu(ui, n, "") }) { ui.pages += Ui.Page.Artist(n) }
        }) { i, mod, compact ->
            val (n, v) = artists[i]
            Tile(artistArt(n, ""), n, fmtHours(v), mod, compact, round = true, ico = Ico.PERSON, onLongClick = { artistMenu(ui, n, "") }) { ui.pages += Ui.Page.Artist(n) }
        }
        return
    }
    val list = ShownGroups.of(showTab, timeItemsOf(what, t, ui.musicView)) { { it.tracks } }.filter { fits(ui, it.title, it.artist) &&
        !(if (what == "songs") org.omarchy.music.StatHides.song(it.tracks.first().copy(title = it.title, artist = it.artist)) else org.omarchy.music.StatHides.album(it.title, it.artist)) }
        .let { l -> ranked(ui, l, by = { it.artist }) { it.title } }
    fun hide(x: TimeItem) {
        if (what == "songs") ui.choices = x.title to listOf("Hide from stats" to {
            org.omarchy.music.StatHides.hideSongs(listOf(x.tracks.first().copy(title = x.title, artist = x.artist))); Music.toast("${x.title} is hidden from the stats lists. Settings › Hidden from stats brings it back") })
        else albumStatMenu(ui, x.title, x.artist)
    }
    // Each cover from your own copy of the song or album first (see TopArt); only else the online one.
    fun cover(x: TimeItem): Track = if (what == "songs") TopArt.song(x.tracks.first()) else TopArt.album(x.title, x.artist, x.tracks)
    item {
        Section("${list.size} ${if (what == "songs") "SONGS" else "ALBUMS"} · LISTENED TO LONGEST FIRST")
        LaunchedEffect(list.size, Music.topPeriod, what) { TopArt.lookUp { list.map { cover(it) } } }
    }
    fun open(i: Int) {
        val x = list[i]
        if (what == "songs") Music.playFrom(list.map { it.tracks.first() }, i, false)
        else ui.pages += Ui.Page.AlbumPage(Album("time-" + x.key, x.title, x.artist, x.tracks.first().thumb), "local", x.tracks)
    }
    shownNote(showTab, what, list)
    laidOutItems(list, ui, key = { "tt-$what-" + list[it].key }, names = { list[it].title }, row = { i ->
        val x = list[i]
        Music.savedVersion   // (a song downloaded since loses its mark)
        val streams = what == "songs" && !onThisDevice(Music.localOf(x.tracks.first()))   // a song that isn't on this device says so
        PlaylistRow(Album(x.key, x.title, "${x.artist} · ${fmtHours(x.secs)}"), topArt(cover(x)), onLongClick = { hide(x) },
            badge = if (streams) STREAMING else null, badgeOn = false) { open(i) }
    }) { i, mod, compact ->
        val x = list[i]
        Music.savedVersion
        val streams = what == "songs" && !onThisDevice(Music.localOf(x.tracks.first()))
        Tile(topArt(cover(x), tilePx(compact)), x.title, x.artist, mod, compact, extra = fmtHours(x.secs),
            ico = if (what == "songs") Ico.NOTE else Ico.DISC, onLongClick = { hide(x) },
            over = { if (streams) StreamCorner(compact) }) { open(i) }
    }
}

@Composable
private fun Bars(label: String, values: List<Long>, names: List<String>) {
    val top = (values.maxOrNull() ?: 1L).coerceAtLeast(1L)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, style = T.sub)
        Row(Modifier.fillMaxWidth().height(96.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            values.forEachIndexed { i, v ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Box(Modifier.fillMaxWidth().height((72 * v / top).toInt().coerceAtLeast(2).dp).clip(R.small).background(C.accent))
                    Text(names[i], style = T.time, maxLines = 1)
                }
            }
        }
    }
}

/** Most played › Moods: your plays over the period added up by your songs' moods (see MoodStats), most played first,
 *  each with its plays and about how long; a mood opens its songs, most played first. */
fun androidx.compose.foundation.lazy.LazyListScope.moodPlaysItems(ui: Ui) {
    val ms = org.omarchy.music.MoodStats
    val period = Music.topPeriod
    val own = ui.musicView == org.omarchy.music.RadonPlays.VIEW   // (Radon Player History: its own plays only)
    val rows = if (own) org.omarchy.music.RadonPlays.made?.lists?.get(period)?.moods else ms.rows[period]
    item {
        LaunchedEffect(period, org.omarchy.music.Stats.songs, org.omarchy.music.Stats.periods, org.omarchy.music.Moods.version, Music.musicVersion) { if (!own) ms.refresh(period) }
        Section(when {
            rows == null -> "ADDING UP YOUR PLAYS BY MOOD…"
            rows.isEmpty() -> "NO PLAYS OF YOUR SONGS WITH A MOOD IN THIS TIME"
            else -> "%d MOOD%s · MOST PLAYED FIRST".format(rows.size, if (rows.size != 1) "S" else "")
        })
        // A song can be in several moods: its plays count in each (so the moods' plays add up to more than the plays).
        if (!rows.isNullOrEmpty()) Text("A song in several moods counts in each of them.", style = T.sub,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
        if (rows != null && rows.isEmpty()) Text("Plays count here once your songs have moods (the Moods tab). Each play is matched to " +
            "your own copy of the song, from all your play history.", style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
    }
    val showTab = topShowTab(ui.musicView, "moods")
    val list = ranked(ui, ShownGroups.of(showTab, rows.orEmpty()) { { r -> r.songs.map { it.first } } }.filter { fits(ui, it.mood) }) { it.mood }
    fun plays(n: Int) = "%,d play%s".format(n, if (n != 1) "s" else "")
    fun open(r: org.omarchy.music.MoodStats.Row) {
        // Each song with its plays in the period (shown on its row), most played first.
        val time = mapOf("week" to "this week", "month" to "this month", "year" to "this year")[period] ?: "all time"
        ui.pages += Ui.Page.Songs("${r.mood} · most played $time", r.songs.map { (t, n) -> t.copy(plays = n) }, "mood-plays", r.mood)
    }
    if (!rows.isNullOrEmpty()) shownNote(showTab, "moods", list)
    laidOutItems(list, ui, key = { "mpl-" + list[it].mood }, names = { list[it].mood }, row = { i ->
        val r = list[i]
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp).clip(R.card).background(C.cardAt(0.6f))
            .clickable { open(r) }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            MoodSwatch(r.mood, Modifier.size(42.dp).clip(R.card), 22.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(r.mood, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${plays(r.plays)} · about ${fmtHours(r.secs)} · ${r.songs.size} song${if (r.songs.size != 1) "s" else ""}", style = T.sub,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            r.songs.firstOrNull()?.let { (t, _) -> Text(t.title, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.8f)) }
        }
    }) { i, mod, compact ->
        val r = list[i]
        Tile(null, r.mood, plays(r.plays), mod, compact, extra = "about " + fmtHours(r.secs), ico = Ico.MOOD,
            over = { MoodSwatch(r.mood, Modifier.fillMaxSize(), if (compact) 26.dp else 40.dp) }) { open(r) }
    }
}

/** (9.2.4) Radon Player History: what it is, added up as it opens and again as you play. */
@Composable
internal fun RadonHistoryAbout() {
    val own = org.omarchy.music.RadonPlays
    LaunchedEffect(Music.musicVersion, org.omarchy.music.Moods.version, own.busy) {
        if (own.made != null) kotlinx.coroutines.delay(600)   // (changes that come one after another: once)
        own.refresh()
    }
    Text(own.about(), style = T.sub, modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
}

/** Its Refresh, with how many songs are shown and where they are counted. */
@Composable
internal fun RadonHistoryRefresh(songs: Int) {
    val own = org.omarchy.music.RadonPlays
    ActionRow(if (own.made == null) "Adding up your plays…" else "Refresh  ↻  %,d song%s · Radon Player".format(songs, if (songs != 1) "s" else "")) { own.refresh(force = true) }
}

/** Most played albums: Most played's songs added up by album; an album opens its songs. */
fun androidx.compose.foundation.lazy.LazyListScope.topAlbumsItems(ui: Ui, sort: String = "plays") {
    val showTab = topShowTab(ui.musicView, "albums")
    val albums = runCatching { org.omarchy.music.MostPlayed.albumsFor(ui.musicView, Music.topPeriod) }.getOrDefault(emptyList())
        .let { l -> ShownGroups.of(showTab, l) { { it.tracks } } }   // Show
        .let { l -> org.omarchy.music.MostPlayed.sortedGroups("top-albums", l, sort) { { org.omarchy.music.GroupFacts(it.title, it.artist, it.tracks, plays = it.plays) } } }   // the list's Sort
        .filter { fits(ui, it.title, it.artist) && !org.omarchy.music.StatHides.album(it.title, it.artist) }.let { l -> ranked(ui, l, by = { it.artist }) { it.title } }
    item {
        Section(if (albums.isEmpty()) "NO ALBUMS PLAYED IN THIS TIME" else "${albums.size} ALBUMS" + if (sort == "plays") " · MOST PLAYED FIRST" else "")
        LaunchedEffect(albums.size, Music.topPeriod) { TopArt.lookUp { albums.map { TopArt.album(it.title, it.artist, it.tracks) } } }
    }
    fun open(al: org.omarchy.music.MostPlayed.TopAlbum) {
        ui.pages += Ui.Page.AlbumPage(Album("top-" + al.key, al.title, al.artist, al.tracks.first().thumb), "local", al.tracks)
    }
    fun plays(n: Int) = "%,d play%s".format(n, if (n != 1) "s" else "")
    shownNote(showTab, "albums", albums)
    laidOutItems(albums, ui, key = { "tal-" + albums[it].key }, names = { albums[it].title }, row = { i ->
        val al = albums[i]
        PlaylistRow(Album(al.key, al.title, "${al.artist} · ${plays(al.plays)}"), topArt(TopArt.album(al.title, al.artist, al.tracks)),
            onLongClick = { albumStatMenu(ui, al.title, al.artist) }) { open(al) }
    }) { i, mod, compact ->
        val al = albums[i]
        Tile(topArt(TopArt.album(al.title, al.artist, al.tracks), tilePx(compact)), al.title, al.artist, mod, compact, extra = plays(al.plays), ico = Ico.DISC,
            onLongClick = { albumStatMenu(ui, al.title, al.artist) }) { open(al) }
    }
}

/** Most played artists: every play of theirs over the period; an artist opens their page. */
fun androidx.compose.foundation.lazy.LazyListScope.topArtistsItems(ui: Ui, sort: String = "plays") {
    val showTab = topShowTab(ui.musicView, "artists")
    val artists = runCatching { org.omarchy.music.MostPlayed.artistsFor(ui.musicView, Music.topPeriod) }.getOrDefault(emptyList())
        .let { l -> ShownGroups.artists(showTab, l) { it.name } }   // Show
        .let { l -> org.omarchy.music.MostPlayed.sortedGroups("top-artists", l, sort, artists = true) {
            val own = HashMap<String, MutableList<Track>>()   // each artist's songs here
            for (t in Music.mySongs()) for (a in org.omarchy.music.ownArtists(t.artist)) own.getOrPut(norm(a)) { ArrayList() }.add(t)
            ({ a: org.omarchy.music.MostPlayed.TopArtist -> org.omarchy.music.GroupFacts(a.name, songs = own[norm(a.name)].orEmpty(), plays = a.plays) }) } }   // the list's Sort
        .filter { fits(ui, it.name) && !org.omarchy.music.StatHides.artist(it.name) }.let { l -> ranked(ui, l) { it.name } }
    item {
        Section(if (artists.isEmpty()) "NO ARTISTS PLAYED IN THIS TIME" else "${artists.size} ARTISTS" + if (sort == "plays") " · MOST PLAYED FIRST" else "")
        LaunchedEffect(artists.size, Music.topPeriod) { Music.lookUpArtists(artists.take(400).map { it.name }) }
    }
    fun plays(n: Int) = "%,d play%s".format(n, if (n != 1) "s" else "")
    shownNote(showTab, "artists", artists)
    laidOutItems(artists, ui, key = { "tar-" + artists[it].name }, names = { artists[it].name }, row = { i ->
        val a = artists[i]
        PlaylistRow(Album(a.name, a.name, plays(a.plays)), artistArt(a.name, a.thumb), onLongClick = { artistMenu(ui, a.name, a.thumb) }) { ui.pages += Ui.Page.Artist(a.name) }
    }) { i, mod, compact ->
        val a = artists[i]
        Tile(artistArt(a.name, a.thumb), a.name, plays(a.plays), mod, compact, round = true, ico = Ico.PERSON, onLongClick = { artistMenu(ui, a.name, a.thumb) }) { ui.pages += Ui.Page.Artist(a.name) }
    }
}
