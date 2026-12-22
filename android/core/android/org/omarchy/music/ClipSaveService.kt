package org.omarchy.music

/** (8.4.40, the owner's: "hit the save button and close the app, and it would give you a notification with a bar
 *  showing you how close it is to completion") While a lyrics card or clip with sound is being saved
 *  ([org.omarchy.music.ui.ClipSaves]), this "data sync" service keeps the app going, closed or not, with a notification
 *  whose bar shows how far it is; when it's done, a note says it's saved (or why not). A partial wake lock (at most an
 *  hour) keeps the phone working on it with the screen off. */
class ClipSaveService : android.app.Service() {
    override fun onBind(intent: android.content.Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        val ok = runCatching {
            val n = note(this, what, pct, count)
            if (android.os.Build.VERSION.SDK_INT >= 29)
                startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(ID, n)
        }
        if (ok.isFailure) { running = false; stopSelf(); return START_NOT_STICKY }
        running = true
        if (what == null) stopSelf()   // (done while the service was starting)
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }

    // Closed from the recent apps: the save goes on (the service keeps the app's process)
    override fun onTaskRemoved(rootIntent: android.content.Intent?) {}

    override fun onDestroy() { running = false; release(); super.onDestroy() }

    companion object {
        private const val CHANNEL = "clip_saving"
        private const val DONE_CHANNEL = "clip_saved"
        private const val ID = 7033
        private const val DONE_ID = 7034
        @Volatile var running = false
        @Volatile private var what: String? = null
        @Volatile private var pct: Float? = null
        @Volatile private var count = 0
        private var wake: android.os.PowerManager.WakeLock? = null

        private fun open(c: android.content.Context, id: Int) = c.packageManager.getLaunchIntentForPackage(c.packageName)
            ?.let { android.app.PendingIntent.getActivity(c, id, it, android.app.PendingIntent.FLAG_IMMUTABLE) }

        private fun note(c: android.content.Context, title: String?, p: Float?, n: Int): android.app.Notification {
            val nm = c.getSystemService(android.app.NotificationManager::class.java)
            if (nm != null && nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, "Saving lyrics cards and clips", android.app.NotificationManager.IMPORTANCE_LOW))
            val more = if (n > 1) " (${n - 1} more after it)" else ""
            return android.app.Notification.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Saving “${title ?: "a clip"}”")
                .setContentText((if (p == null) "Making it…" else "${(p * 100).toInt()}% made") + more + ". You can close the app.")
                .setProgress(100, ((p ?: 0f) * 100).toInt(), p == null)
                .setOnlyAlertOnce(true).setOngoing(true).apply { open(c, ID)?.let { setContentIntent(it) } }.build()
        }

        private fun release() { runCatching { wake?.takeIf { it.isHeld }?.release() }; wake = null }

        /** title: the one being made (null: none left); p: how far (0 to 1, null: not known); n: how many to go;
         *  done: what to say when one has finished. */
        @Synchronized fun keep(title: String?, p: Float?, n: Int, done: String? = null) {
            val c = Music.ctx
            val nm = c.getSystemService(android.app.NotificationManager::class.java)
            if (done != null) runCatching {
                if (nm != null && nm.getNotificationChannel(DONE_CHANNEL) == null)
                    nm.createNotificationChannel(android.app.NotificationChannel(DONE_CHANNEL, "Lyrics cards and clips saved", android.app.NotificationManager.IMPORTANCE_DEFAULT))
                nm?.notify(DONE_ID, android.app.Notification.Builder(c, DONE_CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(if (done.startsWith("Couldn't")) "Not saved" else "Saved")
                    .setContentText(done).setStyle(android.app.Notification.BigTextStyle().bigText(done))
                    .setAutoCancel(true).apply { open(c, DONE_ID)?.let { setContentIntent(it) } }.build())
            }
            val was = Triple(what, pct, count)
            what = title; pct = p; count = n
            if (title == null) {
                release()
                if (running) runCatching { c.stopService(android.content.Intent(c, ClipSaveService::class.java)) }
                return
            }
            if (wake == null) runCatching {
                wake = (c.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager)
                    .newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "RadonPlayer:clip").apply { setReferenceCounted(false); acquire(60 * 60_000L) }
            }
            if (running) {
                if (Triple(title, p, n) != was) runCatching { nm?.notify(ID, note(c, title, p, n)) }
                return
            }
            runCatching { c.startForegroundService(android.content.Intent(c, ClipSaveService::class.java)) }
        }
    }
}
