package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.text.DateFormat

/** (9.2.4, the owner's: "specifically the stats that Radon Player counts for when Last.fm isn't connected, so you can see
 *  your full history with specifically this app") Radon Player History, at the bottom of the menu's Statistics: All plays'
 *  lists made from the plays this app counted itself ([Plays]: it counts every one, whatever is connected), and nothing
 *  from Last.fm or an import. Added up away from the screen, the way [Stats] adds up everything, so your merges and
 *  your own copies count here too. */
object RadonPlays {
    const val VIEW = "radonplays"

    /** One period's lists. */
    class Lists(val songs: List<Track>, val artists: List<MostPlayed.TopArtist>, val albums: List<MostPlayed.TopAlbum>, val moods: List<MoodStats.Row>)
    private val NONE = Lists(emptyList(), emptyList(), emptyList(), emptyList())

    /** What was last added up: each period's lists, the listening times, every play and since when. */
    class Made(val lists: Map<String, Lists>, val time: Map<String, Stats.Time>, val plays: Int, val since: Long)
    var made by mutableStateOf<Made?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    private var stamp: Any? = null

    fun of(period: String): Lists = made?.lists?.get(period) ?: NONE

    /** (the main thread) Added up again, unless nothing changed since. */
    fun refresh(force: Boolean = false) {
        val now = listOf(Music.musicVersion, Moods.version)
        if (busy || (!force && stamp == now)) return
        busy = true
        Music.bg({ add(Music.plays.all().filter { it.plays > 0 }) }) { m, err ->
            busy = false
            stamp = now   // (one that went wrong isn't tried over and over: Refresh does)
            if (m != null) made = m else Crashes.note("Radon Player History couldn't be added up: ${err?.javaClass?.simpleName} ${err?.message?.take(120)}")
        }
    }

    /** (blocking) The lists of these plays. */
    internal fun add(all: List<PlayEntry>, nowS: Long = System.currentTimeMillis() / 1000): Made {
        val asYours = YourCopies.renamer()
        val mine = Music.songIndex()
        val resolve = runCatching { Music.artistResolver() }.getOrDefault { c: String -> c }
        fun counted(here: List<Pair<Track, Int>>, mains: Map<Pair<String, String>, String> = emptyMap()) =
            Stats.combine(emptyList(), emptyList(), here, asYours = asYours, mains = mains)
        fun lists(counts: List<Stats.Song>): Lists {
            val songs = MostPlayed.songsOf(counts, mine)
            return Lists(songs, MostPlayed.artistsOf(counts, resolve), MostPlayed.albumsOf(songs, YourCopies.localCopies), MoodStats.build(counts))
        }
        val (songs, _, apart) = counted(all.map { it.track to it.plays })
        val mains = apart.mapValues { it.value[0][0] }
        val lists = HashMap<String, Lists>()
        lists["all"] = lists(songs)
        for ((k, days) in Stats.PERIODS) {
            val start = nowS - days * 86400L
            lists[k] = lists(counted(all.mapNotNull { e -> e.at.count { it >= start }.takeIf { it > 0 }?.let { e.track to it } }, mains).first)
        }
        val names = runCatching { SongsApart.of(apart) }.getOrDefault(NamesApart())
        val lengths = runCatching { Music.mySongs().filter { it.duration > 0 }.associate { names.key(it) to it.duration } }.getOrDefault(emptyMap())
        val timed = all.flatMap { e -> e.at.map { SpotifyHistory.Play(it, e.track.artist, e.track.title, e.track.album) } }
        return Made(lists, Stats.listenTime(timed, lengths, names), all.sumOf { it.plays }, timed.filter { it.t > 0 }.minOfOrNull { it.t } ?: 0L)
    }

    /** (9.2.5) The counts put right where syncs had doubled them ([PlayCountRules]): once, after the update, and again when a
     *  sync, a backup or an older version on the other device brings such counts back. The file as it was is kept beside
     *  it the first time. */
    fun putRight(afterSync: Boolean = false) {
        Music.bg({
            val kept = File(Music.ctx.filesDir, BEFORE)
            if (!afterSync && kept.exists() && !Music.plays.doubtful()) return@bg 0
            val file = File(Music.ctx.filesDir, "plays.json")
            if (!kept.exists()) { Music.plays.flush(); if (file.exists()) file.copyTo(kept) else writeAtomic(kept, "{}") }
            // (not the song playing now: its play is counted as it's heard)
            Music.plays.tidy(ListenLog.songs(ListenLog.all()).filter { it.t + it.secs < now() - 120 })
        }) { n, err ->
            if (err != null) Crashes.caught(err, "The play counts couldn't be put right")
            if (n != null && n != 0) { SoundLog.note("Play counts put right: $n too many taken off"); Music.musicVersion++; Music.savedVersion++ }
        }
    }
    const val BEFORE = "plays-before-9.2.5.json"

    /** What the page says under its name. */
    fun about(): String = "Every song you've actually played in the Radon Player app, and only that: nothing here comes from Last.fm or from an imported history (Spotify, Apple Music). " +
        "This is the count the app uses for your stats when Last.fm isn't connected. It keeps counting while Last.fm is connected too, so it's always up to date. Plays on your other device come over at a Sync." +
        (made?.let { m -> if (m.plays == 0) "" else " %,d play%s".format(m.plays, if (m.plays != 1) "s" else "") +
            (if (m.since > 0) ", the first with a date on " + DateFormat.getDateInstance(DateFormat.LONG).format(java.util.Date(m.since * 1000)) else "") + "." } ?: "")
}
