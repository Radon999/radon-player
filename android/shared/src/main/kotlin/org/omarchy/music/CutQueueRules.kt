package org.omarchy.music

/** Queued song cuts (Utilities): songs put aside to cut the silence off later (Cut…, one song's options). Kept as a
 *  setting the way Queued lyrics edits is ([LyricsQueueRules]: a song a line), so the list goes across with Sync. Pure. */
object CutQueueRules {
    const val PREF = "cut_queue"

    fun parse(text: String): List<LyricsQueueRules.Item> = LyricsQueueRules.parse(text)
    fun write(list: List<LyricsQueueRules.Item>): String = LyricsQueueRules.write(list)
    fun added(now: List<LyricsQueueRules.Item>, songs: List<LyricsQueueRules.Item>) = LyricsQueueRules.added(now, songs)

    /** What is said when songs are put on the list: [new] went on, [cant] of what was picked can't be cut (streams:
     *  there is no file to cut), the rest were on it already. */
    fun addedText(new: Int, cant: Int): String {
        val no = if (cant == 0) "" else if (new == 0) "Only files of yours can be cut: " + (if (cant == 1) "this one is streamed" else "these are streamed")
            else " (%,d left out: only files of yours can be cut)".format(cant)
        return when {
            new == 0 && cant > 0 -> no
            new == 0 -> "Already in Queued song cuts"
            else -> "%,d song%s put in Queued song cuts (Utilities)".format(new, if (new != 1) "s" else "") + no
        }
    }

    /** A song's row: how long it is now, or why it can't be cut on this device. */
    fun rowText(artist: String, secs: Double, canCut: Boolean, yours: Boolean): String = artist + " · " + when {
        canCut -> CutRules.clock(secs).substringBefore('.') + " long"
        yours -> "this kind of file can't be cut on this device"
        else -> "not among your songs on this device"
    }
}
