package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** (9.1.3, the owner's) Check phone and PC (the Moods tab): every song's moods here held against the other device's, now,
 *  with no sync; the ones that differ by name on both devices; and Make them match, which gives those songs the moods of
 *  the device that leads (Moods match, Settings › Remote & sync). The rules are [MoodCheckRules]. As with the mood
 *  examples ([MoodExampleSend]) the phone does the asking (POST /mood-check on the PC): tapped on the PC, the phone is
 *  told the next time it checks (within 20 seconds with the app open on it). */
object MoodCheck {
    /** What it is doing (null: nothing). */
    var busy by mutableStateOf<String?>(null)
        private set
    /** The last check's answer, and when (seconds; 0: none since the app started). */
    var found by mutableStateOf<MoodCheckRules.Found?>(null)
        private set
    var foundAt by mutableStateOf(0L)
        private set
    @Volatile private var askedAt = 0L   // (the PC) when it was tapped here, until the phone comes
    @Volatile private var askedFix = false
    private const val WAIT = 5 * 60L
    private fun secs() = System.currentTimeMillis() / 1000
    private val onPhone get() = platformName == "android"
    private val LIST = ListSerializer(MoodBackupSong.serializer())

    /** There is another device to check against. */
    val possible: Boolean get() = if (onPhone) Remote.paired else RemoteHost.supported && RemoteHost.phones.isNotEmpty()

    /** Tapped. fix: Make them match too. */
    fun start(fix: Boolean = false) {
        if (busy != null) return
        if (!possible) { Music.toast("Pair the phone and the PC first (Settings › Remote & sync)"); return }
        if (onPhone) { run(fix, false); return }
        val at = secs()
        askedFix = fix; askedAt = at; busy = "Waiting for the phone: open Radon Player on it…"
        Music.scope.launch {
            kotlinx.coroutines.delay(WAIT * 1000)
            if (askedAt == at) { cancel(); Music.toast("The phone didn't come to check the moods: open Radon Player on it (updated, on the same network) and try again") }
        }
    }
    fun cancel() { askedAt = 0L; busy = null }

    /** (the PC) For GET /sync/wanted: "check", "fix" or "" (nothing waits). */
    val wanted: String get() = if (askedAt == 0L) "" else if (askedFix) "fix" else "check"

    /** (the phone) GET /sync/wanted said so. */
    fun fromPc(what: String?) { if (busy == null && (what == "check" || what == "fix")) run(what == "fix", true) }

    private fun show(f: MoodCheckRules.Found) { found = f; foundAt = secs() }

    /** (the phone) */
    private fun run(fix: Boolean, asked: Boolean) {
        if (Sync.busy != null) { if (!asked) Music.toast("A sync is going: check once it's done"); return }
        busy = if (fix) "Making them match…" else "Checking against the PC…"
        val host = Remote.host; val headers = Remote.headers()
        Music.bg({
            fun ask(fixThere: Boolean): Pair<List<String>, MoodCheckRules.Found> {
                val mine = Moods.shownList()
                val r = httpJson("http://$host/mood-check", headers, jsonBody(buildJsonObject {
                    put("songs", JSON.encodeToJsonElement(LIST, mine.map { it.second })); put("fix", fixThere); put("main", lead())
                })) as JsonObject
                return mine.map { it.first } to JSON.decodeFromJsonElement(MoodCheckRules.Found.serializer(), r["found"] ?: JsonObject(emptyMap()))
            }
            val (paths, f) = ask(fix)
            // this phone follows: the songs that differ are given the PC's here, then looked at again (the PC sees it too)
            if (fix && MoodMatch.takes && f.fixable > 0) { give(paths, f); ask(false).second } else f
        }) { f, err ->
            busy = null
            if (f != null) { show(f); if (fix) Music.toast(done(f)); return@bg }
            Music.toast("Couldn't check the moods: " + when {
                err is HttpError && err.code == 404 -> "the PC's app is older: update it first"
                err is HttpError && err.code == 400 -> "the PC is busy with its moods or a sync: try again when it's done"
                err is HttpError || err is java.io.IOException -> "the PC didn't answer (is it on, with Radon Player open?)"
                else -> "something went wrong (Settings › Problems has it)".also { err?.let { e -> Crashes.caught(e, "The moods check") } }
            })
        }
    }
    private fun lead() = if (MoodMatch.on) MoodMatch.main else ""
    private fun done(f: MoodCheckRules.Found) = if (f.rows.isEmpty()) "Every song has the same moods on the phone and the PC now"
        else if (f.fixable == 0) "They match now, but for songs that are on one device only" else MoodCheckRules.headline(f).removeSuffix(":")

    /** (blocking) The songs that differ given the leading device's moods, here on the device that follows. */
    private fun give(paths: List<String>, f: MoodCheckRules.Found) =
        Moods.takeMain(f.rows.mapNotNull { r -> val p = paths.getOrNull(r.at) ?: return@mapNotNull null; r.give?.let { p to it } })

    /** (the PC, the server's thread) For POST /mood-check: the phone's list in; what differs out, shown here as well. */
    fun served(body: JsonObject): JsonObject {
        require(Sync.busy == null && Moods.reading == null) { "the PC is busy" }
        val phones = JSON.decodeFromJsonElement(LIST, body["songs"] ?: throw IllegalArgumentException("no songs"))
        val main = body["main"].str.orEmpty()
        fun look(): Pair<List<String>, MoodCheckRules.Found> {
            val mine = Moods.shownList()
            val f = MoodCheckRules.compare(phones, mine.map { it.second }, MoodMatch.main)
            // the two must agree on which device leads before anything is changed on either
            return mine.map { it.first } to (if (main.isNotEmpty() && main == lead()) f else f.copy(rows = f.rows.map { it.copy(at = -1, give = null) }))
        }
        var (paths, f) = look()
        val fix = body["fix"].bool == true
        if (fix && MoodMatch.takes && f.fixable > 0) { give(paths, f); f = look().second }
        // (the phone gives its own songs theirs next, and asks once more: the wait here ends with that)
        val again = fix && MoodMatch.leads && f.fixable > 0
        Music.scope.launch { show(f); if (!again) { val waited = askedAt > 0 && askedFix; cancel(); if (waited || fix) Music.toast(done(f)) } else { askedAt = 0L; busy = null } }
        return buildJsonObject { put("ok", true); put("found", JSON.encodeToJsonElement(MoodCheckRules.Found.serializer(), f)) }
    }
}
