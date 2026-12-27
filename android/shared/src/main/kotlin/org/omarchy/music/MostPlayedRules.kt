package org.omarchy.music

/** Most played never shows a song twice (the owner's rule, 5.3.14): when a song of yours is in the list, the same
 *  song as a stream (the one on another album, or under the name it had before you separated or renamed it) is left
 *  out. (9.0.4) Unless it's surely another song of that name ([NamesApart]). A song is in twice only when you have two copies of it yourself (the album's and the deluxe edition's). */
object MostPlayedRules {
    /** rows without the doubles. yours: the row is a file or download of yours; key: its song (name and lead artist);
     *  copy: the id of your copy the row's name means (null: none), for a name your song no longer has. other: the row is
     *  another song than any file of yours of that name. */
    fun <T> oneEach(rows: List<T>, yours: (T) -> Boolean, key: (T) -> Pair<String, String>, id: (T) -> String, copy: (T) -> String?,
                    other: (T) -> Boolean = { false }): List<T> {
        val mine = rows.filter(yours)
        if (mine.isEmpty() || mine.size == rows.size) return rows
        val keys = mine.mapTo(HashSet()) { key(it) }
        val ids = mine.mapTo(HashSet()) { id(it) }
        return rows.filter { r -> yours(r) || other(r) || (key(r) !in keys && copy(r)?.let { it in ids } != true) }
    }
}
