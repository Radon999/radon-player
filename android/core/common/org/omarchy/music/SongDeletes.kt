package org.omarchy.music

import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/** (9.0.5, the owner's: "I want there to be the option to delete them from the other device") Other device's songs › Delete
 *  from the other device, over the connection Sync uses ([SongDeleteRules] has the rules). From the phone: the PC deletes
 *  them at once (POST /song-file/delete). From the PC, which can't call the phone: kept on a list the phone takes when it
 *  next checks in (as [SongCopy]'s), and says what became of each. Only songs of that device's own music, by where each
 *  file is and what the song is; only when you've said yes. */
object SongDeletes {
    private val askSer = ListSerializer(SongDeleteRules.Ask.serializer())
    private val toldSer = ListSerializer(SongDeleteRules.Told.serializer())
    private val isPc get() = RemoteHost.supported
    private val other get() = SongCopy.other

    /** These songs of the other device's, deleted there. */
    fun ask(tracks: List<Track>, everywhere: Boolean) {
        val asks = tracks.mapNotNull { t -> LibraryMatch.theirsOf(t.id)?.takeIf { !it.file.isNullOrEmpty() }
            ?.let { SongDeleteRules.Ask(it.file!!, it.title, it.artist, t.id, everywhere) } }
        if (asks.isEmpty()) { Music.toast(SongTransferRules.noFile(tracks.size, other)); return }
        if (isPc) {
            synchronized(this) { save(SongDeleteRules.add(list(), asks)) }
            Music.toast(if (!RemoteHost.running) "Turn on Phone remote first (Settings › Remote & sync), so the phone can be asked"
                else SongDeleteRules.asked(asks.size, LibraryMatch.from.ifEmpty { "your phone" }))
        } else send(asks)
    }

    // ---- the phone: asking the PC ----
    private val sending = AtomicBoolean(false)
    private fun send(asks: List<SongDeleteRules.Ask>) {
        if (!Remote.paired) { Music.toast("Pair with the PC first (Settings › Remote & sync)"); return }
        if (SongCopy.busy || !sending.compareAndSet(false, true)) { Music.toast("Songs are going across already: try again once they're done"); return }
        val host = Remote.host; val headers = Remote.headers(); val from = System.currentTimeMillis()
        Music.bg({
            val told = ArrayList<SongDeleteRules.Told>(); var why = ""
            for (some in asks.chunked(10)) {   // (a few at a time: the PC's Recycle Bin takes its time)
                if (SongCopy.cancelledAt > from) break
                Music.scope.launch { SongCopy.note = SongTransferRules.progress("Deleting from $other", told.size, asks.size, null) }
                val r = runCatching { http("http://$host/song-file/delete", headers, jsonBody(buildJsonObject { put("songs", JSON.encodeToJsonElement(askSer, some)) })) }
                    .mapCatching { JSON.decodeFromJsonElement(toldSer, (JSON.parseToJsonElement(it) as JsonObject)["told"]!!) }
                r.onSuccess { l -> told += l; LibraryMatch.forget(l.filter { it.how == SongDeleteRules.GONE }.mapTo(HashSet()) { it.ref }) }
                r.exceptionOrNull()?.let { e -> logWarn("deleting songs from $other", e)
                    why = if (SongCopy.connectionLost(e)) SongTransferRules.unreachable(other) else SongCopy.reason(e) }
                if (why.isNotEmpty()) break
            }
            told to why
        }) { r, err ->
            sending.set(false); SongCopy.note = ""; SongCopy.changed(); Music.musicVersion++
            val (told, why) = r ?: (emptyList<SongDeleteRules.Told>() to SongCopy.reason(err))
            said(told, if (SongCopy.cancelledAt > from) 0 else asks.size - told.size, why)
        }
    }

    private fun said(told: List<SongDeleteRules.Told>, unasked: Int, why: String) {
        val bad = told.filter { it.how != SongDeleteRules.GONE && it.how != SongDeleteRules.WAITING }
        Music.toast(SongDeleteRules.summary(told.count { it.how == SongDeleteRules.GONE }, told.count { it.how == SongDeleteRules.WAITING },
            bad.size + unasked, why.ifEmpty { bad.firstOrNull()?.how.orEmpty() }, other))
    }

    // ---- the PC: what it has asked of the phone ----
    private val file get() = File(Music.ctx.filesDir, "delete-wanted.json")
    @Volatile private var kept: List<SongDeleteRules.Ask>? = null
    private fun list(): List<SongDeleteRules.Ask> = kept ?: (readText(file)?.let { runCatching { JSON.decodeFromString(askSer, it) }.getOrNull() } ?: emptyList()).also { kept = it }
    private fun save(l: List<SongDeleteRules.Ask>) { kept = l; runCatching { writeAtomic(file, JSON.encodeToString(askSer, l)) }; SongCopy.changed() }

    /** How many wait for the phone. */
    val waiting: Int get() = if (isPc) list().size else 0
    fun asked(id: String): Boolean = isPc && list().any { it.id == id }
    fun cancel() { synchronized(this) { save(emptyList()) }; Music.toast("Nothing more is deleted from $other") }
    fun wantedText(): String = JSON.encodeToString(askSer, list())
    /** (the server's thread) What the phone did with them. */
    fun told(body: JsonObject) {
        val told = JSON.decodeFromJsonElement(toldSer, body["told"] ?: return)
        val refs = told.mapTo(HashSet()) { it.ref }
        synchronized(this) { save(list().filter { it.ref !in refs }) }
        LibraryMatch.forget(told.filter { it.how == SongDeleteRules.GONE }.mapTo(HashSet()) { it.ref })
        Music.scope.launch { Music.musicVersion++; said(told, 0, "") }
    }

    // ---- the device they're on ----
    private val gone = ConcurrentHashMap<String, String>()   // (deleted since the app opened: asked again, its answer having been lost)

    /** (blocking) Songs of this device's deleted, as the other one asked. */
    internal fun carryOut(asks: List<SongDeleteRules.Ask>): List<SongDeleteRules.Told> {
        val own = SongCopy.ownFiles()
        val out = LinkedHashMap<String, String>(); val go = LinkedHashMap<SongDeleteRules.Ask, Track>()
        for (a in asks) {
            val mine = own[a.ref]
            if (mine == null && gone.containsKey(a.ref)) { out[a.ref] = SongDeleteRules.GONE; continue }
            val no = SongDeleteRules.refused(a, mine)
            if (no != null) out[a.ref] = no else go[a] = mine!!
        }
        if (go.isNotEmpty()) {
            val how = runBlocking { DeletingSongs.fromAfar(go.map { (a, t) -> t to a.everywhere }) }
            for ((a, t) in go) out[a.ref] = (how[t.id] ?: "it couldn't be deleted there").also { if (it == SongDeleteRules.GONE) gone[a.ref] = it }
        }
        return out.map { SongDeleteRules.Told(it.key, it.value) }
    }

    /** (the PC, the server's thread) The phone's request. */
    fun served(body: JsonObject): JsonObject {
        val asks = JSON.decodeFromJsonElement(askSer, body["songs"] ?: throw IllegalArgumentException("which songs?"))
        return buildJsonObject { put("told", JSON.encodeToJsonElement(toldSer, carryOut(asks))) }
    }

    private val taking = AtomicBoolean(false)
    /** (the phone, from Sync's question) The PC asked for songs of this phone's to be deleted. */
    fun takeAsked() {
        if (!Remote.paired || !taking.compareAndSet(false, true)) return
        val host = Remote.host; val headers = Remote.headers()
        Music.bg({
            val asks = JSON.decodeFromString(askSer, http("http://$host/song-file/delete/wanted", headers))
            // (this phone's music not read yet, as the app starts: at the next check-in)
            if (asks.isNotEmpty() && (Music.local.files.isNotEmpty() || asks.all { it.ref in SongCopy.ownFiles() }))
                http("http://$host/song-file/delete/told", headers, jsonBody(buildJsonObject { put("told", JSON.encodeToJsonElement(toldSer, carryOut(asks))) }))
            Unit
        }) { _, err -> taking.set(false); if (err != null) logWarn("deleting songs the PC asked for", err) }
    }
}
