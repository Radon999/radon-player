package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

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
            }.also { rows -> whys = stuckIn(rows) }
        }) { r, err -> looking = false; lookedAt = Stats.recounts; dupes = r ?: emptyList(); stuck.clear(); whys?.let { stuck.putAll(it) }; if (err != null) logWarn("strays", err) }
    }

    // ---- Merged, and still in the list: why, and a way to put them all away ----

    private const val TRIED = "stray_merge_tried"
    /** The rows merged ([key] -> the id of the song merged into), until they leave the list. */
    private fun tried(): Map<String, String> = Prefs.text(TRIED).split('\n').mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
    private fun setTried(m: Map<String, String>) = Prefs.setText(TRIED, m.entries.joinToString("\n") { it.key + "\t" + it.value })
    /** The counts as they were when the last merge was made (its recount not in yet while they are the same). */
    @Volatile private var mergedAt = -1
    @Volatile private var lookedAt = -1
    @Volatile private var whys: Map<String, String>? = null
    /** The rows merged that the recount left in the list: [key] -> why, in plain words. */
    val stuck = androidx.compose.runtime.mutableStateMapOf<String, String>()

    /** Whether the list should be looked through again: a merge's recount is in since the last look. */
    fun stale(): Boolean = dupesOn && !looking && !Stats.counting && lookedAt >= 0 && lookedAt != Stats.recounts

    /** A row's plays as your histories have them ([Stats.rawGroups]): the count's own album's, and for the song's
     *  main album the plays that came with no album (they are added to it). */
    private fun rawOf(s: MostPlayed.Stray, groups: Map<String, Map<Triple<String, String, String>, Int>>) = rawOf(s.counts, groups)
    private fun rawOf(counts: List<Stats.Song>, groups: Map<String, Map<Triple<String, String, String>, Int>>): Map<Triple<String, String, String>, Int> {
        val out = HashMap<Triple<String, String, String>, Int>()
        for (c in counts) {
            val v = if (PlaysApart.ownSingle(c.title, c.album)) "" else PlaysApart.albumKey(c.album)
            groups[Stats.groupKey(c.title, c.artist, v)]?.let { out.putAll(it) }
            if (v.isNotEmpty() && PlaysApart.split[Stats.statsKey(c.title, c.artist)]?.firstOrNull()?.firstOrNull() == v)
                groups[Stats.groupKey(c.title, c.artist, "")]?.let { out.putAll(it) }
        }
        return out
    }

    /** (blocking) Of the rows found, the ones merged already and still there, each with why. A merged row that has
     *  left the list is forgotten. Nothing is said while the merge's recount isn't in yet. */
    private fun stuckIn(rows: List<Row>): Map<String, String> {
        val was = tried()
        if (was.isEmpty()) return emptyMap()
        if (Stats.counting || (mergedAt >= 0 && mergedAt == Stats.recounts)) return emptyMap()
        val here = rows.associateBy { key(it.stray) }
        val still = was.filterKeys { it in here }
        if (still.size != was.size) setTried(still)
        if (still.isEmpty()) return emptyMap()
        val groups = runCatching { Stats.rawGroups() }.getOrDefault(emptyMap())
        return still.mapValues { (k, id) ->
            val r = here.getValue(k)
            val m = r.found.firstOrNull { it.first.id == id }?.first ?: r.found.first().first
            val mine = songPickKey(m.title, m.artist)
            StrayPlayRules.whyStuck(rawOf(r.stray, groups).map { (raw, n) ->
                val (t, a, on) = Stats.countsAs(raw.first, raw.second, raw.third)
                StrayPlayRules.Raw(raw.first, raw.second, raw.third, n, songPickKey(t, a) == mine, on)
            }, m.album)
        }
    }

    /** Where a row's plays come from (7.0.1), copied to paste into a message: the counts the row is made of, every
     *  name, artist and album those plays have in your histories with how many and what each counts as now, the plays
     *  added by hand or given at a cut, and the songs of yours by that name. Nothing is changed. */
    fun explain(t: Track, done: (String) -> Unit) {
        Music.toast("Looking through your histories…")
        Music.bg({
            val counts = MostPlayed.countsOf(t)
            val groups = runCatching { Stats.rawGroups() }.getOrDefault(emptyMap())
            val k = Stats.statsKey(t.title, t.artist)
            val yours = runCatching { Music.mySongs() }.getOrDefault(emptyList())
            val same = yours.filter { Stats.statsKey(it.title, it.artist).first.let { n -> n == k.first || n.contains(k.first) || k.first.contains(n) } &&
                Stats.statsKey(it.title, it.artist).second == k.second }.take(8)
            val edits = runCatching { PlayEditRules.parse(Prefs.text(PlayEditRules.PREF)) }.getOrDefault(emptyList())
                .filter { Stats.statsKey(it.title, it.artist) == k }
            val cuts = runCatching { SeparatedRules.parse(Prefs.text(SeparatedRules.PREF)) }.getOrDefault(emptyList())
                .filter { p -> SeparatedRules.keys(p).any { it == k } || Stats.statsKey(p.part, p.artist) == k || SeparatedRules.stayedGuess(p)?.let { Stats.statsKey(it, p.artist) } == k }
            buildString {
                append("Radon Player ${Updater.version} · where these plays come from\n")
                append("The row: “${t.title}” / ${t.artist} / ${t.album} · ${t.plays} plays · ${if (t.isFile || t.file != null) "a file of yours" else if (runCatching { Music.lib.has(t.id) }.getOrDefault(false)) "a download of yours" else "not a song of yours here"} · id ${t.id.take(24)}\n")
                append("Counted as (${counts.sumOf { it.plays }}):\n")
                counts.forEach { append("  ${it.title} / ${it.artist} / ${it.album} · ${it.plays} (last.fm ${it.lastfm}, spotify ${it.spotify}, apple ${it.apple}, deezer ${it.deezer}, here ${it.here})\n") }
                append("In your histories:\n")
                rawOf(counts, groups).entries.sortedByDescending { it.value }.forEach { (raw, n) ->
                    val (ct, ca, on) = Stats.countsAs(raw.first, raw.second, raw.third)
                    append("  ${raw.first} / ${raw.second} / ${raw.third} · $n -> $ct / $ca / $on\n") }
                append("Added by hand (Edit plays): " + edits.joinToString("; ") { "${it.title} / ${it.album} ${if (it.delta >= 0) "+" else ""}${it.delta}" }.ifEmpty { "none" } + "\n")
                append("Cuts: " + cuts.joinToString("; ") { "“${it.was}” -> new song “${it.part}”, given ${it.carried} plays, stayed id ${it.id.take(24)} (${if (yours.any { y -> y.id == it.id }) "here" else "not on this device"})" }.ifEmpty { "none" } + "\n")
                append("Your songs by that name here:\n")
                same.forEach { append("  ${it.title} / ${it.artist} / ${it.album} · id ${it.id.take(24)}\n") }
                if (same.isEmpty()) append("  none\n")
            }
        }) { text, err -> if (text != null) done(text) else Music.toast("Couldn't look: ${err?.message?.take(80)}") }
    }

    /** Put every row that won't merge away (as Not the same does; Show all again brings them back). */
    fun hideStuck() {
        val keys = stuck.keys.toList()
        if (keys.isEmpty()) return
        keys.forEach { picks.remove(it); ScanIgnore.add(SCAN, it) }
        setTried(tried() - keys.toSet()); stuck.clear()
        Music.toast("Hidden ${keys.size}: Show all again brings them back")
    }

    /** Merge what is picked: each counted song is your song from now on (its name, and the album its plays go on).
     *  The notes are written under every name and album the row's plays have in your histories ([Stats.rawGroups]),
     *  not only the one the row shows: a play that came under another name (one merged or renamed before) was missed,
     *  and its row stayed in the list for good. */
    fun merge() {
        val chosen = dupes.orEmpty().mapNotNull { r ->
            val id = picks[key(r.stray)] ?: return@mapNotNull null
            r.found.firstOrNull { it.first.id == id }?.first?.let { r to it }
        }
        picks.clear()
        if (chosen.isEmpty()) return
        Music.toast("Merging…")
        Music.bg({ runCatching { Stats.rawGroups() }.getOrDefault(emptyMap()) }) { groups, _ -> write(chosen, groups ?: emptyMap()) }
    }

    /** This is a song of mine…, for a row of Plays not in your music (t: the row, mine: your song): merged as
     *  Duplicates merges, under every name and album its plays have in your histories and with an old note the other
     *  way taken off. (6.0.4: it wrote one note from the row's shown name only, so a row whose plays came under
     *  another spelling, or whose song once had the other name, said it was done and stayed: the owner's "ALWAYS".)
     *  False: t is no such row. */
    fun mergeOne(t: Track, mine: Track): Boolean {
        val s = runCatching { MostPlayed.strays() }.getOrNull()?.firstOrNull { it.track.id == t.id } ?: return false
        Music.toast("Merging…")
        Music.bg({ runCatching { Stats.rawGroups() }.getOrDefault(emptyMap()) }) { groups, _ ->
            val before = Stats.recounts
            if (write(listOf(Row(s, listOf(Triple(mine, "", 0))) to mine), groups ?: emptyMap())) after(s, mine, before)
            else Crashes.note("This is a song of mine: nothing to write down for " + told(s, mine, groups ?: emptyMap()))
        }
        return true
    }

    /** A row and your song, with every name the row's plays have and what the notes make of each: for Settings › Problems. */
    private fun told(s: MostPlayed.Stray, mine: Track, groups: Map<String, Map<Triple<String, String, String>, Int>>): String =
        "“${s.track.title}” by “${s.track.artist}” on “${s.track.album}” (${s.track.plays} plays) into your “${mine.title}” by “${mine.artist}” on “${mine.album}”. Counted as: " +
            s.counts.joinToString("; ") { "${it.title} / ${it.artist} / ${it.album} (${it.plays})" } + ". In your histories: " +
            rawOf(s, groups).entries.joinToString("; ") { (raw, n) -> val (t, a, on) = Stats.countsAs(raw.first, raw.second, raw.third)
                "${raw.first} / ${raw.second} / ${raw.third} ($n) -> $t / $a / $on" }.ifEmpty { "nothing found" }

    /** Once the plays are added up again after [mergeOne]: how many plays your song has now, or, with the row still
     *  there, why (as Duplicates does for its own), with the details in Settings › Problems to copy. (9.0.5: it waited for
     *  the counts to differ. A recount that failed, or that changed nothing, left them the very same, and so exactly
     *  then nothing was said: the owner's "it says that it's merging the plays, but never does".) */
    private fun after(s: MostPlayed.Stray, mine: Track, before: Int) {
        Music.scope.launch {
            var n = 0
            while (n++ < 240 && (Stats.counting || Stats.recounts == before)) kotlinx.coroutines.delay(500)
            Stats.failed?.let { e ->
                Crashes.caught(e, "This is a song of mine: adding the plays up")
                Music.toast("The merge is written down, but your plays couldn't be added up again: ${e.message?.take(80) ?: e.javaClass.simpleName}. It takes hold the next time they are (Refresh)")
                return@launch
            }
            if (Stats.counting || Stats.recounts == before) { Music.toast("The merge is written down; your plays are still being added up"); return@launch }
            Music.bg({
                val still = MostPlayed.strays().firstOrNull { it.track.id == s.track.id }
                if (still == null) {
                    val plays = MostPlayed.songs("all").firstOrNull { it.id == mine.id }?.plays ?: 0
                    "“${mine.title}” by ${mine.artist}" + if (plays > 0) " has %,d play%s now".format(plays, if (plays != 1) "s" else "") else ": merged"
                } else {
                    val groups = runCatching { Stats.rawGroups() }.getOrDefault(emptyMap())
                    val own = songPickKey(mine.title, mine.artist)
                    Crashes.note("This is a song of mine: still listed after the merge: " + told(still, mine, groups))
                    "“${s.track.title}”: " + StrayPlayRules.whyStuck(rawOf(still, groups).map { (raw, c) ->
                        val (t, a, on) = Stats.countsAs(raw.first, raw.second, raw.third)
                        StrayPlayRules.Raw(raw.first, raw.second, raw.third, c, songPickKey(t, a) == own, on) }, mine.album) + " The details are in Settings › Problems."
                }
            }) { said, err -> if (said != null) Music.toast(said) else if (err != null) logWarn("merge one", err) }
        }
    }

    private fun write(chosen: List<Pair<Row, Track>>, groups: Map<String, Map<Triple<String, String, String>, Int>>): Boolean {
        val songs = HashMap<String, String>(); val albums = HashMap<String, String>()
        val done = HashMap<String, String>()
        var n = 0; var nothing = 0
        for ((r, m) in chosen) {
            // every name the row's plays have: the one shown, and each as the histories have it
            val names = (r.stray.counts.map { Triple(it.title, it.artist, it.album) } + rawOf(r.stray, groups).keys).distinct()
            // Nothing to write down: the same name on the same album already (it isn't counted as merged)
            if (names.all { c -> StrayPlayRules.merge(c.first, c.second, c.third, m.title, m.artist, m.album).let { it.first == null && it.second.isEmpty() } }) { nothing++; continue }
            n++; done[key(r.stray)] = m.id
            // An old note counting your song's own name as the name merged now (the song once had it): taken away, or
            // the two notes only swap the plays and the duplicate stays for good
            val own = songPickKey(m.title, m.artist)
            if (StrayPlayRules.circles(Music.songPicks, own, names.mapTo(HashSet()) { songPickKey(it.first, it.second) })) songs[own] = ""
            for (c in names) {
                val (song, onto) = StrayPlayRules.merge(c.first, c.second, c.third, m.title, m.artist, m.album)
                song?.let { songs[it.first] = it.second }
                onto.forEach { albums[it.first] = it.second }
            }
        }
        if (n == 0) { if (nothing > 0) Music.toast("Nothing to merge: ${if (nothing == 1) "it has" else "they have"} the same name and album as your song already" +
            (if (chosen.size == 1) ". Its plays are in your histories under exactly your song's name and album, so there is nothing to move; the details are in Settings › Problems" else "")); return false }
        // What each note was before (\u0001: there was none), so the merge can be undone exactly
        val was = songs.keys.map { "s\t$it\t" + (Music.songPicks[it] ?: "\u0001") } + albums.keys.map { "a\t$it\t" + (Music.albumPicks[it] ?: "\u0001") }
        Prefs.setText(LAST, "$n\n" + was.joinToString("\n")); lastVersion++
        setTried(tried() + done); mergedAt = Stats.recounts; done.keys.forEach { stuck.remove(it) }
        if (albums.isNotEmpty()) Music.albumPicks = Music.albumPicks + albums
        if (songs.isNotEmpty()) Music.addSongPicks(songs) else { Music.saveState(); Stats.refresh(force = true, kept = true) }
        Music.toast("Merged $n song${if (n != 1) "s" else ""}: adding your plays up again…")
        return true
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
        setTried(emptyMap()); stuck.clear()
        Music.saveState(); Stats.refresh(force = true, kept = true)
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
        Music.saveState(); Stats.refresh(force = true, kept = true)
        Music.toast("Removed ${picked.size} merge${if (picked.size != 1) "s" else ""}: adding your plays up again…")
        if (dupesOn) look()
    }

    fun notTheSame(s: MostPlayed.Stray) { picks.remove(key(s)); stuck.remove(key(s)); ScanIgnore.add(SCAN, key(s)) }
}
