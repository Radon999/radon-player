package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Statistics › Plays not in your music: the counted songs that are none of yours ([MostPlayed.strays]), and its
 *  Duplicates: the ones that may be a song of yours under another name or on another album ([StrayPlayRules]), to
 *  merge (their plays count for your song from then on) or to say they aren't the same (never asked again). */
object StrayPlays {
    const val SCAN = "strayplays"   // Not the same: kept as the scans' Never show is

    /** A counted song and the songs of yours it may be (each with why, and its plays now). */
    class Row(val stray: MostPlayed.Stray, val found: List<Triple<Track, String, Int>>)

    var dupesOn by mutableStateOf(false)
    var dupes by mutableStateOf<List<Row>?>(null)
        private set
    var looking by mutableStateOf(false)
        private set
    /** What is picked to merge: a stray's [key] -> the id of your song. */
    val picks = androidx.compose.runtime.mutableStateMapOf<String, String>()
    /** Duplicates' drop-downs (one for each reason a duplicate was found): the ones open. */
    val open = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    fun key(s: MostPlayed.Stray) = s.counts.first().let { songPickKey(it.title, it.artist) + "|" + PlaysApart.albumKey(it.album) }
    fun hidden(s: MostPlayed.Stray) = ScanIgnore.has(SCAN, key(s))

    /** Look through them all (away from the screen). */
    fun look() {
        if (looking) return
        looking = true
        Music.bg({
            val strays = MostPlayed.strays()
            // your songs: your files and downloads, and the songs in your playlists
            val seen = HashSet<String>()
            // (not a playlist's song whose file isn't on this device while another copy of the song is: plays merged
            // into it had no row to land on, your copy being on another album, so they stayed in the list for good)
            val mine = (Music.mySongs() + runCatching { Music.lists.all().flatMap { it.tracks } }.getOrDefault(emptyList())
                .filter { !MostPlayed.notHere(it) || YourCopies.localCopies[Stats.statsKey(it.title, it.artist)].isNullOrEmpty() }).filter { seen.add(it.id) }
            val ix = StrayPlayRules.Index(mine.map { it.title to it.artist })
            val plays = MostPlayed.songs("all").associate { it.id to it.plays }
            strays.mapNotNull { s ->
                val c = s.counts.first()
                val found = StrayPlayRules.find(ix, c.title, c.artist).map { f -> Triple(mine[f.at], f.why, plays[mine[f.at].id] ?: 0) }
                    .filter { it.first.id != s.track.id }
                if (found.isEmpty()) null else Row(s, found)
            }
        }) { r, err -> looking = false; dupes = r ?: emptyList(); if (err != null) logWarn("strays", err) }
    }

    /** Merge what is picked: each counted song is your song from now on (its name, and the album its plays go on). */
    fun merge() {
        val rows = dupes.orEmpty()
        val songs = HashMap<String, String>(); val albums = HashMap<String, String>()
        var n = 0; var nothing = 0
        for (r in rows) {
            val id = picks[key(r.stray)] ?: continue
            val m = r.found.firstOrNull { it.first.id == id }?.first ?: continue
            // Nothing to write down: the same name on the same album already (it isn't counted as merged)
            if (r.stray.counts.all { c -> StrayPlayRules.merge(c.title, c.artist, c.album, m.title, m.artist, m.album).let { it.first == null && it.second.isEmpty() } }) { nothing++; continue }
            n++
            // An old note counting your song's own name as the name merged now (the song once had it): taken away, or
            // the two notes only swap the plays and the duplicate stays for good
            val own = songPickKey(m.title, m.artist)
            if (StrayPlayRules.circles(Music.songPicks, own, r.stray.counts.mapTo(HashSet()) { songPickKey(it.title, it.artist) })) songs[own] = ""
            for (c in r.stray.counts) {
                val (song, onto) = StrayPlayRules.merge(c.title, c.artist, c.album, m.title, m.artist, m.album)
                song?.let { songs[it.first] = it.second }
                onto.forEach { albums[it.first] = it.second }
            }
        }
        picks.clear()
        if (n == 0) { if (nothing > 0) Music.toast("Nothing to merge: ${if (nothing == 1) "it has" else "they have"} the same name and album as your song already"); return }
        // What each note was before (\u0001: there was none), so the merge can be undone exactly
        val was = songs.keys.map { "s\t$it\t" + (Music.songPicks[it] ?: "\u0001") } + albums.keys.map { "a\t$it\t" + (Music.albumPicks[it] ?: "\u0001") }
        Prefs.setText(LAST, "$n\n" + was.joinToString("\n")); lastVersion++
        if (albums.isNotEmpty()) Music.albumPicks = Music.albumPicks + albums
        if (songs.isNotEmpty()) Music.addSongPicks(songs) else { Music.saveState(); Stats.refresh(force = true) }
        Music.toast("Merged $n song${if (n != 1) "s" else ""}: adding your plays up again…")
    }

    private const val LAST = "stray_merge_last"
    private var lastVersion by mutableStateOf(0)
    /** How many songs the last merge was of (0: none to undo). */
    val lastMerged: Int get() { lastVersion; return Prefs.text(LAST).substringBefore('\n').toIntOrNull() ?: 0 }

    /** Undo the last merge: every note it wrote is put back as it was, and the plays are added up again. */
    fun undo() {
        val lines = Prefs.text(LAST).split('\n').drop(1).map { it.split('\t') }.filter { it.size == 3 }
        if (lines.isEmpty()) return
        var songs = Music.songPicks; var albums = Music.albumPicks
        for ((kind, k, v) in lines) {
            if (kind == "s") songs = if (v == "\u0001") songs - k else songs + (k to v)
            else albums = if (v == "\u0001") albums - k else albums + (k to v)
        }
        Music.songPicks = songs; Music.albumPicks = albums
        Prefs.setText(LAST, ""); lastVersion++
        Music.saveState(); Stats.refresh(force = true)
        Music.toast("Merge undone: adding your plays up again…")
        if (dupesOn) look()
    }

    // ---- Remembered merges: every merge the app keeps, to take any away again ----

    var notesOn by mutableStateOf(false)
    /** The merges ticked to take away (their [MergeNotes.Note.key]). */
    val noteTicks = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    /** Each note's key -> the name its plays really have, and how many there are (null until looked up). */
    var noteNames by mutableStateOf<Map<String, Pair<String, Int>>?>(null)
        private set

    fun notes(): List<MergeNotes.Note> = MergeNotes.list(Music.songPicks, Music.albumPicks)

    fun openNotes() {
        notesOn = true; noteTicks.clear()
        val keys = notes().mapTo(HashSet()) { it.key }
        Music.bg({ Stats.namesUnder(keys) }) { r, err -> noteNames = r ?: emptyMap(); if (err != null) logWarn("merge notes", err) }
    }

    /** Take the ticked merges away: their notes are gone (on your other device too, at the next sync), and the plays
     *  are added up again without them, so each name's plays are counted where they were before the merge. */
    fun removeNotes() {
        val picked = notes().filter { noteTicks[it.key] == true }
        noteTicks.clear()
        if (picked.isEmpty()) return
        val (songs, albums) = MergeNotes.remove(Music.songPicks, Music.albumPicks, picked)
        Music.songPicks = songs; Music.albumPicks = albums
        Prefs.setText(LAST, ""); lastVersion++   // (the last merge's undo could put one of them back)
        Music.saveState(); Stats.refresh(force = true)
        Music.toast("Removed ${picked.size} merge${if (picked.size != 1) "s" else ""}: adding your plays up again…")
        if (dupesOn) look()
    }

    fun notTheSame(s: MostPlayed.Stray) { picks.remove(key(s)); ScanIgnore.add(SCAN, key(s)) }
}
