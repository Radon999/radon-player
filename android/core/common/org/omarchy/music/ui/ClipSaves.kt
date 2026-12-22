package org.omarchy.music.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.omarchy.music.ClipRules
import org.omarchy.music.ClipSaveService
import org.omarchy.music.Music

/** (8.4.40, the owner's: "make it to where you can save lyrics cards in the background. So you would be able to hit the
 *  save button and close the app, and it would give you a notification with a bar showing you how close it is to
 *  completion") Save of a card or clip with sound: made away from its box, so the box (and the app) can be closed while
 *  it's made. On the phone a notification with a bar shows how far it is and keeps the app going until it's saved
 *  ([ClipSaveService]); on the PC the app goes on in the tray, its icon saying how far it is. One at a time, in turn. */
object ClipSaves {
    /** Making a clip, one at a time (the box's own Share uses it too: they write to the same folder). */
    val lock = Mutex()

    /** Saves started and not done yet. */
    var running by mutableStateOf(0)
        private set
    /** The one being made: its name and how far it is (0 to 1; null: not known, a card that stands still). */
    var now by mutableStateOf<Pair<String, Float?>?>(null)
        private set

    /** Save a clip in the background. title: what it is, in words ("Shine On Top lyrics card"). */
    fun save(title: String, card: ImageBitmap, bar: ClipRules.Bar?, moving: () -> ClipFrames?, source: () -> String,
             start: Double, end: Double, name: String) {
        running++
        keep()
        Music.toast("Saving “$title” in the background: you can close this" + (if (onPhone) " (or the app). A notification shows how far it is" else ". The tray icon shows how far it is"))
        Music.scope.launch {
            val made = lock.withLock {
                now = title to null; keep()
                withContext(Dispatchers.IO) { runCatching {
                    val src = source()
                    val frames = runCatching { moving() }.getOrNull()?.let { f ->
                        // how far it is: by the pictures drawn (each is drawn once, in order)
                        val n = kotlin.math.ceil((end - start) * f.fps).toInt().coerceAtLeast(1)
                        var last = -1
                        ClipFrames(f.w, f.h, f.fps) { i ->
                            val pct = (i * 100 / n).coerceIn(0, 99)
                            if (pct != last) { last = pct; Music.scope.launch { now = title to pct / 100f; keep() } }
                            f.frame(i)
                        }
                    }
                    val file = if (frames == null) makeClip(card, bar, src, start, end - start, name)
                        else runCatching { makeClip(card, bar, src, start, end - start, name, frames) }.getOrElse { e ->
                            runCatching { org.omarchy.music.Crashes.note("A clip's moving effects couldn't be made (the card stands still in it): " + (e.message ?: e.javaClass.simpleName)) }
                            makeClip(card, bar, src, start, end - start, name)
                        }
                    if (!saveClip(file)) error("it couldn't be saved")
                    file
                } }
            }
            running--
            now = null
            val msg = made.fold({ "“$title”: " + savedClipNote() }, { "Couldn't save “$title”: " + (it.message ?: "something went wrong") })
            keep(done = msg)
            Music.toast(msg)
        }
    }

    private fun keep(done: String? = null) = runCatching {
        val n = now
        ClipSaveService.keep(if (running > 0) (n?.first ?: "a clip") else null, n?.second, running, done)
    }
}
