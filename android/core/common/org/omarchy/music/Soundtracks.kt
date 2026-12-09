package org.omarchy.music

/** Your soundtracks (the Music menu's Soundtracks tab): the albums whose name says so, and the ones you marked
 *  (hold an album › Mark as a soundtrack, or Select several). They go across with Sync (ordinary settings: the
 *  device that changed them last has them whole). See [SoundtrackRules]. */
object Soundtracks {
    private const val YES = "soundtracks_marked"       // albums you marked (keys, one per line)
    private const val NO = "soundtracks_not"           // albums named like one that you said aren't
    private fun lines(k: String) = Prefs.text(k).split('\n').filter { it.isNotBlank() }
    private fun lead(songs: List<Track>, al: Album) = songs.firstOrNull()?.artist?.let { splitArtists(it).firstOrNull() ?: it } ?: al.sub

    fun has(al: Album, songs: List<Track>): Boolean = SoundtrackRules.isSoundtrack(al.title, lead(songs, al), lines(YES), lines(NO))

    fun mark(albums: List<Pair<Album, List<Track>>>, on: Boolean) {
        var yes = lines(YES); var no = lines(NO)
        for ((al, songs) in albums) SoundtrackRules.mark(al.title, lead(songs, al), on, yes, no).let { yes = it.first; no = it.second }
        Prefs.setText(YES, yes.joinToString("\n")); Prefs.setText(NO, no.joinToString("\n"))
        Music.musicVersion++
        val what = if (albums.size == 1) "“${albums[0].first.title}”" else "${albums.size} albums"
        Music.toast(if (on) "$what in Soundtracks" else "$what out of Soundtracks")
    }
}
