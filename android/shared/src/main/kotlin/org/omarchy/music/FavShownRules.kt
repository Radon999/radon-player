package org.omarchy.music

/** Show (the menu beside Sort on every list of songs): every song, or only one kind of them: your favorites or the
 *  ones that aren't, the ones on this device or the ones you'd stream, the ones you've played or never have. */
object FavShownRules {
    const val ALL = "all"
    const val FAV = "fav"
    const val NOT = "not"
    const val HERE = "here"
    const val STREAM = "stream"
    const val PLAYED = "played"
    const val UNPLAYED = "unplayed"
    val MODES = listOf(ALL, FAV, NOT, HERE, STREAM, PLAYED, UNPLAYED)

    /** The menu's words for each. */
    fun name(mode: String): String = when (mode) {
        FAV -> "Favorites only"; NOT -> "Non-favorites only"
        HERE -> "On this device only"; STREAM -> "Streaming only"
        PLAYED -> "Played only"; UNPLAYED -> "Never played only"
        else -> "All songs"
    }
    /** The button's words: what is shown now. */
    fun chip(mode: String): String = when (mode) {
        FAV -> "★ Favorites only ▾"; NOT -> "☆ Non-favorites only ▾"
        ALL -> "Show: All ▾"
        else -> if (mode in MODES) "Show: ${name(mode)} ▾" else "Show: All ▾"
    }
    /** What an empty list says while it's narrowed ("" when it isn't). */
    fun none(mode: String): String = when (mode) {
        FAV -> "No favorites here"; NOT -> "Every song here is a favorite"
        HERE -> "None of these is on this device"; STREAM -> "Every song here is on this device"
        PLAYED -> "You haven't played any of these"; UNPLAYED -> "You've played every song here"
        else -> ""
    }

    /** The songs to show, in the order they came: all of them (the very list, untouched), or only the kind picked.
     *  [isFav]: a favorite; [here]: on this device (not a stream); [played]: played at least once. */
    fun <T> only(list: List<T>, mode: String, isFav: (T) -> Boolean, here: (T) -> Boolean = { true }, played: (T) -> Boolean = { true }): List<T> = when (mode) {
        FAV -> list.filter(isFav)
        NOT -> list.filterNot(isFav)
        HERE -> list.filter(here)
        STREAM -> list.filterNot(here)
        PLAYED -> list.filter(played)
        UNPLAYED -> list.filterNot(played)
        else -> list
    }
}
