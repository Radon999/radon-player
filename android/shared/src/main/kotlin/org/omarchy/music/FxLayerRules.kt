package org.omarchy.music

/** The order effects are drawn in, back to front (5.3.39). Lightning is weather far away: it goes in the backdrop,
 *  in front of the sky (stars, moon, aurora…) but behind everything else (mountains, trees, the skyline…), and the
 *  visualizer is drawn over all the effects. Ocean is the place itself: behind everything, the sky too. Otherwise effects keep the order they are listed in. */
object FxLayerRules {
    /** Effects that are a whole place to be in (Ocean, 5.3.39): drawn first of all, everything else in front. */
    val BACKDROPS = setOf("ocean")

    /** Every effect that strikes lightning. */
    val BOLTS = setOf("lightning", "beat-bolt")

    /** Water (8.1): the sea, a lake, the sun or the moon on the water. Always the first of the land, so a bridge, a
     *  pier, boats and everything else that stands in or over water is in front of it. */
    val WATER = listOf("sunsetsea", "dusksea", "moonsea", "moonpath", "beach", "lake", "frozenlake")

    /** Views along the bottom (8.0: a beach, a city at night, a lake…): the land everything else stands in front of.
     *  Drawn after the sky and the lightning, before the rest, so birds, fireflies and rain are in front of them.
     *  (8.1: the campfire is no longer one, so it burns in front of the pines and not behind them.) */
    val SCENERY = setOf("beach", "sunsetsea", "metropolis", "mesas", "waterfall", "lake", "volcano", "meadow", "snowpeaks",
        "canyon", "harbour", "savanna", "bridge", "lavender", "torii", "pier", "reeds",
        "ferris", "windmills", "sailboats", "moonpath", "castle", "pagoda", "tulips", "traffic", "dancefloor", "rainbow",
        "moonsea", "dusksea", "frozenlake", "jungle", "stadium", "stage")

    /** Far off, out on the water (8.2: the lighthouse): in front of the water, behind all the land (a pier, a bridge). */
    val FAR = listOf("lighthouse")

    fun order(keys: List<String>, sky: (String) -> Boolean): List<String> {
        val places = keys.filter { it in BACKDROPS }
        val back = keys.filter { sky(it) && it !in BOLTS && it !in BACKDROPS }
        val bolts = keys.filter { it in BOLTS }
        val water = WATER.filter { it in keys && !sky(it) }
        val land = keys.filter { it in SCENERY && it !in WATER && !sky(it) }
        val far = FAR.filter { it in keys && !sky(it) }
        return places + back + bolts + water + far + land + keys.filter { it !in BOLTS && it !in BACKDROPS && it !in SCENERY && it !in WATER && it !in FAR && !sky(it) }
    }
}
