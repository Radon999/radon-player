package org.omarchy.music

/** 8.3: while a lyrics card of the song playing is being made, the song is paused just before it would end (or before
 *  its crossfade would be got ready), so the next song does not come on and change the card under your hands. */
object CardHoldRules {
    /** Where in the song it is paused: a second and a half before its end, or half a second before a crossfade
     *  starts being got ready (five seconds before the fade). null: too short a song to say, it is left alone. */
    fun stopAt(length: Double, crossfade: Boolean, seconds: Double): Double? {
        if (length < 6) return null
        val fade = if (crossfade) CrossfadeRules.fadeAt(length, seconds) else null
        return if (fade != null) (fade - 5.5).coerceAtLeast(1.0) else length - 1.5
    }
    /** Paused now? Only once each time the song reaches that place: after you press play there it plays on, and it is
     *  set to pause again only when the song has gone back before it (Hear it, a seek). [armed] in, armed out. */
    fun step(position: Double, stopAt: Double, armed: Boolean): Pair<Boolean, Boolean> = when {
        position >= stopAt && armed -> true to false
        position < stopAt - 1.0 -> false to true
        else -> false to armed
    }
    const val NOTE = "Paused near the end of the song, so the next song doesn't come on and change your card. Press play when you're done."
}
