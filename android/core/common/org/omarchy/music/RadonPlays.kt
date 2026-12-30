package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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
        Music.bg({ add(Music.plays.all()) }) { m, err ->
            busy = false
            stamp = now   // (one that went wrong isn't tried over and over: Refresh does)
            if (m != null) made = m else Crashes.note("Radon Player History couldn't be added up: ${err?.javaClass?.simpleName} ${err?.message?.take(120)}")
        }
    }

    /** (blocking) The lists of these plays. A play counted before the app kept each one's time is in All time only. */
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

    /** What the page says under its name. */
    fun about(): String = "Every song you've actually played in the Radon Player app, and only that: nothing here comes from Last.fm or from an imported history (Spotify, Apple Music). " +
        "This is the count the app uses for your stats when Last.fm isn't connected. It keeps counting while Last.fm is connected too, so it's always up to date. Plays on your other device come over at a Sync." +
        (made?.let { m -> if (m.plays == 0) "" else " %,d play%s".format(m.plays, if (m.plays != 1) "s" else "") +
            (if (m.since > 0) ", the first with a date on " + java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG).format(java.util.Date(m.since * 1000)) else "") + "." } ?: "")
}
