package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.omarchy.music.MoodExampleRules as R

/** (9.1.2, the owner's) Move examples from phone to PC, and from PC to phone (the Moods tab, beside Copy for Claude): this
 *  device's mood examples given to the other over the pairing, with nothing else synced. They're put with the ones
 *  there (a song marked on both keeps the newest), each one's moods are given to that song there, and the PC saves its
 *  mood-examples.json again. They stay here too. The phone always does the asking (POST /mood-examples on the PC):
 *  tapped on the PC, the phone is told the next time it checks (GET /sync/wanted, within 20 seconds with the app open). */
object MoodExampleSend {
    /** What it is doing, for the button's place (null: nothing). */
    var busy by mutableStateOf<String?>(null)
        private set
    @Volatile private var askedAt = 0L   // (the PC) when it was tapped here, until the phone comes for them
    private const val WAIT = 5 * 60L
    private fun secs() = System.currentTimeMillis() / 1000
    private val onPhone get() = platformName == "android"

    /** Tapped: this device's examples to the other one. */
    fun start() {
        if (busy != null) return
        if (R.all(Prefs.text(R.PREF)).isEmpty()) { Music.toast("No mood examples of yours here yet"); return }
        if (onPhone) { if (!Remote.paired) Music.toast("Pair with the PC first (Settings › Remote & sync)") else run("phone", false); return }
        askedAt = secs(); busy = "Waiting for the phone: open Radon Player on it…"
        Music.scope.launch {
            val at = askedAt
            kotlinx.coroutines.delay(WAIT * 1000)
            if (askedAt == at && at > 0) { cancel(); Music.toast("The phone didn't come for the mood examples: open Radon Player on it (updated, on the same network) and try again") }
        }
    }
    fun cancel() { askedAt = 0L; busy = null }

    /** (the PC) For GET /sync/wanted: this PC's examples wait for the phone. */
    val wanted: Boolean get() = askedAt > 0

    /** (the phone) GET /sync/wanted said so: fetched now. */
    fun fromPc() { if (busy == null) run("pc", true) }

    /** (the phone) from: whose examples go across. */
    private fun run(from: String, asked: Boolean) {
        if (Sync.busy != null) { if (!asked) Music.toast("A sync is going: it takes the mood examples across too"); return }
        busy = if (from == "phone") "Moving them to the PC…" else "Taking the PC's mood examples…"
        val host = Remote.host; val headers = Remote.headers(); val pc = Remote.name.ifEmpty { "the PC" }
        val body = buildJsonObject { put("from", from); if (from == "phone") put("examples", Prefs.text(R.PREF)) }
        Music.bg({ httpJson("http://$host/mood-examples", headers, jsonBody(body)) as JsonObject }) { r, err ->
            busy = null
            if (r == null) {
                Music.toast("Couldn't move the mood examples: " + when {
                    err is HttpError && err.code == 404 -> "the PC's app is older: update it first"
                    err is HttpError && err.code == 400 -> "the PC is syncing: try again when it's done"
                    else -> "the PC didn't answer (is it on, with Radon Player open?)"
                })
                return@bg
            }
            if (from == "phone") Music.toast(R.moved(r["new"].long?.toInt() ?: 0, r["all"].long?.toInt() ?: 0, pc))
            else take(r["examples"].str.orEmpty()).let { (new, all) -> Music.toast(R.moved(new, all, "this phone").removeSuffix(". They're kept here too")) }
        }
    }

    /** (the screen's thread) The other device's put with this one's: how many were new or newer, and how many there are now. */
    private fun take(theirs: String): Pair<Int, Int> {
        val before = Prefs.text(R.PREF)
        val after = R.together(before, theirs)
        val came = R.came(before, after)
        if (came.isNotEmpty()) {
            Prefs.setText(R.PREF, after)
            MoodExamples.touched()
            // their moods given to the songs here, and the file for Claude saved again
            Music.bg({ Moods.takeExamples(came) }) { _, err -> if (err != null) Crashes.caught(err, "Moving mood examples") }
        }
        return came.size to R.all(after).size
    }

    /** (the PC, the screen's thread) For POST /mood-examples: the phone's put with this PC's, or this PC's given. */
    fun served(body: JsonObject): JsonObject {
        val from = body["from"].str
        require(from == "phone" || from == "pc") { "not something this app knows" }
        if (from == "pc") {
            if (askedAt > 0) Music.toast("The phone has this PC's mood examples now. They're kept here too")
            cancel()
            return buildJsonObject { put("ok", true); put("examples", Prefs.text(R.PREF)) }
        }
        require(Sync.busy == null) { "the PC is syncing" }
        val (new, all) = take(body["examples"].str.orEmpty())
        Music.toast(R.moved(new, all, "this PC").removeSuffix(". They're kept here too"))
        return buildJsonObject { put("ok", true); put("new", new); put("all", all) }
    }
}
