package org.omarchy.music

import kotlinx.coroutines.launch

/** (8.4.18, the owner's: the sync stuck on "tags and covers" for 15 minutes) The other device's tag changes and
 *  Tags & covers match, put into your song files after the sync instead of during it. Writing them is file work (a
 *  file at a time, some rewritten whole), and with many of them the sync waited on it for minutes, was cancelled, and
 *  the next sync started the same work over (what was done was only noted at the very end). Now the sync finishes
 *  without waiting; the files are changed here in the background, one batch after another in the order the syncs
 *  came, and what's done is noted as it goes ([TagSync.take]), so a batch cut short (the app closed) carries on at
 *  the next sync instead of starting over. The songs are read again when it's done. */
object TagJob {
    private val queue = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "sync-tags").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
    }
    private val waiting = java.util.concurrent.atomic.AtomicInteger(0)
    /** Batches waiting or being written now. */
    val busy: Boolean get() = waiting.get() > 0
    /** (tests) run before each batch. */
    @Volatile var before: (() -> Unit)? = null

    /** The other device's tag changes ([TagSync]) and its Tags & covers match ([TagMatch]), from the sync with [from]. */
    fun later(tags: String?, match: String?, from: String) {
        if (tags.isNullOrBlank() && match.isNullOrBlank()) return
        val covers = TagMatch.coversNow
        waiting.incrementAndGet()
        queue.execute {
            val t0 = System.currentTimeMillis()
            var n = 0; var pictures = 0
            try {
                runCatching { before?.invoke() }
                TagMatch.coversNow = covers
                if (!tags.isNullOrBlank()) n += runCatching { TagSync.take(tags) }.onFailure { Crashes.caught(it, "Sync: tag changes") }.getOrDefault(0)
                n += runCatching { TagMatch.take(match) }.onFailure { Crashes.caught(it, "Sync: tags match") }.getOrDefault(0)
                pictures = if (match.isNullOrBlank()) 0 else TagMatch.lastPictures
            } finally { waiting.decrementAndGet() }
            val ms = System.currentTimeMillis() - t0
            if (ms >= 60_000) logWarn("Sync: the tags from $from took ${ms / 1000} s to put in place ($n changed)")
            if (n > 0 || pictures > 0) Music.scope.launch {
                if (pictures > 0) Music.artistsVersion++
                if (n > 0) runCatching { Music.rescan() }   // your songs read again with their new tags
                Music.toast(listOfNotNull(if (n > 0) "Tags from $from put in $n song${if (n != 1) "s" else ""}" else null,
                    if (pictures > 0) "$pictures artist picture${if (pictures != 1) "s" else ""} from $from" else null).joinToString(" · "))
                // (the phone's own list of music takes a moment to notice the last files changed: read once more)
                if (n > 0 && platformName == "android") { kotlinx.coroutines.delay(8000); runCatching { Music.rescan() } }
            }
        }
    }
}
