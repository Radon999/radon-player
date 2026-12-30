package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/** New releases on GitHub, for the PC (as the Python app): it looks at start, once a day and when Settings opens;
 *  Update downloads the release's installer, saying how far it is (the window can be closed meanwhile: the tray icon says
 *  so), runs it and closes the app so it can be replaced (else the release's page opens). With another program in front
 *  by then, the app isn't closed under you: a note by the clock says it's downloaded, and Install (in Settings, or the
 *  tray icon's menu) does the rest. */
object Updater {
    private const val REPO = "Radon999/radon-player"
    var latest by mutableStateOf<String?>(null)
        private set
    var state by mutableStateOf("")   // as on the phone: "", "working", "confirm" (downloaded: Install does the rest), or what went wrong
        private set
    /** While it downloads: how far it is, 0 to 1 (null: not known, or being got ready) and in words. */
    var part by mutableStateOf<Float?>(null)
        private set
    var words by mutableStateOf("")
        private set
    /** For the tray icon: "Downloading Radon Player 9.2.5: 43% (42 of 97 MB)"; null with nothing going. */
    val line: String? get() = if (state == "working") "Downloading Radon Player ${latest.orEmpty()}: $words" else null
    @Volatile private var cancelled = false
    private var ready: (() -> Unit)? = null   // what Install does, once it's downloaded
    var checking by mutableStateOf(false)
        private set
    var checkError by mutableStateOf("")
        private set
    private var checkedAt = 0L
    private var page: String? = null
    private var installer: String? = null   // the release's .msi

    /** Look now (quietly) and once a day. */
    fun startTimer() {
        Thread({
            Thread.sleep(5_000)
            // At start: always says how it went (an update, or that this is the newest); then quietly once a day
            var first = true
            while (true) { val q = !first; first = false
                Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { check(quiet = q, announce = true) }; Thread.sleep(24 * 3600_000L) }
        }, "update-check").apply { isDaemon = true }.start()
    }

    val version: String get() = appVersion

    fun check(quiet: Boolean = true, announce: Boolean = false) {
        if (checking) return
        checking = true
        val mine = ++checkNo
        val agent = "radon-player-pc/$version"
        val os = System.getProperty("os.name")
        // On a thread of its own, and with an end to it (as on the phone): it never waits for the app's other
        // background work, and a network that stalls can't leave "checking…" up for good
        Thread({
            val (r, e) = lookUp(agent, os)
            Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { if (mine == checkNo) checked(quiet, announce, r?.tag, r?.page, r?.file, e) }
        }, "update-look").apply { isDaemon = true }.start()
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
            kotlinx.coroutines.delay(75_000)
            if (checking && mine == checkNo) { checkNo++; checked(quiet, announce, null, null, null, java.io.IOException("no answer from GitHub")) }
        }
    }

    private var checkNo = 0   // which look this is: an answer to an older one (given up on) is dropped

    /** The newest release: its version, its page, and this system's installer in it (the .msi on Windows, the .deb on
     *  Linux; null when it isn't up yet). */
    private class Found(val tag: String?, val page: String?, val file: String?)

    /** (blocking) The newest release now, or what went wrong. */
    private fun lookUp(agent: String = "radon-player-pc/$version", os: String = System.getProperty("os.name")): Pair<Found?, Throwable?> = try {
        val rel = UpdateRules.jsonWithin("https://api.github.com/repos/$REPO/releases/latest",
            mapOf("User-Agent" to agent, "Accept" to "application/vnd.github+json"))
        val name = StartupRules.installer(rel["assets"].list.mapNotNull { it["name"].str }, os)
        Found(rel["tag_name"].str, rel["html_url"].str,
            rel["assets"].list.firstOrNull { name != null && it["name"].str == name }?.get("browser_download_url").str) to null
    } catch (e: Throwable) {
        // GitHub's list wasn't had (it answers only so many times an hour): the version from where its "latest
        // release" page sends on to, and the installer where every release has it
        runCatching { UpdateRules.latestTag(REPO) }.getOrNull()?.let { t ->
            Found(t, "https://github.com/$REPO/releases/tag/$t", UpdateRules.pcInstallerName(t, os)?.let { UpdateRules.assetUrl(REPO, t, it) }) to null
        } ?: (null to e)
    }

    /** As you tap Update: the newest release now (version, installer, page), to put in place of the one the last look
     *  found if it's newer (that look can be hours old, and a newer one out since); null if it couldn't be had. */
    private fun newestNow(): Found? = runCatching { lookUp().first }.getOrNull()?.takeIf { it.tag != null && it.file != null }

    private fun checked(quiet: Boolean, announce: Boolean, tag: String?, pageUrl: String?, file: String?, err: Throwable?) {
        checking = false
        checkedAt = System.currentTimeMillis()
        checkError = err?.let { "couldn't check: ${it.message?.take(60)}" } ?: ""
        Music.accountsVersion++
        if (err != null && !quiet) Music.toast("Couldn't check for an update (no internet?)")
        if (tag == null) return
        if (!UpdateRules.newer(tag, version)) { if (!quiet) Music.toast("No update: Radon Player $version is the newest"); return }
        latest = tag.removePrefix("v"); page = pageUrl
        installer = file
        if (announce) Music.toast("Radon Player ${latest} is out: Settings › Update")
        Music.accountsVersion++
    }

    fun checkSoon() { if (System.currentTimeMillis() - checkedAt > 600_000) check() }

    private fun show(w: String, p: Float?) { Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { if (state == "working") { words = w; part = p } } }
    private fun over(s: String) { state = s; words = ""; part = null }
    private fun failed(why: String) {
        over(why)
        if (inFront()) Music.toast(why) else SongNotes.say("Radon Player wasn't updated", why)
    }
    /** Cancel, while it downloads. */
    fun cancel() { if (state == "working") { cancelled = true; words = "Stopping…" } }
    /** One of the app's own windows is the one in use. */
    private fun inFront(): Boolean = runCatching { java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow != null }.getOrDefault(true)

    fun install() {
        if (state == "working") return
        state = "working"; cancelled = false; ready = null; words = "Starting…"; part = null
        // Looked for again first (off the screen's thread), then installed
        Music.bg({ newestNow() }) { r, _ ->
            r?.let { f ->
                val known = latest?.let { v -> installer?.let { v to it } }
                val pick = UpdateRules.toInstall(known, f.tag!!.removePrefix("v") to f.file!!)
                if (pick != null && pick.first != latest) { latest = pick.first; installer = pick.second; page = f.page }
            }
            if (cancelled) stopped() else installNow()
        }
    }
    private fun stopped() { over(""); Music.toast("The update was stopped: nothing was changed") }

    private fun installNow() {
        val file = installer
        val os = System.getProperty("os.name").lowercase()
        if (file != null && os.contains("linux")) { installOnLinux(file); return }
        if (file == null || !os.contains("win")) {
            over("")
            val url = page ?: return
            Opening.link(url)
            Music.toast("The release's page is open: run its installer (close Radon Player first)")
            return
        }
        get(file, java.io.File(System.getProperty("java.io.tmpdir"), "Radon-Player-${latest ?: "update"}.msi")) { f ->
            // The installer replaces the app; Radon Player closes so it can (start it again afterwards)
            runCatching { ProcessBuilder("msiexec", "/i", f.path, "/passive").start() }
                .onFailure { failed("Couldn't start the installer: ${it.message?.take(80)}"); return@get }
            closeApp(null)
        }
    }

    /** The file downloaded in the background, got ready (off the screen's thread), then: at once with the app in front, else
     *  as you choose Install. */
    private fun <T> get(url: String, to: java.io.File, prepare: (java.io.File) -> T, then: (T) -> Unit) {
        Thread({
            val r = runCatching {
                UpdateDownload.fetch(url, to, stop = { cancelled }) { got, total, waiting ->
                    show(if (waiting) "Waiting for the internet… " + UpdateDownload.words(got, total) else UpdateDownload.words(got, total), UpdateDownload.part(got, total)) }
                show("Getting it ready…", null)
                prepare(to).also { if (cancelled) throw UpdateDownload.Cancelled() }
            }
            Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
                r.onFailure { e -> if (e is UpdateDownload.Cancelled) stopped() else failed("Couldn't update: ${e.message?.take(120)}") }
                    .onSuccess { x ->
                        if (inFront()) { over("installing"); then(x) } else {
                            ready = { over("installing"); then(x) }; over("confirm")
                            SongNotes.say("Radon Player ${latest.orEmpty()} is downloaded", "Install it from Settings, or from this icon's menu. Radon Player closes while it goes in.")
                        }
                    }
            }
        }, "update-download").apply { isDaemon = true }.start()
    }
    private fun get(url: String, to: java.io.File, then: (java.io.File) -> Unit) = get(url, to, { it }, then)

    /** Linux: the release's .deb is downloaded to your Downloads folder and opened with the system's own installer
     *  (it asks for your password; the app can't install over itself there). If nothing opens it, its folder is shown. */
    private fun installOnLinux(url: String) {
        // A copy of the app in your own folders (unpacked from the .deb, as on a Linux with no .deb installer) is
        // updated by the app itself: the new version unpacked beside it, swapped in as the app closes, and started.
        val root = UpdateRules.ownCopyRoot(runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull()) { runCatching { java.io.File(it).canWrite() }.getOrDefault(false) }
        if (root != null) { updateOwnCopy(url, root); return }
        val dir = java.io.File(System.getProperty("user.home"), "Downloads").takeIf { it.isDirectory } ?: java.io.File(System.getProperty("java.io.tmpdir"))
        get(url, java.io.File(dir, "radon-player_${latest ?: "update"}_amd64.deb")) { f ->
            over("")
            val opened = Opening.path(f)
            if (!opened) Opening.path(f.parentFile)
            Music.toast("The update is in ${f.parentFile.name}: install ${f.name} (close Radon Player first)")
        }
    }

    /** (Linux, a copy in your own folders) Download the .deb, unpack it beside the app, and hand over to a small script
     *  that swaps it in once the app has closed and starts it again. The version in use is kept once, as <folder>.old.
     *  Nothing is touched until the new version is unpacked whole. */
    private fun updateOwnCopy(url: String, root: String) {
        val work = java.io.File("$root.update-work").apply { deleteRecursively(); mkdirs() }
        get(url, java.io.File(work, "update.deb"), {
            val fresh = java.io.File("$root.update").apply { deleteRecursively() }
            fun run(vararg cmd: String): Boolean = runCatching {
                val p = ProcessBuilder(*cmd).directory(work).redirectErrorStream(true).start()
                p.inputStream.readBytes()
                p.waitFor(180, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0
            }.getOrDefault(false)
            // A .deb is an archive holding data.tar.*: with bsdtar (libarchive), else with ar and tar
            val opened = run("bsdtar", "-xf", "update.deb") || run("ar", "x", "update.deb")
            val data = work.listFiles()?.firstOrNull { it.name.startsWith("data.tar") }
            if (!opened || data == null) error("this system can't unpack the update (it needs bsdtar, or ar and tar)")
            java.io.File(work, "data").mkdirs()
            if (!(run("bsdtar", "-xf", data.name, "-C", "data") || run("tar", "-xf", data.name, "-C", "data"))) error("the update couldn't be unpacked")
            val got = java.io.File(work, "data/opt/radon-player")
            if (!java.io.File(got, "bin/Radon Player").isFile) error("the update isn't what was expected")
            if (!got.renameTo(fresh)) error("the update couldn't be put beside the app")
            java.io.File(work, "swap.sh").apply { writeText(UpdateRules.swapScript(ProcessHandle.current().pid(), root, fresh.path)) }
        }) { script ->
            runCatching { ProcessBuilder("sh", script.path).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start() }
                .onFailure { failed("Couldn't start the update: ${it.message?.take(80)}"); return@get }
            closeApp(null)
        }
    }

    /** Install, for an update that is downloaded and waits. */
    @Suppress("UNUSED_PARAMETER")
    fun askAgain(activity: Any?) { val go = ready; ready = null; if (go != null) go() else { over(""); install() } }

    /** (the tests) As if this were the newest release: its installer [url] fetched to [to], and then done with it. */
    internal fun tryOut(version: String, url: String, to: java.io.File, then: (java.io.File) -> Unit) {
        latest = version; state = "working"; cancelled = false; ready = null; words = "Starting…"
        get(url, to, then)
    }
}
