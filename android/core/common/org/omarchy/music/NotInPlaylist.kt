package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** (9.0.5, the owner's: "songs that are in my music or the library that aren't in the playlist") A playlist's Show › In my
 *  music, not in this playlist: your songs here and your streamed library, less the playlist's ([FavShownRules.outside]).
 *  Worked out away from the screen, again when the playlist or your music changes. */
object NotInPlaylist {
    private var made by mutableStateOf<Pair<List<Any>, List<Track>>?>(null)
    private var asked: List<Any>? = null

    /** (blocking) Those songs. */
    fun now(p: Playlist): List<Track> = FavShownRules.outside(Music.mySongs() + StreamLibrary.songs(), p.tracks)

    /** Those songs; the last ones known while they're worked out again; null: not known yet. */
    fun of(p: Playlist): List<Track>? {
        val at = listOf<Any>(p.id, System.identityHashCode(p.tracks), p.tracks.size, Music.songsVersion, Music.musicVersion)
        val have = made
        if (have?.first == at) return have.second
        if (asked != at) { asked = at; Music.bg({ now(p) }) { l, _ -> if (l != null && asked == at) made = at to l } }
        return have?.takeIf { it.first[0] == p.id }?.second
    }
}
