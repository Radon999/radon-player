package org.omarchy.music

/** Show (the menu beside Sort on every list of songs): every song, or only one kind of them. Each kind is a fact
 *  about a song and whether it's wanted true or false: a favorite or not, on this device or streamed, played or
 *  never, with lyrics or without, lossless or not, with a mood or without, added lately. */
object FavShownRules {
    const val ALL = "all"
    const val FAV = "fav"
    const val NOT = "not"
    const val HERE = "here"
    const val STREAM = "stream"
    const val PLAYED = "played"
    const val UNPLAYED = "unplayed"
    const val LYRICS = "lyrics"
    const val NO_LYRICS = "nolyrics"
    const val LOSSLESS = "lossless"
    const val LOSSY = "lossy"
    const val MOOD = "mood"
    const val NO_MOOD = "nomood"
    const val RECENT = "recent"
    /** "Added in the last 30 days". */
    const val RECENT_DAYS = 30

    /** One choice: its key, the menu's words, the fact it goes by with the answer wanted, and what an empty list says. */
    class Kind(val key: String, val name: String, val fact: String, val want: Boolean, val none: String)

    val KINDS = listOf(
        Kind(FAV, "Favorites only", "fav", true, "No favorites here"),
        Kind(NOT, "Non-favorites only", "fav", false, "Every song here is a favorite"),
        Kind(HERE, "On this device only", "here", true, "None of these is on this device"),
        Kind(STREAM, "Streaming only", "here", false, "Every song here is on this device"),
        Kind(PLAYED, "Played only", "played", true, "You haven't played any of these"),
        Kind(UNPLAYED, "Never played only", "played", false, "You've played every song here"),
        Kind(LYRICS, "With lyrics only", "lyrics", true, "No song here has lyrics the app knows of"),
        Kind(NO_LYRICS, "Without lyrics only", "lyrics", false, "Every song here has lyrics"),
        Kind(LOSSLESS, "Lossless only", "lossless", true, "No lossless files here"),
        Kind(LOSSY, "Not lossless only", "lossless", false, "Every song here is lossless"),
        Kind(MOOD, "With a mood only", "mood", true, "No song here has a mood yet"),
        Kind(NO_MOOD, "No mood yet only", "mood", false, "Every song here has a mood"),
        Kind(RECENT, "Added in the last $RECENT_DAYS days", "recent", true, "Nothing here was added in the last $RECENT_DAYS days"),
    )
    val MODES = listOf(ALL) + KINDS.map { it.key }
    private fun kind(mode: String) = KINDS.firstOrNull { it.key == mode }

    /** The menu's words for each. */
    fun name(mode: String): String = kind(mode)?.name ?: "All songs"
    /** The button's words: what is shown now. */
    fun chip(mode: String): String = when (mode) {
        FAV -> "★ Favorites only ▾"; NOT -> "☆ Non-favorites only ▾"
        else -> kind(mode)?.let { "Show: ${it.name} ▾" } ?: "Show: All ▾"
    }
    /** What an empty list says while it's narrowed ("" when it isn't). */
    fun none(mode: String): String = kind(mode)?.none.orEmpty()

    /** Whether a song added at [added] (seconds; 0: not known) came in the last [RECENT_DAYS] days before [now]. */
    fun recent(added: Double, now: Double): Boolean = added > 0 && now - added < RECENT_DAYS * 86_400.0

    /** The songs to show, in the order they came: all of them (the very list, untouched), or only the kind picked.
     *  [fact]: whether a fact ("fav", "here", "played", "lyrics", "lossless", "mood", "recent") is true of a song. */
    fun <T> only(list: List<T>, mode: String, fact: (String, T) -> Boolean): List<T> {
        val k = kind(mode) ?: return list
        return list.filter { fact(k.fact, it) == k.want }
    }
}
