package org.omarchy.music

import kotlinx.serialization.Serializable

/** (9.2.4, the owner's: "The queue will then allow you to backtrack rather than only going down… all the songs that have
 *  been played in the current queue that is selected") Queue History: what really began playing in each of your queues, in
 *  the order it played. */
object QueueHistoryRules {
    /** A song that played: when it began (seconds), and its place in the queue then. */
    @Serializable
    data class Played(val track: Track, val at: Long, val index: Int)

    /** How many a queue remembers. */
    const val KEEP = 300

    /** One more. The same song at the same place again straight away (started over, or loaded again after a pause) is one
     *  play of it, not two. */
    fun plus(list: List<Played>, one: Played): List<Played> {
        val last = list.lastOrNull()
        if (last != null && last.track.id == one.track.id && last.index == one.index) return list
        return (list + one).takeLast(KEEP)
    }

    /** Another list started in this queue's name: its history goes on when the song played last is in that list too (the same
     *  playlist, a song tapped in it), and begins anew when it's other songs. */
    fun stays(list: List<Played>, now: List<String>): Boolean = list.isEmpty() || list.last().track.id in now

    /** What is shown: the songs played before the one that's on (that one is shown as playing now). */
    fun before(list: List<Played>, playing: String?): List<Played> =
        if (playing != null && list.lastOrNull()?.track?.id == playing) list.dropLast(1) else list

    /** The histories worth keeping: those of queues you still have. */
    fun kept(all: Map<String, List<Played>>, queues: Set<String>): Map<String, List<Played>> = all.filter { it.key in queues && it.value.isNotEmpty() }
}
