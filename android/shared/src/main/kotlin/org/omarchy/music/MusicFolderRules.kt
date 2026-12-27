package org.omarchy.music

/** The rules of your music folders: which folders are kept when you choose them, what a song becomes when its file
 *  is moved, where a song that isn't on this device is looked for, and what is said. */
object MusicFolderRules {
    /** Your folders become list: each once, in order; one inside another is dropped, since the outer one has its songs.
     *  (8.2) The same folder written two ways ("D:\\Music" from the folder window and "D:/Music/" from Choose) is one
     *  folder: kept twice, every song in it was read twice and My music showed double. */
    fun clean(list: List<String>): List<String> {
        val once = list.filter { it.isNotBlank() }.distinctBy { same(it) }
        return once.filter { f -> once.none { same(it) != same(f) && inside(f, it) } }.sorted()
    }

    /** A folder's address as it is compared: slashes one way, none at the end, and a Windows drive's letters in any case. */
    fun same(f: String): String = f.replace('\\', '/').trimEnd('/').let { if (DRIVE.containsMatchIn(it)) it.lowercase() else it }

    /** Whether list already has folder f (written the same way or not), or a folder f is inside. */
    fun has(list: List<String>, f: String): Boolean = list.any { same(it) == same(f) || inside(f, it) }

    /** Whether folder f is inside folder outer: under it, not merely beginning like it ("D:/Music FLAC" is not inside
     *  "D:/Music": it was taken to be, and dropped without a word when added). */
    fun inside(f: String, outer: String): Boolean {
        val a = same(f); val b = same(outer)
        return a.startsWith("$b/")
    }

    /** The folder whose being there says a song file's place is connected: the one of your music folders it is in,
     *  else its drive (C:/), its memory card on the phone (/storage/1234-ABCD) or its mounted drive on Linux
     *  (/media/you/Drive, /run/media/you/Drive, /mnt/Drive); null when there's none to ask (then it counts as there). */
    fun rootOf(file: String, folders: List<String>): String? {
        val p = file.replace('\\', '/').removePrefix("file://")
        if (p.startsWith("content:")) return null
        folders.map { it.replace('\\', '/').trimEnd('/') }.filter { it.startsWith("/") || DRIVE.containsMatchIn(it) }
            .firstOrNull { p.startsWith("$it/") }?.let { return it }
        DRIVE.find(p)?.let { return it.value }
        for (r in MOUNTS) r.find(p)?.let { return it.value }
        return null
    }
    private val MOUNTS = listOf(Regex("^/storage/[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}"), Regex("^/run/media/[^/]+/[^/]+"), Regex("^/media/[^/]+/[^/]+"), Regex("^/mnt/[^/]+"))

    /** A song file that isn't found is only made a stream or taken out of your lists once it has been missing this
     *  long, over this many reads of your folders: a drive or a card that's out for the day costs nothing. */
    const val GONE_FOR_S = 2 * 86_400L
    const val GONE_CHECKS = 3

    /** The files missing now, against the ones noted missing before ("id|first seen missing|times seen"): the note
     *  to keep (only what is still missing), and the ids missing long enough to act on. */
    fun goneWatch(missing: List<String>, noted: List<String>, now: Long): Pair<List<String>, Set<String>> {
        val was = noted.mapNotNull { l -> l.split('|').takeIf { it.size == 3 }?.let { it[0] to ((it[1].toLongOrNull() ?: now) to (it[2].toIntOrNull() ?: 0)) } }.toMap()
        val keep = ArrayList<String>(); val ripe = HashSet<String>()
        for (id in missing.distinct().take(5000)) {
            val (first, n) = was[id] ?: (now to 0)
            keep += "$id|$first|${n + 1}"
            if (now - first >= GONE_FOR_S && n + 1 >= GONE_CHECKS) ripe += id
        }
        return keep to ripe
    }

    /** The id of a song that is a file of yours at this address (the PC's files are named by where they are). */
    fun fileId(file: String): String = "f" + file.hashCode().toUInt().toString(16)

    /** Song t after files moved (old address to new, with forward slashes): at its new address, and with the id that
     *  goes with it when its id was made from its address; t itself when its file did not move. */
    fun moved(t: Track, moved: Map<String, String>): Track {
        val f = t.file?.replace('\\', '/') ?: return t
        val to = moved[f] ?: return t
        return t.copy(file = to, id = if (t.source == "file" && t.id.startsWith("f")) fileId(to) else t.id)
    }

    /** Where a song that isn't on this device is looked for to stream: where the search bar searches, but never
     *  your own music, and Tidal only when you are signed in; else YouTube Music. */
    fun streamFrom(searchIn: String, tidalSignedIn: Boolean): String = when {
        searchIn == "local" -> "ytm"
        searchIn == "tidal" -> if (tidalSignedIn) "tidal" else "ytm"
        else -> searchIn
    }

    /** Whether a song file's address is one this device has its songs at, so a file there that can't be found is gone
     *  from here (not the other device's, from a synced playlist or a backup): on the phone its media library or its
     *  storage; on a PC a path of its own kind (C:\… on Windows, /… on Linux), never the phone's. */
    fun thisDevices(file: String, android: Boolean, windows: Boolean): Boolean {
        val p = file.replace('\\', '/').removePrefix("file://")
        val phone = p.startsWith("content:") || p.startsWith("/storage/") || p.startsWith("/sdcard/") || p.startsWith("/data/")
        if (android) return phone
        if (phone) return false
        return if (windows) DRIVE.containsMatchIn(p) || p.startsWith("//") else p.startsWith("/") && !DRIVE.containsMatchIn(p)
    }
    private val DRIVE = Regex("^/?[A-Za-z]:/")

    /** Finds your copy of a song whose file is gone (moved, renamed, tagged anew), among songs (your files and
     *  downloads that are there): the same name and lead artist ([looseKey]); else the same name with a leading track
     *  number or signs left out ([dupeNames]: "11 Ruby", "♡") by an artist they share; else, for a file that names no
     *  artist, the one song of yours of that name (none when two artists have a song of it). Null when there's none.
     *  (9.0.4) Never another song of the same name: another album and another length ([StreamLibraryRules.fits]).
     *  (9.0.5) Else a file with no title in its tags, which the phone and the PC name each in its own way: "Jon Bellion -
     *  Graveyard [DEMO]" on one is "Graveyard [DEMO]" on the other ([FileNameRules.withoutArtist]); and one that was read
     *  as nothing but its artist's name is the one song of theirs named "… - Artist" that runs as long. */
    fun copyFinder(songs: List<Track>): (Track) -> Track? {
        val byKey = HashMap<Pair<String, String>, MutableList<Track>>()
        val byName = HashMap<String, MutableList<Track>>()
        for (s in songs) {
            looseKey(s).takeIf { it.first.isNotEmpty() }?.let { byKey.getOrPut(it) { ArrayList(1) } += s }
            for (n in dupeNames(s)) byName.getOrPut(n) { ArrayList() } += s
        }
        val byBare = HashMap<Pair<String, String>, MutableList<Track>>()
        for (s in songs) FileNameRules.withoutArtist(s.title, s.artist)?.let { n -> byBare.getOrPut(looseKey(s.copy(title = n))) { ArrayList(1) } += s }
        fun artists(t: Track) = looseArtists(t.copy(artist = t.artist.replace(';', ','))) + looseKey(t).second
        fun best(l: List<Track>, t: Track) = l.getOrNull(StreamLibraryRules.which(StreamLibraryRules.copyOf(t), l.map { StreamLibraryRules.copyOf(it) }))
        return finder@{ t ->
            looseKey(t).takeIf { it.first.isNotEmpty() }?.let { k -> best(byKey[k].orEmpty().filter { it.id != t.id }, t)?.let { return@finder it } }
            for (k in listOfNotNull(t, FileNameRules.withoutArtist(t.title, t.artist)?.let { t.copy(title = it) }).map { looseKey(it) }) if (k.first.isNotEmpty())
                best((byBare[k].orEmpty() + byKey[k].orEmpty()).filter { it.id != t.id }, t)?.let { return@finder it }
            if (t.duration > 0 && looseKey(t).let { (n, a) -> a.isNotEmpty() && n.removePrefix("the") == a })
                byBare.filterKeys { it.second == looseKey(t).second }.values.flatten()
                    .filter { it.id != t.id && kotlin.math.abs(it.duration - t.duration) <= FILE_LENGTH }.distinctBy { it.id }.singleOrNull()?.let { return@finder it }
            val named = dupeNames(t).flatMap { byName[it].orEmpty() }.filter { it.id != t.id && StreamLibraryRules.fits(it, t) }.distinctBy { it.id }
            if (named.isEmpty()) return@finder null
            if (noArtistNamed(t.artist)) {
                val leads = named.filter { !noArtistNamed(it.artist) }.ifEmpty { named }
                return@finder leads.takeIf { l -> l.map { looseKey(it).second }.distinct().size == 1 }?.first()
            }
            val mine = artists(t)
            named.firstOrNull { s -> artists(s).any { it in mine } }
        }
    }

    /** How close two devices' lengths of one file are (seconds): the PC counts whole seconds. */
    private const val FILE_LENGTH = 1.5

    /** Whether so many of this device's song files in your lists are gone at once that it's more likely a folder isn't
     *  there for now (a memory card out, a drive not plugged in, the music not read yet) than songs you let go: then
     *  none is taken out of your lists or made a stream. */
    fun tooManyGone(gone: Int, files: Int): Boolean = gone > 25 && gone * 5 > files

    /** The songs a list keeps (kept) whose tags have changed since: each as its file says now ([now]: your songs as they
     *  are, by id), by id. A playlist kept a song's name and album from the day it was put in, so a song tagged anew
     *  showed its old ones there, and no plays (they are counted under its album: Never played showed songs you play). */
    fun retagged(kept: List<Track>, now: (String) -> Track?): Map<String, Track> {
        val out = HashMap<String, Track>()
        for (t in kept) {
            if (t.id in out) continue
            val n = now(t.id) ?: continue
            if (n.title.isBlank() || (n.title == t.title && n.artist == t.artist && n.album == t.album)) continue
            out[t.id] = n
        }
        return out
    }

    fun goneText(linked: Int, streamed: Int, removed: Int): String = listOfNotNull(
        "$linked linked to your copies".takeIf { linked > 0 },
        "$streamed now stream".takeIf { streamed > 0 },
        "$removed taken out (not on this device or streaming)".takeIf { removed > 0 },
    ).joinToString(", ").let { "Songs whose files are gone, in your playlists, queue and favorites: $it" }

    fun movedText(n: Int): String = "Found $n moved song${if (n != 1) "s" else ""} and linked them in your playlists"
    fun matchedText(n: Int): String = "Matched $n song${if (n != 1) "s" else ""} from your backup to your music here"
    fun genresText(n: Int): String = "Genres added to $n download${if (n != 1) "s" else ""}"
}
