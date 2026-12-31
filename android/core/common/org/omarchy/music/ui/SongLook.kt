package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.omarchy.music.Music
import org.omarchy.music.PlaySorts
import org.omarchy.music.Remote
import org.omarchy.music.Track

/** (9.1.1, the owner's: "when you switch songs, it's always exactly what it's going to look like") What the playing song
 *  looks like: its cover and Simplistic mode's background made from it, read together and shown together, the songs
 *  around it in the queue read before you get to them. A song switched to is there at once as it will stay: no blank
 *  cover first, and no fade. (Until 9.1.0 each part of the window drawing the background started its fade over again, so
 *  a see-through window went more solid than the slider says and then jumped back.) */
object SongLook {
    class Look(val cover: ImageBitmap?, val back: ImageBitmap?) {
        @Volatile private var strong: Pair<Float, ImageBitmap>? = null
        /** The background as strong as Vibrancy says (worked out once). */
        fun vivid(amount: Float): ImageBitmap? = if (back == null || amount <= 0f) back
            else strong?.takeIf { it.first == amount }?.second ?: Simplistic.vivid(back, amount).also { strong = amount to it }
    }

    /** Which songs are read, from the one playing, in this order; the far ones only when they are on this device. */
    private val AROUND = listOf(0, 1, -1, 2, 3, -2, 4, 5)
    /** (9.2.2) … and small, which takes a fraction of the time: enough of them that skipping as fast as you can press shows each
     *  song's own cover at once, the sharp one taking its place when it's read. */
    private val AROUND_SMALL = listOf(0, 1, 2, 3, -1, 4, 5, 6, -2, 7, 8, 9, 10, -3, 11, 12, 13, 14, 15, 16)
    private const val SMALL_PX = 320
    private const val KEPT_SMALL = 40
    private const val KEPT = 11
    /** How long the last song's stays while a new one can't be read yet (a slow connection), before the plain note. */
    private const val PATIENCE = 1500L

    private val made = mutableStateMapOf<Any, Look>()
    private val making = ConcurrentHashMap<Any, Deferred<Look?>>()
    @Volatile private var wanted: Set<Any> = emptySet()
    private val small = mutableStateMapOf<Any, Look>()
    private val makingSmall = ConcurrentHashMap<Any, Deferred<Look>>()
    @Volatile private var wantedSmall: Set<Any> = emptySet()
    @Volatile private var showing: Any? = null
    // (big ones two at a time in all: those of songs already skipped past held up the one you stopped at)
    private val reading = kotlinx.coroutines.sync.Semaphore(2)
    private var last: Look? = null
    private var late by mutableStateOf<Any?>(null)

    private fun model(t: Track, px: Int): Any? = if (Remote.active) Remote.artModel(t) else artModel(t, px)
    private fun keyOf(t: Track?): Any = when {
        t == null -> "none"
        Remote.active -> "remote|${t.id}|${t.thumb}"
        // (9.2.2) the cover and its edition. Until now it was "since anything was saved", which every song played counted as: the covers
        // read ahead were all thrown away at each song, and a skip soon after waited for its cover under the last one's
        else -> { Music.savedVersion; coverKey(model(t, 1200)) ?: "no cover" }
    }

    private suspend fun make(key: Any, t: Track?) {
        if (made[key]?.cover != null) return
        val cover = t?.let { model(it, 1200) }; val tiny = t?.let { model(it, 96) }; val row = t?.let { model(it, 300) }; val tint = t?.let { model(it, 226) }
        val job = making.getOrPut(key) {
            Music.scope.async(Dispatchers.Default) { reading.withPermit {
                if (key != showing && key !in wanted) return@async null   // (skipped past while it waited its turn)
                val big = runCatching { loadImage(cover, NOW_COVER_PX) }.getOrNull()   // (the smaller ones are made from it)
                runCatching { loadImage(row, 192); Tint.readingOf(tint); if (cover != tint) Tint.readingOf(cover) }   // (the player bar's small one and its colours, ready too)
                val back = Simplistic.backdropOf(runCatching { loadImage(tiny, 96) }.getOrNull())
                Look(big?.let { readyToShow(it) }, back).also { if (Simplistic.look) it.vivid(Vibrancy.amount) }
            } }
        }
        val look = (try { job.await() } finally { if (job.isCompleted) making.remove(key, job) })
        if (look == null) { if (key == showing) { delay(20); make(key, t) }; return }   // (come back to just as it was passed over)
        // (one without a cover is tried again the next time it's asked for, and never takes the place of one with it)
        if (made[key]?.cover == null) made[key] = look
        if (made.size > KEPT) made.keys.toList().filter { it != key && it !in wanted }.take(made.size - KEPT).forEach { made.remove(it) }
    }

    /** While you're skipping fast the small covers are enough: the sharp ones, slow to read, wait till you stop at a song for a moment,
     *  instead of being read for each one passed (which held up the one you stopped at, and the picture with it). */
    private suspend fun settle(key: Any) { if (made[key]?.cover == null && small[key]?.cover != null) delay(200) }

    /** The small one of it, unless the sharp one is there. */
    private suspend fun makeSmall(key: Any, t: Track) {
        if (made[key]?.cover != null || small[key]?.cover != null) return
        val row = model(t, 300); val tiny = model(t, 96)
        val job = makingSmall.getOrPut(key) {
            Music.scope.async(Dispatchers.Default) {
                val cover = runCatching { loadImage(row, SMALL_PX) }.getOrNull()
                val back = if (cover == null) null else Simplistic.backdropOf(runCatching { loadImage(tiny, 96) }.getOrNull())
                Look(cover?.let { readyToShow(it) }, back).also { if (Simplistic.look) it.vivid(Vibrancy.amount) }
            }
        }
        val look = try { job.await() } finally { if (job.isCompleted) makingSmall.remove(key, job) }
        if (look.cover != null) small[key] = look
        if (small.size > KEPT_SMALL) small.keys.toList().filter { it != key && it !in wantedSmall }.take(small.size - KEPT_SMALL).forEach { small.remove(it) }
    }

    /** Whether this song's own cover is ready to be shown, and whether it's the sharp one (a check's: GalleryHook's "skips"). */
    fun ready(t: Track?): Boolean = keyOf(t).let { made[it]?.cover ?: small[it]?.cover } != null
    fun sharp(t: Track?): Boolean = made[keyOf(t)]?.cover != null

    /** The song's look (null: nothing read yet at all). */
    @Composable
    fun of(t: Track?): Look? {
        val key = keyOf(t)
        // (only this song's own redraws the page: each cover read ahead did)
        val ready by remember(key) { derivedStateOf { made[key]?.takeIf { it.cover != null } ?: small[key] ?: made[key] } }
        LaunchedEffect(key) {
            showing = key
            coroutineScope {
                if (t != null && key != "no cover") launch { makeSmall(key, t) }
                val clock = launch { delay(PATIENCE); late = key }
                settle(key)
                make(key, t)
                clock.cancel()
                // (a cover that couldn't be had, the connection gone for a moment: once more)
                if (t != null && made[key]?.cover == null && key != "no cover") { delay(3000); make(key, t) }
            }
        }
        ready?.let { now -> SideEffect { last = now }; return now }
        return if (late == key) Look(null, last?.back) else last
    }

    /** The songs around this one, read while it plays, so a skip (or several, fast) shows them at once. */
    @Composable
    fun ReadAhead() {
        val r = Remote.active
        val q = if (r) Remote.status.queue else Music.queue; val i = if (r) Remote.status.index else Music.index
        LaunchedEffect(q, i, r, Music.savedVersion) {
            // Each as it will be when it plays: your own copy of a playlist's song, whose cover isn't the one the playlist kept (the
            // wrong picture was read ahead for those, which is why a playlist skipped worse than My music)
            val around = withContext(Dispatchers.Default) {
                AROUND.mapNotNull { d -> q.getOrNull(i + d)?.let { t -> d to if (r || d == 0) t else runCatching { PlaySorts.asNow(t) }.getOrDefault(t) } }
                    .filter { (d, t) -> d in -1..2 || model(t, 1200).let { it != null && !(it is String && it.startsWith("http")) } }
                    .map { (_, t) -> keyOf(t) to t }.distinctBy { it.first }
            }
            wanted = around.mapTo(HashSet()) { it.first }
            // (the small ones first: they are what a quick skip shows)
            val near = withContext(Dispatchers.Default) {
                AROUND_SMALL.mapNotNull { d -> q.getOrNull(i + d)?.let { t -> d to if (r || d == 0) t else runCatching { PlaySorts.asNow(t) }.getOrDefault(t) } }
                    .filter { (d, t) -> d in -1..5 || model(t, 300).let { it != null && !(it is String && it.startsWith("http")) } }
                    .map { (_, t) -> keyOf(t) to t }.distinctBy { it.first }
            }
            wantedSmall = near.mapTo(HashSet()) { it.first }
            suspend fun small(l: List<Pair<Any, Track>>) = l.forEach { (k, t) ->
                runCatching { makeSmall(k, t) }.onFailure { if (it is CancellationException) throw it } }
            small(near.take(4))
            near.firstOrNull()?.let { settle(it.first) }
            launch { small(near.drop(4)) }
            // Two at a time, in order; one begun is finished even when you've skipped on meanwhile
            val next = java.util.concurrent.atomic.AtomicInteger()
            repeat(2) { launch { while (true) { val (k, t) = around.getOrNull(next.getAndIncrement()) ?: break
                runCatching { make(k, t) }.onFailure { if (it is CancellationException) throw it } } } }
        }
    }
}

/** The playing song's cover, big: never blank between two songs. */
@Composable
fun SongCover(t: Track?, modifier: Modifier = Modifier) {
    SongLook.of(t)?.cover?.let { Image(it, null, modifier, contentScale = ContentScale.Crop, filterQuality = FilterQuality.High) }
}
