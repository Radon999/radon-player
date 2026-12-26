package org.omarchy.music

/** (9.0.2, the owner's: "when you don't say anything, it just starts beeping like a maniac") The phone's speech
 *  recognition gives up after a few seconds of quiet and is started again while there is time left to answer. One that
 *  gives up at once (the microphone busy, no network) was started again several times a second, each time with its
 *  sound. How long to wait before the next start. Pure. */
object VoiceRetryRules {
    /** [ranMs]: how long the one that just stopped had been listening; [starts]: how many have been started. */
    fun waitMs(ranMs: Long, starts: Int): Long = when {
        ranMs >= 1500 -> 150L                      // it listened and heard nothing: again straight away, as before
        starts <= 2 -> 600L                        // gave up at once: a moment for the microphone to be let go
        else -> minOf(3000L, 600L * (starts - 1))  // again and again: slower each time
    }
}
