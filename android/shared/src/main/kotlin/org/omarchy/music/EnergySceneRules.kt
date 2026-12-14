package org.omarchy.music

/** Energy scenes (8.0): the other kind of scene from the cover. A colour scene is picked by the colour of the cover; an
 *  energy scene by how lively the song is, on ten steps from 1 (the calmest: a quiet shore, the sun going down) to 10
 *  (the liveliest: a disco, a rave). Either kind is still drawn in the cover's own colours. How lively a song is comes
 *  from the Mood scan's reading of its sound ([MoodRules.liveliness]: how loud, how fast, how busy, how clear its beat),
 *  so no scan of its own is needed; a song not scanned yet goes by its moods if it has any, else it sits in the middle. Pure. */
object EnergySceneRules {
    const val STEPS = 10
    /** Which kind of scene is on (the setting): by the cover's colour, or by the song's energy. */
    const val PREF = "cover_scene_type"
    const val COLOUR = "colour"; const val ENERGY = "energy"
    val TYPES = listOf(COLOUR to "Colour scenes", ENERGY to "Energy scenes")

    private val WORDS = listOf("Still", "Calm", "Gentle", "Easy", "Steady", "Bright", "Lively", "Loud", "Wild", "All out")
    /** A step's one word: 1 "Still" … 10 "All out". */
    fun word(step: Int) = WORDS[step.coerceIn(1, STEPS) - 1]
    /** "Energy 3: Gentle" */
    fun name(step: Int) = "Energy ${step.coerceIn(1, STEPS)}: ${word(step)}"
    /** A colour to show a step by in the menus: cool blue for the calm ones round to hot pink for the liveliest. */
    fun swatch(step: Int): Int = CoverSceneRules.rgb(215f - (step.coerceIn(1, STEPS) - 1) * 27f, 0.7f, 0.5f)

    /** The middle: a song nothing is known of. */
    const val UNKNOWN = 5
    /** Liveliness (0 … 1) as a step: the calm line of the Mood check (0.28) is step 3, its lively line (0.68) step 8. */
    fun step(liveliness: Double): Int = (1 + ((liveliness - 0.12) / 0.72 * STEPS).toInt()).coerceIn(1, STEPS)

    /** A song's step: from its sound when the Mood scan has listened to it; else from its moods (a lively one: 8, a
     *  calm one: 3, both or neither: the middle). */
    fun step(sound: SoundFeatures?, moods: List<String> = emptyList()): Int {
        if (sound != null && sound.loud > -60) return step(MoodRules.liveliness(sound))
        val lively = moods.any { MoodRules.canon(it) in MoodRules.LIVELY }; val calm = moods.any { MoodRules.canon(it) in MoodRules.CALM }
        return when { lively && !calm -> 8; calm && !lively -> 3; else -> UNKNOWN }
    }

    /** The ready-made scenes of a step. */
    fun scenes(step: Int): List<CoverSceneRules.Scene> = CoverScenes8.ENERGY[step.coerceIn(1, STEPS) - 1]
    val ALL: List<CoverSceneRules.Scene> get() = CoverScenes8.ENERGY.flatten()
}
