package org.omarchy.music

/** When you last changed each song's file yourself (Show › Tagged or edited in the last 30 days, 9.1.1, the owner's): a
 *  line a song in one switch, so both devices' are kept by a sync, and a backup has them. A song is known by its id
 *  here, and by its name and album on your other device (or once its file has moved). */
object EditedRules {
    const val PREF = "edited_songs"
    const val MAX = 2000

    data class Edit(val at: Long, val id: String, val title: String, val artist: String, val album: String) {
        val key get() = keyOf(title, artist, album)
    }

    fun keyOf(title: String, artist: String, album: String) = songPickKey(title, artist) + "|" + PlaysApart.albumKey(album)

    private fun clean(s: String) = s.replace(Regex("[\\t\\n\\r]+"), " ").trim()

    fun parse(text: String): List<Edit> = text.lines().mapNotNull { l ->
        val p = l.split('\t'); val at = p[0].toLongOrNull()
        if (p.size < 5 || at == null || p[2].isBlank()) null else Edit(at, p[1], p[2], p[3], p[4])
    }

    fun write(all: List<Edit>): String = all.joinToString("\n") { listOf(it.at.toString(), clean(it.id), clean(it.title), clean(it.artist), clean(it.album)).joinToString("\t") }

    /** new noted over what was noted of the same songs; the ones changed longer ago than Show asks about are let go. */
    fun add(all: List<Edit>, new: List<Edit>, now: Long): List<Edit> {
        val latest = new.asReversed().distinctBy { it.id.ifEmpty { it.key } }.asReversed()
        val ids = latest.mapNotNullTo(HashSet()) { it.id.ifEmpty { null } }; val keys = latest.mapTo(HashSet()) { it.key }
        return (all.filter { it.id !in ids && it.key !in keys && FavShownRules.recent(it.at.toDouble(), now.toDouble()) } + latest).sortedBy { it.at }.takeLast(MAX)
    }

    /** When each song was last changed, by its id and by its name and album. */
    fun times(all: List<Edit>): Map<String, Long> {
        val out = HashMap<String, Long>()
        for (e in all) { if (e.id.isNotEmpty()) out.merge(e.id, e.at, ::maxOf); out.merge(e.key, e.at, ::maxOf) }
        return out
    }
}
