package org.omarchy.music

/** Your soundtracks (the Music menu's Soundtracks tab): the albums whose name says so, and the ones you marked
 *  (hold an album › Mark as a soundtrack, or Select several). They go across with Sync (ordinary settings: the
 *  device that changed them last has them whole). See [SoundtrackRules]. */
object Soundtracks {
    private const val YES = "soundtracks_marked"       // albums you marked (keys, one per line)
    private const val NO = "soundtracks_not"           // albums named like one that you said aren't
    private const val SONGS = "soundtracks_songs"      // (8.4.13) songs you marked one by one (SoundtrackRules.songKey)
    private fun lines(k: String) = Prefs.text(k).split('\n').filter { it.isNotBlank() }
    private fun lead(songs: List<Track>, al: Album) = songs.firstOrNull()?.artist?.let { splitArtists(it).firstOrNull() ?: it } ?: al.sub

    fun has(al: Album, songs: List<Track>): Boolean = SoundtrackRules.isSoundtrack(al.title, lead(songs, al), lines(YES), lines(NO))

    @Volatile private var markedTitles: Pair<String, Set<String>> = "" to emptySet()
    /** (8.4.4) Whether a song is from one of your soundtracks (for its moods): its album named like one, or an album of
     *  that name you marked (Soundtracks tab, or a whole folder in Utilities › Folders), and not one you said isn't. */
    fun songIs(t: Track): Boolean = runCatching {
        if (songMarked(t)) return@runCatching true
        if (t.album.isBlank()) return@runCatching false
        val title = SoundtrackRules.key(t.album, "").substringBefore('\u0000')
        val lead = splitArtists(t.artist).firstOrNull() ?: t.artist
        if (SoundtrackRules.key(t.album, lead) in lines(NO)) return@runCatching false
        if (SoundtrackRules.named(t.album)) return@runCatching true
        val text = Prefs.text(YES)
        val got = markedTitles.takeIf { it.first == text }?.second
            ?: text.split('\n').filter { it.isNotBlank() }.map { it.substringBefore('\u0000') }.toSet().also { markedTitles = text to it }
        title in got
    }.getOrDefault(false)

    fun mark(albums: List<Pair<Album, List<Track>>>, on: Boolean) {
        var yes = lines(YES); var no = lines(NO)
        for ((al, songs) in albums) SoundtrackRules.mark(al.title, lead(songs, al), on, yes, no).let { yes = it.first; no = it.second }
        Prefs.setText(YES, yes.joinToString("\n")); Prefs.setText(NO, no.joinToString("\n"))
        // (8.4.13) taken out: its songs marked one by one go too, so it leaves the tab whole
        if (!on) Prefs.setText(SONGS, SoundtrackRules.markSongs(albums.flatMap { it.second }.map { key(it) }, false, lines(SONGS)).joinToString("\n"))
        Music.musicVersion++
        val what = if (albums.size == 1) "“${albums[0].first.title}”" else "${albums.size} albums"
        Music.toast(if (on) "$what in Soundtracks" else "$what out of Soundtracks")
    }

    // ---- (8.4.13, the owner's) songs marked one by one ----
    private fun key(t: Track) = SoundtrackRules.songKey(t.title, t.artist)
    @Volatile private var markedSongs: Pair<String, Set<String>> = "" to emptySet()

    /** Whether you marked this song a soundtrack's on its own (a song's options). */
    fun songMarked(t: Track): Boolean = runCatching {
        val text = Prefs.text(SONGS)
        if (text.isEmpty()) return@runCatching false
        val got = markedSongs.takeIf { it.first == text }?.second
            ?: text.split('\n').filter { it.isNotBlank() }.toSet().also { markedSongs = text to it }
        key(t) in got
    }.getOrDefault(false)

    /** A song's options: these songs into Soundtracks one by one, or their marks off. */
    fun markSongs(tracks: List<Track>, on: Boolean) {
        Prefs.setText(SONGS, SoundtrackRules.markSongs(tracks.map { key(it) }, on, lines(SONGS)).joinToString("\n"))
        Music.musicVersion++
        val what = if (tracks.size == 1) "“${tracks[0].title}”" else "${tracks.size} songs"
        Music.toast(if (on) "$what in Soundtracks" else "$what out of Soundtracks")
    }

    /** One release as the Soundtracks tab has it: all of it when it's a soundtrack (not a song with no album), else
     *  only the songs of it you marked one by one; null when none of it is. */
    fun tabEntry(al: Album, songs: List<Track>): Pair<Album, List<Track>>? {
        if (!al.id.startsWith("single:") && has(al, songs)) return al to songs
        val marked = songs.filter { songMarked(it) }
        return if (marked.isEmpty()) null else al.copy(count = marked.size.toString()) to marked
    }

    /** Whether a release in the tab is a whole soundtrack (not only songs of it marked one by one). */
    fun whole(al: Album, songs: List<Track>): Boolean = !al.id.startsWith("single:") && has(al, songs)

    /** The Soundtracks tab's releases (Wrapped's Top soundtracks too): your albums as the music tabs have them (a song
     *  with no album, outside a release's folder, a single of its own), each by [tabEntry]. */
    fun tab(): List<Pair<Album, List<Track>>> = Music.albums().flatMap { (al, songs) ->
        if (songs.isNotEmpty() && songs.first().album.isEmpty() && songs.none { folderKind(Music.folderOf(it)) != null })
            songs.map { t -> Album("single:" + (t.file ?: t.id), t.title, t.artist.split(",")[0].trim(), count = "1") to listOf(t) }
        else listOf(al to songs)
    }.mapNotNull { (al, songs) -> tabEntry(al, songs) }
}
