package org.omarchy.music

/** The small rules behind the play buttons, casting and a song's radio. */
object PlayButtonRules {
    /** (8.4.34, the owner's: "pausing and skipping would cause the hey DJ wake word… that feature [switching the set]
     *  is pointless now, as they can just use the hands-free after pausing and skipping to skip the set") Pause then Next
     *  (headphones, the car, the lock screen, the media keys) is "Hey DJ": a beep, and the DJ listens (through the
     *  headphones' microphone when they have one), in the DJ or any other queue. Not as the desktop's remote, nor while
     *  the DJ talks, and only with a song there. Playing, Next skips one song as always. */
    /** (9.0.1, the owner's: "if hands-free is off, it should never try to listen to me at all") The buttons make the DJ
     *  listen only with Hands-free on: pause then Next (the app's and the headphones'), and Next then Previous. With it
     *  off they are plain buttons. (9.0 had them listen with Hands-free off too.) */
    fun buttonsWake(handsFree: Boolean): Boolean = handsFree

    fun nextWakes(remote: Boolean, paused: Boolean, djTalking: Boolean, hasSong: Boolean): Boolean =
        !remote && paused && !djTalking && hasSong

    /** (8.4.35, the owner's: "without having to reach over and press pause, using only buttons on the car's steering
     *  wheel") Next, then Previous within [NEXT_PREV_MS]: the song you were on comes back where it was, and the DJ
     *  listens, as after "Hey DJ". Not as the desktop's remote, and only with a song there. */
    fun previousWakes(remote: Boolean, sinceNextMs: Long, hasSong: Boolean): Boolean =
        !remote && hasSong && sinceNextMs in 0..NEXT_PREV_MS
    const val NEXT_PREV_MS = 2000L

    /** (9.0, the owner's: "pausing and skipping in the base app will always activate hands-free now, even if that
     *  setting is on or off") The app's own Next button, paused: the DJ listens, as pause then Next on the headphones
     *  does, with Hands-free on or off (with the wake word's listening off it is how hands-free is reached without
     *  headphones). Next then Previous stays the headphones', the car's and a speaker's only: in the app you may go
     *  forward and back through songs without wanting the DJ. */
    fun appNextWakes(remote: Boolean, paused: Boolean, djTalking: Boolean, hasSong: Boolean): Boolean =
        nextWakes(remote, paused, djTalking, hasSong)
}

object CastRules {
    /** What kind of file a cast device is told it's getting, by the file's name (or its address): FLAC unless it says
     *  otherwise. */
    fun mime(nameOrAddress: String): String {
        val name = nameOrAddress.substringBefore('?').lowercase()
        return when {
            name.endsWith(".mp3") -> "audio/mpeg"; name.endsWith(".m4a") || name.endsWith(".aac") -> "audio/mp4"
            name.endsWith(".ogg") || name.endsWith(".opus") -> "audio/ogg"; name.endsWith(".wav") -> "audio/wav"
            else -> "audio/flac"
        }
    }
}

object RadioRules {
    /** Which services are asked for songs like a song, in order: the song's own, the one you browse, then YouTube
     *  Music and Tidal (each once). */
    fun order(songSource: String, browsing: String): List<String> = listOf(songSource, browsing, "ytm", "tidal").distinct()

    /** A service that can't be asked: Apple Music and Spotify have no radio here, and Tidal's needs you signed in. */
    fun skips(key: String, signedIn: Boolean): Boolean = key in setOf("apple", "spotify") || (key == "tidal" && !signedIn)

}
