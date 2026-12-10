package org.omarchy.music

/** What a shared card or clip says under the website when the app's own look is drawn on it: the scene or preset that
 *  is on, and whether it is a ready-made one or one of yours ("Scene - Default - Embers", "Preset - Custom - Mine").
 *  A scene from the cover, when one is on, is what you see, so it is named before the preset. Pure. */
object ShareLabelRules {
    fun label(scene: String?, sceneCustom: Boolean, preset: String?, presetCustom: Boolean): String? = when {
        !scene.isNullOrBlank() -> "Scene - ${if (sceneCustom) "Custom" else "Default"} - ${scene.trim()}"
        !preset.isNullOrBlank() -> "Preset - ${if (presetCustom) "Custom" else "Default"} - ${preset.trim()}"
        else -> null
    }
}
