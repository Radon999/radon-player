package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Sync with phone/PC (Settings › Play on): over the phone remote's pairing, the two apps swap their data and merge
 *  it, like a backup and a restore both ways in one tap. The phone sends its side to the PC (POST /sync); the PC merges
 *  it with its own (SyncMerge: newest change wins, nothing only one side has is lost, what's deleted on one side goes),
 *  puts the result in place and sends it back; the phone puts it in place too. What goes across is [SyncRules]'s. Each
 *  device keeps a copy of its data from just before ("Undo last sync"). Tapped on the PC, it asks the phone, which
 *  checks every so often while the app runs. */
object Sync {
    const val SONGS = "sync_song_settings"   // Prefs: the songs' own volumes and Custom EQs go across too (on both devices)
    private const val LAST = "sync_last"       // when this device last synced (seconds)
    private const val LAST_WITH = "sync_with"  // with which device
    private const val SUMMARY = "sync_summary" // what it did, in words
    private const val FAIL = "sync_fail"       // (8.4.11) the last try that didn't sync: "seconds\twhy" ("" after a sync)
    private const val FRESH = "sync_fresh"     // the last sync was undone here: the next one is as a first one
    /** (the phone) The PC's last answer that was put in place here (its "made"): sent with the next sync, so the PC
     *  knows whether its answer ever arrived ([SyncRules.answerLost]). This device's own ("sync_"). */
    private const val GOT = "sync_got"
    private const val HEAD = "sync.json"       // the zip's first entry: who sent it, how
    private const val WAIT = 5 * 60L           // seconds the PC's Sync now waits for the phone
    private const val MAX_ENTRY = 64L shl 20   // bytes one file in a sync may be
    private const val DIARY = "listen-log.jsonl"   // the listening diary (ListenLog): each device's stretches added to the other's
    // Every song on this device, for the other to compare with its own (LibraryMatch). Its own name: an app from before
    // this takes a file it doesn't know for one of the app's data files, so it must not be named as one of those.
    private const val SONGS_HERE = "other-device-songs.json"
    private const val DOWNLOADS = "downloads.json" // the songs downloaded on this device: the other downloads the ones it hasn't
    private const val TAGS = "tag-changes.json"  // tag changes made on this device since the other took them (TagSync)
    private val KNOWN = SyncRules.FILES + SyncRules.SONG_FILES + listOf(SyncRules.STATE, SyncRules.SWITCHES, SyncRules.MOODS, DIARY, DOWNLOADS, SONGS_HERE, TAGS, TagMatch.FILE)
    /** Whether a file of this name is taken from a sync (any other is left out). Each device's list of its songs
     *  (SONGS_HERE) was sent but missing here until 4.0.19, so it was dropped on arrival by both sides and Other
     *  device's songs never had anything to show. */
    fun takes(name: String): Boolean = name in KNOWN

    private var busyNow by mutableStateOf<String?>(null)
    /** "Syncing with …" while it runs. (8.4.17) The phone keeps itself awake for it while it's set ([SyncService]),
     *  so a sync goes on with another app in front (a map, say). */
    var busy: String?
        get() = busyNow
        private set(v) { busyNow = v; runCatching { SyncService.keep(if (RemoteHost.supported) null else v) } }
    var lastAt by mutableStateOf(0L)
        private set
    var lastWith by mutableStateOf("")
        private set
    var lastText by mutableStateOf("")
        private set
    var undoAt by mutableStateOf(0L)            // when the copy "Undo last sync" puts back was made (0: none)
        private set
    /** (8.4.11, the owner's: a sync went on a long time, then nothing, and still "last synced yesterday") the last try
     *  that failed since the last sync, in words with when ("" none): shown under Sync now, and kept in Settings › Problems. */
    var lastFail by mutableStateOf("")
        private set
    private fun failedNow(why: String, err: Throwable? = null) {
        val t = secs()
        Prefs.setText(FAIL, "$t\t$why")
        Music.scope.launch { lastFail = "Last try ${ago(t)} didn't sync: ${why.removePrefix("Couldn't sync: ")}" }
        Crashes.caught(err ?: IllegalStateException(why), "Sync didn't finish")
    }
    var wantedAt by mutableStateOf(0L)          // the PC: when Sync now asked the phone (0: not waiting)
        private set

    private val running = AtomicBoolean(false)
    /** When the sync going now started (ms): one that has gone on longer than any sync can is let go ([stuckFreed]). */
    @Volatile private var runningSince = 0L
    private fun begin(): Boolean = running.compareAndSet(false, true).also { if (it) runningSince = System.currentTimeMillis() }

    // ---- (8.4.15, the owner's) Cancel: a sync going now stopped, on either device ----
    /** Bumped by [cancel]: a sync that began under another number was cancelled, and stops at its next step. */
    @Volatile private var gen = 0
    @Volatile private var call: okhttp3.Call? = null
    private class Cancelled : java.io.IOException("it was cancelled on the PC")
    /** Stop the sync going now: this device can sync again at once. Nothing it would have changed is changed (one
     *  cancelled in its last moment, while the result was being put in place, finishes that). */
    fun cancel(fromPhone: Boolean = false) {
        if (!running.get()) { busy = null; return }
        // (8.4.16) Cancel on the phone stops the PC too: it no longer works on for minutes after the phone has let go
        val tellPc = if (!RemoteHost.supported && Remote.paired) Triple(Remote.host, Remote.headers(), madeNow) else null
        // (8.4.16) cancelled on the PC: where its work was, kept with the note (what made it slow)
        serving?.let { s -> workingOn()?.let { (step, stepMs, allMs) -> if (allMs >= 20_000) runCatching { noteSlow(s.name, s, step, stepMs, allMs, cancelled = true) } } }
        serving = null
        gen++
        runCatching { call?.cancel() }
        running.set(false); busy = null; answerNone()
        failedNow(if (fromPhone) "it was cancelled on the phone" else "you cancelled it")
        tellPc?.let { (host, headers, made) -> Thread({ runCatching {
            val req = Request.Builder().url("http://$host/sync/cancel?made=" + java.net.URLEncoder.encode(made, "UTF-8")).header("User-Agent", APP_UA)
                .apply { headers.forEach { (k, v) -> header(k, v) } }.get().build()
            checkClient.newCall(req).execute().close()
        } }, "sync-cancel").apply { isDaemon = true }.start() }
    }
    /** (the phone) The "made" of the sync it's waiting on now (for Cancel to name it to the PC). */
    @Volatile private var madeNow = ""
    /** (the PC, 8.4.16) Cancel tapped on the phone: the sync it's working on for that phone stopped here too (not
     *  another phone's, nor a later one). Whether one was. */
    fun cancelFor(peer: String, made: String): Boolean {
        if (peer.isEmpty() || servingFor != peer || (made.isNotEmpty() && servingMade != made)) return false
        Music.scope.launch { cancel(fromPhone = true) }
        return true
    }
    /** Longer than a sync can take: the upload and the answer each have 3 minutes, and putting it in place a little. */
    private const val STUCK_MS = 25 * 60_000L   // (8.4.11: 8 before; the upload and the answer have 10 minutes each now)

    /** (the phone) A sync that never finished (the network gone mid-way, the app put away while it worked) held the
     *  phone's syncing for good: the PC's Sync now then waited for ever, with nothing said. Let go after STUCK_MS,
     *  noted in Settings › Problems. True if it was. */
    private fun stuckFreed(): Boolean {
        if (!running.get() || System.currentTimeMillis() - runningSince < STUCK_MS) return false
        running.set(false)
        Music.scope.launch { busy = null }
        failedNow("it went on for over ${STUCK_MS / 60_000} minutes and was let go (the network dropped, or the app was put away while it worked)")
        return true
    }
    private var ctx: Ctx? = null
    private val dir: File get() = (ctx ?: Music.ctx).filesDir
    private val undoFile get() = File(dir, "sync-undo.zip")

    fun load(c: Ctx) {
        if (ctx != null) return
        ctx = c
        lastAt = Prefs.text(LAST).toLongOrNull() ?: 0L
        lastWith = Prefs.text(LAST_WITH)
        lastText = Prefs.text(SUMMARY)
        undoAt = if (undoFile.isFile) undoFile.lastModified() / 1000 else 0L
        Prefs.text(FAIL).split('\t', limit = 2).takeIf { it.size == 2 }?.let { (at, why) ->
            at.toLongOrNull()?.let { if (it > lastAt) lastFail = "Last try ${ago(it)} didn't sync: ${why.removePrefix("Couldn't sync: ")}" } }
    }

    val songsOn get() = Prefs.on(SONGS)
    fun setSongsOn(on: Boolean) = Prefs.set(SONGS, on)

    private fun secs() = System.currentTimeMillis() / 1000

    /** "just now", "5 min ago", "3 h ago", "2 days ago", else the date. */
    fun ago(at: Long): String {
        val d = secs() - at
        return when {
            d < 60 -> "just now"
            d < 3600 -> "${d / 60} min ago"
            d < 86400 -> "${d / 3600} h ago"
            d < 7 * 86400 -> (d / 86400).let { if (it == 1L) "yesterday" else "$it days ago" }
            else -> java.time.Instant.ofEpochSecond(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        }
    }

    // ---- the phone: Sync now ----

    /** (the phone) Sync with the paired PC. fromPc: the PC's Sync now asked, so its changes win a tie. */
    fun now(fromPc: Boolean = false, auto: Boolean = false, round: Int = 0, pcCovers: Boolean? = null) {
        if (!Remote.paired) { if (!auto) Music.toast("Pair with the PC first (Settings › Play on)"); return }
        stuckFreed()
        if (!begin()) { if (!auto && !fromPc) Music.toast("A sync is already going: it finishes, or is let go after ${STUCK_MS / 60_000} minutes"); return }
        val with = Remote.name.ifEmpty { "the PC" }
        busy = if (round > 0) "Syncing covers with $with (part ${round + 1})…" else SyncRules.stepReady(with)
        // (8.4.12, the owner's) the PC's Sync now found this phone: said here too
        if (fromPc && round == 0) Music.toast("$with asked to sync: syncing now")
        // Tags match: covers left over that didn't fit in this sync (either way): it goes on by itself, round after round
        var moreCovers = false
        var answer = ""   // the PC's answer (its "made"), noted once it's in place here
        // Sync album covers: the switch of the device where Sync now was tapped (the PC follows what this phone sends)
        TagMatch.coversNow = CoverSyncRules.carries(fromPc, pcCovers, TagMatch.covers)
        val songs = songsOn
        // The screen's state, read on its thread. Should it fail, the sync is let go and says why (before, the phone's
        // syncing stayed held and every Sync now after it waited for nothing)
        val (st, sw) = try { stateJson() to switchesJson() } catch (e: Throwable) {
            running.set(false); busy = null; Crashes.caught(e, "Sync")
            Music.toast("Couldn't sync: ${e.message?.take(80) ?: "this phone's settings couldn't be read"} (Settings › Problems)"); return
        }
        val host = Remote.host; val headers = Remote.headers()
        val startMs = System.currentTimeMillis(); var pcWork = -1L
        var pcTook: Pair<Int, List<String>>? = null   // (8.4.25) how many of this phone's downloads the PC started
        val myGen = gen
        Music.bg({
            val mine = files(songs).apply { put(SyncRules.STATE, st.toString()); put(SyncRules.SWITCHES, sw.toString()) }
            val moods = runCatching { Moods.backup(forSync = true) }.onFailure { Crashes.caught(it, "Sync: this phone's moods") }.getOrNull()
            val diary = runCatching { ListenLog.syncText() }.getOrDefault("")
            val (back, theirs) = post(host, headers, head(if (fromPc) "pc" else "phone", songs, auto), steps = round == 0, files =
                mine + listOfNotNull(moods?.let { SyncRules.MOODS to it }) + (DIARY to diary) + (DOWNLOADS to DownloadSync.mine()) +
                    (SONGS_HERE to runCatching { LibraryMatch.mine() }.getOrDefault("")) + (TAGS to TagSync.outgoing()) + (TagMatch.FILE to runCatching { TagMatch.outgoing(null) }.getOrDefault("")))
            pcWork = back["work"]?.toString()?.toLongOrNull() ?: -1L
            pcTook = back["downloadsTaken"]?.toString()?.toIntOrNull()?.let { n -> n to (back["downloadsTitles"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { it.str }.orEmpty() }
            answer = back["made"]?.toString().orEmpty()
            // The PC's result, on top of what was sent: anything changed here meanwhile (a play counted) stays too.
            val sent = parse(mine)
            val here = parse(files(songs)) + mapOf(SyncRules.STATE to st, SyncRules.SWITCHES to sw)
            val result = SyncMerge.mergeAll(sent, here, parse(theirs), preferLocal = false)
            saveUndo(mine, with)
            theirs[DIARY]?.let { runCatching { ListenLog.mergeIn(it) } }   // the PC's stretches (each one once)
            // (8.4.18) the PC's tag changes and Tags & covers match: put into the files after the sync (TagJob), not
            // waited on (with many, a sync waited minutes on them)
            TagJob.later(theirs[TAGS], theirs[TagMatch.FILE], with)
            val tagged = 0
            moreCovers = TagMatch.on && ((TagMatch.isMain && TagMatch.lastMore) || TagMatch.moreIn(theirs[TagMatch.FILE]))
            val sum = SyncMerge.summary(result, here)
            changesFound = runCatching { SyncChangesRules.lines(here, result) }.getOrDefault(emptyList()) + TagMatch.leftLines()
            Done(result.mapValues { it.value.toString() }, result.filter { (n, v) -> here[n] != v }.keys,
                sum.text() + (if (tagged > 0) " · tags changed on $tagged song${if (tagged != 1) "s" else ""}" else ""),
                theirs[SyncRules.MOODS], sum.changed == 0 && tagged == 0, theirs[DOWNLOADS], tagged, theirs[SONGS_HERE])
        }) { d, err ->
            if (myGen != gen) return@bg   // cancelled: said already, and another sync may be going now
            running.set(false); busy = null
            if (d == null) { val why = failed(err) + took(startMs).let { if (it.isEmpty()) "" else " ($it)" }; if (!auto) Music.toast(why); failedNow(why, err); return@bg }
            val examplesBefore = Prefs.text(MoodExampleRules.PREF)
            runCatching { putInPlace(d.files, d.changed); if (answer.isNotEmpty()) Prefs.setText(GOT, answer) }
                .onFailure { Crashes.caught(it, "Sync"); Music.toast("Synced, but couldn't put everything in place: ${it.message?.take(80)}") }
            val got = d.downloads?.let { runCatching { DownloadSync.take(it, with) }.getOrDefault(0) } ?: 0.also { DownloadSync.noneCame(with) }
            pcTook?.let { (n, titles) -> DownloadSync.wentToOther(n, titles) }
            runCatching { markSynced() }
            // (8.4.12, the owner's: the sync went on, then "last synced yesterday" and no moods) done first: the other
            // device's moods (thousands of songs) were read here on the screen's thread before this, and the phone froze
            // long enough to be closed, so the sync never counted as done
            finished(d.summary + took(startMs, pcWork).let { if (it.isEmpty()) "" else " · $it" }, with, quiet = (auto && d.nothing && got == 0) || moreCovers)
            // the other device's moods, in the background (read, then given to the songs here)
            // (8.4.55) the PC's mood examples that came given to the songs here too, before its moods are put in place
            val examplesCame = runCatching { MoodExampleRules.came(examplesBefore, Prefs.text(MoodExampleRules.PREF)) }.getOrDefault(emptyList())
            if (d.moods == null && examplesCame.isNotEmpty()) Music.bg({ Moods.takeExamples(examplesCame) }) { _, err -> if (err != null) Crashes.caught(err, "Sync: the mood examples") }
            d.moods?.let { text -> Music.bg({ runCatching { Moods.takeExamples(examplesCame) }.onFailure { Crashes.caught(it, "Sync: the mood examples") }; Moods.restoreLater(text, fromSync = true) }) { _, err ->
                if (err != null) Crashes.caught(err, "Sync: the moods") else runCatching { Moods.auto() }.onFailure { Crashes.caught(it, "Sync: the moods") } } }
                // (8.4.21) none came at all (the other device couldn't read its own): said, not silent
                ?: run { if (MoodMatch.on) { Moods.lastOutcome = "Moods: $with sent none (its moods couldn't be read there: its Settings › Problems says why)"
                    runCatching { Crashes.note(Moods.lastOutcome) } } }
            runCatching { if (d.tagged > 0) Music.rescan() }   // your songs read again with their new tags
            runCatching { TagMatch.refreshSoon() }
            // More covers to go across: the next round, by itself (a few hundred covers a round; stops when none are left)
            if (moreCovers && round < 400) Music.scope.launch { kotlinx.coroutines.delay(1500); now(fromPc, auto = true, round = round + 1, pcCovers = pcCovers) }
            else if (round > 0) Music.toast("Tags match: every cover has gone across")
            // The PC's songs this phone hasn't got: counted, and said (nothing is downloaded by itself)
            Music.bg({ LibraryMatch.take(d.songsThere, with) }) { n, _ ->
                Music.musicVersion++
                if (!auto) LibraryMatchRules.afterSync(n ?: 0, with).takeIf { it.isNotEmpty() }?.let { Music.toast(it) }
            }
        }
    }

    /** (the phone) Synced automatically each time it meets the PC: when it's paired, and whenever the PC can be
     *  reached again after it couldn't (the app opened, back on the same Wi-Fi, the PC woken). */
    private var met = false
    private fun connected() {
        // Sync only when you ask for it (Sync now, here or on the PC): meeting the PC no longer syncs by itself.
        // (Auto playlist sync does, for the playlists alone: [playlistsNow], asked from [tick])
        met = true
    }

    // ---- which synced playlists have changes the other device hasn't had ----

    private val seenFile get() = File(dir, "playlists-synced.json")
    private val seenSer = MapSerializer(String.serializer(), Double.serializer())
    @Volatile private var seen: Map<String, Double>? = null
    private var seenVersion by mutableStateOf(0)
    private fun seenNow(): Map<String, Double> = seen ?: (readText(seenFile)?.let { runCatching { JSON.decodeFromString(seenSer, it) }.getOrNull() } ?: emptyMap()).also { seen = it }

    /** A sync just finished: the synced playlists as they are now are what the other device has. */
    private fun markSynced() = runCatching {
        val now = Music.lists.all().filter { it.synced == true }.associate { it.id to it.updated }
        seen = now
        writeAtomic(seenFile, JSON.encodeToString(seenSer, now))
        Music.scope.launch { seenVersion++ }
    }

    /** The mark a list of playlists shows on this one: ⇄ SYNCED, with CHANGES WAITING when you changed it since the
     *  last sync (only said when there is a device to sync with), or THIS DEVICE ONLY. */
    fun mark(pl: Playlist): String {
        seenVersion
        val paired = if (RemoteHost.supported) RemoteHost.phones.isNotEmpty() else Remote.paired
        return SyncPlaylists.mark(pl.synced == true, paired && SyncPlaylists.waiting(pl.synced == true, pl.updated, seenNow()[pl.id]))
    }

    // ---- Auto playlist sync: the synced playlists alone, by themselves ----

    private val playlistsFile get() = File(dir, "playlists.json")
    // (your favorites go with them: a song starred on one device is starred on the other the same way)
    private val favoritesFile get() = File(dir, "favorites.json")
    private fun playlistFiles() = linkedMapOf("playlists.json" to SyncPlaylists.shared(readText(playlistsFile)?.takeIf { it.isNotBlank() } ?: "[]"),
        "favorites.json" to (readText(favoritesFile)?.takeIf { it.isNotBlank() } ?: SyncRules.empty("favorites.json")))
    /** When this device's playlists last changed (for GET /sync/wanted, and the phone's own). */
    fun playlistsAt(): Long = runCatching { maxOf(playlistsFile.lastModified(), favoritesFile.lastModified()) }.getOrDefault(0L)
    private var seenPc = -1L
    private var seenMine = -1L
    var autoAt by mutableStateOf(0L)   // when the playlists last synced by themselves (seconds; 0: not since the app opened)
        private set

    /** (the phone) The synced playlists alone, with the PC: merged as Sync now merges them (songs added on either are
     *  on both, songs taken out on either are out of both), nothing else touched, no word said unless something
     *  changed. "Undo last sync" still puts back what was there before the last Sync now. */
    private fun playlistsNow() {
        if (!Remote.paired || !begin()) return
        val with = Remote.name.ifEmpty { "the PC" }
        val host = Remote.host; val headers = Remote.headers()
        var answer = ""
        Music.bg({
            val mine = playlistFiles()
            val (back, theirs) = post(host, headers, head("phone", false, auto = true, only = true), mine)
            answer = back["made"]?.toString().orEmpty()
            val sent = parse(mine); val here = parse(playlistFiles())
            val result = SyncMerge.mergeAll(sent, here, parse(theirs.filterKeys { it == "playlists.json" || it == "favorites.json" }), preferLocal = false)
            result.mapValues { it.value.toString() } to result.filter { (n, v) -> here[n] != v }.keys
        }) { d, _ ->
            running.set(false)
            if (d == null) return@bg   // (the PC couldn't be reached after all: tried again when it can)
            val before = playlistsAt()
            // (nothing differs: nothing is written or read again, so the check every 20 seconds costs next to nothing)
            val put = if (d.second.isNotEmpty()) runCatching { putInPlace(d.first, d.second) }.onFailure { Crashes.caught(it, "Auto playlist sync") }.isSuccess else true
            if (put && answer.isNotEmpty()) Prefs.setText(GOT, answer)
            markSynced()
            seenMine = playlistsAt(); autoAt = secs()
            if (seenMine != before) Music.toast("Playlists and favorites synced with $with")
        }
    }

    private class Done(val files: Map<String, String>, val changed: Set<String>, val summary: String, val moods: String?, val nothing: Boolean,
                       val downloads: String?, val tagged: Int = 0, val songsThere: String? = null)

    private val client by lazy { HTTP.newBuilder().readTimeout(10, TimeUnit.MINUTES).writeTimeout(10, TimeUnit.MINUTES).build() }

    /** (blocking) This side to the PC, streamed from a file; its answer read as it comes. */
    private fun post(host: String, headers: Map<String, String>, head: JsonObject, files: Map<String, String>,
                     steps: Boolean = false): Pair<JsonObject, Map<String, String>> {
        val tmp = File((ctx ?: Music.ctx).cacheDir, "sync-out.zip")
        FileOutputStream(tmp).use { writeZip(it, head, files) }
        sentBytes = tmp.length()
        val pc = Remote.name.ifEmpty { "the PC" }
        try {
            val url = "http://$host/sync"
            if (steps) step(SyncRules.stepLooking(pc))
            val file = tmp.asRequestBody("application/zip".toMediaType())
            // (8.4.12, the owner's: say when it's waiting, and when it has found the other) the body is written once the
            // PC has been reached: found it, sending; once sent, the PC works on both sides
            var sent = false
            val body = object : okhttp3.RequestBody() {
                override fun contentType() = file.contentType()
                override fun contentLength() = file.contentLength()
                override fun writeTo(sink: okio.BufferedSink) {
                    if (steps) step(SyncRules.stepSending(pc, sentBytes))
                    file.writeTo(sink)
                    sent = true
                    if (steps) step(SyncRules.stepWorking(pc))
                }
            }
            val req = Request.Builder().url(url).header("User-Agent", APP_UA).apply { headers.forEach { (k, v) -> header(k, v) } }
                .post(body).build()
            val myGen = gen
            // (8.4.15) once sent, this phone checks in with the PC every few seconds while it waits, so the PC knows it's
            // still there (and says so); a PC that stops answering is said to be quiet here
            val waitingDone = java.util.concurrent.atomic.AtomicBoolean(false)
            val madeNow = head["made"].toString()
            this.madeNow = madeNow
            Thread({
                var heardPc = System.currentTimeMillis()
                while (!waitingDone.get() && myGen == gen) {
                    Thread.sleep(SyncRules.CHECK_IN_MS)
                    if (waitingDone.get() || myGen != gen || !sent) continue
                    val said = runCatching { checkIn(host, headers, madeNow) }.getOrNull()
                    if (said != null) heardPc = System.currentTimeMillis()
                    val q = System.currentTimeMillis() - heardPc
                    // (8.4.16) what the PC says it's doing, the same words as its own line
                    if (steps && !waitingDone.get()) step(if (SyncRules.quiet(q)) SyncRules.stepPcGone(pc, q)
                        else SyncRules.stepPcSays(pc, said?.first.orEmpty(), said?.second ?: 0L, said?.third ?: 0L))
                }
            }, "sync-check-in").apply { isDaemon = true }.start()
            try {
                client.newCall(req).also { call = it }.execute().use { r ->
                    waitingDone.set(true)
                    if (!r.isSuccessful) throw HttpError(r.code, r.body?.string() ?: "", url)
                    if (steps) step(SyncRules.stepBack(pc))
                    return readZip(r.body!!.byteStream())
                }
            } catch (e: java.io.IOException) {
                waitingDone.set(true)
                // (8.4.15, the owner's: "Connection reset" while the PC worked, and the sync was lost though the PC
                // finished it) the PC had the whole side: it carries on and keeps its answer, so it's picked up
                if (!sent || e is HttpError || myGen != gen) throw e
                return pickUp(host, headers, head["made"].toString(), pc, e)
            }
        } finally { tmp.delete() }
    }

    /** (blocking) One check-in with the PC while waiting: what it says it's doing (its step, ms on it, ms in all: "" and
     *  0 from a PC from before 8.4.16), or null if it didn't answer as working on it or done. */
    private fun checkIn(host: String, headers: Map<String, String>, made: String): Triple<String, Long, Long>? {
        val req = Request.Builder().url("http://$host/sync/result?made=" + java.net.URLEncoder.encode(made, "UTF-8")).header("User-Agent", APP_UA)
            .apply { headers.forEach { (k, v) -> header(k, v) } }.get().build()
        return checkClient.newCall(req).execute().use { r ->
            when (r.code) {
                202 -> working(r.body?.string().orEmpty())
                200 -> Triple("", 0L, 0L)   // (done: it's sending its side back)
                else -> null
            }
        }
    }
    /** The PC's step, from its "still working on it" answer. */
    private fun working(text: String): Triple<String, Long, Long> = runCatching {
        val o = JSON.parseToJsonElement(text) as JsonObject
        Triple(o["step"]?.str.orEmpty(), o["stepMs"]?.toString()?.toLongOrNull() ?: 0L, o["workMs"]?.toString()?.toLongOrNull() ?: 0L)
    }.getOrDefault(Triple("", 0L, 0L))
    private val checkClient by lazy { HTTP.newBuilder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build() }

    /** (blocking, 8.4.15) The PC's answer to a sync whose connection dropped after this phone's side was sent: asked for
     *  every few seconds while the PC works (it says so), for up to [SyncRules.PICK_UP_MS]. Gives up, with the first
     *  error, when the PC knows nothing of this sync (it was closed, or the sync failed there). */
    private fun pickUp(host: String, headers: Map<String, String>, made: String, pc: String, first: java.io.IOException): Pair<JsonObject, Map<String, String>> {
        val from = System.currentTimeMillis()
        val url = "http://$host/sync/result?made=" + java.net.URLEncoder.encode(made, "UTF-8")
        val ask = HTTP.newBuilder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(5, TimeUnit.MINUTES).build()
        val myGen = gen
        var heardPc = System.currentTimeMillis()
        var said: Triple<String, Long, Long>? = null
        while (System.currentTimeMillis() - from < SyncRules.PICK_UP_MS) {
            if (myGen != gen) throw Cancelled()
            val q = System.currentTimeMillis() - heardPc
            step(if (SyncRules.quiet(q)) SyncRules.stepPcGone(pc, q)
                else said?.takeIf { it.first.isNotEmpty() }?.let { (st, ms, all) -> SyncRules.stepPcSays(pc, st, ms, all) }
                    ?: SyncRules.stepStillWaiting(pc, System.currentTimeMillis() - from))
            Thread.sleep(SyncRules.PICK_UP_EVERY_MS)
            if (myGen != gen) throw Cancelled()
            val req = Request.Builder().url(url).header("User-Agent", APP_UA).apply { headers.forEach { (k, v) -> header(k, v) } }.get().build()
            val got = try {
                ask.newCall(req).execute().use { r ->
                    heardPc = System.currentTimeMillis()
                    when (SyncRules.pickUp(r.code)) {
                        SyncRules.PickUp.GOT -> { step(SyncRules.stepBack(pc)); readZip(r.body!!.byteStream()) }
                        SyncRules.PickUp.WAIT -> { said = working(r.body?.string().orEmpty()); null }
                        SyncRules.PickUp.GIVE_UP -> throw first
                    }
                }
            } catch (e: java.io.IOException) { if (e === first) throw e; null }   // the PC out of reach a moment: asked again
            if (got != null) return got
        }
        throw first
    }

    /** (8.4.12, the owner's: syncing took a long time) How big this phone's side was, how long the whole sync took and
     *  how much of it the PC spent working: said after a long sync, so it shows whether the network or the work is slow. */
    @Volatile private var sentBytes = 0L
    /** (8.4.12) What the sync going now is doing, under Sync now (only while it runs). */
    private fun step(text: String) { Music.scope.launch { if (running.get()) busy = text } }
    private fun took(startMs: Long, pcWorkMs: Long = -1L): String {
        val all = System.currentTimeMillis() - startMs
        if (all < SyncRules.SLOW_MS) return ""
        return SyncRules.tookText(all, sentBytes, pcWorkMs)
    }

    private fun failed(err: Throwable?): String = when {
        // A PC app from before sync doesn't know /sync (it takes the zip for a command, and says it isn't JSON)
        err is HttpError && (err.code == 404 || (err.code == 400 && "JSON" in err.body)) -> "Couldn't sync: update the PC app first (☰ → Update there)"
        err is HttpError && err.code == 401 -> "Couldn't sync: the PC forgot this phone. Pair again (Play on)"
        err is HttpError -> "Couldn't sync: " + (runCatching { JSON.parseToJsonElement(err.body)["error"].str }.getOrNull() ?: "HTTP ${err.code}")
        else -> "Couldn't sync: the PC didn't answer. Is Radon Player open on it, on the same network?"
    }

    private var nextCheck = 0L
    private var askedAt = 0L   // when the PC was last asked
    private var unanswered = 0 // the questions in a row the PC didn't answer

    /** (the phone) Just paired with a PC: nothing synced. It's counted as met, so Auto playlist sync (when it's on)
     *  doesn't go on meeting it; Sync now, on either device, syncs. */
    fun paired() { met = true; justPaired = true; nextCheck = 0L }
    @Volatile private var justPaired = false
    /** Something to send soon (a playlist made synced): on the phone, a sync in a few seconds. */
    fun soon() { if (Prefs.on(SyncPlaylists.AUTO_SYNC)) nextCheck = 0L }   // (with Auto playlist sync on; else a sync only ever starts from Sync now)

    /** (the phone, every few seconds) Whether the PC's Sync now is waiting for this phone: then sync. A quick question
     *  every 20 seconds with the app on the screen, every 2 minutes off it (music playing or not), less and less often
     *  off it while the PC doesn't answer (PowerRules.syncRetryMs); meeting it again syncs ([connected]). */
    fun tick() {
        if (!Remote.paired) return
        stuckFreed()
        if (running.get()) return
        val t = System.currentTimeMillis()
        if (!PowerRules.syncAskDue(t, nextCheck, askedAt, AppVisible.on)) return
        nextCheck = t + PowerRules.SYNC_ASK_MS
        askedAt = t
        val host = Remote.host; val h = Remote.headers()
        Music.bg({ httpJson("http://$host/sync/wanted", h) }) { s, err ->
            if (err != null) { met = false; unanswered++; nextCheck = System.currentTimeMillis() + PowerRules.syncRetryMs(unanswered, AppVisible.on, runCatching { Music.ctx.onMeteredNetwork() }.getOrDefault(false)); return@bg }
            unanswered = 0
            if ((s["sent"].long ?: 0L) > 0) PlaylistSend.fetch()   // playlists the PC sent this phone (Send a playlist)
            if ((s["filesSent"].long ?: 0L) > 0) SongCopy.takeOffered()   // song files the PC is sending this phone (Send to the phone)
            if ((s["copyWanted"].long ?: 0L) > 0) SongCopy.sendWanted()   // song files the PC asked for (Other device's songs)
            // (9.0.5) songs the PC asked to have deleted here (never while it still waits for copies of files from here)
            if ((s["deleteWanted"].long ?: 0L) > 0 && (s["copyWanted"].long ?: 0L) == 0L) SongDeletes.takeAsked()
            if (s["moodExamples"].bool == true) MoodExampleSend.fromPc()   // (9.1.2) Move examples from PC to phone, tapped on the PC
            PersonalSend.fromPc(s["personal"].str)   // a Personalization transfer tapped on the PC
            val pcAt = s["playlistsAt"].long ?: 0L
            if (s["wanted"].bool == true) { justPaired = false; now(fromPc = true, pcCovers = s["covers"].bool) }
            else if (s["preview"].bool == true) previewNow(forPc = true)   // the PC's Preview: this phone's data, to look at
            else if (s["songsOnly"].bool == true) songsNow(forPc = true)   // the PC's Compare songs: the two lists of songs alone
            // Just paired: the playlists as they are on both now are where Auto playlist sync starts from, so only a
            // change after this syncs by itself (nothing syncs on pairing)
            else if (justPaired) { justPaired = false; seenPc = pcAt; seenMine = playlistsAt(); connected() }
            // Auto playlist sync (on here or on the PC): on meeting, and when a playlist changed on either since
            else if (SyncPlaylists.autoNow(Prefs.on(SyncPlaylists.AUTO_SYNC) || s["autoPlaylists"].bool == true, s["playlistsOnly"].bool == true,
                    met, pcAt, seenPc, playlistsAt(), seenMine)) { seenPc = pcAt; playlistsNow() }
            else connected()
            met = true
        }
    }

    // ---- the PC ----

    /** (the PC) Sync now: the phone can't be called, so it's asked to sync next time it checks (within 20 seconds
     *  while the app is open on it). */
    fun ask() {
        val at = secs(); wantedAt = at
        // (8.4.11, the owner's) the phone never came: said, and kept under Sync now (the wait used to end without a word)
        Music.scope.launch {
            kotlinx.coroutines.delay(WAIT * 1000 + 500)
            if (wantedAt == at) {
                wantedAt = 0L
                val why = "the phone never came for it within ${WAIT / 60} minutes. Open Radon Player on the phone (on the screen, on the same network), or tap Sync now on the phone"
                Music.toast("Didn't sync: $why"); failedNow(why)
            }
        }
    }

    // ---- Preview: what a Sync now would change on each device, with nothing changed ----
    /** What a sync would change here and on the other device (each a line a change), and who the other is. */
    data class Preview(val here: List<String>, val there: List<String>, val with: String, val failed: String = "")   // failed: why it couldn't look
    var preview by mutableStateOf<Preview?>(null)
    var previewAskedAt by mutableStateOf(0L)   // the PC: when Preview asked the phone (0: not waiting)
    val previewWaiting get() = previewAskedAt > 0 && secs() - previewAskedAt < SyncPreviewRules.WAIT
    /** (the PC) Preview: the phone is asked to look (it brings its data; nothing is changed on either). */
    fun askPreview() {
        val at = secs(); previewAskedAt = at
        // The phone never came: said, in the box the preview comes in (the wait used to end without a word)
        Music.scope.launch {
            kotlinx.coroutines.delay(SyncPreviewRules.WAIT * 1000 + 500)
            if (previewAskedAt == at) {
                previewAskedAt = 0L
                preview = Preview(emptyList(), emptyList(), "the phone", SyncPreviewRules.failed(
                    "the phone didn't answer. Open Radon Player on it, on the same network, and try again"))
            }
        }
    }
    /** For GET /sync/wanted. */
    fun previewWanted(): Boolean {
        if (previewAskedAt > 0 && !previewWaiting) Music.scope.launch { previewAskedAt = 0L }
        return previewWaiting
    }

    private class OldPc : Exception()

    /** (the phone) Look at what a sync would change: its data goes to the PC, which merges and answers but keeps
     *  nothing; nothing is put in place here either. forPc: the PC asked, and shows it. */
    fun previewNow(forPc: Boolean = false) {
        if (!Remote.paired) { if (!forPc) Music.toast("Pair with the PC first (Settings › Play on)"); return }
        stuckFreed()
        if (!begin()) { if (!forPc) Music.toast("A sync is going: look again when it's done"); return }
        val with = Remote.name.ifEmpty { "the PC" }
        if (!forPc) busy = "Looking at what a sync would change…"
        val songs = songsOn
        val (st, sw) = try { stateJson() to switchesJson() } catch (e: Throwable) {
            running.set(false); busy = null; Crashes.caught(e, "Sync"); return
        }
        val host = Remote.host; val headers = Remote.headers()
        Music.bg({
            val mine = files(songs).apply { put(SyncRules.STATE, st.toString()); put(SyncRules.SWITCHES, sw.toString()) }
            val (back, theirs) = post(host, headers, head("phone", songs, preview = if (forPc) "pc" else "phone"), mine)
            if (back["preview"].str == null) throw OldPc()
            val here = parse(mine)
            val result = SyncMerge.mergeAll(here, here, parse(theirs), preferLocal = false)
            Preview(runCatching { SyncChangesRules.lines(here, result) }.getOrDefault(emptyList()),
                (back["changes"] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { it.str }, with)
        }) { p, err ->
            running.set(false); busy = null
            // Couldn't look: said in the same box the preview comes in (a passing message was easy to miss, and it looked
            // as if the look had ended with nothing to say)
            if (p == null) {
                if (!forPc) preview = Preview(emptyList(), emptyList(), with, SyncPreviewRules.failed(
                    if (err is OldPc) "the PC's Radon Player is an older version that can't preview. Update it first (☰ → Update there)"
                    else failed(err).removePrefix("Couldn't sync: ")))
                return@bg
            }
            if (!forPc) preview = p
        }
    }
    // ---- (8.2) Compare songs: the two lists of songs alone (Other device's songs), nothing else synced ----
    var songsAskedAt by mutableStateOf(0L)   // the PC: when Compare songs asked the phone (0: not waiting)
    val songsWaiting get() = songsAskedAt > 0 && secs() - songsAskedAt < SyncPreviewRules.WAIT
    /** (the PC) Compare songs: the phone is asked for its list of songs (and given this PC's). */
    fun askSongs() {
        val at = secs(); songsAskedAt = at
        Music.scope.launch {
            kotlinx.coroutines.delay(SyncPreviewRules.WAIT * 1000 + 500)
            if (songsAskedAt == at) { songsAskedAt = 0L; Music.toast("Couldn't compare songs: the phone didn't answer. Open Radon Player on it, on the same network, and try again") }
        }
    }
    /** For GET /sync/wanted. */
    fun songsWanted(): Boolean = songsWaiting

    /** (the phone) Each device's list of songs goes to the other, and nothing else: no settings, playlists, plays or
     *  files. Other device's songs then shows what each has that the other hasn't. forPc: the PC asked. */
    fun songsNow(forPc: Boolean = false) {
        if (!Remote.paired) { if (!forPc) Music.toast("Pair with the PC first (Settings › Play on)"); return }
        stuckFreed()
        if (!begin()) { if (!forPc) Music.toast("A sync is going: compare songs when it's done"); return }
        val with = Remote.name.ifEmpty { "the PC" }
        busy = "Comparing songs with $with…"
        val host = Remote.host; val headers = Remote.headers()
        var pcTookC: Pair<Int, List<String>>? = null; var downloadsC: String? = null
        Music.bg({
            // (sent as a preview, so a PC on an older version looks and keeps nothing: it never takes this for a whole sync)
            val (back, theirs) = post(host, headers, head("phone", false, preview = "songs"),
                mapOf(SONGS_HERE to LibraryMatch.mine(), DOWNLOADS to DownloadSync.mine()))
            if (back["songsOnly"].bool != true) throw OldPc()
            pcTookC = back["downloadsTaken"]?.toString()?.toIntOrNull()?.let { k -> k to (back["downloadsTitles"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { it.str }.orEmpty() }
            downloadsC = theirs[DOWNLOADS]
            LibraryMatch.take(theirs[SONGS_HERE], with)
        }) { n, err ->
            running.set(false); busy = null
            if (n == null) { Music.toast(if (err is OldPc) "Couldn't compare songs: the PC's Radon Player is an older version. Update it first (☰ → Update there)" else failed(err).replace("Couldn't sync", "Couldn't compare songs")); return@bg }
            Music.musicVersion++
            // (8.4.25, the owner's) the PC's downloads come over too, as at a Sync
            val came = downloadsC?.let { runCatching { DownloadSync.take(it, with) }.getOrDefault(0) } ?: 0.also { DownloadSync.noneCame(with) }
            pcTookC?.let { (k, titles) -> DownloadSync.wentToOther(k, titles) }
            Music.toast(LibraryMatchRules.afterCompare(n, with) + DownloadSyncRules.cameText(came, with) +
                (pcTookC?.first?.let { DownloadSyncRules.wentText(it, with) } ?: ""))
        }
    }
    fun cancelAsk() { wantedAt = 0L }
    val waiting get() = wantedAt > 0 && secs() - wantedAt < WAIT

    /** For GET /sync/wanted (the server's thread). */
    fun wanted(): Boolean {
        if (wantedAt > 0 && !waiting) Music.scope.launch { wantedAt = 0L }   // asked too long ago
        return waiting
    }

    private fun <T> onMain(run: () -> T): T = runBlocking { withContext(Dispatchers.Main) { run() } }

    /** (the PC, blocking, on the server's thread) A phone's sync: its side read, merged with this PC's, the result put
     *  in place here; back, what writes the result for the phone. peer: the phone's pairing token (each phone has its
     *  own last sync). */
    fun serve(peer: String, peerName: String, ins: InputStream): (OutputStream) -> Unit {
        stuckFreed()
        if (!begin()) throw IllegalStateException("the PC is already syncing")
        val workFrom = System.currentTimeMillis()
        // (8.4.15) where a slow sync's time went, step by step: noted in Settings › Problems when it took half a minute or more
        val steps = ArrayList<Pair<String, Long>>(); var stepFrom = workFrom
        val myGen = gen
        // (8.4.16, the owner's: syncs still took over ten minutes, with nothing to show where) the step going on now, for
        // this PC's line, the phone (it hears it when it checks in) and the note of a slow step
        var stepNow = "reading the phone's side"
        serving = Serving(Thread.currentThread(), workFrom, stepNow, workFrom, steps, peerName)
        fun doing(next: String) {
            val t = System.currentTimeMillis(); synchronized(steps) { steps += stepNow to (t - stepFrom) }; stepFrom = t
            stepNow = next; serving = serving?.copy(step = next, stepFrom = t)
            if (myGen != gen) throw Cancelled()   // Cancel, on this PC: stopped here, nothing more changed
        }
        try {
            val (asked, theirs) = readZip(ins)
            servingFor = peer; servingMade = asked["made"].toString()
            doing("the PC's settings (waiting for its window)")
            if (asked["app"].str != "radon-player") throw IllegalArgumentException("that isn't a Radon Player sync")
            // Auto playlist sync: the synced playlists alone are merged; everything else here is left exactly as it is
            // (and a Sync now that is waiting for the phone goes on waiting)
            val only = asked["only"].str == "playlists"
            // Preview: merged and answered, and nothing kept, here or in what the two agreed on
            val look = asked["preview"].str.orEmpty()
            // (8.2) Compare songs: the two lists of songs alone cross; nothing else is read, merged or kept
            if (look == "songs") {
                // (8.4.25, the owner's) the phone's downloads come over too, as at a Sync: Compare songs is a Sync of the songs alone
                val took = onMain { theirs[DOWNLOADS]?.let { runCatching { DownloadSync.takeTitles(it, peerName) }.getOrNull() }
                    ?: emptyList<String>().also { DownloadSync.noneCame(peerName) } }
                val n = LibraryMatch.take(theirs[SONGS_HERE], peerName)
                onMain { songsAskedAt = 0L; Music.musicVersion++; Music.toast(LibraryMatchRules.afterCompare(n, peerName) + DownloadSyncRules.cameText(took.size, peerName)) }
                val back = buildJsonObject { put("app", "radon-player"); put("preview", look); put("songsOnly", true)
                    put("downloadsTaken", took.size); put("downloadsTitles", kotlinx.serialization.json.JsonArray(took.take(100).map { JsonPrimitive(it) })) }
                val mine = runCatching { LibraryMatch.mine() }.getOrDefault("")
                return { os -> writeZip(os, back, mapOf(SONGS_HERE to mine, DOWNLOADS to DownloadSync.mine())) }
            }
            if (look.isNotEmpty()) {
                val songs = asked["songs"].bool == true && songsOn
                val (st, sw) = onMain { stateJson() to switchesJson() }
                val local = parse(files(songs).apply { put(SyncRules.STATE, st.toString()); put(SyncRules.SWITCHES, sw.toString()) })
                val remote = parse(theirs).filterKeys { songs || it !in SyncRules.SONG_FILES }
                val baseFile = File(dir, "sync-base-${sha1(peer).take(12)}.zip")
                val base = if (baseFile.isFile && asked["fresh"].bool != true) runCatching { parse(FileInputStream(baseFile).use { readZip(it) }.second) }.getOrNull() else null
                val merged = SyncMerge.mergeAll(base, local, remote, preferLocal = look == "pc")
                // (8.4.15, the owner's) what happens to the moods said too (each side's own line)
                val moodsOn = MoodMatch.on; val pcTakes = MoodMatch.takes
                val mine = runCatching { SyncChangesRules.lines(local, merged) }.getOrDefault(emptyList()) +
                    SyncChangesRules.moodsLine(moodsOn, pcTakes, peerName)
                if (look == "pc") {
                    val phones = runCatching { SyncChangesRules.lines(remote, merged.filterKeys { it in remote }) }.getOrDefault(emptyList()) +
                        SyncChangesRules.moodsLine(moodsOn, moodsOn && !pcTakes, "this PC")
                    onMain { previewAskedAt = 0L; preview = Preview(mine, phones, peerName) }
                }
                val back = buildJsonObject {
                    put("app", "radon-player"); put("preview", look)
                    put("changes", kotlinx.serialization.json.JsonArray(mine.map { kotlinx.serialization.json.JsonPrimitive(it) }))
                }
                val out = merged.mapValues { it.value.toString() }
                return { os -> writeZip(os, back, out) }
            }
            // (8.4.12, the owner's: say when it has found the other) the wait for the phone is over
            onMain { if (!only) { if (waiting) Music.toast("Found $peerName: syncing"); busy = SyncRules.stepPcWorking(peerName); wantedAt = 0L } }
            // (8.4.15) "found the phone" only while the phone is heard from: it checks in while it waits
            heard(peer)
            if (!only) watch(peer, peerName, myGen)
            val songs = asked["songs"].bool == true && songsOn && !only
            val (st, sw) = onMain { stateJson() to switchesJson() }
            doing("the PC's files")
            val mine = if (only) playlistFiles() else files(songs).apply { put(SyncRules.STATE, st.toString()); put(SyncRules.SWITCHES, sw.toString()) }
            doing("the PC's moods")
            doing("the listening diary")
            theirs[DIARY]?.let { runCatching { ListenLog.mergeIn(it) } }   // the phone's stretches (each one once)
            doing("tags and covers")
            TagMatch.coversNow = TagMatch.coversIn(theirs[TagMatch.FILE])   // Sync album covers, as the phone goes by for this sync
            // (8.4.18, the owner's: stuck on "tags and covers" for 15 minutes) the phone's tag changes and Tags & covers
            // match go into the files here after the sync (TagJob), not while the phone waits
            if (!only) TagJob.later(theirs[TAGS], theirs[TagMatch.FILE], peerName)
            val tagged = 0
            doing("merging the two sides")
            val local = parse(mine)
            val remote = parse(theirs).filterKeys { songs || it !in SyncRules.SONG_FILES }
            val baseFile = File(dir, "sync-base-${sha1(peer).take(12)}.zip")
            // The answer to the last sync never reached the phone (it left the Wi-Fi, was closed): what the two agreed on
            // then was never agreed. The phone still is as it was, so that is what's compared against: what it sent
            // then. (The PC's own additions since had looked "deleted on the phone", and were taken away; its plays
            // went back down.)
            val lostFile = File(dir, "sync-base-${sha1(peer).take(12)}.unconfirmed.zip")
            val idFile = File(dir, "sync-base-${sha1(peer).take(12)}.id")
            val lost = SyncRules.answerLost(asked["got"]?.toString(), readText(idFile)) && lostFile.isFile
            if (lost) logWarn("Sync: the last answer never reached $peerName: going by what it sent then")
            val baseFrom = if (lost) lostFile else baseFile
            // (fresh: the phone undid a sync, so this isn't a time to take what it lacks for deleted)
            val base = if (baseFrom.isFile && asked["fresh"].bool != true) runCatching { parse(FileInputStream(baseFrom).use { readZip(it) }.second) }.getOrNull() else null
            val merged = SyncMerge.mergeAll(base, local, remote, preferLocal = asked["prefer"].str == "pc")
            val sum = SyncMerge.summary(merged, local); val summary = sum.text()
            changesFound = runCatching { SyncChangesRules.lines(local, merged) }.getOrDefault(emptyList()) + TagMatch.leftLines()
            val out = merged.mapValues { it.value.toString() }
            if (!only) saveUndo(mine, peerName)
            val before = playlistsAt()
            val differs = merged.filter { (n, v) -> local[n] != v }.keys
            var pcTook: List<String> = emptyList()
            doing("the phone's moods")
            // (8.4.12) the phone's moods read here, on the server's thread, not the screen's
            if (!only) theirs[SyncRules.MOODS]?.let { runCatching { Moods.restoreLater(it, fromSync = true) }.onFailure { Crashes.caught(it, "Sync: the moods") } }
            doing("putting the result in place (waiting for the window)")
            val examplesBefore = Prefs.text(MoodExampleRules.PREF)
            if (!only || differs.isNotEmpty()) onMain {
                runCatching { putInPlace(out, differs) }.onFailure { Crashes.caught(it, "Sync") }
                if (!only && theirs[SyncRules.MOODS] != null) runCatching { Moods.auto() }
                if (!only) pcTook = theirs[DOWNLOADS]?.let { runCatching { DownloadSync.takeTitles(it, peerName) }.getOrNull() }
                    ?: emptyList<String>().also { DownloadSync.noneCame(peerName) }
                if (tagged > 0) Music.rescan()
            }
            // (8.4.55, the owner's) the mood examples made on the phone given to the songs here, then this PC's moods
            // made for the answer: the phone gets back exactly what this PC now shows, its own examples' moods too
            doing("the phone's mood examples")
            if (!only) runCatching { Moods.takeExamples(MoodExampleRules.came(examplesBefore, Prefs.text(MoodExampleRules.PREF))) }
                .onFailure { Crashes.caught(it, "Sync: the phone's mood examples") }
            val myMoods = if (only) null else runCatching { Moods.backup(forSync = true) }.onFailure { Crashes.caught(it, "Sync: this PC's moods") }.getOrNull()
            doing("the phone's song list")
            // The phone's songs this PC hasn't got (kept for Settings › Remote & sync › Other device's songs)
            if (!only) runCatching { LibraryMatch.take(theirs[SONGS_HERE], peerName) }
            doing("the answer for the phone")
            runCatching { onMain { Music.musicVersion++ } }
            markSynced()
            val back = head("pc", songs)
            if (only) {
                // What the two agreed on for the playlists, into what they agreed on for the rest at the last Sync now
                val rest = if (baseFrom.isFile) runCatching { FileInputStream(baseFrom).use { readZip(it) }.second }.getOrDefault(emptyMap()) else emptyMap()
                writeZipFile(baseFile, back, rest + out)
                runCatching { writeZipFile(lostFile, back, rest + remote.mapValues { it.value.toString() }); writeAtomic(idFile, back["made"].toString()) }
                val changed = playlistsAt() != before
                onMain { autoAt = secs(); if (changed) Music.toast("Playlists and favorites synced with $peerName") }
                return { os -> writeZip(os, back, out) }
            }
            if (myGen != gen) throw Cancelled()
            writeZipFile(baseFile, back, out)   // what these two agreed on: next time, what's gone from one side is deleted
            // …and what the phone had, should this answer never reach it (see above)
            runCatching { writeZipFile(lostFile, back, remote.mapValues { it.value.toString() }); writeAtomic(idFile, back["made"].toString()) }
            val reply = out + listOfNotNull(myMoods?.let { SyncRules.MOODS to it }) + (DIARY to runCatching { ListenLog.syncText() }.getOrDefault("")) +
                (DOWNLOADS to DownloadSync.mine()) + (SONGS_HERE to runCatching { LibraryMatch.mine() }.getOrDefault("")) + (TAGS to TagSync.outgoing()) +
                (TagMatch.FILE to runCatching { TagMatch.outgoing(theirs[TagMatch.FILE]) }.getOrDefault(""))
            doing("done")
            val workMs = System.currentTimeMillis() - workFrom
            if (workMs >= SyncRules.SLOW_MS) runCatching { Crashes.note("Sync with $peerName took ${SyncRules.tookText(workMs, -1L, -1L).removePrefix("the PC worked ").removeSuffix(" on it")}: " + SyncRules.stepsText(steps)) }
            val back2 = JsonObject(back + ("work" to JsonPrimitive(workMs)) + ("downloadsTaken" to JsonPrimitive(pcTook.size)) +
                ("downloadsTitles" to kotlinx.serialization.json.JsonArray(pcTook.take(100).map { JsonPrimitive(it) })))
            onMain { finished(summary + (if (tagged > 0) " · tags changed on $tagged song${if (tagged != 1) "s" else ""}" else "") +
                (if (workMs >= SyncRules.SLOW_MS) " · " + SyncRules.tookText(workMs, -1L, -1L) else ""), peerName,
                quiet = asked["auto"].bool == true && sum.changed == 0 && tagged == 0) }
            TagMatch.refreshSoon()
            return { os -> writeZip(os, back2, reply) }
        } catch (e: Throwable) {
            if (e is Cancelled) throw e
            // (8.4.11) kept under Sync now and in Settings › Problems (it used to end without a word on the PC)
            runCatching { failedNow("the PC couldn't take the phone's side: ${e.message?.take(120) ?: e.javaClass.simpleName}", e) }
            throw e
        } finally {
            if (myGen == gen) {   // (a cancelled one: another sync may be going now)
                serving = null
                running.set(false)
                runCatching { onMain { busy = null } }
            }
        }
    }

    // ---- (8.4.16, the owner's: "the sync is still taking forever… give me a time so I can know when to cancel") ----
    /** The PC's sync going now: its thread, when it began, its step and since when, the steps done (ms each). */
    private data class Serving(val thread: Thread, val from: Long, val step: String, val stepFrom: Long, val steps: List<Pair<String, Long>>, val name: String)
    @Volatile private var serving: Serving? = null
    /** (the PC) What it's doing for the phone: its step, ms on it, ms in all; null when no sync is going. For the phone,
     *  which shows it too (GET /sync/result), so the two sides say the same. */
    fun workingOn(): Triple<String, Long, Long>? = serving?.let { val t = System.currentTimeMillis(); Triple(it.step, t - it.stepFrom, t - it.from) }

    /** (the PC) While it works on a phone's sync, every few seconds: its line says the step and how long it's been on it
     *  (or that the phone has gone quiet), and a step that goes on for a minute (and again at four) is noted in Settings ›
     *  Problems with where the work was at that moment, and where the window was: so a slow sync shows what to fix. */
    private fun watch(peer: String, peerName: String, myGen: Int) = Thread({
        val noted = HashSet<String>()
        while (running.get() && myGen == gen) {
            Thread.sleep(3000)
            if (!running.get() || myGen != gen) break
            val s = serving ?: break
            val (step, stepMs, allMs) = workingOn() ?: break
            val q = sinceHeard(peer)
            val text = if (SyncRules.quiet(q)) SyncRules.stepPcPhoneQuiet(peerName, q) else SyncRules.stepPcAt(peerName, step, stepMs, allMs)
            Music.scope.launch { if (running.get() && myGen == gen) busy = text }
            for (at in listOf(SyncRules.SLOW_STEP_MS, SyncRules.SLOW_STEP_AGAIN_MS)) {
                if (stepMs < at || !noted.add("$step|$at")) continue
                runCatching { noteSlow(peerName, s, step, stepMs, allMs) }
            }
        }
    }, "sync-watch").apply { isDaemon = true }.start()

    /** A slow step, noted: where the sync's work was right then (its thread's stack), the steps before it, and the
     *  window's thread when the step waits for it. */
    private fun noteSlow(peerName: String, s: Serving, step: String, stepMs: Long, allMs: Long, cancelled: Boolean = false) {
        val done = synchronized(s.steps) { SyncRules.stepsText(s.steps.toList()) }
        val e = Exception("Sync with $peerName: \"$step\" ${if (cancelled) "was cancelled after" else "has taken"} ${SyncRules.ago(stepMs)}${if (cancelled) "" else " so far"} (${SyncRules.ago(allMs)} in all; " +
            "before it: $done). A slow sync: please copy this to Claude")
        e.stackTrace = s.thread.stackTrace
        val window = Thread.getAllStackTraces().entries.firstOrNull { it.key.name.startsWith("AWT-EventQueue") || it.key.name == "main" && platformName == "android" }
        if (window != null && window.key !== s.thread) e.addSuppressed(Exception("The window's thread at that moment (${window.key.name})").apply { stackTrace = window.value })
        Crashes.caught(e, if (cancelled) "A sync you cancelled: where it was (please copy this to Claude)" else "A slow sync step (please copy this to Claude)")
        logWarn("Sync: \"$step\" has taken ${SyncRules.ago(stepMs)} so far")
    }

    // ---- (8.4.15, the owner's) each side says it has the other only while it hears from it ----
    @Volatile private var heardAt = HashMap<String, Long>()
    /** (the PC) A phone was heard from (any request with its pairing). */
    fun heard(peer: String) { heardAt = HashMap(heardAt).apply { put(peer, System.currentTimeMillis()) } }
    private fun sinceHeard(peer: String) = System.currentTimeMillis() - (heardAt[peer] ?: 0L)

    // ---- (8.4.15) the PC's answer kept, for a phone whose connection dropped while the PC worked (GET /sync/result) ----
    /** The sync the PC is working on now, or whose answer it's still writing: the phone's token and its "made". */
    @Volatile var servingFor = ""; private set
    @Volatile var servingMade = ""; private set
    fun answerFile(peer: String) = File(dir, "sync-answer-${sha1(peer).take(12)}.zip")
    private fun answerIdFile(peer: String) = File(dir, "sync-answer-${sha1(peer).take(12)}.id")
    /** (the PC) The answer is in its file: the phone can pick it up from now on. */
    fun answerKept(peer: String) { runCatching { writeAtomic(answerIdFile(peer), servingMade) }; servingFor = ""; servingMade = "" }
    /** (the PC) The sync failed: nothing to pick up. */
    fun answerNone() { servingFor = ""; servingMade = "" }
    /** (the PC) For GET /sync/result: 200 the kept answer is this sync's, 202 still working on it, 404 nothing known of it. */
    fun answerState(peer: String, made: String): Int = when {
        made.isNotEmpty() && readText(answerIdFile(peer))?.trim() == made && answerFile(peer).isFile -> 200
        made.isNotEmpty() && servingFor == peer && servingMade == made -> 202
        else -> 404
    }

    private fun sha1(s: String) = java.security.MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    // ---- undo ----

    /** Put back this device's data from just before the last sync. The next sync starts afresh (as a first one, so
     *  what was undone here isn't taken for deleted, on either device). */
    fun undo() {
        if (running.get() || !undoFile.isFile) return
        Music.bg({ FileInputStream(undoFile).use { readZip(it) }.second }) { files, err ->
            if (files == null) { Music.toast("Couldn't undo: ${err?.message?.take(80)}"); return@bg }
            runCatching { putInPlace(files, files.keys - SyncRules.MOODS) }.onFailure {
                Crashes.caught(it, "Undo sync"); Music.toast("Couldn't undo everything: ${it.message?.take(80)}"); return@bg
            }
            runCatching { Moods.undoSync() }   // the moods as they were too
            undoFile.delete(); undoAt = 0L
            Prefs.set(FRESH, true)
            dir.listFiles { f -> f.name.startsWith("sync-base-") }?.forEach { it.delete() }
            Music.toast("Put back as it was before the last sync")
        }
    }

    private fun saveUndo(mine: Map<String, String>, with: String) =
        writeZipFile(undoFile, buildJsonObject { put("app", "radon-player"); put("undo", true); put("with", with); put("made", secs()) }, mine)

    // What the last Sync now changed on this device, a line each (SyncChangesRules): shown under Sync in Settings
    private const val CHANGES = "sync_changes"
    @Volatile private var changesFound: List<String> = emptyList()
    private var changesVersion by mutableStateOf(0)
    val lastChanges: List<String> get() = changesVersion.let { Prefs.text(CHANGES).lines().filter { it.isNotBlank() } }

    private fun finished(text: String, with: String, quiet: Boolean = false) {
        Prefs.setText(CHANGES, changesFound.take(200).joinToString("\n")); changesFound = emptyList(); changesVersion++
        val t = secs()
        lastAt = t; lastWith = with; lastText = text; undoAt = t
        Prefs.set(FRESH, false)
        Prefs.setText(LAST, "$t"); Prefs.setText(LAST_WITH, with); Prefs.setText(SUMMARY, text)
        Prefs.setText(FAIL, ""); lastFail = ""
        if (!quiet) Music.toast(text)
    }

    // ---- this device's side ----

    private fun head(prefer: String, songs: Boolean, auto: Boolean = false, only: Boolean = false, preview: String = "") = buildJsonObject {
        if (preview.isNotEmpty()) put("preview", preview)   // only look: "phone" or "pc", whoever asked
        put("app", "radon-player"); put("v", 1); put("platform", platformName); put("device", deviceName); put("auto", auto)
        if (only) put("only", "playlists")   // Auto playlist sync: the synced playlists and nothing else
        put("prefer", prefer); put("songs", songs); put("made", secs()); put("fresh", Prefs.on(FRESH))
        put("got", Prefs.text(GOT))   // (the phone: the PC's last answer it put in place)
    }

    /** (blocking) The data files that sync, as they are now. */
    private fun files(songs: Boolean): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        for (n in SyncRules.FILES + (if (songs) SyncRules.SONG_FILES else emptyList()))
            out[n] = readText(File(dir, n))?.takeIf { it.isNotBlank() } ?: SyncRules.empty(n)
        // Only synced playlists (⇄) go across, and ones just turned off (once more, so the other keeps its copy)
        out["playlists.json"]?.let { t -> out["playlists.json"] = SyncPlaylists.shared(t) }
        return out
    }

    private fun parse(files: Map<String, String>): Map<String, JsonElement> =
        files.filterKeys { it != SyncRules.MOODS && it != DIARY && it != DOWNLOADS && it != SONGS_HERE && it != TAGS && it != TagMatch.FILE }.mapNotNull { (n, t) -> runCatching { n to JSON.parseToJsonElement(t) }.getOrNull() }.toMap()

    /** (the screen's thread) The settings of state.json that sync, from the app as it is now. The EQ playing now is
     *  kept in its output's place, so each output's EQ is whole. */
    private fun stateJson(): JsonObject {
        val m = Music
        picksSent = listOf(m.artistPicks, m.albumPicks, m.songPicks)
        val e = m.eq
        val outs = if (e.output.isNotEmpty()) e.outputs + (e.output to e.toOutput(e.outputs[e.output]?.label ?: e.output)) else e.outputs
        fun strs(x: Map<String, String>) = JsonObject(x.mapValues { JsonPrimitive(it.value) })
        fun list(x: Collection<String>) = JsonArray(x.map { JsonPrimitive(it) })
        return SyncRules.state(buildJsonObject {
            put("eq", JSON.encodeToJsonElement(EqSettings.serializer(), e.copy(outputs = outs)))
            put("pins", JSON.encodeToJsonElement(ListSerializer(Pin.serializer()), m.pins.toList()))
            put("tab_sorts", strs(m.tabSorts.toMap())); put("tab_picks", strs(m.tabPicks.toMap()))
            put("artist_picks", strs(m.artistPicks)); put("album_picks", strs(m.albumPicks)); put("song_picks", strs(m.songPicks))
            put("stat_hides", strs(StatHides.map())); put("damaged_left", strs(FileCheck.leftMap()))
            // Not a duplicate names files: written from your music folder on (SyncPaths)
            val roots = musicRoots()
            put("similar_kept", list(m.similarKept))
            put("not_dupes", list(m.notDupes.map { SyncPaths.outDupeKey(it, roots) }))
            put("lyrics_mode", m.lyricsMode); put("music_sort", m.musicSort); put("playlist_sort", m.playlistSort)
            put("skip_order", m.skipOrder); put("skip_period", m.skipPeriod)
            put("top_period", m.topPeriod); put("top_kind", m.topKind); put("collage_size", m.collageSize)
            put("look", m.look); put("np_fallback", m.npFallback); put("vis_preset", m.visPreset); put("wrapped_style", m.wrappedStyle)
            put("autoplay", m.autoplay); put("multi_queue", m.multiQueue); put("lyrics_to_files", m.lyricsToFiles); put("lyrics_translate", m.lyricsTranslate)
            put("dupe_action", m.dupeAction); put("dj_new", m.djNew)
        })
    }

    private fun switchesJson(): JsonObject {
        val all = SyncRules.prefs(JSON.parseToJsonElement(BackupMerge.switchesToSave(Prefs.all())) as JsonObject)
        // The scans' choices that name files and folders: written from your music folder on, for the other device to
        // put under its own (SyncPaths)
        val roots = musicRoots()
        // (each device's own choices never go: sent but never taken, they made every sync say something changed)
        return JsonObject(all.filterKeys { it !in PERSONAL }.mapValues { (k, v) ->
            if (k in SyncPaths.PREFS && v is JsonPrimitive && v.isString) JsonPrimitive(SyncPaths.outLines(v.content, roots)) else v })
    }

    /** This device's music folders, as full paths (for SyncPaths). */
    private fun musicRoots(): List<String> = runCatching { MusicTools.roots() }.getOrDefault(emptyList())

    /** Whether a file or folder is here (for SyncPaths: which of your music folders has it). */
    private fun hereNow(path: String): Boolean = runCatching { File(path).exists() }.getOrDefault(false)

    // ---- putting a side in place, live ----

    /** (the screen's thread) files in place: each store's file written and read again, then the settings. changed: the
     *  ones that differ from what's here. A store is held while its file is swapped, so it can't save over it. */
    private fun putInPlace(files: Map<String, String>, changed: Set<String>) {
        val m = Music
        fun f(n: String) = File(dir, n)
        fun swap(n: String, old: Any, make: () -> Unit) {
            val text = files[n]?.takeIf { n in changed } ?: return
            synchronized(old) { writeAtomic(f(n), text); make() }
        }
        // Playlists: the synced ones as the sync left them, this device's own (not synced) as they are
        files["playlists.json"]?.let { got -> synchronized(m.lists) {
            val now = readText(f("playlists.json")) ?: "[]"
            val next = SyncPlaylists.putBack(now, got)
            if (next != null) { writeAtomic(f("playlists.json"), next); m.lists = Playlists(m.ctx) }
        } }
        swap("playlist-folders.json", m.playlistFolders) { m.playlistFolders = PlaylistFolders(f("playlist-folders.json")) }
        swap("favorites.json", m.favorites) { m.favorites = Favorites(f("favorites.json")) }
        if ("plays.json" in changed) m.plays.retire()   // (9.0: its plays are written on a thread of its own; none after the swap)
        swap("plays.json", m.plays) { m.plays = Plays(m.ctx) }
        swap("skips.json", m.songStats) { m.songStats = m.newSongStats(f("skips.json")) }
        swap("song-speeds.json", m.speeds) { m.speeds = SongSpeeds(f("song-speeds.json")) }
        swap(Signals.FILE, Signals) { Signals.reload() }
        val vols = listOf("song-volume.json", "song-volume-outputs.json").filter { it in changed && it in files }
        if (vols.isNotEmpty()) synchronized(m.gains) {
            for (n in vols) writeAtomic(f(n), files.getValue(n))
            m.gains = SongGains(f("song-volume.json"), f("song-volume-outputs.json"))
        }
        swap("song-eq.json", m.songEqs) { m.songEqs = SongEqs(f("song-eq.json")) }
        if (SyncRules.SWITCHES in changed) files[SyncRules.SWITCHES]?.let { applySwitches(it) }
        if (SyncRules.STATE in changed) files[SyncRules.STATE]?.let { applyState(JSON.parseToJsonElement(it) as JsonObject) }
        m.refreshSongVolume()   // the playing song's own volume, as it is now
        m.setEq { it }                         // and its own EQ
        m.musicVersion++
        Stats.refresh(force = true)
        // Playlists and favorites with the other device's song files: this one's copies of them once it reads its folders.
        if (changed.isNotEmpty()) Prefs.set("adopt_files", true)
    }

    /** Personalization stays each device's own at a sync (the phone can wear another look, theme or layout than the
     *  PC): the one in use of each, the visualizer's colour and Now playing's, and the effects picked. What you made
     *  (looks, layouts, visualizers) still comes across, added to the other device's (MadeSync). */
    private val PERSONAL = setOf("ui_theme", "ui_layout", "vis_color", "vis_color_for", "np_vis", "np_bg", "np_vis_strength", "look_fx_own", "look_fx_pick",
        "np_vis_dual", "np_vis_bottom", "np_vis_around", "lyric_card_style", SimplisticRules.PREF)
    // (The widgets' choices, widget_look and the Visualizer widget's, do sync: the owner wants them the same on both)

    private fun applySwitches(text: String) {
        val now = Prefs.all()
        val roots = musicRoots()
        for ((k, v0) in BackupMerge.switchesToRestore(text, crossDevice = true)) {
            // A choice that names files and folders: put under this device's music folder
            val v = if (k in SyncPaths.PREFS && v0 is String) SyncPaths.intoLines(v0, roots, ::hereNow) else v0
            if (!SyncRules.prefSyncs(k) || k in PERSONAL || now[k] == v) continue
            // Your own looks, layouts and visualizers: the other device's added to yours, not swapped for them
            val made = if (v is String) org.omarchy.music.ui.MadeSync.incoming(k, now[k] as? String ?: "", v) else null
            if (made != null) { Prefs.setText(k, made); continue }
            when (v) {
                is Boolean -> Music.setOpt(k, v)   // with what it takes to take effect (crossfeed…)
                is Float -> Prefs.setNum(k, v)
                is String -> Prefs.setText(k, v)
            }
        }
        // The Never show picks and the scans' choices that came across, used straight away (not only after a restart)
        ScanIgnore.reload()
        runCatching { WholeArtists.set(WholeArtists.parse(Prefs.text(WholeArtists.PREF))) }
        runCatching { PlaySorts.forgetPlaylistSorts() }
        runCatching { MusicTools.init() }
        Music.applySound()
        runCatching { WakeWord.sync() }
    }

    /** Your merges (artists, albums, songs) as the sync going took them. */
    @Volatile private var picksSent: List<Map<String, String>>? = null

    private fun applyState(st: JsonObject) {
        val m = Music
        fun s(k: String) = st[k]?.str
        fun b(k: String) = st[k]?.bool
        fun strs(k: String) = (st[k] as? JsonObject)?.mapValues { it.value.str ?: "" }
        fun list(k: String) = (st[k] as? JsonArray)?.mapNotNull { it.str }
        (st["eq"] as? JsonObject)?.let { q -> runCatching { JSON.decodeFromJsonElement(EqSettings.serializer(), q) }.getOrNull() }
            ?.let { got -> m.setEq { e -> withEq(e, got) } }
        (st["pins"] as? JsonArray)?.let { a -> runCatching { JSON.decodeFromJsonElement(ListSerializer(Pin.serializer()), a) }.getOrNull() }
            ?.takeIf { it != m.pins.toList() }?.let { m.pins.clear(); m.pins.addAll(it) }
        strs("tab_sorts")?.let { m.tabSorts.clear(); m.tabSorts.putAll(it) }
        strs("tab_picks")?.let { m.tabPicks.clear(); m.tabPicks.putAll(it) }
        // (9.0.5) a merge made while the sync ran stays: the sync's answer was worked out from the notes before it, and
        // putting that in took the merge away again
        val sent = picksSent
        strs("artist_picks")?.let { m.artistPicks = SyncMerge.madeMeanwhile(sent?.get(0), m.artistPicks, it) }
        strs("album_picks")?.let { m.albumPicks = SyncMerge.madeMeanwhile(sent?.get(1), m.albumPicks, it) }
        strs("song_picks")?.let { m.songPicks = SyncMerge.madeMeanwhile(sent?.get(2), m.songPicks, it) }
        strs("stat_hides")?.let { StatHides.take(it) }
        strs("damaged_left")?.let { FileCheck.takeLeft(it) }
        list("similar_kept")?.let { m.similarKept = it }
        val roots = musicRoots()
        list("not_dupes")?.let { l -> m.notDupes = l.map { SyncPaths.intoDupeKey(it, roots, ::hereNow) }.toSet() }
        s("lyrics_mode")?.let { m.lyricsMode = it }
        s("music_sort")?.let { m.musicSort = it }
        s("playlist_sort")?.let { m.playlistSort = it }
        s("skip_order")?.let { m.skipOrder = it }
        s("skip_period")?.let { m.skipPeriod = it }
        s("top_period")?.let { m.topPeriod = it }
        s("top_kind")?.let { m.topKind = it }
        st["collage_size"]?.long?.toInt()?.let { m.collageSize = it }
        // vis_preset (the Visualizer's style), np_fallback and look: each device's own (see PERSONAL)
        s("wrapped_style")?.let { m.wrappedStyle = it }
        b("autoplay")?.let { m.autoplay = it }
        b("multi_queue")?.let { m.multiQueue = it }
        b("lyrics_to_files")?.let { m.lyricsToFiles = it }
        b("lyrics_translate")?.let { m.lyricsTranslate = it }
        s("dupe_action")?.let { m.dupeAction = it }
        b("dj_new")?.takeIf { it != m.djNew }?.let { m.djNew = it; Dj.withNew = it }
        m.saveState()
    }

    /** This device's equalizer with the synced parts in: Sound presets, corrections, the portable outputs' EQs (and
     *  their corrections). Its own outputs stay; if the one playing now is a synced one that changed, it's heard. */
    private fun withEq(e: EqSettings, got: EqSettings): EqSettings {
        // An output both devices have (Bluetooth headphones, the USB DAC, the car): the one changed last, never an older
        // one over yours (with no time on either, yours stays)
        val theirsOk = got.outputs.filter { (k, o) -> SyncRules.portableOutput(k) && o.at > (e.outputs[k]?.at ?: -1L) &&
            !(o.at == 0L && e.outputs.containsKey(k)) }
        val outs = e.outputs + theirsOk
        val devs = e.devices.filterKeys { !SyncRules.portableOutput(it) } + got.devices.filterKeys { SyncRules.portableOutput(it) }
        // Presets of an output's own and its default: the portable outputs' from the sync, this device's own outputs' kept
        val presets = e.outputPresets.filterKeys { !SyncRules.portablePreset(it) } + got.outputPresets.filterKeys { SyncRules.portablePreset(it) }
        val defaults = e.outputDefaults.filterKeys { !SyncRules.portableOutput(it) } + got.outputDefaults.filterKeys { SyncRules.portableOutput(it) }
        val n = e.copy(myPresets = got.myPresets, profiles = got.profiles, devices = devs, outputs = outs, perOutput = got.perOutput,
            outputPresets = presets, outputDefaults = defaults)
        val cur = e.output
        val theirs = outs[cur]
        return if (cur.isNotEmpty() && SyncRules.portableOutput(cur) && theirs != null && !theirs.sameAs(e.toOutput(theirs.label))) n.withOutput(cur, theirs) else n
    }

    // ---- zips ----

    private fun writeZip(os: OutputStream, head: JsonObject, files: Map<String, String>) {
        val z = ZipOutputStream(os)
        z.putNextEntry(ZipEntry(HEAD)); z.write(head.toString().toByteArray()); z.closeEntry()
        for ((n, t) in files) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
        z.finish()
        z.flush()
    }

    private fun writeZipFile(f: File, head: JsonObject, files: Map<String, String>) {
        val tmp = File(f.path + ".tmp")
        FileOutputStream(tmp).use { writeZip(it, head, files) }
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) throw IOException("couldn't write ${f.name}") }
    }

    /** A sync's zip: its head, and the files it may have (any other is left out), each no bigger than MAX_ENTRY. */
    private fun readZip(ins: InputStream): Pair<JsonObject, Map<String, String>> {
        var head: JsonObject? = null
        val files = LinkedHashMap<String, String>()
        val z = ZipInputStream(ins)
        while (true) {
            val e = z.nextEntry ?: break
            if (e.name != HEAD && e.name !in KNOWN) continue
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var n = 0L
            while (true) {
                val r = z.read(buf)
                if (r < 0) break
                n += r
                if (n > MAX_ENTRY) throw IOException("${e.name} is too big to sync")
                out.write(buf, 0, r)
            }
            val text = out.toString("UTF-8")
            if (e.name == HEAD) head = JSON.parseToJsonElement(text) as? JsonObject else files[e.name] = text
        }
        return (head ?: throw IllegalArgumentException("that isn't a Radon Player sync")) to files
    }
}
