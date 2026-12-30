package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.text.Normalizer

// The desktop's 1.2 additions, on the phone: favorites, skips, a song's own volume, telling
// copies of a song apart, and where downloads go. The same files and rules as the desktop's.

/** Letters and digits only, run together: "That’s All I Need" and "Thats all I need" are one. */
fun squashKey(s: String?): String =
    Normalizer.normalize(s ?: "", Normalizer.Form.NFKD).filter { it.code < 128 }.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

/** Each artist of t, squashed, without a leading "the". */
fun looseArtists(t: Track): Set<String> =
    t.artist.split(Regex("(?i),|&|\\bfeat\\.?|\\bft\\.?|\\bx\\b|\\band\\b")).map { squashKey(it).removePrefix("the") }
        .filter { it.isNotEmpty() }.toSet()

/** A song for finding duplicates: its title and lead artist, squashed (punctuation, accents,
 *  "the", feat. credits and (Remastered)-type notes don't count). */
fun looseKey(t: Track): Pair<String, String> =
    squashKey(cleanTitle(t.title)) to squashKey(t.artist.split(",")[0]).removePrefix("the")

/** How close the lengths of two files of one name must be (seconds) for them to be one recording when their tags
 *  name different artists (copies of one recording differ by a fraction of a second at most). */
const val SAME_RECORDING_WITHIN = 0.5

/** A song's names for finding duplicates: its title squashed ([looseKey]'s), and the same without the track number a
 *  file's name may start with ("11 Ruby", "03 - Intro", "11_Ruby": [withoutTrackNumber]) when that differs. A title of
 *  symbols alone ("♡") is its own name as written, so two files of it are found too. None for a song with no name. */
fun dupeNames(t: Track): List<String> {
    val whole = squashKey(cleanTitle(t.title)).ifEmpty { t.title.trim().lowercase().replace(Regex("\\s+"), " ").let { if (it.isEmpty()) "" else "#$it" } }
    if (whole.isEmpty()) return emptyList()
    val bare = withoutTrackNumber(t.title).takeIf { it != t.title }?.let { squashKey(cleanTitle(it)) }
    return if (bare.isNullOrEmpty() || bare == whole) listOf(whole) else listOf(whole, bare)
}

/** Your songs that are one song in more than one file, for Duplicates (and a playlist's Find duplicates): the songs of
 *  one name ([dupeNames]: punctuation, accents, (Remastered)-type notes and a leading track number don't count) that
 *  have the same lead artist, or share any artist they credit ("Arkells; K.Flay" and "KFlay"), or of which one names
 *  no artist at all ("11 Ruby" by Unknown artist and "Ruby" by twenty one pilots), or that run to the very same length
 *  ([SAME_RECORDING_WITHIN]; nothing under [SameLengthRules.SHORTEST]) whoever each one names: a phone reads only the
 *  first artist of a file that credits two, so one file says "Young Dolph" and the other "Key Glock". Songs with no
 *  name are never grouped. Each group in the order its songs came. */
fun dupeClusters(songs: List<Track>): List<List<Track>> = dupeClusterIndices(songs).map { g -> g.map { songs[it] } }

/** [dupeClusters] as places in songs: a playlist can hold one song twice, and each place is its own copy there. */
fun dupeClusterIndices(songs: List<Track>): List<List<Int>> {
    val byName = HashMap<String, MutableList<Int>>()
    songs.forEachIndexed { i, t -> for (n in dupeNames(t)) byName.getOrPut(n) { ArrayList() } += i }
    val lead = arrayOfNulls<String>(songs.size)
    val credits = arrayOfNulls<Set<String>>(songs.size)
    fun lead(i: Int) = lead[i] ?: looseKey(songs[i]).second.also { lead[i] = it }
    fun credits(i: Int) = credits[i] ?: looseArtists(songs[i].copy(artist = songs[i].artist.replace(';', ','))).also { credits[i] = it }
    fun same(i: Int, j: Int): Boolean = lead(i) == lead(j) || credits(i).any { it in credits(j) } ||
        noArtistNamed(songs[i].artist) || noArtistNamed(songs[j].artist) ||
        (songs[i].duration >= SameLengthRules.SHORTEST && songs[j].duration >= SameLengthRules.SHORTEST &&
            kotlin.math.abs(songs[i].duration - songs[j].duration) <= SAME_RECORDING_WITHIN)
    val group = IntArray(songs.size) { it }
    fun top(i: Int): Int { var x = i; while (group[x] != x) { group[x] = group[group[x]]; x = group[x] }; return x }
    for (bucket in byName.values) {
        if (bucket.size < 2) continue
        for (a in bucket.indices) for (b in a + 1 until bucket.size) {
            val i = bucket[a]; val j = bucket[b]
            val ti = top(i); val tj = top(j)
            if (ti != tj && same(i, j)) group[maxOf(ti, tj)] = minOf(ti, tj)
        }
    }
    return songs.indices.groupBy { top(it) }.values.filter { it.size > 1 }
}

/** Whether the copies of a Duplicates group are surely one song: each shares an artist with the first, and each has
 *  the first one's name as it is (not only once a leading track number is left off). When not (put together by their
 *  name and length alone, by a file with no artist, or "24 Hours" beside "Hours"), they're likely one song but may be
 *  two, so none of them is marked to be removed until you say so. */
fun sureCopies(g: List<Track>): Boolean {
    fun credits(t: Track) = looseArtists(t.copy(artist = t.artist.replace(';', ','))) + looseKey(t).second
    val head = g.firstOrNull() ?: return true
    val first = credits(head)
    val name = dupeNames(head).firstOrNull()
    return g.drop(1).all { t -> credits(t).any { it in first } && dupeNames(t).firstOrNull() == name }
}

/** (9.1.3, the owner's: an album's name is never changed, so it tells two songs apart where their names only nearly do.
 *  Last Dinosaurs' "Take Your Time", on Wellness, and "Take Your Txme", on WELLNXSS, were taken for one song) Whether a
 *  and b, two songs whose names are nearly the same but not quite, are two songs: both albums are known and aren't the
 *  same one. An album's editions (deluxe, special, anniversary) are one album, and a song's own single tells nothing (the
 *  song on it is the album's). Songs of exactly the same name are never told apart by this. */
fun otherByAlbum(a: Track, b: Track): Boolean {
    if (a.album.isBlank() || b.album.isBlank()) return false
    if (squashKey(cleanTitle(a.title)) == squashKey(cleanTitle(b.title))) return false
    fun single(t: Track) = PlaysApart.ownSingle(a.title, t.album) || PlaysApart.ownSingle(b.title, t.album)
    return !single(a) && !single(b) && !MoodExampleRules.sameAlbum(a.album, b.album)
}

/** Whether a and b are likely the same song, to ask about: the same or nearly the same title by an
 *  artist they share (or nearly the same name), or nearly the same title on the same album. Lengths
 *  and other tags aren't looked at: they differ between copies of one song. */
fun maybeSame(a: Track, b: Track): Boolean {
    val ta = squashKey(cleanTitle(a.title))
    val tb = squashKey(cleanTitle(b.title))
    if (ta.isEmpty() || tb.isEmpty()) return false
    val digits = Regex("\\d+")
    if (digits.findAll(ta).map { it.value }.toList() != digits.findAll(tb).map { it.value }.toList()) return false
    val title = if (ta == tb) 1.0 else similar(ta, tb)
    val inside = minOf(ta.length, tb.length) >= 4 && (ta in tb || tb in ta)
    if (title < 0.75 && !inside) return false
    if (otherByAlbum(a, b)) return false
    val aa = looseArtists(a)
    val ab = looseArtists(b)
    val artist = aa.any { it in ab } || aa.any { x -> ab.any { y ->
        similar(x, y) >= 0.85 || (x.length >= 4 && y.length >= 4 && (x in y || y in x)) } }
    val album = squashKey(a.album).let { it.isNotEmpty() && it == squashKey(b.album) }
    return (artist && (title >= 0.85 || ta in tb || tb in ta)) || (album && title >= 0.75)
}

/** Whether Upgrade can swap t: a file of yours (not one of the app's downloads), on the phone or a writable one on the PC. */
fun upgradable(t: Track) = t.isFile && t.file?.let { f ->
    f.startsWith("content://media/") || (!f.startsWith("content:") && File(f).let { it.isFile && it.canWrite() })
} == true

private fun <V> readMap(file: File, ser: kotlinx.serialization.KSerializer<V>): MutableMap<String, V> =
    readText(file)?.let { runCatching { JSON.decodeFromString(MapSerializer(String.serializer(), ser), it) }.getOrNull() }
        ?.toMutableMap() ?: mutableMapOf()

private fun songId(t: Track) = songKey(t).let { "${it.first}|${it.second}" }

@Serializable
data class Fav(val track: Track, val added: Double = 0.0)

/** The songs you starred, kept by song (the same song from any service is one favorite): the
 *  Favorites and Not favorited lists. The desktop's favorites.json. (9.0.4, the owner's) Two songs of one name by one
 *  artist are two: the second one starred has its album in its key ([SameName]). */
class Favorites(private val file: File) {
    private val items = readMap(file, Fav.serializer())
    @Volatile private var more = SameName.marked(items.keys)

    /** The key a song is starred under, or would be. */
    private fun keyOf(t: Track): String {
        val base = songId(t)
        val keys = (if (base in items) listOf(base) else emptyList()) + more[base].orEmpty()
        return SameName.key(base, keys, StreamLibraryRules.copyOf(t)) { k -> items[k]?.let { StreamLibraryRules.copyOf(it.track) } ?: StreamLibraryRules.Copy() }
    }

    fun has(t: Track) = keyOf(t) in items
    val size get() = items.size

    @Synchronized
    fun set(tracks: List<Track>, on: Boolean) {
        for (t in tracks) {
            val k = keyOf(t)
            if (on) items.putIfAbsent(k, Fav(t.slim(), now())) else items.remove(k)
            if (SameName.MARK in k) more = SameName.marked(items.keys)
        }
        writeAtomic(file, JSON.encodeToString(MapSerializer(String.serializer(), Fav.serializer()), items))
    }

    /** Each favorite's song as f makes it (a backup's song files become this device's). */
    @Synchronized
    fun remap(f: (Track) -> Track) {
        items.replaceAll { _, v -> v.copy(track = f(v.track)) }
        writeAtomic(file, JSON.encodeToString(MapSerializer(String.serializer(), Fav.serializer()), items))
    }

    /** Your favorites, the last one starred first. */
    fun tracks(): List<Track> = items.values.sortedByDescending { it.added }.map { it.track }

    /** The ones starred between start and end (seconds). */
    fun addedBetween(start: Double, end: Double) = items.values.filter { it.added >= start && it.added < end }
        .sortedByDescending { it.added }.map { it.track }
}

@Serializable
data class SkipEntry(val skips: Int = 0, val full: Int = 0, val last_skip: Double = 0.0, val track: Track? = null,
                     val skips_at: List<Long> = emptyList(), val full_at: List<Long> = emptyList())

/** How you take each song: how often you skipped it (went on to another with more than SKIP_LEFT
 *  seconds of it left) and how often you heard it to the end. Kept by song. Last.fm keeps no
 *  skips, so they're counted from the day this came in. The desktop's skips file. (9.0.4, the owner's) Two songs of one
 *  name by one artist are counted apart: the second one's key has its album ([SameName]). */
class SongStats(private val file: File) {
    private val items = readMap(file, SkipEntry.serializer())
    private var more = SameName.marked(items.keys)

    private fun copyOf(e: SkipEntry?) = e?.track?.let { StreamLibraryRules.copyOf(it) } ?: StreamLibraryRules.Copy()
    /** The keys there are of a song's name; and the song's own (or the one it would be given). */
    private fun keysOf(t: Track): List<String> = songId(t).let { base -> (if (base in items) listOf(base) else emptyList()) + more[base].orEmpty() }
    private fun keyOf(t: Track, keys: List<String> = keysOf(t)) = SameName.key(songId(t), keys, StreamLibraryRules.copyOf(t)) { copyOf(items[it]) }
    private fun put(key: String, e: SkipEntry) {
        val new = key !in items
        items[key] = e
        if (new && SameName.MARK in key) more = SameName.marked(items.keys)
    }

    private fun bump(t: Track, skip: Boolean) {
        val k = keyOf(t)
        val e = items[k] ?: SkipEntry()
        val at = now().toLong()
        // (the album and length it was first counted with stay: they say which song of its name this is)
        val song = t.slim().let { s -> s.copy(album = e.track?.album?.ifBlank { null } ?: s.album, duration = e.track?.duration?.takeIf { it > 0 } ?: s.duration) }
        put(k, if (skip) e.copy(skips = e.skips + 1, last_skip = now(), track = song, skips_at = (e.skips_at + at).takeLast(300))
            else e.copy(full = e.full + 1, track = song, full_at = (e.full_at + at).takeLast(300)))
        writeAtomic(file, JSON.encodeToString(MapSerializer(String.serializer(), SkipEntry.serializer()), items))
    }

    /** What is counted here, as it is in the file (This app's own play history writes it out). */
    @Synchronized fun kept(): List<SkipEntry> = items.values.map { heardByTime(it) }

    /** (9.2.5) Songs heard out by their times: the count without them was added again at some syncs ([PlayCountRules]). */
    private fun heardByTime(e: SkipEntry): SkipEntry = PlayCountRules.trusted(e.full, e.full_at, 300).let { if (it.count == e.full) e else e.copy(full = it.count) }

    /** Another device's skips and songs heard out: added to yours of the same song ([PlayExportRules.merge]). How many
     *  were new. */
    @Synchronized fun mergeIn(theirs: List<SkipEntry>): Int {
        var added = 0
        for (e0 in theirs) {
            val e = heardByTime(e0)
            val t = e.track ?: continue
            val k = keyOf(t)
            val old = items[k]?.let { heardByTime(it) }
            val sk = PlayExportRules.merge(PlayExportRules.Counted(old?.skips ?: 0, old?.skips_at ?: emptyList()), PlayExportRules.Counted(e.skips, e.skips_at), 300)
            val fu = PlayExportRules.merge(PlayExportRules.Counted(old?.full ?: 0, old?.full_at ?: emptyList()), PlayExportRules.Counted(e.full, e.full_at), 300)
            val was = (old?.skips ?: 0) + (old?.full ?: 0)
            if (sk.count + fu.count == was && old != null && sk.times == old.skips_at && fu.times == old.full_at) continue
            added += sk.count + fu.count - was
            put(k, SkipEntry(sk.count, fu.count, maxOf(old?.last_skip ?: 0.0, e.last_skip), old?.track ?: t, sk.times, fu.times))
        }
        if (added > 0) writeAtomic(file, JSON.encodeToString(MapSerializer(String.serializer(), SkipEntry.serializer()), items))
        return added
    }

    @Synchronized fun skipped(t: Track) = bump(t, true)
    @Synchronized fun heardOut(t: Track) = bump(t, false)

    @Synchronized fun get(t: Track): Pair<Int, Int> {
        val keys = keysOf(t); val k = keyOf(t, keys)
        val here = items[k]?.let { fresh(it) }?.let { it.skips to it.full } ?: (0 to 0)
        val told = runCatching { imported() }.getOrDefault(emptyList())
        if (told.isEmpty()) return here
        if (told !== indexOf) { index = told.filter { it.track != null }.groupBy { e -> e.track!!.let { statsKey(it.title, it.artist) } }; indexOf = told }
        val es = index[statsKey(t.title, t.artist)] ?: return here
        // (an import's count goes to the one song of that name it's likeliest of: by its album)
        val c = StreamLibraryRules.copyOf(t)
        val all = if (k in keys) keys else keys + k
        val copies = all.map { x -> items[x]?.let { copyOf(it) } ?: c }
        val own = es.filter { e -> all.getOrNull(StreamLibraryRules.which(copyOf(e), copies)) == k }
        return (here.first + own.sumOf { it.skips }) to (here.second + own.sumOf { it.full })
    }
    private var indexOf: List<SkipEntry>? = null
    private var index: Map<Pair<String, String>, List<SkipEntry>> = emptyMap()

    /** Every song's counts as they are this moment: read while no skip is being written (the DJ and Wrapped read
     *  them off the main thread, while a song that ends is counted on it). */
    @Synchronized private fun all(): List<SkipEntry> = merged(items.values.map { fresh(it) }, runCatching { imported() }.getOrDefault(emptyList()))

    /** Skips counted here before this moment (seconds) aren't counted any more: a clean slate. Until 4.0.30 leaving a
     *  song for any reason but Previous was a skip (picking another song, the app moving on, skipping a song that had
     *  gone silent), and which way a song was left was never written down, so the old ones can't be told apart. They
     *  are left in the file and simply not counted, here or after a Sync brings them back from your other device.
     *  Songs heard to the end are counted as ever; an import's skips are its own. */
    @Volatile var skipsFrom: Long = 0

    private fun fresh(e0: SkipEntry): SkipEntry {
        val e = heardByTime(e0)
        if (skipsFrom <= 0 || (e.skips == 0 && e.skips_at.isEmpty())) return e
        val at = e.skips_at.filter { it >= skipsFrom }
        return e.copy(skips = at.size, skips_at = at, last_skip = at.maxOrNull()?.toDouble() ?: 0.0)
    }

    /** What an imported history says of skips and songs heard out (Spotify's extended history), one entry a song:
     *  added to what was counted here, so the Skips tab, Wrapped and the DJ know of the years before this app. */
    @Volatile var imported: () -> List<SkipEntry> = { emptyList() }

    /** Here's entries and an import's, a song once (by its name and lead artist): the counts and times of both, shown
     *  as the song is known here. */
    private fun merged(here: List<SkipEntry>, more: List<SkipEntry>): List<SkipEntry> {
        if (more.isEmpty()) return here
        val out = LinkedHashMap<Pair<String, String>, MutableList<SkipEntry>>()
        for (e in here + more) {
            val t = e.track ?: continue
            val songs = out.getOrPut(statsKey(t.title, t.artist)) { ArrayList(1) }
            val i = if (songs.isEmpty()) -1 else StreamLibraryRules.which(copyOf(e), songs.map { copyOf(it) })
            val a = songs.getOrNull(i)
            if (a == null) songs += e else songs[i] = a.copy(skips = a.skips + e.skips, full = a.full + e.full, last_skip = maxOf(a.last_skip, e.last_skip),
                skips_at = a.skips_at + e.skips_at, full_at = a.full_at + e.full_at)
        }
        return out.values.flatten() + here.filter { it.track == null }
    }

    /** (track, skips, heard out) of every song you've skipped or heard out. */
    fun rows(since: Long = 0): List<Triple<Track, Int, Int>> = all().mapNotNull { e ->
        val t = e.track ?: return@mapNotNull null
        if (since <= 0) return@mapNotNull Triple(t, e.skips, e.full)
        val sk = e.skips_at.count { it >= since }
        val fu = e.full_at.count { it >= since }
        if (sk + fu > 0) Triple(t, sk, fu) else null   // only what you did since then (this week, month, year)
    }

    /** least: Least skipped, (song, skips, heard out): the ones you hardly ever skip, never-skipped first. */
    data class Habits(val skips: Int, val full: Int, val never: List<Pair<Track, Int>>, val neverCount: Int,
                      val mostSkipped: List<Pair<Track, Int>>, val favsAdded: List<Track>, val favsTotal: Int,
                      val least: List<Triple<Track, Int, Int>> = emptyList())

    /** For Wrapped: how you took songs between start and end (seconds). hidden: songs left out (hidden from stats), so
     *  the next ones take their places in the lists. */
    fun habits(start: Double, end: Double, favorites: Favorites?, hidden: (Track) -> Boolean = { false }): Habits {
        val rows = all().mapNotNull { e ->
            val t = e.track?.takeIf { !hidden(it) } ?: return@mapNotNull null
            val sk = e.skips_at.count { it >= start && it < end }
            val fu = e.full_at.count { it >= start && it < end }
            if (sk + fu > 0) Triple(t, sk, fu) else null
        }
        val never = rows.filter { it.second == 0 && it.third >= 2 }.sortedByDescending { it.third }
        // Least skipped: heard to the end LEAST_HEARD times or more, by how seldom you skip it (the never-skipped first),
        // then the ones heard out most. Never skipped alone left out the songs that are nearly always right
        val least = rows.filter { it.third >= LEAST_HEARD }
            .sortedWith(compareBy<Triple<Track, Int, Int>> { rate(it.second, it.third) }.thenByDescending { it.third }.thenBy { it.second })
        val most = rows.filter { it.second > 0 }.sortedWith(compareByDescending<Triple<Track, Int, Int>> { it.second }.thenBy { it.third })
        return Habits(rows.sumOf { it.second }, rows.sumOf { it.third }, never.take(15).map { it.first to it.third }, never.size,
            most.take(15).map { it.first to it.second }, favorites?.addedBetween(start, end) ?: emptyList(), favorites?.size ?: 0,
            least.take(15))
    }

    companion object {
        const val SKIP_LEFT = 15   // seconds left: more than this, and going on was a skip
        const val LEAST_HEARD = 3  // heard to the end this many times, a song can be one of your least skipped
        fun rate(skips: Int, full: Int) = if (skips + full > 0) skips.toDouble() / (skips + full) else 0.0
    }
}

/** The volume you gave songs (Volume…), in dB: quiet unreleased songs, mostly. Kept by song, either for every output
 *  (the desktop's song-volume.json, as before) or for one output (song-volume-outputs.json: headphones a song is quiet
 *  on, without it blasting in the car). A song's own one for the output it plays on comes first, else its every-output
 *  one. */
class SongGains(private val file: File, private val perFile: File? = null) {
    private val items = readMap(file, Double.serializer())
    private val per: MutableMap<String, MutableMap<String, Double>> =
        (perFile?.let { f -> readText(f)?.let { runCatching {
            JSON.decodeFromString(MapSerializer(String.serializer(), MapSerializer(String.serializer(), Double.serializer())), it)
        }.getOrNull() } } ?: emptyMap()).mapValues { it.value.toMutableMap() }.toMutableMap()

    /** The change for t on output (null: the every-output one only). */
    fun get(t: Track, output: String? = null): Double =
        output?.let { per[it]?.get(songId(t)) } ?: items[songId(t)] ?: 0.0

    /** Exactly what's saved for t at this scope (output null: every output), or null. */
    fun saved(t: Track, output: String?): Double? = if (output == null) items[songId(t)] else per[output]?.get(songId(t))

    /** Whether t has a change anywhere: for every output, or for any one. */
    fun has(t: Track): Boolean { val id = songId(t); return id in items || per.values.any { id in it } }

    /** The outputs t has its own change for, with it. */
    fun outputsOf(t: Track): Map<String, Double> { val id = songId(t); return per.mapNotNull { (o, m) -> m[id]?.let { o to it } }.toMap() }

    /** db for tracks: on output (null: every output); 0 takes the change away. */
    @Synchronized
    fun set(tracks: List<Track>, db: Double, output: String? = null) {
        val v = Math.round(db.coerceIn(LOW, HIGH) * 10) / 10.0
        val m = if (output == null) items else per.getOrPut(output) { mutableMapOf() }
        for (t in tracks) if (v == 0.0) m.remove(songId(t)) else m[songId(t)] = v
        if (output == null) writeAtomic(file, JSON.encodeToString(MapSerializer(String.serializer(), Double.serializer()), items))
        else perFile?.let { f ->
            per.entries.removeAll { it.value.isEmpty() }
            writeAtomic(f, JSON.encodeToString(MapSerializer(String.serializer(), MapSerializer(String.serializer(), Double.serializer())),
                per.mapValues { it.value.toMap() }))
        }
    }

    companion object {
        const val LOW = -12.0
        const val HIGH = 12.0
    }
}

/** name made safe as one folder or file name. */
fun pathPart(name: String?, fallback: String = "Unknown"): String =
    Regex("[<>:\"/\\\\|?*\\x00-\\x1f]").replace(name ?: "", "_").trim().trimEnd('.', ' ').ifEmpty { fallback }.take(120)

/** Where a download goes in a download folder of yours (a folder under Music/, as "Music/Mine/"): (its folder, its
 *  file name): an album's right in its artist's folder (Artist/Album/), an EP's and a single's in Artist/EPs/ and
 *  Artist/Singles/, named as taggers name them ("Title - EP", "Title - Single"); "NN Title.flac". kind is the service's ("ALBUM",
 *  "EP", "SINGLE"); without one, the album's name says. */
fun downloadPlace(root: String, artist: String, album: String, kind: String?, number: Long?, title: String): Pair<String, String> {
    val name = album.ifBlank { title }.trim()
    val k = kind?.uppercase() ?: when {
        album.isBlank() || isSingleRelease(album) -> "SINGLE"
        isEp(album) -> "EP"
        else -> "ALBUM"
    }
    val sub = when (k) { "EP" -> "EPs/"; "SINGLE" -> "Singles/"; else -> "" }   // albums right in the artist's folder
    val folder = root.trimEnd('/') + "/" + pathPart(artist, "Unknown artist") + "/" + sub + pathPart(releaseName(name, k), "Unknown album") + "/"
    val file = (if (number != null && number > 0) "%02d ".format(number) else "") + pathPart(title, "Untitled") + ".flac"
    return folder to file
}

/** The main music folder's name: inside it, one folder per artist, and in each one a folder per release. */
const val ARTISTS = "Artists"

/** The artist's folder a song's folder is in (…/Artists/<Artist>), or null if it isn't under an Artists folder. */
fun artistFolder(folder: String?): String? {
    val parts = (folder ?: return null).replace('\\', '/').trimEnd('/').split('/')
    val i = parts.lastIndexOf(ARTISTS)
    if (i < 0 || parts.size < i + 2 || parts[i + 1].isBlank()) return null
    return parts.take(i + 2).joinToString("/")
}

/** A release's kind from where its song is: Artists/<Artist>/<Release>/… — a release folder ending in "EP" ("Spring EP",
 *  "South - EP") is an EP, one ending in "Single" ("Talk - Single") a single, any other an album. null outside an Artists folder. */
/** A release's tab from where its songs are ([folderKind]; null outside an Artists folder) and what its album tag
 *  says (tagKind: "ep" or "single", null when it says neither): a folder named as an EP or a single decides; a folder
 *  with a plain name leaves it to the tag ("HandClap - Single" kept in Artists/…/HandClap is a single, not an album,
 *  as it was while any Artists folder counted as an album's); with neither, an album. */
fun releaseKindOf(folderKind: String?, tagKind: String?): String =
    if (folderKind == "ep" || folderKind == "single") folderKind else tagKind ?: "album"

fun folderKind(folder: String?): String? {
    val parts = (folder ?: return null).replace('\\', '/').trim('/').split('/')
    val i = parts.lastIndexOf(ARTISTS)
    if (i < 0 || parts.size < i + 3) return null
    val release = parts[i + 2].trim()
    return when {
        Regex("(?:^|[\\s(\\[-])EP[)\\]]?$").containsMatchIn(release) -> "ep"
        Regex("(?:^|[\\s(\\[-])Single[)\\]]?$", RegexOption.IGNORE_CASE).containsMatchIn(release) -> "single"
        else -> "album"
    }
}

/** tracks as an .m3u8 playlist: a file path where the song is on the phone, else its page on its service. */
fun m3u8Text(tracks: List<Track>, fileOf: (Track) -> String?): String = buildString {
    append("#EXTM3U\n")
    for (t in tracks) {
        append("#EXTINF:${Math.round(t.duration)},${t.artist} - ${t.title}\n")
        append((fileOf(t) ?: songPage(t)) + "\n")
    }
}

/** The page of a song on its service, for a playlist file. */
fun songPage(t: Track): String = when (t.source) {
    "tidal" -> "https://tidal.com/browse/track/${t.tidal ?: t.id.removePrefix("td")}"
    "spotify" -> "https://open.spotify.com/track/${t.spotify ?: t.id}"
    "apple" -> "https://music.apple.com/song/${t.apple ?: t.id}"
    "deezer" -> "https://www.deezer.com/track/${t.id.removePrefix("dz")}"
    else -> "https://music.youtube.com/watch?v=${t.id}"
}


/** One of your queues, kept to come back to: its songs, where you were, and how far into that song. */
@kotlinx.serialization.Serializable
data class SavedQueue(val id: String, val name: String, val tracks: List<Track>, val index: Int, val position: Double = 0.0,
                      val time: Double = 0.0)

const val MAX_QUEUES = 12
