package org.omarchy.music

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent

// What the widgets' own pickers share (PlaylistWidgetSetup, SwitchWidgetSetup).

/** The widget being set up; null (and the picker closed): there is none. Until [added], backing out adds no widget. */
internal fun Activity.widgetId(): Int? {
    val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
    setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
    if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return null }
    return id
}

/** Picked: the widget is added, and the picker closes. */
internal fun Activity.added(id: Int) {
    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
    finish()
}
