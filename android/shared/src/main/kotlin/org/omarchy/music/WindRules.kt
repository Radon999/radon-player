package org.omarchy.music

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** The Wind effect's gusts (5.3.39): still air most of the time, then every [CYCLE] seconds a gust that builds, blows
 *  for a few seconds and dies away. Falling leaves and petals on with it are blown along by it: how far a leaf has been
 *  carried is how much wind has blown since it started falling ([carried]). Worked out from the time alone (no state),
 *  so every screen, card and clip draws the same moment the same way. Pure. */
object WindRules {
    /** Seconds from one gust to the next, and how long one blows. */
    const val CYCLE = 14f
    const val GUST = 4f
    /** (the first gust comes a few seconds in, not at once) */
    private const val START = 6f

    /** How hard the wind blows at time t: 0 (still) to 1 (the top of a gust), rising and falling smoothly. */
    fun gust(t: Float): Float {
        val u = ((t + START) % CYCLE + CYCLE) % CYCLE
        if (u >= GUST) return 0f
        val s = sin(PI.toFloat() * u / GUST)
        return s * s
    }

    /** All the wind that has blown from the start up to t (the sum of [gust] over time, in gust-seconds). */
    fun blown(t: Float): Float {
        val x = t + START
        val whole = floor(x / CYCLE)
        val u = (x - whole * CYCLE).coerceAtMost(GUST)
        // ∫ sin²(πx/G) dx from 0 to u = u/2 − G/(4π)·sin(2πu/G); a whole gust is G/2
        val part = u / 2f - GUST / (4f * PI.toFloat()) * sin(2f * PI.toFloat() * u / GUST)
        return whole * (GUST / 2f) + part
    }

    /** The wind that has blown on something in the last [age] seconds (a leaf since it left the branch): it is carried
     *  this many gust-seconds' worth sideways. 0 with no wind since. */
    fun carried(t: Float, age: Float): Float = (blown(t) - blown(t - age.coerceAtLeast(0f))).coerceAtLeast(0f)
}
