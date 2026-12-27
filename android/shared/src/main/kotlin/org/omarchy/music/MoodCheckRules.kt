package org.omarchy.music

import kotlinx.serialization.Serializable

/** (9.1.3, the owner's: "make sure that both the phone and PC have the same exact moods for every song… and let you know
 *  which ones are differed") The Moods tab's check of the phone's moods against the PC's, song by song. The PC works it
 *  out from both lists; both devices show the same answer. */
object MoodCheckRules {
    /** A song that isn't the same on both. phone/pc: its moods there; null: that device hasn't got the song.
     *  at: its place in the list of the device that follows (-1: nothing to give it); give: what it should have there. */
    @Serializable
    data class Row(val song: String, val phone: List<String>? = null, val pc: List<String>? = null, val note: String = "",
                   val at: Int = -1, val give: MoodBackupSong? = null)
    /** songs: how many are on both; rows: the ones that differ. */
    @Serializable
    data class Found(val songs: Int = 0, val rows: List<Row> = emptyList()) {
        /** The ones Make them match can put right (a song on one device only, or there twice, it can't). */
        val fixable: Int get() = rows.count { it.at >= 0 && it.give != null }
    }

    private fun moods(b: MoodBackupSong) = MoodRules.canonAll(b.moods).take(MoodRules.MOST_TAGGED)
    private fun called(b: MoodBackupSong) = "${b.title} · ${b.artist}" + (if (b.album.isNotBlank()) " (${b.album})" else "")

    /** main: whose moods lead, "pc" or "phone" (Moods match). Songs are paired up just as a sync pairs them. */
    fun compare(phone: List<MoodBackupSong>, pc: List<MoodBackupSong>, main: String): Found {
        val pcLeads = main != "phone"
        val lead = if (pcLeads) pc else phone; val follow = if (pcLeads) phone else pc
        val follower = if (pcLeads) "phone" else "PC"
        fun row(song: String, l: List<String>?, f: List<String>?, note: String = "", at: Int = -1, give: MoodBackupSong? = null) =
            if (pcLeads) Row(song, f, l, note, at, give) else Row(song, l, f, note, at, give)
        val got = MoodBackup.match(lead, follow.mapIndexed { i, b -> MoodSongHere("$i", b.title, b.artist, b.album, b.duration) }, withEmpty = true)
        val used = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<MoodBackupSong, Boolean>())
        val rows = ArrayList<Row>()
        follow.forEachIndexed { i, f ->
            val l = got["$i"]; val has = moods(f)
            if (l == null) { if (has.isNotEmpty()) rows += row(called(f), null, has); return@forEachIndexed }
            val twice = !used.add(l)
            if (moods(l).toSet() != has.toSet()) rows += row(called(f), moods(l), has, "", i, l)
            else if (twice && has.isNotEmpty()) rows += row(called(f), moods(l), has, "there twice on the $follower, so it counts twice")
        }
        for (l in lead) if (l !in used && moods(l).isNotEmpty()) rows += row(called(l), moods(l), null)
        return Found(got.size, rows.sortedBy { it.at < 0 })
    }

    fun headline(f: Found): String =
        if (f.rows.isEmpty()) "Every song has the same moods on the phone and the PC (%,d songs checked).".format(f.songs)
        else "%,d song%s not the same on the phone and the PC (%,d checked):".format(f.rows.size, if (f.rows.size == 1) " is" else "s are", f.songs)

    fun line(r: Row): String {
        fun said(l: List<String>?) = l?.joinToString(", ")?.ifEmpty { "no mood" }
        return when {
            r.phone == null -> "${r.song}: only on the PC (${said(r.pc)})"
            r.pc == null -> "${r.song}: only on the phone (${said(r.phone)})"
            r.note.isNotEmpty() -> "${r.song}: ${r.note} (${said(r.phone)})"
            else -> "${r.song}: ${said(r.phone)} on the phone, ${said(r.pc)} on the PC"
        }
    }
    fun text(f: Found): String = (listOf(headline(f)) + f.rows.map { "•  " + line(it) }).joinToString("\n")
}
