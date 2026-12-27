package org.omarchy.music

/** (9.0.5, the owner's) A notification that a song that waited to be deleted is really gone, as a saved lyrics card's:
 *  no bar, gone with a swipe or a tap (the app opens). */
object SongNotes {
    private const val CHANNEL = "songs_deleted"
    private const val FIRST = 7040
    private var n = 0

    @Synchronized fun say(title: String, text: String) {
        runCatching {
            val c = Music.ctx
            val nm = c.getSystemService(android.app.NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, "Songs deleted", android.app.NotificationManager.IMPORTANCE_DEFAULT))
            val id = FIRST + n++ % 10   // (the last few each keep their own)
            nm.notify(id, android.app.Notification.Builder(c, CHANNEL).setSmallIcon(android.R.drawable.ic_menu_delete)
                .setContentTitle(title).setContentText(text).setStyle(android.app.Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                .apply { c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                    setContentIntent(android.app.PendingIntent.getActivity(c, FIRST, it, android.app.PendingIntent.FLAG_IMMUTABLE)) } }.build())
        }.onFailure { logWarn("the deleted note", it) }
    }
}
