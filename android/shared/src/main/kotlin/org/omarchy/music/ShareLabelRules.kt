package org.omarchy.music

/** What a shared card or clip says under the website when the app's own look is drawn on it: the scene or preset that
 *  is on, and whether it is a ready-made one or one of yours ("Scene - Default - Embers", "Custom - Mine - Preset": a preset's
 *  in the owner's words, 30 Dec 2026).
 *  A scene from the cover, when one is on, is what you see, so it is named before the preset. Pure. */
object ShareLabelRules {
    fun label(scene: String?, sceneCustom: Boolean, preset: String?, presetCustom: Boolean): String? = when {
        !scene.isNullOrBlank() -> "Scene - ${if (sceneCustom) "Custom" else "Default"} - ${scene.trim()}"
        !preset.isNullOrBlank() -> preset(preset.trim(), presetCustom)
        else -> null
    }
    private fun preset(name: String, custom: Boolean) = "${if (custom) "Custom" else "Default"} - $name - Preset"
    /** (8.4.53, the owner's) Whether a scene in your list counts as yours: not a copy that still follows one of the
     *  ready-made presets (from: the preset's key, "preset-97"; a scene copied from Fire mountain is Fire mountain, a
     *  Default one, until you edit it). A copy of a preset of yours, or a scene you made or edited, is Custom. */
    fun sceneIsYours(from: String): Boolean = !from.startsWith("preset-")

    /** (8.3.1) The same line for a card in a style picked from the Style menu: a preset, a scene or an energy scene as a
     *  card ("from-preset:" / "from-scene:" and its key), or a card style ("Card style - Default - Synthwave"). */
    fun style(key: String, name: String, energy: Boolean = false): String? {
        val n = name.trim().ifEmpty { return null }
        return when {
            key.startsWith(CardFavRules.FROM_PRESET) -> preset(n, key.removePrefix(CardFavRules.FROM_PRESET).startsWith("mypreset-"))
            key.startsWith(CardFavRules.FROM_SCENE) -> "${if (energy) "Energy scene" else "Scene"} - ${if (key.removePrefix(CardFavRules.FROM_SCENE).startsWith("c:")) "Custom" else "Default"} - $n"
            else -> "Card style - ${if (key.startsWith("card-") || key.startsWith("clip-") || key == SimplisticRules.STYLE) "Default" else "Custom"} - $n"
        }
    }
}
