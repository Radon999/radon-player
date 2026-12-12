package org.omarchy.music

/** Songs you separated (Cut/Separate…), remembered: the song as it was called then, and the song made out of it. A
 *  service still lists the two as the one song they were ("Nothing Left to Say / Rocks"), under a name that may no
 *  longer be any song of yours once you rename the part that stayed; with this the app knows you have it all the same,
 *  so it isn't offered as a song you lack (an artist's songs, discovery playlists, your copy of a played song).
 *  A setting, a line a pair, so it goes across with Sync. */
object SeparatedRules {
    const val PREF = "separated_songs"

    /** artist and was: the song as it was when separated; part: the new song's name; id: the song that stayed, on the
     *  device it was done on (found by it there even after it is renamed); carried: the plays the new song was given
     *  (those the song had when it was separated, when you said you had heard the two together every time; 0: none). */
    data class Pair2(val artist: String, val was: String, val part: String, val id: String = "", val carried: Int = 0)

    private fun tidy(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    fun write(list: List<Pair2>) = list.joinToString("\n") { listOf(it.artist, it.was, it.part, it.id, it.carried.toString()).joinToString("\t") { f -> tidy(f) } }
    fun parse(text: String): List<Pair2> = text.lines().mapNotNull { l ->
        val f = l.split('\t'); if (f.size < 3 || f[1].isBlank() || f[2].isBlank()) null else Pair2(f[0], f[1], f[2], f.getOrElse(3) { "" }, f.getOrNull(4)?.toIntOrNull()?.coerceAtLeast(0) ?: 0)
    }

    /** The list with one more pair (the same pair once). */
    fun added(list: List<Pair2>, p: Pair2): List<Pair2> {
        fun k(x: Pair2) = statsKey(x.was, x.artist) to statsKey(x.part, x.artist).first
        return list.filter { k(it) != k(p) } + p
    }

    /** The names a service may list the whole song under: as it was called, as the part that stayed is called now
     *  (now; null: not known), and either with the new song's name after a slash, as two songs in one are written. */
    fun names(p: Pair2, now: String? = null): List<String> {
        val whole = listOfNotNull(p.was, now?.takeIf { it.isNotBlank() })
        return (whole + whole.flatMap { w -> listOf("$w / ${p.part}", "$w/${p.part}", "$w - ${p.part}") }).distinct()
    }
    /** The plays given to new songs, by song (two of one name by one artist: added up). */
    fun carried(list: List<Pair2>): Map<Pair<String, String>, Int> = HashMap<Pair<String, String>, Int>().also { m ->
        for (p in list) if (p.carried > 0) m.merge(statsKey(p.part, p.artist), p.carried, Int::plus)
    }
    /** Every name the whole song is played under, to the new song's name (its key's first half): a play under one of
     *  them is never the new song's, even when the part that stayed can't be found here (5.3.15: "Rocks" was shown
     *  with the plays of "Nothing Left to Say / Rocks" on top of its own). */
    fun wholes(list: List<Pair2>): Map<Pair<String, String>, String> = HashMap<Pair<String, String>, String>().also { m ->
        for (p in list) { val part = statsKey(p.part, p.artist)
            for (name in names(p) + listOfNotNull(stayedGuess(p))) statsKey(name, p.artist).let { k -> if (k != part) m[k] = part.first } }
    }
    /** What the tick box says (plays: the song's plays now). */
    fun carryText(plays: Int) = if (plays > 0) "Give the new song this song's %,d play%s too (you heard the two together every time)".format(plays, if (plays != 1) "s" else "")
        else "Give the new song this song's plays too (it has none yet)"

    /** What the part that stayed is likely called when it was renamed and can't be found by its id: the whole song's
     *  name without the new song's after the slash ("Nothing Left to Say / Rocks" without "Rocks"); null: no such name. */
    fun stayedGuess(p: Pair2): String? {
        for (sep in listOf(" / ", "/", " - ")) {
            val i = p.was.lastIndexOf(sep); if (i <= 0) continue
            val rest = p.was.substring(i + sep.length); val part = statsKey(p.part, p.artist).first
            // (the new song's name with a note after it too: "Nothing Left To Say - Rocks (Medley)" without "Rocks (Medley)".
            // Without this the song that stayed was only found by its id, which is this device's: on your other device
            // none of the whole song's plays were the song's, and it had 2 plays where this one had 66)
            val same = statsKey(rest, p.artist).first == part || (part.isNotEmpty() &&
                statsKey(rest.replace(Regex("\\s*[(\\[][^)\\]]*[)\\]]\\s*$"), "").replace(Regex("(?i)\\s+-\\s+medley\\s*$"), ""), p.artist).first == part)
            if (same) return p.was.substring(0, i).trim().ifEmpty { null }
        }
        return null
    }

    /** The song that stayed keeps the plays it had (the owner's rule): every name the whole song is played under
     *  counts as the part that stayed, as it is called now. As song picks ([songPickKey] to "title\u0000artist").
     *  now: the song that stayed found by its id (its name and artist; null: not found); own: a song of yours has that key. */
    fun picks(list: List<Pair2>, now: (Pair2) -> Pair<String, String>?, own: (Pair<String, String>) -> Boolean): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (p in list) {
            val (title, artist) = now(p) ?: listOfNotNull(p.was, stayedGuess(p)).firstOrNull { own(statsKey(it, p.artist)) }?.let { it to p.artist } ?: continue
            val target = statsKey(title, artist)
            for (name in (names(p, title) + listOfNotNull(stayedGuess(p))).distinct()) {
                val k = statsKey(name, p.artist)
                if (k == target || own(k)) continue   // (itself; or a song of yours by that name: its plays are its own)
                out["${k.first}|${k.second}"] = "$title\u0000$artist"
            }
        }
        return out
    }

    fun keys(p: Pair2, now: String? = null): List<Pair<String, String>> = names(p, now).map { statsKey(it, p.artist) }.distinct()
}
