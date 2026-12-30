package org.omarchy.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Only in a test build (debuggable; never the app people install): the website's pictures of the phone are taken on
 *  an Android system in the checks, which asks the app, one after another, to put on every preset and scene
 *  (ci/phone-gallery.sh). Each ask is answered in a file the checks read (radon-shown.txt). */
object GalleryHook {
    const val ACTION = "org.omarchy.music.GALLERY"

    fun attach(act: android.app.Activity) {
        if (act.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        androidx.core.content.ContextCompat.registerReceiver(act, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { runCatching { run(act, i.getStringExtra("do") ?: return) }.onFailure { say(act, "error " + it) } }
        }, IntentFilter(ACTION), androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
    }

    private fun say(c: Context, what: String) {
        val dirs = listOf(java.io.File(android.os.Environment.getExternalStorageDirectory(), "Download"), c.getExternalFilesDir(null))
        for (d in dirs) if (d != null && runCatching { val t = java.io.File(d, "radon-shown.tmp"); t.writeText(what); t.renameTo(java.io.File(d, "radon-shown.txt")) }.getOrDefault(false)) return
    }

    /** "playing 0.80 0.45": shown as playing or paused, the visualizer's highest and average level (0 to 1). */
    private fun levels(): String = org.omarchy.music.ui.SpectrumHub.target.let { l ->
        "%s %.2f %.2f".format(java.util.Locale.ROOT, if (Music.paused) "paused" else "playing", l.maxOrNull() ?: 0f, l.average()) }

    private fun run(c: Context, ask: String) {
        val low = ask.lowercase()
        when {
            low == "colours" -> say(c, org.omarchy.music.ui.GalleryShow.colours())
            // "hub": how the visualizer's listening stands; "size 125": Size of everything set to that, as its menu does
            low == "hub" -> say(c, levels() + "\t" + org.omarchy.music.ui.SpectrumHub.state())
            low.startsWith("size ") -> { Prefs.setText(UiSizeRules.PREF, ask.drop(5).trim()); say(c, "size\t" + ask.drop(5).trim()); org.omarchy.music.ui.uiSizeChanged() }
            low == "status" -> say(c, levels() + "\t" + (Music.current()?.title ?: "") + "\t" + Music.local.files.size + " songs")
            // "play A red cover": that song of the phone's, by its album's name
            low.startsWith("play ") -> {
                val t = Music.local.files.firstOrNull { it.album.equals(ask.drop(5).trim(), ignoreCase = true) }
                if (t == null) { Music.rescan(); say(c, "notfound\t" + Music.local.files.size + " songs") }
                else { Music.playList(listOf(t)); say(c, "playing\t" + t.title) }
            }
            else -> {
                val ui = org.omarchy.music.ui.Ui.current ?: return say(c, "noui")
                val said = org.omarchy.music.ui.GalleryShow.show(ui, ask) ?: return say(c, "what")
                if (said == "end") return say(c, "end")
                // (answered once it is on the screen and the visualizer is up: the picture is taken at the answer)
                Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    delay(2500)
                    var n = 0
                    while (n++ < 8 && org.omarchy.music.ui.SpectrumHub.target.average() < 0.12) delay(350)
                    say(c, said + "\t" + levels())
                }
            }
        }
    }
}
