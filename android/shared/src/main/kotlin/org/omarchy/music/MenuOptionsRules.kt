package org.omarchy.music

/** The song options menu made your own (Settings › Personalization › Song options menu): the options you never use
 *  left out of it, so it is shorter, and the rest in your order. Nothing is taken away: an option left out comes back
 *  with a tick, and the menu says at its foot how many are hidden. (9.1.7, the owner's) Every option there is, in any
 *  place and for any selection: one that belongs to a place (Remove from this playlist…) keeps the place you gave it,
 *  and simply isn't there where it doesn't apply. A setting (the ids left out, a line each). */
object MenuOptionsRules {
    const val PREF = "song_menu_hidden"
    /** Where it was kept until 9.1.6: the ☰ menu's hidden entries are kept under that name too, so each wiped the other's. */
    const val OLD = "menu_hidden"
    private const val NONE = "none"
    /** The order you put the options in (their ids, a line each; "": the app's own order). */
    const val ORDER = "menu_order"
    /** The row at the menu's foot while some are left out (it opens the list to tick them back). */
    const val FOOT = "Customize this menu…"

    /** An option of the menu: its name in the list, and how its rows in the menu start (it may have two
     *  faces: Add to favorites, Remove from favorites). */
    class Option(val id: String, val name: String, vararg val starts: String)

    /** In the menu's own order. (A row is the option with the longest start it has: "Go to album", not "Go to ".) */
    val ALL = listOf(
        Option("play_now", "Play now (in the queue)", "Play now"),
        Option("unqueue", "Remove from the queue", "Remove from the queue"),
        Option("play", "Play", "Play"),
        Option("shuffle", "Shuffle play", "Shuffle play"),
        Option("radio", "Song radio", "Song radio"),
        Option("more", "More like this", "More like this"),
        Option("less", "Less like this", "Less like this"),
        Option("noauto", "Not for autoplay, radios or the DJ", "Not for autoplay", "Let autoplay"),
        Option("next", "Play after the current song", "Play after the current song"),
        Option("queue", "Add to the queue", "Add to the queue"),
        Option("playlist", "Add to a playlist…", "Add to a playlist"),
        Option("pair", "Create a transition pair", "Create a transition pair"),
        Option("not_mood", "Not this mood…", "Not this mood"),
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
        Option("plays_why", "Copy where these plays come from (in stats lists)", "Copy where these plays"),
        Option("have_here", "I have this here (in the other device's songs)", "I have this here"),
        Option("unstat", "Hide from stats (in stats lists)", "Hide from stats"),
        Option("later", "Add to / Remove from Listen later", "Add to Listen later", "Remove from Listen later"),
        Option("later_album", "Listen later: the album's songs I don't have", "Listen later: the album"),
        Option("fav", "Add to / Remove from favorites", "Add to favorites", "Remove from favorites"),
        Option("album", "Go to album", "Go to album"),
        Option("artist", "Go to the artist", "Go to "),
        Option("copy_there", "Copy from the other device", "Copy from "),
        Option("delete_there", "Delete from the other device…", "Delete from "),
        Option("download", "Download / Remove download", "Download", "Remove download"),
        Option("tagger", "Tagger…", "Tagger"),
        Option("volume", "Volume…", "Volume"),
        Option("eq", "Custom EQ…", "Custom EQ"),
        Option("speed", "Speed…", "Speed"),
        Option("upgrade", "Upgrade to FLAC…", "Upgrade to FLAC"),
        Option("discovery", "Discovery playlist for the artist", "Discovery playlist for"),
        Option("location", "File location", "File location"),
        Option("mine", "This is a song of mine…", "This is a song of mine"),
        Option("mine_undo", "Undo: other songs counted as this one", "Undo: "),
        Option("artist_page", "Hide from / Show on the artist's page", "Hide from ", "Show on "),
        Option("add_open", "Add to the open playlist (in its songs not in it)", "Add to “"),
        Option("unlist", "Remove from this playlist (in a playlist)", "Remove from this playlist"),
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
        Option("select", "Select…", "Select…"),
    )

    private val STARTS = ALL.flatMap { o -> o.starts.map { it to o.id } }.sortedByDescending { it.first.length }
    /** Which option a row of the menu is; null: none of them (the menu's own foot). */
    fun idOf(label: String): String? = STARTS.firstOrNull { label.startsWith(it.first) }?.second

    fun parse(text: String): Set<String> = text.lines().map { it.trim() }.filter { id -> ALL.any { it.id == id } }.toSet()
    fun write(hidden: Set<String>) = ALL.map { it.id }.filter { it in hidden }.joinToString("\n")
    /** The options left out, as they are kept now ([PREF]), else as they were before ([OLD]). */
    fun hidden(now: String, before: String): Set<String> = if (now.isNotBlank()) parse(now) else parse(before.replace(';', '\n'))
    fun keep(hidden: Set<String>) = write(hidden).ifEmpty { NONE }
    fun toggled(hidden: Set<String>, id: String): Set<String> = if (id in hidden) hidden - id else hidden + id

    /** The menu's rows as they are shown: without the ones left out; and how many rows that took off. */
    fun <T> shown(rows: List<T>, hidden: Set<String>, label: (T) -> String): Pair<List<T>, Int> {
        if (hidden.isEmpty()) return rows to 0
        val kept = rows.filter { idOf(label(it)) !in hidden }
        return kept to rows.size - kept.size
    }

    /** The options in your order: the ids kept, and each one it doesn't name (new in a later version) right after the one
     *  it follows in the app's own order, so Play is still at the top of an order made before it could be moved. */
    fun order(text: String): List<String> {
        val ids = ALL.map { it.id }
        val mine = text.lines().map { it.trim() }.filter { it in ids }.distinct()
        if (mine.isEmpty()) return ids
        val out = mine.toMutableList()
        ids.forEachIndexed { i, id -> if (id !in out) out.add(if (i == 0) 0 else out.indexOf(ids[i - 1]) + 1, id) }
        return out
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

    /** The menu's rows in your order; a row that is no option stays where it is. */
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
