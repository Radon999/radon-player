package org.omarchy.music

import android.app.Notification
import android.app.NotificationManager

/** (8.4.24, the owner's) Android Auto started, the music is playing, and Android Auto never reached the app: it doesn't
 *  list it (Unknown sources off, see [AndroidAutoRules]). A notification says the steps, once each time Android Auto
 *  starts, and Settings › Problems notes it. */
object AutoHint {
    private const val CHANNEL = "android_auto_setup"
    private const val ID = 4712
    @Volatile var reached = false          // Android Auto has connected to the app since it started
    @Volatile private var told = false
    private val h by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val check = Runnable { look() }

    /** Android Auto came or went (Platform's watcher). */
    fun projecting(on: Boolean) {
        h.removeCallbacks(check)
        if (!on) { reached = false; told = false; return }
        h.postDelayed(check, AndroidAutoRules.WAIT_MS)
    }

    /** Android Auto connected to the app (Car's session). */
    fun reachedNow() {
        reached = true
        h.removeCallbacks(check)
        runCatching { Music.ctx.getSystemService(NotificationManager::class.java)?.cancel(ID) }
    }

    private fun look() {
        val playing = runCatching { !Music.paused }.getOrDefault(false)
        if (!AndroidAutoRules.shouldTell(Outputs.carProjecting, playing, reached, told)) {
            // not playing yet: looked at again in a while (it may start playing on the way)
            if (Outputs.carProjecting && !reached && !told && !playing) h.postDelayed(check, AndroidAutoRules.WAIT_MS)
            return
        }
        told = true
        runCatching { Crashes.note("Android Auto is on but hasn't reached Radon Player: its Unknown sources setting is likely off (the steps are in Settings › Android Auto setup)") }
        runCatching {
            val c = Music.ctx
            val nm = c.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, "Android Auto setup", NotificationManager.IMPORTANCE_DEFAULT))
            val n = Notification.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("Android Auto can't see Radon Player")
                .setContentText("Turn on Unknown sources in Android Auto's developer settings")
                .setStyle(Notification.BigTextStyle().bigText(
                    "Android Auto only lists apps not from the Play Store with its Unknown sources setting on (resetting Android Auto turns it off).\n" +
                        AndroidAutoRules.STEPS))
                .setAutoCancel(true).build()
            nm.notify(ID, n)
        }
    }
}
