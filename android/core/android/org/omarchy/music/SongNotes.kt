package org.omarchy.music

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent

/** (9.0.5, the owner's) A notification that a song that waited to be deleted is really gone, as a saved lyrics card's:
 *  no bar, gone with a swipe or a tap (the app opens). (9.1.6) And the one that many songs have no mood example yet, a
 *  kind of its own, so either can be turned off in Android's settings. */
object SongNotes {
    private const val CHANNEL = "songs_deleted"
    private const val EXAMPLES_CHANNEL = "mood_examples"
    private const val FIRST = 7040
    private const val EXAMPLES_ID = 7051   // (one of it at a time: a newer count takes the older one's place)
    /** What a note is of. */
    const val DELETED = "deleted"
    const val EXAMPLES = "examples"
    private var n = 0

    @Synchronized fun say(title: String, text: String, kind: String = DELETED) {
        runCatching {
            val c = Music.ctx
            val nm = c.getSystemService(NotificationManager::class.java) ?: return
            val examples = kind == EXAMPLES
            val channel = if (examples) EXAMPLES_CHANNEL else CHANNEL
            if (nm.getNotificationChannel(channel) == null)
                nm.createNotificationChannel(android.app.NotificationChannel(channel, if (examples) "Songs without a mood example" else "Songs deleted", NotificationManager.IMPORTANCE_DEFAULT))
            val id = if (examples) EXAMPLES_ID else FIRST + n++ % 10   // (the last few each keep their own)
            nm.notify(id, Notification.Builder(c, channel).setSmallIcon(if (examples) android.R.drawable.ic_dialog_info else android.R.drawable.ic_menu_delete)
                .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                .apply { c.packageManager.getLaunchIntentForPackage(c.packageName)?.let {
                    setContentIntent(PendingIntent.getActivity(c, FIRST, it, PendingIntent.FLAG_IMMUTABLE)) } }.build())
        }.onFailure { logWarn("a note ($kind)", it) }
    }
}
