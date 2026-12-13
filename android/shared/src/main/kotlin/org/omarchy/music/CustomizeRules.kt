package org.omarchy.music

/** 8.3: Personalization's "Customize current…" button: what it says for what is on screen. */
object CustomizeRules {
    fun label(name: String, scene: Boolean, energy: Boolean): String =
        "Customize current " + (if (!scene) "preset" else if (energy) "energy scene" else "scene") + ": " + name
}
