package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

// The app's files, in the same shapes as the desktop's: library.json (songs saved here),
// missing.json, playlists.json, plays.json and state.json, in the app's private folder.


/** Whether a content:// (or file) address still opens: songs deleted by hand drop out. */
fun uriExists(ctx: Ctx, uri: String): Boolean = ctx.uriExists(uri)

/** A saved song: the track, where its FLAC is, and what the tagger learnt. */
@Serializable
data class LibEntry(
    val id: String, val source: String = "ytm", val title: String = "", val artist: String = "", val album: String = "",
    val duration: Double = 0.0, val thumb: String = "", val isrc: String? = null, val apple: String? = null,
    val spotify: String? = null, val file: String = "", val art: String = "", val added: Double = 0.0,
    val format: String = "", val quality: String = "", val tidal: Long? = null, val plays: Int = 0,
    val last: Double = 0.0, val tagged: Int = 0, val genre: String = "",
) {
    fun track() = Track(id = id, source = source, title = title, artist = artist, album = album, duration = duration,
        thumb = thumb, isrc = isrc, tidal = tidal, apple = apple, spotify = spotify, added = added)
}

class Library(private val ctx: Ctx) {
    private val file = File(ctx.filesDir, "library.json")
    private val missingFile = File(ctx.filesDir, "missing.json")
    val artDir = File(ctx.filesDir, "art").apply { mkdirs() }
    private val ser = MapSerializer(String.serializer(), LibEntry.serializer())
    private val missingSer = MapSerializer(String.serializer(), Double.serializer())
    val items: MutableMap<String, LibEntry> =
        readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() }?.toMutableMap() ?: mutableMapOf()
    private val missing: MutableMap<String, Double> =
        readText(missingFile)?.let { runCatching { JSON.decodeFromString(missingSer, it) }.getOrNull() }?.toMutableMap()
            ?: mutableMapOf()

    /** Drop the songs whose file was deleted by hand (off the main thread: it opens each). Only ones surely gone: one
     *  the phone just wouldn't open for a moment stays (it used to drop out of Downloads). */
    @Synchronized
    fun prune() {
        val gone = items.filterValues { it.file.isNotEmpty() && ctx.uriMissing(it.file) }.keys
        if (gone.isNotEmpty()) {
            gone.forEach { items.remove(it) }
            save()
        }
    }

    @Synchronized
    fun save() = writeAtomic(file, JSON.encodeToString(ser, items))

    /** Downloads' Refresh: what's saved in library.json read again and added to what's known (none dropped), and any
     *  whose file is surely gone taken off. Off the main thread. Returns how many came in. */
    @Synchronized
    fun refresh(): Int {
        val disk = readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() } ?: emptyMap()
        var n = 0
        for ((k, e) in disk) if (k !in items) { items[k] = e; n++ }
        prune()
        if (n > 0) save()
        return n
    }

    fun has(id: String) = items.containsKey(id)
    fun file(id: String) = items[id]?.file
    fun isFlac(id: String) = items[id]?.format == "flac"

    @Synchronized
    fun add(t: Track, path: String, art: String?, format: String, quality: String = "", tidal: Long? = null,
            isrc: String? = null, extra: LibEntry? = null) {
        val old = items[t.id]
        items[t.id] = LibEntry(
            id = t.id, source = t.source, title = t.title, artist = t.artist, album = t.album, duration = t.duration,
            thumb = t.thumb, isrc = isrc ?: t.isrc, apple = t.apple, spotify = t.spotify, file = path, art = art ?: "",
            added = now(), format = format, quality = quality.ifEmpty { extra?.quality ?: "" }, tidal = tidal ?: t.tidal,
            plays = old?.plays ?: 0, last = old?.last ?: 0.0, tagged = extra?.tagged ?: 0, genre = extra?.genre ?: "",
        )
        save()
        // (8.4.27, the owner's) a streamed library song downloaded: its moods go with it, into its file
        runCatching { Music.bg({ Moods.adopt(); Unit }) }
    }

    @Synchronized
    fun update(id: String, f: (LibEntry) -> LibEntry) {
        items[id]?.let { items[id] = f(it); save() }
    }

    /** The saved FLAC of Tidal track tidalId, whichever service it was saved from. */
    fun byTidal(tidalId: Long): LibEntry? = items.values.firstOrNull { it.tidal == tidalId && it.format == "flac" }

    @Synchronized
    fun played(id: String) {
        items[id]?.let { items[id] = it.copy(plays = it.plays + 1, last = now()); save() }
    }

    /** A saved song whose file is gone: forgotten, and nothing deleted (there's nothing left of it to delete). */
    @Synchronized
    fun forget(id: String) { if (items.remove(id) != null) save() }

    /** Forget a saved song and delete its file (unless another service's entry shares it). */
    @Synchronized
    fun remove(id: String) {
        val t = items.remove(id) ?: return
        val shared = items.values.flatMap { listOf(it.file, it.art) }.toSet()
        if (t.file !in shared) runCatching {
            val folder = runCatching { FileTags.folderOf(ctx, t.file) }.getOrNull()   // asked before the file goes (the phone)
            ctx.deleteUri(t.file)
            FolderCleanup.after(listOf(folder))   // its folder too, if no music is left in it
        }
        if (t.art.isNotEmpty() && t.art !in shared) File(t.art).delete()
        save()
    }

    @Synchronized
    fun markMissing(id: String, isMissing: Boolean = true) {
        if (isMissing) missing[id] = now() else if (missing.remove(id) == null) return
        writeAtomic(missingFile, JSON.encodeToString(missingSer, missing))
    }

    fun recentlyMissing(id: String) = now() - (missing[id] ?: 0.0) < RETRY_MISSING

    fun tracks(): List<LibEntry> = items.values.sortedWith(compareByDescending<LibEntry> { it.last }.thenByDescending { it.added })

    companion object {
        const val RETRY_MISSING = 7 * 86400   // look again for songs Tidal didn't have after a week
    }
}

/** Seconds of a song (or half of a shorter one) before it counts as played. */
const val PLAY_AFTER = 30
const val RECENT_SHOWN = 180

@Serializable
data class PlayEntry(val plays: Int = 0, val last: Double = 0.0, val track: Track, val at: List<Long> = emptyList())

/** What you've played here, when last and how often: Recently played and Most played. */
class Plays(ctx: Ctx) {
    private val file = File(ctx.filesDir, "plays.json")
    private val ser = MapSerializer(String.serializer(), PlayEntry.serializer())
    val items: MutableMap<String, PlayEntry> =
        readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() }?.toMutableMap() ?: mutableMapOf()

    // (9.0, the owner's: smaller saves after each play) Every play wrote the whole history out where it was counted, on
    // the thread that keeps the music's clock (thousands of songs put into text, every song). It is written on a thread
    // of its own now, and plays counted close together are written once. The file is still the whole history, as the
    // backup, the sync and the PC read it.
    private val pending = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var retired = false
    private fun save() {
        if (retired || !pending.compareAndSet(false, true)) return
        WRITER.execute {
            pending.set(false)
            if (retired) return@execute
            val text = synchronized(this) { JSON.encodeToString(ser, items) }
            runCatching { if (!retired) writeAtomic(file, text) }
        }
    }
    /** Every song played here, as it stands now. */
    @Synchronized
    fun all(): List<PlayEntry> = items.values.toList()
    /** (blocking) Everything counted is in the file now. */
    fun flush() { runCatching { WRITER.submit {}.get(20, java.util.concurrent.TimeUnit.SECONDS) } }
    /** (blocking) This one is being replaced (a sync or a backup put another file in its place): what it has is written,
     *  and it writes nothing after. */
    fun retire() { flush(); retired = true; flush() }
    companion object {
        private val WRITER = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "plays-save").apply { isDaemon = true } }
    }

    @Synchronized
    fun add(t: Track) {
        val e = items[t.id]
        items[t.id] = PlayEntry((e?.plays ?: 0) + 1, now(), t.slim(), ((e?.at ?: emptyList()) + now().toLong()).takeLast(PlayCountRules.CAP))
        save()
    }

    /** A song's file was cut: the song as it is kept here is that long now. */
    @Synchronized
    fun retime(id: String, secs: Double) {
        val e = items[id] ?: return
        items[id] = e.copy(track = e.track.copy(duration = secs))
        save()
    }

    /** Another device's plays (This app's own play history): each song's added to yours of the same name and artist
     *  ([PlayCountRules]), a song you never played here added as it is. (songs changed, plays added). */
    @Synchronized
    fun mergeIn(theirs: List<PlayEntry>): Pair<Int, Int> {
        // (9.0.4: two songs of one name are two: each one's plays go to its own)
        val mine = HashMap<Pair<String, String>, MutableList<String>>()
        for ((id, e) in items) mine.getOrPut(songKey(e.track)) { ArrayList(1) } += id
        var songs = 0; var plays = 0
        for (e in theirs) {
            if (e.plays <= 0 && e.at.isEmpty()) continue
            val ids = mine.getOrPut(songKey(e.track)) { ArrayList(1) }
            val copy = StreamLibraryRules.copyOf(e.track)
            val id = ids.getOrNull(StreamLibraryRules.which(copy, ids.map { StreamLibraryRules.copyOf(items.getValue(it).track) }))
            val old = id?.let { items[it] }
            val m = PlayCountRules.together(PlayCountRules.trusted(old?.plays ?: 0, old?.at ?: emptyList()), PlayCountRules.trusted(e.plays, e.at))
            if (old == null && m.count == 0) continue
            if (old != null && m.count == old.plays && m.times == old.at) continue
            songs++; plays += m.count - (old?.plays ?: 0)
            val t = old?.track ?: e.track
            val at = id ?: (if (e.track.id in items) StreamLibraryRules.apart(e.track.id, copy) else e.track.id).also { ids += it }
            items[at] = PlayEntry(m.count, maxOf(old?.last ?: 0.0, e.last), t, m.times)
        }
        if (songs > 0) save()
        return songs to plays
    }

    /** Recently played: the last RECENT_SHOWN songs, a new one pushing the oldest off the bottom. */
    fun recent(n: Int = RECENT_SHOWN) = items.values.sortedByDescending { it.last }.take(n).map { it.track }

    /** Songs gone (replaced by keep): their plays go to it. */
    @Synchronized
    fun merge(gone: Set<String>, keep: Track) {
        val moved = gone.mapNotNull { items.remove(it) }
        if (moved.isEmpty()) return
        val e = items[keep.id]
        // (9.2.5: with the time of each play. They were dropped here, and a count without its times was added again at a sync)
        val all = listOfNotNull(e) + moved
        val at = all.flatMap { it.at }.distinct().sorted()
        items[keep.id] = PlayEntry(at.size + all.sumOf { maxOf(0, it.plays - it.at.size) }, all.maxOf { it.last }, keep, at.takeLast(PlayCountRules.CAP))
        save()
    }

    /** Whether some count can't be what was played: more than its times ([PlayCountRules]). */
    @Synchronized
    fun doubtful(): Boolean = items.values.any { it.at.size < PlayCountRules.CAP && it.plays != it.at.size }

    /** (blocking) Every count put right by its times and the listening diary ([PlayCountRules.tidy]), song by song (all the
     *  copies of one together). How many plays too many went. */
    fun tidy(diary: List<ListenLog.Entry>): Int {
        val heard = diary.groupBy { songKey(Track(it.id, title = it.title, artist = it.artist)) }
        return synchronized(this) {
            var less = 0; var any = false
            val songs = StreamLibraryRules.bySong(items.entries.map { it.key to it.value }.sortedBy { it.first }) { it.second.track }
            // (two songs of one name: each stretch of the diary is the one's whose album it has)
            val named = songs.map { it[0].second.track }.groupBy { songKey(it) }
            for (song in songs) {
                val first = song[0].second.track
                val t = song.map { it.second.track }.maxByOrNull { it.duration }!!
                val twins = named.getValue(songKey(first))
                val mine = heard[songKey(first)].orEmpty().filter { twins.size == 1 ||
                    maxOf(0, StreamLibraryRules.which(StreamLibraryRules.Copy(it.album.trim()), twins.map { x -> StreamLibraryRules.copyOf(x) })) == twins.indexOf(first) }
                val right = PlayCountRules.tidy(song.map { (_, e) -> PlayExportRules.Counted(e.plays, e.at) }, mine.map { PlayCountRules.Heard(it.t, it.secs) },
                    t.duration, song.indices.maxByOrNull { song[it].second.last } ?: 0) ?: continue
                any = true
                for ((i, c) in right.withIndex()) { val (id, e) = song[i]; less += e.plays - c.count; items[id] = e.copy(plays = c.count, at = c.times) }
            }
            if (any) save()
            less
        }
    }
    fun top(n: Int = 200) = items.values.filter { it.plays > 0 }.sortedWith(compareByDescending<PlayEntry> { it.plays }.thenByDescending { it.last })
        .take(n).map { it.track.copy(plays = it.plays) }
}

@Serializable
data class Playlist(val id: String, val name: String, val created: Double, val updated: Double, val tracks: List<Track> = emptyList(),
                    val smart: Smart? = null, val discovery: Discovery? = null,
                    /** A synced playlist (true): kept the same on the phone and the PC by Sync. false: syncing was just
                     *  turned off (sent once more, so the other device's copy stays as a normal playlist). null: a normal one. */
                    val synced: Boolean? = null) {
    /** Its name as shown: a synced one with the ⇄ mark. */
    val shown: String get() = if (synced == true) "⇄ $name" else name
}

/** A discovery playlist (role "discover": an artist's songs you haven't got) or its "discovered" one
 *  (the ones you heard to the end, to review). */
@Serializable
data class Discovery(val artist: String, val role: String)

/** A smart playlist: its rules (see [SmartRules]), all of them or any one (any), its order, at most limit songs (0: all),
 *  and live (its songs change as your music does) or not (the songs it had when made or refreshed, kept in the
 *  playlist's tracks). moods and genres are 1.4's rules, kept so smart playlists made then still work. */
@Serializable
data class Smart(val moods: List<String> = emptyList(), val genres: List<String> = emptyList(),
                 val rules: List<SmartRule> = emptyList(), val any: Boolean = false, val order: String = "random",
                 val limit: Int = 0, val live: Boolean = true) {
    /** Every rule, 1.4's moods and genres as rules too. */
    fun allRules(): List<SmartRule> = rules + listOfNotNull(
        moods.takeIf { it.isNotEmpty() }?.let { m -> SmartRule("mood", "is", values = m.map { it.replaceFirstChar { c -> c.uppercase() } }) },
        genres.takeIf { it.isNotEmpty() }?.let { SmartRule("genre", "contains", values = it) })

    /** The same, with 1.4's moods and genres made into rules (for the editor). */
    fun upgraded() = copy(moods = emptyList(), genres = emptyList(), rules = allRules())

    /** In words: "Mood is Chill or Calm · Play count more than 5 plays". */
    fun words() = allRules().joinToString(if (any) " or " else " · ") { SmartRules.words(it) }.ifEmpty { "Every song" }
}

/** A playlist in a folder: one of yours (kind "mine") or a service's (kind "service", with the service's key). */
@Serializable
data class FolderItem(val kind: String, val source: String = "", val id: String, val title: String = "", val thumb: String = "") {
    val key get() = "$kind:$source:$id"

    companion object {
        fun mine(p: Playlist) = FolderItem("mine", "", p.id, p.name)
        fun service(a: Album, source: String) = FolderItem("service", source, a.id, a.title, a.thumb)
    }
}

@Serializable
data class PlaylistFolder(val id: String, val name: String, val playlists: List<FolderItem> = emptyList())

@Serializable
data class SongSpeed(val speed: Double = 1.0, val pitch: Boolean = false)

/** The speed you picked for songs (Speed…), kept by song so the same song from any service plays
 *  at it; the desktop's song-speeds.json. pitch: whether the pitch moves with the speed (the way a
 *  sped-up edit sounds) or stays where it is. */
class SongSpeeds(private val file: File) {
    private val ser = MapSerializer(String.serializer(), SongSpeed.serializer())
    var items: Map<String, SongSpeed> = readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() } ?: emptyMap()
        private set

    fun get(t: Track): SongSpeed = items[key(t)] ?: SongSpeed()

    @Synchronized
    fun set(tracks: List<Track>, speed: Double, pitch: Boolean = false) {
        val s = Math.round(speed.coerceIn(LOW, HIGH) * 100) / 100.0
        items = items.toMutableMap().apply { tracks.forEach { if (s == 1.0) remove(key(it)) else put(key(it), SongSpeed(s, pitch)) } }
        writeAtomic(file, JSON.encodeToString(ser, items))
    }

    companion object {
        const val LOW = 0.5
        const val HIGH = 2.0
        fun key(t: Track) = songKey(t).let { (a, b) -> "$a|$b" }
    }
}

/** Folders you name in the Library, each holding playlists: yours and your services'. A playlist is in a folder once. */
class PlaylistFolders(private val file: File) {
    private val ser = ListSerializer(PlaylistFolder.serializer())
    var items: List<PlaylistFolder> = readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() } ?: emptyList()
        private set

    private fun save() = writeAtomic(file, JSON.encodeToString(ser, items))
    fun all() = items.sortedBy { norm(it.name) }
    fun get(id: String) = items.firstOrNull { it.id == id }

    @Synchronized
    fun create(name: String): PlaylistFolder = PlaylistFolder(randomHex(6), name).also { items = items + it; save() }

    @Synchronized
    fun rename(id: String, name: String) { items = items.map { if (it.id == id) it.copy(name = name) else it }; save() }

    @Synchronized
    fun delete(id: String) { items = items.filter { it.id != id }; save() }

    /** Put a playlist in the folder; false if it's there already. */
    @Synchronized
    fun add(id: String, item: FolderItem): Boolean {
        val f = get(id) ?: return false
        if (f.playlists.any { it.key == item.key }) return false
        items = items.map { if (it.id == id) it.copy(playlists = it.playlists + item) else it }
        save()
        return true
    }

    @Synchronized
    fun remove(id: String, key: String) { items = items.map { if (it.id == id) it.copy(playlists = it.playlists.filter { p -> p.key != key }) else it }; save() }

    /** A playlist of yours was deleted: out of every folder. */
    @Synchronized
    fun forget(key: String) { items = items.map { it.copy(playlists = it.playlists.filter { p -> p.key != key }) }; save() }
}

/** The playlists you make here. Each song is in a playlist once; adding it again is a no-op. */
class Playlists(ctx: Ctx) {
    private val file = File(ctx.filesDir, "playlists.json")
    private val ser = ListSerializer(Playlist.serializer())
    var items: MutableList<Playlist> =
        readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() }?.toMutableList() ?: mutableListOf()
        private set

    private fun save() = writeAtomic(file, JSON.encodeToString(ser, items))
    /** Your playlists, the last changed first (smart playlists are apart: [smart]). */
    fun all() = items.filter { it.smart == null }.sortedByDescending { it.updated }
    /** Your smart playlists (Smart playlists), the last changed first. */
    fun smart() = items.filter { it.smart != null }.sortedByDescending { it.updated }
    fun get(id: String) = items.firstOrNull { it.id == id }
    /** A plain playlist of yours by its exact name (not a smart or discovery one), or null: Create artist playlist updates it. */
    fun named(name: String) = items.firstOrNull { it.name == name && it.smart == null && it.discovery == null }

    @Synchronized
    fun createSmart(name: String, smart: Smart, tracks: List<Track> = emptyList()): Playlist {
        // (its rules go across with it: the same smart playlist on the other device, filled from that device's music)
        val pl = Playlist(randomHex(6), name, now(), now(), tracks.map { it.slim() }, smart = smart, synced = if (Prefs.on(SyncPlaylists.AUTO, true)) true else null)
        items += pl
        save()
        return pl
    }

    /** A smart playlist's new name and rules (and, when it isn't live, the songs it keeps). */
    @Synchronized
    fun setSmart(id: String, name: String, smart: Smart, tracks: List<Track>) =
        edit(id) { it.copy(name = name, smart = smart, tracks = tracks.map { t -> t.slim() }, updated = now()) }

    /** Every playlist's songs through f (songs whose files moved). Two that become one song are kept once, at the first
     *  one's place: a playlist holds each song once ([add]), and before, a song whose file moved beside its new file
     *  already in the playlist (or the other device's file of it, taken as this one's) was left in it twice. touch: the
     *  playlists changed count as changed for Sync (not when each device only puts its own files in, which would send
     *  them back and forth). */
    @Synchronized
    fun remap(f: (Track) -> Track, touch: Boolean = false) {
        items = items.map { p ->
            // (9.0.5, the owner's: one of two songs called Clouds was gone from a playlist) two songs that aren't one song never
            // become one entry, whatever f takes them for: the second stays as it was
            val have = HashMap<String, Track>()
            val kept = p.tracks.mapNotNull { x ->
                val n = f(x); val first = have[n.id]
                when {
                    first == null -> n.also { have[n.id] = x }
                    n.id != x.id && x.id !in have && !StreamLibraryRules.same(first, x) && StreamLibraryRules.key(first) == StreamLibraryRules.key(x) -> x.also { have[x.id] = x }
                    else -> null
                }
            }
            if (kept == p.tracks) p else p.copy(tracks = kept, updated = if (touch || kept.size != p.tracks.size) now() else p.updated)
        }.toMutableList()
        save()
    }

    /** Take the songs at these places out of a playlist, if it still holds was (what you looked at); false if it changed since. */
    @Synchronized
    fun removeAt(id: String, was: List<Track>, at: Set<Int>): Boolean {
        val p = get(id) ?: return false
        if (p.tracks != was) return false
        if (at.isNotEmpty()) edit(id) { it.copy(tracks = it.tracks.filterIndexed { i, _ -> i !in at }, updated = now()) }
        return true
    }

    @Synchronized
    /** synced null: as the switch New playlists sync says (on from the start). */
    fun create(name: String, discovery: Discovery? = null, synced: Boolean? = null): Playlist {
        val pl = Playlist(randomHex(6), name, now(), now(), discovery = discovery, synced = if (synced ?: Prefs.on(SyncPlaylists.AUTO, true)) true else null)
        items += pl
        save()
        return pl
    }

    /** Synced with the other device or not (turned off: sent once more as off, then a normal playlist on both). */
    @Synchronized
    fun setSynced(id: String, on: Boolean) = edit(id) { it.copy(synced = if (on) true else if (it.synced == true) false else null, updated = now()) }

    @Synchronized
    fun rename(id: String, name: String) = edit(id) { it.copy(name = name, updated = now()) }

    @Synchronized
    fun delete(id: String) {
        items = items.filter { it.id != id }.toMutableList()
        save()
    }

    /** Add tracks to the end (or at index at); returns how many weren't in it already. */
    @Synchronized
    fun add(id: String, tracks: List<Track>, at: Int? = null): Int {
        val pl = get(id) ?: return 0
        val have = pl.tracks.map { it.id }.toMutableSet()
        val new = tracks.filter { have.add(it.id) }.map { it.slim() }
        if (new.isNotEmpty()) edit(id) {
            val i = (at ?: it.tracks.size).coerceIn(0, it.tracks.size)
            it.copy(tracks = it.tracks.take(i) + new + it.tracks.drop(i), updated = now())
        }
        return new.size
    }

    @Synchronized
    fun remove(id: String, ids: Set<String>) = edit(id) { p -> p.copy(tracks = p.tracks.filter { it.id !in ids }, updated = now()) }

    @Synchronized
    fun replaceTracks(id: String, tracks: List<Track>) = edit(id) { p -> p.copy(tracks = tracks, updated = now()) }

    /** Songs ids, renamed by f in every playlist they're in (their tags were edited). */
    @Synchronized
    fun retitle(ids: Set<String>, f: (Track) -> Track) {
        if (items.none { p -> p.tracks.any { it.id in ids } }) return
        items = items.map { p -> p.copy(tracks = p.tracks.map { if (it.id in ids) f(it) else it }) }.toMutableList()
        save()
    }

    private fun edit(id: String, f: (Playlist) -> Playlist) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) {
            items[i] = f(items[i])
            save()
        }
    }
}
