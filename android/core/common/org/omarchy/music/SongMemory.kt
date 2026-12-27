package org.omarchy.music

import kotlinx.coroutines.launch
import org.omarchy.music.SongMemoryRules as R

/** A song downloaded again is as you had it ([SongMemoryRules]): the tags you changed by hand and your plays' names go
 *  back on it, and it is saved from the album it was on. */
object SongMemory {
    private fun all() = R.parse(Prefs.text(R.PREF))
    @Synchronized private fun note(new: R.Known, was: R.Known = new) = Prefs.setText(R.PREF, R.write(R.add(all(), new, was)))
    private fun idsOf(t: Track) = (Music.lib.items[t.id]).let { e -> R.ids(t.id, e?.tidal ?: t.tidal, e?.isrc ?: t.isrc) }
    private fun lengthOf(t: Track) = Math.round((Music.lib.items[t.id]?.duration ?: 0.0).takeIf { it > 0 } ?: t.duration).toInt()

    /** t's tags were changed by hand (changes), and it is called this now. */
    fun edited(t: Track, named: Triple<String, String, String>, changes: Map<String, String>) {
        val set = changes.mapKeys { it.key.lowercase() }.filterKeys { it in R.TAGS }
        if (set.isEmpty() || noArtistNamed(named.second)) return
        val ids = idsOf(t); val secs = lengthOf(t); val at = now().toLong()
        note(R.Known(named.first, named.second, named.third, secs, ids, set, at), R.Known(t.title, t.artist, t.album, secs, ids))
    }

    /** The songs whose tags were changed by hand, and when. */
    fun edits(): List<EditedRules.Edit> = all().filter { it.set.isNotEmpty() }.map { EditedRules.Edit(it.at, it.ids.firstOrNull().orEmpty(), it.title, it.artist, it.album) }

    /** These songs are being deleted: the album each is on is kept, and the names its plays came under are written down
     *  as its own (they were its by its name and length, so with the file gone they went to Plays not in your music). */
    fun deleting(tracks: List<Track>) {
        val songs = tracks.filter { it.title.isNotBlank() && !noArtistNamed(it.artist) }
        if (songs.isEmpty()) return
        val at = now().toLong()
        songs.forEach { note(R.Known(it.title, it.artist, it.album, lengthOf(it), idsOf(it), emptyMap(), at)) }
        val counted = Stats.songs.mapTo(HashSet()) { statsKey(it.title, it.artist) }
        if (counted.isEmpty()) return
        // (another song of yours of the same name: whose plays they are can't be told)
        val ids = songs.mapTo(HashSet()) { it.id }
        val others = runCatching { Music.mySongs() }.getOrDefault(emptyList()).filter { it.id !in ids }.mapTo(HashSet()) { statsKey(it.title, it.artist).first }
        val mine = songs.groupBy { statsKey(it.title, it.artist).first }.filter { (k, l) -> k !in others && l.map { songPickKey(it.title, it.artist) }.distinct().size == 1 }.values.map { it[0] }
        if (mine.isEmpty()) return
        val noted = Music.songPicks.filterValues { it.isNotEmpty() }.keys.toSet(); val picks = Music.artistPicks
        Music.bg({
            val played = Stats.playedNames().filter { (_, a) -> picks[pairKey(a)].isNullOrEmpty() }
            mine.fold(emptyMap<String, String>()) { m, t -> m + R.lostNames(t.title, t.artist, played, counted, noted) }
        }) { found, err ->
            if (err != null) logWarn("song memory", err)
            if (!found.isNullOrEmpty()) Music.addSongPicks(found.filterKeys { Music.songPicks[it].isNullOrEmpty() })
        }
    }

    private fun counts(title: String, artist: String): Pair<String, String>? =
        Music.songPicks[songPickKey(title, artist)]?.takeIf { it.isNotEmpty() }?.split("\u0000")?.let { it[0] to it.getOrElse(1) { "" } }

    /** (any thread) The album a song about to be downloaded was on when you had it; "" when that isn't known. */
    fun albumOf(t: Track): String = runCatching {
        R.find(all(), idsOf(t), listOfNotNull(t.title to t.artist, counts(t.title, t.artist)), t.album, t.duration)?.album.orEmpty() }.getOrDefault("")

    /** The artist a song about to be downloaded was under when you had it; "" when that isn't known. */
    fun artistOf(t: Track): String = runCatching { val named = counts(t.title, t.artist)
        R.find(all(), idsOf(t), listOfNotNull(t.title to t.artist, named), t.album, t.duration)?.set?.get("artist") ?: named?.second.orEmpty() }.getOrDefault("")

    /** (blocking) t was just downloaded: what is remembered of it goes into its file and its lists. */
    fun saved(t: Track) {
        val e = Music.lib.items[t.id] ?: return
        val tags = Tags.read(Music.ctx, listOf(e.file)).entries.associate { (k, v) -> k.lowercase() to v.orEmpty() }
        val title = tags["title"].orEmpty().ifEmpty { e.title }; val artist = tags["artist"].orEmpty().ifEmpty { e.artist }
        val named = counts(title, artist)
        val known = R.find(all(), idsOf(t), listOfNotNull(title to artist, e.title to e.artist, named), e.album, e.duration)
        // (you have the song your plays count for as well: then this is another one)
        val other = named != null && Music.mySongs().any { it.id != t.id && it.file != e.file && songPickKey(it.title, it.artist) == songPickKey(named.first, named.second) }
        val changes = R.changes(tags + ("title" to title) + ("artist" to artist), known, named.takeIf { !other })
        Music.scope.launch {
            // One main artist (Settings › Your files): a song by several goes under the one you picked
            val one = OneArtist.saved(t, changes["artist"] ?: artist, changes["albumartist"] ?: tags["albumartist"].orEmpty())
            val now = Music.lib.items[t.id]?.track() ?: return@launch
            if (changes.isEmpty() && one.isEmpty()) return@launch
            TagEdits.editTags(listOf(now), changes + one, said = { (a, b, c) -> if (changes.isEmpty()) "“$a” is under $b" else R.told(a, b, c) })
        }
    }

    /** (9.1.3) After your folders are read: a file of yours whose plays are kept under a name it had, with no note of it
     *  (tags changed by a sync or another program), gets the note the Tagger would have made, so its plays count for it
     *  everywhere. Notes sync and are in backups. */
    fun formerNames() {
        Music.bg({
            val songs = Music.mySongs(); val byId = songs.associateBy { it.id }
            // (…and a file that's gone, named with its artist or album in front: your one song of that name is what it became)
            val byName = songs.groupBy { songPickKey(it.title, it.artist) }
            fun became(t: Track): Track? = plainSongName(t.title, t.album, t.artist).takeIf { t.isFile && it != t.title }
                ?.let { byName[songPickKey(it, t.artist)]?.singleOrNull() }
            val pairs = Music.plays.items.toMap().mapNotNull { (id, e) -> (byId[id] ?: became(e.track))?.let { e.track to it } }
                .filter { (was, now) -> songPickKey(was.title, was.artist) != songPickKey(now.title, now.artist) }
            if (pairs.isEmpty()) emptyMap() else FormerNameRules.missed(Music.songPicks, pairs, songs.mapTo(HashSet()) { songPickKey(it.title, it.artist) })
        }) { add, err ->
            if (err != null) logWarn("former names", err)
            if (!add.isNullOrEmpty()) { Music.addSongPicks(add); Crashes.note("Plays kept under names these songs had before count for them now: " +
                add.values.filter { it.isNotEmpty() }.distinct().take(15).joinToString("; ") { it.replace("\u0000", " · ") }) }
        }
    }
}
