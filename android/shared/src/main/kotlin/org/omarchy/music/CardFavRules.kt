package org.omarchy.music

/** 8.3: a lyrics card's Style menu lists every preset, scene and energy scene as a card, so the ones you made
 *  favourites in Personalization are favourites there too. The ones starred only in the card's menu stay its own. */
object CardFavRules {
    const val FROM_PRESET = "from-preset:"; const val FROM_SCENE = "from-scene:"
    /** The card menu's favourites: its own, then your favourite presets and scenes (and energy scenes) as cards. */
    fun all(own: Set<String>, presets: Set<String>, scenes: Set<String>): Set<String> =
        LinkedHashSet(own).apply { presets.forEach { add(FROM_PRESET + it) }; scenes.forEach { add(FROM_SCENE + it) } }
    /** Some taken off the favourites in the card's menu: what is left of (the card's own, the presets', the scenes').
     *  One that is a favourite preset or scene is taken off there too: it is the same favourite. */
    fun without(keys: Collection<String>, own: Set<String>, presets: Set<String>, scenes: Set<String>): Triple<Set<String>, Set<String>, Set<String>> {
        val p = keys.filter { it.startsWith(FROM_PRESET) }.map { it.removePrefix(FROM_PRESET) }.toSet()
        val s = keys.filter { it.startsWith(FROM_SCENE) }.map { it.removePrefix(FROM_SCENE) }.toSet()
        return Triple(own - keys.toSet(), presets - p, scenes - s)
    }
    /** The Style pill for "Your look": what the look is right now, when it has a name ("Your look: Eclipse"). */
    fun lookLabel(now: String?) = if (now.isNullOrBlank()) "Your look" else "Your look: $now"
}
