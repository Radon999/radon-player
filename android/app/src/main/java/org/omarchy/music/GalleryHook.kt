package org.omarchy.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.Choreographer
import androidx.core.content.ContextCompat
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omarchy.music.ui.GalleryShow
import org.omarchy.music.ui.SongClips
import org.omarchy.music.ui.SongLook
import org.omarchy.music.ui.SpectrumHub
import org.omarchy.music.ui.Ui
import org.omarchy.music.ui.clipLevels
import org.omarchy.music.ui.lyricsCard
import org.omarchy.music.ui.makeClip
import org.omarchy.music.ui.movingCard
import org.omarchy.music.ui.uiSizeChanged

/** Only in a test build (debuggable; never the app people install): the website's pictures of the phone are taken on
 *  an Android system in the checks, which asks the app, one after another, to put on every preset and scene
 *  (ci/phone-gallery.sh). Each ask is answered in a file the checks read (radon-shown.txt). */
object GalleryHook {
    const val ACTION = "org.omarchy.music.GALLERY"

    fun attach(act: android.app.Activity) {
        if (act.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        ContextCompat.registerReceiver(act, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { runCatching { run(act, i.getStringExtra("do") ?: return) }.onFailure { say(act, "error " + it) } }
        }, IntentFilter(ACTION), ContextCompat.RECEIVER_EXPORTED)
    }

    private fun say(c: Context, what: String) {
        val dirs = listOf(File(android.os.Environment.getExternalStorageDirectory(), "Download"), c.getExternalFilesDir(null))
        for (d in dirs) if (d != null && runCatching { val t = File(d, "radon-shown.tmp"); t.writeText(what); t.renameTo(File(d, "radon-shown.txt")) }.getOrDefault(false)) return
    }

    /** "playing 0.80 0.45": shown as playing or paused, the visualizer's highest and average level (0 to 1). */
    private fun levels(): String = SpectrumHub.target.let { l ->
        "%s %.2f %.2f".format(Locale.ROOT, if (Music.paused) "paused" else "playing", l.maxOrNull() ?: 0f, l.average()) }

    private fun run(c: Context, ask: String) {
        val low = ask.lowercase()
        when {
            low == "colours" -> say(c, GalleryShow.colours())
            // "hub": how the visualizer's listening stands; "size 125": Size of everything set to that, as its menu does
            low == "hub" -> say(c, levels() + "\t" + SpectrumHub.state())
            // "ready on 40": Always show the player notification on or off, and how many seconds paused it lets go after without it (ci/phone-ready.sh)
            low.startsWith("ready ") -> { val (on, s) = low.drop(6).trim().split(" "); MusicService.keepPaused = s.toLong() * 1000; Prefs.set(Prefs.KEEP_READY, on == "on"); say(c, "ready $on") }
            // "place": where the sound output says it plays, where the equalizer takes it to be, and where the app means it to be (ci/phone-sound.sh)
            low == "place" -> { val (playing, d) = SoundPlace.now(); say(c, "output playing=$playing type=${d?.type} · equalizer on ${Outputs.now(c).key} (shown: ${Music.outputNow.key}) · meant ${Outputs.meant(c).key}") }
            // "quiet on" / "quiet off": what listening mutes, and back (ci/phone-sound.sh)
            low.startsWith("quiet ") -> { Voice.quietRecognizer(low.endsWith("on"))
                val am = c.getSystemService(android.media.AudioManager::class.java)
                say(c, "muted: " + listOf(3 to "media", 5 to "notifications", 1 to "system", 0 to "calls", 4 to "alarms").filter { am.isStreamMute(it.first) }.joinToString { it.second }.ifEmpty { "nothing" }) }
            // "update 99.0.0 http://…/app.apk": that taken for the newest release, and Update pressed (ci/phone-update.sh)
            low.startsWith("update ") -> { val (v, u) = ask.drop(7).trim().split(" "); Updater.pretend(v, u); say(c, "update $v") }
            low == "updating" -> say(c, Updater.state + " | " + Updater.words + " | " + Updater.part)
            low.startsWith("size ") -> { Prefs.setText(UiSizeRules.PREF, ask.drop(5).trim()); say(c, "size\t" + ask.drop(5).trim()); uiSizeChanged() }
            // "clip 10" (or "clip 10 shared": as made for Facebook): the first 10 seconds of the song playing as a lyrics card with the visualizer, made as Save makes it
            // (radon-clip.mp4, for ci/clip-beat.py); answered when it is made, with how long that took
            low.startsWith("clip ") -> Music.scope.launch(Dispatchers.IO) {
                runCatching {
                    val t = Music.current() ?: error("nothing playing"); val them = "shared" in low; val secs = ask.drop(5).substringBefore(" shared").trim().toDouble(); val src = SongClips.source(t); val words = listOf("Made-up words")
                    val began = System.currentTimeMillis()
                    val f = movingCard(null, secs, { fps -> clipLevels(src, 0.0, secs, fps) }, them) { l -> lyricsCard(words, t, null, true, l, visualizer = true) } ?: error("nothing moves on it")
                    val drawn = System.currentTimeMillis(); for (i in 0 until 60) f.frame(i); val each = (System.currentTimeMillis() - drawn) / 60.0
                    val mp4 = makeClip(lyricsCard(words, t, null, true), null, src, 0.0, secs, "beat", f)
                    val took = System.currentTimeMillis() - began - (each * 60).toLong()
                    mp4.copyTo(File(c.getExternalFilesDir(null), "radon-clip.mp4"), overwrite = true)
                    "clip\t%.0f s at %d a second made in %.1f s (drawing a picture: %.1f ms), %d KB; this coder's sound comes %d ms late".format(Locale.ROOT, secs, f.fps, took / 1000.0, each, mp4.length() / 1024, ClipMaker.soundLate / 1000)
                }.fold({ say(c, it) }, { say(c, "clip failed\t" + it) })
            }
            // "skips 20 250": the songs whose albums are named "Skip …" played, and skipped through that many times, that many ms apart (for
            // ci/phone-skip.sh): how long each one's own cover took to be there, and how long the screen stood still
            low.startsWith("skips ") -> Music.scope.launch {
                val (n, gap) = ask.drop(6).trim().split(" ").map { it.toInt() }
                val list = Music.local.files.filter { it.album.startsWith("Skip ") }.sortedBy { it.album }
                if (list.size <= n) { Music.rescan(); say(c, "notfound\t" + list.size + " songs"); return@launch }
                if (Music.queue.map { it.id } != list.map { it.id } || Music.index != 0) Music.playList(list)
                kotlinx.coroutines.delay(6000)
                val frames = ArrayList<Long>(); var last = 0L; var on = true
                val watch = object : Choreographer.FrameCallback { override fun doFrame(t: Long) { if (last != 0L) frames += (t - last) / 1_000_000; last = t; if (on) Choreographer.getInstance().postFrameCallback(this) } }
                Choreographer.getInstance().postFrameCallback(watch)
                // (how it goes with nobody skipping, to tell what the skips add: the check's phone draws without a graphics card)
                kotlinx.coroutines.delay(5000); val still = ArrayList(frames); frames.clear()
                val waits = ArrayList<Long>(); var held = 0L
                repeat(n) {
                    val at = System.nanoTime(); Music.next(); held = maxOf(held, (System.nanoTime() - at) / 1_000_000)
                    var there = -1L
                    while (System.nanoTime() - at < gap * 1_000_000L) { if (there < 0 && SongLook.ready(Music.current())) there = (System.nanoTime() - at) / 1_000_000; kotlinx.coroutines.delay(4) }
                    waits += there
                }
                val landed = System.nanoTime(); while (!SongLook.sharp(Music.current()) && System.nanoTime() - landed < 10_000_000_000L) kotlinx.coroutines.delay(4)
                val end = (System.nanoTime() - landed) / 1_000_000; on = false
                say(c, "skips\t$n skips $gap ms apart: cover there at once ${waits.count { it in 0..20 }}, later ${waits.count { it > 20 }} (longest ${waits.max()} ms), not before the next skip ${waits.count { it < 0 }}; the last one's sharp $end ms after; " +
                    "pictures of the screen ${frames.size}, over 50 ms ${frames.count { it > 50 }}, over 100 ms ${frames.count { it > 100 }}, longest ${frames.maxOrNull()} ms, middle ${frames.sorted().getOrNull(frames.size / 2)} ms (before any skip: ${still.size}, over 100 ms ${still.count { it > 100 }}, longest ${still.maxOrNull()} ms, middle ${still.sorted().getOrNull(still.size / 2)} ms); Next itself at most $held ms; each: $waits")
            }
            low == "status" -> say(c, levels() + "\t" + (Music.current()?.title ?: "") + "\t" + Music.local.files.size + " songs")
            // "play A red cover": that song of the phone's, by its album's name
            low.startsWith("play ") -> {
                val t = Music.local.files.firstOrNull { it.album.equals(ask.drop(5).trim(), ignoreCase = true) }
                if (t == null) { Music.rescan(); say(c, "notfound\t" + Music.local.files.size + " songs") }
                else { Music.playList(listOf(t)); say(c, "playing\t" + t.title) }
            }
            else -> {
                val ui = Ui.current ?: return say(c, "noui")
                val said = GalleryShow.show(ui, ask) ?: return say(c, "what")
                if (said == "end") return say(c, "end")
                // (answered once it is on the screen and the visualizer is up: the picture is taken at the answer)
                Music.scope.launch(Dispatchers.Main) {
                    delay(2500)
                    var n = 0
                    while (n++ < 8 && SpectrumHub.target.average() < 0.12) delay(350)
                    say(c, said + "\t" + levels())
                }
            }
        }
    }
}
