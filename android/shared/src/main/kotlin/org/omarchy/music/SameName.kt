package org.omarchy.music

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** (9.0.4, the owner's: starring or skipping one "Clouds" by Imagine Dragons counted for the other too) What is kept by
 *  name and artist (favorites, skips, what you said of a song): a second song of that name (another album and another
 *  length, [StreamLibraryRules.same]) has its album after a mark in its key. Which of the two has the plain key depends
 *  on which came first, so two devices can have them the other way round: before a sync puts them together, both sides'
 *  keys are made to mean the same song ([aligned]). */
object SameName {
    const val MARK = '\u0001'

    /** The keys with an album, by the plain key they belong to. */
    fun marked(keys: Collection<String>): Map<String, List<String>> = keys.filter { MARK in it }.groupBy { it.substringBefore(MARK) }

    /** The key of a song (c: its album and length) of the plain key base, among the keys there are of that name (at:
     *  whose each is): its own one, or the one it would be given. */
    fun key(base: String, keys: List<String>, c: StreamLibraryRules.Copy, at: (String) -> StreamLibraryRules.Copy): String =
        if (keys.isEmpty()) base else keys.getOrNull(StreamLibraryRules.which(c, keys.map(at)))
            ?: if (base in keys) StreamLibraryRules.apart(base, c) else base

    /** How a synced file's entries are told apart. */
    class Kind(
        /** Whose an entry is. */
        val copy: (JsonElement?) -> StreamLibraryRules.Copy,
        /** When it was made: the first one has the plain key (0: not told, then by album). */
        val at: (JsonElement) -> Double = { 0.0 },
        /** Whether here's and there's entry of the plain key, of two songs, were one entry on both devices before this
         *  (every version until 9.0.4 kept the two songs as one). */
        val wasOne: (here: JsonElement, there: JsonElement, base: JsonElement?) -> Boolean,
        /** What was one: stays one (counts can't be split, nor counted twice), or is both songs' (null). */
        val join: ((entry: JsonElement, owner: JsonElement) -> JsonElement)? = null)

    private fun trackCopy(v: JsonElement?) = StreamLibraryRules.Copy(v["track"]["album"].str.orEmpty().trim(), v["track"]["duration"].dbl ?: 0.0)
    private fun ownCopy(v: JsonElement?) = StreamLibraryRules.Copy(v["album"].str.orEmpty().trim(), v["length"].dbl ?: 0.0)
    private fun times(v: JsonElement) = (v["skips_at"].list + v["full_at"].list).mapNotNullTo(HashSet()) { it.long }

    val KINDS: Map<String, Kind> = mapOf(
        "favorites.json" to Kind(::trackCopy, { it["added"].dbl ?: 0.0 }, { l, r, b -> b != null && l["added"].dbl == r["added"].dbl }),
        "skips.json" to Kind(::trackCopy, wasOne = { l, r, b -> b != null || times(l).let { a -> times(r).any { it in a } } },
            join = { e, owner -> JsonObject((e as JsonObject) + ("track" to (owner["track"] ?: e["track"]!!))) }),
        "taste.json" to Kind(::ownCopy, wasOne = { _, _, b -> b != null && !ownCopy(b).known }),
    )

    /** The three sides of a sync (as last synced, here, there) with each song under one key on all of them. Names with
     *  one song are left as they are. */
    fun aligned(kind: Kind, base: JsonObject?, local: JsonObject, remote: JsonObject): Triple<JsonObject?, JsonObject, JsonObject> {
        val byName = HashMap<String, MutableList<JsonElement>>()
        for (side in listOf(local, remote)) for ((k, v) in side) byName.getOrPut(k.substringBefore(MARK)) { ArrayList(2) } += v
        val first = compareBy<JsonElement>({ kind.at(it) }, { MoodExampleRules.albumPart(kind.copy(it).album) }, { kind.copy(it).length })
        val owners = HashMap<String, StreamLibraryRules.Copy>()
        val joined = HashMap<String, JsonElement>(); val anew = HashSet<String>()
        for ((name, all) in byName) {
            if (all.size < 2) continue
            val c = kind.copy(all[0])
            if (all.all { StreamLibraryRules.same(kind.copy(it), c) }) continue
            val l = local[name]; val r = remote[name]
            if (l != null && r != null && !StreamLibraryRules.same(kind.copy(l), kind.copy(r)) && kind.wasOne(l, r, base?.get(name))) {
                if (kind.join == null) anew += name
                else { val o = minOf(l, r, first); joined[name] = o; owners[name] = kind.copy(o); continue }
            }
            owners[name] = kind.copy(all.minWith(first))
        }
        if (owners.isEmpty()) return Triple(base, local, remote)
        fun fix(side: JsonObject, isBase: Boolean): JsonObject {
            val out = LinkedHashMap<String, JsonElement>()
            for ((k, v) in side) {
                val name = k.substringBefore(MARK)
                val owner = owners[name]
                if (owner == null) { out[k] = v; continue }
                if (isBase && name in anew) continue   // as if never synced: each device's is kept
                val o = joined[name]
                if (o != null && k == name) { out[k] = kind.join!!(v, o); continue }
                var to = StreamLibraryRules.moodKeyFor(name, kind.copy(v), owner)
                if (to in out || (o != null && to == name && name in side)) { if (kind.join == null) continue; while (to in out || to == name) to += MARK }
                out[to] = v
            }
            return JsonObject(out)
        }
        return Triple(base?.let { fix(it, true) }, fix(local, false), fix(remote, false))
    }
}
