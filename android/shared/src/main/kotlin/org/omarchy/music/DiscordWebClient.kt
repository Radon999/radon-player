package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Request
import okhttp3.RequestBody
import java.io.File

/** (9.1.11, the owner's: "I would like it to always display even if I don't open the app") The song sent straight to
 *  Discord, without the Discord app: signed in to once, on Discord's own page, with the short code shown here (the
 *  password never passes through the app). Only if you want it: not signed in, it goes through the Discord app as ever.
 *
 *  What is shown lives in a "headless session" at Discord: made by the first song, changed by the next ones, gone by
 *  itself 20 minutes after it was last renewed, and taken away on a pause. Discord doesn't publish how this works (its
 *  own Social SDK uses it), so anything it says no to is [Said.Away]: the Discord app's way is used then.
 *
 *  The permission is the smallest that Discord lets do this; its page also names the friends list, which is never read. */
class DiscordWebClient(private val file: File, private val ask: (Ask) -> Answer = ::overTheWeb, private val now: () -> Long = System::currentTimeMillis) {
    /** A request, and what came back (code 0: Discord couldn't be reached). */
    class Ask(val url: String, val token: String = "", val form: List<Pair<String, String>>? = null, val json: JsonObject? = null)
    class Answer(val code: Int, val body: JsonObject = JsonObject(emptyMap()))

    @Serializable
    data class Saved(val app: String = "", val name: String = "", val user: String = "", val access: String = "", val refresh: String = "",
                     val until: Long = 0, val session: String = "")

    /** The code to type on Discord's page. */
    data class Code(val device: String, val user: String, val page: String, val every: Long, val until: Long)

    /** What became of a song sent (or taken away). */
    sealed interface Said {
        /** Shown; the kind Discord keeps it as, when it says. */
        data class Shown(val type: Int?) : Said
        /** Not now: again after so long. */
        data class Wait(val ms: Long, val why: String) : Said
        /** It didn't like the activity itself (a kind, a newer field). */
        data class Refused(val why: String) : Said
        /** This way doesn't work now (signed out, or closed by Discord). */
        data class Away(val why: String) : Said
    }

    /** One look at whether the code was approved. */
    sealed interface Look { data object Yes : Look; data class Later(val every: Long) : Look; data class No(val why: String) : Look }

    @Volatile var saved: Saved = readText(file)?.let { runCatching { JSON.decodeFromString(Saved.serializer(), it) }.getOrNull() } ?: Saved()
        private set
    val signedIn: Boolean get() = saved.refresh.isNotEmpty()
    /** Something of ours may still be shown there (the app was closed with a song on). */
    val showing: Boolean get() = saved.session.isNotEmpty()
    private val lock = Any()
    private var missed = 0

    private fun keep(s: Saved) { saved = s; runCatching { if (s == Saved()) file.delete() else writeAtomic(file, JSON.encodeToString(Saved.serializer(), s)) } }

    // ---- signing in ----

    /** A code to approve on Discord's page; why there is none is thrown. */
    fun code(app: String): Code {
        val a = ask(Ask("$API/oauth2/device/authorize", form = listOf("client_id" to app, "scope" to SCOPE)))
        val device = a.body["device_code"].str; val user = a.body["user_code"].str
        if (a.code != 200 || device == null || user == null) throw IllegalStateException(problem(a))
        return Code(device, user, page(a.body), (a.body["interval"].long ?: 5L).coerceIn(2, 60) * 1000,
            now() + (a.body["expires_in"].long ?: 300L).coerceAtLeast(30) * 1000)
    }

    private fun page(b: JsonObject): String = listOf(b["verification_uri_complete"].str, b["verification_uri"].str)
        .firstOrNull { ours(it) } ?: "https://discord.com/activate"
    /** (only ever a page of Discord's is opened) */
    private fun ours(u: String?) = u != null && Regex("https://([a-z0-9-]+\\.)*discord\\.com(/.*)?").matches(u)

    fun look(app: String, c: Code): Look {
        if (now() >= c.until) return Look.No("The code ran out. Ask for a new one")
        val a = ask(Ask("$API/oauth2/token", form = listOf("client_id" to app, "grant_type" to "urn:ietf:params:oauth:grant-type:device_code", "device_code" to c.device)))
        if (a.code == 200) {
            val s = tokens(Saved(app = app), a.body) ?: return Look.No("Discord's answer had no sign-in in it. Try again")
            val me = runCatching { ask(Ask("$API/oauth2/@me", token = s.access)) }.getOrNull()?.takeIf { it.code == 200 }?.body
            synchronized(lock) {
                missed = 0
                keep(s.copy(name = me?.path("application", "name").str ?: "", user = me?.path("user", "global_name").str ?: me?.path("user", "username").str ?: ""))
            }
            return Look.Yes
        }
        return when (a.body["error"].str) {
            "authorization_pending" -> Look.Later(c.every)
            "slow_down" -> Look.Later(c.every + 5000)
            "expired_token" -> Look.No("The code ran out. Ask for a new one")
            "access_denied" -> Look.No("You said no on Discord's page. Nothing has changed")
            else -> if (a.code == 0 || a.code == 429 || a.code >= 500) Look.Later(c.every + 5000) else Look.No(problem(a))
        }
    }

    /** What went wrong, in words; an application not set up for signing in says what to do. */
    private fun problem(a: Answer): String {
        val e = a.body["error"].str
        return when {
            a.code == 0 -> "Discord can't be reached: check the internet connection"
            a.code == 429 -> "Discord asks to wait a little. Try again in a few minutes"
            e == "invalid_client" || e == "unauthorized_client" -> NOT_SET_UP
            e == "invalid_scope" -> "Discord doesn't let this application show songs yet: its Social SDK has to be turned on, on Discord's developer site"
            else -> "Discord said no (${a.code}${(a.body["error_description"].str ?: e ?: a.body["message"].str)?.let { ": ${it.take(90)}" } ?: ""})"
        }
    }

    private fun tokens(s: Saved, b: JsonObject): Saved? {
        val access = b["access_token"].str?.ifEmpty { null } ?: return null
        val refresh = b["refresh_token"].str?.ifEmpty { null } ?: s.refresh.ifEmpty { return null }
        return s.copy(access = access, refresh = refresh, until = now() + (b["expires_in"].long ?: 604_800L) * 1000)
    }

    /** The sign-in's key, renewed when it's old (they last a week). Or why there is none. */
    private fun key(): Pair<String?, Said?> {
        val s = saved
        if (s.refresh.isEmpty()) return null to Said.Away("not signed in")
        if (s.access.isNotEmpty() && now() + 60_000 < s.until) return s.access to null
        val a = ask(Ask("$API/oauth2/token", form = listOf("client_id" to s.app, "grant_type" to "refresh_token", "refresh_token" to s.refresh)))
        if (a.code == 200) tokens(s, a.body)?.let { keep(it); return it.access to null }
        if (a.body["error"].str == "invalid_grant") { keep(Saved()); return null to Said.Away(ENDED) }
        return null to (later(a) ?: Said.Away(problem(a)))
    }

    /** Signed out: what is shown is taken away, and Discord is told to forget the sign-in. */
    fun signOut() = synchronized(lock) {
        val s = saved
        keep(Saved())
        if (s.session.isNotEmpty() && s.access.isNotEmpty()) runCatching { ask(Ask("$SESSIONS/delete", s.access, json = buildJsonObject { put("token", s.session) })) }
        if (s.refresh.isNotEmpty()) runCatching { ask(Ask("$API/oauth2/token/revoke", form = listOf("client_id" to s.app, "token" to s.refresh, "token_type_hint" to "refresh_token"))) }
        Unit
    }

    // ---- the song ----

    /** Shows this (as the Discord app is told it: [forWeb] puts it the way it goes here). */
    fun show(activity: JsonObject, platform: String): Said = synchronized(lock) {
        fun send(fresh: Boolean): Pair<Answer?, Said?> {
            val (k, no) = key(); if (k == null) return null to no
            return ask(Ask(SESSIONS, k, json = buildJsonObject {
                put("activities", buildJsonArray { add(forWeb(activity, saved.app, saved.name, platform)) })
                if (!fresh && saved.session.isNotEmpty()) put("token", saved.session)
            })) to null
        }
        var (a, no) = send(false)
        // (the key was taken back: a new one, once)
        if (a?.code == 401) { keep(saved.copy(access = "", until = 0)); send(false).let { a = it.first; no = it.second } }
        // (the session may have run out meanwhile: a new one, once)
        if (a != null && (a!!.code == 400 || a!!.code == 404) && saved.session.isNotEmpty()) { keep(saved.copy(session = "")); send(true).let { a = it.first; no = it.second } }
        val r = a ?: return no ?: Said.Away("not signed in")
        later(r)?.let { return it }
        missed = 0
        if (r.code == 200) {
            val session = r.body["token"].str ?: ""
            if (session.isNotEmpty() && session != saved.session) keep(saved.copy(session = session))
            if (session.isEmpty()) return Said.Away("Discord's answer had no session in it")
            return Said.Shown((r.body["activities"] as? JsonArray)?.firstOrNull()?.get("type").long?.toInt())
        }
        if (r.code == 400) return Said.Refused(r.body.toString().take(300))
        return Said.Away("Discord said no (${r.code}${r.body["message"].str?.let { ": ${it.take(90)}" } ?: ""})")
    }

    /** Takes away what is shown (a pause, the switch turned off). */
    fun clear(): Said = synchronized(lock) {
        if (saved.session.isEmpty()) return Said.Shown(null)
        val (k, no) = key(); if (k == null) return no ?: Said.Away("not signed in")
        var a = ask(Ask("$SESSIONS/delete", k, json = buildJsonObject { put("token", saved.session) }))
        if (a.code == 401) {
            keep(saved.copy(access = "", until = 0))
            val (k2, no2) = key(); if (k2 == null) return no2 ?: Said.Away("not signed in")
            a = ask(Ask("$SESSIONS/delete", k2, json = buildJsonObject { put("token", saved.session) }))
        }
        later(a)?.let { return it }
        missed = 0
        keep(saved.copy(session = ""))   // (gone, or never to be: it runs out by itself)
        return Said.Shown(null)
    }

    /** An answer that only means "not yet": no internet, too many at once, Discord down, or not ready for this application. */
    private fun later(a: Answer): Said.Wait? = when {
        a.code == 202 -> Said.Wait((a.body["retry_after"].dbl ?: 4000.0).toLong().coerceIn(1000, 60_000), "Discord is getting ready")
        a.code == 429 -> Said.Wait(((a.body["retry_after"].dbl ?: 5.0) * 1000).toLong().coerceIn(1000, 10 * 60_000), "Discord asks to wait a little")
        a.code == 0 || a.code >= 500 -> Said.Wait((15_000L shl missed.coerceAtMost(3)).also { missed++ },
            if (a.code == 0) "Discord can't be reached: it shows again once there is internet" else "Discord isn't answering: trying again by itself")
        else -> null
    }

    companion object {
        const val FILE = "discord-sign-in.json"
        const val API = "https://discord.com/api/v10"
        const val SESSIONS = "$API/users/@me/headless-sessions"
        const val SCOPE = "openid sdk.social_layer_presence"
        /** Sent again this often while nothing changes: Discord lets go of it after 20 minutes. */
        const val RENEW_MS = 9 * 60_000L
        /** After Discord closed this way to us: the Discord app's way for so long, then tried again. */
        const val REST_MS = 60 * 60_000L
        const val ENDED = "Discord ended the sign-in: sign in again to have it always show"
        const val NOT_SET_UP = "Discord doesn't allow signing in to this application yet: Public Client has to be turned on for it, on Discord's developer site"
        const val NAME = "Radon Player"

        /** The activity as this way takes it: with whose it is, the name shown and the kind of device, and the times as text. */
        fun forWeb(a: JsonObject, app: String, name: String, platform: String): JsonObject = buildJsonObject {
            put("application_id", app); put("name", name.ifEmpty { NAME }); put("platform", platform)
            for ((k, v) in a) if (k != "timestamps") put(k, v)
            (a["timestamps"] as? JsonObject)?.let { t -> putJsonObject("timestamps") { for ((k, v) in t) put(k, JsonPrimitive((v as? JsonPrimitive)?.content ?: "")) } }
        }

        fun overTheWeb(q: Ask): Answer = try {
            val body: RequestBody = q.form?.let { form(*it.toTypedArray()) } ?: jsonBody(q.json ?: JsonObject(emptyMap()))
            val req = Request.Builder().url(q.url).header("User-Agent", "RadonPlayer (https://github.com/Radon999/radon-player, 1.0)").apply {
                if (q.token.isNotEmpty()) header("Authorization", "Bearer ${q.token}")
                if (q.form != null || q.json != null) post(body)
            }.build()
            HTTP.newCall(req).execute().use { r ->
                val text = r.body?.string() ?: ""
                Answer(r.code, runCatching { JSON.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: JsonObject(emptyMap()))
            }
        } catch (_: java.io.IOException) { Answer(0) }
    }
}
