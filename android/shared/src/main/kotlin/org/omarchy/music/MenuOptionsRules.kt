package org.omarchy.music

/** The song options menu made your own (Settings › Personalization › Song options menu): the options you never use
 *  left out of it, so it is shorter. Nothing is taken away: an option left out comes back with a tick, and the menu
 *  says at its foot how many are hidden. Play, Select… and the options that belong to where you are (Remove from this
 *  playlist, Remove from the queue, Hide from stats…) are always there. A setting (the ids left out, a line each). */
object MenuOptionsRules {
    const val PREF = "menu_hidden"
    /** The order you put the options in (their ids, a line each; "": the app's own order). */
    const val ORDER = "menu_order"
    /** The row at the menu's foot while some are left out (it opens the list to tick them back). */
    const val FOOT = "Customize this menu…"

    /** An option that can be left out: its name in the list, and how its rows in the menu start (it may have two
     *  faces: Add to favorites, Remove from favorites). */
    class Option(val id: String, val name: String, vararg val starts: String)

    /** In the menu's own order. (Earlier ones are tried first: "Go to album" before "Go to".) */
    val ALL = listOf(
        Option("shuffle", "Shuffle play", "Shuffle play"),
        Option("radio", "Song radio", "Song radio"),
        Option("more", "More like this", "More like this"),
        Option("less", "Less like this", "Less like this"),
        Option("noauto", "Not for autoplay, radios or the DJ", "Not for autoplay", "Let autoplay"),
        Option("next", "Play after the current song", "Play after the current song"),
        Option("queue", "Add to the queue", "Add to the queue"),
        Option("playlist", "Add to a playlist…", "Add to a playlist"),
        Option("my_library", "Add to / Remove from My Library", "Add to My Library", "Remove from My Library"),   // (8.4.27) streamed songs
        Option("mood_right", "Mood is right", "Mood is right"),
        Option("mood_wrong", "Mood is wrong…", "Mood is wrong"),
        Option("soundtrack", "Mark as a soundtrack / Not a soundtrack", "Mark as a soundtrack", "Mark as soundtracks", "Not a soundtrack", "Not soundtracks"),
        Option("q_mood", "Queue a mood edit", "Queue a mood edit"),
        Option("q_version", "Queue a clean/explicit change", "Queue a clean/explicit"),
        Option("q_lyrics", "Queue a lyrics edit", "Queue a lyrics edit"),
        Option("q_cut", "Queue a cut/separate", "Queue a cut/separate"),
        Option("q_colour", "Queue a colour correction", "Queue a colour correction"),
        Option("cut", "Cut/Separate…", "Cut/Separate"),
        Option("colour", "Scene colour correction…", "Scene colour correction"),
        Option("length", "Correct the length", "Correct the length"),
        Option("plays", "Edit plays…", "Edit plays"),
        Option("later", "Add to Listen later playlist", "Add to Listen later"),
        Option("later_album", "Listen later: the album's songs I don't have", "Listen later: the album"),
        Option("fav", "Add to / Remove from favorites", "Add to favorites", "Remove from favorites"),
        Option("album", "Go to album", "Go to album"),
        Option("artist", "Go to the artist", "Go to "),
        Option("download", "Download / Remove download", "Download", "Remove download"),
        Option("tagger", "Tagger…", "Tagger"),
        Option("volume", "Volume…", "Volume"),
        Option("eq", "Custom EQ…", "Custom EQ"),
        Option("speed", "Speed…", "Speed"),
        Option("upgrade", "Upgrade to FLAC…", "Upgrade to FLAC"),
        Option("discovery", "Discovery playlist for the artist", "Discovery playlist for"),
        Option("location", "File location", "File location"),
        Option("mine", "This is a song of mine…", "This is a song of mine"),
        Option("identify", "Identify by sound…", "Identify by sound"),
        Option("credits", "Credits…", "Credits"),
        Option("discord", "Wrong Discord cover displayed…", "Wrong Discord cover"),
        Option("copy", "Copy the names", "Copy the names"),
        Option("card", "Share as a picture card…", "Share as a picture card"),
        Option("clip", "Share a clip with sound…", "Share a clip"),
        Option("send", "Send to the other device", "Send to the"),
        Option("share", "Share (the file)", "Share"),
        Option("delete", "Delete permanently…", "Delete permanently"),
        Option("follow", "Follow / Unfollow the artist", "Follow ", "Unfollow "),
    )

    /** Which option a row of the menu is; null: one that is always there. */
    fun idOf(label: String): String? = ALL.firstOrNull { o -> o.starts.any { label.startsWith(it) } }?.id

    fun parse(text: String): Set<String> = text.lines().map { it.trim() }.filter { id -> ALL.any { it.id == id } }.toSet()
    fun write(hidden: Set<String>) = ALL.map { it.id }.filter { it in hidden }.joinToString("\n")
    fun toggled(hidden: Set<String>, id: String): Set<String> = if (id in hidden) hidden - id else hidden + id

    /** The menu's rows as they are shown: without the ones left out; and how many rows that took off. */
    fun <T> shown(rows: List<T>, hidden: Set<String>, label: (T) -> String): Pair<List<T>, Int> {
        if (hidden.isEmpty()) return rows to 0
        val kept = rows.filter { idOf(label(it)) !in hidden }
        return kept to rows.size - kept.size
    }

    /** The options in your order: the ids kept, the ones it doesn't name (new in a later version) after them, as the app has them. */
    fun order(text: String): List<String> {
        val ids = ALL.map { it.id }
        val mine = text.lines().map { it.trim() }.filter { it in ids }.distinct()
        return mine + ids.filter { it !in mine }
    }
    fun writeOrder(order: List<String>) = if (order == ALL.map { it.id }) "" else order.joinToString("\n")
    /** The order with the option one place up (by = -1) or down (+1); as it is at either end. */
    fun moved(order: List<String>, id: String, by: Int): List<String> {
        val i = order.indexOf(id); val j = i + by
        if (i < 0 || j !in order.indices) return order
        return order.toMutableList().also { it[i] = order[j]; it[j] = id }
    }
    /** The order with the option dragged a number of places up (steps < 0) or down, as far as the list goes. */
    fun dragged(order: List<String>, id: String, steps: Int): List<String> {
        val i = order.indexOf(id)
        if (i < 0 || steps == 0) return order
        return order.toMutableList().also { it.removeAt(i); it.add((i + steps).coerceIn(0, it.size), id) }
    }
    fun byId(id: String): Option? = ALL.firstOrNull { it.id == id }

    /** The menu's rows in your order: the options that can be moved change places among themselves; the ones that are
     *  always there (Play, Select…, the place's own) stay where they are. */
    fun <T> ordered(rows: List<T>, order: List<String>, label: (T) -> String): List<T> {
        val rank = order.withIndex().associate { it.value to it.index }
        val ids = rows.map { idOf(label(it)) }
        val sorted = rows.indices.filter { ids[it] != null }.sortedBy { rank[ids[it]] ?: Int.MAX_VALUE }.map { rows[it] }.iterator()   // (a stable sort: an option's two rows keep their order)
        return rows.indices.map { if (ids[it] != null) sorted.next() else rows[it] }
    }

    fun note(hidden: Set<String>, order: List<String>): String = note(hidden) + if (order != ALL.map { it.id }) ", in your own order" else ""
    fun note(hidden: Set<String>) = when (hidden.size) { 0 -> "Every option is in the menu"; 1 -> "1 option left out"; else -> "${hidden.size} options left out" }
    fun footText(n: Int) = "$FOOT ($n hidden here)"
}
