package org.omarchy.music

import java.io.File
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** Tags match (Settings › Remote & sync): your songs that are on both devices end up the same. You pick the main device
 *  (the PC or the phone): at each sync it sends what every song of its says (title, artist, album, album artist, genre,
 *  year, track, the lyrics and their mood, and its cover), and the other device makes its copy of the song say exactly
 *  that: what differs is replaced, what the main device's hasn't got is taken off (never the title or the artist). The
 *  moods follow the same main device (MoodMatch). Changes you make by hand on the other device and haven't sent yet
 *  win until they have gone across (TagSync). Covers obey Prevent album cover changes.
 *
 *  A song is found on the other device by its ISRC, else its title and artist, else its file's name, as long as the
 *  lengths agree. On the phone only the songs the app downloaded can be changed (Android lets an app write only its own
 *  files); on the PC, any song of yours. What each file says is read in the background and kept, so a sync stays quick. */
object TagMatch {
    const val ON = "tag_match_on"
    const val MAIN = "tag_match_main"   // "pc" or "phone"
    const val FILE = "tag-match.json"   // the name of what goes across in a sync

    private val FIELDS = Tags.FIELDS.map { it.first }
    private val lock = Any()
    private val dir get() = Music.ctx.filesDir
    private val cacheFile get() = File(dir, "tag-match-cache2.json")   // (2: with the lyrics, and what was read for certain)
    private val peerFile get() = File(dir, "tag-match-peer.json")
    /** The receiving device: the main device's cover (its mark) last put into each file, so a picture the main device
     *  keeps as a PNG (its mark never the JPEG's here) isn't put in again at every sync. */
    private val appliedFile get() = File(dir, "tag-match-art.json")
    private val strMap = MapSerializer(String.serializer(), String.serializer())
    private var appliedArt: HashMap<String, String>? = null
    private fun applied(): HashMap<String, String> = synchronized(lock) {
        appliedArt ?: (readText(appliedFile)?.let { runCatching { HashMap(JSON.decodeFromString(strMap, it)) }.getOrNull() } ?: HashMap()).also { appliedArt = it }
    }
    private fun keepApplied() = synchronized(lock) { appliedArt?.let { writeAtomic(appliedFile, JSON.encodeToString(strMap, it)) } }
    /** The lyrics and their mood: read and written their own way (every kind of file), beside the tags. */
    private const val LYRICS = "lyrics"
    private const val LYRICS_MOOD = "mood_lyrics"
    private const val FILE_MOOD = "mood_file"
    /** A MOOD tag's moods, in order, as the app reads them ("happy; Sad" = Happy, Sad). */
    private fun moodsOf(text: String): List<String> = MoodTag.pickAll(text).split(';').filter { it.isNotBlank() }
    /** How much album art goes across in one sync, at most (the rest next time). */
    private const val ART_BUDGET = 24_000_000

    val on: Boolean get() = Prefs.on(ON)
    /** Sync album covers (the switch): on until you turn it off. */
    val covers: Boolean get() = !Prefs.on(CoverSyncRules.PREF_OFF)
    /** Whether the sync going on now carries covers (set as it begins: [CoverSyncRules.carries]). */
    @Volatile var coversNow = true
    /** (the PC) What the phone sent says about covers for this sync (it decided; one from before the switch: yes). */
    fun coversIn(text: String?): Boolean = text.isNullOrBlank() ||
        runCatching { JSON.decodeFromString(Sent.serializer(), text).covers }.getOrDefault(true)
    val main: String get() = Prefs.text(MAIN, "pc")
    val here: String get() = if (platformName == "android") "phone" else "pc"
    val isMain: Boolean get() = main == here

    /** What a file says, as last read: its tags, its cover's fingerprint ("" for none) and when it was read. */
    @Serializable
    data class Read(val stamp: Long = 0, val tags: Map<String, String> = emptyMap(), val art: String = "",
                    /** What could be told for certain: the file's tags were read whole (so a lyric or mood it hasn't got
                     *  is truly not there), and whether it has a picture at all (1 yes, 0 none, -1 not told). */
                    val tagsRead: Boolean = false, val pic: Int = -1)

    /** A song as the main device sends it. */
    @Serializable
    data class Entry(val isrc: String = "", val key: String = "", val name: String = "", val secs: Int = 0,
                     val tags: Map<String, String> = emptyMap(), val art: String = "",
                     /** The song's moods on the main device ("Happy;Sad"), as the app has them; null: they couldn't be
                      *  told, and the other device's are left as they are. */
                     val mood: String? = null,
                     /** Failsafe: the main device read its copy's lyrics (and their mood) for certain, so none means none. */
                     val lyricsRead: Boolean = false,
                     /** Failsafe: the main device knows for certain whether its copy has a cover (so none means none). */
                     val artRead: Boolean = false,
                     /** Who the main device's app has the song by, when that isn't what its file says word for word. */
                     val shown: String = "")

    /** What goes across: this device's songs (only when it's the main one), the covers the other lacks, and the
     *  fingerprints of this device's covers (so the main device knows which to send). */
    @Serializable
    data class Sent(val main: String = "", val entries: List<Entry> = emptyList(), val art: Map<String, String> = emptyMap(),
                    val have: Map<String, String> = emptyMap(),
                    /** The main device has covers left that didn't fit in this sync: the phone syncs again by itself. */
                    val more: Boolean = false,
                    /** Sync album covers, as the phone goes by for this sync (CoverSyncRules): the PC follows it. */
                    val covers: Boolean = true,
                    /** The Artists tab the same on both (ArtistsMatch): pictures, the ones that are files by their
                     *  marks, and the names the main device lists. */
                    val artists: Map<String, ArtistPic> = emptyMap(), val pics: Map<String, String> = emptyMap(),
                    val names: List<String> = emptyList())

    /** The main device's covers sent in this run of syncs (song and picture), so a round never sends one twice and
     *  the rounds come to an end even when the other device can't take a picture (Prevent album cover changes). */
    private val sentThisRun = HashSet<String>()
    @Volatile private var sentAt = 0L
    /** The main device's last outgoing had covers left over. */
    @Volatile var lastMore = false
        private set

    /** Whether what the other device sent says it has covers left for here. */
    fun moreIn(text: String?): Boolean = !text.isNullOrBlank() &&
        runCatching { JSON.decodeFromString(Sent.serializer(), text).more }.getOrDefault(false)

    private val readSer = MapSerializer(String.serializer(), Read.serializer())
    private var cache: HashMap<String, Read>? = null
    @Volatile private var reading = false

    private fun cache(): HashMap<String, Read> = synchronized(lock) {
        cache ?: (readText(cacheFile)?.let { runCatching { HashMap(JSON.decodeFromString(readSer, it)) }.getOrNull() } ?: HashMap())
            .also { cache = it }
    }

    private fun keepCache() = synchronized(lock) { cache?.let { writeAtomic(cacheFile, JSON.encodeToString(readSer, it)) } }

    /** A file the app has just changed (its tags or cover): read again next time. */
    fun touched(uri: String) { CoverStamp.changed(uri); synchronized(lock) { cache?.remove(uri); appliedArt?.remove(uri) } }

    /** When a file last changed, for the ones that have a path; content:// files (the phone's downloads) are only
     *  changed by the app, which says so ([touched]). */
    private fun stampOf(uri: String): Long =
        if (!uri.startsWith("content:")) File(uri).let { it.lastModified() * 31 + it.length() } else 1L

    private fun hash(b: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-1").digest(b).take(10).joinToString("") { "%02x".format(it) }

    /** Your songs with files here: the song and its file. */
    private fun songs(): List<Pair<Track, String>> = runCatching { Music.mySongs() }.getOrDefault(emptyList()).mapNotNull { t ->
        val f = Music.lib.items[t.id]?.file ?: t.file?.takeIf { t.isFile } ?: return@mapNotNull null
        if (SyncIgnore.ignored(f)) return@mapNotNull null   // a folder sync leaves alone (unreleased music…)
        t to f
    }.distinctBy { it.second }

    private fun readFile(uri: String): Read? = runCatching {
        // (null: the file's tags couldn't be read whole: nothing it seems not to have is taken off the other device)
        val extra = runCatching { Music.ctx.openIn(uri)?.use { MoodTag.readTags(it, setOf(MoodTag.LYRICS, MoodTag.MOOD_LYRICS, MoodTag.MOOD)) } }.getOrNull()
        val tags = Tags.read(Music.ctx, listOf(uri)).mapValues { it.value.orEmpty() }.filterKeys { it in FIELDS } +
            extra.orEmpty().let { m -> listOfNotNull(m[MoodTag.LYRICS]?.let { LYRICS to it }, m[MoodTag.MOOD_LYRICS]?.let { LYRICS_MOOD to it },
                m[MoodTag.MOOD]?.let { FILE_MOOD to it }).toMap() }
        val cover = runCatching { FileTags.cover(Music.ctx, uri) }.getOrNull()
        val art = cover?.let { hash(it) } ?: ""
        Read(stampOf(uri), tags, art, tagsRead = extra != null, pic = if (cover != null) 1 else picture(uri))
    }.getOrNull()

    /** Whether the file has a picture in it, told from how it is built (not from reading the picture): 1 yes, 0 none,
     *  -1 can't be told (a kind of file this doesn't look into, or one that couldn't be read). A FLAC's PICTURE block,
     *  an MP3's (or a WAV's ID3 chunk's) APIC frame. */
    private fun picture(uri: String): Int = runCatching {
        Music.ctx.openIn(uri)?.buffered()?.use { s ->
            s.mark(16)
            val h = ByteArray(10); var n = 0
            while (n < 10) { val r = s.read(h, n, 10 - n); if (r < 0) break; n += r }
            if (n < 10) return@use -1
            s.reset()
            when {
                String(h, 0, 4, Charsets.ISO_8859_1) == "fLaC" -> if (Flac.readHeader(s).any { it.type == 6 }) 1 else 0
                String(h, 0, 3, Charsets.ISO_8859_1) == "ID3" -> {
                    val size = 10 + (((h[6].toInt() and 0x7f) shl 21) or ((h[7].toInt() and 0x7f) shl 14) or ((h[8].toInt() and 0x7f) shl 7) or (h[9].toInt() and 0x7f))
                    if (size > (64 shl 20)) return@use -1
                    val b = ByteArray(size); var got = 0
                    while (got < size) { val r = s.read(b, got, size - got); if (r < 0) break; got += r }
                    if (got < size) return@use -1
                    val tag = TagWrite.parseId3(b)?.first ?: return@use -1
                    if (tag.frames.any { it.first == "APIC" }) 1 else 0
                }
                else -> -1
            }
        } ?: -1
    }.getOrDefault(-1)

    /** (blocking) Read the files that are new or changed since; quick when nothing is. */
    fun refresh() {
        if (!on || reading) return
        reading = true
        try {
            val c = cache()
            var n = 0
            val live = HashSet<String>()
            for ((_, f) in songs()) {
                live += f
                val st = stampOf(f)
                val had = synchronized(lock) { c[f] }
                if (had != null && had.stamp == st) continue
                val r = readFile(f) ?: continue
                synchronized(lock) { c[f] = r }
                if (++n % 200 == 0) keepCache()
            }
            val gone = synchronized(lock) { c.keys.retainAll(live) }
            if (n > 0 || gone) keepCache()   // (nothing new and nothing gone: nothing to write)
        } finally { reading = false }
    }

    /** Soon, in the background (the app opened, the switch turned on, after a scan or a sync). */
    fun refreshSoon() { if (on) Music.bg({ refresh() }) }

    /** Whether two values of a tag say the same thing. */
    private fun same(k: String, a: String, b: String): Boolean {
        fun n(x: String) = x.trim().lowercase().replace(Regex("\\s+"), " ")
        val x = n(a); val y = n(b)
        if (x == y) return true
        val sep = Regex("\\s*(,|;|/|&| feat\\.? | ft\\.? )\\s*")
        return when (k) {
            "artist", "albumartist" -> x.split(sep).filter { it.isNotEmpty() }.toSet() == y.split(sep).filter { it.isNotEmpty() }.toSet()
            "date" -> x.take(4) == y.take(4) && (x.length == 4 || y.length == 4)
            "tracknumber" -> x.substringBefore('/').trimStart('0') == y.substringBefore('/').trimStart('0')
            else -> false
        }
    }

    private fun nameOf(f: String) = norm(f.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.'))

    /** (blocking) What this device sends: its songs if it's the main device, with the covers the other device lacks
     *  (as it said at this sync, or the last one); else just its covers' fingerprints. theirs: what the other sent in
     *  this sync, if it came first. */
    fun outgoing(theirs: String?): String {
        if (!on) return ""
        lastMore = false
        // What changed since the last read is read first (quick when nothing did): a song changed just before a sync
        // wasn't in what was sent at all, and the other device's copy stayed as it was
        runCatching { refresh() }
        val c = cache()
        val list = songs().mapNotNull { (t, f) -> synchronized(lock) { c[f] }?.let { r -> Triple(t, f, r) } }
        if (!isMain) {
            val ap = applied()
            val pictures = artistsOut(emptyMap())
            // (a cover the main device's was put in: said as the main device knows it, so it isn't sent again)
            val have = list.associate { (t, f, r) -> "${TagChanges.key(t.title, t.artist)}#${nameOf(f)}" to (synchronized(lock) { ap[f] } ?: r.art) }
            return JSON.encodeToString(Sent.serializer(), Sent(main = main, have = have + ArtistsMatch.have(), covers = coversNow, artists = pictures.artists, pics = pictures.pics))
        }
        // Which covers the other device has: from what it sent now, else what it sent last time
        val peer = theirs?.let { runCatching { JSON.decodeFromString(Sent.serializer(), it) }.getOrNull() }?.have?.takeIf { it.isNotEmpty() }
            ?: readText(peerFile)?.let { runCatching { JSON.decodeFromString(MapSerializer(String.serializer(), String.serializer()), it) }.getOrNull() }
            ?: emptyMap()
        val entries = list.map { (t, f, r) ->
            Entry(t.isrc.orEmpty(), TagChanges.key(t.title, t.artist), nameOf(f), t.duration.toInt(), r.tags.filterValues { it.isNotBlank() }.filterKeys { it != FILE_MOOD }, r.art,
                // the moods: the app's, else the file's; null when neither could be told (a failsafe: nothing taken off)
                runCatching { Moods.moodText(t) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: r.tags[FILE_MOOD] ?: (if (r.tagsRead) "" else null),
                lyricsRead = r.tagsRead, artRead = r.pic >= 0,
                shown = t.artist.takeIf { !noArtistNamed(it) && it.trim() != r.tags["artist"].orEmpty().trim() }.orEmpty())
        }
        // The covers the other device's copies haven't got (as it said, song by song): as many as fit, the rest next time
        val art = LinkedHashMap<String, String>()
        var size = 0
        var more = false
        val pictures = artistsOut(peer)
        // (Sync album covers off: none are sent, and nothing is left over for another round)
        if (coversNow) for ((t, f, r) in list) {
            if (r.art.isEmpty() || r.art in art) continue
            val songKey = "${TagChanges.key(t.title, t.artist)}#${nameOf(f)}"
            if (peer[songKey] == r.art) continue
            if (synchronized(sentThisRun) { "$songKey|${r.art}" in sentThisRun }) continue
            if (size >= ART_BUDGET) { more = true; break }
            val b = runCatching { FileTags.cover(Music.ctx, f) }.getOrNull() ?: continue
            val jpeg = runCatching { Covers.jpeg(b) }.getOrNull() ?: continue
            if (size > 0 && size + jpeg.size > ART_BUDGET) { more = true; break }
            size += jpeg.size
            art[r.art] = Base64.getEncoder().encodeToString(jpeg)
            synchronized(sentThisRun) { sentThisRun += "$songKey|${r.art}" }
        }
        more = more || pictures.more
        lastMore = more
        return JSON.encodeToString(Sent.serializer(), Sent(main = main, entries = entries, art = art, more = more, covers = coversNow,
            have = ArtistsMatch.have(), artists = pictures.artists, pics = pictures.pics,
            names = runCatching { ArtistsMatch.names() }.getOrDefault(emptyList())))
    }

    /** The artists' pictures for this sync (ArtistsMatch). What was sent is remembered for one run of syncs. */
    private fun artistsOut(peer: Map<String, String>): ArtistsMatch.Out {
        val fresh = synchronized(sentThisRun) { (System.currentTimeMillis() - sentAt > 20 * 60_000L).also { if (it) sentThisRun.clear(); sentAt = System.currentTimeMillis() } }
        return runCatching { ArtistsMatch.out(isMain, peer, fresh) }.onFailure { Crashes.caught(it, "Sync: the artists' pictures") }
            .getOrDefault(ArtistsMatch.Out(emptyMap(), emptyMap(), false))
    }

    /** How many artists got another picture from the last [take]. */
    @Volatile var lastPictures = 0
        private set

    /** (blocking) The other device's songs made the same here, when it's the main device; what it says it has kept for
     *  next time. How many songs were changed. */
    fun take(text: String?): Int {
        if (!on || text.isNullOrBlank()) return 0
        val got = runCatching { JSON.decodeFromString(Sent.serializer(), text) }.getOrNull() ?: return 0
        if (got.have.isNotEmpty())   // (from the main device: only which artists' pictures it has)
            writeAtomic(peerFile, JSON.encodeToString(MapSerializer(String.serializer(), String.serializer()), got.have))
        lastPictures = runCatching { ArtistsMatch.takePictures(got.artists, got.pics, got.main != here) }.onFailure { Crashes.caught(it, "Sync: the artists' pictures") }.getOrDefault(0)
        // Only the main device's songs are taken, and only by the other one (the main device is picked on either; the
        // choice goes across with your other settings)
        if (got.entries.isEmpty() || got.main == here) return 0
        val c = cache()
        // Your songs here that can be changed, by ISRC, by title and artist, and by file name
        val byIsrc = HashMap<String, MutableList<Pair<Track, String>>>()
        val byKey = HashMap<String, MutableList<Pair<Track, String>>>()
        val byName = HashMap<String, MutableList<Pair<Track, String>>>()
        val byLen = HashMap<Int, MutableList<Pair<Track, String>>>()   // (by whole seconds: for the near-matches below)
        val fixed = HashMap<String, MutableList<Track>>()   // (the ones that can't be changed here: said, not changed)
        for ((t, f) in songs()) {
            if (!Tags.writable(f)) { fixed.getOrPut(TagChanges.key(t.title, t.artist)) { ArrayList() } += t; continue }
            if (t.duration > 0) byLen.getOrPut(Math.round(t.duration).toInt()) { ArrayList() } += t to f
            t.isrc?.takeIf { it.isNotBlank() }?.let { byIsrc.getOrPut(it.uppercase()) { ArrayList() } += t to f }
            byKey.getOrPut(TagChanges.key(t.title, t.artist)) { ArrayList() } += t to f
            byName.getOrPut(nameOf(f)) { ArrayList() } += t to f
        }
        val playing = runCatching { Music.current() }.getOrNull()?.let { Music.lib.items[it.id]?.file ?: it.file }
        val waiting = TagSync.waitingKeys()   // songs you changed here that haven't gone across yet: theirs win
        var changed = 0
        val done = HashSet<String>()
        // (the songs in Folders sync leaves alone: said too, so a song that doesn't follow has its reason)
        val apart = HashMap<String, MutableList<Track>>()
        if (SyncIgnore.all.isNotEmpty()) for (t in runCatching { Music.mySongs() }.getOrDefault(emptyList())) {
            val f = Music.lib.items[t.id]?.file ?: t.file?.takeIf { t.isFile } ?: continue
            if (SyncIgnore.ignored(f)) apart.getOrPut(TagChanges.key(t.title, t.artist)) { ArrayList() } += t
        }
        // The same song: both lengths known and within 2 seconds (a song with no length, as a broken file has, never
        // matches), and the same recording code, else the same title and artist, else the same file name
        fun exactOf(e: Entry): List<Pair<Track, String>>? {
            fun close(p: Pair<Track, String>) = e.secs > 0 && p.first.duration > 0 && Math.abs(p.first.duration - e.secs) <= 2
            return e.isrc.takeIf { it.isNotBlank() }?.let { byIsrc[it.uppercase()] }?.filter(::close)?.takeIf { it.isNotEmpty() }
                ?: byKey[e.key]?.filter(::close)?.takeIf { it.isNotEmpty() }
                ?: byName[e.name]?.filter(::close)?.takeIf { it.isNotEmpty() }
        }
        val exact = got.entries.associateWith { exactOf(it) }
        // …else nearly the same name (a word more or less, "The Dirty Heads" and "Dirty Heads", punctuation), with the
        // lengths within a second ([SyncMatchRules]). Only when exactly one song here fits, that no other song of the
        // main device's has as its own or its near match: anything less certain is left out of the sync, never guessed.
        val claimed = exact.values.filterNotNull().flatten().map { it.second }.toHashSet()
        val near = HashMap<Entry, Pair<Track, String>>(); val wanted = HashMap<String, Int>()
        for (e in got.entries) {
            if (exact[e] != null || e.secs <= 0) continue
            val theirs = Track(id = "", source = "", title = e.tags["title"]?.takeIf { it.isNotBlank() } ?: continue,
                artist = e.tags["artist"].orEmpty(), album = e.tags["album"].orEmpty(), duration = e.secs.toDouble())
            val fits = (e.secs - 1..e.secs + 1).flatMap { byLen[it].orEmpty() }.distinctBy { it.second }
                .filter { it.second !in claimed && SyncMatchRules.same(theirs, it.first) }
            if (fits.size == 1) { near[e] = fits[0]; wanted.merge(fits[0].second, 1, Int::plus) }
        }
        fun mineOf(e: Entry) = exact[e] ?: near[e]?.takeIf { wanted[it.second] == 1 }?.let { listOf(it) }
        // A song here that several of the main device's fit (it has the song on two albums) goes by one of them, always
        // the same one ([TagMatchRules.pick]): it was changed to one, and at the next sync back to the other
        val fitting = HashMap<String, MutableList<Entry>>()
        for (e in got.entries) mineOf(e)?.forEach { (_, f) -> fitting.getOrPut(f) { ArrayList() } += e }
        val both = ArrayList<Pair<Track, String>>()   // the songs here the main device has too (for its artists' names)
        val left = ArrayList<Pair<String, String>>()   // the songs left as they are here, and why (What the last sync changed here)
        fun differs(e: Entry, t: Track) = e.tags["album"].orEmpty().trim() != t.album.trim()
        for (e in got.entries) {
            val mine = mineOf(e)
            if (mine == null) {
                // (none here it could be: said when a song by that name is here on another album, so you can see why)
                val name = e.tags["title"].orEmpty()
                fixed[e.key]?.forEach { t -> (Music.lib.items[t.id]?.file ?: t.file)?.let { both += t to it } }
                apart[e.key]?.firstOrNull { differs(e, it) }?.let { left.add(name to "it is in a folder sync leaves alone (Settings › Sync)") }
                    ?: fixed[e.key]?.firstOrNull { differs(e, it) }?.let { left.add(name to "its file can't be changed on this device") }
                    ?: byKey[e.key]?.firstOrNull { differs(e, it.first) }?.let { (t, _) ->
                        left.add(name to "the two copies aren't the same length (${e.secs} s there, ${Math.round(t.duration)} s here)") }
                continue
            }
            for ((t, f) in mine) {
                if (f in done) continue
                if (TagChanges.key(t.title, t.artist) !in waiting) both += t to f
                val all = fitting[f].orEmpty()
                if (all.size > 1 && all[TagMatchRules.pick(all.map { TagMatchRules.Theirs(it.name, it.tags["album"].orEmpty()) }, nameOf(f), t.album)] !== e) continue
                if (f == playing) { if (differs(e, t)) left.add(t.title to "it was playing (it follows at the next sync)"); continue }
                if (TagChanges.key(t.title, t.artist) in waiting) {
                    if (differs(e, t)) left.add(t.title to "you changed it here, and that hasn't reached the main device yet")
                    continue
                }
                val now = synchronized(lock) { c[f] }?.takeIf { it.stamp == stampOf(f) } ?: readFile(f)
                if (now == null) { if (differs(e, t)) left.add(t.title to "its file couldn't be read"); continue }
                // Exactly as the main device's copy says: what differs is replaced, what it hasn't got is taken off. Never
                // a title or an artist taken off, and nothing at all from a copy the main device couldn't read the title of.
                if (e.tags["title"].isNullOrBlank()) continue
                val changes = FIELDS.mapNotNull { k ->
                    val want = e.tags[k].orEmpty(); val have = now.tags[k].orEmpty()
                    when {
                        want.isBlank() && (k == "title" || k == "artist") -> null
                        want.isBlank() && have.isBlank() -> null
                        want.isBlank() && !e.lyricsRead -> null   // (a field the main device's copy may only seem not to have: kept)
                        want.isNotBlank() && have.isNotBlank() && (want.trim() == have.trim() || same(k, want, have) && k != "artist" && k != "albumartist") -> null
                        else -> k to want
                    }
                }.toMap()
                var did = false; var artPut = false
                if (changes.isNotEmpty()) TagSync.quietly {
                    runCatching { Tags.write(Music.ctx, f, changes) }.onSuccess { did = true }.onFailure { x ->
                        left.add(t.title to "its file couldn't be written (${x.message?.take(80) ?: x.javaClass.simpleName})")
                        logWarn("Tags match: couldn't write $f", x)
                    }
                }
                // The lyrics and their mood, the same way
                val lyr = e.tags[LYRICS].orEmpty(); val lm = e.tags[LYRICS_MOOD].orEmpty()
                fun plain(x: String) = x.replace("\r\n", "\n").replace('\r', '\n').trim()
                // (taken off only when the main device read for certain it has none)
                val lyrDiffers = plain(lyr) != plain(now.tags[LYRICS].orEmpty()) && (lyr.isNotBlank() || e.lyricsRead)
                val lmDiffers = plain(lm) != plain(now.tags[LYRICS_MOOD].orEmpty()) && (lm.isNotBlank() || e.lyricsRead)
                if (lyrDiffers || lmDiffers) TagSync.quietly {
                    if (runCatching { LyricsTags.writeTags(Music.ctx, f, if (lyrDiffers) lyr else null, if (lmDiffers) mapOf(MoodTag.MOOD_LYRICS to lm) else emptyMap()) }.getOrDefault(false)) did = true
                }
                // The moods: exactly the main device's, in its order (extra ones here taken off), in the file and in the app.
                // Left alone when they are the same already, and when the main device has none for the song yet.
                // (none on the main device: taken off here too)
                val wantMoods = moodsOf(e.mood.orEmpty())
                if (e.mood != null) {   // (null: the main device couldn't tell its moods: left as they are)
                    if (moodsOf(now.tags[FILE_MOOD].orEmpty()) != wantMoods) TagSync.quietly {
                        if (runCatching { LyricsTags.writeMood(Music.ctx, f, wantMoods.joinToString(";")) }.getOrDefault(false)) did = true
                    }
                    if (moodsOf(runCatching { Moods.moodText(t) }.getOrNull().orEmpty()) != wantMoods) { runCatching { Moods.takeExact(t, wantMoods) }; did = true }
                }
                // No cover on the main device's copy: this one's is taken off too
                // (only when the main device knows for certain its copy has none: a cover it couldn't read stays here)
                if (coversNow && e.art.isEmpty() && e.artRead && now.art.isNotEmpty() && CoverGuard.allowed()) {
                    val off = runCatching {
                        if (Music.lib.items.values.any { it.file == f && it.format == "flac" }) { Covers.write(Music.ctx, f, ByteArray(0)); true }
                        else FileTags.writeCover(Music.ctx, f, ByteArray(0))
                    }.getOrDefault(false)
                    if (off) did = true
                }
                // The cover: the main device's picture when this copy's isn't it (Prevent album cover changes stops it)
                if (coversNow && e.art.isNotEmpty() && e.art != now.art && synchronized(lock) { applied()[f] } != e.art && CoverGuard.allowed()) {
                    val jpeg = got.art[e.art]?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
                    if (jpeg != null) {
                        val wrote = runCatching {
                            if (Music.lib.items.values.any { it.file == f && it.format == "flac" }) { Covers.write(Music.ctx, f, jpeg); true }
                            else FileTags.writeCover(Music.ctx, f, jpeg)
                        }.getOrDefault(false)
                        if (wrote) {
                            did = true; artPut = true
                            Music.lib.items.values.filter { it.file == f }.forEach { le ->   // a download's picture in your music follows
                                runCatching {
                                    val pic = File(Music.lib.artDir, "${safeName(le.id)}-${randomHex(4)}.jpg").apply { writeBytes(jpeg) }
                                    val old = le.art
                                    Music.lib.update(le.id) { it.copy(art = pic.path) }
                                    if (old.isNotEmpty() && Music.lib.items.values.none { it.art == old }) File(old).delete()
                                }
                            }
                        }
                    }
                }
                // A download's name, album and genre in your music follow its file's, as the main device has them (your
                // own files: the scan). Also when the file says so already and only the app's record of it doesn't: a
                // download whose album alone was changed kept its old album in the app, and nothing put it right after.
                Music.lib.items.values.filter { it.file == f }.forEach { le ->
                    fun v(k: String, have: String) = e.tags[k]?.trim()?.takeIf { it.isNotEmpty() } ?: have
                    // (its genre only when the file's was changed now: the app may write that its own way)
                    // (9.1.3: its artist as the main device's app has it, also when the file said so already: a download
                    // whose file was put right before stayed under "Wiz Khalifa, Someone" in the app)
                    val to = le.copy(title = v("title", le.title), artist = e.shown.ifBlank { e.tags["artist"].orEmpty() }.trim().ifEmpty { le.artist },
                        album = v("album", le.album), genre = changes["genre"] ?: le.genre)
                    if (to != le) { Music.lib.update(le.id) { to }; did = true }
                }
                if (did) {
                    done += f; changed++
                    touched(f)
                    if (artPut) synchronized(lock) { applied()[f] = e.art }   // (after touched, which lets the record go)
                }
            }
        }
        keepApplied()
        runCatching { ArtistsMatch.takeNames(got.names, both) }.onFailure { Crashes.caught(it, "Sync: the artists' names") }
        lastLeft = left.distinct()
        return changed
    }

    /** The songs the last sync left as they are here although the main device's copy is on another album, and why. */
    @Volatile var lastLeft: List<Pair<String, String>> = emptyList()
        private set

    /** …as lines for What the last sync changed here. */
    fun leftLines(most: Int = 40): List<String> = lastLeft.let { l ->
        l.take(most).map { (song, why) -> "Tags match left “$song” as it is here: $why" } +
            (if (l.size > most) listOf("…and ${l.size - most} more songs Tags match left as they are here") else emptyList())
    }
}
