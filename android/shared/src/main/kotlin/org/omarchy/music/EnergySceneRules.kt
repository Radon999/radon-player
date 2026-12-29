package org.omarchy.music

/** Energy scenes (8.0): the other kind of scene from the cover. A colour scene is picked by the colour of the cover; an
 *  energy scene by how lively the song is, on ten steps from 1 (the calmest: a quiet shore, the sun going down) to 10
 *  (the liveliest: a disco, a rave). Either kind is still drawn in the cover's own colours. A song's moods set the part of
 *  the scale it's on and the Mood scan's reading of its sound where on it ([step]), so no scan of its own is needed; a
 *  song not scanned yet goes by its moods if it has any, else it sits in the middle. Pure. */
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
    /** (9.1.10, the owner's) How fast a song moves, 0 … 1: how fast its notes and hits come (a half), its BPM and how
     *  strong its beat is (a quarter each). Never how loud or how bright it is: a calm song mastered loud (DopeLittleBoy)
     *  was a 10. A tempo of 150 or more with few hits is one counted double: half of it. */
    fun drive(f: SoundFeatures): Double {
        fun part(v: Double, lo: Double, hi: Double) = ((v - lo) / (hi - lo)).coerceIn(0.0, 1.0)
        val bpm = if (f.bpm >= 150 && f.onsets < 4.7) f.bpm / 2 else f.bpm
        return 0.5 * part(f.onsets, 3.0, 6.0) + 0.25 * part(bpm, 70.0, 150.0) + 0.25 * part(f.beat, 0.2, 0.68)
    }

    /** Where on its moods' part of the scale a song is, by its [drive]: under the first of these the lowest step, over the
     *  last the highest. Set from the owner's 1,200 mood examples: about a tenth of the Calm songs are a 1 and of the
     *  Energetic ones a 10. */
    private val CALM_STEPS = 1 to doubleArrayOf(0.15, 0.30, 0.47)
    private val GROOVY_STEPS = 4 to doubleArrayOf(0.37, 0.58, 0.735)
    private val ENERGETIC_STEPS = 7 to doubleArrayOf(0.49, 0.69, 0.83)

    /** A song's step. (9.1.10, the owner's) Its moods first (your picks and examples, else the scan's): Calm is 1 to 4,
     *  Groovy 4 to 7, Energetic 7 to 10, and the sound says where. With none of the three it's 3 to 8 by the sound
     *  alone, never one of the ends. Not heard yet: by the moods alone (lively 8, calm 3, else the middle). */
    fun step(sound: SoundFeatures?, moods: List<String> = emptyList()): Int {
        val m = moods.map { MoodRules.canon(it) }
        val lively = m.any { it in MoodRules.LIVELY }; val calm = "Calm" in m
        if (sound == null || sound.loud <= -60) {
            val soft = m.any { it in MoodRules.CALM }
            return when { "Groovy" in m -> UNKNOWN; lively && !soft -> 8; soft && !lively -> 3; else -> UNKNOWN }
        }
        val d = drive(sound)
        val (from, over) = when {
            "Groovy" in m || (calm && lively) -> GROOVY_STEPS
            lively -> ENERGETIC_STEPS
            calm -> CALM_STEPS
            else -> return (3 + (d * 6).toInt()).coerceIn(3, 8)
        }
        return from + over.count { d >= it }
    }

    /** The ready-made scenes of a step. */
    fun scenes(step: Int): List<CoverSceneRules.Scene> = CoverScenes8.ENERGY[step.coerceIn(1, STEPS) - 1]
    val ALL: List<CoverSceneRules.Scene> get() = CoverScenes8.ENERGY.flatten()
}
