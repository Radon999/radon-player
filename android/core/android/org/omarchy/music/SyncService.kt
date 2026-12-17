package org.omarchy.music

/** (8.4.17, the owner's: "if I start a sync and then go to a different app, say my GPS or map, the sync can still go
 *  on in the background") Android pauses an app that's out of sight, and its sync with it (unless music was playing,
 *  which keeps the app awake already). While a sync runs, this "data sync" service keeps the app going, with a quiet
 *  notification saying what the sync is doing; it goes the moment the sync is done, cancelled or failed. A partial
 *  wake lock (at most half an hour) keeps the phone working on it with the screen off. */
class SyncService : android.app.Service() {
    override fun onBind(intent: android.content.Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        val ok = runCatching {
            val n = note(this, text)
            if (android.os.Build.VERSION.SDK_INT >= 29)
                startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(ID, n)
        }
        if (ok.isFailure) { running = false; stopSelf(); return START_NOT_STICKY }
        running = true
        if (text == null) stopSelf()   // (the sync ended while the service was starting)
        return START_NOT_STICKY
    }

    // Android 15 gives a data sync service at most 6 hours a day: far past any sync, but it's let go cleanly if asked
    override fun onTimeout(startId: Int, fgsType: Int) { stopSelf() }

    override fun onDestroy() { running = false; release(); super.onDestroy() }

    companion object {
        private const val CHANNEL = "sync_running"
        private const val ID = 7032
        @Volatile var running = false
        @Volatile private var text: String? = null
        private var wake: android.os.PowerManager.WakeLock? = null

        private fun note(c: android.content.Context, what: String?): android.app.Notification {
            val nm = c.getSystemService(android.app.NotificationManager::class.java)
            if (nm != null && nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, "Syncing with your PC", android.app.NotificationManager.IMPORTANCE_LOW))
            val open = c.packageManager.getLaunchIntentForPackage(c.packageName)
            val pi = open?.let { android.app.PendingIntent.getActivity(c, ID, it, android.app.PendingIntent.FLAG_IMMUTABLE) }
            return android.app.Notification.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("Syncing with your PC")
                .setContentText(what ?: "Syncing…")
                .setStyle(android.app.Notification.BigTextStyle().bigText(what ?: "Syncing…"))
                .setOnlyAlertOnce(true).setOngoing(true).apply { if (pi != null) setContentIntent(pi) }.build()
        }

        private fun release() { runCatching { wake?.takeIf { it.isHeld }?.release() }; wake = null }

        /** What the sync is doing now (its line in Settings › Remote & sync); null: no sync going. */
        @Synchronized fun keep(what: String?) {
            val c = Music.ctx
            val was = text
            text = what
            if (what == null) {
                release()
                if (running) runCatching { c.stopService(android.content.Intent(c, SyncService::class.java)) }
                return
            }
            if (wake == null) runCatching {
                wake = (c.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager)
                    .newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "RadonPlayer:sync").apply { setReferenceCounted(false); acquire(30 * 60_000L) }
            }
            if (running) {
                if (what != was) runCatching { c.getSystemService(android.app.NotificationManager::class.java)?.notify(ID, note(c, what)) }
                return
            }
            // (Android won't start it from the background: an automatic sync then goes on only while it can, as before)
            runCatching { c.startForegroundService(android.content.Intent(c, SyncService::class.java)) }
        }
    }
}
