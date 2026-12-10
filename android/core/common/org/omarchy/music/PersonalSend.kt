package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Transfer (6.0.1; Settings › Personalization, in Scenes and effects and in Presets, look, theme and layout): one group
 *  of Personalization ([PersonalSendRules]) copied whole from the device you pick to the other, over the pairing, with
 *  nothing else synced. The phone always does the asking (POST /personal on the PC): tapped on the PC, the phone is told
 *  the next time it checks (GET /sync/wanted, within 20 seconds with the app open on it). */
object PersonalSend {
    private val R = PersonalSendRules
    /** What it is doing, for the settings line (null: nothing). */
    var busy by mutableStateOf<String?>(null)
        private set
    // (the PC) What was asked for here and when, until the phone comes for it
    @Volatile private var ask = ""
    @Volatile private var askedAt = 0L
    private fun secs() = System.currentTimeMillis() / 1000
    private val other get() = if (platformName == "android") "the PC" else "the phone"
    private val me get() = if (platformName == "android") "phone" else "pc"

    private fun mine(group: String): JsonObject = JsonObject(R.given(group) { Prefs.text(it) }.mapValues { JsonPrimitive(it.value) })
    /** (the screen's thread) The main device's put in place here. */
    private fun take(group: String, values: JsonObject?) {
        val got = values.orEmpty().mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.let { k to it.content } }.toMap()
        for ((k, v) in R.taken(group, got, Prefs.text(R.GONE))) if (Prefs.text(k) != v) Prefs.setText(k, v)
    }

    /** The cover colours you corrected (never replaced, put together): this device's, to send. */
    private fun mineMerged(group: String): JsonObject = JsonObject(R.mergedKeys(group).associateWith { JsonPrimitive(Prefs.text(it)) })
    private fun strs(o: JsonObject?): Map<String, String> = o.orEmpty().mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.let { k to it.content } }.toMap()
    /** (the screen's thread) Both devices' put together, kept here. */
    private fun keepMerged(group: String, both: Map<String, String>) {
        for (k in R.mergedKeys(group)) both[k]?.let { if (Prefs.text(k) != it) Prefs.setText(k, it) }
    }

    /** Tapped, on either device: group from main ("phone" or "pc") to the other. */
    fun start(group: String, main: String) {
        if (!R.known(group)) return
        if (platformName == "android") { if (!Remote.paired) { Music.toast("Pair with the PC first (Settings › Remote & sync)"); return }; run(group, main, false) }
        else { ask = R.ask(group, main); askedAt = secs(); busy = "Waiting for the phone: open Radon Player on it (on the same network)…"; Music.toast(busy!!) }
    }
    fun cancel() { ask = ""; askedAt = 0L; busy = null }

    /** (the phone) It is done with the PC now. fromPc: the PC asked. */
    private fun run(group: String, main: String, fromPc: Boolean) {
        if (busy != null && platformName == "android") return
        busy = "Transferring ${R.name(group)}…"
        val host = Remote.host; val headers = Remote.headers()
        val body = buildJsonObject { put("group", group); put("main", main); if (main == "phone") put("values", mine(group)); put("merge", mineMerged(group)) }
        Music.bg({ httpJson("http://$host/personal", headers, jsonBody(body)) as JsonObject }) { r, err ->
            busy = null
            if (r == null) { Music.toast("Couldn't transfer: " + (if (err is HttpError && err.code == 404) "the PC's app is older: update it first" else "the PC didn't answer (is it on, on the same network?)")); return@bg }
            if (main == "pc") take(group, r["values"] as? JsonObject)
            keepMerged(group, strs(r["merge"] as? JsonObject))   // (the corrections of both, as the PC put them together)
            if (!fromPc || main == "pc") Music.toast(R.said(group, main == "phone", "the PC"))
        }
    }

    /** (the phone) GET /sync/wanted's "personal": what the PC asked for, done now. */
    fun fromPc(text: String?) { R.asked(text)?.let { (group, main) -> run(group, main, true) } }

    /** (the PC) For GET /sync/wanted: what waits for the phone ("": nothing). */
    fun wanted(): String {
        if (ask.isNotEmpty() && secs() - askedAt > R.WAIT) Music.scope.launch { if (ask.isNotEmpty()) { cancel(); Music.toast("The phone didn't come: open Radon Player on it and try again") } }
        return ask
    }

    /** (the PC, the screen's thread) For POST /personal: the phone's of a group put in place here, or this PC's given. */
    fun served(body: JsonObject): JsonObject {
        val group = (body["group"] as? JsonPrimitive)?.content.orEmpty(); val main = (body["main"] as? JsonPrimitive)?.content.orEmpty()
        require(R.known(group) && (main == "phone" || main == "pc")) { "not a transfer this app knows" }
        val asked = ask.isNotEmpty()
        cancel()
        if (main == "phone") take(group, body["values"] as? JsonObject)
        // The cover colours corrected on either: put together (the main one's where both corrected a song), kept here
        // and given back for the phone to keep too
        val phones = strs(body["merge"] as? JsonObject)
        val both = R.mergedKeys(group).filter { it in phones }.associateWith { k ->
            if (main == "pc") R.merged(k, Prefs.text(k), phones[k].orEmpty()) else R.merged(k, phones[k].orEmpty(), Prefs.text(k)) }
        keepMerged(group, both)
        if (asked || main == "phone") Music.toast(R.said(group, main == "pc", "the phone"))
        return buildJsonObject { put("ok", true); if (main == "pc") put("values", mine(group)); put("merge", JsonObject(both.mapValues { JsonPrimitive(it.value) })) }
    }
}
