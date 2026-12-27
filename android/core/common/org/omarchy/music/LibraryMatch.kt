package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import kotlinx.coroutines.launch

/** The songs your other device has that this one hasn't ([LibraryMatchRules]). At each Sync the phone and the PC send
 *  each other every song they have (names only: no files cross). What the other sent is kept here; Settings › Remote & sync › Other
 *  device's songs lists the ones this device lacks, to tick and download (from the streaming service, as any download: tagged,
 *  with its cover, into My music) or to leave out. Nothing is downloaded by itself. */
object LibraryMatch {
    @Serializable
    private data class Theirs(val from: String = "", val at: Long = 0, val songs: List<Track> = emptyList(),
        /** (9.1.2) The streamed songs its My music counts too (null: from a version that doesn't say). */
        val streams: List<Track>? = null,
        /** (9.1.2) The songs its My music shows under Not a mood example yet, by name (null: from a version that doesn't say). */
        val noExample: List<Track>? = null)

    /** (9.1.2) The songs My music shows under Show: Not a mood example yet, by name only (source: "file", or "stream" for
     *  a streamed one). */
    private fun noExample(mine: List<Track>, streams: List<Track>): List<Track> =
        (mine.map { it to "file" } + streams.map { it to "stream" })
            .filter { (t, _) -> t.title.isNotBlank() && !MoodExamples.marked(Music.localOf(t)) }
            .map { (t, kind) -> Track("", kind, t.title, t.artist) }

    private val file get() = File(Music.ctx.filesDir, "other-library.json")
    private val leftOutFile get() = File(Music.ctx.filesDir, "other-library-left-out.json")
    private val setSer = SetSerializer(String.serializer())
    @Volatile private var theirs: Theirs? = null
    @Volatile private var leftOut: Set<String>? = null

    private fun loaded(): Theirs = theirs ?: (readText(file)?.let { runCatching { JSON.decodeFromString(Theirs.serializer(), it) }.getOrNull() } ?: Theirs()).also { theirs = it }
    private fun left(): Set<String> = leftOut ?: (readText(leftOutFile)?.let { runCatching { JSON.decodeFromString(setSer, it) }.getOrNull() } ?: emptySet()).also { leftOut = it }

    /** The other device's name ("" before the first Sync that carried its songs), and when it last told its songs (seconds). */
    val from: String get() = loaded().from
    val at: Long get() = loaded().at

    /** (blocking) Every song on this device, for the other one: what is needed to tell songs apart and to find one
     *  again (a download's own address on its service goes along, so the very same song is downloaded there), and where
     *  its file is here (so the other can ask for that file: [SongCopy]; only files of your music are ever handed out). */
    fun mine(): String {
        val songs = runCatching { Music.mySongs() }.getOrDefault(emptyList()).map { t ->
            val streamed = t.source != "file" && !t.isFile
            Track(if (streamed) t.id else "", if (streamed) t.source else "file", t.title, t.artist, t.album, t.duration,
                file = t.file ?: Music.lib.items[t.id]?.file?.takeIf { it.isNotEmpty() })
        }
        val streams = StreamLibrary.songs().map { Track(it.id, it.source, it.title, it.artist, it.album, it.duration) }
        val none = runCatching { noExample(Music.mySongs(), StreamLibrary.songs()) }.onFailure { Crashes.caught(it, "Compare songs: the mood examples") }.getOrNull()
        return JSON.encodeToString(Theirs.serializer(), Theirs("", System.currentTimeMillis() / 1000, songs, streams, none))
    }

    /** The other device's songs, as a Sync brought them: kept. Returns how many this device hasn't got. */
    fun take(text: String?, device: String): Int {
        val got = text?.takeIf { it.isNotBlank() }?.let { runCatching { JSON.decodeFromString(Theirs.serializer(), it) }.getOrNull() } ?: return 0
        val kept = got.copy(from = device)
        theirs = kept
        runCatching { writeAtomic(file, JSON.encodeToString(Theirs.serializer(), kept)) }
        return runCatching { missing().size }.getOrDefault(0)
    }

    /** (9.0.5) These files of the other device's are deleted there: no longer among its songs. */
    @Synchronized fun forget(files: Set<String>) {
        val t = loaded(); val left = t.songs.filter { it.file !in files }
        if (left.size == t.songs.size) return
        theirs = t.copy(songs = left)
        runCatching { writeAtomic(file, JSON.encodeToString(Theirs.serializer(), t.copy(songs = left))) }
    }

    /** The other device's own song (with where its file is there) behind each song [missing] lists, by the listed
     *  song's id: for copying the file across ([SongCopy]). */
    @Volatile private var refs: Map<String, Track> = emptyMap()
    fun theirsOf(id: String): Track? = refs[id]

    /** (blocking) The other device's songs this one hasn't got (and you haven't left out): never one you have here as a
     *  file or a download, whatever it's called on the other device. Each is listed as the song it is (one it
     *  downloaded, by its own address; one of its files, by name), and got by copying the other device's own file
     *  ([SongCopy]): where that file is, is never on the songs listed (it isn't a file here): [theirsOf] has it. */
    fun missing(): List<Track> {
        val t = loaded()
        if (t.songs.isEmpty()) return emptyList()
        val mine = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        val lacking = LibraryMatchRules.missing(t.songs, mine, left(), { it.title }, { it.artist }, { it.duration })
        val index = runCatching { Music.songIndex() }.getOrDefault(emptyMap())
        val found = HashMap<String, Track>()
        val myIds = mine.mapTo(HashSet()) { it.id }
        val out = lacking.mapNotNull { s ->
            // Your own copy of it, found the way the rest of the app finds one (the title tidied, the artist written
            // another way, the same album): it's on this device, so it isn't offered, even when the other device has it
            // as a download of a streaming song and yours is a file
            val local = runCatching { Music.fmSong(s.title, s.artist, "", index, s.album) }.getOrNull()
            // (really here: one of this device's own songs. A song only in the play history is not: plays sync, so a
            // song played on the other device, as a file there, is in this device's history too without its file being
            // here. 6.2.2: such a song, one separated with Cut/Separate on the phone say, was taken for "on this device"
            // and never offered.)
            val here = local != null && (Music.lib.has(local.id) || (local.isFile && local.id in myIds))
            if (here) return@mapNotNull null
            (if (s.id.isNotEmpty() && s.source != "file") s.copy(file = null)
            else (local?.takeIf { !it.isFile } ?: notHere(s)).let { f -> if (f.duration <= 0.0) f.copy(duration = s.duration) else f })
                .also { found.putIfAbsent(it.id, s) }
        }.filter { !it.isFile && !Music.lib.has(it.id) }.distinctBy { it.id }
        refs = found
        return out
    }

    /** One of the other device's files that isn't here, as a song to list: never a file of this device (it has no
     *  file here), with an id of its own by its name and artist. */
    private fun notHere(s: Track): Track {
        val sha = java.security.MessageDigest.getInstance("SHA-1").digest("${s.artist.lowercase()}|${s.title.lowercase()}|${s.album.lowercase()}".toByteArray())
        return Track("lfm-" + sha.joinToString("") { "%02x".format(it) }.take(16), "lastfm", s.title, s.artist, album = s.album, duration = s.duration)
    }

    /** (blocking; 8.2.1) Why the two devices' song counts differ while little or nothing is missing: each one's songs
     *  counted as listed and as different songs ("" before the other's list has come). */
    /** (blocking; 8.4.3, the owner's) The songs this device lists more than once, as the song count tells them (the
     *  same title, lead artist and kind of version): each group's best copy first, to play and keep the right one. */
    fun twiceHere(): List<List<Track>> = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        .filter { it.title.isNotBlank() }.groupBy { LibraryMatchRules.key(it.title, it.artist) }.values
        .filter { it.size > 1 }.map { g -> g.sortedByDescending { Music.copyRank(it) } }
        .let { gs -> val no = Music.notDupes; if (no.isEmpty()) gs else gs.filter { !notCopy(it, no) } }   // (8.4.13) Not a copy
        .sortedBy { it[0].title.lowercase() }

    /** (8.4.13, the owner's) Songs here twice › Not a copy: they're versions of one song (a remix, a live take, a feature),
     *  not copies, and aren't listed again. Kept with Duplicates' "Not a duplicate" (it syncs and is in backups); a new
     *  copy of the song found later lists it again. */
    fun notACopy(g: List<Track>) {
        Music.notDupes = Music.notDupes + Music.dupeKey(g) + songMark(g); Music.saveState()
        Music.musicVersion++
        Music.toast("“${g[0].title}”: not a copy, so it isn't listed here again")
    }

    /** (blocking; 8.4.22, the owner's) The songs here twice you marked Not a copy, to look over and unmark: each group's
     *  best copy first. */
    fun markedNotACopy(): List<List<Track>> {
        val no = Music.notDupes
        if (no.isEmpty()) return emptyList()
        return runCatching { Music.mySongs() }.getOrDefault(emptyList())
            .filter { it.title.isNotBlank() }.groupBy { LibraryMatchRules.key(it.title, it.artist) }.values
            .filter { it.size > 1 && notCopy(it, no) }.map { g -> g.sortedByDescending { Music.copyRank(it) } }
            .sortedBy { it[0].title.lowercase() }
    }

    /** (8.4.22, the owner's) Not a copy taken back: the song is listed in Songs here twice again. */
    fun unmarkNotACopy(g: List<Track>) {
        Music.notDupes = Music.notDupes - Music.dupeKey(g) - songMark(g); Music.saveState()
        Music.musicVersion++
        Music.toast("“${g[0].title}”: back in Songs here twice")
    }

    /** (8.4.25, the owner's) The songs ([LibraryMatchRules.key]) whose copies here you marked Not a copy: versions of one
     *  song (acoustic, an early take), counted as different songs on both devices' counts. */
    private fun notCopySongs(mine: List<Track>): Set<String> {
        val no = Music.notDupes
        if (no.isEmpty()) return emptySet()
        val byPath = mine.filter { it.title.isNotBlank() }.groupBy { LibraryMatchRules.key(it.title, it.artist) }
            .filter { (_, g) -> g.size > 1 && Music.dupeKey(g) in no }.keys
        // marks made before 8.4.25 named only this device's files: the song is marked too now, so the other device
        // (whose files are named otherwise, content:// on the phone) knows it at the next Sync
        val add = byPath.map { SONG + it }.filter { it !in no }
        if (add.isNotEmpty()) Music.scope.launch { Music.notDupes = Music.notDupes + add; Music.saveState() }
        return byPath + no.filter { it.startsWith(SONG) }.map { it.removePrefix(SONG) }
    }

    /** (8.4.25) Not a copy, by the song as well as by this device's files: "song:" + its [LibraryMatchRules.key]. */
    private const val SONG = "song:"
    private fun songMark(g: List<Track>): String = SONG + LibraryMatchRules.key(g[0].title, g[0].artist)
    private fun notCopy(g: List<Track>, no: Set<String>): Boolean = Music.dupeKey(g) in no || songMark(g) in no

    fun tally(): Pair<String, String> {
        val t = loaded()
        if (t.songs.isEmpty()) return "" to ""
        val mine = runCatching { Music.mySongs() }.getOrDefault(emptyList())
        val tl = LibraryMatchRules.tally(t.songs, mine, { it.title }, { it.artist }, notCopySongs(mine))
        val me = if (platformName == "android") "phone" else "PC"; val other = t.from.ifEmpty { "Your other device" }
        // (8.4.3) the short reason said on the line itself, the whole of it (with the songs there twice) in the ⓘ
        // (9.1.2, the owner's) and by name, the songs My music counts on one of them only: its streamed songs too
        val apart = t.streams?.let { st ->
            val streamed = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Track, Boolean>())
            val here = StreamLibrary.songs(); streamed += here; streamed += st
            LibraryMatchRules.apart(mine + here, t.songs + st, { it.title }, { it.artist }) { it in streamed }
        }
        // (9.1.2, the owner's) and the songs that are a mood example on one of them and not yet on the other
        val none = t.noExample?.let { theirs ->
            val here = noExample(mine, StreamLibrary.songs())
            Triple(LibraryMatchRules.apart(here, theirs, { it.title }, { it.artist }, kind = "") { it.source == "stream" }, here.size, theirs.size)
        }
        return listOfNotNull(apart?.let { LibraryMatchRules.apartShort(it, me, other) },
            none?.let { (a, h, th) -> LibraryMatchRules.examplesShort(a, h, th, me, other) }, LibraryMatchRules.tallyShort(tl, me, other))
            .filter { it.isNotEmpty() }.joinToString(" ") to
            LibraryMatchRules.tallyText(tl, me, other, Music.local.files.size, Music.lib.items.size) +
                (apart?.let { LibraryMatchRules.apartText(it, me, other) } ?: "") + (none?.let { LibraryMatchRules.examplesText(it.first, me, other) } ?: "")
    }

    /** I have these here: the app took a song of yours for another one (named another way on the other device). They
     *  leave the list for good, as the ones left out do (and come back with them). */
    fun haveThese(tracks: List<Track>) {
        val now = left() + tracks.map { LibraryMatchRules.key(it.title, it.artist) }
        leftOut = now
        runCatching { writeAtomic(leftOutFile, JSON.encodeToString(setSer, now)) }
        Music.toast(if (tracks.size == 1) "Noted: you have it here, so it isn't listed again" else "Noted: you have these %,d here, so they aren't listed again".format(tracks.size))
        Music.musicVersion++
    }

    val leftOutCount: Int get() = left().size

    /** (blocking; 8.4.25, the owner's) The songs you left out ("I have this here"), to look over: each as the other
     *  device lists it, once; and how many left out aren't on its list any more (only their name was kept). */
    fun leftOutSongs(): Pair<List<Track>, Int> {
        val out = left()
        if (out.isEmpty()) return emptyList<Track>() to 0
        val songs = loaded().songs.filter { it.title.isNotBlank() }.map { LibraryMatchRules.key(it.title, it.artist) to it }
            .filter { it.first in out }.distinctBy { it.first }
        return songs.map { it.second }.sortedBy { it.title.lowercase() } to (out.size - songs.size).coerceAtLeast(0)
    }

    /** (8.4.25) One song left out, offered again. */
    fun bringBackOne(t: Track) {
        val now = left() - LibraryMatchRules.key(t.title, t.artist)
        leftOut = now
        runCatching { writeAtomic(leftOutFile, JSON.encodeToString(setSer, now)) }
        Music.toast("“${t.title}” is offered again")
        Music.musicVersion++
    }

    fun bringBack() {
        leftOut = emptySet()
        runCatching { leftOutFile.delete() }
        Music.toast("The songs you left out are offered again")
        Music.musicVersion++
    }
}
