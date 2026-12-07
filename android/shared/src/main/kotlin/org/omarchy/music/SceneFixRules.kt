package org.omarchy.music

/** Scene colour correction (a song's options): the colour a cover is taken for put right by hand, when the app's own
 *  reading of it is not how you see it (a pinkish-white cover taken as Red). One of the seventeen colours
 *  ([SceneBookRules.COLOURS]) is picked for the song's album (songs of one album share its cover; a song with no album:
 *  for that song), and Scenes from the cover and the Now playing look use that colour in place of the cover's. Kept as
 *  a setting, a correction a line ("key<TAB>colour's number"), so it goes across with Sync; so is the list of songs put
 *  aside to correct later (Queued colour corrections, as [LyricsQueueRules]). Pure. */
object SceneFixRules {
    const val PREF = "scene_colour_fixes"
    const val QUEUE = "scene_colour_queue"

    val COUNT get() = SceneBookRules.COLOURS.size
    fun name(slot: Int): String = SceneBookRules.COLOURS[slot].first
    /** The colour the app uses for a cover corrected to this one (0xRRGGBB): it is taken as that colour again. */
    fun rgb(slot: Int): Int = SceneBookRules.COLOURS[slot].second

    /** What a cover's main colour is taken for ("Red"); null: no cover. */
    fun takenAs(rgb: Int?): String? = CoverSceneRules.slot(rgb)?.let { name(it) }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    /** The corrections: key to colour's number (a key written twice: the later line counts). */
    fun parse(text: String): Map<String, Int> = LinkedHashMap<String, Int>().also { m ->
        for (l in text.lines()) {
            val i = l.lastIndexOf('\t'); if (i <= 0) continue
            val slot = l.substring(i + 1).trim().toIntOrNull() ?: continue
            if (slot in 0 until COUNT) { m.remove(l.substring(0, i)); m[l.substring(0, i)] = slot }
        }
    }
    fun write(map: Map<String, Int>): String = map.entries.joinToString("\n") { clean(it.key) + "\t" + it.value }
    /** The setting with this key corrected to slot (null: its correction taken away, the cover is read again). */
    fun set(text: String, key: String, slot: Int?): String {
        val m = LinkedHashMap(parse(text)); val k = clean(key)
        if (slot == null || slot !in 0 until COUNT) m.remove(k) else m[k] = slot
        return write(m)
    }

    /** A song's key: its album's ([albumOwner] and [albumBase], as albums are told apart everywhere), or the song's own
     *  when it has no album. */
    fun key(albumOwner: String, albumBase: String, title: String, artist: String): String =
        if (albumBase.isNotBlank()) "a:" + clean(albumOwner) + "|" + clean(albumBase)
        else statsKey(title, artist).let { "s:" + it.first + "|" + it.second }

    /** What is said when a correction is made or taken away. */
    fun saidText(title: String, slot: Int?, album: Boolean): String =
        if (slot == null) "“$title”: its cover's colour is read by the app again"
        else "“$title” is taken as ${name(slot)} from now on" + (if (album) ", with the rest of its album" else "")

    fun addedText(new: Int): String = if (new == 0) "Already in Queued colour corrections" else
        "%,d song%s put in Queued colour corrections (Utilities)".format(new, if (new != 1) "s" else "")

    /** A queued song's row: whose it is and what it has now. */
    fun rowText(artist: String, corrected: Int?, yours: Boolean): String = artist + " · " + when {
        corrected != null -> "corrected to " + name(corrected)
        yours -> "as the app reads its cover"
        else -> "not among your songs on this device"
    }
}
