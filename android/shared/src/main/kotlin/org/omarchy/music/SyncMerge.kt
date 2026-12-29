package org.omarchy.music

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The files that hold a sign-in: never in a backup, a sync or Android's own backup (the app's backup_rules.xml). */
object SignInFiles {
    /** The AI key and the sign-ins pasted on the PC ([BackupMerge.isSignIn]), apart from the other switches: Prefs. */
    const val PREFS = "sign-ins"
    val ALL = listOf("tidal.json", "spotify.json", "soundcloud.json", "lastfm.json", "apple-token.json", "remote.json", DiscordWebClient.FILE)
}

/** Sync with phone/PC (Settings › Play on): what of the app's data goes across, and what stays the device's own.
 *  Everything here is listed by name on purpose: a new file or setting stays put until it's added here. */
object SyncRules {
    /** The data files that sync, as the app keeps them (in its files folder), each merged by [SyncMerge.RULES]. */
    val FILES = listOf("playlists.json", "playlist-folders.json", "favorites.json", "plays.json", "skips.json", "song-speeds.json", "taste.json")

    /** The volumes and Custom EQs you gave songs: made for the headphones you use with each device, so they go across
     *  only when both devices have "Songs' own volumes and EQs" on (as a backup, they restore only on the same kind). */
    val SONG_FILES = listOf("song-volume.json", "song-volume-outputs.json", "song-eq.json")

    const val STATE = "state.json"         // the app's own settings out of state.json: only STATE_KEYS

    /** (8.4.12, the owner's: a sync took a long time) A sync this long or longer says how long it took and where the time
     *  went: how much the phone sent, and how long the PC worked on it (the rest: the network both ways, and this side). */
    const val SLOW_MS = 30_000L
    /** (8.4.12, the owner's: say when it's waiting for the other device, and when it has found it) What a sync is doing,
     *  step by step, under Sync now. pc: the other device's name. */
    fun stepReady(pc: String) = "Getting this phone's side ready to sync with $pc…"
    fun stepLooking(pc: String) = "Looking for $pc: Radon Player has to be open on it, on the same network…"
    fun stepSending(pc: String, bytes: Long) = "Connected to $pc: sending this phone's side" + (if (bytes > 0) " (${sizeText(bytes)})" else "") + "…"
    /** (8.4.16, the owner's: "the PC says it found the phone, the phone says it's still searching") the two sides say
     *  the same words once the phone's side has reached the PC: "Connected to …", then what the PC is doing. */
    fun stepWorking(pc: String) = "Connected to $pc: it's putting the two sides together…"
    /** (8.4.16, the owner's: "how long should a sync take?") A sync usually takes under a minute or two; past
     *  [TOO_LONG_MS] each side says it's taking too long, and to cancel and send Settings › Problems. */
    const val TOO_LONG_MS = 5 * 60_000L
    /** A step of the PC's this long is noted in the PC's Settings › Problems with where it was (again at [SLOW_STEP_AGAIN_MS]). */
    const val SLOW_STEP_MS = 60_000L
    const val SLOW_STEP_AGAIN_MS = 4 * 60_000L
    private fun tooLong(allMs: Long) = if (allMs >= TOO_LONG_MS) ". That's far longer than a sync should take: Cancel, then copy Settings › Problems on the PC to Claude" else "…"
    /** What the PC is doing, as both sides say it (the phone hears it each time it checks in): its step, how long it has
     *  been on it, and how long it has worked in all. step "": not said (before 8.4.16, or not known). */
    fun stepPcAt(phone: String, step: String, stepMs: Long, allMs: Long) =
        if (step.isEmpty() || allMs < 10_000) stepPcWorking(phone)
        else "Connected to $phone: putting the two sides together. Now: $step (${ago(stepMs)}), ${ago(allMs)} in all" + tooLong(allMs)
    fun stepPcSays(pc: String, step: String, stepMs: Long, allMs: Long) =
        if (step.isEmpty() || allMs < 10_000) stepWorking(pc)
        else "Connected to $pc: it's putting the two sides together. Now: $step (${ago(stepMs)}), ${ago(allMs)} in all" + tooLong(allMs)
    fun stepBack(pc: String) = "$pc is done: bringing its side back…"
    /** (8.4.15, the owner's: the connection dropped while the PC worked, and the sync was lost) The phone's side was sent
     *  and the connection went while the PC worked: the phone asks the PC for its answer every few seconds instead
     *  (GET /sync/result), for up to [PICK_UP_MS]. */
    fun stepStillWaiting(pc: String, waitedMs: Long) = "Still waiting for $pc to put the two sides together (" +
        (waitedMs / 60_000).let { if (it < 1) "under a minute" else "$it min" } + " so far): it carries on even when the connection drops…"
    const val PICK_UP_EVERY_MS = 4000L
    const val PICK_UP_MS = 20 * 60_000L
    /** What the phone does with the PC's answer to "is it ready?": the answer (200), wait on (202: still working), or give up
     *  (anything else: the PC knows nothing of this sync, it was closed or failed). */
    enum class PickUp { GOT, WAIT, GIVE_UP }
    fun pickUp(code: Int): PickUp = when (code) { 200 -> PickUp.GOT; 202 -> PickUp.WAIT; else -> PickUp.GIVE_UP }
    /** The PC's note of where a slow sync's time went ("read the phone's side 3 s, its own moods 41 s…"), steps of a second or more. */
    fun stepsText(steps: List<Pair<String, Long>>): String =
        steps.filter { it.second >= 1000 }.joinToString(", ") { (n, ms) -> "$n ${ms / 1000} s" }.ifEmpty { "no step took a second or more" }
    /** (8.4.15, the owner's: the PC said it had found the phone while the phone was still looking) Each side says it
     *  has the other only while it hears from it: the waiting phone checks in every [CHECK_IN_MS], and a side not heard
     *  from for [QUIET_MS] is said to be quiet, with Cancel as the way out. */
    const val CHECK_IN_MS = 10_000L
    const val QUIET_MS = 35_000L
    fun quiet(sinceMs: Long): Boolean = sinceMs > QUIET_MS
    fun ago(ms: Long) = (ms / 1000).let { if (it < 60) "$it s" else if (it % 60 == 0L || it >= 600) "${it / 60} min" else "${it / 60} min ${it % 60} s" }
    fun stepPcPhoneQuiet(phone: String, sinceMs: Long) = "Putting the two sides together, but $phone hasn't been heard from for ${ago(sinceMs)}: " +
        "it may have stopped waiting. Cancel, then sync again from the phone"
    fun stepPcGone(pc: String, sinceMs: Long) = "$pc hasn't answered for ${ago(sinceMs)}: still trying. Is Radon Player open on it, on the same network? Cancel stops"
    /** The PC, once the phone came */
    fun stepPcWorking(phone: String) = "Connected to $phone: putting the two sides together…"
    fun sizeText(b: Long) = if (b >= 1_000_000) "%.1f MB".format(java.util.Locale.ROOT, b / 1_000_000.0) else "${maxOf(1, b / 1000)} KB"
    /** "took 6 min 10 s: 4.1 MB sent, the PC worked 5 min of it" (sentBytes or pcWorkMs under 0: not known, left out). */
    fun tookText(allMs: Long, sentBytes: Long, pcWorkMs: Long): String {
        fun time(ms: Long): String { val s = ms / 1000; return if (s < 60) "$s s" else if (s % 60 == 0L) "${s / 60} min" else "${s / 60} min ${s % 60} s" }
        val parts = listOfNotNull(if (sentBytes >= 0) "${sizeText(sentBytes)} sent" else null,
            if (pcWorkMs >= 0) "the PC worked ${time(pcWorkMs)} of it" else null)
        return if (sentBytes < 0 && pcWorkMs < 0) "the PC worked ${time(allMs)} on it"
            else "took ${time(allMs)}" + if (parts.isEmpty()) "" else ": " + parts.joinToString(", ")
    }
    /** (the PC) Whether its answer to the last sync never reached the phone: the phone says which answer it last put in
     *  place (got: as it sends it, null from a phone app from before this was kept, which is taken at its word), and
     *  it isn't the one the PC last gave (last: null when it gave none). */
    fun answerLost(got: String?, last: String?): Boolean {
        val l = last?.trim().orEmpty()
        return got != null && l.isNotEmpty() && got.trim().trim('"') != l.trim('"')
    }

    const val SWITCHES = "switches.json"   // the switches (Prefs): all but the device's own ([prefSyncs])
    /** Switches that are lists, a line each, merged line by line ([Rule.Lines]): the artists you follow, the ones offered
     *  for following already, your favorite artists for New releases, and "Not my artist"s. */
    val LINE_SWITCHES = setOf("followed_artists", "follow_seen", "new_releases_favorites", "new_releases_not_mine", "lyrics_queue", "cut_queue", "scene_colour_queue", "separate_queue", "separated_songs", "play_edits",
        "ignore_strayplays", TransitionPairRules.PREF, AutoMonoSkipRules.PREF,
        // (8.1) the scenes you made, the ones out of the rotation, your favourite scenes and your edits of the ready-made presets: a line
        // each, so what one device has is never swapped whole for the other's (scenes made on the PC did not reach the phone)
        "cover_scenes_mine", "cover_scenes_out", "cover_scenes_fav", PresetEditRules.PREF,
        // (8.2) your playlists of presets and scenes, and what you copied from another kind: a line each, both devices' kept
        LookListRules.PREF, CopiedRules.PREF,   // Plays not in your music › Duplicates: Not the same, each device's kept
        // (8.4.4) your mood examples (Mood is right / wrong), a line a song: both devices' kept
        MoodExampleRules.PREF, MoodExampleRules.MOVED,
        // (8.4.27) the streamed songs put in your library with Add to My Library, a line a song: both devices' kept
        StreamLibraryRules.PREF,
        // (9.0.5) what is remembered of songs for when they're downloaded again: both devices' kept
        SongMemoryRules.PREF,
        // (9.1.1) the songs whose files you changed lately: both devices' kept
        EditedRules.PREF,
        // (9.1.7) the picture you gave Discord for an album, a line an album: both devices' kept
        DiscordPickRules.PREF)
    const val MOODS = "moods-backup.json"  // songs' moods, by song (Moods.backup): given to the same songs on the other device

    /** Never synced (kept for reference, and checked by the tests): your songs and where they are, sign-ins, the other
     *  device's pairing, imported histories (big, and imported per device or brought by a backup), caches. */
    val NOT_FILES = listOf("library.json", "missing.json", "remote.json", "remote-tokens.json", "spotify-history.json",
        "apple-history.json", "deezer-history.json", "youtube-history.json", "tidal-history.json", "new-releases.json",
        "scrobbles.json", "stats.json", "tidal-matches.json") + SignInFiles.ALL + "${SignInFiles.PREFS}.json"

    /** state.json's settings that sync: how lists are sorted and shown, the looks, the DJ's "new songs too", tabs you put
     *  releases in, what you kept apart or told never to show again, pins, and the equalizer's presets and outputs. */
    val STATE_VALUES = listOf("lyrics_mode", "music_sort", "playlist_sort", "skip_order", "skip_period",
        "top_period", "top_kind", "collage_size", "look", "np_fallback", "vis_preset", "wrapped_style", "autoplay",
        "multi_queue", "lyrics_to_files", "dupe_action", "dj_new", "lyrics_translate")
    val STATE_MAPS = listOf("tab_sorts", "tab_picks", "artist_picks", "album_picks", "song_picks", "stat_hides", "damaged_left")
    val STATE_SETS = listOf("similar_kept", "not_dupes")
    val STATE_KEYS = STATE_VALUES + STATE_MAPS + STATE_SETS + listOf("eq", "pins")

    /** state.json's settings that stay on the device: what's playing and its queues, where the music and downloads are,
     *  the services it syncs from, bit-perfect, the menu's and pages' layout (screen sizes differ), your API keys. */
    val STATE_DEVICE = listOf("queue", "index", "radio_from", "repeat", "shuffled", "queues", "queue_name", "queue_id",
        "source", "sync_sources", "search_in", "search_before_local", "browse_local", "folders", "download_dir",
        "keep_played", "bit_perfect", "replay_gain", "mic_asked", "drawer_folds", "layouts", "api_keys", "dj", "styled", "apple_ui")

    /** The equalizer's parts that sync: Sound presets you saved, headphone corrections you added, and each portable
     *  output's EQ and correction (headphones, a USB DAC, the car), its own presets and its default one. The EQ playing
     *  now is the output's own. */
    val EQ_KEYS = listOf("myPresets", "profiles", "devices", "outputs", "perOutput", "outputPresets", "outputDefaults")

    /** An output both devices can meet: Bluetooth headphones and speakers, a USB DAC, the car. The phone's speaker and
     *  jack, and the PC's speakers, are each device's own. */
    fun portableOutput(key: String) = key.startsWith("bt:") || key.startsWith("bluetooth:") || key.startsWith("usb:") || key.startsWith("car:")

    /** A preset of an output's own (its key "output|id") that's a portable output's. */
    fun portablePreset(key: String) = portableOutput(key.substringBeforeLast('|'))

    /** Switches that are the device's own: its earbuds and Bluetooth handling, its window, tray and startup, Discord,
     *  notifications and the lock screen, its sound card (the PC's resampler, bit-perfect), stream quality on its
     *  network, Mono for the earbud in now, mood scans of its files, and the sync's own notes. */
    val PREFS_DENY = BackupMerge.DEVICE_SWITCHES + setOf("auto_mono", "auto_mono_device", "lock_screen_player", "hq_resample",
        "mono", "stream_quality", "stream_quality_mobile", "discord_app_id", "moods_write", "moods_full_done", "ignore_bt", "ignore_bt_devices", "ignore_bt_seen", "pause_on_devices",
        "ui_size", "np_size", "np_vis_size", "np_cover_size", "hide_hint_shown", SceneBookRules.DONE_81, SceneBookRules.DONE_82, "presets82_done", "plain_flac_decoder", "battery_saver", "cut_lengths",
        WakeRules.PREF, WakeRules.BUTTONS_ONLY, "voice_quieted_streams")   // (9.0.1) Hands-free and its wake word listening are about this device's microphone   // Size of everything and of Now playing are for this screen; the note about a hidden window, this desktop's
    val PREFS_DENY_PREFIX = listOf("info_seen_", "sync_", "window", "startup", "tray", "notif", "discord", "bit_perfect", "pc_")

    fun prefSyncs(key: String) = !BackupMerge.isSignIn(key) && key !in PREFS_DENY && PREFS_DENY_PREFIX.none { key.startsWith(it) }

    /** The switches (as BackupMerge.switchesToSave writes them) that sync. */
    fun prefs(all: JsonObject) = JsonObject(all.filterKeys { prefSyncs(it) })

    /** The settings of state that sync: STATE_KEYS, the equalizer's EQ_KEYS with only portable outputs. */
    fun state(st: JsonObject): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        for (k in STATE_KEYS) {
            val v = st[k] ?: continue
            out[k] = if (k == "eq" && v is JsonObject) eq(v) else v
        }
        return JsonObject(out)
    }

    private fun eq(e: JsonObject): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        for (k in EQ_KEYS) {
            val v = e[k] ?: continue
            out[k] = when {
                (k == "outputs" || k == "devices" || k == "outputDefaults") && v is JsonObject -> JsonObject(v.filterKeys { portableOutput(it) })
                k == "outputPresets" && v is JsonObject -> JsonObject(v.filterKeys { portablePreset(it) })
                else -> v
            }
        }
        return JsonObject(out)
    }

    /** What a file holds when it isn't there yet. */
    fun empty(name: String) = if (name == "playlists.json" || name == "playlist-folders.json") "[]" else "{}"
}

/** How one part of the data comes together: three copies of it (as both devices last agreed, if they synced before;
 *  this device's; the other's), one result. */
sealed class Rule {
    /** One value: whichever side changed it since the last sync; both did, the newer (or the one you tapped Sync on). */
    object Value : Rule()
    /** The device's own copy of something both have (a song in a playlist: here it's this device's file): kept as it is. */
    object Own : Rule()
    /** An object, each field by its rule (other: the rest). ts: the field that says when it last changed, deciding
     *  which side's change wins when both changed (playlists' "updated"). */
    class Fields(val fields: Map<String, Rule> = emptyMap(), val other: Rule = Value, val ts: String? = null) : Rule()
    /** An object of items by key (songs' volumes, favorites…): added on either side kept, deleted on one side (and not
     *  changed on the other) gone, the rest merged item by item. */
    class ByKey(val child: Rule = Value, val perKey: Map<String, Rule> = emptyMap()) : Rule() {
        fun of(key: String): Rule = perKey[key] ?: child
    }
    /** A list of items, each found by key (playlists by id, songs by title and artist): as [ByKey], in order. newFirst:
     *  the other side's new ones go first (pins, newest first), else last. */
    class ById(val key: (JsonObject) -> String, val child: Rule = Value, val newFirst: Boolean = false,
               /** Items of one key that are surely two things ([StreamLibraryRules.same]: two songs of one name) stay two. */
               val copy: ((JsonObject) -> StreamLibraryRules.Copy)? = null) : Rule()
    /** A list of plain values, as a set (the never-show-again lists). */
    object Bag : Rule()
    /** A text of one item a line, as a set (the artists you follow, your favorite artists): each line added on either
     *  side kept, one deleted on one side gone. As one value, a favorite added on each device before a sync lost one. */
    object Lines : Rule()
    /** Counts with the times they happened (plays, skips): what each side added since the last sync, added up.
     *  counts: (count field, its times field); latest: fields that keep the larger; the rest: [Own]. */
    class Tally(val counts: List<Pair<String, String>>, val latest: List<String>, val cap: Int) : Rule()
}

/** Bringing two devices' data together, newest change wins per item, nothing lost that only one side has. */
object SyncMerge {
    /** A playlist's song, the same on both devices (title and lead artist): each device has its own id for one song. */
    fun playlistSong(o: JsonObject): String {
        val title = o["title"].str ?: ""
        if (title.isBlank()) return "id:" + (o["id"].str ?: "")
        return norm(cleanTitle(title)) + "|" + norm((o["artist"].str ?: "").split(",")[0])
    }

    private fun pinKey(o: JsonObject): String {
        val kind = o["kind"].str ?: ""; val id = o["id"].str ?: ""
        return if (kind == "artist") "artist:" + norm(id) else "$kind:${o["source"].str ?: ""}:$id"
    }

    /** Each file's rule. */
    val RULES: Map<String, Rule> = mapOf(
        "playlists.json" to Rule.ById({ it["id"].str ?: "" }, Rule.Fields(mapOf("tracks" to Rule.ById(::playlistSong, Rule.Own, copy = { StreamLibraryRules.Copy(it["album"].str.orEmpty().trim(), it["duration"].dbl ?: 0.0) })), ts = "updated")),
        "playlist-folders.json" to Rule.ById({ it["id"].str ?: "" }, Rule.Fields(mapOf("playlists" to
            Rule.ById({ "${it["kind"].str}:${it["source"].str ?: ""}:${it["id"].str}" })))),
        "favorites.json" to Rule.ByKey(Rule.Fields(mapOf("track" to Rule.Own))),
        "plays.json" to Rule.ByKey(Rule.Tally(listOf("plays" to "at"), listOf("last"), 500)),
        "skips.json" to Rule.ByKey(Rule.Tally(listOf("skips" to "skips_at", "full" to "full_at"), listOf("last_skip"), 300)),
        "song-speeds.json" to Rule.ByKey(),
        "taste.json" to Rule.ByKey(),
        "song-volume.json" to Rule.ByKey(),
        "song-volume-outputs.json" to Rule.ByKey(Rule.ByKey()),
        "song-eq.json" to Rule.ByKey(Rule.ByKey()),
        SyncRules.STATE to Rule.Fields(
            SyncRules.STATE_MAPS.associateWith<String, Rule> { Rule.ByKey() } + SyncRules.STATE_SETS.associateWith<String, Rule> { Rule.Bag } + mapOf<String, Rule>(
                "pins" to Rule.ById(::pinKey, newFirst = true),
                "eq" to Rule.Fields(mapOf("myPresets" to Rule.ByKey(), "profiles" to Rule.ByKey(), "devices" to Rule.ByKey(),
                    "outputs" to Rule.ByKey(), "outputPresets" to Rule.ByKey(), "outputDefaults" to Rule.ByKey())))),
        // (the lists in the switches, line by line: the artists you follow and your favorites for New releases)
        SyncRules.SWITCHES to Rule.ByKey(perKey = SyncRules.LINE_SWITCHES.associateWith { Rule.Lines }),
    )

    /** The listening diaries (listen-log.jsonl, one stretch of a song a line) of both devices, as one: every stretch once
     *  (the same start and song on both is the same stretch, the longer kept), oldest first. Merging again, or merging
     *  a diary with itself, adds nothing. */
    fun mergeDiary(a: String, b: String): String {
        val out = LinkedHashMap<String, JsonObject>()
        for (line in (a.lineSequence() + b.lineSequence())) {
            if (line.isBlank()) continue
            val o = runCatching { org.omarchy.music.JSON.parseToJsonElement(line) as? JsonObject }.getOrNull() ?: continue
            val t = o["t"].long ?: continue
            val k = "$t|${norm(cleanTitle(o["title"].str ?: ""))}|${norm((o["artist"].str ?: "").split(",")[0])}|${o["out"].str ?: ""}"
            val had = out[k]
            if (had == null || (o["secs"].dbl ?: 0.0) > (had["secs"].dbl ?: 0.0)) out[k] = o
        }
        return out.values.sortedBy { it["t"].long ?: 0L }.joinToString("") { it.toString() + "\n" }
    }

    /** What a sync came to, with what changed here since it took this device's side: [sent] as it was then (null: not
     *  known, so the result as it is), [now], and the sync's [result]. Anything added, changed or taken away since stays so. */
    fun madeMeanwhile(sent: Map<String, String>?, now: Map<String, String>, result: Map<String, String>): Map<String, String> {
        if (sent == null || sent == now) return result
        val out = LinkedHashMap(result)
        for ((k, v) in now) if (sent[k] != v) out[k] = v
        for (k in sent.keys) if (k !in now) out.remove(k)
        return out
    }

    /** Every file both sides sent, merged. base: the result of the last sync between these two (null: never synced, so
     *  nothing counts as deleted); preferLocal: when both changed the same thing and nothing says which is newer, this
     *  device's wins (it's the one Sync was tapped on). */
    fun mergeAll(base: Map<String, JsonElement>?, local: Map<String, JsonElement>, remote: Map<String, JsonElement>,
                 preferLocal: Boolean): LinkedHashMap<String, JsonElement> {
        val m = Merger(preferLocal)
        val out = LinkedHashMap<String, JsonElement>()
        for ((name, rule) in RULES) {
            val l = local[name] ?: continue
            val r = remote[name] ?: continue
            val kind = SameName.KINDS[name]
            if (kind != null && l is JsonObject && r is JsonObject) {
                val (b, mine, theirs) = SameName.aligned(kind, base?.get(name) as? JsonObject, l, r)
                out[name] = m.merge(rule, b, mine, theirs, null) ?: JsonObject(emptyMap())
                continue
            }
            out[name] = m.merge(rule, base?.get(name), l, r, null) ?: JsonObject(emptyMap())
        }
        return out
    }

    /** What [mergeTexts] came to. files: each merged file, ready to be kept; changed: the ones that aren't as they were
     *  here; lines: what changed, in words ([SyncChangesRules]). */
    class Outcome(val files: LinkedHashMap<String, String>, val changed: Set<String>, val summary: Summary, val lines: List<String>)

    /** (9.1.3, the owner's: the phone ran out of memory merging a sync, and closed) [mergeAll] from the files' own text,
     *  one file at a time: each is read, merged, counted and written out before the next is read, so only one file is ever
     *  open. All of them read three times over at once (as sent, as they are now, the other device's) didn't fit in the
     *  256 MB Android gives an app. sent: this device's as they were sent (the base); [local]: as they are now. A file that
     *  can't be read is left out; running out of memory is never taken for that (a base left out counts plays twice). */
    fun mergeTexts(sent: Map<String, String>, local: Map<String, String>, remote: Map<String, String>, preferLocal: Boolean): Outcome {
        fun read(t: String?): JsonElement? = t?.let { try { org.omarchy.music.JSON.parseToJsonElement(it) } catch (e: Exception) { null } }
        val files = LinkedHashMap<String, String>(); val changed = LinkedHashSet<String>()
        val totals = ArrayList<Pair<String, Int>>(); var changes = 0
        val lines = HashMap<String, List<String>>()
        for (name in RULES.keys) {
            val now = local[name] ?: continue
            val l = read(now) ?: continue
            val r = read(remote[name] ?: continue) ?: continue
            val b = if (sent[name] == now) l else read(sent[name])   // (nothing changed since it was sent: the very same)
            val before = mapOf(name to l)
            val after = mergeAll(if (b == null) emptyMap() else mapOf(name to b), before, mapOf(name to r), preferLocal)
            val v = after[name] ?: continue
            if (v == l) files[name] = now else { files[name] = v.toString(); changed += name }
            totals += totalsOf(name, v)
            changes += diffCount(RULES.getValue(name), l, v)
            runCatching { SyncChangesRules.lines(before, after) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { lines[name] = it }
        }
        return Outcome(files, changed, Summary(inOrder(totals), changes), SyncChangesRules.ORDER.flatMap { lines[it].orEmpty() })
    }

    private class Merger(val preferLocal: Boolean) {
        fun merge(rule: Rule, b: JsonElement?, l0: JsonElement?, r0: JsonElement?, newer: Boolean?): JsonElement? {
            val l = l0.real(); val r = r0.real(); val base = b.real()
            return when (rule) {
                Rule.Value -> value(base, l, r, newer)
                Rule.Own -> l ?: r
                Rule.Bag -> bag(base, l, r)
                Rule.Lines -> lines(base, l, r)
                is Rule.Fields -> if (l is JsonObject && r is JsonObject) fields(rule, base as? JsonObject, l, r, newer) else value(base, l, r, newer)
                is Rule.ByKey -> byKey(rule, base as? JsonObject, l as? JsonObject, r as? JsonObject, newer)
                is Rule.ById -> byId(rule, base as? JsonArray, l as? JsonArray, r as? JsonArray, newer)
                is Rule.Tally -> if (l is JsonObject && r is JsonObject) tally(rule, base as? JsonObject, l, r) else l ?: r
            }
        }

        fun value(b: JsonElement?, l: JsonElement?, r: JsonElement?, newer: Boolean?): JsonElement? = when {
            l == r -> l
            b == l -> r          // only the other side changed it
            b == r -> l          // only this side did
            else -> if (newer ?: preferLocal) l else r
        }

        fun fields(rule: Rule.Fields, b: JsonObject?, l: JsonObject, r: JsonObject, inherited: Boolean?): JsonObject {
            val newer = rule.ts?.let { ts -> val a = l[ts].dbl; val c = r[ts].dbl; if (a != null && c != null && a != c) a > c else null } ?: inherited
            val out = LinkedHashMap<String, JsonElement>()
            for (k in (l.keys + r.keys)) {
                val v = if (k == rule.ts) listOfNotNull(l[k], r[k]).maxByOrNull { it.dbl ?: 0.0 }
                    else merge(rule.fields[k] ?: rule.other, b?.get(k), l[k], r[k], newer)
                if (v != null) out[k] = v
            }
            return JsonObject(out)
        }

        /** Whether an item one side doesn't have was deleted there: the other side's is as it was at the last sync. */
        private fun gone(child: Rule, base: JsonElement?, kept: JsonElement) = base != null && same(child, base, kept)

        fun byKey(rule: Rule.ByKey, b: JsonObject?, l: JsonObject?, r: JsonObject?, newer: Boolean?): JsonObject {
            val lm = l ?: JsonObject(emptyMap()); val rm = r ?: JsonObject(emptyMap())
            val out = LinkedHashMap<String, JsonElement>()
            for (k in (lm.keys + rm.keys)) {
                val lv = lm[k].real(); val rv = rm[k].real(); val bv = b?.get(k).real()
                val v = when {
                    lv != null && rv != null -> merge(rule.of(k), bv, lv, rv, newer)
                    lv != null -> lv.takeUnless { gone(rule.of(k), bv, it) }
                    rv != null -> rv.takeUnless { gone(rule.of(k), bv, it) }
                    else -> null
                }
                if (v != null) out[k] = v
            }
            return JsonObject(out)
        }

        fun byId(rule: Rule.ById, b: JsonArray?, l: JsonArray?, r: JsonArray?, newer: Boolean?): JsonArray {
            // (9.0.4) two songs of one name in a playlist, told apart the same way on all three sides
            val seen = HashMap<String, MutableList<StreamLibraryRules.Copy>>()
            val lm = keyed(rule, l, seen); val rm = keyed(rule, r, seen); val bm = keyed(rule, b, seen)
            val merged = LinkedHashMap<String, JsonElement>()
            for (k in (lm.keys + rm.keys)) {
                val lv = lm[k]; val rv = rm[k]; val bv = bm[k]
                val v = when {
                    lv != null && rv != null -> merge(rule.child, bv, lv, rv, newer)
                    lv != null -> lv.takeUnless { gone(rule.child, bv, it) }
                    rv != null -> rv.takeUnless { gone(rule.child, bv, it) }
                    else -> null
                }
                if (v != null) merged[k] = v
            }
            // In the order of the side whose change wins, the other side's new ones before or after.
            val first = if (newer ?: preferLocal) lm else rm
            val second = if (first === lm) rm else lm
            val main = first.keys.filter { it in merged }
            val added = second.keys.filter { it in merged && it !in first }
            return JsonArray((if (rule.newFirst) added + main else main + added).map { merged[it]!! })
        }

        private fun keyed(rule: Rule.ById, a: JsonArray?, seen: MutableMap<String, MutableList<StreamLibraryRules.Copy>>): LinkedHashMap<String, JsonElement> {
            val out = LinkedHashMap<String, JsonElement>()
            for (e in a.orEmpty()) {
                val o = e as? JsonObject ?: continue
                val k0 = rule.key(o).let { k ->
                    val c = rule.copy?.invoke(o) ?: return@let k
                    val all = seen.getOrPut(k) { ArrayList(1) }
                    val i = StreamLibraryRules.which(c, all).let { i -> if (i >= 0) i else { all += c; all.size - 1 } }
                    if (i == 0) k else "$k\u0001$i"
                }
                var k = k0; var n = 2
                while (k in out) k = "$k0#${n++}"   // the same song twice in a playlist stays twice
                out[k] = o
            }
            return out
        }

        fun bag(b: JsonElement?, l: JsonElement?, r: JsonElement?): JsonArray {
            val ls = (l as? JsonArray).orEmpty(); val rs = (r as? JsonArray).orEmpty(); val bs = (b as? JsonArray).orEmpty().toSet()
            val lset = ls.toSet(); val rset = rs.toSet()
            return JsonArray((ls + rs).distinct().filter { (it in lset && it in rset) || it !in bs })
        }

        fun lines(b: JsonElement?, l: JsonElement?, r: JsonElement?): JsonElement {
            val ls = textLines(l); val rs = textLines(r); val bs = textLines(b).toSet()
            val lset = ls.toSet(); val rset = rs.toSet()
            return JsonPrimitive((ls + rs).distinct().filter { (it in lset && it in rset) || it !in bs }.joinToString("\n"))
        }

        fun tally(rule: Rule.Tally, b: JsonObject?, l: JsonObject, r: JsonObject): JsonObject {
            val out = LinkedHashMap<String, JsonElement>()
            for (k in (l.keys + r.keys)) (l[k] ?: r[k])?.let { out[k] = it }   // the rest: this device's (its song)
            for ((countKey, atKey) in rule.counts) {
                val lc = l[countKey].long ?: 0L; val rc = r[countKey].long ?: 0L
                val la = times(l[atKey]); val ra = times(r[atKey])
                val bc = b?.get(countKey).long
                val count = if (bc != null) lc + rc - bc   // what each side added since the last sync
                    else {   // never synced: the same plays (from a backup of the other) counted once, by their times
                        val both = la.intersect(ra.toSet()).size
                        val cappedAndSame = both > 0 && both == minOf(la.size, ra.size) && maxOf(la.size, ra.size) >= rule.cap
                        if (cappedAndSame) maxOf(lc, rc) else maxOf(lc, rc, lc + rc - both)
                    }
                out[countKey] = JsonPrimitive(maxOf(0L, count))
                if (la.isNotEmpty() || ra.isNotEmpty()) out[atKey] = JsonArray((la + ra).distinct().sorted().takeLast(rule.cap).map { JsonPrimitive(it) })
            }
            for (k in rule.latest) listOfNotNull(l[k], r[k]).maxByOrNull { it.dbl ?: 0.0 }?.let { out[k] = it }
            return JsonObject(out)
        }

        private fun times(e: JsonElement?): List<Long> = (e as? JsonArray).orEmpty().mapNotNull { it.long }
    }

    private fun JsonElement?.real(): JsonElement? = if (this == null || this is JsonNull) null else this

    /** Whether a and b are the same, as rule sees it (a song's own copy on each device counts as the same). */
    fun same(rule: Rule, a0: JsonElement?, b0: JsonElement?): Boolean {
        val a = a0.real(); val b = b0.real()
        if (a == null || b == null) return when (rule) {
            Rule.Own -> (a == null) == (b == null)
            is Rule.ByKey, is Rule.ById, Rule.Bag -> size(a) == 0 && size(b) == 0
            else -> a == b
        }
        return when (rule) {
            Rule.Value -> a == b
            Rule.Own -> true
            Rule.Bag -> (a as? JsonArray).orEmpty().toSet() == (b as? JsonArray).orEmpty().toSet()
            Rule.Lines -> textLines(a).toSet() == textLines(b).toSet()
            is Rule.Fields -> if (a is JsonObject && b is JsonObject) (a.keys + b.keys).all { same(rule.fields[it] ?: rule.other, a[it], b[it]) } else a == b
            is Rule.ByKey -> if (a is JsonObject && b is JsonObject) a.keys == b.keys && a.keys.all { same(rule.of(it), a[it], b[it]) } else a == b
            is Rule.ById -> {
                val x = keyedFor(rule, a); val y = keyedFor(rule, b)
                x.keys == y.keys && x.keys.all { same(rule.child, x[it], y[it]) }
            }
            is Rule.Tally -> (rule.counts.flatMap { listOf(it.first) } + rule.latest).all { (a as? JsonObject)?.get(it) == (b as? JsonObject)?.get(it) }
        }
    }

    private fun keyedFor(rule: Rule.ById, e: JsonElement?): Map<String, JsonElement> {
        val out = LinkedHashMap<String, JsonElement>()
        for (x in (e as? JsonArray).orEmpty()) { val o = x as? JsonObject ?: continue; var k = rule.key(o); var n = 2; val k0 = k; while (k in out) k = "$k0#${n++}"; out[k] = o }
        return out
    }

    /** A text setting's lines (empty ones left out). */
    private fun textLines(e: JsonElement?): List<String> =
        ((e as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun size(e: JsonElement?): Int = when (e) { is JsonObject -> e.size; is JsonArray -> e.size; else -> 0 }

    // ---- what the sync did, in words ----

    /** How many of each thing there are after the sync, and how many items changed here. */
    class Summary(val totals: List<Pair<String, Int>>, val changed: Int) {
        /** "Synced: 12 playlists, 340 song volumes, 3 Sound presets · 25 changes here". */
        fun text(): String {
            val parts = totals.filter { it.second > 0 }.take(7).joinToString(", ") { (what, n) -> "$n ${if (n == 1) one(what) else what}" }
            val ch = when (changed) { 0 -> "nothing new here"; 1 -> "1 change here"; else -> "$changed changes here" }
            return "Synced: " + (parts.ifEmpty { "nothing to sync yet" }) + " · " + ch
        }

        private fun one(what: String) = if (what == "songs' plays") "song's plays" else what.removeSuffix("s")
    }

    /** What is counted, in the order it's said. */
    private val COUNTED = listOf("playlists", "smart playlists", "song volumes", "Custom EQs", "Sound presets", "headphone corrections", "output EQs",
        "output presets", "favorites", "pins", "playlist folders", "song speeds", "songs' plays")

    /** How many of each thing one merged file holds. */
    private fun totalsOf(name: String, v: JsonElement): List<Pair<String, Int>> = when (name) {
        "playlists.json" -> (v as? JsonArray).orEmpty().filterIsInstance<JsonObject>().let { all ->
            val smart = all.count { it["smart"].real() != null }; listOf("playlists" to all.size - smart, "smart playlists" to smart) }
        "song-volume.json" -> listOf("song volumes" to size(v))
        "song-volume-outputs.json" -> listOf("song volumes" to (v as? JsonObject).orNone().values.sumOf { size(it) })
        "song-eq.json" -> listOf("Custom EQs" to (v as? JsonObject).orNone().values.sumOf { size(it) })
        SyncRules.STATE -> { val st = v as? JsonObject; val eq = st?.get("eq") as? JsonObject
            listOf("Sound presets" to size(eq?.get("myPresets")), "headphone corrections" to size(eq?.get("profiles")), "output EQs" to size(eq?.get("outputs")),
                "output presets" to size(eq?.get("outputPresets")), "pins" to size(st?.get("pins"))) }
        "favorites.json" -> listOf("favorites" to size(v))
        "playlist-folders.json" -> listOf("playlist folders" to size(v))
        "song-speeds.json" -> listOf("song speeds" to size(v))
        "plays.json" -> listOf("songs' plays" to size(v))
        else -> emptyList()
    }

    private fun inOrder(t: List<Pair<String, Int>>): List<Pair<String, Int>> =
        COUNTED.mapNotNull { what -> t.filter { it.first == what }.takeIf { it.isNotEmpty() }?.let { l -> what to l.sumOf { it.second } } }

    fun summary(merged: Map<String, JsonElement>, local: Map<String, JsonElement>): Summary {
        var changed = 0
        for ((name, v) in merged) RULES[name]?.let { changed += diffCount(it, local[name], v) }
        return Summary(inOrder(merged.flatMap { (name, v) -> totalsOf(name, v) }), changed)
    }

    /** How many items differ between a and b: each item of a list or a keyed object, each setting. */
    fun diffCount(rule: Rule, a: JsonElement?, b: JsonElement?): Int = when (rule) {
        is Rule.ByKey -> {
            val x = (a as? JsonObject).orNone(); val y = (b as? JsonObject).orNone()
            (x.keys + y.keys).count { !same(rule.of(it), x[it], y[it]) }
        }
        is Rule.ById -> {
            val x = keyedFor(rule, a); val y = keyedFor(rule, b)
            (x.keys + y.keys).count { !same(rule.child, x[it], y[it]) }
        }
        is Rule.Fields -> {
            val x = (a as? JsonObject).orNone(); val y = (b as? JsonObject).orNone()
            (x.keys + y.keys).sumOf { k ->
                when (val c = rule.fields[k] ?: rule.other) {
                    is Rule.ByKey, is Rule.ById, is Rule.Fields -> diffCount(c, x[k], y[k])
                    Rule.Bag -> (x[k] as? JsonArray).orEmpty().toSet().let { p -> val q = (y[k] as? JsonArray).orEmpty().toSet(); (p - q).size + (q - p).size }
                    else -> if (same(c, x[k], y[k])) 0 else 1
                }
            }
        }
        else -> if (same(rule, a, b)) 0 else 1
    }

    private fun JsonObject?.orNone(): JsonObject = this ?: JsonObject(emptyMap())
}
