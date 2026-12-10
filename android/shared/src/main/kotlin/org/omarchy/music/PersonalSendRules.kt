package org.omarchy.music

/** Transfer (Settings › Personalization, in Scenes and effects and in Presets, look, theme and layout): one group of what
 *  you made and marked in Personalization copied whole from the device you pick (the main one) to the other, with no
 *  sync of anything else. It replaces the other device's: its own of that group go, the main one's take their place
 *  (but for the cover colours you corrected, which are put together: [MERGED]).
 *  What each device is wearing now (the look, theme, layout and effects in use) is not part of it. Pure. */
object PersonalSendRules {
    const val SCENES = "scenes"
    const val PRESETS = "presets"
    /** How long (seconds) the PC waits for the phone to come and do one asked for on the PC. */
    const val WAIT = 5 * 60L
    /** The deleted ones remembered for Sync (MadeSync.GONE): what comes across must not be taken for deleted here. */
    const val GONE = "made_gone"
    private const val HIDDEN = "hidden_"

    /** What you made (a line each, its key before the first "|"): the lists [GONE] is about. */
    val MADE = setOf("my_presets", "my_looks", "ui_themes_mine", "ui_layouts_mine", "saved_look_colours")

    private val GROUPS = linkedMapOf(
        // Scenes and effects: your scenes and the edited ready-made ones, the ones out of the rotation, the favourite
        // scenes, the cover colours you corrected (and the songs put aside to correct), the favourite and hidden effects
        SCENES to listOf("cover_scenes_mine", "cover_scenes_out", "cover_scenes_fav", "scene_colour_fixes", "scene_colour_queue",
            "fav_effects", HIDDEN + "fav_effects"),
        // Presets, look, theme and layout: yours of each, the ready-made presets as you edited them, the saved look
        // colours, and each menu's favourites and hidden choices
        PRESETS to listOf("my_presets", "preset_edits", "fav_presets", HIDDEN + "fav_presets",
            "my_looks", "fav_looks", HIDDEN + "fav_looks", "saved_look_colours", "fav_look_colours",
            "ui_themes_mine", "fav_themes", HIDDEN + "fav_themes",
            "ui_layouts_mine", "fav_layouts", HIDDEN + "fav_layouts"))

    /** The cover colours you corrected (and the songs put aside to correct) are never replaced: the two devices' are
     *  put together, so none made on either is lost, and both end up with all of them ([merged]). */
    val MERGED = setOf(SceneFixRules.PREF, SceneFixRules.QUEUE)

    /** The two devices' of a [MERGED] key put together: every correction of both; a song corrected on both keeps the
     *  main device's. (The songs put aside: both lists, each song once.) */
    fun merged(key: String, main: String, other: String): String =
        if (key == SceneFixRules.PREF) SceneFixRules.write(SceneFixRules.parse(other) + SceneFixRules.parse(main))
        else LyricsQueueRules.write(LyricsQueueRules.parse(main) + LyricsQueueRules.parse(other))
    /** The [MERGED] keys of a group (none for presets). */
    fun mergedKeys(group: String): List<String> = keys(group).filter { it in MERGED }

    fun known(group: String) = group in GROUPS
    fun keys(group: String): List<String> = GROUPS[group].orEmpty()
    fun name(group: String) = if (group == SCENES) "scenes and effects" else "presets, looks, themes and layouts"

    /** The main device's side of a group: every key of it, empty for the ones it hasn't set (so they empty there too). */
    fun given(group: String, text: (String) -> String): Map<String, String> = keys(group).filter { it !in MERGED }.associateWith { text(it) }

    /** What to write on the device that takes a group: only the group's own keys (anything else sent is left out), and
     *  [GONE] without the ones that came (deleted here once, they are the main one's now and must stay at the next sync). */
    fun taken(group: String, got: Map<String, String>, goneNow: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (k in keys(group)) if (k !in MERGED) got[k]?.let { out[k] = it }
        val came = out.filterKeys { it in MADE }.values.flatMap { it.lines() }.map { it.substringBefore('|').trim() }.filter { it.isNotEmpty() }.toSet()
        val gone = goneNow.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val left = gone.filter { it !in came }
        if (left.size != gone.size) out[GONE] = left.joinToString("\n")
        return out
    }

    /** The PC's ask as GET /sync/wanted says it ("scenes|pc"), and read back on the phone (null: none, or not one known). */
    fun ask(group: String, main: String) = "$group|$main"
    fun asked(text: String?): Pair<String, String>? {
        val p = text.orEmpty().split('|')
        return if (p.size == 2 && known(p[0]) && (p[1] == "phone" || p[1] == "pc")) p[0] to p[1] else null
    }

    /** What is said when it's done. here: this device was the main one. */
    fun said(group: String, here: Boolean, other: String) =
        if (here) "Sent: your ${name(group)} are on $other now, as they are here" else "Done: the ${name(group)} here are now as on $other"
}
