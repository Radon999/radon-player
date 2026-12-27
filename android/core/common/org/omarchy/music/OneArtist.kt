package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.omarchy.music.OneArtistRules as R

/** One main artist (Settings › Your files, off from the start): a song by several artists being downloaded is asked about,
 *  and is put under the one picked, its artist and its album artist ([OneArtistRules]). The download never waits for the
 *  answer: picked before it is in, it goes on it as it comes in; after, it is written then. (Main thread, all of it.) */
object OneArtist {
    class Ask(val song: Track, val credit: String)

    val on get() = Prefs.on(R.PREF)
    /** The songs asked about now. */
    var asks by mutableStateOf<List<Ask>>(emptyList())
        private set
    private val picks = HashMap<String, String>()   // answered before the download was in: a song's id -> the artist ("" leave it)
    private val here = HashMap<String, Map<String, String>>()   // in, and waiting for the answer: its artist and album artist

    /** These are about to be downloaded: the ones by several artists are asked about. */
    fun starting(songs: List<Track>) {
        if (!on) return
        val more = songs.filter { t -> creditsSeveral(t.artist) && t.id !in picks && asks.none { it.song.id == t.id } &&
            creditsSeveral(SongMemory.artistOf(t).ifEmpty { t.artist }) }   // (had before under one artist: that one again)
        if (more.isNotEmpty()) asks = asks + more.map { Ask(it, it.artist) }
    }

    /** t is in, its file saying these: the tags that put it under one artist (none while it is asked about). */
    fun saved(t: Track, artist: String, albumArtist: String): Map<String, String> {
        picks.remove(t.id)?.let { one -> return if (one.isEmpty()) emptyMap() else R.changes(artist, albumArtist, one) }
        if (!on) return emptyMap()
        val asked = asks.any { it.song.id == t.id }
        if (!asked) when (val d = R.about(t.artist, artist, albumArtist)) {
            is R.Write -> return d.changes
            is R.Ask -> asks = asks + Ask(t, d.credit)
        } else if (!creditsSeveral(artist)) {   // (its file, or what you had fixed by hand, has one already)
            asks = asks.filter { it.song.id != t.id }
            return (R.about(t.artist, artist, albumArtist) as? R.Write)?.changes.orEmpty()
        }
        here[t.id] = mapOf("artist" to artist, "albumartist" to albumArtist)
        return emptyMap()
    }

    /** Every song asked about by credit goes under one ("": they stay as they are). */
    fun answer(credit: String, one: String) {
        val (these, rest) = asks.partition { it.credit == credit }
        asks = rest
        if (one.isNotEmpty()) StatPicks.unmergeArtist(one)   // (merged into another once: you just said they are who it's by)
        val write = ArrayList<Pair<Track, Map<String, String>>>()
        for (a in these) {
            val file = here.remove(a.song.id)
            if (file == null) { picks[a.song.id] = one; continue }   // not in yet
            if (one.isEmpty()) continue
            val now = Music.lib.items[a.song.id]?.track() ?: continue
            R.changes(file["artist"].orEmpty(), file["albumartist"].orEmpty(), one).takeIf { it.isNotEmpty() }?.let { write += now to it }
        }
        for ((changes, songs) in write.groupBy({ it.second }, { it.first })) TagEdits.editTags(songs, changes)
    }
}
