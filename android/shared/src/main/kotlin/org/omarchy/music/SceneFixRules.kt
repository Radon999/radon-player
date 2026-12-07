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

    /** A correction: the cover's main colour, and up to [MAX_SUBS] more colours in it (a cover of several colours:
     *  the scene's backdrop runs from the main colour through them, top to bottom, as it does through a cover's own). */
    data class Fix(val primary: Int, val subs: List<Int> = emptyList()) {
        /** The backdrop's colours, top to bottom (0xRRGGBB); null with no sub-colours: the cover's own stay. */
        val bands: List<Int>? get() = if (subs.isEmpty()) null else (listOf(primary) + subs).map { rgb(it) }
        val text: String get() = (listOf(primary) + subs).joinToString(",")
        /** "Very pale, with Pink and Teal" */
        val said: String get() = name(primary) + if (subs.isEmpty()) "" else ", with " + subs.joinToString(" and ") { name(it) }
    }
    const val MAX_SUBS = 2
    /** A correction made of what was picked: sub-colours each once, never the main colour, no more than [MAX_SUBS]. */
    fun fix(primary: Int, subs: List<Int>): Fix = Fix(primary, subs.filter { it in 0 until COUNT && it != primary }.distinct().take(MAX_SUBS))
    /** The sub-colours after one is tapped: taken off if it was on, put on if there is room (the main colour never). */
    fun toggled(subs: List<Int>, slot: Int, primary: Int?): List<Int> =
        if (slot in subs) subs - slot else if (slot == primary || subs.size >= MAX_SUBS) subs else subs + slot

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    private fun fixOf(v: String): Fix? {
        val n = v.split(",").map { it.trim().toIntOrNull() ?: return null }
        if (n.isEmpty() || n.any { it !in 0 until COUNT }) return null
        return fix(n[0], n.drop(1))
    }
    /** The corrections: key to correction ("key<TAB>main[,sub[,sub]]"; a key written twice: the later line counts). */
    fun parse(text: String): Map<String, Fix> = LinkedHashMap<String, Fix>().also { m ->
        for (l in text.lines()) {
            val i = l.lastIndexOf('\t'); if (i <= 0) continue
            val f = fixOf(l.substring(i + 1)) ?: continue
            m.remove(l.substring(0, i)); m[l.substring(0, i)] = f
        }
    }
    fun write(map: Map<String, Fix>): String = map.entries.joinToString("\n") { clean(it.key) + "\t" + it.value.text }
    /** The setting with this key corrected (null: its correction taken away, the cover is read again). */
    fun set(text: String, key: String, fix: Fix?): String {
        val m = LinkedHashMap(parse(text)); val k = clean(key)
        if (fix == null) m.remove(k) else m[k] = fix
        return write(m)
    }

    /** A song's key: its album's ([albumOwner] and [albumBase], as albums are told apart everywhere), or the song's own
     *  when it has no album. */
    fun key(albumOwner: String, albumBase: String, title: String, artist: String): String =
        if (albumBase.isNotBlank()) "a:" + clean(albumOwner) + "|" + clean(albumBase)
        else statsKey(title, artist).let { "s:" + it.first + "|" + it.second }

    /** What is said when a correction is made or taken away. */
    fun saidText(title: String, fix: Fix?, album: Boolean): String =
        if (fix == null) "“$title”: its cover's colour is read by the app again"
        else "“$title” is taken as ${fix.said} from now on" + (if (album) ", with the rest of its album" else "")

    fun addedText(new: Int): String = if (new == 0) "Already in Queued colour corrections" else
        "%,d song%s put in Queued colour corrections (Utilities)".format(new, if (new != 1) "s" else "")

    /** A queued song's row: whose it is and what it has now. */
    fun rowText(artist: String, corrected: Fix?, yours: Boolean): String = artist + " · " + when {
        corrected != null -> "corrected to " + corrected.said
        yours -> "as the app reads its cover"
        else -> "not among your songs on this device"
    }
}
