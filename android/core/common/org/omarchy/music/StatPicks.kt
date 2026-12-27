package org.omarchy.music

/** Your picks in the stats: whose plays a joint credit's are (Joint artists), pairs of similar artists kept apart,
 *  one artist merged into another, which album or song plays count for, groups marked "Not a duplicate", singles
 *  left alone. The picks themselves are kept with the app's state in [Music]; the rules are in [StatPickRules].
 *  [Music] keeps the names the screens call and hands on. */
object StatPicks {
    fun dupeKey(g: List<Track>): String = StatPickRules.dupeKey(g.map { Music.lib.items[it.id]?.file ?: it.file ?: it.id })

    fun markNotDupe(g: List<Track>) {
        Music.notDupes = Music.notDupes + dupeKey(g); Music.saveState()
        Music.dupes = Music.dupes?.filter { it !== g }
        Music.toast("“${g[0].title}”: not a duplicate, remembered")
    }

    fun addSongPicks(more: Map<String, String>) { Music.songPicks = Music.songPicks + more; Music.saveState(); Stats.refresh(force = true, kept = true) }

    fun keepApart(from: String, to: String) {
        val k = StatPickRules.apartKey(from, to)
        if (k !in Music.similarKept) { Music.similarKept = Music.similarKept + k; Music.saveState() }
    }

    fun setArtistPick(credit: String, name: String?) {
        Music.artistPicks = if (name == null) Music.artistPicks - pairKey(credit) else Music.artistPicks + (pairKey(credit) to name)
        Music.saveState()
    }

    /** (9.0.5) The artists you merged into this one, as they were written if a song of yours or a play still says so. */
    fun mergedInto(name: String): List<String> {
        val keys = Music.artistPicks.filter { (k, v) -> v.isNotEmpty() && norm(v) == norm(name) && k != pairKey(name) }.keys
        if (keys.isEmpty()) return emptyList()
        val known = HashMap<String, String>()
        for (t in runCatching { Music.mySongs() }.getOrDefault(emptyList())) for (a in ownArtists(t.artist) + ArtistSongs.billedTo(t)) if (pairKey(a) in keys) known.putIfAbsent(pairKey(a), a)
        return keys.map { k -> known[k] ?: k.split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } } }.sorted()
    }

    /** Merge into… taken back: name is an artist of their own again, with their own plays (kept as "" and not just
     *  forgotten, so your other device doesn't bring the merge back). The songs' tags stay as they are. */
    fun unmergeArtist(name: String) {
        if (Music.artistPicks[pairKey(name)].isNullOrEmpty()) return
        setArtistPick(name, "")
        Stats.refresh(force = true, kept = true)
        Music.artistsVersion++; Music.musicVersion++
    }

    /** Merge into…: name's plays count as to's from now on, and name's songs the app downloaded get to in their tags
     *  (name's part of a pair's credit, or the whole credit). The desktop's merge_artist. */
    fun mergeArtist(name: String, to: String) {
        setArtistPick(name, to)
        val ctx = Music.ctx
        Music.bg({
            var n = 0
            for (t in Music.mySongs()) {
                val uri = Tags.editable(t) ?: continue
                val new = StatPickRules.merged(t.artist, name, to)
                if (new == t.artist) continue
                runCatching { Tags.write(ctx, uri, mapOf("artist" to new, "albumartist" to new)) }.onSuccess { n++; EditedSongs.note(t.copy(artist = new)) }
            }
            n
        }) { n, _ ->
            Music.toast(StatPickRules.mergedText(name, to, n ?: 0))
            Stats.refresh(force = true)
            Music.musicVersion++
        }
    }

    private var resolverCache: Pair<Any, (String) -> String>? = null
    /** artistResolver for your songs and your Joint artists… picks, kept until either changes. */
    fun artistResolver(): (String) -> String {
        val sig = listOf(Music.lib.items.size, Music.local.files.size, Music.musicVersion, Music.artistPicks)
        resolverCache?.let { if (it.first == sig) return it.second }
        val r = artistResolver(runCatching { Music.mySongs() }.getOrDefault(emptyList()), Music.artistPicks)
        resolverCache = sig to r
        return r
    }
}
