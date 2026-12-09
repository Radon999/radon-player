package org.omarchy.music

/** Show: every song, only your favorites, or only the ones that aren't (the menu beside Sort on every list of songs). */
object FavShownRules {
    const val ALL = "all"
    const val FAV = "fav"
    const val NOT = "not"
    val MODES = listOf(ALL, FAV, NOT)

    /** The menu's words for each. */
    fun name(mode: String): String = when (mode) { FAV -> "Favorites only"; NOT -> "Non-favorites only"; else -> "All songs" }
    /** The button's words: what is shown now. */
    fun chip(mode: String): String = when (mode) { FAV -> "★ Favorites only ▾"; NOT -> "☆ Non-favorites only ▾"; else -> "Show: All ▾" }
    /** What an empty list says while it's narrowed ("" when it isn't). */
    fun none(mode: String): String = when (mode) { FAV -> "No favorites here"; NOT -> "Every song here is a favorite"; else -> "" }

    /** The songs to show, in the order they came: all of them (the very list, untouched), or the ones [isFav] says
     *  are favorites, or the ones it says aren't. */
    fun <T> only(list: List<T>, mode: String, isFav: (T) -> Boolean): List<T> = when (mode) {
        FAV -> list.filter(isFav)
        NOT -> list.filterNot(isFav)
        else -> list
    }
}
