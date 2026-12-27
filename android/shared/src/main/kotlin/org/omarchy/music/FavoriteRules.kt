package org.omarchy.music

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** (9.0.4, the owner's: starring one "Clouds" by Imagine Dragons starred the other too) Favorites are kept by name and
 *  artist; a second song of that name (another album and another length, [StreamLibraryRules.same]) has its album after a
 *  mark in its key. Which of the two has the plain key depends on which was starred first, so two devices can have them
 *  the other way round: before a sync puts them together, both sides' keys are made to mean the same song. */
object FavoriteRules {
    const val MARK = '\u0001'

    private fun copy(v: JsonElement?) = StreamLibraryRules.Copy(v["track"]["album"].str.orEmpty().trim(), v["track"]["duration"].dbl ?: 0.0)

    /** The three sides of a sync (as last synced, here, there) with each song under one key on all of them: of two
     *  songs of one name, the one starred first (then by its album) has the plain key. Nothing else is changed. */
    fun aligned(base: JsonObject?, local: JsonObject, remote: JsonObject): Triple<JsonObject?, JsonObject, JsonObject> {
        val plain = HashMap<String, MutableList<JsonElement>>()
        for (side in listOf(local, remote)) for ((k, v) in side) plain.getOrPut(k.substringBefore(MARK)) { ArrayList(2) } += v
        val owners = HashMap<String, StreamLibraryRules.Copy>()
        for ((k, all) in plain) {
            if (all.size < 2) continue
            val first = copy(all[0])
            if (all.all { StreamLibraryRules.same(copy(it), first) }) continue
            owners[k] = copy(all.minWith(compareBy({ it["added"].dbl ?: 0.0 }, { MoodExampleRules.albumPart(copy(it).album) })))
        }
        if (owners.isEmpty()) return Triple(base, local, remote)
        fun fix(side: JsonObject): JsonObject {
            val out = LinkedHashMap<String, JsonElement>()
            for ((k, v) in side) {
                val name = k.substringBefore(MARK)
                val owner = owners[name]
                out.putIfAbsent(if (owner == null) k else StreamLibraryRules.moodKeyFor(name, copy(v), owner), v)
            }
            return JsonObject(out)
        }
        return Triple(base?.let { fix(it) }, fix(local), fix(remote))
    }
}
