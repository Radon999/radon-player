package org.omarchy.music

import kotlinx.serialization.Serializable

/** One song's moods as a backup keeps them: the song by its names and length (paths differ between devices, and
 *  after files are moved), its moods (its mood first), how sure the first one is, whether they came from the whole
 *  song (Full scan) or a minute of it, whether you picked the mood yourself, and the sound heard (if any). */
@Serializable
data class MoodBackupSong(val title: String, val artist: String, val album: String = "", val duration: Double = 0.0,
                          val moods: List<String> = emptyList(), val sure: Double = 0.0, val full: Boolean = false,
                          val picked: Boolean = false, val sound: SoundFeatures? = null,
                          val lyrics: String = "",   // what its words say: the MOOD_LYRICS line (LyricsReading.tag), "" none
                          // (8.4.32) Tidal's tempo for it, when it was looked up, and the tempo measured before Tidal's replaced it
                          val tidalBpm: Double = 0.0, val tempoAt: Long = 0, val bpmHeard: Double = 0.0,
                          // What the scan isn't sure of in its moods ("": sure enough): Check these on the device that gets it too
                          val unsure: String = "")

/** A song on this device, for matching a backup's moods to it: [key] is how the caller finds it again (its file). */
data class MoodSongHere(val key: String, val title: String, val artist: String, val album: String = "", val duration: Double = 0.0)

/** Restoring moods: each song here gets the backed-up moods of the same song (same title and lead artist, tidied as
 *  everywhere else; the same length within a few seconds when both are known; the same album first when there's a
 *  choice), so a scan never needs doing again. */
object MoodBackup {
    /** How far apart two lengths of "the same song" may be (a phone and a PC can read a file's length a bit apart). */
    const val SLACK = 4.0

    private val LEAD = Regex(",|;|&| feat\\.? | ft\\.? | featuring | with | x ", RegexOption.IGNORE_CASE)
    private fun artistKey(a: String) = norm(a.split(LEAD).firstOrNull().orEmpty().trim())
    private fun near(a: Double, b: Double) = a <= 0 || b <= 0 || kotlin.math.abs(a - b) <= SLACK

    /** Pairs of a song here and one sent, the likest first: the title just as it's written, the closest length, one with
     *  something to give, yours, heard whole, the surest. */
    private val LIKEST: Comparator<Pair<MoodSongHere, MoodBackupSong>> = compareByDescending<Pair<MoodSongHere, MoodBackupSong>> { (h, b) -> h.title.trim().equals(b.title.trim(), true) }
        .thenBy { (h, b) -> if (b.duration > 0 && h.duration > 0) kotlin.math.abs(b.duration - h.duration) else SLACK }
        .thenByDescending { (_, b) -> b.moods.isNotEmpty() || b.lyrics.isNotEmpty() }
        .thenByDescending { it.second.picked }.thenByDescending { it.second.full }.thenByDescending { it.second.sure }

    /** {song here's key: its backed-up moods}, for the songs here the backup has. */
    fun match(saved: List<MoodBackupSong>, here: List<MoodSongHere>, withEmpty: Boolean = false): Map<String, MoodBackupSong> {
        // (8.4.56, the owner's: after a sync the phone still had a few more songs in Happy, Energetic… than the PC) a
        // song sent with no moods (8.4.55: a sync sends those too, so the other device has none for it either) was left
        // out here, so the song kept its own moods on the phone. [withEmpty] (a sync from the main device): every song
        // sent is matched; one with moods still goes first when two are otherwise alike. (A backup restored still gives
        // only what it has.)
        val gives = saved.filter { withEmpty || it.moods.isNotEmpty() || it.lyrics.isNotEmpty() }
        val exact = gives.groupBy { norm(cleanTitle(it.title)) to artistKey(it.artist) }
        val bare = gives.filter { it.duration > 0 }.groupBy { norm(bareTitle(it.title)) to artistKey(it.artist) }
        val out = HashMap<String, MoodBackupSong>()
        // Each song here with every song sent that it could be (by title and lead artist, and the length)
        val pairs = ArrayList<Pair<MoodSongHere, MoodBackupSong>>()
        for (h in here) {
            val a = artistKey(h.artist)
            val t = norm(cleanTitle(h.title))
            if (t.isEmpty()) continue
            var c = exact[t to a].orEmpty().filter { near(it.duration, h.duration) }
            // "Song (2011 Remaster)" here and "Song" there: only when the length says it's the same recording
            if (c.isEmpty() && h.duration > 0) c = bare[norm(bareTitle(h.title)) to a].orEmpty()
                .filter { kotlin.math.abs(it.duration - h.duration) <= SLACK }.takeIf { it.size == 1 }.orEmpty()
            // the same album first: only its copies, when there are any
            val album = albumBase(h.album)
            if (album.isNotEmpty()) c.filter { albumBase(it.album) == album }.takeIf { it.isNotEmpty() }?.let { c = it }
            c.forEach { pairs += h to it }
        }
        // (9.0.2, the owner's: after a sync "a very small amount are still incorrect") A song that is there twice (the clean
        // and the explicit copy, an album in two folders) can have other moods for each copy, and both copies here were
        // given the same one's. Each copy sent now goes to one copy here, the likest pairs first; a copy here with none
        // left for it (it's there only once) has the likest one's too.
        pairs.sortWith(LIKEST)
        val used = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<MoodBackupSong, Boolean>())
        for ((h, b) in pairs) if (h.key !in out && b !in used) { out[h.key] = b; used += b }
        for ((h, b) in pairs) if (h.key !in out) out[h.key] = b
        // (9.0.2) A sync, where every song of the main device's is sent: the few left over here are looked for among the
        // few left over there, by what the two devices may read differently (they kept their own moods before). Only when
        // there's just one of it on each side: by title and artist though the lengths are apart (a stream here, your file
        // there); by title and length though the artist is written otherwise; by artist, album and length though the title is
        if (withEmpty) {
            fun leftOver(hereKey: (MoodSongHere) -> List<String>?, thereKey: (MoodBackupSong) -> List<String>?, fits: (MoodSongHere, MoodBackupSong) -> Boolean) {
                val h = here.filter { it.key !in out }
                if (h.isEmpty()) return
                val there = saved.filter { it !in used }.groupBy { thereKey(it) }
                for ((k, hs) in h.groupBy { hereKey(it) }) {
                    if (k == null || k.any { it.isEmpty() }) continue
                    val bs = there[k].orEmpty()
                    val found = hs.mapNotNull { x -> bs.filter { fits(x, it) }.singleOrNull()?.let { x to it } }
                    for ((x, b) in found) if (found.count { it.second === b } == 1) { out[x.key] = b; used += b }
                }
            }
            fun close(h: MoodSongHere, b: MoodBackupSong, secs: Double) = h.duration > 0 && b.duration > 0 && kotlin.math.abs(h.duration - b.duration) <= secs
            leftOver({ listOf(norm(cleanTitle(it.title)), artistKey(it.artist)) }, { listOf(norm(cleanTitle(it.title)), artistKey(it.artist)) }) { _, _ -> true }
            leftOver({ listOf(norm(bareTitle(it.title))) }, { listOf(norm(bareTitle(it.title))) }) { h, b -> close(h, b, SLACK) }
            leftOver({ listOf(artistKey(it.artist), albumBase(it.album)) }, { listOf(artistKey(it.artist), albumBase(it.album)) }) { h, b -> close(h, b, 1.5) }
        }
        return out
    }
}
