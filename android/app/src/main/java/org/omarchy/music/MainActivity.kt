package org.omarchy.music

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import org.omarchy.music.ui.App
import org.omarchy.music.ui.MiniPlayer
import org.omarchy.music.ui.OmarchyTheme
import org.omarchy.music.ui.remakeScreen

/** The window. Connecting to the playback service starts it; the music itself lives in [Music]. */
class MainActivity : ComponentActivity() {
    private var controller: ListenableFuture<MediaController>? = null

    /** Size of everything (Settings › General): this screen is given a density that much bigger or smaller, so the
     *  app's text and everything else, its boxes and menus too, come out at that size. */
    override fun attachBaseContext(base: Context) {
        val f = runCatching { UiSizeRules.factor(Prefs.text(UiSizeRules.PREF)) }.getOrDefault(1f)
        val sized = if (f == 1f) base else runCatching {
            val c = Configuration(base.resources.configuration)
            c.densityDpi = (c.densityDpi * f).toInt()
            base.createConfigurationContext(c)
        }.getOrDefault(base)
        super.attachBaseContext(sized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        watchScreens(application)   // whether the app is on the screen, for the timers that only serve it (AppVisible)
        if (MusicApp.safeMode) { showCrash(); return }
        remakeScreen = { runCatching { recreate() } }
        // The volume buttons are the music's here, always: with bit-perfect streaming straight to a USB DAC Android hears
        // nothing playing, and they changed the ringer instead of the music (and the DAC)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        ScreenRate.attach(window)   // Settings › Smoothest screen: the screen's highest refresh rate, if you chose it
        // (Notifications, with everything else that needs leave, are asked for by the screens as they start: StartupPermissions.)
        GalleryHook.attach(this)   // (a test build only: the website's pictures of the phone)
        shared(intent)
        if (savedInstanceState == null) HomeWidgets.asked(this, intent)   // a home screen widget's place, or its music to start
        ContextCompat.registerReceiver(this, miniButtons, android.content.IntentFilter(MINI),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        setContent { OmarchyTheme { if (mini) MiniPlayer() else App() } }
    }

    /** The last start crashed: its report, to copy or share, and Try again (a fresh start). */
    private fun showCrash() {
        val text = runCatching { java.io.File(filesDir, "problems.txt").readText() }.getOrDefault("(no report)")
        val pad = (16 * resources.displayMetrics.density).toInt()
        fun button(label: String, go: () -> Unit) = android.widget.Button(this).apply { this.text = label; setOnClickListener { go() } }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad * 2)
            setBackgroundColor(Color.rgb(18, 18, 18))
        }
        col.addView(TextView(this).apply {
            this.text = "Radon Player closed while starting. Send this report so it can be fixed, then Try again."
            setTextColor(Color.WHITE); textSize = 17f; setPadding(0, 0, 0, pad)
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(button("Share") {
            runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Radon Player crash").putExtra(Intent.EXTRA_TEXT, text), "Send the report")) }
        })
        row.addView(button("Copy") {
            (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("Radon Player crash", text))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        })
        row.addView(button("Try again") { finishAffinity(); android.os.Process.killProcess(android.os.Process.myPid()) })
        col.addView(row)
        col.addView(android.widget.ScrollView(this).apply {
            addView(TextView(this@MainActivity).apply {
                this.text = text; setTextColor(Color.LTGRAY); textSize = 12f; setTextIsSelectable(true)
                typeface = android.graphics.Typeface.MONOSPACE; setPadding(0, pad, 0, 0)
            })
        }, LinearLayout.LayoutParams(-1, -1))
        setContentView(col)
    }

    override fun onDestroy() {
        controller?.let { MediaController.releaseFuture(it) }
        controller = null
        runCatching { unregisterReceiver(miniButtons) }
        super.onDestroy()
    }

    // ---- the mini player: Android's picture in picture, with previous, play/pause and next ----
    private val miniButtons = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.getStringExtra("do")) {
                "prev" -> Music.previous()
                "play" -> Music.togglePause()
                "next" -> Music.next()
            }
        }
    }

    private fun miniParams(): PictureInPictureParams {
        fun act(icon: Int, title: String, what: String, code: Int) = android.app.RemoteAction(
            android.graphics.drawable.Icon.createWithResource(this, icon), title, title,
            PendingIntent.getBroadcast(this, code, Intent(MINI).setPackage(packageName).putExtra("do", what),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        return PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(1, 1)).setActions(listOf(
            act(android.R.drawable.ic_media_previous, "Previous", "prev", 1),
            if (Music.paused) act(android.R.drawable.ic_media_play, "Play", "play", 2) else act(android.R.drawable.ic_media_pause, "Pause", "play", 2),
            act(android.R.drawable.ic_media_next, "Next", "next", 3))).build()
    }

    /** Into the mini player (from the menu). */
    fun enterMini() {
        runCatching { enterPictureInPictureMode(miniParams()) }.onFailure { Music.toast("This phone doesn't offer a mini player (picture in picture)") }
    }

    /** Its play/pause button, as things stand. */
    fun updateMini() { if (mini) runCatching { setPictureInPictureParams(miniParams()) } }

    override fun onPictureInPictureModeChanged(isIn: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isIn, newConfig)
        mini = isIn
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (MusicApp.safeMode) return
        shared(intent)
        HomeWidgets.asked(this, intent)
    }

    private fun shared(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) i.getStringExtra(Intent.EXTRA_TEXT)?.let { Music.shared = it }
    }

    /** The volume buttons, while the phone is the desktop's remote: the desktop's volume, playing or not
     *  (Android itself hands them to the desktop only while it plays). */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (MusicApp.safeMode) return super.dispatchKeyEvent(event)
        if ((up || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) && Remote.hasVolume) {
            if (event.action == KeyEvent.ACTION_DOWN) Remote.stepVolume(up)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        if (MusicApp.safeMode) return
        visible = true
        Updater.resumed(this)
        Music.resumed++
        if (DjDirector.hearing == 0) Voice.unquiet()   // (9.0.2) sounds left quiet by a listening that never ended
        runCatching { WakeWord.sync() }   // (8.4.33) hands-free: Android only lets the microphone's service start now
        Remote.offerFromDesktop()
        // Playing with notifications off: no player in the notification shade. Say so once, and where to turn them on.
        if (!Music.paused && Music.current() != null && !Music.notificationsOn() && !Prefs.on(Prefs.NOTIF_HINTED)) {
            Prefs.set(Prefs.NOTIF_HINTED, true)
            Music.toast("Notifications are off, so the player isn't in your notifications: Settings › General › Notifications")
        }
    }

    override fun onPause() {
        visible = false
        super.onPause()
    }

    companion object {
        @Volatile var visible = false   // on screen: Android lets it open the installer's question
        var mini by androidx.compose.runtime.mutableStateOf(false)   // in the mini player (picture in picture)
        const val MINI = "org.omarchy.music.MINI"

        private var watchingScreens = false
        /** Whether the app is on the screen ([AppVisible]): while any of its screens is started, this one (the mini
         *  player too) or the lock screen player. Followed from here, before this screen's own start, so it is counted. */
        fun watchScreens(app: Application) {
            if (watchingScreens) return
            watchingScreens = true
            val started = HashSet<Int>()   // (by identity: no screen is held on to)
            app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityStarted(a: Activity) { started += System.identityHashCode(a); AppVisible.set(true) }
                override fun onActivityStopped(a: Activity) { started -= System.identityHashCode(a); AppVisible.set(started.isNotEmpty()) }
                override fun onActivityCreated(a: Activity, b: Bundle?) {}
                override fun onActivityResumed(a: Activity) {}
                override fun onActivityPaused(a: Activity) {}
                override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
                override fun onActivityDestroyed(a: Activity) {}
            })
        }
    }

    override fun onStart() {
        super.onStart()
        if (MusicApp.safeMode) return
        // Connected to the music's service while the window exists (not just while it's on screen): going to the home
        // screen or another app never leaves the service with nobody connected, so the music carries on.
        if (controller == null)
            controller = MediaController.Builder(this, SessionToken(this, ComponentName(this, MusicService::class.java))).buildAsync()
    }

    override fun onStop() {
        if (MusicApp.safeMode) { super.onStop(); return }
        // Leaving the phone with the music stopped: the PC can carry on from here (Continue where you left off).
        if (Music.paused && Prefs.on(Prefs.CONTINUE)) runCatching { Music.current()?.let { Remote.handoff(it, Music.position) } }
        super.onStop()
    }
}
