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

    // (8.4.43, the owner's: "I had saved this lyric card and went to share it. When I pressed the share button after
    // already saving it, it then started saving it again… Once it's saved once, it should just share") The last clip
    // made (by Save or by the box's Share) and what it was made of (key: the lines, the style, where it starts and
    // ends…): the same clip asked for again is that one, not made again. Being made by a Save: Share waits for it.
    @Volatile private var madeKey: Any? = null
    @Volatile private var madeFile: java.io.File? = null
    private val making = HashMap<Any, kotlinx.coroutines.CompletableDeferred<java.io.File?>>()

    /** The clip made of key, if it's still there. */
    fun ready(key: Any): java.io.File? = madeFile?.takeIf { madeKey == key && it.isFile && it.length() > 0 }
    /** A clip made of key: kept for the next Save or Share of the same. */
    fun made(key: Any, file: java.io.File) { madeKey = key; madeFile = file }
    /** A Save making the clip of key now: its clip when done (null: it failed). */
    fun pending(key: Any): kotlinx.coroutines.Deferred<java.io.File?>? = synchronized(making) { making[key] }

    /** Save a clip in the background. title: what it is, in words ("Shine On Top lyrics card"). key: what it's made of
     *  (the box's Share uses the same, so a clip made once isn't made again). */
    fun save(title: String, key: Any, card: ImageBitmap, bar: ClipRules.Bar?, moving: (String) -> ClipFrames?, source: () -> String,
             start: Double, end: Double, name: String) {
        // made already (Share first, or saved before): saved as it is
        ready(key)?.let { f ->
            Music.scope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { saveClip(f) }.getOrDefault(false) }
                Music.toast(if (ok) "“$title”: " + savedClipNote() else "Couldn't save “$title”")
            }
            return
        }
        if (pending(key) != null) { Music.toast("“$title” is being saved already"); return }
        val done = kotlinx.coroutines.CompletableDeferred<java.io.File?>()
        synchronized(making) { making[key] = done }
        running++
        keep()
        Music.toast("Saving “$title” in the background: you can close this" + (if (onPhone) " (or the app). A notification shows how far it is" else ". The tray icon shows how far it is"))
        Music.scope.launch {
            val result = lock.withLock {
                now = title to null; keep()
                withContext(Dispatchers.IO) { runCatching {
                    val src = source()
                    val frames = runCatching { moving(src) }.getOrNull()?.let { f ->
                        // how far it is: by the pictures drawn (each is drawn once, in order)
                        val n = kotlin.math.ceil((end - start) * f.fps).toInt().coerceAtLeast(1)
                        var last = -1
                        ClipFrames(f.w, f.h, f.fps, f.bits) { i ->
                            val pct = (i * 100 / n).coerceIn(0, 99)
                            if (pct != last) { last = pct; Music.scope.launch { now = title to pct / 100f; keep() } }
                            f.frame(i)
                        }
                    }
                    val file = makeCardClip(card, bar, src, start, end - start, name, frames)
                    ClipSaves.made(key, file)
                    if (!saveClip(file)) error("it couldn't be saved")
                    file
                } }
            }
            synchronized(making) { making.remove(key) }
            done.complete(result.getOrNull() ?: ready(key))
            running--
            now = null
            val msg = result.fold({ "“$title”: " + savedClipNote() }, { "Couldn't save “$title”: " + (it.message ?: "something went wrong") })
            keep(done = msg)
            Music.toast(msg)
        }
    }

    private fun keep(done: String? = null) = runCatching {
        val n = now
        ClipSaveService.keep(if (running > 0) (n?.first ?: "a clip") else null, n?.second, running, done)
    }
}

/** A card's clip with its effects moving; if that can't be made here, the card standing still (and why is kept in Problems). */
internal fun makeCardClip(card: androidx.compose.ui.graphics.ImageBitmap, bar: org.omarchy.music.ClipRules.Bar?, src: String, start: Double, secs: Double,
                          name: String, frames: ClipFrames?): java.io.File =
    if (frames == null) makeClip(card, bar, src, start, secs, name)
    else runCatching { makeClip(card, bar, src, start, secs, name, frames) }.getOrElse { e ->
        runCatching { org.omarchy.music.Crashes.note("A clip's moving effects couldn't be made (the card stands still in it): " + (e.message ?: e.javaClass.simpleName)) }
        makeClip(card, bar, src, start, secs, name)
    }
