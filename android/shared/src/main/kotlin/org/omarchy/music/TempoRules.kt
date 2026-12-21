package org.omarchy.music

import kotlin.math.abs

/** (8.4.30) Checking the tempo the app measured against Tidal's. A tempo finder often counts a slow song at twice
 *  its speed (every half beat: The Porch Song measured 157 for about 78) or a fast one at half. When Tidal knows the
 *  song's tempo and the measured one is about twice or half of it, Tidal's is used; when they're about the same, or
 *  far apart in another way (Tidal's may be a different version), the measured one stays. */
object TempoRules {
    /** Tidal's tempo that's believable (others are ignored). */
    fun believable(tidal: Double): Boolean = tidal in 40.0..230.0

    /** The tempo to use: measured, or Tidal's when measured is about twice or half of it. 0 (no beat found) stays 0. */
    fun fix(measured: Double, tidal: Double): Double {
        if (measured <= 0 || !believable(tidal)) return measured
        val r = measured / tidal
        return if (near(r, 2.0) || near(r, 0.5)) tidal else measured
    }

    /** Whether Tidal's tempo changed the measured one. */
    fun changed(measured: Double, tidal: Double): Boolean = fix(measured, tidal) != measured

    /** (8.4.32, the owner's) A sync or backup brings the other device's look-up of Tidal's tempo: it's taken when this
     *  device hasn't asked Tidal about the song yet, or asked and got nothing where the other device got a tempo. */
    fun takeOther(mineAt: Long, mine: Double, theirsAt: Long, theirs: Double): Boolean =
        theirsAt > 0 && (mineAt == 0L || (mine <= 0 && theirs > 0))

    private fun near(r: Double, to: Double) = abs(r - to) / to <= 0.06
}
