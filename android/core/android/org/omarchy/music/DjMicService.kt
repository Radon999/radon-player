package org.omarchy.music

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent

/** (8.4, the owner's) Answering the DJ by voice with another app in front (a map, say). Android lets an app use the
 *  microphone from the background only while it runs a "microphone" foreground service that started while the app
 *  was on screen; there is no "allow all the time" permission for it. This is that service: it records nothing itself
 *  (the microphone is only used for the few seconds after the DJ asks something, with a beep first), it shows a quiet
 *  notification saying why it's there, and it stops when the DJ stops or Answer by voice is switched off. */
class DjMicService : android.app.Service() {
    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ok = runCatching {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm != null && nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(android.app.NotificationChannel(CHANNEL, "The DJ listening for your answers and Hey DJ",
                    NotificationManager.IMPORTANCE_MIN))
            val open = packageManager.getLaunchIntentForPackage(packageName)
            val pi = open?.let { PendingIntent.getActivity(this, ID, it, PendingIntent.FLAG_IMMUTABLE) }
            val n = android.app.Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle(if (WakeWord.listens) "Listening for “Hey DJ, listen”" else "The DJ can hear your answers")
                .setContentText(if (WakeWord.listens) "Heard on the phone itself: nothing is recorded or sent. Off: DJ tab › Hands-free."
                    else "Only for a few seconds after it asks you something, with a beep first. Off: DJ tab › Answer by voice.")
                .setOngoing(true).apply { if (pi != null) setContentIntent(pi) }.build()
            if (android.os.Build.VERSION.SDK_INT >= 30)
                startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(ID, n)
        }
        // Android said no (the app wasn't on screen, or no microphone permission): nothing changes, the DJ just can't
        // hear an answer while another app is in front
        if (ok.isFailure) { running = false; stopSelf(); return START_NOT_STICKY }
        running = true
        return START_NOT_STICKY
    }

    override fun onDestroy() { running = false; super.onDestroy() }

    companion object {
        private const val CHANNEL = "dj_answer"
        private const val ID = 7031
        @Volatile var running = false

        /** On (the DJ playing with Answer by voice on, best while the app is on screen) or off. */
        fun keep(on: Boolean) {
            val c = Music.ctx
            val i = Intent(c, DjMicService::class.java)
            if (!on) { if (running) runCatching { c.stopService(i) }; running = false; return }
            if (running) return
            val allowed = c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!allowed) return
            runCatching { c.startForegroundService(i) }   // refused from the background: tried again when the app is next opened
        }
    }
}
