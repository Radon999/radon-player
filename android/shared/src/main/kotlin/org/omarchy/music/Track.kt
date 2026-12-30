package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A song, the way the desktop app keeps one (same JSON keys), from any service or a file. */
@Serializable
data class Track(
    val id: String,
    val source: String = "ytm",
    val title: String = "Unknown",
    val artist: String = "Unknown artist",
    val album: String = "",
    val duration: Double = 0.0,
    val thumb: String = "",
    val isrc: String? = null,
    val tidal: Long? = null,
    val apple: String? = null,
    val spotify: String? = null,
    val file: String? = null,          // a song on the phone: its content:// address
    val queued: Boolean = false,       // waiting in your queue (you put it there)
    val added: Double = 0.0,           // when it came into your music
    val plays: Int = 0,                // Most played: how often
    val dj: Int = 0,                   // the DJ's set it is in (0: none)
    val handsFree: Boolean = false,    // (9.2.5) put in the queue by a hands-free command
    val from: String = "",             // (9.2.5) put in the queue by hand: the list it was taken from
) {
    /** As a playlist or the play history keeps it: enough to show and play it again. */
    fun slim() = copy(queued = false, plays = 0, added = 0.0, dj = 0, handsFree = false, from = "")
    /** This song in o's place in the queue: with the marks o has there. */
    fun inPlaceOf(o: Track) = copy(queued = o.queued, dj = o.dj, plays = o.plays, handsFree = o.handsFree, from = o.from)
    val isFile get() = source == "file"
}

/** An album on an artist's page, or a playlist of a service. */
@Serializable
/** [kind]: what the service calls the release ("ALBUM", "EP", "SINGLE"), when it says; empty otherwise. */
data class Album(val id: String, val title: String, val sub: String = "", val thumb: String = "", val count: String = "", val kind: String = "")

/** What a search found: songs, and the artists and albums whose names you typed. Albums of
 *  your own songs carry their songs in albumTracks (by the album's id). */
data class Found(val songs: List<Track>, val artists: List<Album> = emptyList(), val albums: List<Album> = emptyList(),
                 val albumTracks: Map<String, List<Track>> = emptyMap(),
                 /** Songs that are just what was typed (SearchRank.best): shown first, as Best match. */
                 val best: List<Track> = emptyList()) {
    val isEmpty get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty()
}

/** An artist's page: their top songs and their albums, from whichever service knew them. */
data class ArtistInfo(val name: String, val thumb: String, val top: List<Track>, val albums: List<Album>,
                      val source: String = "", val topSource: String = "",
                      /** The service's own id for them ("" unknown), and releases of others they are on (compilations). */
                      val id: String = "", val also: List<Album> = emptyList())

/** One of several artists a service has under the same name: its id there, and what tells it from the others. */
data class ArtistChoice(val id: String, val name: String, val thumb: String = "", val hint: String = "")

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false; isLenient = true }

class NoLosslessMatch(msg: String) : RuntimeException(msg)
