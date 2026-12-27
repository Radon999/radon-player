package org.omarchy.music

import kotlinx.serialization.Serializable

/** (9.0.5, the owner's) Other device's songs › Delete from the other device: a song that's only there is deleted there,
 *  as if you had deleted it on it. The phone asks the PC straight away; the PC can't call the phone, so what it asks
 *  waits until the phone next checks in. */
object SongDeleteRules {
    /** One song to delete on the other device: where its file is there, and what it is (the file there has to be this
     *  song still); everywhere: out of the playlists, favorites and library too, else it streams in its place. */
    @Serializable
    data class Ask(val ref: String, val title: String = "", val artist: String = "", val id: String = "", val everywhere: Boolean = false)

    /** What became of one: "gone"; "waiting" (it's playing, or Android has to ask first); else why it couldn't be. */
    @Serializable
    data class Told(val ref: String, val how: String)
    const val GONE = "gone"
    const val WAITING = "waiting"

    /** Why a song asked for isn't deleted, or null: it may be. mine: the song this device has at that very address
     *  (null: none of its own music is there). Only this device's own music, and only the song that was meant. */
    fun refused(a: Ask, mine: Track?): String? = when {
        !SongTransferRules.plainRef(a.ref) || mine == null -> "it isn't in the music there any more"
        LibraryMatchRules.key(mine.title, mine.artist) != LibraryMatchRules.key(a.title, a.artist) -> "another song is in its place now: Sync, then look again"
        else -> null
    }

    /** Asked again for one that waits already: the newest answer counts. */
    fun add(have: List<Ask>, more: List<Ask>): List<Ask> = have.filter { h -> more.none { it.ref == h.ref } } + more.distinctBy { it.ref }

    fun question(n: Int, title: String, device: String): String = if (n == 1) "Delete “$title” from $device?" else "Delete %,d songs from %s?".format(n, device)
    fun warning(n: Int, device: String): String {
        val one = n == 1
        return "${if (one) "Its file is" else "Their files are"} only on $device, not here, so nothing of ${if (one) "it" else "them"} is left afterwards " +
            "(a PC puts files of your own in its Recycle Bin; a phone deletes them for good).\n\n" +
            "Take ${if (one) "it" else "them"} out of your playlists, favorites and library too?"
    }

    /** What is said at the end. waiting: ones that go later; why: the first reason of those that couldn't. */
    fun summary(gone: Int, waiting: Int, failed: Int, why: String, device: String): String = buildList {
        if (gone > 0) add("Deleted %,d song%s from $device".format(gone, if (gone != 1) "s" else ""))
        if (waiting > 0) add("%,d go%s once %s playing there, or once you say yes there".format(waiting, if (waiting != 1) "" else "es", if (waiting != 1) "they aren't" else "it isn't"))
        if (failed > 0) add("%,d couldn't be deleted%s".format(failed, if (why.isNotEmpty()) ": $why" else ""))
    }.joinToString(". ").ifEmpty { "Nothing to delete" }

    fun asked(n: Int, phone: String): String =
        "Asked $phone to delete %,d song%s: it does the next time it checks in (within 20 seconds while Radon Player is open on it)".format(n, if (n != 1) "s" else "")
}
