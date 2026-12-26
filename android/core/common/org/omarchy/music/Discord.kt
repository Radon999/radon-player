package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Discord said no to what was sent (not a lost connection). */
class DiscordRefused(msg: String) : Exception(msg)

/** What you're playing on your Discord profile, as Spotify does ("Listening to …"), through the Discord app on this
 *  device (nothing goes anywhere else, and no sign-in passes through here): on the PC its Rich Presence socket, as the
 *  Python app does; on the phone the Rich Presence service the Discord app has for other apps ([DiscordLink] is each
 *  device's way to it; what is said is the same). Paused or stopped, it's cleared. With Discord closed it looks for
 *  it again every so often, and it finds Discord again after a restart.
 *  The name Discord shows ("Listening to VarMusic") is the name of the Discord application whose ID is used: it's set
 *  on Discord's developer portal, not here, so the ID is a setting ([setAppId]). */
object Discord {
    val supported = true
    /** The app's built-in Discord application, "Radon Player" (public; an application ID is no secret). */
    const val DEFAULT_APP_ID = "1566634240345383148"
    private const val APP_ID_KEY = "discord_app_id"
    private const val ICON = "https://raw.githubusercontent.com/Radon999/radon-player/radon-player/docs/icon.png"
    /** The website: where a click on the app's little icon in the activity goes (5.3.20). */
    private const val SITE = ShareLink.URL
    private const val DOWNLOAD = "https://github.com/Radon999/radon-player/releases/latest"
    private var onNow by mutableStateOf(false)
    val on: Boolean get() = onNow
    /** For Settings: "" (not tried yet), "on", or why not. */
    var status by mutableStateOf("")
        private set

    private var sent: JsonObject? = null
    @Volatile private var sentKey = ""
    @Volatile private var redo = false          // reconnect (the application ID changed)
    @Volatile private var plain = false         // Discord refused the full activity: send the basic one
    private var logged = ""                     // the last problem written to Settings › Problems (once each)

    private var idNow by mutableStateOf("")
    /** The Discord application ID in use: yours (Settings) or the built-in one. */
    val appId: String get() = idNow.ifEmpty { DEFAULT_APP_ID }
    /** Whether it's one of your own (not the built-in one). */
    val ownAppId: Boolean get() = idNow.isNotEmpty()

    /** How it shows on Discord (Settings): "top" Competing in (on top of everything, games and Go Live too), "game"
     *  Playing (one Playing shows at a time: the latest), "listen" Listening to (the Spotify look; games go over it).
     *  Discord sorts the activities others see by kind (Competing, Streaming, Playing, then the rest), not the app.
     *  Listening to is the one at first: it's what showed before 5.2.3, and 5.2.3's Competing at first left some
     *  Discords showing nothing. A kind Discord won't take (it refuses it, or keeps another kind) falls back to
     *  Listening to by itself ([fellBack]), and Settings says so. */
    private var kindNow by mutableStateOf(LISTEN)
    val kind: String get() = kindNow
    const val TOP = "top"
    const val GAME = "game"
    const val LISTEN = "listen"
    /** (8.4.46, the owner's) Listening to, but Always on top while a game is running (the PC: [DiscordLink.gameOn]). */
    const val AUTO = "auto"
    private val KINDS = setOf(TOP, GAME, LISTEN, AUTO)
    private const val KIND_KEY = "discord_kind"

    private var started = false
    fun init() {
        if (started) return
        started = true
        onNow = Prefs.on("discord", DiscordLink.DEFAULT_ON)
        idNow = Prefs.text(APP_ID_KEY).trim()
        kindNow = Prefs.text(KIND_KEY, LISTEN).takeIf { it in KINDS } ?: LISTEN
        thread = Thread({ run() }, "discord").apply { isDaemon = true; start() }
    }
    private var thread: Thread? = null

    /** (turned on: looked at now, not at the thread's next look) */
    fun setOn(v: Boolean) { onNow = v; Prefs.set("discord", v); status = ""; runCatching { thread?.interrupt() } }

    /** (8.4.46, the owner's: "a refresh button for Discord… that would do something similar to what restarting the
     *  phone did") The song sent again at once, with the kind and the full activity tried again. The connection is
     *  kept (a second one to the phone's Discord app may be taken and not shown): only one that's down is made anew. */
    fun refresh() {
        if (!DiscordLink.isOpen || status != "on") redo = true
        plain = false; fellBackNow = false; sentKey = ""; logged = ""
        runCatching { thread?.interrupt() }
    }

    fun setKind(v: String) { if (v in KINDS) { kindNow = v; Prefs.setText(KIND_KEY, v); fellBackNow = false } }

    /** Discord wouldn't show the kind picked (it refused it, or kept another kind), so it shows as Listening to, the one
     *  every Discord takes; tried again when the kind, the application or the connection changes. */
    private var fellBackNow by mutableStateOf(false)
    val fellBack: Boolean get() = fellBackNow
    /** The kind sent: the one picked, or Listening to after a fall back. */
    private val shownKind: String get() = if (fellBackNow) LISTEN
        else if (kindNow == AUTO) (if (runCatching { DiscordLink.gameOn() }.getOrDefault(false)) TOP else LISTEN).also { autoTop = it == TOP }
        else kindNow
    /** With Auto: whether a game was running at the last look, so the music shows on top (Settings says so). */
    private var autoTop by mutableStateOf(false)
    val autoOnTop: Boolean get() = kindNow == AUTO && autoTop

    /** Whether Discord took the activity's kind: its answer to SET_ACTIVITY gives back the activity it keeps, with its
     *  type; another type there (or none kept at all) means it won't show as sent. An answer without the activity
     *  can't tell, and counts as taken. */
    fun kindTaken(sentType: Int, answer: JsonObject): Boolean {
        val data = answer["data"] as? JsonObject ?: return true
        if (data.isEmpty()) return true
        val back = (data["type"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: return true
        return back == sentType
    }

    /** Discord's activity type for a kind: 5 Competing, 0 Playing, 2 Listening. */
    fun typeOf(kind: String) = when (kind) { GAME -> 0; LISTEN -> 2; else -> 5 }

    /** The song's line: "DJ · " first when the DJ is playing it, its title, its artist, then your plays of it, with
     *  dashes between ("DJ · Halo - Beyoncé - 12 plays"); cut to Discord's 128 characters from the title's end (then the
     *  artist's) so the plays always show. No plays yet, or no artist known: that part is left out. */
    fun details(title: String, plays: Int, artist: String = "", dj: Boolean = false, repeatOne: Boolean = false): String {
        // (8.4.45, the owner's: "make it to where it shows if you have a song on repeat 1") "On repeat · " after the DJ's
        val head = (if (dj) "DJ · " else "") + (if (repeatOne) "On repeat · " else "")
        val tail = if (plays <= 0) "" else " - %,d play%s".format(plays, if (plays != 1) "s" else "")
        val room = (128 - head.length - tail.length).coerceAtLeast(0)
        val a = artist.trim()
        // (the artist gets at most half the room, the title what is left of it)
        val by = if (a.isEmpty()) "" else " - " + a.take((room / 2 - 3).coerceAtLeast(0)).trimEnd()
        return head + title.trim().take(room - by.length).trimEnd() + by + tail
    }

    /** The playing song's plays (yours here and the stats', as Most played counts them), looked up again at most every
     *  half minute or when the song changes: song id to (count, when). */
    private var playsOf: Triple<String, Int, Long> = Triple("", 0, 0)
    private fun plays(t: Track): Int {
        val now = System.currentTimeMillis()
        if (playsOf.first != t.id || now - playsOf.third > 30_000)
            playsOf = Triple(t.id, runCatching { PlaySorts.counts()[PlaysApart.playKey(t)] ?: 0 }.getOrDefault(0), now)
        return playsOf.second
    }

    /** Use the Discord application with this ID ("" for the built-in one): Discord shows its name. False if it isn't
     *  one (an application ID is a number of 17 to 20 digits). */
    fun setAppId(v: String): Boolean {
        val id = v.trim()
        if (id.isNotEmpty() && !Regex("\\d{17,20}").matches(id)) return false
        idNow = id; Prefs.setText(APP_ID_KEY, id)
        redo = true; plain = false; status = ""; fellBackNow = false
        return true
    }

    private fun close() { DiscordLink.close(); sent = null; sentKey = "" }

    private fun text(v: String?) = (v ?: "").trim().take(128).padEnd(2, '⠀')

    /** The song's page on its service, for the button. */
    private fun page(t: Track): Pair<String, String>? = when {
        t.source == "ytm" -> "YouTube Music" to "https://music.youtube.com/watch?v=${t.id}"
        t.source == "tidal" && t.tidal != null -> "Tidal" to "https://tidal.com/browse/track/${t.tidal}"
        t.source == "apple" && t.apple != null -> "Apple Music" to "https://music.apple.com/song/${t.apple}"
        t.source == "spotify" && t.spotify != null -> "Spotify" to "https://open.spotify.com/track/${t.spotify}"
        else -> null
    }

    /** What to show now (null: nothing), and a key that changes only when it should be sent again. basic: only what
     *  every Discord takes (no buttons, links or the newer fields), for when it refused the full one. */
    private fun wanted(basic: Boolean, unlessKey: String? = null): Pair<JsonObject?, String> {
        val t = Music.current()
        if (!on || t == null || Music.paused) return null to ""
        val start = System.currentTimeMillis() - (Music.position * 1000).toLong()
        // (8.4.57, the owner's: the app used a lot of battery) asked every look, the whole of what Discord is shown was
        // put together to tell whether anything had changed. The few things that tell it are looked at first now, and
        // the rest is only made when one of them did ([unlessKey]: what was last sent; SAME is given back then).
        if (unlessKey != null) {
            val n = plays(t)
            val k = keyOf(t, start, coverUrl(t) ?: ICON, n)
            if (k == unlessKey) return SAME to k
        }
        val dur = Music.duration.takeIf { it > 0 } ?: t.duration
        val p = page(t)
        // The song's cover (Discord shows only pictures on the web: a file of yours gets its cover's address looked
        // up once, as Most played does), the app's icon until it's found; the icon stays small in the corner
        val cover = coverUrl(t) ?: ICON
        // (a song the DJ put on, while the DJ is on)
        val dj = runCatching { Music.shownDj().on && t.dj > 0 }.getOrDefault(false)
        val one = runCatching { Music.repeat == "one" }.getOrDefault(false)
        val act = buildJsonObject {
            put("type", typeOf(shownKind))
            // What the one line in Discord's lists says (Direct Messages, Friends, a server's members): 2 is the details
            // line, the song with its plays (5.3.19). It was 0, the application's name, which those lists showed as "Game".
            if (!basic) put("status_display_type", 2)
            put("details", text(details(t.title, plays(t), t.artist, dj, one))); put("state", text(t.artist))
            putJsonObject("timestamps") {
                put("start", start)
                if (dur > 0) put("end", start + (dur * 1000).toLong().coerceAtLeast(1000))
            }
            putJsonObject("assets") {
                put("large_image", cover)
                if (t.album.isNotEmpty()) put("large_text", text(t.album))
                if (!basic) {
                    put("small_image", ICON); put("small_text", "Radon Player"); put("small_url", SITE)
                    // (no cover yet: the big picture is the app's icon too, and goes there as well)
                    if (cover == ICON) put("large_url", SITE)
                }
            }
            if (!basic) {
                p?.let { if (it.second.length <= 256) put("details_url", it.second) }
                put("buttons", buildJsonArray {
                    p?.let { if (it.second.length <= 512) add(buildJsonObject { put("label", "Play on ${it.first}"); put("url", it.second) }) }
                    add(buildJsonObject { put("label", "Get Radon Player"); put("url", DOWNLOAD) })
                })
            }
        }
        // The bar a few seconds off isn't worth an update; a cover found, a play counted or another kind is
        return act to keyOf(t, start, cover, playsOf.second)
    }
    /** Changes only when what's shown should be sent again. */
    private fun keyOf(t: Track, start: Long, cover: String, plays: Int): String {
        val dj = runCatching { Music.shownDj().on && t.dj > 0 }.getOrDefault(false)
        val one = runCatching { Music.repeat == "one" }.getOrDefault(false)
        return "${t.id}|${start / 3000}|$cover|$shownKind|$plays|$dj|$one"
    }
    /** "Nothing changed": stands for what was sent last. */
    private val SAME = buildJsonObject { }

    /** A picture's address Discord takes: on the web, 256 characters at most (a longer one makes it refuse the whole activity). */
    private fun usable(u: String?) = u?.takeIf { it.startsWith("https://") && it.length <= 256 }

    /** Covers looked up for songs without a web picture (your files): song -> address ("" while looking, or none). */
    private val covers = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** The song's cover as an address Discord can show, or null (not known yet: looked up in the background, and the
     *  activity is sent again once it's found). Streamed songs have theirs; your files' covers are found online
     *  (their service, Deezer, Last.fm, iTunes), once, and kept (SongCovers). */
    private fun coverUrl(t: Track): String? {
        usable(t.thumb)?.let { return it }
        usable(runCatching { sizedThumb(t.thumb, 640) }.getOrNull())?.let { return it }
        val k = norm(t.artist) + "|" + norm(t.title)
        covers[k]?.let { return usable(it) }
        usable(runCatching { SongCovers.known(t.title, t.artist) }.getOrNull())?.let { covers[k] = it; return it }
        covers[k] = ""
        Thread({
            val u = runCatching { SongCovers.look(t.copy(source = if (t.isFile) "lastfm" else t.source)) }.getOrDefault("")
            covers[k] = usable(u).orEmpty()
        }, "discord-cover").apply { isDaemon = true }.start()
        return null
    }

    /** A problem written to Settings › Problems (Crashes), once each, so it can be seen and sent; Discord simply not
     *  being open isn't one. */
    private fun log(e: Exception) {
        val msg = e.message ?: e.javaClass.simpleName
        if (msg == "Discord isn't open" || msg in DiscordLink.QUIET || msg == logged) return
        logged = msg
        logWarn("Discord Rich Presence (application $appId)", e)
    }

    /** Sends the activity (null: clears it); Discord's answer back (the activity as it keeps it). */
    private fun setActivity(want: JsonObject?): JsonObject {
        return DiscordLink.command(buildJsonObject {
            put("cmd", "SET_ACTIVITY"); put("nonce", java.util.UUID.randomUUID().toString())
            putJsonObject("args") { put("pid", DiscordLink.pid()); want?.let { put("activity", it) } }
        })
    }

    /** Shows as Listening to from now on (see [fellBack]; Settings › Discord says so). */
    private fun fallBack(why: String) {
        logWarn("Discord didn't show “${kindNow}” ($why): showing as Listening to instead")
        fellBackNow = true
    }

    private fun run() {
        var last = 0L
        // (8.4.46) The connection is kept once made, on the phone too: with nothing to show the song is cleared on it, and
        // it's made anew only when it's lost (a second connection to the phone's Discord app may be taken and not shown)
        while (true) {
            // (the phone looks less often while there is nothing to show: nothing to do, and a battery to keep)
            try {
                // (8.4.57, the owner's: "check every 5 seconds instead of 1.5") while playing it looked every 1.5 seconds; a new
                // song, a pause or a seek shows on Discord up to five seconds later now
                Thread.sleep(when { on && !runCatching { Music.paused }.getOrDefault(true) -> 5000; on -> maxOf(DiscordLink.IDLE_MS, 5000L); else -> 5 * 60_000L })   // (off: asleep; turning it on wakes this at once)
            } catch (_: InterruptedException) {}   // the switch was turned: now
            if (redo) { redo = false; close() }   // a new application ID: a new handshake
            var (want, key) = runCatching { wanted(plain, unlessKey = sentKey) }.getOrElse { null to "" }
            // Sent again every half minute while playing even if nothing changed: a Discord that restarted (or a lost
            // connection) is found and shown the song again, not only at the next song
            val stale = want != null && System.currentTimeMillis() - last > 30_000
            if (key == sentKey && !stale) continue
            if (System.currentTimeMillis() - last < 4000) continue   // Discord takes 5 updates in 20 s
            if (want === SAME) want = runCatching { wanted(plain).first }.getOrNull() ?: continue   // (the half minute's sending again: made now)
            last = System.currentTimeMillis()
            try {
                if (!DiscordLink.isOpen) { if (want == null) { sentKey = key; continue }; DiscordLink.open(appId) }
                val type = typeOf(shownKind)
                try {
                    val answer = setActivity(want)
                    // Taken, but kept as another kind (or dropped): Listening to, at once
                    if (want != null && shownKind != LISTEN && !kindTaken(type, answer)) {
                        fallBack("it kept another kind"); setActivity(wanted(plain).first)
                    }
                } catch (e: DiscordRefused) {
                    if (want == null) throw e
                    if (shownKind != LISTEN) {
                        // Refused this kind: Listening to (what every Discord takes), then the basic one if need be
                        fallBack(e.message ?: "refused")
                        try { setActivity(wanted(plain).first) } catch (e2: DiscordRefused) {
                            if (plain) throw e2
                            log(e2); plain = true; setActivity(wanted(true).first)
                        }
                    } else {
                        if (plain) throw e
                        // Refused the full one (a newer field, a button, a picture): the basic one, from now on
                        log(e); plain = true
                        setActivity(wanted(true).first)
                    }
                }
                sent = want; sentKey = key; status = "on"
            } catch (e: Exception) {
                close()
                status = (e.message ?: "Discord isn't open").take(80)
                log(e)
                try { Thread.sleep(if (e is DiscordRefused) 60_000 else 15_000) } catch (_: InterruptedException) {}
            }
        }
    }
}
