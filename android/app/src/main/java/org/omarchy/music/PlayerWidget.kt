package org.omarchy.music

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** The home screen widget: like Now playing. The song and its cover, shuffle, previous, play, next and repeat, then
 *  the queue (or the cover, big, or your queues), and Song / Queue / Queues / Open at the bottom. A song up next has
 *  ▲ and ▼ to move it a place (Now playing's queue is dragged; a home screen widget can't be), and Queues (there
 *  when you have more than one) lists them all: a tap goes back to one where you left it. Its background is the cover's main colour,
 *  a little see-through (widgets can't blur). Kept up to date by the music's service (see HomeWidgets.follow). While the
 *  phone is the PC's remote it shows the PC's song and queue, as Now playing does. */
class PlayerWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = update(ctx)

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        val act = intent.action ?: return
        if (!act.startsWith(PREFIX)) return
        // ↑: the queue back at its top (a home screen widget can't tell how far it's scrolled, so the button is always there)
        if (act == TOP) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(android.content.ComponentName(ctx, PlayerWidget::class.java))
            runCatching { mgr.partiallyUpdateAppWidget(ids, RemoteViews(ctx.packageName, R.layout.widget_player).apply { setScrollPosition(R.id.w_queue, 0) }) }
            return
        }
        Music.init(ctx)
        // Nothing loaded to play (the music's service gone, the app closed): Play, Next, Previous and a tap in the queue
        // start the music without opening the app, as the DJ widget does (WidgetStart); before, the first tap did nothing
        val idle = Music.player == null && !Remote.active
        when (act) {
            PREV -> if (idle) WidgetStart.request(ctx, "prev") else Music.previous()
            NEXT -> if (idle) WidgetStart.request(ctx, "next") else Music.next()
            PLAY -> if (idle) WidgetStart.request(ctx, "resume") else Music.togglePause()
            SHUFFLE -> Music.shuffle()
            REPEAT -> Music.cycleRepeat()
            SONG -> Prefs.setText(MODE, "song")
            QUEUE -> Prefs.setText(MODE, "queue")
            QUEUES -> Prefs.setText(MODE, "queues")
            PLAY_AT -> rowTapped(ctx, intent, idle)
            // The volume row: the media volume a step down or up (as the volume keys do, without their panel)
            VOL_DOWN, VOL_UP -> (ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).adjustStreamVolume(
                android.media.AudioManager.STREAM_MUSIC, if (act == VOL_UP) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, 0)
        }
        HomeWidgets.updateAll(ctx)   // (this one, and the others that have these buttons)
    }

    /** A tap in the list. One of your queues: back to it, where you left it (its ▲ or ▼: a place up or down among
     *  them). A song up next: played from there, or with its ▲ or ▼ moved a place, never above the song playing. */
    private fun rowTapped(ctx: Context, intent: Intent, idle: Boolean) {
        val move = intent.getIntExtra("move", 0)
        val queue = intent.getStringExtra("queue")
        if (queue != null) {
            if (Remote.active || Music.queues.none { it.id == queue }) return
            if (move != 0) { Music.moveQueue(queue, move); return }
            Prefs.setText(MODE, "queue")   // back to its songs
            if (idle) WidgetStart.request(ctx, PhoneWidgetRules.queue(queue)) else Music.switchQueue(queue)
            return
        }
        val at = queueAt(intent) ?: return
        if (move != 0) {
            if (Remote.active) return   // (the PC's queue isn't put in order from here: as Now playing's)
            PhoneWidgetRules.moveTo(at, move, Music.index, Music.queue.size)?.let { Music.moveInQueue(at, it) }
        } else if (idle) WidgetStart.request(ctx, "at:$at") else Music.playIndex(at)
    }

    /** The queue's place of the song tapped: the row's place, if that song is still there (the queue unchanged since the
     *  list was drawn), else where the song is now; null if it's gone. */
    private fun queueAt(i: Intent): Int? {
        val at = i.getIntExtra("at", -1)
        val id = i.getStringExtra("id") ?: return at.takeIf { it >= 0 }
        val q = Music.shownQueue()
        if (q.getOrNull(at)?.id == id) return at
        return q.indexOfFirst { it.id == id }.takeIf { it >= 0 }
    }

    companion object {
        private const val PREFIX = "org.omarchy.music.widget."
        const val PREV = PREFIX + "prev"; const val NEXT = PREFIX + "next"; const val PLAY = PREFIX + "play"
        const val SHUFFLE = PREFIX + "shuffle"; const val REPEAT = PREFIX + "repeat"
        const val SONG = PREFIX + "song"; const val QUEUE = PREFIX + "queue"; const val PLAY_AT = PREFIX + "at"
        const val QUEUES = PREFIX + "queues"
        const val VOL_DOWN = PREFIX + "voldown"; const val VOL_UP = PREFIX + "volup"
        const val TOP = PREFIX + "top"
        private const val MODE = "widget_mode"

        /** What the list shows: the songs up next ("queue"), your queues ("queues": only while there are others to go
         *  to, and never the PC's from its remote), or nothing (the cover, big: "song"). */
        internal fun mode(): String = Prefs.text(MODE, "queue").let { if (it == "queues" && !hasQueues()) "queue" else it }
        internal fun hasQueues() = !Remote.active && Music.queues.isNotEmpty()

        internal fun pi(ctx: Context, action: String, code: Int) = PendingIntent.getBroadcast(ctx, code,
            Intent(ctx, PlayerWidget::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** Every widget on the home screen, as things stand (any thread). */
        fun update(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(ctx, PlayerWidget::class.java)) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val t = Music.shownTrack()
            val paused = if (Remote.active) Remote.status.paused else Music.paused
            val repeat = if (Remote.active) Remote.status.repeat else Music.repeat
            val fg = HomeWidgets.ink()   // white, or the look's writing (Widgets in the app's look)
            val mode = mode()
            val v = RemoteViews(ctx.packageName, R.layout.widget_player)
            HomeWidgets.paint(ctx, v)   // the rounded background, in the cover's colour (HomeWidgets)
            HomeWidgets.volume(ctx, v)   // the volume row (as every widget with play/pause has)
            v.setTextViewText(R.id.w_title, t?.title ?: "Nothing playing")
            // (8.1) the artist and the album each on their own: a tap on one opens its page in the app
            v.setTextViewText(R.id.w_artist, t?.artist?.takeIf { it.isNotEmpty() } ?: if (t == null) "Radon Player" else "")
            v.setTextViewText(R.id.w_album, t?.let { tr -> tr.album.takeIf { it.isNotEmpty() }?.let { al -> if (tr.artist.isNotEmpty()) " — $al" else al } } ?: "")
            v.setTextColor(R.id.w_album, fg)
            v.setOnClickPendingIntent(R.id.w_artist, HomeWidgets.open(ctx, if (t != null && t.artist.isNotEmpty()) "nowartist" else "player", 41))
            v.setOnClickPendingIntent(R.id.w_album, HomeWidgets.open(ctx, if (t != null && t.album.isNotEmpty()) "nowalbum" else "player", 42))
            for (id in listOf(R.id.w_title, R.id.w_artist, R.id.w_empty, R.id.w_tab_song, R.id.w_tab_queue, R.id.w_tab_queues, R.id.w_tab_open)) v.setTextColor(id, fg)
            val bmp = HomeWidgets.coverOf(ctx, t)
            if (bmp != null) { v.setImageViewBitmap(R.id.w_cover, bmp); v.setImageViewBitmap(R.id.w_big, bmp) }
            else { v.setImageViewResource(R.id.w_cover, R.drawable.ic_launcher); v.setImageViewResource(R.id.w_big, R.drawable.ic_launcher) }
            v.setImageViewResource(R.id.w_play, if (paused || t == null) R.drawable.w_play else R.drawable.w_pause)
            v.setImageViewResource(R.id.w_repeat, when (repeat) { "one" -> R.drawable.car_repeat_one; "all" -> R.drawable.car_repeat; else -> R.drawable.car_repeat_off })
            val open = PendingIntent.getActivity(ctx, 40, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            // Play with the music not loaded (the app closed): started from here all the same (onReceive)
            v.setOnClickPendingIntent(R.id.w_play, pi(ctx, PLAY, 1))
            v.setOnClickPendingIntent(R.id.w_prev, pi(ctx, PREV, 2))
            v.setOnClickPendingIntent(R.id.w_next, pi(ctx, NEXT, 3))
            v.setOnClickPendingIntent(R.id.w_shuffle, pi(ctx, SHUFFLE, 4))
            v.setOnClickPendingIntent(R.id.w_repeat, pi(ctx, REPEAT, 5))
            v.setOnClickPendingIntent(R.id.w_tab_song, pi(ctx, SONG, 6))
            v.setOnClickPendingIntent(R.id.w_tab_queue, pi(ctx, QUEUE, 7))
            v.setOnClickPendingIntent(R.id.w_top, pi(ctx, TOP, 9))
            v.setOnClickPendingIntent(R.id.w_tab_queues, pi(ctx, QUEUES, 10))
            v.setViewVisibility(R.id.w_tab_queues, if (hasQueues()) android.view.View.VISIBLE else android.view.View.GONE)
            v.setFloat(R.id.w_tab_queues, "setAlpha", if (mode == "queues") 1f else 0.55f)
            v.setOnClickPendingIntent(R.id.w_tab_open, open)
            v.setOnClickPendingIntent(R.id.w_cover, open)
            v.setFloat(R.id.w_tab_song, "setAlpha", if (mode == "song") 1f else 0.55f)
            v.setFloat(R.id.w_tab_queue, "setAlpha", if (mode == "queue") 1f else 0.55f)
            val queue = mode == "queue"
            val list = queue || mode == "queues"   // the list: the songs up next, or your queues
            v.setViewVisibility(R.id.w_big, if (list) android.view.View.GONE else android.view.View.VISIBLE)
            v.setViewVisibility(R.id.w_queue, if (list) android.view.View.VISIBLE else android.view.View.GONE)
            v.setViewVisibility(R.id.w_top, if (queue && Music.shownQueue().size > Music.shownIndex() + 2) android.view.View.VISIBLE else android.view.View.GONE)
            v.setViewVisibility(R.id.w_empty, if (queue && Music.shownQueue().size <= Music.shownIndex() + 1) android.view.View.VISIBLE else android.view.View.GONE)
            v.setRemoteAdapter(R.id.w_queue, Intent(ctx, PlayerWidgetRows::class.java))
            v.setPendingIntentTemplate(R.id.w_queue, PendingIntent.getBroadcast(ctx, 8, Intent(ctx, PlayerWidget::class.java).setAction(PLAY_AT),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            runCatching {
                mgr.updateAppWidget(ids, v)
                @Suppress("DEPRECATION") mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_queue)
            }
        }
    }
}

/** The widget's list: the songs coming up, each with ▲ and ▼ to move it a place; or your queues (the one playing
 *  first, then the others in your order, as Now playing lists them), each of the others with ▲ and ▼ too. */
class PlayerWidgetRows : RemoteViewsService() {
    /** A row: what it says, what a tap on it sends (null: nothing, the queue playing), and whether ▲ and ▼ can move it. */
    private class Line(val title: String, val sub: String, val tap: Intent?, val up: Boolean, val down: Boolean)

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = object : RemoteViewsFactory {
        private var rows = emptyList<Line>()
        override fun onCreate() {}
        override fun onDataSetChanged() {
            Music.init(applicationContext)
            rows = if (PlayerWidget.mode() == "queues") queues() else songs()
        }
        private fun songs(): List<Line> {
            val q = Music.shownQueue(); val playing = Music.shownIndex()
            return q.withIndex().drop(playing + 1).map { (i, t) ->
                val can = { step: Int -> !Remote.active && PhoneWidgetRules.moveTo(i, step, playing, q.size) != null }
                val star = !Remote.active && runCatching { org.omarchy.music.ui.FavShown.starred(t) }.getOrDefault(false)   // a favorite of yours
                Line(t.title, if (star) "★  ${t.artist}" else t.artist, Intent().putExtra("at", i).putExtra("id", t.id), can(-1), can(1))
            }
        }
        private fun queues(): List<Line> {
            val others = Music.queues
            return listOf(Line("▶  " + Music.queueName.ifEmpty { "Queue" }, "Playing now · ${Music.index + 1} of ${Music.queue.size}", null, false, false)) +
                others.mapIndexed { k, s ->
                    val cur = s.tracks.getOrNull(s.index)?.title ?: ""
                    Line(s.name, "${s.index + 1} of ${s.tracks.size} · $cur", Intent().putExtra("queue", s.id), k > 0, k < others.size - 1)
                }
        }
        override fun onDestroy() {}
        override fun getCount() = rows.size
        override fun getViewAt(position: Int): RemoteViews {
            val r = rows.getOrNull(position) ?: return RemoteViews(packageName, R.layout.widget_row)
            return RemoteViews(packageName, R.layout.widget_row).apply {
                val ink = HomeWidgets.ink()
                setTextViewText(R.id.wr_title, r.title)
                setTextViewText(R.id.wr_artist, r.sub)
                setTextColor(R.id.wr_title, ink)
                setTextColor(R.id.wr_artist, ink)
                if (r.tap != null) setOnClickFillInIntent(R.id.wr_row, r.tap)
                // ▲ and ▼: there only where the row can go that way (hidden but keeping their room, so the names line up)
                for ((id, step, can) in listOf(Triple(R.id.wr_up, -1, r.up), Triple(R.id.wr_down, 1, r.down))) {
                    setViewVisibility(id, if (can) android.view.View.VISIBLE else android.view.View.INVISIBLE)
                    setInt(id, "setColorFilter", ink)
                    if (can && r.tap != null) setOnClickFillInIntent(id, Intent(r.tap).putExtra("move", step))
                }
            }
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}
