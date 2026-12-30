package org.omarchy.music

/** (9.2.4, the owner's: "I want to make sure that the DJ never rewinds like this. New things unless the user rewinds and
 *  starts back through the sets") The DJ only goes forward through its queue by itself. Whatever sends it back to a song
 *  before the last one it played (the car asking again for what was last picked on its screen, a place found by a song
 *  that is in the queue twice) is caught as the song is about to load; going back yourself is never stopped. */
object DjRewindRules {
    /** A pick in the car's own list of the queue, at i, while the queue is at index: the car asking again by itself for
     *  its last pick (it does as it connects, and after the DJ listened through its microphone), and not you. Only one
     *  that would go back, or start the song that's on again: a pick further on is played whenever it comes. */
    fun carRepeats(djOn: Boolean, i: Int, index: Int, sinceListenedMs: Long, sinceConnectedMs: Long): Boolean =
        djOn && i <= index && (sinceListenedMs in 0 until LISTENED_MS || sinceConnectedMs in 0 until CONNECTED_MS)
    const val LISTENED_MS = 120_000L
    const val CONNECTED_MS = 60_000L

    /** Where the DJ goes on when a song before the last one played (at last, in the queue as it is now) is about to load:
     *  the song after that one; the queue's size when there is none yet (its next set). null: nothing to put right. byYou:
     *  you went back (Previous, a song tapped in the queue, "go back"). */
    fun goesOnAt(djOn: Boolean, byYou: Boolean, index: Int, last: Int?): Int? =
        if (!djOn || byYou || last == null || last < 0 || index >= last) null else last + 1

    /** Whether the queue is the DJ's, by the song that's on and the ones before it: a song you asked for in the middle of
     *  its sets isn't one of the DJ's own, and the queue is still the DJ's. sets: each song's set (0: none). */
    fun djsQueue(sets: List<Int>, index: Int): Boolean = index in sets.indices && (0..index).any { sets[it] > 0 }
}
