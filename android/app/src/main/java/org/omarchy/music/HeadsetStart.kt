package org.omarchy.music

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.KeyEvent

/** (9.2.4) Always show the player notification: a headphone button pressed after Android closed the app. Android hands it
 *  to the last music player that was used, if that player has a receiver for it: this one, there only while the switch is
 *  on (with it off, a button never starts the app, as before). The music is started as a widget's Play starts it. */
class HeadsetStart : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        @Suppress("DEPRECATION") val key = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return
        if (key.action != KeyEvent.ACTION_DOWN || key.repeatCount > 0) return
        val what = KeepReadyRules.button(key.keyCode) ?: return
        Music.init(ctx)
        if (!Prefs.on(Prefs.KEEP_READY)) return
        SoundLog.note("a button outside the app with the app closed: the music is started")
        WidgetStart.request(ctx, what)
    }

    companion object {
        /** There or not, as the switch stands. Before the media session is made: it looks for the receiver then. */
        fun apply(ctx: Context) {
            runCatching {
                val c = ComponentName(ctx, HeadsetStart::class.java)
                val want = if (Prefs.on(Prefs.KEEP_READY)) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                val pm = ctx.packageManager
                val now = pm.getComponentEnabledSetting(c)
                if (now == want || (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && want == PackageManager.COMPONENT_ENABLED_STATE_DISABLED)) return
                pm.setComponentEnabledSetting(c, want, PackageManager.DONT_KILL_APP)
            }.onFailure { Crashes.note("The headphone buttons' switch couldn't be set: $it") }
        }
    }
}
