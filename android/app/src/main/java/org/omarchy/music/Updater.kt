package org.omarchy.music

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/** New releases on GitHub. It looks at start, once a day and when you open the accounts
 *  menu (Check looks now); Update downloads the release's APK, in the background with a
 *  notification that shows how far it is ([UpdateService]), and hands it to Android's
 *  installer, which asks you. Android shows that question only while the app is on screen:
 *  one that comes while you're elsewhere waits in a notification to tap, and is asked when
 *  you come back (or Install). */
@SuppressLint("StaticFieldLeak")
object Updater {
    private const val REPO = "Radon999/radon-player"   // updates come from this one's releases
    private lateinit var ctx: Context
    var latest by mutableStateOf<String?>(null)   // the newer release ("1.2.0"), once there is one
        private set
    var state by mutableStateOf("")               // "", "working", "confirm" (Android's question is waiting), or what went wrong
    /** While it downloads: how far it is, 0 to 1 (null: not known, or being got ready) and in words. */
    var part by mutableStateOf<Float?>(null)
        private set
    var words by mutableStateOf("")
        private set
    @Volatile private var cancelled = false
    var checking by mutableStateOf(false)
        private set
    var checkError by mutableStateOf("")
        private set
    private var checkedAt = 0.0
    private var apk: String? = null
    private var confirm: Intent? = null           // Android's "install this update?", not shown yet
    private const val TAG = "omarchy-music"

    /** The version installed, as Android has it. Not BuildConfig.VERSION_NAME: Kotlin copies that
     *  into the code that reads it, and a build that doesn't recompile that code keeps the old one
     *  (1.1.1 went out calling itself 1.1.0, so it offered itself as an update forever). */
    val version: String by lazy { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0" }

    fun init(c: Context) {
        if (::ctx.isInitialized) return
        ctx = c.applicationContext
        UpdateService.tidy(ctx, version)
        // At start: always says how it went (an update, or that this is the newest); then quietly once a day
        // (once the app itself is on the screen, 6.2.3: a start for a widget, a headset button or the player in the background
        // doesn't go to the network for it)
        Music.scope.launch { org.omarchy.music.AppVisible.awaitShown(); delay(4_000); check(quiet = false); while (true) { delay(24 * 3600_000L); check() } }
    }

    private val APK_NAMES = listOf("RadonPlayer.apk", "OmarchyMusic.apk")
    /** The release's file for Radon Player Next, the app kept on the phone: every release has it from 3.2.19. */
    private const val NEXT_NAME = "RadonPlayer-Next.apk"
    /** The newest Radon Player Next build (the test app), built from the same code as each release. */
    private const val NEXT_APK = "https://raw.githubusercontent.com/$REPO/android-work/ci/next/RadonPlayer-Next.apk"

    /** Look for a newer release (quiet: no message when there's none, as at start). */
    private var checkNo = 0   // which look this is: an answer to an older one (given up on) is dropped

    /** (blocking) The newest release now: its version and this app's file in it (null when it isn't up yet), or what went
     *  wrong. Radon Player Next (org.omarchy.music.next) takes only its own file: the release's RadonPlayer-Next.apk;
     *  else RadonPlayer.apk (from the update after 3.0.0), or its old name OmarchyMusic.apk. */
    private fun lookUp(): Triple<String?, String?, Throwable?> {
        val names = if (ctx.packageName.endsWith(".next")) listOf(NEXT_NAME) + APK_NAMES else APK_NAMES
        val agent = "omarchy-music-android/$version"
        return try {
            val rel = UpdateRules.jsonWithin("https://api.github.com/repos/$REPO/releases/latest",
                mapOf("User-Agent" to agent, "Accept" to "application/vnd.github+json"))
            val assets = rel["assets"].list
            Triple(rel["tag_name"].str, names.firstNotNullOfOrNull { n -> assets.firstOrNull { it["name"].str == n }?.get("browser_download_url").str }, null)
        } catch (e: Throwable) {
            // GitHub's list of the release's files wasn't had (it answers only so many times an hour): the version
            // from where its "latest release" page sends on to, and the app's file where every release has it
            runCatching { UpdateRules.latestTag(REPO) }.getOrNull()?.let { t -> Triple(t, UpdateRules.assetUrl(REPO, t, names[0]), null) }
                ?: Triple(null, null, e)
        }
    }

    /** Radon Player Next updates from the release's RadonPlayer-Next.apk; a release from before 3.2.19 has only the
     *  other app (org.omarchy.music), which Android won't put in its place, so then the newest Next build. */
    private fun forThisApp(url: String) = if (ctx.packageName.endsWith(".next") && !url.endsWith("/$NEXT_NAME")) NEXT_APK else url

    fun check(quiet: Boolean = true) {
        if (checking) return
        checking = true
        val mine = ++checkNo
        // On a thread of its own, and with an end to it. Before, it waited its turn among the app's background work
        // (all of it busy during a scan or a sync) with no time limit of its own, and "checking for a newer version…"
        // could stay up for good.
        Thread({
            val (t, u, e) = lookUp()
            Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { if (mine == checkNo) checked(quiet, t, u, e) }
        }, "update-check").apply { isDaemon = true }.start()
        // Whatever the network does, the looking ends
        Music.scope.launch {
            delay(75_000)
            if (checking && mine == checkNo) { checkNo++; checked(quiet, null, null, java.io.IOException("no answer from GitHub")) }
        }
    }

    private fun checked(quiet: Boolean, tag: String?, url: String?, err: Throwable?) {
        run {
            checking = false
            checkedAt = now()
            checkError = err?.let { "couldn't check: ${it.message?.take(60)}" } ?: ""
            Music.accountsVersion++
            if (err != null && !quiet) Music.toast("Couldn't check for an update (no internet?)")
            if (tag == null) return
            if (!UpdateRules.newer(tag, version)) { if (!quiet) Music.toast("No update: Radon Player $version is the newest"); return }
            if (url == null) {   // the release is still being put up: its APK comes a few minutes after
                if (!quiet) Music.toast("Radon Player ${tag.removePrefix("v")} is on its way: its Android app isn't up yet")
                Music.scope.launch { delay(5 * 60_000L); check() }
                return
            }
            if (latest != tag.removePrefix("v")) Music.toast("Radon Player ${tag.removePrefix("v")} is out: update it in Settings (⚙)")
            latest = tag.removePrefix("v")
            apk = forThisApp(url)
            Music.accountsVersion++
        }
    }

    /** Work on a thread of its own (the app's shared background workers can all be busy, and an update must not wait
     *  for them); what came of it handed back on the app's own thread. */
    private fun <T> alone(name: String, work: () -> T, done: (T?, Throwable?) -> Unit) {
        Thread({
            val r = runCatching(work)
            Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { done(r.getOrNull(), r.exceptionOrNull()) }
        }, name).apply { isDaemon = true }.start()
    }

    /** The Settings opened: look again if the last look is over ten minutes old. */
    fun checkSoon() { if (now() - checkedAt > 600) check() }

    /** The app is on screen again: ask Android's question that came while it wasn't. */
    fun resumed(activity: android.app.Activity) {
        val c = confirm ?: return
        confirm = null; UpdateService.unsay()
        runCatching { activity.startActivity(c) }.onFailure { confirm = c; android.util.Log.w(TAG, "update: can't ask", it) }
    }

    /** Install, for an update whose question is waiting. */
    fun askAgain(activity: Any?) {
        if (confirm == null) { state = ""; install(); return }
        (activity as? android.app.Activity)?.let { resumed(it) }
    }

    /** How it stands, on the screen and in the notification (the main thread). */
    private fun show(w: String, p: Float?) { if (state != "working") return; words = w; part = p; UpdateService.keep(w, p) }
    private fun showSoon(w: String, p: Float?) { Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { show(w, p) } }
    /** Cancel, while it downloads. */
    fun cancel() { if (state == "working") { cancelled = true; words = "Stopping…" } }
    private fun over(s: String) { state = s; words = ""; part = null; UpdateService.keep(null, null) }

    /** (a test build's checks) As if this were the newest release. */
    fun pretend(version: String, url: String) { latest = version; apk = url; install() }

    fun install() {
        val url = apk ?: return
        if (state == "working") return
        android.util.Log.i(TAG, "update: installing $url over $version")
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            // Android asks once whether this app may install apps; then pick Update again.
            Music.toast("Allow Radon Player to install apps, then pick Update again")
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        state = "working"; cancelled = false; confirm = null
        show("Starting…", null)
        Music.toast("Downloading the update: you can use other apps meanwhile. " +
            if (UpdateService.seen()) "A notification shows how far it is" else "Notifications are off for Radon Player, so the bar shows only here: come back to install it")
        val known = latest?.let { v -> v to url }
        alone("update-install", {
            // Looked for again as you tap Update: the newest release now, not the one the last look found (that can be
            // hours old, and a newer one out since)
            val fresh = runCatching { lookUp() }.getOrNull()?.let { (t, u, _) -> if (t != null && u != null) t.removePrefix("v") to forThisApp(u) else null }
            val (v, get) = UpdateRules.toInstall(known, fresh) ?: (version to url)
            if (v != latest) { Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { latest = v; Music.accountsVersion++ } }
            android.util.Log.i(TAG, "update: installing $v from $get")
            val file = File(ctx.cacheDir, "update.apk")
            UpdateDownload.fetch(get, file, stop = { cancelled }) { got, total, waiting ->
                showSoon(if (waiting) "Waiting for the internet… " + UpdateDownload.words(got, total) else UpdateDownload.words(got, total), UpdateDownload.part(got, total)) }
            showSoon("Getting it ready…", null)
            // Only ever this same app (same name, same package), so it installs over it and keeps your settings and
            // stats: a file for the other app (Radon Player vs Radon Player Next) is turned down here, not installed
            // beside it.
            val got = ctx.packageManager.getPackageArchiveInfo(file.path, 0)?.packageName
            if (got != null && got != ctx.packageName) { file.delete(); throw IllegalStateException("that file is for $got, not this app (${ctx.packageName}); nothing was changed") }
            if (cancelled) { file.delete(); throw UpdateDownload.Cancelled() }
            val installer = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                .apply { setAppPackageName(ctx.packageName) }
            val id = installer.createSession(params)
            installer.openSession(id).use { s ->
                s.openWrite("omarchy-music.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; s.fsync(out) }
                val done = PendingIntent.getBroadcast(ctx, id, Intent(ctx, Answer::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                s.commit(done.intentSender)
            }
            file.delete()
        }) { _, err ->
            when {
                err == null -> Unit   // Android's answer comes in a moment (Answer)
                err is UpdateDownload.Cancelled -> { over(""); Music.toast("The update was stopped: nothing was changed") }
                else -> { android.util.Log.w(TAG, "update failed", err); failed("Couldn't update: ${err.message?.take(100)}") }
            }
        }
    }

    private fun failed(why: String) {
        over(why)
        if (MainActivity.visible) Music.toast(why) else UpdateService.say(latest.orEmpty(), null, why)
    }

    /** Android's installer answers here: it wants you to confirm, or it's done, or it failed. */
    class Answer : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            android.util.Log.i(TAG, "update: installer says $status ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""}")
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    @Suppress("DEPRECATION")
                    val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
                    // Kept until it's answered: Android drops it when the app isn't on screen.
                    confirm = ask
                    over("confirm")
                    if (MainActivity.visible) runCatching { context.startActivity(ask); confirm = null }
                        .onFailure { android.util.Log.w(TAG, "update: can't ask now", it) }
                    if (confirm != null) UpdateService.say(latest.orEmpty(), ask)   // you're elsewhere: a note to tap
                }
                PackageInstaller.STATUS_SUCCESS -> { over(""); UpdateService.unsay() }
                PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                    failed("This copy is signed differently (built by hand?): uninstall it once, then install the release")
                PackageInstaller.STATUS_FAILURE_ABORTED -> { over(""); confirm = null; UpdateService.unsay() }
                else -> failed("Couldn't update: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "the installer said no"}")
            }
        }
    }
}
