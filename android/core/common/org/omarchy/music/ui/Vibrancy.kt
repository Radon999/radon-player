package org.omarchy.music.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.VibrancyRules

/** Vibrancy (Settings › Personalization): the app's own colours made stronger ([VibrancyRules]): the look's (its
 *  background, fade, cards and accent), the visualizers' and the effects' own colours. Album covers and pictures are
 *  never touched, nor text (white and grey stay as they are). */
object Vibrancy {
    /** 0 (the colours as they are) to 1. */
    val amount: Float get() = Prefs.num(VibrancyRules.PREF, 0f).coerceIn(0f, 1f)
    fun set(v: Float) { Prefs.setNum(VibrancyRules.PREF, v.coerceIn(0f, 1f)); Music.applyLook() }

    fun of(c: Color, a: Float = amount): Color = if (a <= 0f) c else Color(VibrancyRules.boost(c.toArgb(), a))

    /** The look just put on, made as vivid as the slider says (the look's own colours are put on afresh each time, so
     *  this never adds up). */
    fun apply() {
        val a = amount
        if (a <= 0f) return
        C.accent = of(C.accent, a); C.selection = of(C.selection, a); C.bg = of(C.bg, a); C.dark = of(C.dark, a)
        C.darker = of(C.darker, a); C.light = of(C.light, a); C.red = of(C.red, a); C.green = of(C.green, a)
        C.gradient = C.gradient?.map { of(it, a) }
    }
}
