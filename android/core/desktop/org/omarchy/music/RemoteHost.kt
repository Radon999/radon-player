package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.SecureRandom
import javax.jmdns.JmDNS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Phone remote (Settings › Play on, on the PC): the server the phone app talks to, as the Python app's. Pairing swaps
 *  the code the PC shows for a token the phone keeps; every other request carries it. Commands run on the screen's
 *  thread through the same Music the PC's own buttons use. */
object RemoteHost {
    const val PORT = 8897
    private const val SERVICE = "_omarchy-music._tcp.local."
    private const val PHONE_SHARE_PORT = 8899   // where the phone serves its own songs while it is the remote

    val supported = true
    var running by mutableStateOf(false)
        private set
    var code by mutableStateOf("")
        private set
    /** The phones paired: token → name. */
    var phones by mutableStateOf(mapOf<String, String>())
        private set
    private var misses = 0
    private var restUntil = 0L
    private var server: HttpServer? = null
    private var mdns: JmDNS? = null
    private lateinit var file: File

    fun init(ctx: Ctx) {
        file = File(ctx.filesDir, "remote-tokens.json")
        phones = runCatching { (JSON.parseToJsonElement(file.readText()) as JsonObject).mapValues { it.value.str ?: "Phone" } }.getOrDefault(emptyMap())
        Sync.load(ctx)
        if (Prefs.on("phone_remote")) runCatching { start() }
    }

    private fun saveTokens() = writeAtomic(file, JsonObject(phones.mapValues { JsonPrimitive(it.value) }).toString())

    private fun newCode() { code = "%06d".format(SecureRandom().nextInt(1_000_000)); misses = 0 }

    fun setOn(on: Boolean) {
        val ok = runCatching { if (on) start() else stop() }
            .onFailure { Music.toast("Couldn't ${if (on) "start" else "stop"} the phone remote: ${it.message ?: it.javaClass.simpleName}") }.isSuccess
        Prefs.set("phone_remote", on && ok && running)
    }

    fun forget(token: String) { phones = phones - token; saveTokens() }

    /** This PC's addresses the phone can pair with (Settings shows them): its home network's, then Tailscale's. */
    fun addresses(): List<PairAddressRules.Address> = runCatching {
        PairAddressRules.pick(java.net.NetworkInterface.getNetworkInterfaces().toList()
            .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
            .flatMap { n -> n.inetAddresses.toList().filterIsInstance<java.net.Inet4Address>().map { n.name to it.hostAddress } })
    }.getOrDefault(emptyList())

    private fun start() {
        if (server != null) return
        newCode()
        val s = runCatching { HttpServer.create(InetSocketAddress("0.0.0.0", PORT), 16) }.getOrElse {
            Music.toast("Couldn't start the phone remote: ${it.message}"); return
        }
        s.createContext("/") { ex -> runCatching { handle(ex) }.onFailure { runCatching { answer(ex, 500, err(it.message ?: "error")) } } }
        // (8.4.16) room for a sync, its check-ins and the remote's own requests at once: with 4, a few requests waiting on
        // a busy window (Now playing's) could hold them all, and the phone's sync check-ins went unanswered
        s.executor = java.util.concurrent.Executors.newFixedThreadPool(16) { r -> Thread(r, "remote").apply { isDaemon = true } }
        s.start()
        server = s; running = true
        Thread({ announce() }, "remote-mdns").apply { isDaemon = true }.start()
    }

    private fun stop() {
        server?.stop(0); server = null; running = false
        runCatching { mdns?.unregisterAllServices(); mdns?.close() }; mdns = null
    }

    /** Tell the network, so the phone finds the PC without typing its address. */
    private fun announce() = runCatching {
        val addr = lanAddress() ?: return@runCatching
        val m = JmDNS.create(addr)
        m.registerService(javax.jmdns.ServiceInfo.create(SERVICE, "Radon Player on $deviceName", PORT, ""))
        mdns = m
    }

    private fun lanAddress(): InetAddress? = runCatching {
        java.net.DatagramSocket().use { it.connect(InetAddress.getByName("192.168.0.1"), 9); it.localAddress }
    }.getOrNull()?.takeIf { !it.isAnyLocalAddress } ?: runCatching { InetAddress.getLocalHost() }.getOrNull()

    private fun err(m: String) = buildJsonObject { put("error", m.take(200)) }

    private fun answer(ex: HttpExchange, code: Int, body: Any, type: String = "application/json") {
        val data = when (body) { is ByteArray -> body; else -> body.toString().toByteArray() }
        ex.responseHeaders.add("Content-Type", type)
        ex.sendResponseHeaders(code, data.size.toLong())
        ex.responseBody.use { it.write(data) }
    }

    /** The paired phone's token the request carries, or null. */
    private fun tokenOf(ex: HttpExchange): String? {
        val auth = ex.requestHeaders.getFirst("Authorization") ?: ""
        val tok = if (auth.startsWith("Bearer ")) auth.substring(7) else ""
        return tok.takeIf { it.isNotEmpty() && it in phones }
    }

    private fun phone(ex: HttpExchange): Boolean = tokenOf(ex) != null

    @Volatile private var levelsAskedAt = 0L
    private var holding = false
    /** The spectrum on while the phone asks for /levels, let go 4 seconds after it stops. */
    private fun holdSpectrum() {
        levelsAskedAt = System.currentTimeMillis()
        synchronized(this) {
            if (holding) return
            holding = true
            PcSpectrum.use()
        }
        Thread({
            while (System.currentTimeMillis() - levelsAskedAt < 4000) Thread.sleep(1000)
            synchronized(this) { holding = false; PcSpectrum.done() }
        }, "phone-levels").apply { isDaemon = true }.start()
    }

    /** On the screen's thread, waiting for the answer. */
    private fun <T> onUi(run: () -> T): T = runBlocking { withContext(Dispatchers.Main) { run() } }

    internal fun handle(ex: HttpExchange) {
        val path = ex.requestURI.path
        tokenOf(ex)?.let { Sync.heard(it) }   // (8.4.15) the phone heard from: a sync says it has the phone only while it is
        val q = (ex.requestURI.rawQuery ?: "").split('&').filter { '=' in it }
            .associate { URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        if (ex.requestMethod == "GET") {
            if (path == "/hello") return answer(ex, 200, buildJsonObject { put("app", "omarchy-music"); put("version", appVersion) })
            if (!phone(ex)) return answer(ex, 401, err("pair this phone first"))
            return when (path) {
                "/status" -> answer(ex, 200, onUi { status(q["qv"]) })
                // (9.2.12) a song of this PC's queue: its lyrics as they're shown here (its file is here, not on the phone)
                "/lyrics" -> onUi { Music.queue.firstOrNull { it.id == q["id"] } }?.let { t -> runCatching { Lyrics.get(Music.ctx, t) }.getOrNull() }
                    ?.let { answer(ex, 200, AwayLyrics.said(it)) } ?: answer(ex, 404, err("no lyrics"))
                "/art" -> art(q["id"] ?: "")?.let { answer(ex, 200, it, "image/jpeg") } ?: answer(ex, 404, err("no picture"))
                // Sync now, tapped here; and for Auto playlist sync: that this PC can sync the playlists alone, whether its
                // switch is on (it counts on either device), and when its playlists last changed
                "/sync/wanted" -> answer(ex, 200, buildJsonObject { put("wanted", Sync.wanted()); put("preview", Sync.previewWanted()); put("songsOnly", Sync.songsWanted()); put("playlistsOnly", true)
                    put("covers", TagMatch.covers)   // Sync album covers, as this PC has it (for a Sync now tapped here)
                    put("autoPlaylists", Prefs.on(SyncPlaylists.AUTO_SYNC)); put("playlistsAt", Sync.playlistsAt())
                    put("sent", PlaylistSend.waiting())   // (and playlists sent from here that wait for the phone)
                    put("filesSent", SongCopy.offeredCount())   // (and song files sent from here that wait for the phone: Send to the phone)
                    put("copyWanted", SongCopy.wantedCount())
                    put("deleteWanted", SongDeletes.waiting)   // (and songs to delete on the phone: Other device's songs › Delete from your phone)
                    put("moodExamples", MoodExampleSend.wanted)   // (9.1.2) this PC's mood examples wait for the phone (the Moods tab)
                    put("moodCheck", MoodCheck.wanted)   // (9.1.3) this PC wants the phone's moods checked against its own
                    put("personal", PersonalSend.wanted()) })   // (and a Personalization transfer tapped here: Settings › Personalization)   // (and song files asked of the phone: Other device's songs)
                "/sync/result" -> syncResult(ex, q["made"] ?: "")
                // (8.4.16) Cancel tapped on the phone: this PC stops the sync too (only that phone's, only that one)
                "/sync/cancel" -> answer(ex, 200, buildJsonObject { put("stopped", Sync.cancelFor(tokenOf(ex) ?: "", q["made"] ?: "")) })
                // (8.4.18, the owner's) this PC's Settings › Problems, for the paired phone to show and copy (away from home)
                "/problems" -> answer(ex, 200, buildJsonObject { put("text", Crashes.last) })
                "/playlist/outbox" -> answer(ex, 200, PlaylistSend.handOver())
                // Other device's songs: one of this PC's song files for the phone (only those), how much of a file the
                // phone is sending has come, and the files asked of the phone
                "/song-file" -> SongFiles.serve(ex, q["path"])
                "/song-file/part" -> SongFiles.partState(ex, q)
                "/song-file/wanted" -> answer(ex, 200, SongCopy.wantedText())
                "/song-file/delete/wanted" -> answer(ex, 200, SongDeletes.wantedText())
                "/song-file/offered" -> answer(ex, 200, SongCopy.offeredText())
                // The visualizer's levels for the phone's (its remote): the spectrum runs while the phone asks
                "/levels" -> { holdSpectrum(); answer(ex, 200, JsonArray(
                    PcSpectrum.levels.map { JsonPrimitive((it * 1000).toInt() / 1000f) })) }
                else -> answer(ex, 404, err("no such thing"))
            }
        }
        if (path == "/sync") return sync(ex)
        // Other device's songs: a song file from the phone, streamed in (never read into memory)
        if (path == "/song-file" && ex.requestMethod == "PUT") {
            val tok = tokenOf(ex) ?: return answer(ex, 401, err("pair this phone first"))
            return SongFiles.receive(ex, q, phones[tok] ?: "your phone")
        }
        // Only a paired phone's words are read at length (pairing itself: a code and a name)
        if (path != "/pair" && !phone(ex)) return answer(ex, 401, err("pair this phone first"))
        val raw = ex.requestBody.use { it.readNBytes(if (path == "/pair") 4_000 else 8_000_000) }
        val body = runCatching { JSON.parseToJsonElement(String(raw).ifBlank { "{}" }) as JsonObject }.getOrElse {
            return answer(ex, 400, err("that isn't JSON"))
        }
        if (path == "/pair") {
            val (c, b) = onUi { pair(body["code"].str?.trim() ?: "", body["name"].str ?: "Phone") }
            return answer(ex, c, b)
        }
        if (!phone(ex)) return answer(ex, 401, err("pair this phone first"))
        // Send a playlist: one from the phone put with this PC's; and what the phone did with one sent from here
        if (path == "/playlist/send") return runCatching { PlaylistSend.received(body) }.fold(
            { answer(ex, 200, it) }, { answer(ex, 400, err(it.message ?: "error")) })
        // Personalization transfer: all of it from the phone put in place here, or this PC's given
        if (path == "/personal") return runCatching { onUi { PersonalSend.served(body) } }.fold(
            { answer(ex, 200, it) }, { answer(ex, 400, err(it.message ?: "error")) })
        // (9.1.2) Move examples from phone to PC / from PC to phone (the Moods tab)
        if (path == "/mood-examples") return runCatching { onUi { MoodExampleSend.served(body) } }.fold(
            { answer(ex, 200, it) }, { answer(ex, 400, err(it.message ?: "error")) })
        // (9.1.3) Check phone and PC (the Moods tab): the phone's moods against this PC's
        if (path == "/mood-check") return runCatching { MoodCheck.served(body) }.fold(
            { answer(ex, 200, it) }, { answer(ex, 400, err(it.message ?: "error")) })
        if (path == "/playlist/taken") { PlaylistSend.told(body); return answer(ex, 200, buildJsonObject { put("ok", true) }) }
        if (path == "/song-file/offered/taken") {
            SongCopy.offerTaken((body["refs"] as? JsonArray).orEmpty().mapNotNull { it.str }.toSet())
            return answer(ex, 200, buildJsonObject { put("ok", true) })
        }
        // Other device's songs › Delete: songs of this PC's the phone asks to delete; and what the phone did with those asked of it
        if (path == "/song-file/delete") return runCatching { SongDeletes.served(body) }.fold(
            { answer(ex, 200, it) }, { answer(ex, 400, err(it.message ?: "error")) })
        if (path == "/song-file/delete/told") { SongDeletes.told(body); return answer(ex, 200, buildJsonObject { put("ok", true) }) }
        if (path == "/song-file/drop") { SongFiles.dropped(body); return answer(ex, 200, buildJsonObject { put("ok", true) }) }
        if (path == "/cmd") {
            val phoneAddr = ex.remoteAddress.address.hostAddress
            return runCatching { onUi { command(body, phoneAddr) } }.fold(
                { answer(ex, 200, buildJsonObject { put("ok", true) }) }, { answer(ex, 400, err(it.message ?: "error")) })
        }
        answer(ex, 404, err("no such thing"))
    }

    /** Sync with phone (Sync.kt): the phone's data in (a zip, streamed), merged with this PC's and put in place here;
     *  the result back, streamed as it's written. */
    private fun sync(ex: HttpExchange) {
        val tok = tokenOf(ex) ?: return answer(ex, 401, err("pair this phone first"))
        val write = runCatching { ex.requestBody.use { Sync.serve(tok, phones[tok] ?: "Phone", it) } }
            .getOrElse { Sync.answerNone(); return answer(ex, 409, err("couldn't sync: ${it.message ?: it.javaClass.simpleName}")) }
        // (8.4.15, the owner's: the phone's connection dropped while the PC worked, and the sync was lost) the answer is
        // written into a file first: a phone that lost the connection asks for it (GET /sync/result) and takes it then
        val f = Sync.answerFile(tok)
        if (runCatching { java.io.FileOutputStream(f).use { write(it) } }.isFailure) {
            Sync.answerNone()
            ex.responseHeaders.add("Content-Type", "application/zip")
            ex.sendResponseHeaders(200, 0)
            ex.responseBody.use { write(it) }
            return
        }
        Sync.answerKept(tok)
        sendAnswer(ex, f)
    }

    private fun sendAnswer(ex: HttpExchange, f: File) {
        ex.responseHeaders.add("Content-Type", "application/zip")
        ex.sendResponseHeaders(200, f.length())
        ex.responseBody.use { out -> java.io.FileInputStream(f).use { it.copyTo(out) } }
    }

    /** GET /sync/result?made=…: the answer of a sync whose connection dropped (200), still being worked on (202), or none (404). */
    private fun syncResult(ex: HttpExchange, made: String) {
        val tok = tokenOf(ex) ?: return answer(ex, 401, err("pair this phone first"))
        when (Sync.answerState(tok, made)) {
            200 -> sendAnswer(ex, Sync.answerFile(tok))
            // (8.4.16) and what it's doing: the phone says the same as this PC's line
            202 -> answer(ex, 202, buildJsonObject {
                put("working", true)
                Sync.workingOn()?.let { (step, stepMs, allMs) -> put("step", step); put("stepMs", stepMs); put("workMs", allMs) }
            })
            else -> answer(ex, 404, err("no such sync here"))
        }
    }

    private fun pair(c: String, name: String): Pair<Int, JsonObject> {
        if (System.currentTimeMillis() < restUntil) return 429 to err("too many wrong codes: wait a minute, then use the new code the desktop shows")
        if (code.isEmpty() || c != code) {
            if (++misses >= 5) { newCode(); restUntil = System.currentTimeMillis() + 60_000 }   // guessing: a new code, and a minute's rest
            return 403 to err("that isn't the code the desktop shows")
        }
        val tok = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(24).also { SecureRandom().nextBytes(it) })
        phones = phones + (tok to name.take(60)); saveTokens()
        newCode()   // one code, one phone
        // A Sync now tapped before this phone was paired doesn't start as soon as it is: sync when you tap Sync now
        Sync.cancelAsk()
        Music.toast("Paired with ${name.take(60)}. Nothing syncs until you tap Sync now")
        return 200 to buildJsonObject { put("token", tok); put("name", deviceName) }
    }

    private fun tracksJson(ts: List<Track>) = JSON.encodeToJsonElement(ListSerializer(Track.serializer()), ts.map { it.copy(file = null) })

    private fun status(qv: String?): JsonObject {
        val m = Music
        val t = m.current()
        val version = java.security.MessageDigest.getInstance("SHA-1").digest(m.queue.joinToString("|") { "${it.id}:${it.queued}:${it.handsFree}" }.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16)
        val dj = m.shownDj()
        return buildJsonObject {
            put("index", m.index); put("paused", m.paused); put("position", if (m.paused) m.position else m.livePosition())
            put("duration", m.duration.takeIf { it > 0 } ?: t?.duration ?: 0.0); put("repeat", m.repeat)
            put("liked", t != null && t.id in m.liked); put("radio", false); put("qv", version)
            put("volume", (MpvEngine.level * 100).toInt()); put("muted", MpvEngine.level == 0f)
            put("message", ""); put("quality", if (m.nowFormatOf == t?.id) m.nowFormat else "")
            put("dj", buildJsonObject {
                put("on", dj.on); put("busy", dj.busy); put("kind", dj.kind); put("line", dj.line); put("from", dj.from)
                put("kinds", JsonObject(dj.kinds.mapValues { JsonPrimitive(it.value) }))
            })
            if (qv != version) put("queue", tracksJson(m.queue))
        }
    }

    /** A song's cover: the saved one, else the file's own. */
    private fun art(id: String): ByteArray? {
        if (id.isEmpty() || '/' in id) return null
        Music.lib.items[id]?.art?.let { File(it) }?.takeIf { it.isFile }?.let { return it.readBytes() }
        val t = Music.queue.firstOrNull { it.id == id } ?: return null
        return t.file?.let { embeddedPicture(Music.ctx, it) }
    }

    /** Whether t is a song the phone may send to play here: a service's, or one of that phone's own (streamed from it). */
    private fun fromPhone(t: Track, phone: String): Track? {
        val f = t.file ?: return t
        val u = runCatching { java.net.URI(f) }.getOrNull() ?: return null
        val ok = u.scheme == "http" && u.host == phone && u.port == PHONE_SHARE_PORT && Regex("/song/\\d+").matches(u.path ?: "")
        return if (ok) t else null
    }

    private var muteFrom = 1f

    private fun command(b: JsonObject, phone: String) {
        val m = Music
        val got: List<Track> = (b["tracks"] as? JsonArray)?.let { runCatching { JSON.decodeFromJsonElement(ListSerializer(Track.serializer()), it) }.getOrNull() } ?: emptyList()
        val tracks = got.mapNotNull { fromPhone(it, phone) }
        fun need() { if (tracks.isEmpty()) error("no songs the desktop can play") }
        when (val verb = b["verb"].str) {
            "play" -> if (m.paused) m.togglePause()
            "pause" -> if (!m.paused) m.togglePause()
            "next" -> m.next()
            "prev" -> m.previous()
            "seek" -> m.seek(maxOf(0.0, b["position"].dbl ?: 0.0))
            "repeat" -> m.cycleRepeat()
            "shuffle" -> m.shuffle()
            "like" -> m.toggleLike()
            "play_index" -> m.playIndex(b["index"].long?.toInt() ?: -1)
            // the phone as the remote editing this PC's queue: a song dragged, the queued songs cleared, the last change undone
            "move" -> m.moveInQueue(b["from"].long?.toInt() ?: -1, b["to"].long?.toInt() ?: -1)
            "clear_queued" -> m.clearQueued()
            "undo_queue" -> m.undoQueue()
            "undo_hands_free" -> PlaybackCore.undoHandsFree()
            "unqueue" -> m.unqueueMany((b["indices"] as? JsonArray)?.mapNotNull { it.long?.toInt() } ?: emptyList())
            "play_from" -> { need(); m.playFrom(tracks, (b["index"].long?.toInt() ?: 0).coerceIn(0, tracks.size - 1), b["radio"].bool ?: false) }
            "enqueue" -> { need(); m.enqueue(tracks, if (b["how"].str == "next") "next" else "queue", handsFree = b["hands_free"].bool ?: false) }
            "handoff" -> got.firstOrNull()?.let { t ->   // Continue where you left off: the phone stopped in this song
                val pos = b["position"].dbl ?: 0.0
                if (Prefs.on(Prefs.CONTINUE) && m.paused) m.offers.trySend(Triple("Continue “${t.title}” at ${fmtTime(pos)}, where the phone stopped?", "Play") {
                    val mine = m.fmSong(t.title, t.artist, t.thumb, m.songIndex(), t.album)
                    m.resumeAt = maxOf(0.0, pos - 2)
                    m.playFrom(listOf(mine), 0, false)
                })
            }
            "volume" -> MpvEngine.setLevel(((b["volume"].dbl ?: (MpvEngine.level * 100.0)) / 100).toFloat())
            "mute" -> if (b["muted"].bool == true) { if (MpvEngine.level > 0f) { muteFrom = MpvEngine.level; MpvEngine.setLevel(0f) } }
                else if (MpvEngine.level == 0f) MpvEngine.setLevel(muteFrom)
            "dj" -> when (b["do"].str) {
                "start" -> when {
                    b["from"].str == "all" -> m.djStart(Dj.From("all"))
                    b["tracks"] != null -> { need(); m.djStart(Dj.From("songs", name = (b["name"].str ?: "the phone's songs").take(80), songs = tracks)) }
                    else -> m.djStart()
                }
                "stop" -> m.djStop()
                "switch" -> m.djSwitch()
                "ask" -> b["text"].str?.takeIf { it.isNotBlank() }?.let { m.djSwitch(ask = it.take(200)) }
                else -> error("unknown DJ command ${b["do"].str}")
            }
            else -> error("unknown command $verb")
        }
    }
}
