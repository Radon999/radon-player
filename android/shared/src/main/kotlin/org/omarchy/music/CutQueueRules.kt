package org.omarchy.music

/** Queued song cuts (Utilities): songs put aside to cut the silence off later (Cut…, one song's options). Kept as a
 *  setting the way Queued lyrics edits is ([LyricsQueueRules]: a song a line), so the list goes across with Sync. Pure. */
object CutQueueRules {
    const val PREF = "cut_queue"
    /** The songs put aside to separate (part of them made a song of its own), kept the same way in a list of their own. */
    const val SEPARATE = "separate_queue"

    /** What the tab shows: everything, only the cuts, or only the separates. */
    val VIEWS = listOf("all" to "All", "cut" to "Cuts", "separate" to "Separates")
    fun shows(view: String, separate: Boolean) = view == "all" || (view == "separate") == separate

    /** What is asked when songs are queued. */
    fun ask(n: Int) = (if (n == 1) "Queue this song" else "Queue these %,d songs".format(n)) + " to cut (take silence off its start or end), or to separate (make part of it a song of its own)?"

    fun parse(text: String): List<LyricsQueueRules.Item> = LyricsQueueRules.parse(text)
    fun write(list: List<LyricsQueueRules.Item>): String = LyricsQueueRules.write(list)
    fun added(now: List<LyricsQueueRules.Item>, songs: List<LyricsQueueRules.Item>) = LyricsQueueRules.added(now, songs)

    const val KIND = "this kind of file can't be cut on this device"

    /** What is said when songs are put on the list: [new] went on, [cant] of what was picked can't be cut (streams:
     *  there is no file to cut), [files] more are files of yours that can't be cut here ([why]: the first one's reason;
     *  9.0.5: they were called streams), the rest were on it already. */
    fun addedText(new: Int, cant: Int, separate: Boolean = false, files: Int = 0, why: String = ""): String {
        val no = when {
            cant + files == 0 -> ""
            new > 0 -> " (%,d left out: %s)".format(cant + files, if (files == 0) "only files of yours can be cut" else if (cant == 0) why else "streams, or files that can't be cut here")
            files == 0 -> "Only files of yours can be cut: " + (if (cant == 1) "this one is streamed" else "these are streamed")
            else -> (if (cant + files == 1) "This song can't be cut: " else "None of these can be cut: ") + why + if (cant > 0) "; the rest are streamed" else ""
        }
        return when {
            new == 0 && cant + files > 0 -> no
            new == 0 -> "Already in Queued song cuts"
            else -> "%,d song%s put in Queued song cuts (Utilities)".format(new, if (new != 1) "s" else "") + (if (separate) ", to separate" else "") + no
        }
    }

    /** A song's row: how long it is now, or why it can't be cut on this device. */
    fun rowText(artist: String, secs: Double, canCut: Boolean, yours: Boolean, separate: Boolean = false): String = artist + " · " + when {
        canCut -> CutRules.clock(secs).substringBefore('.') + " long" + if (separate) " · to separate" else " · to cut"
        yours -> "this kind of file can't be cut on this device"
        else -> "not among your songs on this device"
    }
}
