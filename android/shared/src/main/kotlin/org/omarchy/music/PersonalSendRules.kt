package org.omarchy.music

/** Personalization transfer (Settings › Personalization, in Presets, look, theme, layout and effects): all of
 *  Personalization copied whole from the device you pick (the main one) to the other, with no sync of anything else (the
 *  owner's, 30 Dec 2026: "Think of it like a sync, but only for personalization items"; until then two groups, what you
 *  made and marked only). What the app wears now goes too, so the other device looks the same after it. It replaces the
 *  other device's: what only that one had goes (but for the cover colours you corrected, which are put together: [MERGED]).
 *  Not part of it: the sizes (each device's own, in General) and what only the PC has ([PC_ONLY]). Pure. */
object PersonalSendRules {
    /** What the two apps call it to each other. */
    const val ALL = "all"
    /** How long (seconds) the PC waits for the phone to come and do one asked for on the PC. */
    const val WAIT = 5 * 60L
    /** The deleted ones remembered for Sync (MadeSync.GONE): what comes across must not be taken for deleted here. */
    const val GONE = "made_gone"
    private const val HIDDEN = "hidden_"

    /** What you made (a line each, its key before the first "|"): the lists [GONE] is about. */
    val MADE = setOf("my_presets", "my_looks", "ui_themes_mine", "ui_layouts_mine", "my_vis_styles", "my_vis_colors", "my_wrapped", "my_lyric_cards",
        "my_colours", "saved_look_colours", "saved_blend_colours")

    /** The menus with favourites (each may have hidden choices too). */
    val FAVS = listOf("fav_presets", "fav_looks", "fav_themes", "fav_layouts", "fav_effects", "fav_vis", "fav_vis_colours", "fav_wrapped", "fav_cards",
        "fav_look_colours", "fav_blend_colours")

    /** The cover colours you corrected (and the songs put aside to correct) are never replaced: the two devices' are
     *  put together, so none made on either is lost, and both end up with all of them ([merged]). */
    val MERGED = listOf(SceneFixRules.PREF, SceneFixRules.QUEUE)

    /** The PC's own (its Visualizer widget, its see-through window): the phone has none to give, so they stay as they are. */
    val PC_ONLY = setOf("widget_vis_style", "widget_vis_color", SimplisticRules.SEE, SimplisticRules.SEE_LOOK, SimplisticRules.SEE_AMOUNT)

    /** Every setting that goes across, section by section. */
    val KEYS: List<String> = (MADE + FAVS + FAVS.map { HIDDEN + it } + listOf(
        // Simplistic mode; presets as you edited them, vibrancy, theme, layout and effects in use
        SimplisticRules.PREF, PresetEditRules.PREF, "default_edits", CopiedRules.PREF, "presets82_done", VibrancyRules.PREF, "ui_theme", "ui_layout",
        "look_fx_own", "look_fx_pick", PresetVisRules.KEEP_MIDDLE, PresetVisRules.KEEP_BOTTOM,
        // Shuffle, custom playlists and by time of day (with what the shuffle puts back when it is turned off)
        LookListRules.PREF, LookListRules.KIND, LookListRules.EVERY, LookListRules.FROM, "preset_shuffle", "preset_shuffle_skip", "preset_shuffle_minutes",
        "preset_shuffle_before", "preset_shuffle_at", "preset_shuffle_last", "preset_by_time", "preset_by_time_last") +
        TimeOfDayRules.PARTS.map { "preset_time_" + it.first } + listOf(
        // Scenes
        "np_cover_scene", "np_cover_subs", "np_cover_glass", "np_scene_pin", EnergySceneRules.PREF, "cover_scenes_mine", "cover_scenes_out", "cover_scenes_fav",
        SceneBookRules.DONE_81, SceneBookRules.DONE_82,
        // Now playing's visualizers and the colours
        "np_vis", "np_vis_strength", "np_vis_dual", "np_vis_bottom", "np_vis_around", "vis_color", "vis_color_for", "vis_same_as_now",
        // Wrapped's, lyrics cards' and clips' styles and settings; the widgets' look; the menus
        "lyric_card_style", ClipRules.STYLE, ClipRules.LENGTH, ClipRules.CARD_PLAYS, ClipRules.CARD_SOUND, ClipRules.CARD_MOVING, ClipRules.CARD_VIS, ClipRules.CARD_SHARED, "card_english",
        "widget_look", MenuOptionsRules.PREF, MenuOptionsRules.OLD, MenuOptionsRules.ORDER, MenuOrderRules.PREF)).distinct()

    /** The two devices' of a [MERGED] key put together: every correction of both; a song corrected on both keeps the
     *  main device's. (The songs put aside: both lists, each song once.) */
    fun merged(key: String, main: String, other: String): String =
        if (key == SceneFixRules.PREF) SceneFixRules.write(SceneFixRules.parse(other) + SceneFixRules.parse(main))
        else LyricsQueueRules.write(LyricsQueueRules.parse(main) + LyricsQueueRules.parse(other))

    fun known(group: String) = group == ALL

    /** The main device's side: every key, null for the ones it never set (so they go back to how they start there too). */
    fun given(all: Map<String, Any>): Map<String, Any?> = KEYS.associateWith { all[it] }

    /** What to write on the device that takes it (null: back to how it starts): only Personalization's own keys (anything
     *  else sent is left out; one that wasn't sent, by another version of the app, stays), and [GONE] without the ones
     *  that came (deleted here once, they are the main one's now and must stay at the next sync). */
    fun taken(got: Map<String, Any?>, goneNow: String): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        for (k in KEYS) if (k in got) out[k] = got[k]
        val came = out.filterKeys { it in MADE }.values.flatMap { (it as? String).orEmpty().lines() }.map { it.substringBefore('|').trim() }.filter { it.isNotEmpty() }.toSet()
        val gone = goneNow.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val left = gone.filter { it !in came }
        if (left.size != gone.size) out[GONE] = left.joinToString("\n")
        return out
    }

    /** The PC's ask as GET /sync/wanted says it ("all|pc"), and read back on the phone (null: none, or not one known). */
    fun ask(main: String) = "$ALL|$main"
    fun asked(text: String?): String? {
        val p = text.orEmpty().split('|')
        return if (p.size == 2 && known(p[0]) && (p[1] == "phone" || p[1] == "pc")) p[1] else null
    }

    /** What is asked before it is done. */
    fun confirm(main: String): String {
        val from = if (main == "phone") "the phone" else "the PC"; val to = if (main == "phone") "the PC" else "the phone"
        return "Copy all of Personalization from $from to $to? How $to looks now, and its presets, favourites and everything else in Personalization, " +
            "are replaced by $from's. What only $to has there goes (Undo on $to brings it back). Nothing else is synced."
    }
    /** What is said when it's done. here: this device was the main one. */
    fun said(here: Boolean, other: String) =
        if (here) "Sent: Personalization on $other is now as it is here" else "Done: Personalization here is now as on $other"
}
