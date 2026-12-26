package org.omarchy.music

/** (8.4.57, the owner's: "keep a size-limited store of them") The store of streamed songs fetched whole (the next song
 *  fetched ahead): kept between runs, so a streamed song played again downloads nothing. It holds up to [LIMIT]; past
 *  that the songs used longest ago go first. Pure. */
object StreamStoreRules {
    /** How much the store may hold: 1 GB (about a dozen hi-res songs, or thirty in CD quality). */
    const val LIMIT = 1024L * 1024 * 1024

    /** Which songs go so the store fits in [limit]: of (id, bytes, last used), the ones used longest ago first, never
     *  [keep] (the song just fetched, about to play). Empty when it fits already. */
    fun toDrop(songs: List<Triple<String, Long, Long>>, keep: String, limit: Long = LIMIT): List<String> {
        var total = songs.sumOf { it.second }
        val out = ArrayList<String>()
        for ((id, bytes, _) in songs.sortedBy { it.third }) {
            if (total <= limit) break
            if (id == keep) continue
            out += id; total -= bytes
        }
        return out
    }
}
