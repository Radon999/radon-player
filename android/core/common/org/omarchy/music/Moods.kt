package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** What Moods knows of one song file: when the file last changed (to read it again if it does), its sound (null: it
 *  couldn't be heard), whether that was tried, and Last.fm's tags of it (tag to Last.fm's count, 0–100) if fetched.
 *  full: the sound is the whole song's (Full scan), not a minute of it. len: the song's length when it was heard (a
 *  file changed but just as long only had its tags changed, so its sound is kept). looked: the file's own MOOD tag
 *  looked for (at this mtime); inFile: the mood that tag gives ("" none); wrote: the mood the app last wrote into the
 *  file. picked: the mood you gave it (Tagger). kept/keptSure: moods from a backup, used until it's heard here.
 *  lyr: what its words say (the MOOD_LYRICS line, see [LyricsReading]; "" not read yet), lyrInFile: that line is in the
 *  file itself, lyrTried: when its words were last looked for and none were found (0: not). */
@Serializable
data class MoodEntry(val mtime: Long = 0, val sound: SoundFeatures? = null, val heard: Boolean = false,
                     val tags: Map<String, Int> = emptyMap(), val fm: Boolean = false,
                     val full: Boolean = false, val len: Double = 0.0, val looked: Boolean = false, val inFile: String = "",
                     val wrote: String = "", val picked: String = "", val kept: List<String> = emptyList(), val keptSure: Double = 0.0,
                     val lyr: String = "", val lyrInFile: Boolean = false, val lyrTried: Double = 0.0,
                     val soft: String = "", val rules: Int = 0, val wiped: Boolean = false,
                     /** (8.4.27) the song it is (name and lead artist, [StreamLibraryRules.key]): so its moods go on to the
                     *  song's stream when the file is deleted, and back into a file when it's downloaded again */
                     val song: String = "",
                     /** (8.4.28) when the song last couldn't be heard (seconds; 0: never): it waits a week before the
                      *  next try, and isn't counted by Scan moods meanwhile (a stream that comes in pieces, a file that
                      *  can't be read) */
                     val noSound: Long = 0,
                     /** (8.4.29) why it couldn't be heard, in a few words (Why not all songs?) */
                     val noSoundWhy: String = "",
                     /** (8.4.30) Tidal's tempo for it (0: none known), when it was looked up (seconds; 0: not yet), and
                      *  the tempo the app measured when Tidal's replaced it ([TempoRules]; 0: not replaced) */
                     val tidalBpm: Double = 0.0, val tempoAt: Long = 0, val bpmHeard: Double = 0.0,
                     /** (8.4.55, the owner's: "there shouldn't be a single song that has a different mood than the PC
                      *  does after a sync") its moods are exactly the main device's, as the last sync brought them
                      *  ([kept]; none when empty): shown as they are on a device that follows the main one */
                     val main: Boolean = false,
                     /** (9.0.4) a file's album and length, beside [song]: when it goes, its moods go to that very song's
                      *  stream, not to another one of the same name */
                     val onAlbum: String = "", val onLength: Double = 0.0) {
    /** (8.4.3) Moods you chose that a scan may change: shown as yours until a rescan, a reset or Moods match. */
    val own: String get() = picked.ifEmpty { soft }
    /** The mood that's settled, not worked out: yours, or one in the file that the app didn't put there. */
    val confirmed: String get() = own.ifEmpty { inFile.takeIf { it.isNotEmpty() && it != wrote }.orEmpty() }
}

/** moods.json: every song's entry (by its file), Last.fm's tags of the artists, the nudges learnt from your fixes (by
 *  file: mood to nudge, see [MoodLearn]), and the songs you said look right (Check these). */
@Serializable
internal data class MoodStore(val songs: Map<String, MoodEntry> = emptyMap(), val artists: Map<String, Map<String, Int>> = emptyMap(),
                              val bias: Map<String, Map<String, Double>> = emptyMap(), val ok: List<String> = emptyList(),
                              /** (9.0.4) which copy each streamed song's key belongs to (stream-moods.json) */
                              val owners: Map<String, StreamLibraryRules.Copy> = emptyMap())

/** Moods: every song of yours (files and downloads) gets every mood that fits it (Chill, Happy, Sad…; the best fit is
 *  its main mood), each with its own score, from its sound
 *  (a minute from its middle, or the whole song with Full scan, analysed on the device), its file's genre, and
 *  Last.fm's tags of it and its artist when there's a Last.fm key. The rules are in [MoodRules]. A mood you pick
 *  (Tagger) or one already in the file's MOOD tag is the song's mood. Each file is read once (again only when it
 *  changes), in the background, a song at a time at low priority, and kept in moods.json. A song not read yet still
 *  gets a mood from its genre when its genre says one. Moods can be written into the files' MOOD tags, and go into
 *  backups by song (title, artist, length), so they come back on another device without a scan. */
object Moods {
    /** The moods, in the order the Moods tab shows them. */
    val ALL: List<String> get() = MoodRules.ALL
    /** Bumped when results change. */
    var version by mutableStateOf(0)
    /** (done, total) while reading songs' moods, else null. */
    var reading by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    /** While reading: whether it's a Full scan, the song being heard ("Title · Artist"), about how many seconds are left (null: not known yet). */
    var readingFull by mutableStateOf(false)
        private set
    var readingNow by mutableStateOf("")
        private set
    var readingLeft by mutableStateOf<Long?>(null)
        private set
    /** Songs whose mood could go into their file and isn't there yet (counted after each scan; 0 when writing is off). */
    var toWrite by mutableStateOf(0)
        private set
    /** After a scan: that many files are waiting to be written, and the Moods tab should ask first (0: nothing to ask). */
    var askWrite by mutableStateOf(0)
    /** Writing moods into files now. */
    var writing by mutableStateOf(false)

    /** While writing: files written so far and how many there are to write. */
    var writeProgress by mutableStateOf(0 to 0)
        private set
    /** About how many seconds are left of reading the words / writing the files (null: not known yet). */
    var wordsLeft by mutableStateOf<Long?>(null)
        private set
    var writeLeft by mutableStateOf<Long?>(null)
        private set

    // How fast the scans went last time on this device, kept so a scan can say how long it will take before it starts:
    // seconds per song (a minute's scan, words on the device or by the AI, writing a file) and, for Full scan, seconds
    // taken per second of music.
    private const val RATE_MIN = "mood_rate_minute"; private const val RATE_FULL = "mood_rate_full"
    private const val RATE_WORDS = "mood_rate_words"; private const val RATE_AI = "mood_rate_ai"; private const val RATE_WRITE = "mood_rate_write"
    private fun rate(key: String, v: Double) { if (v > 0 && v.isFinite()) Prefs.setNum(key, v.toFloat()) }
    private fun rateOf(key: String, guess: Float) = Prefs.num(key, -1f).takeIf { it > 0 } ?: guess
    /** About how long a scan would take, in seconds, for n songs (full: hearing whole songs of about secsOfMusic). */
    fun estimate(kind: String, n: Int, secsOfMusic: Double = 0.0): Long = when (kind) {
        "full" -> (secsOfMusic * rateOf(RATE_FULL, 0.25f)).toLong()
        "words" -> (n * rateOf(if (aiOn()) RATE_AI else RATE_WORDS, if (aiOn()) 3f else 1.2f)).toLong()
        "write" -> (n * rateOf(RATE_WRITE, 0.4f)).toLong()
        else -> (n * rateOf(RATE_MIN, if (org.omarchy.music.platformName == "android") 6f else 3f)).toLong()
    }

    private val lock = Any()
    private val known = HashMap<String, MoodEntry>()
    private val artists = HashMap<String, Map<String, Int>>()
    private val bias = HashMap<String, Map<String, Double>>()   // learnt from your fixes, see [learn]
    /** (9.0.4) The copy (album and length) each streamed song's key was first used for: another song of the same name
     *  gets a key of its own ([StreamLibraryRules.moodKeyFor]), and keeps it whichever of the two leaves your library. */
    private val owners = java.util.concurrent.ConcurrentHashMap<String, StreamLibraryRules.Copy>()
    private val ok = HashSet<String>()                          // songs you said look right (Check these)
    @Volatile private var loaded = false
    @Volatile private var running = false
    @Volatile private var stopAsked = false
    private val file get() = File(Music.ctx.filesDir, "moods.json")
    /** (8.4.27, the owner's) The streamed library songs' moods, in a file of their own (by song, not by file). */
    private val streamFile get() = File(Music.ctx.filesDir, StreamLibraryRules.MOODS_FILE)
    /** Moods from a restored backup, waiting for their songs to turn up here. */
    private val restoreFile get() = File(Music.ctx.filesDir, "moods-restore.json")

    private const val FULL_DONE_KEY = "moods_full_done"  // a Full scan went through every song once
    private const val CLEARED_KEY = "moods_cleared"      // Remove all moods was used and no Full scan has finished since
    private const val PICKS_SOFT_KEY = "moods_picks_soft_843"
    private const val SOFT_KEPT_KEY = "moods_soft_kept_8437"    // (8.4.37) the moods picked "until a rescan" kept for good, once   // (8.4.3) the moods picked before stopped being for good, once
    private const val RELOOK_KEY = "moods_relook_8413"
    /** (8.4.3) The rules a song was heard by (its entry's rules): songs heard before this want a rescan. */
    const val RULES_NOW = 843
    private const val RESCANNED_KEY = "moods_rescanned_843"   // a whole scan went through with 8.4.3's rules: the red notice is gone
    private const val RESCAN_PENDING_KEY = "moods_rescan_pending_843"   // moods cleared or reset since 8.4.3, no whole scan since

    /** (8.4.3, the owner's) Whether the Moods and DJ tabs still say, in red, that a rescan is recommended: until a whole
     *  scan has gone through by 8.4.3's rules. Only where there's something to rescan (songs heard by the old rules, or
     *  moods cleared or reset and not scanned again yet), so a new install never sees it. Slow-ish: off the screen thread. */
    fun rescanDue(): Boolean = runCatching {
        if (Prefs.on(RESCANNED_KEY)) return false
        load()
        val old = synchronized(lock) { known.values.any { it.heard && it.rules < RULES_NOW } }
        old || Prefs.on(RESCAN_PENDING_KEY) || Prefs.on(CLEARED_KEY)
    }.getOrDefault(false)

    /** After a scan: when every song is heard by the rules now and nothing's left to scan, the notice goes for good. */
    private fun checkRescanned() = runCatching {
        if (Prefs.on(RESCANNED_KEY)) return@runCatching
        val old = synchronized(lock) { known.values.any { it.heard && it.rules < RULES_NOW } }
        val any = synchronized(lock) { known.values.any { it.heard && it.rules >= RULES_NOW } }
        if (!old && any && scanLeft().first == 0) { Prefs.set(RESCANNED_KEY, true); Prefs.set(RESCAN_PENDING_KEY, false) }
    }.onFailure { Crashes.caught(it) }
    const val ASK_OVER = 25                              // more files than this to write: ask first

    private fun load() {
        if (loaded) return
        var moved = 0
        synchronized(lock) {
            if (loaded) return
            runCatching { readText(file)?.let { JSON.decodeFromString(MoodStore.serializer(), it) } }.getOrNull()?.let {
                known.putAll(it.songs); artists.putAll(it.artists); bias.putAll(it.bias); ok.addAll(it.ok)
            }
            runCatching { readText(streamFile)?.let { JSON.decodeFromString(MoodStore.serializer(), it) } }.getOrNull()?.let {
                known.putAll(it.songs.filterKeys { k -> isStream(k) }); ok.addAll(it.ok.filter { k -> isStream(k) }); owners.putAll(it.owners)
            }
            // (8.4.3, once) Every mood picked before stops being for good: still shown, but the next scan may change it,
            // and the file's MOOD tag counts as the app's own so a rescan can replace it
            if (!Prefs.on(PICKS_SOFT_KEY)) {
                for ((p, e) in known.entries.toList()) if (e.picked.isNotEmpty()) {
                    known[p] = e.copy(soft = e.picked, picked = "", wrote = e.inFile); moved++
                }
                Prefs.set(PICKS_SOFT_KEY, true)
            }
            // (8.4.37, the owner's: "I dont want a rescan to ever effect a mood example or users tagged moods… a few
            // that I accidentally have saved with the 'No, a rescan may change it' option") once: every mood you picked
            // that a rescan could change is kept for good now, as every mood picked by hand is from now on
            if (!Prefs.on(SOFT_KEPT_KEY)) {
                for ((p, e) in known.entries.toList()) if (e.soft.isNotEmpty()) {
                    known[p] = e.copy(picked = e.picked.ifEmpty { e.soft }, soft = ""); moved++
                }
                Prefs.set(SOFT_KEPT_KEY, true)
            }
            // (8.4.13, once) Every song without a words' reading has its file looked at again: a file that couldn't be
            // read for a moment was taken for one without moods, and its reading (still in the file) was forgotten
            if (!Prefs.on(RELOOK_KEY)) {
                for ((p, e) in known.entries.toList()) if ((e.lyr.isEmpty() || e.inFile.isEmpty()) && !e.wiped && e.looked) {
                    known[p] = e.copy(looked = false); moved++
                }
                Prefs.set(RELOOK_KEY, true)
            }
            loaded = true
        }
        if (moved > 0) save()
    }

    private val saving = Any()   // the scan, writing files and a restore can save at once: one at a time

    /** (9.0.4) Whose each streamed song's key is, for the ones not said yet. How many were. */
    private fun ownKeys(): Int {
        val open = synchronized(lock) { known.keys.filter { isStream(it) && '\u0001' !in it && !owners.containsKey(it) } }
        var n = 0
        for (k in open) {
            val c = StreamLibrary.named(k.removePrefix(StreamLibraryRules.MOOD_KEY)).firstOrNull()?.let { StreamLibraryRules.copyOf(it) } ?: continue
            if (c.known) { owners[k] = c; n++ }
        }
        return n
    }

    private fun save() = runCatching {
        runCatching { ownKeys() }
        synchronized(saving) {
            // Copied under the lock (quick), turned into text outside it: the text of every song's moods takes a while,
            // and anything showing a mood on screen waited for the lock that long, each time the scan saved
            val (store, streams) = synchronized(lock) {
                val (st, files) = known.entries.partition { isStream(it.key) }
                MoodStore(files.associate { it.key to it.value }, artists.toMap(), bias.toMap(), ok.filterNot { isStream(it) }) to
                    MoodStore(st.associate { it.key to it.value }, ok = ok.filter { isStream(it) }, owners = owners.toMap())
            }
            val text = JSON.encodeToString(MoodStore.serializer(), store)
            writeAtomic(file, text)
            // (8.4.27) the streamed songs' moods apart; no file while there are none
            if (streams.songs.isNotEmpty() || streamFile.exists()) writeAtomic(streamFile, JSON.encodeToString(MoodStore.serializer(), streams))
        }
    }

    /** A song's file (its own, or its download's), or null when it has none. */
    private fun pathOf(t: Track): String? = t.file?.takeIf { it.isNotEmpty() }
        ?: runCatching { Music.lib.items[t.id]?.file }.getOrNull()?.takeIf { it.isNotEmpty() }
        ?: StreamLibrary.moodKey(t) { load(); owners[it] }   // (8.4.27) a streamed song in your library: its moods by the song, in stream-moods.json

    // ---- (8.4.27, the owner's) streamed songs in your library: moods with no file ----

    /** Whether a key is a streamed library song's (no file: nothing is read from or written into one). */
    private fun isStream(p: String) = StreamLibraryRules.isMoodKey(p)
    /** The songs that get moods: yours (files and downloads) and the streamed songs of your library. */
    private fun moodSongs(): List<Track> = Music.mySongs() + StreamLibrary.songs()
    /** When a song's file last changed; a streamed song has none (always the same, so it's never read again for that). */
    private fun modifiedOf(p: String): Long? = if (isStream(p)) 1L else AudioTools.modified(p)
    private fun writeMoodTo(p: String, mood: String): Boolean = !isStream(p) && LyricsTags.writeMood(Music.ctx, p, mood)
    private fun writeTagsTo(p: String, lyrics: String?, named: Map<String, String>): Boolean = !isStream(p) && LyricsTags.writeTags(Music.ctx, p, lyrics, named)
    private fun fileTagsTo(p: String, changes: Map<String, String>): Boolean = !isStream(p) && FileTags.write(Music.ctx, p, changes)
    /** Where a song's sound is heard from: its file, or a streamed song's stream (Tidal's, else YouTube's), whole. */
    private fun soundFrom(p: String, t: Track): String = if (isStream(p)) Music.dl.clipSource(t.copy(file = null)) else p
    /** Streamed songs left for later (on the phone's mobile data with that not allowed): said once a scan. */
    @Volatile private var streamsWaiting = 0
    private fun streamWaits(p: String): Boolean = isStream(p) && !StreamLibrary.mayFetch()

    /** (8.4.27, the owner's) A streamed song of your library that's now yours as a file (downloaded, or copied in): its
     *  moods (what was heard, its words' reading, yours) go with it, into the file too, and out of stream-moods.json. */
    fun adopt() = runCatching {
        load()
        var moved = ownKeys()
        val here = HashSet<String>()
        for (t in Music.mySongs()) {
            val p = t.file?.takeIf { it.isNotEmpty() } ?: runCatching { Music.lib.items[t.id]?.file }.getOrNull()?.takeIf { it.isNotEmpty() } ?: continue
            here += p
            // which song each file is, kept with its moods (for when the file goes: see below)
            val copy = StreamLibraryRules.copyOf(t)
            synchronized(lock) { known[p]?.let { e -> if (e.song.isEmpty() || e.onAlbum != copy.album || e.onLength != copy.length) {
                known[p] = e.copy(song = e.song.ifEmpty { StreamLibraryRules.key(t) }, onAlbum = copy.album, onLength = copy.length); moved++ } } }
            val k = StreamLibraryRules.moodKey(t).let { StreamLibraryRules.moodKeyFor(it, copy, owners[it]) }
            val se = synchronized(lock) { known[k] } ?: continue
            val had = synchronized(lock) { known[p] }
            synchronized(lock) {
                known.remove(k)
                if (ok.remove(k)) ok += p
            }
            moved++
            // the file's own moods (heard here already, or yours) stay as they are
            if (had != null && (had.heard || had.own.isNotEmpty() || had.confirmed.isNotEmpty())) continue
            val m = modifiedOf(p) ?: continue
            var e = se.copy(mtime = m, looked = true, inFile = "", wrote = "", lyrInFile = false, wiped = false, song = StreamLibraryRules.key(t), onAlbum = copy.album, onLength = copy.length)
            synchronized(lock) { known[p] = e }
            if (canWrite(p)) {
                val want = moodsFor(t, e)
                var did = false
                if (e.lyr.isNotEmpty() && runCatching { writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to e.lyr)) }.getOrDefault(false)) { e = e.copy(lyrInFile = true); did = true }
                if (want.isNotEmpty() && runCatching { writeMoodTo(p, want) }.getOrDefault(false)) { e = e.copy(inFile = want, wrote = if (e.own.isNotEmpty()) "" else want); did = true }
                if (did) e = e.copy(mtime = modifiedOf(p) ?: e.mtime)
                synchronized(lock) { known[p] = e }
            }
        }
        // (8.4.27, the owner's) A file that's surely gone (deleted, to stream it instead): its moods (what was heard, its
        // words' reading, yours) are kept for the song, in stream-moods.json, so its stream has them, and a download of
        // it later gets them back. A file only out of reach for now (a drive unplugged) is left as it is.
        val gone = synchronized(lock) { known.entries.filter { (p, e) -> !isStream(p) && p !in here && e.song.isNotEmpty() &&
            (e.heard || e.own.isNotEmpty() || e.lyr.isNotEmpty() || e.kept.isNotEmpty() || e.confirmed.isNotEmpty()) }.map { it.key to it.value } }
        for ((p, e) in gone) {
            if (!runCatching { Music.ctx.uriMissing(p) }.getOrDefault(false)) continue
            val copy = StreamLibraryRules.Copy(e.onAlbum, e.onLength)
            val k = (StreamLibraryRules.MOOD_KEY + e.song).let { base ->
                if (copy.known) owners.putIfAbsent(base, copy)
                StreamLibraryRules.moodKeyFor(base, copy, owners[base])
            }
            synchronized(lock) {
                known.remove(p)
                val had = known[k]
                if (had == null || (!had.heard && had.own.isEmpty() && had.lyr.isEmpty()))
                    known[k] = e.copy(mtime = 1L, looked = true, inFile = "", wrote = "", lyrInFile = false, wiped = false,
                        // moods that were only in the file (put there on your other device or by another app) stay its moods
                        kept = if (e.kept.isEmpty() && e.own.isEmpty() && e.confirmed.isNotEmpty()) MoodRules.canonAll(e.confirmed.split(';')) else e.kept,
                        keptSure = if (e.kept.isEmpty() && e.own.isEmpty() && e.confirmed.isNotEmpty()) 1.0 else e.keptSure)
                if (ok.remove(p)) ok += k
            }
            moved++
        }
        if (moved > 0) { save(); Music.scope.launch { version++ } }
    }.onFailure { Crashes.caught(it) }

    private fun lead(artist: String) = norm(artist.split(",")[0].trim())

    // ---- the moods, worked out from what's known (cheap; remembered until something changes) ----

    /** What's known of a song's moods: [moods], every mood that fits it, best first, each with its score (0–1; the first
     *  is its main mood); [confidence], how sure (0–1); [conflict], how much its sound and its words disagree (0–1);
     *  [settled]: yours, the file's or a backup's, not worked out; [doubt]: worth a look (Check these). */
    class Judged(val moods: List<Pair<String, Double>>, val confidence: Double, val conflict: Double, val settled: Boolean, val doubt: Boolean,
                 val clash: Double = 0.0, val clashWhy: String = "")

    private val NONE = Judged(emptyList(), 0.0, 0.0, false, false)

    /** The rules' version: bumped when they change, so what's remembered is worked out again (from what's stored:
     *  no song needs hearing again). */
    private const val RULES = 12   // 12 (8.4.25): Friendship, from the words, their themes and tags. 11 (8.4.12): Groovy only when a song rests about as much as it moves; energetic rap without read words is Focus. 10 (8.4.2): old readings read for what they meant; a loud song never sounds calm. 9 9 (8.4.1): Sad, Bittersweet, Focus, Calm and Dreamy need two clues that agree. 4: a heard song gets every mood that fits fairly well, not only its main one; 5: the sound check; 6: 8.4; 7: clashes with the sound; 8: Last.fm tags add moods

    private class Memo(val stamp: Triple<Int, Int, Pair<Int, Pair<Int, Int>>>) {
        val judged = ConcurrentHashMap<String, Judged>()
        @Volatile var index: Map<String, List<Track>>? = null
    }
    @Volatile private var memo = Memo(Triple(-1, -1, -1 to (-1 to -1)))

    /** (8.4.55) Bumped (on the thread that does it) when a sync's mood examples are given to songs: the moods made
     *  straight after for the other device must already hold them. */
    @Volatile private var examplesTaken = 0

    private fun memoNow(): Memo {
        val stamp = Triple(version, Music.songsVersion, RULES to (MoodExamples.version to examplesTaken))
        memo.let { if (it.stamp == stamp) return it }
        return Memo(stamp).also { memo = it }
    }

    /** The moods the song's own clues give ([MoodRules.judge]): its sound, genre, Last.fm's tags, its words, and the
     *  nudge learnt from your fixes. */
    private fun worked(t: Track, e: MoodEntry?, nudge: Map<String, Double>): MoodRules.Judgement {
        val genre = runCatching { Music.genreOf(t) }.getOrDefault("").takeIf { it != "Unknown genre" } ?: ""
        val fromArtist = synchronized(lock) { artists[lead(t.artist)] }.orEmpty()
        val words = e?.lyr?.takeIf { it.isNotEmpty() }?.let { LyricsReading.parse(it) }
        return MoodRules.judge(e?.sound, genre, e?.tags.orEmpty().mapValues { it.value / 100.0 }, fromArtist.mapValues { it.value / 100.0 },
            // (8.4.4) or by its folder's name ("… OST", "… Soundtrack")
            // (8.4.4) or one you marked in the Soundtracks tab (a whole folder, Rayman Origins, at once)
            words = words, bias = nudge, soundtrack = MoodRules.soundtrackAlbum(t.album) || Soundtracks.songIs(t) ||
                (pathOf(t)?.replace('\\', '/')?.substringBeforeLast('/')?.substringAfterLast('/')?.let { MoodRules.soundtrackAlbum(it) } == true))
    }

    private fun judge(t: Track, path: String, over: MoodEntry? = null): Judged {
        val e = over ?: synchronized(lock) { known[path] }
        val nudge = if (e?.own.isNullOrEmpty()) synchronized(lock) { bias[path] }.orEmpty() else emptyMap()
        val j = worked(t, e, nudge)
        val words = e?.lyr?.isNotEmpty() == true
        // A mood in the file's MOOD tag is the song's mood. (One the app wrote there itself is what it worked out, so
        // that stands while there's nothing newer to go by: the song not heard, nor its words read, here.)
        val sure = e?.confirmed.orEmpty().ifEmpty {
            // (the moods your other device found, from a sync, go first: they're newer and have all the moods, not one)
            // ((8.4.3) not a mood Remove all moods couldn't take out of the file: that one is gone, as asked)
            if (e != null && e.inFile.isNotEmpty() && !e.heard && !words && e.kept.isEmpty() && !e.wiped) e.inFile else ""
        }
        // (8.4: Party and Hype, in files and backups from before, are Energetic)
        val sures = MoodRules.canonAll(sure.split(';'))
        val mine = e != null && e.own.isNotEmpty() && sures.isNotEmpty()
        // (8.4.11, the owner's) moods you marked right or set on this song, on any copy of it: a clean copy's for the
        // explicit one you download later (and the other way round), no scan needed
        // (8.4.23, the owner's) a device that follows the main one shows exactly the main device's moods: they already
        // hold the main device's examples, so this device's own examples don't go ahead of them, and they aren't
        // shaped again (that could drop one)
        // (8.4.55) a song the main device has no moods for: none here either
        val follows = !mine && e != null && e.own.isEmpty() && (e.kept.isNotEmpty() || e.main) && MoodMatch.takes
        val fromExample = if (mine || follows) null else runCatching { MoodExamples.moodsOf(t) }.getOrNull()
        val moods = when {
            // Yours (Tagger): exactly those, in that order.
            mine -> sures.map { it to 1.0 }
            follows -> MoodRules.canonAll(e!!.kept).distinct().take(MoodRules.MOST_TAGGED).mapIndexed { i, m -> m to (if (i == 0) e.keptSure else e.keptSure * 0.8) }
            fromExample != null -> fromExample.map { it to 1.0 }
            // (8.4.2) Moods match, this device following the other: the main device's moods, ahead of any in the file
            e != null && e.own.isEmpty() && e.kept.isNotEmpty() && MoodMatch.takes ->
                MoodRules.shapeKept(e.kept, MoodRules.MOST_TAGGED).mapIndexed { i, m -> m to (if (i == 0) e.keptSure else e.keptSure * 0.8) }
            // Several in the file: those, in the shape every song's moods take now (one of its own, Energetic beside it).
            sures.size > 1 -> MoodRules.shapeKept(sures).map { it to 1.0 }
            // One in the file (from another app, say): that's its main mood; Energetic too if that's worked out.
            sures.size == 1 -> MoodRules.shape(listOf(sures[0]) + j.moods.map { it.first }).map { it to (if (it == sures[0]) 1.0 else j.scores[it] ?: 0.5) }
            // From a backup, until it's heard here.
            e != null && e.kept.isNotEmpty() ->
                MoodRules.shapeKept(e.kept, MoodRules.MOST_TAGGED).mapIndexed { i, m -> m to (if (i == 0) e.keptSure else e.keptSure * 0.8) }
            else -> null
        }
        if (moods != null) return Judged(moods, if (sures.isNotEmpty()) 1.0 else e?.keptSure ?: 0.0, j.conflict, true, false)
        // Not scanned yet (nothing heard, no words read, no Last.fm tags): no mood. A guess from the genre alone made
        // songs look like they had moods when none were in their files or found by a scan.
        if (e == null || (e.sound == null && e.lyr.isEmpty() && e.tags.isEmpty())) return NONE
        // Worth a look: the sound and the words plainly disagree, or there's more than one clue and it's still unsure.
        val doubt = j.moods.isNotEmpty() && (j.conflict >= 0.5 || (j.clues >= 2 && j.confidence < 0.5))
        // The sound check: worked-out moods the sound plainly says otherwise of (a loud, fast song only Chill; a soft,
        // slow one only Hype) give way to what it says (moods in the file or yours are only suggested: Queued mood edits)
        val fix = MoodRules.soundCheck(j.moods.map { it.first }, e.sound)
        val fixed = fix?.moods?.mapIndexed { i, m -> m to (j.scores[m] ?: 0.0).coerceAtLeast(if (i == 0) 0.7 else 0.5) }
        // (8.4, the owner's) the moods Last.fm's tags name stay, whatever the sound check says (unless they can't go with it)
        val heardMoods = if (fixed == null) j.moods else fixed + j.fromTags.filter { m -> fixed.none { it.first == m || MoodRules.apart(it.first, m) } }
            .map { m -> m to (j.scores[m] ?: 0.5) }
        // (8.4) Check these aimed better: a mood the sound plainly says the opposite of (a happy-sounding song in Sad)
        val clash = MoodRules.clash(heardMoods.map { it.first }, e.sound)
        return Judged(heardMoods, j.confidence, j.conflict, false, doubt || clash != null, clash?.first ?: 0.0, clash?.second.orEmpty())
    }

    /** What's known of the song's moods (see [Judged]); remembered until something changes. */
    fun judged(t: Track): Judged {
        val path = pathOf(t) ?: return NONE
        load()
        return memoNow().judged.getOrPut(path) { judge(t, path) }
    }

    /** A song's moods (every one that fits), best first, each with its score (0–1); empty when nothing is known yet. */
    fun scored(t: Track): List<Pair<String, Double>> = judged(t).moods

    /** A song's main mood (the one that fits best), null if not known yet (fast: from what's been read). For anything
     *  that needs one mood a song (shares that add up to 100%, like Wrapped's). */
    fun of(t: Track): String? = scored(t).firstOrNull()?.first

    /** A song's moods: every one that fits, its main mood first. */
    fun all(t: Track): List<String> = scored(t).map { it.first }

    /** How sure the song's moods are (0–1; 0: no mood). */
    fun confidence(t: Track): Double = judged(t).let { if (it.moods.isEmpty()) 0.0 else it.confidence }

    /** The mood you picked for the song in the Tagger, or "" (it's worked out). */
    fun picked(t: Track): String = MoodRules.canonAll(pathOf(t)?.let { p -> load(); synchronized(lock) { known[p] }?.own }.orEmpty().split(";")).joinToString(";")

    /** Whether the song's moods are yours for good (no scan changes them), not only until a scan. */
    fun forGood(t: Track): Boolean = pathOf(t)?.let { p -> load(); synchronized(lock) { known[p] }?.picked?.isNotEmpty() } == true

    /** (blocking) The song's sound (a minute of its middle), heard now if it hasn't been: only the sound, no words read and
     *  nothing asked of the AI or Last.fm. Kept with the song, its moods left as they are. For the sound check. */
    fun soundOrHear(t: Track): SoundFeatures? {
        load()
        val p = pathOf(t) ?: return null
        synchronized(lock) { known[p] }?.sound?.let { return it }
        if (streamWaits(p)) return null
        val m = runCatching { modifiedOf(p) }.getOrNull() ?: return null
        val sound = runCatching { SoundMood.features(AudioTools.moodPcm(soundFrom(p, t), t.duration, SECS, RATE)) }.getOrNull() ?: return null
        synchronized(lock) { val e = known[p] ?: fresh(p, t, m); known[p] = e.copy(sound = sound) }
        if (++heardForCheck % 25 == 0) save()
        // Gentle, as the scan is: a pause between songs, longer while music plays, so playback never stutters
        Thread.sleep(if (Music.paused) 40 else 300)
        return sound
    }
    @Volatile private var heardForCheck = 0
    /** Kept to the file now (after the sound check), and what shows worked out again. */
    fun keepNow() { runCatching { save() }; Music.scope.launch { version++ } }

    /** The song's sound as heard by the mood scan (tempo, loudness…), or null: for autoplay to keep the flow. */
    fun sound(t: Track): SoundFeatures? = pathOf(t)?.let { p -> load(); synchronized(lock) { known[p] }?.sound }

    /** (8.4, the owner's) What the DJ can say about a song's mood: how it sounds (Happy or Sad, by the sound alone, when
     *  plainly one), what its words lean to (Happy, Sad, Romantic…), and what they mean in a few words (the AI
     *  reading's), each "" when not known. */
    fun soundAndWords(t: Track): Triple<String, String, String> = runCatching {
        val e = pathOf(t)?.let { p -> load(); synchronized(lock) { known[p] } } ?: return Triple("", "", "")
        val heard = e.sound?.let { MoodRules.fromSound(it) }
        val sound = heard?.let { h -> val hp = h["Happy"] ?: 0.0; val sd = h["Sad"] ?: 0.0
            when { hp - sd >= 0.15 -> "Happy"; sd - hp >= 0.15 -> "Sad"; else -> "" } }.orEmpty()
        val words = e.lyr.takeIf { it.isNotEmpty() }?.let { LyricsReading.parse(it) }?.takeIf { !it.instrumental }
        Triple(sound, MoodRules.canon(words?.mood.orEmpty()), words?.meaning.orEmpty())
    }.getOrDefault(Triple("", "", ""))

    /** (8.4) What a song's words are about (the words reading's themes: "night", "heartbreak"), none if not read. */
    fun themes(t: Track): List<String> = runCatching {
        pathOf(t)?.let { p -> load(); synchronized(lock) { known[p] }?.lyr }?.takeIf { it.isNotEmpty() }?.let { LyricsReading.parse(it)?.themes }
    }.getOrNull().orEmpty()

    /** (8.4, the owner's) One energy number for a song, 1 (calmest) to 10 (liveliest). The same number everywhere (song
     *  info, energy scenes, the DJ's sets). (9.1.10) Its moods set its part of the scale (yours first: what you picked,
     *  then your mood examples, then the scan's), how fast it moves where on it ([EnergySceneRules.step]). */
    fun energy(t: Track): Int = runCatching { EnergySceneRules.step(sound(t), all(t)) }.getOrDefault(EnergySceneRules.UNKNOWN)

    /** (8.4, the owner's) "Why this mood?": each of the song's moods with what put it there, what the sound is like, and
     *  its energy. Empty when it has no mood yet. */
    fun why(t: Track): List<String> {
        val path = pathOf(t) ?: return emptyList()
        load()
        val e = synchronized(lock) { known[path] } ?: return emptyList()
        val shown = all(t)
        if (shown.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        when {
            e.picked.isNotEmpty() -> out += "You picked these: no scan or rescan ever changes them."
            e.soft.isNotEmpty() -> out += "You picked these. A rescan may change them."
            e.kept.isNotEmpty() && MoodMatch.takes -> out += "From your ${MoodMatch.mainName} (Moods match, Settings › Remote & sync)."
            e.inFile.isNotEmpty() && e.inFile != e.wrote -> out += "From the MOOD tag in the file (set by your other device, another app or by hand)."
            e.kept.isNotEmpty() && !e.heard -> out += "From a backup, until the song is heard here."
            else -> {
                val nudge = synchronized(lock) { bias[path] }.orEmpty()
                out += MoodWhyRules.lines(shown, worked(t, e, nudge).why)
                if (nudge.isNotEmpty()) out += "Your fixes to songs that sound like it nudge it a little."
            }
        }
        e.sound?.let { out += "The sound: " + MoodWhyRules.soundWords(it) + (if (e.full) " (the whole song heard)" else " (a minute of it heard)") }
        if (e.bpmHeard > 0) out += "The tempo is Tidal's (${Math.round(e.tidalBpm)} BPM): the app measured ${Math.round(e.bpmHeard)}, twice or half of it"
        LyricsReading.parse(e.lyr)?.let { r ->
            out += if (r.instrumental) "The words: none (an instrumental)" else "The words: read" + (if (r.by == "ai") " by the AI" else "") +
                (if (r.meaning.isNotEmpty()) ": " + r.meaning else "") + (if (r.themes.isNotEmpty()) " (" + r.themes.joinToString(", ") + ")" else "")
        }
        out += MoodWhyRules.energy(energy(t))
        return out
    }

    /** (8.4.4) What the app measured of a song, for Claude to tune the scan from (Mood examples › Copy for Claude): its
     *  entry (sound, the words' reading, Last.fm's tags…), genre, its artist's tags, and the moods worked out now with
     *  their scores. Never where the file is. null: not read yet. */
    fun trainingJson(t: Track): JsonObject? {
        val path = pathOf(t) ?: return null
        load()
        val e = synchronized(lock) { known[path] } ?: return null
        val m = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
        m["entry"] = JSON.encodeToJsonElement(MoodEntry.serializer(), e)
        m["genre"] = JsonPrimitive(runCatching { Music.genreOf(t) }.getOrDefault(""))
        m["artistTags"] = JsonObject(synchronized(lock) { artists[lead(t.artist)] }.orEmpty().mapValues { JsonPrimitive(it.value) })
        m["now"] = JsonObject(scored(t).associate { (k, v) -> k to JsonPrimitive(Math.round(v * 1000) / 1000.0) })
        m["soundtrack"] = JsonPrimitive(MoodRules.soundtrackAlbum(t.album) || Soundtracks.songIs(t))
        return JsonObject(m)
    }

    /** Your songs with that mood (their main mood or one of the others that fit): the ones it fits best first. */
    fun songs(mood: String): List<Track> {
        val m = memoNow()
        val idx = m.index ?: run {
            val by = HashMap<String, MutableList<Pair<Track, Double>>>()
            // (9.0.5: each once, as a sync counts them: a song listed twice, a file and its stream say, counted twice here)
            for (t in runCatching { moodSongs().distinctBy { pathOf(it) ?: it.id } }.getOrDefault(emptyList())) {
                // The songs it fits best first; a song whose main mood it is a little ahead of one that only also fits.
                scored(t).forEachIndexed { i, (name, fit) -> by.getOrPut(name) { ArrayList() } += t to (if (i == 0) fit + 0.15 else fit) }
            }
            by.mapValues { (_, l) -> l.sortedByDescending { it.second }.map { it.first } }.also { m.index = it }
        }
        return idx[mood].orEmpty()
    }

    // ---- Check these: songs whose moods may well be wrong ----

    /** Bumped when you say a song looks right (the Check these list changes, the moods don't). */
    var checked by mutableStateOf(0)
        private set

    /** Your songs whose moods are worth a look (their sound and words disagree, or they're unsure), not settled (yours,
     *  the file's) and not said to look right: the most doubtful first. */
    fun checkThese(): List<Pair<Track, Judged>> {
        load()
        val fine = synchronized(lock) { HashSet(ok) }
        val seen = HashSet<String>()
        val out = ArrayList<Pair<Track, Judged>>()
        for (t in runCatching { moodSongs() }.getOrDefault(emptyList())) {
            val p = pathOf(t) ?: continue
            if (p in fine || !seen.add(p)) continue
            val j = judged(t)
            if (j.doubt) out += t to j
        }
        // (8.4) The plainest clashes with the sound first, then the sound and words disagreeing, then the unsure ones
        return out.sortedWith(compareByDescending<Pair<Track, Judged>> { it.second.clash }.thenByDescending { it.second.conflict }
            .thenBy { it.second.confidence })
    }

    /** "Looks right": the song leaves Check these for good (its moods stay worked out as they are). */
    fun looksRight(t: Track) {
        val p = pathOf(t) ?: return
        load()
        synchronized(lock) { ok += p }
        checked++
        Music.bg({ save(); Unit })
    }

    /** (8.4.4, the owner's) "Let the app choose all of them": every song in Check these keeps the moods the app gave it
     *  and leaves the list, as if each was said to look right (one save). */
    fun looksRightAll(ts: List<Track>) {
        load()
        val ps = ts.mapNotNull { pathOf(it) }
        if (ps.isEmpty()) return
        synchronized(lock) { ok.addAll(ps) }
        checked++
        Music.bg({ save(); Unit })
    }

    private const val APP_CHOOSES_KEY = "moods_app_chooses"

    /** (8.4.4, the owner's) Let the app choose: the app's own moods stand for the songs it isn't sure about, and Check
     *  these isn't shown (the songs a later scan adds to it too). Off again, Check these comes back with what's left. */
    val appChooses: Boolean get() { checked; return Prefs.on(APP_CHOOSES_KEY) }
    fun setAppChooses(on: Boolean) { Prefs.set(APP_CHOOSES_KEY, on); checked++ }

    /** Why a song is in Check these, in a few words. */
    fun doubtWhy(j: Judged): String = when {
        j.clashWhy.isNotEmpty() -> j.clashWhy
        j.conflict >= 0.5 -> "its sound and its words disagree"
        else -> "not much to go on yet"
    }

    // ---- learning from your fixes ----

    /** (blocking) Learns from the moods you set in the Tagger (see [MoodLearn]): each song you set nudges the few songs
     *  that sound most like it, and its artist's other songs, a little toward what you chose. Worked out again from all
     *  your fixes each time, so taking a fix off takes its nudges off too. */
    private fun learn() {
        load()
        val songs = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
        val snap = synchronized(lock) { HashMap(known) }
        val fixes = songs.mapNotNull { (p, t) ->
            val e = snap[p]?.takeIf { it.picked.isNotEmpty() } ?: return@mapNotNull null
            val worked = runCatching { worked(t, e, emptyMap()).moods.map { it.first } }.getOrDefault(emptyList())
            MoodLearn.fix(LearnSong(p, lead(t.artist), e.sound), MoodRules.canonAll(e.picked.split(';')), worked)
        }
        val got = if (fixes.isEmpty()) emptyMap() else MoodLearn.biases(songs.map { (p, t) -> LearnSong(p, lead(t.artist), snap[p]?.sound) }, fixes)
        synchronized(lock) { bias.clear(); bias.putAll(got) }
    }

    /** How far the scans have got: songs with a mood that's read (heard, or yours, or in the file, or from a backup),
     *  songs heard whole (Full scan), and how many songs there are; songs whose file has a MOOD tag; songs whose files
     *  haven't been looked at yet; songs whose words have been read (and of them, in the file), and songs with no words
     *  found (instrumentals count as read); and songs whose words were read on
     *  this device (not by the AI). */
    data class Counts(val done: Int, val full: Int, val total: Int, val inFiles: Int = 0, val unlooked: Int = 0,
                      val words: Int = 0, val wordsInFiles: Int = 0, val noWords: Int = 0,
                      val wordsOnDevice: Int = 0,
                      /** (9.1.3) read, and kept in the app, but not in their files yet (streams, which have none, left out) */
                      val wordsToWrite: Int = 0)

    fun counts(): Counts {
        load()
        val paths = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNullTo(HashSet()) { pathOf(it) }
        return synchronized(lock) {
            Counts(paths.count { p -> known[p]?.let { it.heard || it.confirmed.isNotEmpty() || it.kept.isNotEmpty() || (it.inFile.isNotEmpty() && !it.wiped) } == true },
                // Heard whole: only the songs Full scan really heard (a mood in the file isn't counted as heard any more)
                paths.count { known[it]?.full == true }, paths.size,
                paths.count { known[it]?.let { e -> e.inFile.isNotEmpty() && !e.wiped } == true },
                paths.count { known[it]?.looked != true },
                paths.count { known[it]?.lyr?.isNotEmpty() == true },
                paths.count { known[it]?.lyrInFile == true },
                paths.count { known[it]?.let { e -> e.lyr.isEmpty() && e.lyrTried > 0 } == true },
                paths.count { known[it]?.lyr?.let { l -> LyricsReading.parse(l)?.let { r -> !r.instrumental && r.by != "ai" } } == true },
                paths.count { p -> !isStream(p) && known[p]?.let { e -> e.lyr.isNotEmpty() && !e.lyrInFile } == true })
        }
    }

    /** (8.4.29, the owner's) The songs whose sound isn't heard whole or whose words aren't read, each with why, in plain
     *  words (Why not all songs?): (song, "Sound" or "Words", why). Blocking. */
    fun notDone(): List<Triple<Track, String, String>> {
        load()
        val out = ArrayList<Triple<Track, String, String>>()
        val seen = HashSet<String>()
        fun day(sec: Long) = if (sec <= 0) "" else java.time.Instant.ofEpochSecond(sec).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        for (t in runCatching { moodSongs() }.getOrDefault(emptyList())) {
            val p = pathOf(t) ?: continue
            if (!seen.add(p)) continue
            val e = synchronized(lock) { known[p] }
            val example = e?.own.isNullOrEmpty() && runCatching { MoodExamples.moodsOf(t) }.getOrNull() != null
            // Why Scan moods leaves it as it is (the same for its sound and its words)
            val left = when {
                e?.picked?.isNotEmpty() == true -> "you gave it its moods yourself (Tagger, kept for good), so Scan moods leaves it as it is"
                example -> "it's a mood example, so it has the moods you said and needs no scan"
                MoodMatch.takes && e?.kept?.isNotEmpty() == true -> "it follows the moods your main device gave it (Moods match)"
                settled(e) -> "its file already holds moods put there elsewhere (your other device, another app or by hand), so Scan moods doesn't change them"
                else -> null
            }
            if (e == null || e.full != true) {
                val why = left ?: when {
                    e == null -> "not looked at yet: the next Scan moods hears it"
                    streamWaits(p) -> "a streamed song: on the phone it waits for Wi-Fi (or turn on Scan streamed songs on mobile data)"
                    soundWaits(e) -> "it couldn't be heard on ${day(e.noSound)}" + (if (e.noSoundWhy.isNotEmpty()) " (${e.noSoundWhy})" else "") + ": tried again a week later"
                    heardHere(e) -> "heard before 8.4, a minute from its middle rather than whole: Scan moods never hears a song twice (Settings › Reset mood and lyrics scans hears it whole)"
                    e.noSound > 0 -> "it couldn't be heard on ${day(e.noSound)}" + (if (e.noSoundWhy.isNotEmpty()) " (${e.noSoundWhy})" else "") + ": the next Scan moods tries again"
                    else -> "waiting for Scan moods"
                }
                out += Triple(t, "Sound", why)
            }
            if (e == null || e.lyr.isEmpty()) {
                val why = left ?: when {
                    e == null -> "not looked at yet: the next Scan moods reads its words"
                    e.lyrTried > 0 -> "no lyrics were found for it" + (day(e.lyrTried.toLong()).let { if (it.isNotEmpty() && e.lyrTried > 1e9) " (looked on $it)" else "" }) +
                        ": an instrumental, or lyrics nowhere online. Put lyrics in its file (Lyrics tab) and they're read"
                    streamWaits(p) -> "a streamed song: on the phone it waits for Wi-Fi"
                    else -> "waiting for Scan moods"
                }
                out += Triple(t, "Words", why)
            }
        }
        return out
    }

    /** Where a song's mood came from, in a few words ("in the file", "sound + words", "you"…); "" when it has none. */
    fun sources(t: Track): String {
        val path = pathOf(t) ?: return ""
        load()
        val e = synchronized(lock) { known[path] }
        val words = e?.lyr?.let { LyricsReading.parse(it) }?.takeIf { !it.instrumental && it.mood.isNotEmpty() }
        return when {
            e == null -> if (scored(t).isNotEmpty()) "genre" else ""
            e.picked.isNotEmpty() -> "you (for good)"
            e.soft.isNotEmpty() -> "you (until a rescan)"
            e.inFile.isNotEmpty() && e.inFile != e.wrote -> "the file's MOOD tag"
            e.kept.isNotEmpty() && !e.heard -> "a backup"
            else -> listOfNotNull(
                (if (e.full) "whole song's sound" else "sound").takeIf { e.sound != null },
                (if (words?.by == "ai") "words (AI)" else "words").takeIf { words != null },
                "Last.fm tags".takeIf { e.tags.isNotEmpty() },
            ).joinToString(" + ").ifEmpty { if (scored(t).isNotEmpty()) "genre" else "" }
        }
    }

    /** Words in a request ("something chill", "sad songs") and the mood they mean. */
    private val WORDS = mapOf(
        "chill" to "Calm", "chilled" to "Calm", "chillout" to "Calm", "relax" to "Calm", "relaxing" to "Calm", "lofi" to "Calm",
        "happy" to "Happy", "upbeat" to "Happy", "cheerful" to "Happy", "sunny" to "Happy", "feelgood" to "Happy",
        "sad" to "Sad", "melancholy" to "Sad", "melancholic" to "Sad", "heartbreak" to "Sad", "crying" to "Sad",
        "energetic" to "Energetic", "energy" to "Energetic", "workout" to "Energetic", "gym" to "Energetic", "running" to "Energetic",
        "party" to "Energetic", "dance" to "Energetic", "dancing" to "Energetic", "hype" to "Energetic", "pumped" to "Energetic", "bangers" to "Energetic",
        "romantic" to "Romantic", "love" to "Romantic", "date" to "Romantic", "sexy" to "Romantic",
        "friendship" to "Friendship", "friends" to "Friendship", "friend" to "Friendship", "buddies" to "Friendship", "homies" to "Friendship",
        "angry" to "Energetic", "aggressive" to "Energetic", "intense" to "Sad", "rage" to "Energetic", "heavy" to "Sad",
        "dark" to "Sad", "moody" to "Sad", "heartbreak" to "Sad", "heartbroken" to "Sad", "calm" to "Calm", "mellow" to "Calm", "peaceful" to "Calm", "sleep" to "Calm",
        "quiet" to "Calm", "soft" to "Calm", "focus" to "Focus", "study" to "Focus", "studying" to "Focus", "concentrate" to "Focus",
        "workout" to "Focus", "gym" to "Focus", "motivation" to "Focus", "motivating" to "Focus", "motivational" to "Focus",
        "inspiring" to "Focus", "inspirational" to "Focus", "training" to "Focus",
        "dreamy" to "Dreamy", "ethereal" to "Dreamy", "spacey" to "Dreamy",
    ) + MoodRules.ALL.associate { it.lowercase() to it }

    /** The mood a request asks for ("something chill": Chill), or null. */
    fun fromWords(text: String): String? =
        Regex("[\\p{L}]+").findAll(text.lowercase()).firstNotNullOfOrNull { WORDS[it.value] }

    /** How a mood reads in a sentence: "a chill mood", "a focused mood". */
    fun adjective(mood: String): String = when (mood) { "Focus" -> "fired-up"; "Friendship" -> "friendship"; else -> mood.lowercase() }   // (8.4: Focus is workout music)

    // ---- reading songs' moods in the background ----

    /** After a scan of your folders (or a sync): moods already in the files noticed, and moods from a restored backup
     *  given to the songs that have turned up. No scan starts by itself: Scan moods, Full scan and Read moods from
     *  lyrics only run when you tap them. */
    fun auto() {
        lookFiles()   // moods already in the files (written on the PC, say) noticed straight away, with no scan
        wipeLeft()    // (8.4.4) files Remove all moods couldn't change before (playing then): taken out now
        if (!restoreFile.isFile) return
        Thread({
            runCatching { applyRestored() }.onFailure { Crashes.caught(it) }
        }, "moods-restore").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** Rescan moods: 0 none; 1 hearing every song again; 2 then reading every song's words again; afterwards the
     *  moods go into the files (when writing moods into files is on). */
    @Volatile private var rescanStage = 0

    /** Rescan moods (the Moods tab, only for when moods are lost or spoilt): everything the scans worked out is
     *  forgotten and every song is heard again and its words read again (by the AI when it's on, else on the device),
     *  then the new moods replace the ones the last scan put into the files. Moods you picked yourself (Tagger) stay. */
    fun rescan() {
        if (running || wordsRunning || writing) { Music.toast("Wait for the scan that's running to finish first"); return }
        Music.bg({
            load()
            synchronized(lock) {
                for ((p, e) in known.entries.toList()) known[p] = MoodEntry(mtime = e.mtime, looked = e.looked, tags = e.tags, fm = e.fm,
                    picked = e.picked, len = e.len,
                    // What's in the file now is treated as the app's own (the last scan's), so it's replaced, not kept
                    inFile = e.inFile, wrote = if (e.picked.isEmpty()) e.inFile else e.wrote)
                ok.clear()
            }
            restoreFile.delete()
            Prefs.set(RESCAN_PENDING_KEY, true)
            save()
        }) { _, _ ->
            version++
            rescanStage = 1
            start(auto = false, full = false)
            if (!running) { rescanStage = 2; readWords() }   // nothing to hear (no songs): straight to the words
        }
    }

    /** Reset the mood and lyrics scans (Settings): everything the scans found (each song's sound, Last.fm's tags, its words'
     *  reading, the songs said to look right, a backup's moods waiting) is forgotten, without scanning, so the scans can
     *  be done again from the start. The moods the scans wrote into the files are treated as the app's own, so the next
     *  scan hears those songs too and replaces them. Moods you picked yourself (Tagger) and what your fixes taught stay. */
    fun resetAll(keepScans: Boolean, done: (Int) -> Unit) = reset(if (keepScans) RESET_MOODS else RESET_ALL, done)

    /** What a reset forgets: the moods only (worked out again from what was heard and read), the sound scan (every
     *  song heard again; the lyrics readings kept), or everything. */
    const val RESET_MOODS = 0; const val RESET_SOUND = 1; const val RESET_ALL = 2

    fun reset(what: Int, done: (Int) -> Unit) {
        val keepScans = what == RESET_MOODS
        if (running || wordsRunning || writing) { Music.toast("Wait for the scan that's running to finish first"); return }
        Music.bg({
            keepBefore(if (what == RESET_SOUND) "Reset the sound scan" else if (keepScans) "Reset moods" else "Reset mood scans")
            load()
            val n = synchronized(lock) {
                for ((p, e) in known.entries.toList()) known[p] = if (keepScans)
                    // Keep what was heard and read (the sound, Last.fm's tags, the words' reading); forget only the moods
                    // that came from elsewhere (a sync, a backup, the files) so each song's moods are worked out afresh
                    e.copy(kept = emptyList(), keptSure = 0.0, soft = "", main = false, wrote = if (e.picked.isEmpty()) e.inFile else e.wrote)
                // The sound scan only: every song to be heard again, its words' reading kept
                else if (what == RESET_SOUND) e.copy(sound = null, heard = false, full = false, kept = emptyList(), keptSure = 0.0, soft = "", main = false,
                    wrote = if (e.picked.isEmpty()) e.inFile else e.wrote)
                else MoodEntry(mtime = e.mtime, looked = e.looked, picked = e.picked, len = e.len,
                    inFile = e.inFile, wrote = if (e.picked.isEmpty()) e.inFile else e.wrote, lyrTried = 0.0, song = e.song)
                if (!keepScans) { artists.clear(); ok.clear() }
                known.size
            }
            restoreFile.delete()
            if (!keepScans) { Prefs.set(FULL_DONE_KEY, false); Prefs.set(RESCAN_PENDING_KEY, true) }
            save()
            n
        }) { n, _ ->
            version++; done(n ?: 0)
            // Kept scans: every file gets its moods worked out afresh written in, straight away
            if (keepScans && writeOn()) writeFiles() else recount()
        }
    }

    /** Clear the moods you picked yourself (Settings): every song's moods worked out from its own clues again, and what
     *  your fixes taught forgotten. Only the app's record changes here; a file's MOOD tag is rewritten by the next
     *  writing of moods (only that tag: nothing else in the file is touched). How many songs had moods of yours. */
    fun clearPicked(done: (Int) -> Unit) {
        if (running || wordsRunning || writing) { Music.toast("Wait for the scan that's running to finish first"); return }
        Music.bg({
            keepBefore("Clear your own moods")
            load()
            val n = synchronized(lock) {
                var c = 0
                for ((p, e) in known.entries.toList()) if (e.own.isNotEmpty()) {
                    // What's in the file now (yours) is treated as the app's own, so it's replaced, not kept
                    known[p] = e.copy(picked = "", soft = "", wrote = e.inFile); c++
                }
                bias.clear()
                c
            }
            save(); n
        }) { n, _ -> version++; recount(); done(n ?: 0) }
    }

    /** While taking every mood off (removeAll): files done so far and how many. */
    var removing by mutableStateOf<Pair<Int, Int>?>(null)
        private set

    private const val WIPE_LEFT_KEY = "moods_wipe_left_844"   // files Remove all moods couldn't change yet, one a line

    /** (blocking, 8.4.4) The MOOD and MOOD_LYRICS tags taken out of a file every way there is, until none is left in it:
     *  the usual writer, then blanked in place where they are (every other byte kept: [MoodWipe]), then the tag library.
     *  The file is read again after each. Whether none is left, and what stood in the way if one is. */
    private fun takeOut(p: String, names: Set<String>, force: Boolean = false): Pair<Boolean, String?> {
        fun left() = runCatching { Music.ctx.openIn(p)?.buffered()?.use { MoodTag.readTags(it, names) } }.getOrNull().orEmpty()
        var err: String? = null
        var raw = left()
        if (raw.isEmpty() && !force) return true to null
        if (!raw[MoodTag.MOOD].isNullOrBlank() || force) runCatching { writeMoodTo(p, "") }.onFailure { err = it.message }
        if (!raw[MoodTag.MOOD_LYRICS].isNullOrBlank()) runCatching { writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to "")) }.onFailure { err = it.message }
        raw = left(); if (raw.isEmpty()) return true to null
        // On the phone a song's address isn't its file's path: its real file is found and changed directly
        runCatching {
            FileTags.pathOf(p)?.let { File(it) }?.takeIf { it.isFile && it.canWrite() }?.let { f -> SafeWrite.alone(p) { MoodWipe.wipe(f, names) } }
        }.onFailure { err = it.message }
        raw = left(); if (raw.isEmpty()) return true to null
        if (!raw[MoodTag.MOOD].isNullOrBlank()) runCatching { fileTagsTo(p, mapOf("mood" to "")) }.onFailure { err = it.message }
        return left().isEmpty() to err
    }

    @Volatile private var wiping = false
    /** (8.4.4) The files Remove all moods couldn't change (the song playing then, or the one next; one the app may not
     *  change yet) tried again: at every start, and every half minute while one is playing. A song scanned again since
     *  (its new moods are wanted) is left alone. */
    fun wipeLeft() {
        if (wiping || Prefs.text(WIPE_LEFT_KEY).isBlank()) return
        wiping = true
        Music.scope.launch {
            try {
                for (round in 0..360) {
                    // Waited on only while a song of them is playing (one the app may not change waits for the next start)
                    val busy = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { wipeRound() }.getOrDefault(false) }
                    version++
                    if (!busy) break
                    kotlinx.coroutines.delay(30_000)
                }
            } finally { wiping = false }
        }
    }

    /** (blocking) One go at [wipeLeft]'s files; whether one of them is still playing. */
    private fun wipeRound(): Boolean {
        load()
        val names = setOf(MoodTag.MOOD, MoodTag.MOOD_LYRICS)
        val todo = Prefs.text(WIPE_LEFT_KEY).split('\n').filter { it.isNotBlank() }
        val still = ArrayList<String>(); var busy = false
        for (p in todo) {
            val e = synchronized(lock) { known[p] }
            // scanned again since (or forgotten): its moods now are wanted, left alone
            if (e == null || !e.wiped || e.heard) continue
            if (running || writing || Music.inUse(p)) { still += p; busy = true; continue }
            val (gone, _) = runCatching { takeOut(p, names) }.getOrDefault(false to null)
            if (gone) synchronized(lock) {
                val mt = runCatching { modifiedOf(p) }.getOrNull() ?: e.mtime
                known[p] = MoodEntry(mtime = mt, len = e.len, looked = true)
            } else still += p
        }
        if (still.size != todo.size) save()
        Prefs.setText(WIPE_LEFT_KEY, still.joinToString("\n"))
        return busy
    }

    /** Remove all moods (Settings), for a completely fresh start: every song's MOOD tag and its words' reading
     *  (MOOD_LYRICS) taken out of its file (only those two tags: artist, album, title and every other tag stay exactly as
     *  they are), and everything the app knew of moods forgotten, the ones you picked and what your fixes taught too.
     *  Then Full scan and Read moods from lyrics decide every mood again from the sound and the words alone. done: files
     *  changed, files the app may not change (left as they are). */
    /** (8.4.27, the owner's) What Remove all moods takes away: only what the scans found (the moods you chose and your
     *  examples stay), that and the moods you chose (your examples stay), or every mood, your examples too. */
    const val REMOVE_SCANNED = 0
    const val REMOVE_WITH_MINE = 1
    const val REMOVE_EVERYTHING = 2

    fun removeAll(mode: Int = REMOVE_WITH_MINE, done: (Int, Int, Int) -> Unit) {
        if (running || wordsRunning || writing || removing != null) { Music.toast("Wait for the scan that's running to finish first"); return }
        removing = 0 to 0
        if (mode == REMOVE_EVERYTHING) MoodExamples.removeAllOwn()   // (8.4.27) your examples too
        Music.bg({
            load()
            val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
            val songs = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
            // (8.4.27) the songs whose moods stay, in the app and in their files: yours (unless those go too), and your
            // mood examples' (unless everything goes)
            val keep = if (mode == REMOVE_EVERYTHING) emptySet() else songs.filter { (p, t) ->
                (mode == REMOVE_SCANNED && synchronized(lock) { known[p] }?.own?.isNotEmpty() == true) ||
                    runCatching { MoodExamples.moodsOf(t) }.getOrNull() != null
            }.mapTo(HashSet()) { it.first }
            val paths = songs.map { it.first }.filter { it !in keep }
            // (8.4.27, the owner's) The moods you gave songs yourself that go now are kept, to put back with Restore
            if (mode != REMOVE_SCANNED) runCatching {
                val mine = synchronized(lock) { known.entries.filter { (p, e) -> p !in keep && e.own.isNotEmpty() }.map { it.key to it.value } }
                    .map { (p, e) -> MineBackupRules.Mine(e.song.ifEmpty { songs.firstOrNull { it.first == p }?.second?.let { StreamLibraryRules.key(it) }.orEmpty() },
                        if (isStream(p) && '\u0001' !in p) "" else p, e.picked, e.soft) }
                if (mine.isNotEmpty()) {
                    Prefs.setText(MineBackupRules.PREF, MineBackupRules.keep(Prefs.text(MineBackupRules.PREF), mine))
                    Prefs.setText(MoodExamples.REMOVED_AT, (System.currentTimeMillis() / 1000).toString())
                    Music.scope.launch { MoodExamples.touched() }
                }
            }.onFailure { Crashes.caught(it) }
            var changed = 0; var left = 0; var stuck = 0
            val names = setOf(MoodTag.MOOD, MoodTag.MOOD_LYRICS)
            // As the file has them (any MOOD tag, ours or another app's), read the way the Moods tab counts them
            fun inFile(p: String) = runCatching { Music.ctx.openIn(p)?.buffered()?.use { MoodTag.readTags(it, names) } }.getOrNull().orEmpty()
            val why = LinkedHashMap<String, String>()   // a few of the files that kept a mood, and why
            // (8.4.3) Files that still hold a mood (ones this device may not change: on the phone, files in your folders
            // without All files access; the playing song; a tag that couldn't be blanked), by the mood in them. Their mood
            // is forgotten all the same: before, the app read it straight back out of the file, and the moods returned.
            val stays = HashMap<String, String>()
            fun moodIn(p: String) = MoodTag.pickAll(inFile(p)[MoodTag.MOOD])
            val later = ArrayList<String>()   // (8.4.4) playing, or next: taken out once it isn't ([wipeLeft])
            for ((i, p) in paths.withIndex()) {
                if (i % 20 == 0) Music.scope.launch { removing = i to paths.size }
                val raw = inFile(p)
                val seen = synchronized(lock) { known[p] }?.let { it.inFile.isNotEmpty() || it.picked.isNotEmpty() } == true
                if (raw.isEmpty() && !seen) continue
                // (8.4.4) The song playing (or next) isn't changed under the player: set aside now, taken out after
                if (p == playing || Music.inUse(p)) {
                    left++; later += p
                    stays[p] = moodIn(p)
                    continue
                }
                // Every way there is, each checked by reading the file again (only the MOOD and MOOD_LYRICS tags change,
                // never the album, the artist or any other tag)
                val (gone, err) = takeOut(p, names, force = seen)
                if (gone) { changed++; continue }
                stuck++; later += p
                stays[p] = moodIn(p)
                if (why.size < 8) why[p.substringAfterLast('/').substringAfterLast('\\')] = err ?: FileTags.whyNot(p).ifEmpty { "its tag couldn't be changed" }
            }
            Prefs.setText(WIPE_LEFT_KEY, later.joinToString("\n"))
            if (why.isNotEmpty()) Crashes.note("Remove all moods: %,d files kept a mood, e.g. ".format(stuck) +
                why.entries.joinToString("; ") { "${it.key} (${it.value})" })
            // Moods from your other device aren't taken until this one has heard its songs again (a sync before the
            // new scans would put the old moods back), see [restoreLater]
            Prefs.set(CLEARED_KEY, true)
            synchronized(lock) {
                for ((p, e) in known.entries.toList()) {
                    if (p in keep) continue   // (8.4.27) yours, or an example's: as it was
                    val mt = runCatching { modifiedOf(p) }.getOrNull() ?: e.mtime
                    // Blank: not heard, no words read, nothing in the file (read again when it's looked at next). A file
                    // that kept its mood: looked at now, its mood counted as the app's own and set aside (wiped), so
                    // it's neither shown nor kept: the next Scan moods hears the song and gives it new moods.
                    known[p] = stays[p]?.let { m -> MoodEntry(mtime = mt, len = e.len, looked = true, inFile = m, wrote = m, wiped = true, song = e.song) }
                        ?: MoodEntry(mtime = mt, len = e.len, song = e.song)
                }
                // (8.4.4) and a file that kept one but wasn't known here yet
                for ((p, m) in stays) if (p !in known) {
                    val mt = runCatching { modifiedOf(p) }.getOrNull() ?: 0L
                    known[p] = MoodEntry(mtime = mt, looked = true, inFile = m, wrote = m, wiped = true)
                }
                artists.clear(); ok.retainAll(keep); bias.clear()
            }
            restoreFile.delete()
            Prefs.set(FULL_DONE_KEY, false)
            save()
            Triple(changed, left, stuck)
        }) { r, _ ->
            removing = null; version++; recount()
            wipeLeft()
            val (changed, left, stuck) = r ?: Triple(0, 0, 0)
            done(changed, left, stuck)
        }
    }

    /** Scan moods (the Moods tab): a minute from the middle of every song not read yet, now. */
    fun find() = scan()

    /** Scan moods (the Moods tab), the one scan: each song not scanned yet is heard whole (its sound) and its words are
     *  read (by the AI when it's on, else on this device), and only once both are done are its moods (and the words'
     *  reading) written into its file, so the sound always has its say. A song scanned once is never scanned again
     *  (Settings › Reset mood and lyrics scans starts over); one whose moods aren't in its file yet (the playing song,
     *  moods from your other device) just has them written. Moods you picked yourself (Tagger) are left as they are.
     *  Stopped, it carries on from the song it stopped at. Nothing writes moods into the files but this scan. */
    fun scan() {
        if (running || wordsRunning || writing || removing != null) return
        val list = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
        if (list.isEmpty()) return
        running = true; stopAsked = false
        reading = 0 to list.size; readingFull = true; readingNow = ""; readingLeft = null
        Thread({
            var finished = false
            var wrote = 0
            try { adopt(); val r = scanWork(list); finished = r.first; wrote = r.second } catch (e: Throwable) { Crashes.caught(e) }
            finally {
                running = false
                runCatching { if (synchronized(lock) { known.values.any { it.picked.isNotEmpty() } }) learn() }.onFailure { Crashes.caught(it) }
                save()
                if (finished) { Prefs.set(FULL_DONE_KEY, true); Prefs.set(CLEARED_KEY, false); checkRescanned() }
                Music.scope.launch {
                    reading = null; readingNow = ""; readingLeft = null; version++
                    Music.toast((if (finished) "Mood scan done" else "Mood scan stopped: Scan moods carries on from there") +
                        (if (wrote > 0) " (moods written into %,d file%s)".format(wrote, if (wrote != 1) "s" else "") else "") +
                        lastNotHeard.let { n -> if (n > 0) ". %,d song%s couldn't be heard: tried again in a week (Settings › Problems says which)".format(n, if (n != 1) "s" else "") else "" })
                }
            }
        }, "moods-scan").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** Whether a song's words still need reading: none read and none looked for lately, or read by an older word reader. */
    private fun wordsNeeded(e: MoodEntry): Boolean {
        val r = LyricsReading.parse(e.lyr)
        // (8.4.13, the owner's) A song is read once: an AI reading is never read again by itself (that costs money; an
        // older one stays until you reset), and words looked for and not found aren't looked for again until the file
        // changes (lyrics put in it: see [fresh]). Scan moods does only the songs that really need it, never the library again.
        // (8.4.22, the owner's: "If I hit scan, it only scans new songs. It should never rescan every single one again.
        // Never.") a song with a reading is never read again by Scan moods, an older reader's included (a new reader
        // version had every song's words read again): only Settings › Reset mood and lyrics scans does that now
        if (r != null) return false
        return e.lyr.isEmpty() && e.lyrTried <= 0
    }

    /** Scanned: heard whole and its words read (or looked for), or its moods are settled in its file. */
    private fun scanned(e: MoodEntry?): Boolean = e != null && ((heardHere(e) && !wordsNeeded(e)) || settled(e))
    /** (8.4.22, the owner's) Heard here once, whichever way (a minute of it before 8.4, or whole): Scan moods never hears
     *  it again. (It used to hear again every song heard before 8.4, which was most of a library.) */
    private fun heardHere(e: MoodEntry): Boolean = e.heard && e.sound != null
    /** (8.4.28) A song that couldn't be heard in the last week: skipped until then. */
    private fun soundWaits(e: MoodEntry?): Boolean = e != null && !heardHere(e) && e.noSound > 0 &&
        System.currentTimeMillis() / 1000 - e.noSound < 7 * 24 * 3600L

    /** A song whose file already holds moods this device didn't put there (written on your other device, by another
     *  app, or by hand, then copied over) has its moods: it isn't counted as waiting for Scan moods, the scan doesn't
     *  hear it, read its words or write over them. A reset (Settings › Reset mood and lyrics scans, Rescan) makes the
     *  file's moods the app's own (wrote = inFile), so the songs are scanned again then. */
    internal fun settled(e: MoodEntry?): Boolean = e != null && MoodRules.settledInFile(e.picked, e.inFile, e.wrote)

    /** The moods to go into a song's file now: yours, else every mood worked out (main first), "" none. */
    /** Worked out fresh from what's known now, never from the remembered answers: those can be from before the song
     *  was scanned (when it had no moods), and the scan then wrote nothing into its file (the words' reading went in,
     *  the moods didn't). */
    private fun moodsFor(t: Track, e: MoodEntry): String =
        e.own.ifEmpty { (pathOf(t)?.let { judge(t, it) } ?: NONE).moods.take(MoodRules.MOST_TAGGED).joinToString(";") { it.first } }

    /** (blocking) Tags match: the moods the app has for this song ("Happy;Sad"; "" none): yours, else what's in its
     *  file, else what was worked out. */
    fun moodText(t: Track): String? = runCatching {
        load()
        val p = pathOf(t) ?: return@runCatching null
        val e = synchronized(lock) { known[p] } ?: return@runCatching null
        e.own.ifEmpty { e.inFile.takeUnless { e.wiped }.orEmpty().ifEmpty { e.kept.take(MoodRules.MOST_TAGGED).joinToString(";") } }
    }.getOrNull()

    /** (blocking) Tags match: this song's moods made exactly the main device's (any others here taken off; none there:
     *  none here), kept as settled so no scan here changes them. Call after its file's MOOD was written. */
    fun takeExact(t: Track, moods: List<String>) {
        load()
        val p = pathOf(t) ?: return
        val j = moods.joinToString(";")
        val m = runCatching { modifiedOf(p) }.getOrNull()
        synchronized(lock) {
            val e = known[p] ?: MoodEntry()
            known[p] = if (moods.isEmpty())   // no moods: nothing heard or read for it here, so none is worked out
                MoodEntry(mtime = m ?: e.mtime, heard = true, looked = true, len = e.len, rules = RULES_NOW)
            // (8.4.2) kept as the main device's, not as picked here: picked would freeze them (the rules, a reset and Moods
            // match all leave your picks alone), and nearly every song on the PC was frozen with 8.3's moods that way
            else e.copy(picked = "", soft = "", kept = moods, keptSure = 1.0, heard = true, inFile = j, wrote = j, mtime = m ?: e.mtime, looked = true,
                rules = RULES_NOW)   // (the main device's moods: the notice to rescan goes with them)
        }
        checkRescanned()
        save()
        Music.scope.launch { version++ }
    }


    /** Songs scanned whose moods aren't in their files yet (that the app may write): Scan moods writes them. */
    fun toWrite(): Int = runCatching {
        load()
        moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }.count { (p, t) ->
            val e = synchronized(lock) { known[p] } ?: return@count false
            e.picked.isEmpty() && scanned(e) && canWrite(p) && MoodRules.shouldWrite(MoodMatch.takes, e.kept.isNotEmpty(), moodsFor(t, e), e.inFile)
        }
    }.getOrDefault(0)

    /** (8.4.30) Entry e with its new sound, the tempo corrected by Tidal's when Tidal's is known ([TempoRules]). */
    private fun withTidalTempo(e: MoodEntry, sound: SoundFeatures): MoodEntry {
        val fixed = TempoRules.fix(sound.bpm, e.tidalBpm)
        return if (fixed == sound.bpm) e.copy(sound = sound, bpmHeard = 0.0) else e.copy(sound = sound.copy(bpm = fixed), bpmHeard = sound.bpm)
    }

    /** (8.4.30) Songs heard whose tempo Tidal hasn't been asked about yet (Scan moods asks, signed in to Tidal). */
    @Volatile var temposLeft = 0
        private set

    /** (8.4.30) Asks Tidal the tempo of every song heard that it hasn't been asked about (once a song; songs Tidal
     *  doesn't have are asked again in a month), and uses it where the measured one is about twice or half of it.
     *  False when stopped. Tidal not answering (offline, signed out) just ends this part: the scan goes on. */
    private fun checkTempos(list: List<Pair<String, Track>>): Boolean {
        val tidal = runCatching { Music.tidal }.getOrNull() ?: return true
        if (!tidal.signedIn) return true
        val nowS = System.currentTimeMillis() / 1000
        val ask = list.filter { (p, _) -> synchronized(lock) { known[p] }?.let { e ->
            e.sound != null && e.sound.bpm > 0 && (e.tempoAt == 0L || (e.tidalBpm <= 0 && nowS - e.tempoAt > 30 * 24 * 3600L)) } == true }
            .distinctBy { it.first }
        temposLeft = ask.size
        if (ask.isEmpty()) return true
        var changed = 0; var errors = 0
        for ((i, pt) in ask.withIndex()) {
            if (stopAsked) { save(); return false }
            val (p, t) = pt
            if (i % 5 == 0) Music.scope.launch { readingNow = "Checking tempos with Tidal… %,d of %,d".format(i, ask.size) }
            val got = runCatching { tidal.bpmOf(t) }
            if (got.isFailure) { if (++errors >= 5) break; continue }   // Tidal not answering: next time
            errors = 0
            val bpm = got.getOrNull() ?: 0.0
            synchronized(lock) {
                val e = known[p] ?: return@synchronized
                val heard = if (e.bpmHeard > 0) e.bpmHeard else e.sound?.bpm ?: 0.0
                var n = e.copy(tidalBpm = if (TempoRules.believable(bpm)) bpm else 0.0, tempoAt = System.currentTimeMillis() / 1000)
                e.sound?.let { s -> n = withTidalTempo(n, s.copy(bpm = heard)) }
                if (n.sound?.bpm != e.sound?.bpm) changed++
                known[p] = n
            }
            temposLeft = ask.size - i - 1
            if (i % 20 == 19) save()
            Thread.sleep(if (Music.paused) 150 else 300)
        }
        temposLeft = 0
        save()
        Music.scope.launch { version++; readingNow = "" }
        if (changed > 0) {
            runCatching { Crashes.note("Scan moods: Tidal's tempo used for %,d song%s (the measured one was twice or half of it)".format(changed, if (changed != 1) "s" else "")) }
            Music.scope.launch { Music.toast("Tempos checked with Tidal: %,d song%s had twice or half the real speed, fixed".format(changed, if (changed != 1) "s" else "")) }
        }
        return true
    }

    /** (8.4.31, blocking) What each song's words are about (its words' reading's one sentence), by song
     *  ([MoodExampleRules.Example.key]): for your own mood examples, as the AI is told them. Songs with none left out. */
    fun wordsMeanings(): Map<Pair<String, String>, String> {
        load()
        val out = HashMap<Pair<String, String>, String>()
        for (t in moodSongs()) {
            val p = pathOf(t) ?: continue
            val m = synchronized(lock) { known[p] }?.lyr?.let { LyricsReading.parse(it)?.meaning }.orEmpty()
            if (m.isBlank()) continue
            val e = MoodExampleRules.of(t, emptyList(), true)
            out.putIfAbsent(e.key, m); out.putIfAbsent(e.song, m)   // (9.0.4) by its album, and for examples that don't say theirs
        }
        return out
    }

    /** The one scan's work: (went through them all, files written). */
    /** (8.4.28) How many songs the last Scan moods couldn't hear (said when it ends). */
    @Volatile private var lastNotHeard = 0

    private fun scanWork(list: List<Pair<String, Track>>): Pair<Boolean, Int> {
        load()
        val fmKey = LastFm.key.isNotEmpty()
        var ai = aiOn()
        val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
        // (8.4.30) First, the tempos heard checked against Tidal's (signed in to Tidal only): a slow song counted at
        // twice its speed got moods and DJ sets for a fast one
        if (!checkTempos(list)) return false to 0
        // What each song still needs: hearing, its words read, or only its moods written
        val todo = ArrayList<Triple<String, Track, Long>>()
        streamsWaiting = 0
        var couldntHear = 0
        for ((i, pt) in list.withIndex()) {
            if (stopAsked) return false to 0
            val (p, t) = pt
            if (streamWaits(p)) { if (synchronized(lock) { known[p] }?.let { scanned(it) } != true) streamsWaiting++; continue }   // (8.4.27) on Wi-Fi
            if (i % 50 == 0) Music.scope.launch { readingNow = "Looking at your songs… %,d of %,d".format(i, list.size) }
            val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue   // gone
            val e = fresh(p, t, m)
            if (e.picked.isNotEmpty()) continue   // yours: as you set it
            if (e.own.isEmpty() && runCatching { MoodExamples.moodsOf(t) }.getOrNull() != null) continue   // (8.4.11) an example of yours: as you said
            if (MoodMatch.takes && e.kept.isNotEmpty()) continue   // (8.4.22) the main device's moods: this device follows them, never scans them
            if (settled(e)) continue              // its file has its moods already: kept as they are
            // (8.4.10) only a file whose moods would really change (not the same moods in another order or under an old
            // name), and never the main device's moods on a device that follows them: a whole library was written again
            val write = canWrite(p) && (MoodRules.shouldWrite(MoodMatch.takes, e.kept.isNotEmpty(), moodsFor(t, e.copy(wrote = e.inFile)), e.inFile) ||
                (e.lyr.isNotEmpty() && !e.lyrInFile))
            if (soundWaits(e) && !write) { couldntHear++; continue }   // (8.4.28) not heard lately: tried again in a week
            if (!scanned(e) || write) todo += Triple(p, t, m)
        }
        Music.scope.launch { version++; readingNow = "" }
        val waiting = streamsWaiting
        if (waiting > 0) Music.scope.launch { Music.toast(StreamMoodsText.waiting(waiting)) }
        if (todo.isEmpty()) { if (waiting == 0) Music.scope.launch { Music.toast(if (couldntHear > 0) ("Every song is scanned that can be: " +
            "%,d couldn't be heard lately and are tried again in a week (Settings › Problems says which)").format(couldntHear) else "Every song is scanned already") }; return true to 0 }
        // (8.4.22) what this scan will do, said before it starts (and in Settings › Problems): only new songs are heard
        run {
            val hear = todo.count { (p, _, _) -> synchronized(lock) { known[p] }?.let { !heardHere(it) } != false }
            val read = todo.count { (p, _, _) -> synchronized(lock) { known[p] }?.let { wordsNeeded(it) } != false }
            val said = MoodRules.scanPlanText(hear, read, todo.size)
            runCatching { Crashes.note("Scan moods: $said") }
            Music.scope.launch { Music.toast("Scan moods: $said") }
        }
        Music.scope.launch { reading = 0 to todo.size }
        var wrote = 0; var fails = 0; var heardAny = false
        var notHeard = 0; val notHeardWhy = ArrayList<String>()
        lastNotHeard = 0
        val began = System.currentTimeMillis()
        var audioDone = 0.0
        for ((i, x) in todo.withIndex()) {
            if (stopAsked) return false to wrote
            val (p, t, m) = x
            Music.scope.launch { readingNow = "${t.title} · ${t.artist.split(",")[0].trim()}" }
            var e = synchronized(lock) { known[p] } ?: MoodEntry(mtime = m, looked = true)
            // 1. The sound: the whole song (again for one heard whole before 8.4)
            if (!heardHere(e)) {
                val heard = runCatching { AudioTools.moodWhole(soundFrom(p, t), RATE) { stopAsked } }
                val sound = heard.getOrNull()
                if (stopAsked) return false to wrote   // stopped in the middle of a song: it's heard again next time
                var tags = e.tags; var fm = e.fm
                if (fmKey && !fm) {
                    runCatching { tags = trackTags(t); fm = true }
                    val a = lead(t.artist)
                    if (a.isNotEmpty() && synchronized(lock) { a !in artists }) runCatching {
                        val got = LastFm.artistTags(t.artist.split(",")[0].trim()).filter { it.first.isNotBlank() && it.second > 0 }
                            .associate { it.first.lowercase() to it.second }
                        synchronized(lock) { artists[a] = got }
                    }
                }
                if (sound == null && !stopAsked) {   // (8.4.28) why, for Settings › Problems
                    notHeard++
                    if (notHeardWhy.size < 10) notHeardWhy += "${t.title} by ${t.artist.split(",")[0].trim()}" +
                        (if (isStream(p)) " (streamed)" else "") + ": " + (heard.exceptionOrNull()?.message?.take(90) ?: "no sound came")
                }
                if (sound != null) { heardAny = true; fails = 0
                    // (8.4.2) With Moods match taking the other device's moods, those stay: hearing the song here doesn't replace them
                    e = e.copy(mtime = m, sound = sound, heard = true, full = true, len = t.duration, tags = tags, fm = fm, rules = RULES_NOW,
                        kept = if (MoodMatch.takes) e.kept else emptyList(), keptSure = if (MoodMatch.takes) e.keptSure else 0.0)
                    e = withTidalTempo(e, sound)   // (8.4.30) a tempo Tidal knew already
                } else {
                    // (8.4.28) only files count toward stopping: a stream that can't be heard is just skipped (before, 8
                    // of them in a row stopped the whole scan, every time)
                    if (!isStream(p)) fails++
                    e = e.copy(tags = tags, fm = fm, noSound = System.currentTimeMillis() / 1000,
                        noSoundWhy = heard.exceptionOrNull()?.message?.take(120) ?: "no sound came")
                }
                synchronized(lock) { known[p] = e }
                if (!heardAny && fails >= 8) { Music.scope.launch { Music.toast("Couldn't hear your songs to find their moods") }; return false to wrote }
            }
            // 2. The words
            // (8.4.13, the owner's) an AI reading is never replaced by this device's: with the AI off or out of credit,
            // a song read by the AI keeps that reading (only the AI reads it again)
            val hadAi = LyricsReading.parse(e.lyr)?.by == "ai"
            var aiGone = false
            if (wordsNeeded(e) && !(hadAi && !ai)) {
                val (text, instrumental) = runCatching { LyricsScan.wordsFor(t) }.getOrDefault(null to false); val offline = text == null && LyricsScan.wordsUnreached.get()   // (no site answered: not "tried and none")
                val rd: LyricsReading? = when {
                    instrumental -> LyricsReading(instrumental = true, confidence = 1.0, by = "words")
                    text == null -> null
                    ai -> try { aiRead(t, text).also { if (aiStatus.isNotEmpty()) Music.scope.launch { aiStatus = "" } } } catch (err: HttpError) {
                        val why = aiWhy(err)
                        Music.scope.launch { aiStatus = why }
                        if (err.code == 401 || err.code == 403 || (err.code == 400 && "credit" in err.body.lowercase())) {
                            ai = false; aiGone = true
                        }
                        if (hadAi || aiGone) null else LyricsMood.read(text)
                    } catch (err: Exception) { Music.scope.launch { aiStatus = "couldn't reach Anthropic: ${hideKey(err.message.orEmpty()).take(100)}" }; if (hadAi) null else LyricsMood.read(text) }
                    else -> LyricsMood.read(text)
                }
                // (8.4.13, the owner's) the AI said no (no credit, or the key): the scan stops here, nothing changed for this
                // song or any after it, so no song gets this device's reading in place of the AI's it was waiting for
                if (aiGone) {
                    save()
                    Music.scope.launch { Music.toast("AI reading stopped: ${aiStatus.ifEmpty { "Anthropic said no" }}. The scan stopped, and nothing was changed: " +
                        "every AI reading is kept. Scan moods carries on from here once the AI works again (or turn AI reading off to read the rest on this ${org.omarchy.music.ui.DEVICE}, free)") }
                    return false to wrote
                }
                e = synchronized(lock) { known[p] } ?: e
                e = if (rd != null) e.copy(lyr = rd.tag(), lyrInFile = false, lyrTried = 0.0)
                    else if (e.lyr.isEmpty() && !offline) e.copy(lyrTried = now()) else e
                synchronized(lock) { known[p] = e }
            }
            // 3. Both done: the moods (and the words' reading) into the file, the scan's own from now on
            if (heardHere(e) && p != playing && canWrite(p)) {
                e = e.copy(wrote = e.inFile)   // whatever was in the file is the scan's to replace now
                synchronized(lock) { known[p] = e }
                val want = moodsFor(t, e)
                var did = false
                if (e.lyr.isNotEmpty() && !e.lyrInFile &&
                    runCatching { writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to e.lyr)) }.getOrDefault(false)) {
                    e = e.copy(lyrInFile = true); did = true
                }
                if (MoodRules.shouldWrite(MoodMatch.takes, e.kept.isNotEmpty(), want, e.inFile) && runCatching { writeMoodTo(p, want) }.getOrDefault(false)) {
                    e = e.copy(inFile = want, wrote = want); did = true
                }
                if (did) { wrote++; e = e.copy(mtime = runCatching { modifiedOf(p) }.getOrNull() ?: e.mtime) }
                synchronized(lock) { known[p] = e }
            }
            val done = i + 1
            audioDone += t.duration.takeIf { it > 0 } ?: 200.0
            val spent = (System.currentTimeMillis() - began) / 1000.0
            val left = if (done < 2 && spent < 20) null else {
                val audioLeft = todo.drop(done).sumOf { it.second.duration.takeIf { d -> d > 0 } ?: 200.0 }
                (audioLeft * spent / audioDone).toLong()
            }
            Music.scope.launch { reading = done to todo.size; readingLeft = left; version++ }
            if (done >= 3 && done % 5 == 0) rate(RATE_FULL, spent / audioDone)
            if (done % 5 == 0) save()
            Thread.sleep(if (Music.paused) 40 else 300)
        }
        lastNotHeard = notHeard
        if (notHeard > 0) {
            runCatching { Crashes.note("Scan moods: %,d song%s couldn't be heard, tried again in a week: ".format(notHeard, if (notHeard != 1) "s" else "") +
                notHeardWhy.joinToString("; ")) }
        }
        return true to wrote
    }

    /** Songs the one scan still has to do something for (hear, read, or write), and about how long it takes. */
    fun scanLeft(): Pair<Int, Long> = runCatching {
        load()
        var n = 0; var audio = 0.0; var words = 0
        for (t in moodSongs()) {
            val p = pathOf(t) ?: continue
            val e = synchronized(lock) { known[p] }
            if (e?.picked?.isNotEmpty() == true || settled(e)) continue
            if (e?.own.isNullOrEmpty() && runCatching { MoodExamples.moodsOf(t) }.getOrNull() != null) continue   // (8.4.11) an example of yours
            if (MoodMatch.takes && e?.kept?.isNotEmpty() == true) continue   // (8.4.22) the main device's moods
            if (soundWaits(e)) continue   // (8.4.28) couldn't be heard lately: tried again in a week
            if (!scanned(e)) { n++; if (e == null || !heardHere(e)) audio += t.duration.takeIf { it > 0 } ?: 200.0; if (e == null || wordsNeeded(e)) words++ }
        }
        n to (estimate("full", 0, audio) + estimate("words", words))
    }.getOrDefault(0 to 0L)

    /** How many songs the one scan has done (heard whole and words read). */
    fun scannedCount(): Int = runCatching {
        load(); moodSongs().mapNotNull { pathOf(it) }.distinct().count { p -> scanned(synchronized(lock) { known[p] }) }
    }.getOrDefault(0)

    /** Stop reading (what's been read is kept; the scan carries on from there next time). */
    fun stop() { stopAsked = true }

    val busy get() = running

    private fun start(auto: Boolean, full: Boolean) {
        if (running || BatterySaver.holdsScan("the mood scan", quiet = auto)) return
        val list = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
        if (list.isEmpty()) return
        running = true; stopAsked = false
        if (!auto) { reading = 0 to list.size; readingFull = full; readingNow = ""; readingLeft = null }
        Thread({
            var finished = false
            if (!auto) keepBefore(if (full) "Full scan" else "Scan moods")
            try { adopt(); finished = work(list, auto, full) } catch (e: Throwable) { Crashes.caught(e) }
            finally {
                running = false
                // Newly heard songs can be nudged by your fixes too.
                runCatching { if (synchronized(lock) { known.values.any { it.picked.isNotEmpty() } }) learn() }.onFailure { Crashes.caught(it) }
                save()
                if (full && finished) { Prefs.set(FULL_DONE_KEY, true); Prefs.set(CLEARED_KEY, false) }
                if (finished) checkRescanned()
                val waiting = runCatching { if (writeOn()) writable().size else 0 }.getOrDefault(0)
                Music.scope.launch {
                    reading = null; readingNow = ""; readingLeft = null; version++
                    toWrite = waiting
                    if (rescanStage == 1) {   // Rescan: the words next, the files after that
                        if (finished) { rescanStage = 2; readWords() } else rescanStage = 0
                        return@launch
                    }
                    if (waiting > ASK_OVER && !auto) askWrite = waiting
                    if (waiting in 1..ASK_OVER) writeFiles()   // a few (new songs): no need to ask
                }
            }
        }, "moods").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** The file's own MOOD tag, as one of the moods ("" none or none of ours), and its MOOD_LYRICS line ("" none).
     *  Read straight from the file (no tag library), so it works for every file the app can open, on the phone too. */
    /*  null: the file couldn't be read just now (busy, a slow or unplugged drive): that says nothing about its tags. */
    private fun fileMoods(path: String): Pair<String, String>? {
        val tags = runCatching { Music.ctx.openIn(path)?.buffered()?.use { MoodTag.readTags(it, setOf(MoodTag.MOOD, MoodTag.MOOD_LYRICS)) } }.getOrNull()
            ?: return null
        return MoodTag.pickAll(tags[MoodTag.MOOD]) to tags[MoodTag.MOOD_LYRICS]?.takeIf { LyricsReading.parse(it) != null }.orEmpty()
    }

    /** The entry for a file as it is now ([m]: its mtime): its MOOD tag looked at again when it's changed, its sound
     *  kept when only its tags changed (the same length), forgotten when it's another song now. */
    private fun fresh(path: String, t: Track, m: Long): MoodEntry {
        val e = synchronized(lock) { known[path] }
        // (8.4.27) a streamed song: no file to look at, its entry is all there is
        if (isStream(path)) return e ?: MoodEntry(mtime = m, looked = true).also { n -> synchronized(lock) { known[path] = n } }
        if (e != null && e.mtime == m && e.looked) return e
        val sameSound = e != null && (e.mtime == m || (e.len > 0 && t.duration > 0 && kotlin.math.abs(e.len - t.duration) < 1.5))
        val base = when {
            e == null -> MoodEntry()
            sameSound -> e
            else -> MoodEntry(tags = e.tags, fm = e.fm, picked = e.picked, wrote = e.wrote)   // another sound: heard again
        }
        // (8.4.13) A file that couldn't be read just now keeps everything the app knows about it (looked at again next
        // time): an unreadable file is not one without moods. Taking it for one threw away songs' words' readings.
        val (mood, words) = fileMoods(path) ?: return e ?: MoodEntry(mtime = 0L)
        // The words' reading: the file's, unless the app has a better one of its own (the AI's, or a newer reader's,
        // that couldn't be written into the file yet), or the file doesn't show it: never dropped ([WordsAfterLook]).
        // (8.4.4) A mood Remove all moods couldn't take out of the file yet stays set aside, whatever else changed, until
        // the song is scanned again (only another mood put in the file since is read)
        // (the words' reading left in it too: it's no more read than the mood)
        val stillWiped = e != null && e.wiped && !e.heard && mood == e.inFile
        val (lyr, lyrInFile) = WordsAfterLook.pick(base.lyr, base.lyrInFile, words, stillWiped)
        // (8.4.13) the file changed (lyrics put in it, say) and its words found none before: they're looked for again
        val now = base.copy(mtime = m, looked = true, inFile = mood, wiped = stillWiped,
            lyr = lyr, lyrInFile = lyrInFile, lyrTried = if (lyr.isEmpty() && e != null && e.mtime != m) 0.0 else base.lyrTried)
        synchronized(lock) { known[path] = now }
        return now
    }

    /** Reads what needs reading; true if it went through all of it (not stopped). */
    private fun work(list: List<Pair<String, Track>>, auto: Boolean, full: Boolean): Boolean {
        load()
        val fmKey = LastFm.key.isNotEmpty()
        // Each file looked at first (cheap: when it changed, and its own MOOD tag if it did).
        val todo = ArrayList<Triple<String, Track, Long>>()
        for ((p, t) in list) {
            if (stopAsked || (auto && !AudioTools.canRunNow())) return false
            if (streamWaits(p)) continue   // (8.4.27) a streamed song on the phone's mobile data: on Wi-Fi
            val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue   // gone
            val e = fresh(p, t, m)
            // A song whose file already has a MOOD tag has its mood: neither scan hears it again.
            // (Unless the app put it there itself: a reset makes the file's moods the app's own, so they're heard again.)
            // (A mood the app wrote itself doesn't stop Full scan hearing the whole song: only one from elsewhere does.)
            val need = if (e.inFile.isNotEmpty() && e.inFile != e.wrote) false
                else if (full) !e.full
                else if (e.inFile.isNotEmpty() && e.heard) false else
                (!e.heard && e.confirmed.isEmpty() && e.kept.isEmpty()) || (fmKey && !e.fm)   // settled moods needn't be heard
            if (need) todo += Triple(p, t, m)
        }
        Music.scope.launch { version++ }
        if (todo.isEmpty()) {
            if (!auto) Music.toast(if (full) "Every song has been heard whole already" else "Every song's mood is found already")
            return true
        }
        Music.scope.launch { reading = 0 to todo.size }
        var heardAny = false; var fails = 0
        val began = System.currentTimeMillis()
        var audioDone = 0.0   // seconds of songs heard so far (Full scan: for the time left)
        for ((i, x) in todo.withIndex()) {
            if (stopAsked || (auto && !AudioTools.canRunNow())) return false
            val (p, t, m) = x
            if (!auto) Music.scope.launch { readingNow = "${t.title} · ${t.artist.split(",")[0].trim()}" }
            val old = synchronized(lock) { known[p] }
            val reuse = !full && old != null && old.heard && old.sound != null   // only Last.fm's tags needed
            val sound = when {
                full -> runCatching { AudioTools.moodWhole(soundFrom(p, t), RATE) { stopAsked } }.getOrNull()
                reuse -> old?.sound
                else -> runCatching { SoundMood.features(AudioTools.moodPcm(soundFrom(p, t), t.duration, SECS, RATE)) }.getOrNull()
            }
            if (stopAsked) return false   // stopped in the middle of a song: it's heard again next time
            var tags = old?.tags.orEmpty()
            var fm = old?.fm == true
            if (fmKey && !fm) {
                runCatching { tags = trackTags(t) ; fm = true }
                val a = lead(t.artist)
                if (a.isNotEmpty() && synchronized(lock) { a !in artists }) runCatching {
                    val got = LastFm.artistTags(t.artist.split(",")[0].trim()).filter { it.first.isNotBlank() && it.second > 0 }
                        .associate { it.first.lowercase() to it.second }
                    synchronized(lock) { artists[a] = got }
                }
            }
            if (sound != null) heardAny = true else fails++
            val base = old ?: MoodEntry(mtime = m, looked = true)
            // Heard: the new sound (a whole song's replaces a minute's). Not heard: as it was, so a minute's result
            // isn't lost when the whole song can't be heard. Nothing heard at all yet (no decoder for it, ffmpeg
            // missing): not marked as read, so it's tried again later.
            val entry = if (reuse) base.copy(mtime = m, tags = tags, fm = fm)
                else if (sound != null) base.copy(mtime = m, sound = sound, heard = true, full = full, len = t.duration, tags = tags, fm = fm, rules = RULES_NOW,
                    kept = if (MoodMatch.takes) base.kept else emptyList())   // (8.4.2) Moods match: the main device's moods stay
                else base.copy(mtime = m, heard = base.heard || heardAny, tags = tags, fm = fm)
            synchronized(lock) { known[p] = entry }
            if (!heardAny && fails >= 8) { Music.scope.launch { Music.toast("Couldn't hear your songs to find their moods") }; return false }
            val done = i + 1
            audioDone += t.duration.takeIf { it > 0 } ?: 200.0
            // Time left: from how fast it's gone so far (by songs for a minute each, by length for whole songs).
            val spent = (System.currentTimeMillis() - began) / 1000.0
            val left = if (done < 2 && spent < 20) null else if (full) {
                val audioLeft = todo.drop(done).sumOf { it.second.duration.takeIf { d -> d > 0 } ?: 200.0 }
                (audioLeft * spent / audioDone).toLong()
            } else ((todo.size - done) * spent / done).toLong()
            Music.scope.launch { reading = done to todo.size; readingLeft = left; if (full || done % 10 == 0) version++ }
            if (done >= 3 && done % 5 == 0) rate(if (full) RATE_FULL else RATE_MIN, if (full) spent / audioDone else spent / done)
            if (done % (if (full) 5 else 25) == 0) save()
            // Gentle: a pause between songs, longer while music plays, so playback never stutters.
            Thread.sleep(if (Music.paused) 40 else 300)
        }
        return true
    }

    /** Last.fm's tags of a song (tag to count, 0–100), the ones that say something. */
    private fun trackTags(t: Track): Map<String, Int> =
        LastFm.call("track.getTopTags", params = mapOf("artist" to t.artist.split(",")[0].trim(), "track" to t.title, "autocorrect" to 1))
            .path("toptags", "tag").list.take(15)
            .mapNotNull { x -> val name = x["name"].str?.lowercase()?.trim() ?: return@mapNotNull null; val n = x["count"].long?.toInt() ?: 0
                if (name.isEmpty() || n <= 0) null else name to n }
            .toMap()

    private const val SECS = 60      // seconds of each song heard by Scan moods (from its middle)
    private const val RATE = 22050   // samples a second they're heard at

    // ---- moods already in the files ----

    /** (looked at, of) while the files are looked at for moods already in them, else null. */
    var looking by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    @Volatile private var lookRunning = false

    /** A quick look at the files not looked at yet (their own MOOD and MOOD_LYRICS tags only, no sound), so moods
     *  already in them (written on the PC, then copied to the phone) count straight away, with no scan. Runs by itself
     *  when the Moods tab opens and after your music is scanned; a scan does the same as it goes, so it gives way. */
    fun lookFiles() {
        if (lookRunning || running) return
        lookRunning = true
        Thread({
            var any = false
            try {
                load()
                adopt()   // (8.4.27) streamed library songs downloaded since: their moods to their files
                val list = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
                val todo = list.filter { (p, _) -> synchronized(lock) { known[p] }?.looked != true }
                if (todo.isNotEmpty()) {
                    any = true
                    Music.scope.launch { looking = 0 to todo.size }
                    for ((i, x) in todo.withIndex()) {
                        if (running) break   // a scan looks at them itself
                        val (p, t) = x
                        val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue   // gone
                        fresh(p, t, m)
                        if (i % 25 == 24) { val d = i + 1; Music.scope.launch { looking = d to todo.size; version++ } }
                    }
                    save()
                }
            } catch (e: Throwable) { Crashes.caught(e) }
            finally {
                lookRunning = false
                if (any) Music.scope.launch { looking = null; version++ }
            }
        }, "moods-look").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    // ---- moods from the songs' words ----

    /** (done, of) while reading moods from songs' words, else null; the song being read. */
    var wordsReading by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var wordsNow by mutableStateOf("")
        private set
    @Volatile private var wordsRunning = false
    @Volatile private var wordsStop = false
    val wordsBusy get() = wordsRunning

    /** Settings: the Anthropic key for the AI reading (ends in _token: never in backups or sync), and the switch. */
    const val AI_KEY = "anthropic_token"
    /** The key as pasted, without spaces or line breaks (a key copied from a wrapped line had one in the middle). */
    fun cleanKey(k: String): String = k.filterNot { it.isWhitespace() }
    /** A message with any key in it hidden, so it's never shown or logged. */
    fun hideKey(msg: String): String = msg.replace(Regex("sk-ant-[A-Za-z0-9_\\-]+"), "sk-ant-…")
    const val AI_ON = "moods_ai"
    /** Set once "Read again with AI" has gone through the songs read on the device (or you chose to keep them). */
    const val AI_AGAIN_DONE = "moods_ai_again_done"
    /** (8.4.28, the owner's) The model chosen in Settings (Cheapest, Balanced, Best: [AiModelRules]). */
    fun aiChoice(): AiModelRules.Choice = AiModelRules.of(Prefs.text(AiModelRules.PREF))
    /** A request to the chosen model: its thinking kept short (effort low; these models always think a little, and that
     *  counts in max_tokens), and on Opus and Sonnet a declined reading handed to another model by Anthropic itself. */
    private fun aiBody(c: AiModelRules.Choice, maxTokens: Int, rest: Map<String, JsonElement>): Pair<JsonObject, Map<String, String>> {
        val m = LinkedHashMap<String, JsonElement>()
        m["model"] = JsonPrimitive(c.model); m["max_tokens"] = JsonPrimitive(maxTokens)
        m["output_config"] = JsonObject(mapOf("effort" to JsonPrimitive("low")))
        if (AiModelRules.fallbacks(c)) m["fallbacks"] = JsonPrimitive("default")
        m.putAll(rest)
        val head = LinkedHashMap<String, String>(); head["anthropic-version"] = "2023-06-01"
        if (AiModelRules.fallbacks(c)) head["anthropic-beta"] = "server-side-fallback-2026-07-01"
        return JsonObject(m) to head
    }
    /** The AI reading's switch: as you set it; until you do, on once a key is saved. */
    fun aiSwitch(): Boolean = Prefs.on(AI_ON, Prefs.text(AI_KEY).isNotBlank())
    /** Whether songs' words are read by the AI (the switch on, and a key). */
    fun aiOn(): Boolean = aiSwitch() && Prefs.text(AI_KEY).isNotBlank()

    /** Read moods from lyrics (the Moods tab): each song's words (from its file, kept in the app, or found online as the
     *  Lyrics tab finds them) read for their mood, on the device (or by the AI, when it's on), and the result written
     *  into the file's MOOD_LYRICS tag where the app may change the file (else kept in the app), so it's never read
     *  again. Songs whose file has it already are skipped; songs with no words found are tried again after a month.
     *  Readings by an older word reader are read again (by the new one, or the AI when it's on). again: also read again
     *  by the AI the songs read on the device (Read again with AI); a song the AI has read is never read again. */
    fun readWords(again: Boolean = false) {
        if (wordsRunning || BatterySaver.holdsScan("reading your songs' words")) return
        wordsRunning = true; wordsStop = false
        wordsReading = 0 to 0; wordsNow = ""
        Thread({
            var stats = Triple(0, 0, 0)
            var all = false
            try { val (r, n, w, through) = wordsWork(again); stats = Triple(r, n, w); all = through } catch (e: Throwable) { Crashes.caught(e) }
            finally {
                wordsRunning = false
                save()
                if (again && all) Prefs.set(AI_AGAIN_DONE, true)   // offered once: done
                if (all) checkRescanned()
                val (read, none, wrote) = stats
                Music.scope.launch {
                    wordsReading = null; wordsNow = ""; version++
                    if (rescanStage == 2) {   // Rescan done: the new moods into the files (over the last scan's)
                        rescanStage = 0
                        if (all && writeOn()) writeFiles()
                        Music.toast(if (all) "Moods rescanned" else "Rescan stopped: Scan moods carries on from there")
                    }
                    if (read + none > 0) Music.toast("Words read for %,d song%s".format(read, if (read != 1) "s" else "") +
                        (if (wrote > 0) " (%,d written into the files)".format(wrote) else "") +
                        (if (none > 0) ". %,d have no lyrics to be found".format(none) else ""))
                }
            }
        }, "moods-words").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    private data class WordsDone(val read: Int, val none: Int, val wrote: Int, val through: Boolean)

    /** (read, none found, written into files, went through them all). */
    private fun wordsWork(again: Boolean): WordsDone {
        load()
        val list = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
        val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
        val todo = ArrayList<Triple<String, Track, Long>>()
        var wrote = 0
        var ai = aiOn()
        val redoAll = again && ai
        for ((p, t) in list) {
            if (wordsStop) return WordsDone(0, 0, wrote, false)
            val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue
            val e = fresh(p, t, m)
            // Read before, by an older word reader (or on the device, and Read again with AI): read again. Never one the AI read.
            val before = LyricsReading.parse(e.lyr)
            if (before != null && !before.instrumental && ((before.by != "ai" && (before.outdated || redoAll)) || (redoAll && before.aiOutdated))) {
                todo += Triple(p, t, m); continue
            }
            if (e.lyrInFile) continue   // in its file: read for good
            if (e.lyr.isNotEmpty()) {   // read before (kept in the app): into the file now, if it can take it
                if (p != playing && writeWords(p, e)) wrote++
                continue
            }
            if (e.lyrTried > 0 && !again) continue   // no words found before: not looked for again till the file changes (or Read again)
            todo += Triple(p, t, m)
        }
        Music.scope.launch { wordsReading = 0 to todo.size; wordsLeft = null; version++ }
        val wordsBegan = System.currentTimeMillis()
        var read = 0; var none = 0
        for ((i, x) in todo.withIndex()) {
            if (wordsStop) break
            val (p, t, m) = x
            Music.scope.launch { wordsNow = "${t.title} · ${t.artist.split(",")[0].trim()}" }
            val (text, instrumental) = runCatching { LyricsScan.wordsFor(t) }.getOrDefault(null to false); val offline = text == null && LyricsScan.wordsUnreached.get()   // (no site answered: not "tried and none")
            // (8.4.13, the owner's) an AI reading is never replaced by this device's; the AI saying no stops the reading here
            val hadAi = LyricsReading.parse(synchronized(lock) { known[p] }?.lyr.orEmpty())?.by == "ai"
            if (hadAi && !ai) continue
            var aiGone = false
            val reading: LyricsReading? = when {
                instrumental -> LyricsReading(instrumental = true, confidence = 1.0, by = "words")
                text == null -> null
                ai -> try { aiRead(t, text).also { if (aiStatus.isNotEmpty()) Music.scope.launch { aiStatus = "" } } } catch (e: HttpError) {
                    val why = aiWhy(e)
                    Music.scope.launch { aiStatus = why }
                    // A key that doesn't work, or no credits: stop asking (each song would fail the same way)
                    if (e.code == 401 || e.code == 403 || (e.code == 400 && "credit" in e.body.lowercase())) { ai = false; aiGone = true }
                    if (hadAi || aiGone) null else LyricsMood.read(text)
                } catch (e: Exception) { Music.scope.launch { aiStatus = "couldn't reach Anthropic: ${hideKey(e.message.orEmpty()).take(100)}" }; if (hadAi) null else LyricsMood.read(text) }
                else -> LyricsMood.read(text)
            }
            if (aiGone) {
                Music.scope.launch { Music.toast("AI reading stopped: ${aiStatus.ifEmpty { "Anthropic said no" }}. Nothing was changed: every AI reading is kept. " +
                    "It carries on from here once the AI works again (or turn AI reading off to read the rest on this ${org.omarchy.music.ui.DEVICE}, free)") }
                save()
                return WordsDone(read, none, wrote, false)
            }
            val e = synchronized(lock) { known[p] } ?: MoodEntry(mtime = m, looked = true)
            if (reading == null && e.lyr.isNotEmpty()) {
                // Being read again, but its words can't be found now: the old reading stays.
            } else if (reading == null) {
                none++
                if (!offline) synchronized(lock) { known[p] = e.copy(lyrTried = now()) }
            } else {
                read++
                val got = e.copy(lyr = reading.tag(), lyrInFile = false, lyrTried = 0.0)
                synchronized(lock) { known[p] = got }
                if (p != playing && writeWords(p, got)) wrote++
            }
            val done = i + 1
            val spent = (System.currentTimeMillis() - wordsBegan) / 1000.0
            val wl = if (done < 3) null else ((todo.size - done) * spent / done).toLong()
            Music.scope.launch { wordsReading = done to todo.size; wordsLeft = wl; if (done % 10 == 0) version++ }
            if (done >= 3 && done % 5 == 0) rate(if (ai) RATE_AI else RATE_WORDS, spent / done)
            if (done % 25 == 0) save()
            Thread.sleep(if (Music.paused) 30 else 150)
        }
        return WordsDone(read, none, wrote, !wordsStop)
    }

    // ---- (8.4.31, the owner's) Read the words again (review) ----

    private val reviewFile get() = File(Music.ctx.filesDir, WordsReviewRules.FILE)
    /** Songs whose moods came out different, waiting for you (Review changed moods on the Moods tab). */
    var reviewCount by mutableStateOf(0)
        private set

    /** (blocking) The songs waiting for you to choose, and their count shown. */
    fun reviewList(): List<WordsReviewRules.Change> = WordsReviewRules.parse(readText(reviewFile)).also { l -> Music.scope.launch { reviewCount = l.size } }

    /** Stops reading songs' words (Read moods from lyrics, Read the words again) after the song being read. */
    fun stopWords() { wordsStop = true }

    /** (blocking) The songs Read the words again reads: read by the AI before, and not a mood example or set by you
     *  (those keep your moods whatever their words say), nor moods from your main device or settled in the file. */
    fun rereadSongs(): List<Pair<String, Track>> {
        load()
        return moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }.filter { (p, t) ->
            val e = synchronized(lock) { known[p] } ?: return@filter false
            val r = LyricsReading.parse(e.lyr)
            r != null && r.by == "ai" && !r.instrumental && e.own.isEmpty() && !settled(e) && !(MoodMatch.takes && e.kept.isNotEmpty()) &&
                runCatching { MoodExamples.moodsOf(t) }.getOrNull() == null
        }
    }

    /** Read the words again (review): each song of [rereadSongs] read again by the AI; nothing changes, the ones whose
     *  moods come out different wait in [reviewList]. Stopped, it carries on from the start next time (songs read are
     *  only read again: the list keeps the newest reading). */
    fun rereadForReview() {
        if (running || wordsRunning || writing || removing != null) { Music.toast("Wait for the scan that's running to finish first"); return }
        if (!aiOn()) { Music.toast("Turn on AI reading with a key first (Settings › Moods)"); return }
        wordsRunning = true; wordsStop = false
        wordsReading = 0 to 0; wordsNow = ""
        Thread({
            var read = 0; var changed = 0; var why = ""
            try {
                val list = rereadSongs()
                Music.scope.launch { wordsReading = 0 to list.size }
                var waiting = WordsReviewRules.parse(readText(reviewFile))
                for ((i, pt) in list.withIndex()) {
                    if (wordsStop) break
                    val (p, t) = pt
                    Music.scope.launch { wordsNow = "Reading again: ${t.title} · ${t.artist.split(",")[0].trim()}" }
                    val text = runCatching { LyricsScan.wordsFor(t) }.getOrDefault(null to false).first
                    if (text != null) {
                        val rd = try { aiRead(t, text) } catch (err: HttpError) {
                            if (err.code == 401 || err.code == 403 || (err.code == 400 && "credit" in err.body.lowercase())) { why = aiWhy(err); break }
                            null
                        } catch (err: Exception) { null }
                        if (rd != null) {
                            read++
                            val e = synchronized(lock) { known[p] }
                            if (e != null) {
                                val was = all(t).joinToString(";")
                                val now = judge(t, p, e.copy(lyr = rd.tag())).moods.map { it.first }.joinToString(";")
                                if (WordsReviewRules.differs(was, now)) {
                                    changed++
                                    waiting = WordsReviewRules.add(waiting, WordsReviewRules.Change(p, t.title, t.artist, rd.tag(), was, now))
                                    writeAtomic(reviewFile, WordsReviewRules.text(waiting))
                                    val n = waiting.size
                                    Music.scope.launch { reviewCount = n }
                                }
                            }
                        }
                    }
                    val done = i + 1
                    Music.scope.launch { wordsReading = done to list.size }
                    Thread.sleep(if (Music.paused) 30 else 150)
                }
            } catch (e: Throwable) { Crashes.caught(e) }
            finally {
                wordsRunning = false
                val (r, c, w) = Triple(read, changed, why)
                Music.scope.launch {
                    wordsReading = null; wordsNow = ""; version++
                    Music.toast((if (w.isNotEmpty()) "The AI stopped: $w. " else "") +
                        "Words read again for %,d song%s: %,d came out with other moods".format(r, if (r != 1) "s" else "", c) +
                        (if (c > 0) " (Review changed moods on the Moods tab)" else ""))
                }
            }
        }, "moods-reread").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    /** (blocking) Your choice: the songs in use take their new moods (the new words' reading kept, both written into
     *  the file where the app may: no scan), the rest keep theirs; the list is emptied. Undo last change puts them back.
     *  Gives how many took the new moods. */
    fun applyReview(use: Set<String>): Int {
        val l = WordsReviewRules.parse(readText(reviewFile))
        var took = 0
        if (l.any { it.path in use }) {
            keepBefore("Review changed moods")
            load()
            val tracks = moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.toMap()
            val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
            for (c in l) {
                if (c.path !in use) continue
                var e = synchronized(lock) { known[c.path] } ?: continue
                e = e.copy(lyr = c.lyr, lyrInFile = false, lyrTried = 0.0)
                synchronized(lock) { known[c.path] = e }
                took++
                val t = tracks[c.path] ?: continue
                if (c.path == playing || !canWrite(c.path)) continue   // kept in the app: Scan moods writes it later
                e = e.copy(wrote = e.inFile)
                val want = moodsFor(t, e)
                if (runCatching { writeTagsTo(c.path, null, mapOf(MoodTag.MOOD_LYRICS to e.lyr)) }.getOrDefault(false)) e = e.copy(lyrInFile = true)
                if (want.isNotEmpty() && runCatching { writeMoodTo(c.path, want) }.getOrDefault(false)) e = e.copy(inFile = want, wrote = want)
                e = e.copy(mtime = runCatching { modifiedOf(c.path) }.getOrNull() ?: e.mtime)
                synchronized(lock) { known[c.path] = e }
            }
            save()
        }
        reviewFile.delete()
        Music.scope.launch { reviewCount = 0; version++ }
        return took
    }

    /** A song's words' reading written into its file's MOOD_LYRICS tag, if the app may change the file; true if it did. */
    private fun writeWords(p: String, e: MoodEntry): Boolean {
        if (!canWrite(p) || running) return false   // not while songs are being heard
        val ok = runCatching { writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to e.lyr)) }.getOrDefault(false)
        if (ok) {
            val mt = runCatching { modifiedOf(p) }.getOrNull()
            synchronized(lock) { known[p] = (known[p] ?: e).copy(mtime = mt ?: e.mtime, lyrInFile = true) }
        }
        return ok
    }

    /** Why the AI reading last failed ("" when it last worked): shown under the key in Settings. */
    var aiStatus by mutableStateOf("")

    /** A failed request in plain words. */
    private fun aiWhy(e: HttpError): String {
        val msg = runCatching { JSON.parseToJsonElement(e.body)["error"]["message"].str }.getOrNull().orEmpty().let(::hideKey).take(160)
        return when {
            e.code == 401 -> "Anthropic says the key isn't valid (check it was copied whole)"
            e.code == 403 -> "the key isn't allowed to do this" + if (msg.isNotEmpty()) " ($msg)" else ""
            e.code == 400 && "credit" in e.body.lowercase() -> "your Anthropic account has no credits (add some under Billing)"
            e.code == 429 -> "too many requests at once (it tries again later)"
            else -> "Anthropic answered ${e.code}" + if (msg.isNotEmpty()) ": $msg" else ""
        }
    }

    /** Test the key (Settings): one tiny request; done gets "" if it works, else why not. Costs a fraction of a cent. */
    fun testAi(done: (String) -> Unit) {
        val key = cleanKey(Prefs.text(AI_KEY))
        if (key.isEmpty()) { done("no key saved yet"); return }
        // Always an answer: whichever comes first, Anthropic's or "no answer in 25 seconds"
        val answered = java.util.concurrent.atomic.AtomicBoolean(false)
        Music.bg({ Thread.sleep(25_000) }) { _, _ ->
            if (answered.compareAndSet(false, true)) { val why = "Anthropic didn't answer within 25 seconds (no internet, or it's busy): try again"; aiStatus = why; done(why) }
        }
        Music.bg({
            val (body, head) = aiBody(aiChoice(), 64, mapOf(
                "messages" to JsonArray(listOf(JsonObject(mapOf("role" to JsonPrimitive("user"), "content" to JsonPrimitive("Say ok")))))))
            try { httpJson("https://api.anthropic.com/v1/messages", head + ("x-api-key" to key), jsonBody(body)); "" }
            catch (e: HttpError) { aiWhy(e) }
            catch (e: Exception) { "couldn't reach Anthropic: ${hideKey(e.message.orEmpty()).take(100)}" }
        }) { r, err -> if (answered.compareAndSet(false, true)) {
            val why = r ?: "something went wrong (${err?.message?.let { hideKey(it).take(80) } ?: "no answer"})"; aiStatus = why; done(why) } }
    }

    /** The AI reading: the song's title, artist and words sent to Anthropic's Messages API with your key (nothing else
     *  is sent, and the key goes nowhere else and is never logged), its answer read as a [LyricsReading]: a score for
     *  every mood, what the singer means, valence and energy. Costs a little per song, on your Anthropic account. */
    private fun aiRead(t: Track, words: String): LyricsReading {
        val key = cleanKey(Prefs.text(AI_KEY))
        // (8.4, the owner's) Only where the sound and the words plainly disagree, the AI hears how the song sounds too
        val heard = sound(t)
        val soundNote = if (runCatching { MoodRules.soundWordsDisagree(heard, LyricsMood.read(words)) }.getOrDefault(false) && heard != null)
            "\n\nHow it sounds (measured from the audio; the words seem to say otherwise, so weigh both): " + MoodWhyRules.soundWords(heard) else ""
        val ask = "Song: ${t.title} by ${t.artist}" + soundNote + "\n\nLyrics:\n" + words.take(8000) +
            MoodExamples.forSong(t, words)   // (8.4.31) a few examples most like it, after the lyrics
        val (body, head) = aiBody(aiChoice(), 4000, mapOf(
            // (8.4.4) with the mood examples (yours and the owner's): kept in the AI's cache, as it's the same for every song
            "system" to JsonArray(listOf(JsonObject(mapOf("type" to JsonPrimitive("text"),
                "text" to JsonPrimitive(AI_SYSTEM + runCatching { MoodExamples.refresh(); MoodExamples.forAi() }.getOrDefault("")),
                "cache_control" to JsonObject(mapOf("type" to JsonPrimitive("ephemeral"))))))),
            "messages" to JsonArray(listOf(JsonObject(mapOf("role" to JsonPrimitive("user"), "content" to JsonPrimitive(ask))))),
        ))
        val res = httpJson("https://api.anthropic.com/v1/messages", head + ("x-api-key" to key), jsonBody(body))
        if (res["stop_reason"].str == "refusal") error("the model declined to read this song")
        val text = res["content"].list.firstOrNull { it["type"].str == "text" }["text"].str ?: error("no answer")
        val from = text.indexOf('{'); val to = text.lastIndexOf('}')
        if (from < 0 || to <= from) error("no answer")
        val j = JSON.parseToJsonElement(text.substring(from, to + 1))
        fun mood(x: String?) = x?.let { m -> MoodRules.ALL.firstOrNull { it.equals(m.trim(), true) } ?: MoodTag.pick(m) }.orEmpty()
        // Every mood's score; an answer in the old shape (one mood, a second) is taken as those two.
        var scores = (j["moods"] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
            MoodRules.ALL.firstOrNull { it.equals(k.trim(), true) }?.let { m -> v.dbl?.let { m to it } }
        }?.toMap().orEmpty()
        val sure = j["confidence"].dbl?.coerceIn(0.0, 1.0)
        if (scores.isEmpty()) scores = listOfNotNull(mood(j["mood"].str).takeIf { it.isNotEmpty() }?.let { it to (sure ?: 0.6) },
            mood(j["second"].str).takeIf { it.isNotEmpty() }?.let { it to 0.6 * (sure ?: 0.6) }).toMap()
        if (scores.isEmpty() && sure == null) error("no answer")
        return LyricsReading.fromScores(scores, (j["valence"].dbl ?: 0.0).coerceIn(-1.0, 1.0), (j["energy"].dbl ?: 0.5).coerceIn(0.0, 1.0),
            j["themes"].list.mapNotNull { it.str?.lowercase()?.replace(Regex("[^\\p{L}\\p{N} -]"), "")?.trim()?.takeIf { s -> s.isNotEmpty() } }.take(3),
            "ai", sure, j["meaning"].str.orEmpty(), version = LyricsMood.AI_VERSION)
    }

    /** The moods the AI scores from the words: all but Groovy, which only the sound can tell. */
    private val AI_MOODS = MoodRules.ALL.filter { it != "Groovy" }

    /** (8.4.3, the owner's) What the AI is told: the owner's own definitions of the moods, with songs of theirs as
     *  examples. The words lead Sad and Romantic, and Happy with the sound; Calm and Energetic are the sound's. */
    private val AI_SYSTEM = "You read a song's lyrics (with its title and artist) and judge the mood it carries for a " +
        "listener: what the singer means as a whole, not single words. Mind idioms, irony, a sad story told cheerfully or a " +
        "happy one told sadly, and whether the singer is looking back or speaking now. The moods, as the listener means them:\n" +
        "- Happy: happy themes: feeling good, sunshine, taking it easy, enjoying the moment, being yourself, hope. A song that " +
        "lists troubles but is about getting past them and being fine is Happy, not Sad (No Faker by mxmtoon, Livin Alright " +
        "by Surfaces, It's Ok by Imagine Dragons). Examples: Sunday Best and Shine On Top by Surfaces.\n" +
        "- Sad: loss, heartbreak, loneliness, hurting, despair, self-harm, someone who doesn't want you (Exhausted by chloe " +
        "moriondo, Sharpener and Dear by Cavetown, Die For You and SLOW DANCING IN THE DARK by Joji). Gentle, soft words " +
        "can be deeply sad, and a quiet sad song with a small hopeful line is still Sad, not Bittersweet (better and Banana " +
        "Bread by Cavetown).\n" +
        "- Bittersweet: happy and sad at once: sad themes that turn hopeful, sad words with a good meaning, looking back " +
        "fondly at something lost (Migraine and Next Semester by twenty one pilots, Hug All Ur Friends by Cavetown, Clouds " +
        "by Imagine Dragons, Another Round by K.Flay, First by mxmtoon, Cigarette Daydreams by Cage the Elephant). When a " +
        "song is overwhelmingly happy or overwhelmingly sad, score that one high and Bittersweet low. A song about pushing " +
        "through hard times, struggle and resilience to keep going and win is Focus first (Don't Forget Where You Came From); " +
        "it can be Bittersweet too, but score Focus high.\n" +
        "- Romantic: love, wanting someone, devotion, longing for a person, even when it's sad (Sanctuary by Joji, Basic by " +
        "Sigrid, Budapest by George Ezra, Violet by Bad Suns). Friendship isn't romantic: score Romantic low for songs about " +
        "friends or family.\n" +
        "- Friendship: songs about friends, a brother or sister, the people who stand by you and have your back, loyalty " +
        "and going through things together, not a romantic or sexual relationship (My Blood by twenty one pilots). Words " +
        "like love or holding on can be about a friend: score Friendship high and Romantic low then.\n" +
        "- Dreamy: poetic, metaphorical, surreal or euphoric imagery, hazy and floating (Black Mambo and Dreamland by Glass " +
        "Animals, Lazuli, Black Car and Become by Beach House, Sail to the Moon by Radiohead, Archipelago by Miike Snow). " +
        "Score it high only when that haze is the song's main feeling; low for songs that are plainly about something else " +
        "(30 Lives by Imagine Dragons, Bandito by twenty one pilots, All That You Need by Quinn XCII, Come Around by " +
        "Surfaces, The Night Will Always Win by Elbow, Judge, Jury and Executioner by Atoms for Peace).\n" +
        "- Focus: workout music and confidence boosters: a song whose whole point is to fire the listener up: self-belief, " +
        "swagger, feeling unstoppable, pushing through to win, never giving up, not a care in the world; something you'd " +
        "put on to lift weights or walk taller. Score it high only when that is what the song is mainly about (Believer, " +
        "Whatever It Takes, #1 and Kings by Imagine Dragons, Power by Ren, Collide by Jarren Benton, BAM by JAY-Z, I Ain't " +
        "Worried by OneRepublic, Don't Forget Where You Came From, I'm Gonna Be by Post Malone, still feel by half•alive). " +
        "Score it low (0.2 or less) for: a defiant breakup or standing up to an ex (Plot Twist by Sigrid); loss, " +
        "exhaustion, emptiness or breaking down, even with a line about pushing on (Rocks by Imagine Dragons, Lost It All " +
        "by Avenged Sevenfold); dark or cold songs about power, ambition or being above others (Gods Don't Pray by Imagine " +
        "Dragons); thoughtful songs about life, wisdom or growing up (Two Kinds of Happiness by The Strokes, TIME 2 by " +
        "half•alive); faith, hope or love songs (Higher Ground by Imagine Dragons, Champion of the World by Coldplay, " +
        "Number One by Balu Brigada). Never from everyday phrases.\n" +
        "- Calm and Energetic: how calm or charged the words themselves feel (the sound decides these, so score them lightly).\n" +
        "Happy and Sad are never both high. Score every one of these moods from 0 (not at all) to 1 (plainly); several can " +
        "be high: " + AI_MOODS.joinToString(", ") + ". Answer with JSON only, no other text: {\"moods\": {" +
        AI_MOODS.joinToString(", ") { "\"$it\": 0.0" } + "}, \"valence\": -1 (gloomy) to 1 (glad), \"energy\": 0 " +
        "(calm) to 1 (charged), \"themes\": up to 3 one-word themes in lower case, \"confidence\": 0 to 1, \"meaning\": " +
        "one short line (under 15 words) on what the song is about, without quoting it}."

    /** (8.4.27, the owner's) Put back the moods you chose yourself that Remove all moods took away: each song found by
     *  name and artist (wherever its file is now; else where it was, else its stream), unless it has a mood of yours
     *  again. Written into the file as a pick would be. How many came back. */
    fun restoreMine(): Int {
        val list = MineBackupRules.parse(Prefs.text(MineBackupRules.PREF))
        Prefs.setText(MineBackupRules.PREF, "")
        if (list.isEmpty()) return 0
        load()
        val songs = runCatching { moodSongs() }.getOrDefault(emptyList())
        val bySong = songs.associateBy { StreamLibraryRules.key(it) }
        val here = songs.mapNotNullTo(HashSet()) { pathOf(it) }
        var n = 0
        for (m in list) {
            val t = bySong[m.song]
            // (9.0.4) the very file or stream it was first: another song of the same name isn't it
            val p = m.path.takeIf { it in here } ?: t?.let { pathOf(it) } ?: m.path.takeIf { it.isNotEmpty() && synchronized(lock) { known.containsKey(it) } }
                ?: m.song.takeIf { it.isNotEmpty() }?.let { StreamLibraryRules.MOOD_KEY + it } ?: continue
            val e = synchronized(lock) { known[p] } ?: MoodEntry(mtime = if (isStream(p)) 1L else 0L, song = m.song)
            if (e.own.isNotEmpty()) continue
            // (8.4.37) yours for good, also the ones once picked "until a rescan"
            val mood = m.picked.ifEmpty { m.soft }
            var now = e.copy(picked = mood, soft = "", song = e.song.ifEmpty { m.song })
            if (mood != e.inFile && canWrite(p) && !Music.inUse(p) && runCatching { writeMoodTo(p, mood) }.getOrDefault(false))
                now = now.copy(mtime = modifiedOf(p) ?: now.mtime, inFile = mood)
            synchronized(lock) { known[p] = now }
            n++
        }
        runCatching { save() }
        Music.scope.launch { version++ }
        return n
    }

    // ---- your own mood for a song (Tagger) ----

    /** Give songs moods of your own (null: take them off, so they're worked out again): exactly those, kept in the app,
     *  and written into the files that can be written (on the PC all of yours; on the phone the app's own downloads).
     *  The songs that sound most like them, and their artists' other songs, learn a little from it (see [learn]). */
    fun pick(tracks: List<Track>, moods: List<String>?, forGood: Boolean = true) =
        pick(tracks, moods?.distinct()?.filter { it.isNotBlank() }?.ifEmpty { null }?.joinToString(";"), forGood)

    /** mood: one mood, or several joined with ";" ("Happy;Party"). (8.4.37, the owner's) Always kept for good: no scan,
     *  rescan or reset ever changes them (forGood is no longer a choice; "until a rescan" was 8.4.3 to 8.4.36). */
    @Suppress("UNUSED_PARAMETER")
    fun pick(tracks: List<Track>, mood: String?, forGood: Boolean = true) {
        load()
        val paths = tracks.mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
        if (paths.isEmpty()) { Music.toast("Only songs in your library can have a mood: your files, downloads, favorites, playlists and songs you put in with Add to My Library"); return }
        Music.bg({ pickNow(paths, mood) }) { r, _ ->
            version++
            val (wrote, skipped) = r ?: (0 to 0)
            Music.toast((if (mood == null) "Mood taken off" else if (';' in mood) "Moods: ${mood.replace(";", ", ")}" else "Mood: $mood") +
                (if (mood != null) ", kept for good" else "") +
                (if (wrote > 0) " (written into ${"%,d".format(wrote)} file${if (wrote != 1) "s" else ""})" else "") +
                (if (skipped > 0) ". The playing song's file is left as it is" else ""))
        }
    }

    /** (blocking) The picking itself: each song given mood (into its file too, but the playing one's), and saved.
     *  How many files were written, and how many left (playing). */
    private fun pickNow(paths: List<Pair<String, Track>>, mood: String?): Pair<Int, Int> {
        val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
        var wrote = 0; var skipped = 0
        for ((p, t) in paths) {
            val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue
            val e = fresh(p, t, m)
            var now = e.copy(picked = mood.orEmpty(), soft = "")
            // Into the file: the new mood, or (taken off) the file's MOOD if it was this one, so it's worked out again.
            val change = when {
                mood != null -> mood.takeIf { it != e.inFile }
                e.inFile.isNotEmpty() && e.inFile == e.own -> ""
                else -> null
            }
            if (change != null && canWrite(p)) {
                if (p == playing) skipped++
                else if (runCatching { writeMoodTo(p, change) }.getOrDefault(false)) {   // only the mood changes
                    wrote++
                    // Not for good: what's in the file counts as the app's own, so a rescan can replace it
                    now = now.copy(mtime = modifiedOf(p) ?: m, inFile = change,
                        wrote = if (mood == null) "" else now.wrote)
                }
            }
            synchronized(lock) { known[p] = now }
        }
        // Your fix teaches the songs that sound like it, and the artist's others, a little (see [learn]).
        runCatching { learn() }.onFailure { Crashes.caught(it) }
        save()
        return wrote to skipped
    }

    /** (8.4.55, the owner's: mood examples made on the phone, synced) (blocking) The mood examples that came from the
     *  other device with a sync, given to the songs here as if made here: a "wrong" one's moods picked, a "right" one
     *  looked right. Before the moods are sent back, so the other device gets them too. How many songs. */
    fun takeExamples(came: List<MoodExampleRules.Example>): Int {
        if (came.isEmpty()) return 0
        // the file for Claude (the PC's mood-examples.json) saved again with them, and the screens told
        runCatching { MoodExamples.saveForClaude(); MoodExamples.touched() }.onFailure { Crashes.caught(it, "Mood examples: the file for Claude") }
        load()
        val byKey = HashMap<Pair<String, String>, MutableList<Pair<String, Track>>>()
        for (t in runCatching { moodSongs() }.getOrDefault(emptyList())) {
            val p = pathOf(t) ?: continue
            if (t.title.isBlank()) continue
            byKey.getOrPut(statsKey(t.title, t.artist)) { ArrayList() } += p to t
        }
        // (9.0.4) each only to the song it's about: not to another of that name on another album ([MoodExampleRules.Lookup])
        val look = MoodExampleRules.Lookup(MoodExamples.own())
        fun songsOf(e: MoodExampleRules.Example) = byKey[e.song].orEmpty().filter { (_, t) -> look.find(t)?.key == e.key }
        var n = 0
        val right = ArrayList<Track>()
        for ((moods, list) in came.filter { !it.right }.groupBy { MoodExampleRules.moodsOf(it) }) {
            if (moods.isEmpty()) continue
            val paths = list.flatMap { songsOf(it) }.distinctBy { it.first }
            if (paths.isEmpty()) continue
            pickNow(paths, moods.joinToString(";")); n += paths.size
        }
        for (e in came.filter { it.right }) songsOf(e).let { l -> right += l.map { it.second }; n += l.size }
        if (right.isNotEmpty()) runCatching { looksRightAll(right) }
        if (n > 0) { examplesTaken++; Music.scope.launch { version++ } }
        return n
    }

    // ---- moods into the files ----

    /** Whether moods are written into the files: as you set it, else on once a Full scan has gone through every song. */
    fun writeOn(): Boolean = false   // only Scan moods writes moods into the files now

    /** Count the files waiting for their mood, in the background (0 when writing is off). */
    fun recount() {
        if (!writeOn()) { toWrite = 0; return }
        Music.bg({ writable().size }) { n, _ -> toWrite = n ?: 0 }
    }

    /** Whether the app may change the file: on the PC any of yours; on the phone only its own downloads. */
    private fun canWrite(path: String) = !isStream(path) && runCatching { FileTags.canWrite(path) }.getOrDefault(false)

    /** (blocking) The songs whose mood should go into their file: a mood that's read (not only a guess from the
     *  genre), not what the file says already, and a file the app may change. */
    private fun writable(): List<Pair<String, String>> {
        load()
        val out = ArrayList<Pair<String, String>>()
        val seen = HashSet<String>()
        for (t in runCatching { moodSongs() }.getOrDefault(emptyList())) {
            val p = pathOf(t) ?: continue
            val e = synchronized(lock) { known[p] } ?: continue
            if (!e.looked || !(e.heard || e.own.isNotEmpty() || e.kept.isNotEmpty())) continue
            // Yours (one or several) as you picked them, else every mood worked out (main first, joined with ";"), so
            // the file carries them all: your other device and other apps read the same moods, not just the main one
            val m = e.own.ifEmpty { scored(t).take(MoodRules.MOST_TAGGED).joinToString(";") { it.first } }.ifEmpty { null } ?: continue
            if (m == e.inFile || !seen.add(p)) continue
            if (canWrite(p)) out += p to m
        }
        return out
    }

    /** What Write moods into the files (the Moods tab's button) has to go on. Of your songs whose files have no moods
     *  in them: ready, the ones the app has moods for (it heard them, or you picked their moods) and may write, each
     *  with its moods; locked, how many of those the app isn't allowed to change; unknown, how many have no moods
     *  worked out yet (not scanned). A file that has moods already is never in any of these: it keeps them. */
    class FillCheck(val ready: List<Pair<String, String>>, val locked: Int, val unknown: Int)

    /** (blocking) */
    fun fillCheck(): FillCheck {
        load()
        val ready = ArrayList<Pair<String, String>>()
        var locked = 0; var unknown = 0
        for ((p, t) in moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }) {
            val e = synchronized(lock) { known[p] }
            if (e != null && e.inFile.isNotBlank() && !e.wiped) continue   // it has moods: kept as they are
            val m = if (e == null || !(e.heard || e.full || e.own.isNotEmpty() || e.kept.isNotEmpty())) "" else runCatching { moodsFor(t, e) }.getOrDefault("")
            when {
                m.isEmpty() -> unknown++
                !canWrite(p) -> locked++
                else -> ready += p to m
            }
        }
        return FillCheck(ready, locked, unknown)
    }

    /** (blocking) The songs whose files hold other moods than the app has worked out since (a later scan, a change
     *  of yours), each with the app's moods, for files the app may write. Write moods into the files leaves these as
     *  they are; Overwrite the moods that differ (the Moods tab), asked for by hand and confirmed, replaces them. */
    fun differing(): List<Pair<String, String>> {
        load()
        val out = ArrayList<Pair<String, String>>()
        for ((p, t) in moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }) {
            val e = synchronized(lock) { known[p] } ?: continue
            if (e.inFile.isBlank() || !(e.heard || e.full || e.picked.isNotEmpty() || e.kept.isNotEmpty())) continue
            val m = runCatching { moodsFor(t, e) }.getOrDefault("")
            if (m.isNotEmpty() && m != e.inFile && canWrite(p)) out += p to m
        }
        return out
    }

    /** What the button says when there is nothing it can write. */
    fun nothingToFill(c: FillCheck): String = "Nothing to write: " + when {
        c.locked > 0 -> "%,d file%s without moods can't be changed by the app (not allowed to write there)".format(c.locked, if (c.locked != 1) "s" else "") +
            if (c.unknown > 0) ", and %,d song%s not scanned yet".format(c.unknown, if (c.unknown != 1) "s are" else " is") else ""
        c.unknown > 0 -> "the %,d song%s without moods in %s file%s %s not scanned yet. Scan moods works them out".format(c.unknown,
            if (c.unknown != 1) "s" else "", if (c.unknown != 1) "their" else "its", if (c.unknown != 1) "s" else "", if (c.unknown != 1) "are" else "is")
        else -> "every file has its moods in it already"
    }

    /** How many files the Moods tab's Write moods into the files would fill in (songs with moods worked out and none in their files). */
    fun toFill(): Int = runCatching { fillCheck().ready.size }.getOrDefault(0)

    /** Write the songs' moods into their files' MOOD tags, in the background (the playing song's waits till next time).
     *  scannedOnly: the Moods tab's own button, pressed by hand: just the scanned songs whose files have no moods in
     *  them yet (a file that has moods keeps them), nothing scanned. */
    fun writeFiles(scannedOnly: Boolean = false, differingOnly: Boolean = false) {
        if (writing || running) return   // not while songs are being heard (a file isn't rewritten while it's read)
        writing = true
        Music.bg({
            keepBefore(if (differingOnly) "Overwrite the moods that differ" else "Write moods into the files")
            var done = 0; var failed = 0
            // (9.1.3, the owner's: "one song that refuses to let me write the moods into its file") the song in the player,
            // paused too, was left out without a word, every time: now it's said, and written once another song plays
            val waits = ArrayList<String>()
            // Why a file couldn't be written, counted: said afterwards, and noted in full (Settings › Problems), so a
            // failure is never just a number
            val whys = LinkedHashMap<String, Int>()
            val examples = ArrayList<String>()
            val check = if (scannedOnly) fillCheck() else null
            val list = if (differingOnly) differing() else check?.ready ?: writable()
            // (the button always answers: with nothing it can write, it says why)
            if (check != null && list.isEmpty()) Music.scope.launch { Music.toast(nothingToFill(check)) }
            Music.scope.launch { writeProgress = 0 to list.size; writeLeft = null }
            val writeBegan = System.currentTimeMillis()
            for ((p, m) in list) {
                if (Music.inUse(p)) { waits += p; continue }
                if ((done + failed) % 10 == 0) { val d = done + failed
                    val spent = (System.currentTimeMillis() - writeBegan) / 1000.0
                    val wl = if (d < 10) null else ((list.size - d) * spent / d).toLong()
                    if (d >= 10) rate(RATE_WRITE, spent / d)
                    Music.scope.launch { writeProgress = d to list.size; writeLeft = wl } }
                val wrote = runCatching { writeMoodTo(p, m) }
                if (wrote.isFailure || wrote.getOrNull() != true) {
                    val why = MoodWriteRules.why(wrote.exceptionOrNull()?.message, p)
                    whys[why] = (whys[why] ?: 0) + 1
                    if (examples.size < 4) examples += runCatching { FileTags.nameOf(p) }.getOrNull() ?: MoodWriteRules.fileName(p)
                }
                if (wrote.getOrDefault(false)) {   // only the mood changes, never the album or artist
                    done++
                    // The file changed because of us: remember its new time, so it isn't read again for it.
                    val mt = runCatching { modifiedOf(p) }.getOrNull()
                    synchronized(lock) { known[p]?.let { e -> known[p] = e.copy(mtime = mt ?: e.mtime, inFile = m, wrote = m) } }
                } else failed++
                if (done > 0 && done % 50 == 0) save()
            }
            save()
            if (failed > 0) runCatching { Crashes.note(MoodWriteRules.note(failed, whys, examples)) }
            whenFree(waits, false)
            Triple(done, failed, MoodWriteRules.said(whys)) to MoodWriteRules.waits(waits.map { titleOf(it) }, "moods")
        }) { r, _ ->
            writing = false; toWrite = 0; version++
            val (done, failed, why) = r?.first ?: Triple(0, 0, "")
            val waits = r?.second.orEmpty()
            if (done > 0 || failed > 0) Music.toast("Moods written into ${"%,d".format(done)} file${if (done != 1) "s" else ""}" +
                (if (failed > 0) " (${"%,d".format(failed)} couldn't be written: $why. More in Settings › Problems)" else "") + (if (waits.isNotEmpty()) ". $waits" else ""))
            else if (waits.isNotEmpty()) Music.toast(waits)
        }
    }
    private fun titleOf(p: String): String = runCatching { moodSongs().firstOrNull { pathOf(it) == p }?.title }.getOrNull() ?: "A song"

    // ---- (9.1.3) files that were in the player when they were to be written: written once they're out of it ----
    private val waiting = java.util.concurrent.ConcurrentHashMap<String, Boolean>()   // path: only its words' reading
    @Volatile private var watching = false
    private fun whenFree(paths: List<String>, onlyWords: Boolean) {
        for (p in paths) waiting.merge(p, onlyWords) { a, b -> a && b }
        if (watching || waiting.isEmpty()) return
        watching = true
        Music.scope.launch {
            try {
                var looks = 0
                while (waiting.isNotEmpty() && looks++ < 720) {   // (three hours; what is left then waits for the button, or the next sync)
                    kotlinx.coroutines.delay(FREE_MS)
                    if (writing || running || wordsRunning) continue
                    val free = waiting.filterKeys { !Music.inUse(it) }
                    if (free.isEmpty()) continue
                    free.keys.forEach { waiting.remove(it) }
                    val done = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching {
                        val byPath = moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.toMap()
                        val n = free.entries.groupBy({ it.value }, { it.key }).entries.sumOf { (only, ps) ->
                            writeTaken(ps.mapNotNull { p -> byPath[p]?.let { p to it } }, moods = !only, words = true) }
                        if (n > 0) save()
                        n
                    }.onFailure { Crashes.caught(it, "Moods into the files, after the song") }.getOrDefault(0) }
                    if (done > 0) version++
                }
            } finally { watching = false }
        }
    }
    /** How often it's looked whether they're out of the player (shorter in the tests). */
    @Volatile var FREE_MS = 15_000L

    // ---- (9.1.3, the owner's) Write the words read into the files (the Moods tab) ----
    /** While writing: it's the words' readings, not the moods. */
    var writingWords by mutableStateOf(false)
        private set
    @Volatile private var writeStop = false
    fun stopWriting() { writeStop = true }

    /** What the words of your songs say (MOOD_LYRICS), read here or brought by a sync, written into the files that haven't
     *  got it: a sync gave them to the app only. Nothing is read again, and no mood changes. */
    fun writeWordsRead() {
        if (writing || running || wordsRunning || removing != null) { Music.toast("Wait for the scan that's running to finish first"); return }
        writing = true; writingWords = true; writeStop = false; writeProgress = 0 to 0; writeLeft = null
        Music.bg({
            load()
            val list = moodSongs().mapNotNull { pathOf(it) }.distinct().filter { p -> !isStream(p) &&
                synchronized(lock) { known[p] }?.let { it.lyr.isNotEmpty() && !it.lyrInFile } == true }
            var done = 0; var failed = 0
            val whys = LinkedHashMap<String, Int>(); val examples = ArrayList<String>(); val waits = ArrayList<String>()
            val began = System.currentTimeMillis()
            for ((i, p) in list.withIndex()) {
                if (writeStop) break
                if (i % 10 == 0) {
                    val left = if (i < 10) null else ((list.size - i) * (System.currentTimeMillis() - began) / 1000.0 / i).toLong()
                    Music.scope.launch { writeProgress = i to list.size; writeLeft = left }
                }
                if (Music.inUse(p)) { waits += p; continue }
                val e = synchronized(lock) { known[p] } ?: continue
                val ok = runCatching { if (!canWrite(p)) error("the app isn't allowed to change it") else writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to e.lyr)) }
                if (ok.getOrDefault(false)) {
                    done++
                    val mt = runCatching { modifiedOf(p) }.getOrNull()
                    synchronized(lock) { known[p] = (known[p] ?: e).copy(mtime = mt ?: e.mtime, lyrInFile = true) }
                    if (done % 50 == 0) save()
                } else {
                    failed++
                    val why = MoodWriteRules.why(ok.exceptionOrNull()?.message, p)
                    whys[why] = (whys[why] ?: 0) + 1
                    if (examples.size < 4) examples += runCatching { FileTags.nameOf(p) }.getOrNull() ?: MoodWriteRules.fileName(p)
                }
            }
            save()
            if (failed > 0) runCatching { Crashes.note(MoodWriteRules.note(failed, whys, examples, "What the words say")) }
            whenFree(waits, true)
            MoodWriteRules.wordsSaid(done, failed, MoodWriteRules.said(whys), writeStop) +
                MoodWriteRules.waits(waits.map { titleOf(it) }, "words").let { if (it.isNotEmpty()) ". $it" else "" }
        }) { said, err ->
            writing = false; writingWords = false; version++
            if (err != null) Crashes.caught(err, "Words into the files")
            Music.toast(said ?: "Something went wrong writing them (Settings › Problems)")
        }
    }

    // ---- backups ----

    /** (blocking) Every song's moods for a backup, by song (title, artist, album, length), not by file. */
    fun backup(forSync: Boolean = false): String {
        load()
        val out = ArrayList<MoodBackupSong>()
        val seen = HashSet<String>()
        for (t in runCatching { moodSongs() }.getOrDefault(emptyList())) {
            val p = pathOf(t) ?: continue
            if (!seen.add(p)) continue
            // (8.4.55, the owner's: a few songs kept other moods than the PC's after a sync) a sync sends every song,
            // one with no moods too (and one never read here): the other device then has none for it either
            val e = synchronized(lock) { known[p] } ?: if (forSync) MoodEntry() else continue
            // only a guess from the genre: nothing to keep ((8.4.23) a sync sends it too: the other device then shows
            // exactly the moods this one does)
            if (!forSync && !(e.heard || e.confirmed.isNotEmpty() || e.kept.isNotEmpty() || e.lyr.isNotEmpty())) continue
            val j = judged(t)
            val s = j.moods
            if (!forSync && s.isEmpty() && e.lyr.isEmpty()) continue
            out += MoodBackupSong(t.title, t.artist, t.album, t.duration, s.map { it.first }, if (s.isEmpty()) 0.0 else j.confidence, e.full,
                e.picked.isNotEmpty(), e.sound, e.lyr, e.tidalBpm, e.tempoAt, e.bpmHeard)   // (8.4.2: only your own picks, not moods found in a file, go as yours)
        }
        return JSON.encodeToString(ListSerializer(MoodBackupSong.serializer()), out)
    }

    /** (9.1.3) Check phone and PC ([MoodCheck]): every song here once (its file, or its stream), with the moods it shows. */
    fun shownList(): List<Pair<String, MoodBackupSong>> {
        load()
        return moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }.map { (p, t) ->
            val e = synchronized(lock) { known[p] }
            val j = judge(t, p)   // (worked out now, not as remembered: moods may just have been given here)
            p to MoodBackupSong(t.title, t.artist, t.album, t.duration, j.moods.map { it.first }, if (j.moods.isEmpty()) 0.0 else j.confidence,
                picked = e?.picked?.isNotEmpty() == true)
        }
    }

    /** (blocking, 9.1.3) Make them match ([MoodCheck]): these songs here given exactly the leading device's moods, as a
     *  sync gives them ([applyRestored]), and written into their files. */
    fun takeMain(songs: List<Pair<String, MoodBackupSong>>) {
        load()
        val byPath = moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.toMap()
        val taken = ArrayList<Pair<String, Track>>()
        for ((p, b) in songs) {
            val t = byPath[p] ?: continue
            val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue
            synchronized(lock) {
                val e = known[p] ?: MoodEntry()
                known[p] = e.copy(mtime = m, heard = true, len = t.duration, picked = if (b.picked) b.moods.joinToString(";") else "", soft = "",
                    kept = b.moods, keptSure = b.sure, main = true, rules = RULES_NOW, looked = e.looked && e.mtime == m)
            }
            taken += p to t
        }
        if (taken.isEmpty()) return
        runCatching { writeTaken(taken) }.onFailure { Crashes.caught(it, "Moods: made to match") }
        save()
        Music.scope.launch { version++ }
    }

    /** (8.4.21) What became of the other device's moods at the last sync, in words ("" none yet). */
    @Volatile var lastOutcome: String = ""
    @Volatile private var justSynced = false
    /** (9.0.5) The songs behind the moods that differ from the main device's, as of the last sync, by name ("": never looked). */
    var whyApart by mutableStateOf("")
        private set
    private const val WHY_APART = "sync_moods_why_apart"   // (this device's own: "sync_" stays here)
    fun whyApartText(): String = whyApart.ifEmpty { Prefs.text(WHY_APART) }

    /** A backup's moods, kept to be given to the songs here once they're read (after the app starts again). */
    fun restoreLater(text: String, fromSync: Boolean = false) {
        // (8.4.21) a sync's moods turned away are said why (it used to be silent)
        fun no(why: String) { lastOutcome = why; runCatching { Crashes.note(why) }; Music.scope.launch { Music.toast(why) } }
        val list = runCatching { JSON.decodeFromString(ListSerializer(MoodBackupSong.serializer()), text) }.getOrNull() ?: return
        if (fromSync && list.isEmpty()) { no(MoodMatchRules.NONE_SENT); return }
        if (fromSync) {
            // Moods only come across with Moods match on (Settings › Remote & sync), and only to the device that isn't
            // its main one. It is apart from Tags match: the tags can follow one device and the moods the other. (Asked
            // for outright, so it also brings moods back to a device where Remove all moods was used.)
            if (!MoodMatch.takes) {
                // (8.4.11, the owner's: the PC's scan never reached the phone, the main device) the main device takes the
                // other's moods only for songs that have none here yet (not heard, nor read, nor set here): its own lead
                if (!MoodMatch.on) { lastOutcome = MoodMatchRules.OFF; return }
                snapshot(); mainFile.delete(); fillFile.writeText("1"); justSynced = true
                writeAtomic(restoreFile, text)
                return
            }
            snapshot()   // what the moods were, so Undo last sync can put them back
            mainFile.writeText("1"); fillFile.delete(); justSynced = true
        } else { mainFile.delete(); fillFile.delete() }
        writeAtomic(restoreFile, text)
    }

    /** The other device is the main one (Tags & covers match) and these moods came from it: its moods win. */

    // ---- (8.4, the owner's) safe rescans: the last big change can be undone ----
    private val beforeChange get() = File(Music.ctx.filesDir, "moods-before-change.json")
    private const val UNDO_WHAT = "moods_undo_what"
    private const val UNDO_AT = "moods_undo_at"
    /** How long the last change can be undone (a week). */
    const val UNDO_DAYS = 7

    /** (blocking) The moods as they are, kept aside before a scan you started, an overwrite of the files or a reset,
     *  so [undoChange] can put them back. what: the change, in words ("Scan moods"). */
    private fun keepBefore(what: String) {
        runCatching {
            load(); save()
            // (8.4.27) every song's moods as they are, the streamed library songs' too (they're in a file of their own)
            val all = synchronized(lock) { MoodStore(known.toMap(), artists.toMap(), bias.toMap(), ok.toList()) }
            writeAtomic(beforeChange, JSON.encodeToString(MoodStore.serializer(), all))
            Prefs.setText(UNDO_WHAT, what); Prefs.setText(UNDO_AT, (System.currentTimeMillis() / 1000).toString())
        }.onFailure { Crashes.caught(it) }
    }

    /** The last change that can be undone and when (seconds), or null. */
    fun undoable(): Pair<String, Long>? = runCatching {
        val what = Prefs.text(UNDO_WHAT); val at = Prefs.text(UNDO_AT).toLongOrNull() ?: 0L
        if (what.isEmpty() || !beforeChange.isFile || System.currentTimeMillis() / 1000 - at > UNDO_DAYS * 86_400L) null else what to at
    }.getOrNull()

    /** Undo the last change ([keepBefore]): every song's moods as they were, and the files it changed given back the
     *  moods they had (not the song playing, and only files the app may change). done: how many files, -1 if it couldn't. */
    fun undoChange(done: (Int) -> Unit) {
        if (running || wordsRunning || writing) { Music.toast("Wait for the scan that's running to finish first"); return }
        Music.bg({
            val before = readText(beforeChange)?.let { runCatching { JSON.decodeFromString(MoodStore.serializer(), it) }.getOrNull() }
            if (before == null) -1 else {
                load()
                val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
                val songs = HashMap(before.songs)
                var files = 0
                for ((p, old) in before.songs) {
                    val now = synchronized(lock) { known[p] } ?: continue
                    if (now.inFile == old.inFile || p == playing || !canWrite(p)) continue
                    if (runCatching { writeMoodTo(p, old.inFile) }.getOrDefault(false)) {
                        files++
                        songs[p] = old.copy(mtime = runCatching { modifiedOf(p) }.getOrNull() ?: old.mtime)
                    }
                }
                synchronized(saving) {
                    synchronized(lock) {
                        known.clear(); known.putAll(songs); artists.clear(); artists.putAll(before.artists)
                        bias.clear(); bias.putAll(before.bias); ok.clear(); ok.addAll(before.ok)
                    }
                }
                save()
                beforeChange.delete(); Prefs.setText(UNDO_WHAT, "")
                files
            }
        }) { r, _ -> version++; done(r ?: -1) }
    }
    // ---- (8.4.13, the owner's) Back up moods / Restore backup: the moods and words' readings of every song, kept aside ----

    /** One song in the moods backup: found again by its file, else by title, artist, length and album. mood: its MOOD tag
     *  (one or more joined with ";"), lyr: its words' reading (MOOD_LYRICS), appOwn: that mood was the app's own (a scan
     *  put it there), so a later scan may still change it; otherwise it stays as it is, like any mood in a file. */
    @Serializable
    internal data class BackedUp(val path: String, val title: String, val artist: String, val album: String = "", val duration: Double = 0.0,
                                 val mood: String = "", val lyr: String = "", val appOwn: Boolean = false)

    private val moodBackup get() = File(Music.ctx.filesDir, "moods-backup.json")
    private const val BACKUP_AT = "moods_backup_at"
    private const val BACKUP_N = "moods_backup_n"

    /** What Back up moods or Restore backup is doing ("" nothing). */
    var backupNow by mutableStateOf("")
        private set

    /** The last moods backup: how many songs and when (seconds), or null when there's none. */
    fun lastBackup(): Pair<Int, Long>? = runCatching {
        if (!moodBackup.isFile) null else (Prefs.text(BACKUP_N).toIntOrNull() ?: 0) to (Prefs.text(BACKUP_AT).toLongOrNull() ?: moodBackup.lastModified() / 1000)
    }.getOrNull()

    /** The better of two words' readings: the AI's, then the newest reader's ([LyricsReading.rank]); a tie goes to [a]. */
    private fun betterWords(a: String, b: String): String {
        if (a.isEmpty()) return b
        if (b.isEmpty()) return a
        return if ((LyricsReading.parse(b)?.rank ?: 0) > (LyricsReading.parse(a)?.rank ?: 0)) b else a
    }

    /** Back up moods: every song's moods and words' reading as they are in its file now (the app's own where the file
     *  holds none, or couldn't be read), kept on this device. Replaces the last backup. */
    fun backUpMoods() {
        if (backupNow.isNotEmpty()) return
        backupNow = "Backing up moods…"
        Music.bg({
            load()
            val songs = moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
            val out = ArrayList<BackedUp>()
            for ((i, pt) in songs.withIndex()) {
                val (p, t) = pt
                if (i % 50 == 0) Music.scope.launch { backupNow = "Backing up moods… %,d of %,d".format(i, songs.size) }
                val e = synchronized(lock) { known[p] }
                val (fm, fw) = fileMoods(p) ?: ("" to "")
                val mood = fm.ifEmpty { e?.inFile.orEmpty() }
                val lyr = betterWords(fw, e?.lyr.orEmpty())
                if (mood.isEmpty() && lyr.isEmpty()) continue
                out += BackedUp(p, t.title, t.artist, t.album, t.duration, mood, lyr, appOwn = e != null && e.wrote.isNotEmpty() && e.wrote == mood)
            }
            if (out.isEmpty()) -1 else {
                writeAtomic(moodBackup, JSON.encodeToString(ListSerializer(BackedUp.serializer()), out))
                Prefs.setText(BACKUP_N, out.size.toString()); Prefs.setText(BACKUP_AT, (System.currentTimeMillis() / 1000).toString())
                out.size
            }
        }) { n, err ->
            backupNow = ""; version++
            Music.toast(when {
                err != null || n == null -> "Couldn't back up the moods: ${err?.message ?: "something went wrong"}"
                n < 0 -> "Nothing to back up: no song has moods yet"
                else -> "Moods backed up: %,d song%s (their moods and words' readings)".format(n, if (n != 1) "s" else "")
            })
        }
    }

    /** Restore backup: the last backup's moods and words' readings put back, into the songs' files (where the app may
     *  change them; not the song playing) and into the app. A file that holds no mood in the backup keeps its own, and
     *  an AI reading is never replaced by an older reader's. Undo puts things back as they were before. */
    fun restoreMoodsBackup() {
        if (backupNow.isNotEmpty() || running || wordsRunning || writing) { Music.toast("Wait for the scan that's running to finish first"); return }
        backupNow = "Restoring the moods backup…"
        Music.bg({
            val saved = readText(moodBackup)?.let { runCatching { JSON.decodeFromString(ListSerializer(BackedUp.serializer()), it) }.getOrNull() }
            if (saved == null) Triple(-1, 0, 0) else {
                load()
                keepBefore("Restore the moods backup")
                val songs = moodSongs().mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
                val byPath = saved.associateBy { it.path }
                // songs whose file moved or was renamed: found by title, artist, length and album
                val rest = songs.filter { it.first !in byPath }
                val asBackup = saved.map { MoodBackupSong(it.title, it.artist, it.album, it.duration, listOf(it.path), lyrics = it.lyr) }
                val other = MoodBackup.match(asBackup, rest.map { (p, t) -> MoodSongHere(p, t.title, t.artist, t.album, t.duration) })
                    .mapValues { (_, b) -> byPath[b.moods[0]] }
                val playing = runCatching { Music.current()?.let { pathOf(it) } }.getOrNull()
                var done = 0; var skipped = 0; var files = 0
                for ((i, pt) in songs.withIndex()) {
                    val (p, t) = pt
                    if (i % 25 == 0) Music.scope.launch { backupNow = "Restoring the moods backup… %,d of %,d".format(i, songs.size) }
                    val b = byPath[p] ?: other[p] ?: continue
                    val cur = fileMoods(p)
                    val e = synchronized(lock) { known[p] } ?: MoodEntry()
                    val mood = b.mood.ifEmpty { cur?.first ?: e.inFile }
                    val lyr = betterWords(b.lyr, e.lyr)
                    var moodIn = cur?.first ?: e.inFile
                    var lyrIn = cur != null && cur.second.isNotEmpty() && cur.second == lyr
                    if (cur != null && p != playing && canWrite(p)) {
                        if (mood.isNotEmpty() && mood != cur.first && runCatching { writeMoodTo(p, mood) }.getOrDefault(false)) { moodIn = mood; files++ }
                        if (lyr.isNotEmpty() && !lyrIn && runCatching { writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to lyr)) }.getOrDefault(false)) lyrIn = true
                    } else if (p == playing || cur == null) skipped++
                    val mt = runCatching { modifiedOf(p) }.getOrNull() ?: e.mtime
                    synchronized(lock) {
                        known[p] = e.copy(mtime = mt, looked = cur != null || e.looked, inFile = moodIn,
                            wrote = if (b.appOwn && moodIn == mood) mood else if (moodIn == e.inFile) e.wrote else "",
                            lyr = lyr, lyrInFile = lyrIn, lyrTried = if (lyr.isNotEmpty()) 0.0 else e.lyrTried, wiped = false)
                    }
                    done++
                    if (done % 100 == 0) save()
                }
                save()
                Triple(done, files, skipped)
            }
        }) { r, err ->
            backupNow = ""; version++
            val (done, files, skipped) = r ?: Triple(-1, 0, 0)
            Music.toast(when {
                err != null -> "Couldn't restore the moods backup: ${err.message}"
                done < 0 -> "There's no moods backup to restore"
                else -> "Moods backup restored: %,d song%s (%,d file%s changed)".format(done, if (done != 1) "s" else "", files, if (files != 1) "s" else "") +
                    (if (skipped > 0) ". %,d couldn't be changed now (playing, or couldn't be opened): restore again later for those".format(skipped) else "")
            })
        }
    }

    private val mainFile get() = File(Music.ctx.filesDir, "moods-restore-main")
    private val fillFile get() = File(Music.ctx.filesDir, "moods-restore-fill")   // (8.4.11) only songs with no moods here
    private val beforeSync get() = File(Music.ctx.filesDir, "moods-before-sync.json")

    /** (blocking) The moods as they are, kept aside before a sync changes them. */
    fun snapshot() {
        load(); save()
        runCatching { file.takeIf { it.isFile }?.copyTo(beforeSync, overwrite = true) }
        // (8.4.27) the streamed library songs' moods too (none: none to put back)
        runCatching { if (streamFile.isFile) streamFile.copyTo(beforeSyncStreams, overwrite = true) else beforeSyncStreams.delete() }
    }
    private val beforeSyncStreams get() = File(Music.ctx.filesDir, "stream-moods-before-sync.json")

    /** (blocking) Undo last sync: the moods put back as they were before it (and the ones it brought dropped). */
    fun undoSync(): Boolean {
        if (!beforeSync.isFile) return false
        synchronized(saving) {
            beforeSync.copyTo(file, overwrite = true)
            runCatching { if (beforeSyncStreams.isFile) beforeSyncStreams.copyTo(streamFile, overwrite = true) else streamFile.delete() }
            restoreFile.delete(); mainFile.delete(); fillFile.delete()
            synchronized(lock) { known.clear(); artists.clear(); bias.clear(); ok.clear(); loaded = false }
        }
        load()
        Music.scope.launch { version++ }
        return true
    }

    /** (blocking) The waiting backup's moods given to the songs here that match (title and artist, length, album).
     *  A song heard here already keeps its own unless the backup's is better (heard whole, or yours). The ones that
     *  matched nothing wait for the next scan of your folders. */
    private fun applyRestored() {
        val saved = runCatching { JSON.decodeFromString(ListSerializer(MoodBackupSong.serializer()), readText(restoreFile) ?: return) }.getOrNull()
        if (saved == null) { restoreFile.delete(); return }
        val fromMain = mainFile.isFile
        val fillOnly = !fromMain && fillFile.isFile
        // (8.4.21) the look at the files (started by the same auto()) finished first: it reads each song's entry and
        // writes it back, and done alongside it could put back a song's entry from before its moods were given here
        val waitFrom = System.currentTimeMillis()
        while ((lookRunning || running) && System.currentTimeMillis() - waitFrom < 10 * 60_000L) Thread.sleep(250)
        load()
        val songs = runCatching { moodSongs() }.getOrDefault(emptyList()).mapNotNull { t -> pathOf(t)?.let { it to t } }.distinctBy { it.first }
        if (songs.isEmpty()) return   // your music isn't read yet: next time
        val byPath = songs.toMap()
        val got = MoodBackup.match(saved, songs.map { (p, t) -> MoodSongHere(p, t.title, t.artist, t.album, t.duration) }, withEmpty = fromMain && MoodMatch.takes)
        var n = 0
        var tempos = 0   // (8.4.32) songs given the other device's look-up of Tidal's tempo (or moods)
        var mine0 = 0   // (8.4.21) songs left alone: they have moods of their own here (the main device)
        val taken = ArrayList<Pair<String, Track>>()   // Moods match: the songs given the main device's moods
        for ((p, b) in got) {
            val t = byPath[p] ?: continue
            val e = synchronized(lock) { known[p] }
            // The other device's reading of the words wins over this one's when it's better (the AI's over the word
            // reader's): a scan with the AI on the PC doesn't have to be done again on the phone
            val theirs = LyricsReading.parse(b.lyrics)
            val mine = e?.lyr?.takeIf { it.isNotEmpty() }?.let { LyricsReading.parse(it) }
            // (8.4.11) on the main device, only a song with nothing of its own here yet
            // (8.4.21, the owner's: the sync went through, but the PC's moods never showed on the phone) "nothing of its
            // own" was "never heard here": a song heard here that the rules gave no mood counted as having its own, so
            // the main device took nothing for most songs. Now it's a song with no mood here (none shown, none yours).
            val empty = e == null || (e.own.isEmpty() && e.confirmed.isEmpty() && judged(t).moods.isEmpty())
            if (fillOnly && !empty) { mine0++; continue }
            val wordsBetter = theirs != null && (mine == null || theirs.rank > mine.rank)
            // A song's moods here are only replaced when it has none of its own yet (or the other device's are yours), or the
            // other device is the main one (Tags & covers match). A better reading of the words alone no longer replaces
            // moods heard here: that's what made a sync swap good moods for fewer.
            val notYours = e?.picked.isNullOrEmpty()
            // (8.4.2, the owner's: the moods are edited on the main device) From the main device its moods always win,
            // over this device's own picks too (Tags match used to mark thousands of songs here as picked, freezing them)
            // (8.4.55) from the main device, every song: one it has no moods for has none here either
            val better = (fromMain && MoodMatch.takes) || b.moods.isNotEmpty() && ((fillOnly && empty) || ((notYours || b.picked) &&
                (e == null || (!e.heard && e.confirmed.isEmpty()) || (b.picked && e.picked.isEmpty()))))
            val words = wordsBetter   // its words' mood, read before
            // (8.4.32, the owner's) Tidal's tempo, looked up on the other device: not asked again here
            val tempo = e != null && TempoRules.takeOther(e.tempoAt, e.tidalBpm, b.tempoAt, b.tidalBpm)
            if (!better && !words && !tempo) continue
            val m = runCatching { modifiedOf(p) }.getOrNull() ?: continue
            val base = (e ?: MoodEntry()).let { if (words) it.copy(lyr = b.lyrics, lyrInFile = false) else it }
            synchronized(lock) {
                known[p] = (if (!better) base.copy(mtime = if (e == null) m else base.mtime, looked = e != null && base.looked)
                    else base.copy(mtime = m, sound = b.sound ?: base.sound, heard = true, full = b.full || base.full,
                    len = t.duration, picked = if (b.picked) b.moods.joinToString(";") else if (fromMain) "" else base.picked, kept = b.moods, keptSure = b.sure,
                    // (8.4.23, the owner's: "shouldn't the moods be the exact same") a mood picked here until a rescan
                    // (the quiz, Not this mood) went ahead of the main device's: from the main device, its moods win
                    soft = if (fromMain) "" else base.soft, main = fromMain,
                    rules = if (fromMain) RULES_NOW else base.rules,
                    looked = base.looked && base.mtime == m,
                    bpmHeard = if (b.sound != null) b.bpmHeard else base.bpmHeard)).let { x0 ->
                    // the other device's tempo look-up, and the tempo then checked against it (from the tempo as measured)
                    val x = if (tempo) x0.copy(tidalBpm = b.tidalBpm, tempoAt = b.tempoAt) else x0
                    if (!better && !tempo) x else x.sound?.let { s -> withTidalTempo(x, if (x.bpmHeard > 0) s.copy(bpm = x.bpmHeard) else s) } ?: x
                }
            }
            tempos++
            if (!better && !words) continue   // only the tempo: not counted as moods brought
            n++
            if (better && fromMain) taken += p to t
        }
        val used = got.values.toHashSet()
        val left = saved.filter { it !in used }
        if (left.isEmpty()) { restoreFile.delete(); mainFile.delete(); fillFile.delete() } else writeAtomic(restoreFile, JSON.encodeToString(ListSerializer(MoodBackupSong.serializer()), left))
        // Moods match: the main device's moods go into the files here too, straight away (no scan to tap)
        val wrote = if (fromMain && taken.isNotEmpty()) runCatching { writeTaken(taken) }.getOrDefault(0) else 0
        // (8.4.23, the owner's: "shouldn't the moods be the exact same") the songs that still show other moods than the
        // main device sent, and why, in Settings › Problems
        if (fromMain && justSynced) runCatching {
            val off = ArrayList<String>()
            for ((p, b) in got) {
                val t = byPath[p] ?: continue
                val shown = judge(t, p).moods.map { it.first }
                val sent = MoodRules.canonAll(b.moods).take(MoodRules.MOST_TAGGED)
                if (shown == sent) continue
                val e = synchronized(lock) { known[p] }
                val why = when {
                    e?.picked?.isNotEmpty() == true -> "picked here for good"
                    e?.own?.isNotEmpty() == true -> "picked here"
                    else -> "other"
                }
                off += "${t.title} · ${t.artist}: here ${shown.joinToString("/").ifEmpty { "none" }}, sent ${sent.joinToString("/")} ($why)"
            }
            if (off.isNotEmpty()) Crashes.note("Moods match: %,d song%s show other moods than the %s's: ".format(off.size, if (off.size != 1) "s" else "", MoodMatch.mainName) +
                off.take(15).joinToString("; "))
        }.onFailure { Crashes.caught(it, "Moods match: the check") }
        // (8.4.55, the owner's: "every single mood should be the exact same number") the songs with moods here that the
        // main device hasn't got (only on this device): they keep their own, so the counts can differ by those
        if (fromMain && justSynced) runCatching {
            val only = songs.filter { (p, t) -> p !in got && judge(t, p).moods.isNotEmpty() }.map { it.second }
            if (only.isNotEmpty()) Crashes.note(MoodMatchRules.onlyHere(only.size, MoodMatch.mainName, only.take(15).map { "${it.title} · ${it.artist}" }))
        }.onFailure { Crashes.caught(it, "Moods match: songs only here") }
        // (8.4.56, the owner's: "every single mood should be the exact same number") each mood's count here against the
        // main device's, as it sent them: the moods that differ, in Settings › Problems
        if (fromMain && justSynced) runCatching {
            val there = HashMap<String, Int>(); val here = HashMap<String, Int>()
            for (b in saved) for (m in MoodRules.canonAll(b.moods).distinct().take(MoodRules.MOST_TAGGED)) there[m] = (there[m] ?: 0) + 1
            for ((p, t) in songs) for (m in judge(t, p).moods.map { it.first }.distinct()) here[m] = (here[m] ?: 0) + 1
            val apart = MoodRules.ALL.filter { (here[it] ?: 0) != (there[it] ?: 0) }
            if (apart.isNotEmpty()) Crashes.note(MoodMatchRules.countsApart(apart.map { Triple(it, here[it] ?: 0, there[it] ?: 0) }, MoodMatch.mainName))
            // (9.0.5, the owner's: "can you check why?") every song behind it, by name: other moods than there, in the music
            // here only, or there only. Shown under Sync (Why the moods differ).
            fun sent(b: MoodBackupSong) = MoodRules.canonAll(b.moods).distinct().take(MoodRules.MOST_TAGGED)
            val behind = ArrayList<MoodMatchRules.Apart>()
            val taken2 = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<MoodBackupSong, Boolean>())
            for ((p, t) in songs) {
                val b = got[p]; val mine = judge(t, p).moods.map { it.first }.distinct()
                val twice = b != null && !taken2.add(b)   // (one song there, two here)
                val their = b?.let { sent(it) }
                if (their == null && mine.isEmpty() || their != null && !twice && their.toSet() == mine.toSet()) continue
                val called = "${t.title} · ${t.artist}" + (if (t.album.isNotBlank()) " (${t.album})" else "")
                behind += MoodMatchRules.Apart(called + if (twice) ", twice here" else "", mine, their)
            }
            for (b in saved) if (b !in taken2 && b.moods.isNotEmpty())
                behind += MoodMatchRules.Apart("${b.title} · ${b.artist}" + (if (b.album.isNotBlank()) " (${b.album})" else ""), null, sent(b))
            whyApart = MoodMatchRules.whyApart(behind, MoodMatch.mainName)
            Prefs.setText(WHY_APART, whyApart)
        }.onFailure { Crashes.caught(it, "Moods match: the counts") }
        if (n > 0 || tempos > 0) save()
        // (8.4.21) what became of the other device's moods, always said (a sync that gave none used to say nothing)
        val other = if (MoodMatch.here == "phone") "PC" else "phone"
        val said = if (fromMain || fillOnly) MoodMatchRules.outcome(n, wrote, other, saved.size, got.size, mine0, fillOnly)
            else if (n > 0) "Moods from your backup given to ${"%,d".format(n)} song${if (n != 1) "s" else ""}" else ""
        // said once, right after the sync that brought them (songs not matched wait in the file for later scans: not said again)
        if (justSynced) {
            justSynced = false
            lastOutcome = said
            if (fromMain || fillOnly) runCatching { Crashes.note(said) }
            if (said.isNotEmpty()) Music.scope.launch { version++; Music.toast(said) }
        } else if (n > 0) Music.scope.launch { version++; Music.toast(said) }
    }

    /** (blocking) Moods match: the moods just taken from the main device written into these songs' files (the ones
     *  the app may change; not the song playing, and not while a scan is hearing songs: Scan moods writes the rest).
     *  How many files. */
    private fun writeTaken(songs: List<Pair<String, Track>>, moods: Boolean = true, words: Boolean = false): Int {
        var wrote = 0
        val waits = ArrayList<String>()
        for ((p, t) in songs) {
            if (running || writing) break
            if (!canWrite(p)) continue
            if (Music.inUse(p)) { waits += p; continue }   // (9.1.3) the song in the player: once it's out of it
            // (9.1.3) what its words say goes into the file with its moods (words: also when its moods are in it already)
            fun wordsToo(x: MoodEntry): MoodEntry = if (x.lyr.isEmpty() || x.lyrInFile || !runCatching { writeTagsTo(p, null, mapOf(MoodTag.MOOD_LYRICS to x.lyr)) }.getOrDefault(false)) x
                else x.copy(lyrInFile = true, mtime = runCatching { modifiedOf(p) }.getOrNull() ?: x.mtime).also { synchronized(lock) { known[p] = it } }
            if (words) {
                val x = synchronized(lock) { known[p] } ?: continue
                if (wordsToo(x) !== x && !moods) wrote++
            }
            if (!moods) continue
            var e = synchronized(lock) { known[p] } ?: continue
            e = e.copy(wrote = e.inFile)   // whatever was in the file is the app's to replace now
            synchronized(lock) { known[p] = e }
            val want = moodsFor(t, e)
            if (want.isEmpty() || want == e.inFile) continue
            if (runCatching { writeMoodTo(p, want) }.getOrDefault(false)) {
                e = e.copy(inFile = want, wrote = want, mtime = runCatching { modifiedOf(p) }.getOrNull() ?: e.mtime)
                synchronized(lock) { known[p] = e }
                wrote++
                wordsToo(e)
            }
        }
        whenFree(waits, !moods)
        return wrote
    }
}
