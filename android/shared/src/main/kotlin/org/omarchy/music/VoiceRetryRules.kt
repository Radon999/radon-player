package org.omarchy.music

/** (9.0.2, the owner's: "when you don't say anything, it just starts beeping like a maniac") The phone's speech
 *  recognition gives up after a few seconds of quiet and is started again while there is time left to answer. One that
 *  gives up at once (the microphone busy, no network) was started again several times a second, each time with its
 *  sound. How long to wait before the next start. Pure. */
object VoiceRetryRules {
    /** One that stopped sooner than this gave up at once: it never listened. */
    const val QUICK_MS = 1500L

    /** (9.2.6) Whether the next try is the phone's own (offline) recognition: after two that gave up at once, every other
     *  try, so that where only one of the two works it still gets its turn. [quick]: how many have given up at once. */
    fun onDevice(quick: Int): Boolean = quick >= 2 && quick % 2 == 0

    /** Android's error number in words, for Details for support. */
    fun why(error: Int): String = when (error) {
        1 -> "the network was too slow"
        2 -> "no network"
        3 -> "the microphone couldn't be used"
        4, 11 -> "Google's side failed"
        5 -> "refused"
        6 -> "no speech heard"
        7 -> "nothing understood"
        8 -> "it was busy"
        9 -> "no permission"
        10 -> "asked too often"
        12, 13 -> "the language isn't there"
        else -> "error $error"
    }

    /** [ranMs]: how long the one that just stopped had been listening; [starts]: how many have been started. */
    fun waitMs(ranMs: Long, starts: Int): Long = when {
        ranMs >= QUICK_MS -> 150L                      // it listened and heard nothing: again straight away, as before
        starts <= 2 -> 600L                        // gave up at once: a moment for the microphone to be let go
        else -> minOf(3000L, 600L * (starts - 1))  // again and again: slower each time
    }
}
