package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.omarchy.music.ui.CoverScene
import org.omarchy.music.ui.Looks
import org.omarchy.music.ui.MyPresets
import org.omarchy.music.ui.SceneBook
import org.omarchy.music.ui.Simplistic
import org.omarchy.music.ui.WS
import java.io.File

/** Personalization transfer (Settings › Personalization, in Presets, look, theme, layout and effects): all of
 *  Personalization ([PersonalSendRules]) copied whole from the device you pick to the other, over the pairing, with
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

    // ---- a device's Personalization, whole ----

    /** This device's: the settings (null: never set), and what the app keeps beside them (the look and the styles in use). */
    internal fun mine(): JsonObject = buildJsonObject {
        put("values", JsonObject(R.given(Prefs.all()).mapValues { (_, v) -> when (v) {
            null -> JsonNull; is Boolean -> JsonPrimitive(v); is Number -> JsonPrimitive(v); else -> JsonPrimitive(v.toString()) } }))
        put("wears", buildJsonObject { put("look", Music.look); put("np_fallback", Music.npFallback); put("vis_preset", Music.visPreset); put("wrapped_style", Music.wrappedStyle) })
    }
    /** (the screen's thread) Another's put in place here, and shown straight away. undo: it is what was here before the
     *  last transfer (else what is here now is kept first, for Undo). */
    internal fun take(from: JsonObject, undo: Boolean = false) {
        val sent = from["values"] as? JsonObject ?: return
        if (undo) runCatching { before.delete() } else runCatching { writeAtomic(before, mine().toString()) }
        canUndo = !undo && before.exists()
        val got = sent.mapNotNull { (k, v) -> val p = v as? JsonPrimitive ?: return@mapNotNull null
            k to when { p is JsonNull -> null; p.isString -> p.content; p.content == "true" || p.content == "false" -> p.content == "true"
                else -> p.content.toFloatOrNull() ?: return@mapNotNull null } }.toMap()
        val wears = strs(from["wears"] as? JsonObject)
        val shown = Music.lookNow; val subs = CoverScene.subsOn()
        CoverScene.unpin()   // (a scene kept on here gives way to the main one's, put on below)
        Simplistic.reopening {
            val now = Prefs.all()
            for ((k, v) in R.taken(got, Prefs.text(R.GONE))) if (now[k] != v) when (v) {
                null -> Prefs.unset(k); is Boolean -> Prefs.set(k, v); is Float -> Prefs.setNum(k, v); is String -> Prefs.setText(k, v) }
            wears["look"]?.takeIf { Looks.known(it) }?.let { Music.look = it }
        }
        wears["np_fallback"]?.takeIf { Looks.knownFallback(it) }?.let { Music.npFallback = it }
        wears["vis_preset"]?.let { Music.visPreset = it }
        wears["wrapped_style"]?.takeIf { w -> WS.STYLES.any { it.first == w } }?.let { Music.wrappedStyle = it }
        if (Music.lookNow != shown) Music.coverRgb = null   // (read off the cover again for a look that goes by it)
        if (CoverScene.subsOn() != subs) CoverScene.setSubs(CoverScene.subsOn())
        MyPresets.editing = null
        SceneBook.bump()
        val pin = CoverScene.pinKey()
        if (pin.isEmpty() || !CoverScene.pin(pin)) Music.applyLook()
        Music.saveState(); MyPresets.applied++
    }

    // ---- Undo, on the device that was replaced ----
    private val before: File get() = File(Music.ctx.filesDir, "personalization-before.json")
    /** Whether what was here before the last transfer is still kept. */
    var canUndo by mutableStateOf(runCatching { before.exists() }.getOrDefault(false))
        private set
    fun undo() {
        val old = runCatching { JSON.parseToJsonElement(before.readText()) as JsonObject }.getOrNull()
        if (old == null) { canUndo = false; Music.toast("What was here before isn't kept any more"); return }
        take(old, undo = true); Music.toast("Personalization here is back as it was before the transfer")
    }

    /** The cover colours you corrected (never replaced, put together): this device's, to send. */
    private fun mineMerged(): JsonObject = JsonObject(R.MERGED.associateWith { JsonPrimitive(Prefs.text(it)) })
    private fun strs(o: JsonObject?): Map<String, String> = o.orEmpty().mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.let { k to it.content } }.toMap()
    /** (the screen's thread) Both devices' put together, kept here. */
    private fun keepMerged(both: Map<String, String>) {
        for (k in R.MERGED) both[k]?.let { if (Prefs.text(k) != it) Prefs.setText(k, it) }
    }

    /** Tapped, on either device: from main ("phone" or "pc") to the other. */
    fun start(main: String) {
        if (platformName == "android") { if (!Remote.paired) { Music.toast("Pair with the PC first (Settings › Remote & sync)"); return }; run(main, false) }
        else { ask = R.ask(main); askedAt = secs(); busy = "Waiting for the phone: open Radon Player on it (on the same network)…"; Music.toast(busy!!) }
    }
    fun cancel() { ask = ""; askedAt = 0L; busy = null }

    /** (the phone) It is done with the PC now. fromPc: the PC asked. */
    private fun run(main: String, fromPc: Boolean) {
        if (busy != null && platformName == "android") return
        busy = "Transferring Personalization…"
        val host = Remote.host; val headers = Remote.headers()
        val body = buildJsonObject { put("group", R.ALL); put("main", main); if (main == "phone") put("personal", mine()); put("merge", mineMerged()) }
        Music.bg({ httpJson("http://$host/personal", headers, jsonBody(body)) as JsonObject }) { r, err ->
            busy = null
            // (400: a PC from before the whole of it went across; 404: one from before there was a transfer)
            if (r == null) { Music.toast("Couldn't transfer: " + (if (err is HttpError && (err.code == 404 || err.code == 400)) "the PC's app is older: update it first" else "the PC didn't answer (is it on, on the same network?)")); return@bg }
            if (main == "pc") (r["personal"] as? JsonObject)?.let { take(it) }
            keepMerged(strs(r["merge"] as? JsonObject))   // (the corrections of both, as the PC put them together)
            if (!fromPc || main == "pc") Music.toast(R.said(main == "phone", "the PC"))
        }
    }

    /** (the phone) GET /sync/wanted's "personal": what the PC asked for, done now. */
    fun fromPc(text: String?) { R.asked(text)?.let { run(it, true) } }

    /** (the PC) For GET /sync/wanted: what waits for the phone ("": nothing). */
    fun wanted(): String {
        if (ask.isNotEmpty() && secs() - askedAt > R.WAIT) Music.scope.launch { if (ask.isNotEmpty()) { cancel()
            Music.toast("The phone didn't come: open Radon Player on it (the same version as here) and try again") } }
        return ask
    }

    /** (the PC, the screen's thread) For POST /personal: the phone's put in place here, or this PC's given. */
    fun served(body: JsonObject): JsonObject {
        val group = (body["group"] as? JsonPrimitive)?.content.orEmpty(); val main = (body["main"] as? JsonPrimitive)?.content.orEmpty()
        require(R.known(group) && (main == "phone" || main == "pc")) { "not a transfer this app knows" }
        val asked = ask.isNotEmpty()
        cancel()
        if (main == "phone") (body["personal"] as? JsonObject)?.let { take(it) }
        // The cover colours corrected on either: put together (the main one's where both corrected a song), kept here
        // and given back for the phone to keep too
        val phones = strs(body["merge"] as? JsonObject)
        val both = R.MERGED.filter { it in phones }.associateWith { k ->
            if (main == "pc") R.merged(k, Prefs.text(k), phones[k].orEmpty()) else R.merged(k, phones[k].orEmpty(), Prefs.text(k)) }
        keepMerged(both)
        if (asked || main == "phone") Music.toast(R.said(main == "pc", "the phone"))
        return buildJsonObject { put("ok", true); if (main == "pc") put("personal", mine()); put("merge", JsonObject(both.mapValues { JsonPrimitive(it.value) })) }
    }
}
