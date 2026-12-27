package org.omarchy.music

import kotlinx.serialization.Serializable

/** (9.0.5, the owner's: "I let it go entirely through, it still did not count as a play") With Last.fm connected, the
 *  plays shown are Last.fm's, and they were only read again now and then: a song played to its end showed its new play
 *  much later. A play sent to Last.fm now counts at once, and is remembered until Last.fm's own list has it, so it's
 *  never counted twice. */
object LivePlayRules {
    /** One play as it was sent to Last.fm: when the song started (seconds), and the names sent. */
    @Serializable
    data class Live(val t: Long, val title: String, val artist: String, val album: String = "")

    /** How long one is kept waiting for Last.fm to list it (it takes plays up to two weeks old). */
    const val KEEP = 14 * 86_400L

    /** The plays Last.fm's list (read: its plays' times) hasn't got yet, not too old, each once. */
    fun waiting(live: List<Live>, read: Set<Long>, now: Long): List<Live> =
        live.filter { it.t > 0 && it.t !in read && now - it.t < KEEP }.distinctBy { it.t }
}
