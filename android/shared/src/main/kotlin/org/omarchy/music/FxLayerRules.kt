package org.omarchy.music

/** The order effects are drawn in, back to front (5.3.39). Lightning is weather far away: it goes in the backdrop,
 *  in front of the sky (stars, moon, aurora…) but behind everything else (mountains, trees, the skyline…), and the
 *  visualizer is drawn over all the effects. Otherwise effects keep the order they are listed in. */
object FxLayerRules {
    /** Every effect that strikes lightning. */
    val BOLTS = setOf("lightning", "beat-bolt")

    fun order(keys: List<String>, sky: (String) -> Boolean): List<String> {
        val back = keys.filter { sky(it) && it !in BOLTS }
        val bolts = keys.filter { it in BOLTS }
        return back + bolts + keys.filter { it !in BOLTS && !sky(it) }
    }
}
