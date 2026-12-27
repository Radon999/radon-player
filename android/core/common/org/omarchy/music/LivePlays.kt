package org.omarchy.music

import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** (9.0.5) The plays sent to Last.fm that its own list may not show yet ([LivePlayRules]), kept in live-plays.json until
 *  it does. [Stats] counts them at once. */
object LivePlays {
    private val file get() = File(Music.ctx.filesDir, "live-plays.json")
    private val ser = ListSerializer(LivePlayRules.Live.serializer())
    private var kept: List<LivePlayRules.Live>? = null

    @Synchronized fun all(): List<LivePlayRules.Live> =
        kept ?: (readText(file)?.let { runCatching { JSON.decodeFromString(ser, it) }.getOrNull() } ?: emptyList()).also { kept = it }
    private fun save(l: List<LivePlayRules.Live>) { kept = l; runCatching { writeAtomic(file, JSON.encodeToString(ser, l)) } }

    /** One more (false: it's in already). */
    @Synchronized fun add(p: LivePlayRules.Live): Boolean {
        if (p.title.isBlank() || p.artist.isBlank() || all().any { it.t == p.t }) return false
        save(all() + p); return true
    }

    /** The ones not among Last.fm's plays (their times); the rest are let go: Last.fm has them. */
    @Synchronized fun notIn(read: Set<Long>): List<LivePlayRules.Live> {
        val left = LivePlayRules.waiting(all(), read, System.currentTimeMillis() / 1000)
        if (left.size != all().size) save(left)
        return left
    }
}
