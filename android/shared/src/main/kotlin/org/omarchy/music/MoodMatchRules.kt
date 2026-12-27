package org.omarchy.music

/** Moods match (Settings › Remote & sync): the moods of the songs on both devices made the same as on the one you
 *  pick, at each sync. It is apart from Tags match: the tags can follow one device and the moods the other. With it
 *  off, moods don't go across in a sync at all. */
object MoodMatchRules {
    /** This device takes the other's moods in a sync: Moods match is on and the other device is the main one
     *  (main, here: "pc" or "phone"). */
    fun takes(on: Boolean, main: String, here: String): Boolean = on && main != here

    /** (8.4.55) Settings › Problems after a sync: the songs with moods here that the main device hasn't got, so they
     *  keep their own moods (some named). */
    fun onlyHere(n: Int, main: String, some: List<String>): String =
        "Moods match: %,d song%s with moods here %s not on the %s, so %s keep%s %s own moods (the mood counts can differ by these): ".format(
            n, if (n != 1) "s" else "", if (n != 1) "are" else "is", main, if (n != 1) "they" else "it", if (n != 1) "" else "s", if (n != 1) "their" else "its") +
            some.joinToString("; ")

    /** (8.4.56) The moods whose counts differ here from the main device's after a sync: (mood, here, there). */
    fun countsApart(apart: List<Triple<String, Int, Int>>, main: String): String =
        "Moods match: these moods hold a different number of songs here than on the $main: " +
            apart.joinToString("; ") { (m, here, there) -> "%s %,d here, %,d on the %s".format(m, here, there, main) } +
            " (the songs behind it are in the notes beside this one)"

    /** (9.0.5, the owner's: "there are only very little differences… can you check why?") The songs behind the moods whose
     *  counts differ, a line each: what it has here and on the main device. here/there: null: not on that device. */
    class Apart(val song: String, val here: List<String>?, val there: List<String>?)
    fun whyApart(songs: List<Apart>, main: String, most: Int = 40): String {
        if (songs.isEmpty()) return "Every song has the same moods here and on the $main."
        fun moods(l: List<String>?) = if (l == null) "not in the music there" else l.joinToString(", ").ifEmpty { "none" }
        return "%,d song%s make%s the difference:\n".format(songs.size, if (songs.size != 1) "s" else "", if (songs.size != 1) "" else "s") +
            songs.take(most).joinToString("\n") { s -> "•  ${s.song}: here " + (if (s.here == null) "not in the music" else moods(s.here)) + "; on the $main " + moods(s.there) } +
            (if (songs.size > most) "\n…and %,d more".format(songs.size - most) else "")
    }

    /** This device's moods are the ones kept (it never takes the other's). */
    fun leads(on: Boolean, main: String, here: String): Boolean = on && main == here

    /** What Settings says under the switch. */
    fun note(on: Boolean, main: String, here: String, thisDevice: String, other: String): String = when {
        !on -> ""
        leads(on, main, here) -> "Main device: this $thisDevice. Its moods go to the $other at each sync"
        else -> "Main device: the $other. Its moods are put on this $thisDevice's songs at each sync"
    }

    /** What is said once the other device's moods are on the songs here. */
    fun takenText(songs: Int, files: Int, from: String): String =
        String.format(java.util.Locale.ENGLISH, "Moods from the $from given to %,d song%s", songs, if (songs != 1) "s" else "") +
            (if (files > 0) String.format(java.util.Locale.ENGLISH, ", written into %,d file%s", files, if (files != 1) "s" else "") else "")

    const val OFF = "Moods: not synced (Moods match is off, Settings › Remote & sync)"
    const val NONE_SENT = "Moods: your other device sent none (no song there has a mood yet)"

    /** (8.4.21) What became of the other device's moods at a sync: given (and written), or why none were. sent: how
     *  many songs it sent moods for; matched: how many of those are here; theirs: songs left alone because they have
     *  moods here (fill: this is the main device, so its own moods stay). */
    fun outcome(given: Int, files: Int, from: String, sent: Int, matched: Int, theirs: Int, fill: Boolean): String {
        val f = java.util.Locale.ENGLISH
        if (given > 0) return takenText(given, files, from) + (if (fill && theirs > 0)
            String.format(f, " (%,d kept their own: this is the main device)", theirs) else "")
        return when {
            sent == 0 -> NONE_SENT
            matched == 0 -> String.format(f, "Moods from the $from: none of its %,d songs with moods matched a song here (title, artist and length)", sent)
            fill && theirs > 0 -> String.format(f, "Moods from the $from: none needed (%,d matching songs have moods here already, and this is the main device)", theirs)
            else -> String.format(f, "Moods from the $from: %,d songs matched, and all have the same or better moods here", matched)
        }
    }
}
