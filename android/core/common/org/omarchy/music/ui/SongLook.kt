package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.omarchy.music.Music
import org.omarchy.music.Remote
import org.omarchy.music.Track
import java.util.concurrent.ConcurrentHashMap

/** (9.1.1, the owner's: "when you switch songs, it's always exactly what it's going to look like") What the playing song
 *  looks like: its cover and Simplistic mode's background made from it, read together and shown together, the songs
 *  around it in the queue read before you get to them. A song switched to is there at once as it will stay: no blank
 *  cover first, and no fade. (Until 9.1.0 each part of the window drawing the background started its fade over again, so
 *  a see-through window went more solid than the slider says and then jumped back.) */
object SongLook {
    class Look(val cover: ImageBitmap?, val back: ImageBitmap?)

    private const val KEPT = 6
    /** How long the last song's stays while a new one can't be read yet (a slow connection), before the plain note. */
    private const val PATIENCE = 1500L

    private val made = mutableStateMapOf<Any, Look>()
    private val making = ConcurrentHashMap<Any, Deferred<Look>>()
    @Volatile private var wanted: Set<Any> = emptySet()
    private var last: Look? = null
    private var late by mutableStateOf<Any?>(null)

    private fun model(t: Track, px: Int): Any? = if (Remote.active) Remote.artModel(t) else artModel(t, px)
    private fun keyOf(t: Track?): Any = when {
        t == null -> "none"
        Remote.active -> "remote|${t.id}|${t.thumb}"
        else -> Pair(model(t, 1200) ?: "no cover", Music.savedVersion)
    }

    private suspend fun make(key: Any, t: Track?) {
        if (made[key]?.cover != null) return
        val cover = t?.let { model(it, 1200) }; val small = t?.let { model(it, 96) }; val row = t?.let { model(it, 300) }; val tint = t?.let { model(it, 226) }
        val job = making.getOrPut(key) {
            Music.scope.async(Dispatchers.Default) {
                val big = runCatching { loadImage(cover, NOW_COVER_PX) }.getOrNull()
                runCatching { loadImage(row, 192); loadImage(tint, 64) }   // (the player bar's small one and the one its colour is read from, ready too)
                Look(big, Simplistic.backdropOf(runCatching { loadImage(small, 96) }.getOrNull()))
            }
        }
        val look = try { job.await() } finally { if (job.isCompleted) making.remove(key, job) }
        // (one without a cover is tried again the next time it's asked for, and never takes the place of one with it)
        if (made[key]?.cover == null) made[key] = look
        if (made.size > KEPT) made.keys.toList().filter { it != key && it !in wanted }.take(made.size - KEPT).forEach { made.remove(it) }
    }

    /** Whether this song's own cover is ready to be shown (a check's: GalleryHook's "skips"). */
    fun ready(t: Track?): Boolean = made[keyOf(t)]?.cover != null

    /** The song's look (null: nothing read yet at all). */
    @Composable
    fun of(t: Track?): Look? {
        val key = keyOf(t)
        val ready = made[key]
        LaunchedEffect(key) {
            coroutineScope {
                val clock = launch { delay(PATIENCE); late = key }
                make(key, t)
                clock.cancel()
            }
        }
        if (ready != null) { SideEffect { last = ready }; return ready }
        return if (late == key) Look(null, last?.back) else last
    }

    /** The next two songs' and the last one's, read while this one plays, so a skip shows them at once. */
    @Composable
    fun ReadAhead() {
        val r = Remote.active
        val q = if (r) Remote.status.queue else Music.queue; val i = if (r) Remote.status.index else Music.index
        val around = listOf(i, i + 1, i - 1, i + 2).mapNotNull { q.getOrNull(it) }.associateBy { keyOf(it) }
        LaunchedEffect(around.keys) {
            wanted = around.keys.toSet()
            around.forEach { (k, t) -> runCatching { make(k, t) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it } }
        }
    }
}

/** The playing song's cover, big: never blank between two songs. */
@Composable
fun SongCover(t: Track?, modifier: Modifier = Modifier) {
    SongLook.of(t)?.cover?.let { Image(it, null, modifier, contentScale = ContentScale.Crop, filterQuality = FilterQuality.High) }
}
