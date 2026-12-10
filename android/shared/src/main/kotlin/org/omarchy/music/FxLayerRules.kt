package org.omarchy.music

/** The order effects are drawn in, back to front (5.3.39). Lightning is weather far away: it goes in the backdrop,
 *  in front of the sky (stars, moon, aurora…) but behind everything else (mountains, trees, the skyline…), and the
 *  visualizer is drawn over all the effects. Ocean is the place itself: behind everything, the sky too. Otherwise effects keep the order they are listed in. */
object FxLayerRules {
    /** Effects that are a whole place to be in (Ocean, 5.3.39): drawn first of all, everything else in front. */
    val BACKDROPS = setOf("ocean")

    /** Every effect that strikes lightning. */
    val BOLTS = setOf("lightning", "beat-bolt")

    fun order(keys: List<String>, sky: (String) -> Boolean): List<String> {
        val places = keys.filter { it in BACKDROPS }
        val back = keys.filter { sky(it) && it !in BOLTS && it !in BACKDROPS }
        val bolts = keys.filter { it in BOLTS }
        return places + back + bolts + keys.filter { it !in BOLTS && it !in BACKDROPS && !sky(it) }
    }
}
