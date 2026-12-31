package org.omarchy.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager

/** (The owner's: "when you update the app, just like with lyrics cards in the background, it has a bar and can do it in the
 *  background, even if another app is taking the front") While the new version is downloaded ([Updater]), this "data sync"
 *  service keeps the app going, in front or not, closed or not, with a notification whose bar shows how far it is. When
 *  it's there and the app isn't on the screen, another says so, and tapping it brings Android's own "update this app?". A
 *  partial wake lock (at most an hour) keeps the phone at it with the screen off. As ClipSaveService does for a card. */
class UpdateService : android.app.Service() {
    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ok = runCatching {
            val n = note(this, what?.first.orEmpty(), what?.second)
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(ID, n)
        }
        if (ok.isFailure) { running = false; stopSelf(); return START_NOT_STICKY }
        running = true
        if (what == null) stopSelf()   // (done while the service was starting)
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }
    override fun onTaskRemoved(rootIntent: Intent?) {}   // closed from the recent apps: the download goes on
    override fun onDestroy() { running = false; release(); super.onDestroy() }

    companion object {
        private const val CHANNEL = "app_updating"
        private const val READY_CHANNEL = "app_update_ready"
        private const val ID = 7041
        private const val READY_ID = 7042
        @Volatile private var running = false
        @Volatile private var what: Pair<String, Float?>? = null
        private var wake: PowerManager.WakeLock? = null

        private fun nm(c: Context) = c.getSystemService(NotificationManager::class.java)
        private fun open(c: Context, id: Int): PendingIntent? = c.packageManager.getLaunchIntentForPackage(c.packageName)
            ?.let { PendingIntent.getActivity(c, id, it, PendingIntent.FLAG_IMMUTABLE) }
        private fun release() { runCatching { wake?.takeIf { it.isHeld }?.release() }; wake = null }

        private fun note(c: Context, words: String, p: Float?): Notification {
            nm(c)?.let { if (it.getNotificationChannel(CHANNEL) == null) it.createNotificationChannel(NotificationChannel(CHANNEL, "Updating Radon Player", NotificationManager.IMPORTANCE_LOW)) }
            return Notification.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Downloading Radon Player ${Updater.latest.orEmpty()}").setContentText(words)
                .setProgress(100, ((p ?: 0f) * 100).toInt(), p == null)
                .setOnlyAlertOnce(true).setOngoing(true).apply {
                    // (at once: Android else keeps such a notification back for its first 10 seconds)
                    if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                    open(c, ID)?.let { setContentIntent(it) }
                }.build()
        }

        /** How far it is, in words and as a part (null: not known); words null: over. */
        @Synchronized fun keep(words: String?, p: Float?) {
            what = words?.let { it to p }
            val c = runCatching { Music.ctx }.getOrNull() ?: return   // (safe mode)
            if (words == null) {
                release()
                if (running) runCatching { c.stopService(Intent(c, UpdateService::class.java)) }
                return
            }
            nm(c)?.cancel(READY_ID)
            if (wake == null) runCatching {
                wake = (c.getSystemService(Context.POWER_SERVICE) as PowerManager)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RadonPlayer:update").apply { setReferenceCounted(false); acquire(60 * 60_000L) }
            }
            if (running) runCatching { nm(c)?.notify(ID, note(c, words, p)) }
            else runCatching { c.startForegroundService(Intent(c, UpdateService::class.java)) }
        }

        /** Said while the app isn't on the screen: the new version is there ([ask]: Android's question, which a tap brings), or it
         *  couldn't be had ([wrong]). version: kept with the note, so it goes once that version is in ([tidy]). */
        fun say(version: String, ask: Intent?, wrong: String = "") = runCatching {
            val c = Music.ctx; val nm = nm(c) ?: return@runCatching
            if (nm.getNotificationChannel(READY_CHANNEL) == null)
                nm.createNotificationChannel(NotificationChannel(READY_CHANNEL, "An update is ready to install", NotificationManager.IMPORTANCE_HIGH))
            val tap = ask?.let { PendingIntent.getActivity(c, READY_ID, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) } ?: open(c, READY_ID)
            val words = if (ask != null) "Tap to install it. The music stops while it goes in." else wrong
            nm.notify(READY_ID, Notification.Builder(c, READY_CHANNEL).setSmallIcon(if (ask != null) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
                .setContentTitle(if (ask != null) "Radon Player $version is downloaded" else "Radon Player wasn't updated")
                .setContentText(words).setStyle(Notification.BigTextStyle().bigText(words)).setAutoCancel(true)
                .addExtras(android.os.Bundle().apply { putString("version", version) }).apply { tap?.let { setContentIntent(it) } }.build())
        }
        /** Whether you'd see any of these (notifications are on for the app). */
        fun seen(): Boolean = runCatching { nm(Music.ctx)?.areNotificationsEnabled() }.getOrNull() ?: true
        /** Answered, or another try: the note goes. */
        fun unsay() { runCatching { nm(Music.ctx)?.cancel(READY_ID) } }
        /** At the start: a note for a version that is in by now goes; one still to install stays. */
        fun tidy(c: Context, version: String) { runCatching {
            nm(c)?.activeNotifications?.firstOrNull { it.id == READY_ID }?.let { n -> if (!UpdateRules.newer(n.notification.extras.getString("version").orEmpty(), version)) nm(c)?.cancel(READY_ID) } } }
    }
}
