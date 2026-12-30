package org.omarchy.music

/** (9.2.4, the owner's: "if you pause the song for too long, you then will hit the headphone buttons to play the song, but
 *  it has been too long, so the notification bar doesn't respond and the music doesn't play") Always show the player
 *  notification (the phone, Settings › Playback, off at first): whether the paused music keeps its place in the
 *  foreground. Android only lets an app play from a headphone button while it has that place, or as it's started by one. */
object KeepReadyRules {
    /** How long after a pause the place is kept with the switch off. */
    const val KEEP_PAUSED = 10 * 60 * 1000L

    /** required: the music plays; hasSong: a song is in the player and it isn't idle; pausedFor: how long it has been
     *  paused (ms; null: not paused since the app started); always: the switch. */
    fun foreground(required: Boolean, hasSong: Boolean, playing: Boolean, pausedFor: Long?, always: Boolean, keepFor: Long = KEEP_PAUSED): Boolean =
        required || (hasSong && !playing && (always || (pausedFor != null && pausedFor < keepFor)))

    /** What a button does when it reached the app closed (Android's key code), as a widget's would be: null, nothing. */
    fun button(code: Int): String? = when (code) {
        126, 85, 79 -> "resume"   // Play, Play/Pause, the button on a headphone's wire
        87 -> "next"
        88 -> "prev"
        else -> null
    }
}
