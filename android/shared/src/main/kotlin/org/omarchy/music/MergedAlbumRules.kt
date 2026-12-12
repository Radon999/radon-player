package org.omarchy.music

/** Plays you merged into a song of yours belong to that song on every device (7.0.2). A merge writes down the album
 *  the plays go on: the album of your copy on the device you merged on. Your other device's copy of the same song can
 *  be on another album (another edition, a single), and there the merged plays were on an album its copy isn't on, so
 *  they were listed in Plays not in your music again, and merging them there only moved them back, to and fro between
 *  the two devices. So: plays that a merge of yours put on an album are your copy's, whichever album that copy is on. */
object MergedAlbumRules {
    /** Every (song, album) a merge note puts plays on: the song as it counts now (after your song merges), the album
     *  by its key ([PlaysApart.albumKey]). albumPicks: "title|artist|album" (or "|*") to the album; songPicks:
     *  "title|artist" to "title\u0000artist". */
    fun merged(albumPicks: Map<String, String>, songPicks: Map<String, String>): Set<Triple<String, String, String>> {
        val out = HashSet<Triple<String, String, String>>()
        for ((k, album) in albumPicks) {
            if (album.isBlank()) continue
            val a = k.indexOf('|'); val b = if (a < 0) -1 else k.indexOf('|', a + 1)
            if (b < 0) continue
            var song = k.substring(0, a) to k.substring(a + 1, b)
            // the name those plays count under now (a song merged into another name), followed a few steps
            repeat(4) {
                val to = songPicks["${song.first}|${song.second}"]?.takeIf { it.isNotEmpty() }?.split("\u0000") ?: return@repeat
                val next = statsKey(to[0], to.getOrElse(1) { "" }.ifEmpty { song.second })
                if (next == song) return@repeat
                song = next
            }
            val key = PlaysApart.albumKey(album)
            if (key.isNotEmpty()) out += Triple(song.first, song.second, key)
        }
        return out
    }

    fun has(set: Set<Triple<String, String, String>>, title: String, artist: String, album: String): Boolean {
        if (set.isEmpty() || album.isBlank()) return false
        val k = statsKey(title, artist)
        return Triple(k.first, k.second, PlaysApart.albumKey(album)) in set
    }
}
