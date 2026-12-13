package org.omarchy.music

/** Shuffle and custom playlists (8.2, Settings › Personalization): playlists of presets and scenes that you put
 *  together, and the shuffle that goes through your favourites or through the playlists you choose. One thing in a
 *  playlist is "p:" and a preset's key, or "s:" and a scene's row key ("s:d:Embers", "s:c:s3"). A scene put on from
 *  here is drawn as its preview shows it, in its own colour, whatever cover is playing. Pure. */
object LookListRules {
    const val PREF = "look_playlists"          // one playlist a line: id ⇥ name ⇥ its things, ";" between them
    const val KIND = "look_shuffle_kind"       // what the shuffle goes through
    const val EVERY = "look_shuffle_every"     // "5", "10", "15", "30" (minutes) or "song"
    const val FROM = "look_shuffle_from"       // "": your favourites; else the playlists' ids, "," between them

    const val PRESETS = "presets"; const val SCENES = "scenes"; const val ENERGY = "energy"; const val ALL = "all"
    val KINDS = listOf(PRESETS to "Personalization preset shuffle", SCENES to "Scene shuffle", ENERGY to "Energy scene shuffle", ALL to "Shuffle all")
    fun kind(text: String?) = text?.takeIf { k -> KINDS.any { it.first == k } } ?: PRESETS

    const val SONG = "song"
    val TIMES = listOf(5, 10, 15, 30)
    val EVERYS: List<Pair<String, String>> = TIMES.map { it.toString() to "$it minutes" } + (SONG to "Every song change")
    /** What is kept for "Change every": minutes as before (15 to start with), or every song. */
    fun every(text: String?, minutes: Int): String = if (text == SONG) SONG else (text?.toIntOrNull()?.takeIf { it in TIMES } ?: minutes.takeIf { it in TIMES } ?: 15).toString()

    data class Playlist(val id: String, val name: String, val items: List<String>)

    fun preset(key: String) = "p:$key"
    fun scene(rowKey: String) = "s:" + SceneBookRules.real(rowKey)
    fun isPreset(item: String) = item.startsWith("p:")
    fun isScene(item: String) = item.startsWith("s:")
    fun keyOf(item: String) = item.drop(2)

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    fun write(all: List<Playlist>): String = all.joinToString("\n") { p -> listOf(clean(p.id), clean(p.name), p.items.joinToString(";") { clean(it).replace(";", ",") }).joinToString("\t") }
    fun parse(text: String?): List<Playlist> {
        val out = LinkedHashMap<String, Playlist>()
        for (l in text.orEmpty().lines()) {
            val f = l.split("\t")
            if (f.size < 2 || f[0].isBlank() || f[1].isBlank()) continue
            val items = f.getOrNull(2).orEmpty().split(";").map { it.trim() }.filter { isPreset(it) || isScene(it) }.distinct()
            // (the same playlist from the phone and from the PC, after a sync: one, with what both hold)
            val had = out[f[0].trim()]
            out[f[0].trim()] = if (had == null) Playlist(f[0].trim(), f[1].trim(), items) else had.copy(items = (had.items + items).distinct())
        }
        return out.values.toList()
    }

    fun newId(all: List<Playlist>, stamp: Long): String { var id = "pl" + stamp.toString(36); while (all.any { it.id == id }) id += "x"; return id }
    /** Why a playlist can't have that name ("": it can). */
    fun nameProblem(all: List<Playlist>, name: String, but: String = ""): String = when {
        name.isBlank() -> "Give the playlist a name"
        all.any { it.id != but && it.name.equals(name.trim(), ignoreCase = true) } -> "A playlist of yours has that name already"
        else -> ""
    }
    fun added(all: List<Playlist>, id: String, name: String): List<Playlist> = all + Playlist(id, clean(name), emptyList())
    fun renamed(all: List<Playlist>, id: String, name: String): List<Playlist> = all.map { if (it.id == id) it.copy(name = clean(name)) else it }
    fun deleted(all: List<Playlist>, id: String): List<Playlist> = all.filter { it.id != id }
    /** The playlist with these put in it (each once), and how many were new to it. */
    fun with(all: List<Playlist>, id: String, items: List<String>): Pair<List<Playlist>, Int> {
        var n = 0
        val next = all.map { p -> if (p.id != id) p else { val now = (p.items + items).distinct(); n = now.size - p.items.size; p.copy(items = now) } }
        return next to n
    }
    fun without(all: List<Playlist>, id: String, item: String): List<Playlist> = all.map { if (it.id == id) it.copy(items = it.items - item) else it }

    /** The playlists the shuffle goes through (none: your favourites). Ones deleted since are left out. */
    fun from(text: String?, all: List<Playlist>): List<Playlist> {
        val ids = text.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return all.filter { it.id in ids }
    }
    fun fromText(ids: Collection<String>): String = ids.joinToString(",")

    /** What the shuffle goes through: from the playlists chosen (or your favourites: [favourites], presets and scenes
     *  alike), the ones of its kind that are still there. energy: whether a scene (by its row key) is an energy scene;
     *  null: there is no such scene any more. known: whether a preset of that key is still there. */
    fun pool(kind: String, lists: List<Playlist>, favourites: List<String>, known: (String) -> Boolean, energy: (String) -> Boolean?): List<String> {
        val all = (if (lists.isEmpty()) favourites else lists.flatMap { it.items }).distinct()
        return all.filter { item ->
            if (isPreset(item)) (kind == PRESETS || kind == ALL) && known(keyOf(item))
            else when (energy(keyOf(item))) { null -> false; true -> kind == ENERGY || kind == ALL; false -> kind == SCENES || kind == ALL }
        }
    }

    /** The next one: any of the pool but the one put on last (when there is another). */
    fun next(pool: List<String>, last: String, rnd: kotlin.random.Random = kotlin.random.Random.Default): String? =
        pool.filter { it != last }.ifEmpty { pool }.randomOrNull(rnd)

    /** Whether the minutes have gone by (never by the clock when it changes with every song). */
    fun due(every: String, lastAt: Long, now: Long): Boolean = every != SONG && now - lastAt >= (every.toIntOrNull() ?: 15) * 60_000L

    /** "with every song" or "every 15 minutes". */
    fun everyWords(every: String): String = if (every == SONG) "with every song" else "every $every minutes"
    /** What the settings say under the shuffle's switch. */
    fun note(kind: String, lists: List<Playlist>, size: Int, every: String): String {
        val what = when (kind) { SCENES -> "scene"; ENERGY -> "energy scene"; ALL -> "preset or scene"; else -> "preset" }
        val whatMany = when (kind) { SCENES -> "scenes"; ENERGY -> "energy scenes"; ALL -> "presets and scenes"; else -> "presets" }
        val where = if (lists.isEmpty()) "favourite " else ""
        val of = if (lists.isEmpty()) "" else " from " + (if (lists.size == 1) "“${lists[0].name}”" else "${lists.size} playlists")
        val whenText = everyWords(every)
        return when (size) {
            0 -> if (lists.isEmpty()) "No favourite $whatMany yet: favourite some (★) and it starts going through them" else "No $whatMany in ${if (lists.size == 1) "that playlist" else "those playlists"} yet"
            1 -> "Only one $where$what$of: add more to shuffle between them"
            else -> "Shuffling $size $where$whatMany$of, $whenText"
        }
    }
}

/** (8.2) What you copied from another kind (Copy to…): a scene made from a preset, a lyrics card made from a scene…
 *  Each is listed under "Copied from other sources" in its menu, apart from the ones you made from nothing. Kept as
 *  "its key ⇥ the kind it came from" a line, and it stays so after you edit the copy. Pure. */
object CopiedRules {
    const val PREF = "copied_made"
    const val SECTION = "Copied from other sources"
    fun parse(text: String?): Map<String, String> = text.orEmpty().lines().mapNotNull { l ->
        val f = l.split("\t"); if (f[0].isBlank()) null else f[0].trim() to f.getOrNull(1).orEmpty().trim() }.toMap()
    fun added(text: String?, key: String, kind: String): String =
        (parse(text) + (key.replace('\t', ' ').trim() to kind)).entries.joinToString("\n") { it.key + "\t" + it.value }
    fun removed(text: String?, key: String): String = (parse(text) - key).entries.joinToString("\n") { it.key + "\t" + it.value }
}
