package org.omarchy.music

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.ui.C
import org.omarchy.music.ui.OmarchyTheme
import org.omarchy.music.ui.T

/** (9.0, the owner's: "an Ignore Bluetooth devices switch right on my home screen") A setting's switch as a widget: one
 *  setting each, picked as the widget is added (SwitchWidgetSetup; hold the widget to pick another). A tap turns the
 *  setting on or off, as its switch in Settings does, without opening the app. Add as many as you like. */
class SwitchWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx)

    override fun onDeleted(ctx: Context, ids: IntArray) {
        Music.init(ctx)
        for (id in ids) Prefs.setText(SettingSwitchRules.widgetKey(id), "")
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action != TURN) return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        Music.init(ctx)
        val key = Prefs.text(SettingSwitchRules.widgetKey(id)).takeIf { it.isNotEmpty() } ?: return
        SettingSwitches.toggle(key)
        update(ctx)   // (every one of them: two widgets may be the same setting)
    }

    companion object {
        private const val TURN = "org.omarchy.music.switchwidget.turn"

        private fun setup(ctx: Context, id: Int) = PendingIntent.getActivity(ctx, id,
            Intent(ctx, SwitchWidgetSetup::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        fun update(ctx: Context) {
            val ids = HomeWidgets.ids(ctx, SwitchWidget::class.java)
            if (ids.isEmpty()) return
            Music.init(ctx)
            val mgr = AppWidgetManager.getInstance(ctx)
            for (id in ids) runCatching { mgr.updateAppWidget(id, views(ctx, id)) }
        }

        fun update(ctx: Context, id: Int) {
            Music.init(ctx)
            runCatching { AppWidgetManager.getInstance(ctx).updateAppWidget(id, views(ctx, id)) }
        }

        private fun views(ctx: Context, id: Int): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_switch)
            HomeWidgets.paint(ctx, v)
            val item = Prefs.text(SettingSwitchRules.widgetKey(id)).takeIf { it.isNotEmpty() }?.let { SettingSwitches.of(it) }
            if (item == null) {
                v.setTextViewText(R.id.wsw_name, "Tap to pick a setting")
                v.setTextViewText(R.id.wsw_state, "…")
                HomeWidgets.choice(v, R.id.wsw_state, false)
                v.setOnClickPendingIntent(R.id.wsw_main, setup(ctx, id))
                return v
            }
            val on = runCatching { item.get() }.getOrDefault(false)
            v.setTextViewText(R.id.wsw_name, item.name)
            v.setTextViewText(R.id.wsw_state, SettingSwitchRules.state(on))
            HomeWidgets.choice(v, R.id.wsw_state, on)
            v.setOnClickPendingIntent(R.id.wsw_main, HomeWidgets.tap(ctx, SwitchWidget::class.java, TURN, id) { putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id) })
            return v
        }
    }
}

/** The setting's picker: shown as the widget is added (and when it's set up again): every setting that is a switch. */
class SwitchWidgetSetup : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))   // backed out of: no widget is added
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        Music.init(this)
        enableEdgeToEdge()
        setContent {
            OmarchyTheme {
                val groups = SettingSwitches.all().groupBy { it.group }
                Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding()) {
                    Text("Pick a setting", style = T.head, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp))
                    Text("A tap on the widget turns it on or off, without opening the app. Add the widget again for another setting.", style = T.sub,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                    LazyColumn(Modifier.fillMaxSize()) {
                        groups.forEach { (group, items) ->
                            item(key = "g:$group") { Text(group.uppercase(), style = T.sub, modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp)) }
                            items.forEach { s ->
                                item(key = s.key) {
                                    Row(Modifier.fillMaxWidth().clickable { pick(id, s.key) }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                                        Text(s.name, style = T.body, modifier = Modifier.weight(1f))
                                        Text(SettingSwitchRules.state(runCatching { s.get() }.getOrDefault(false)), style = T.sub)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun pick(id: Int, key: String) {
        Prefs.setText(SettingSwitchRules.widgetKey(id), key)
        SwitchWidget.update(this, id)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }
}
