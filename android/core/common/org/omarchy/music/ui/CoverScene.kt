package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import org.omarchy.music.Remote
import org.omarchy.music.CoverSceneRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs

/** The Now playing preset, "Follows the cover" ([CoverSceneRules]): with it on and the Now playing look in use, each
 *  song's cover picks a whole scene (one of five for its colour, by chance), not just the colours: the effects behind everything and Now playing's two
 *  visualizers, in the cover's colour. It changes with every song. Nothing of yours is overwritten: the effects and
 *  visualizers you picked are kept as they are and come back the moment it is switched off (or another look is put
 *  on, or nothing is playing). */
object CoverScene {
    /** The switch (Personalization › Effects › Scenes from the cover; the preset turns it on, any other preset off). */
    const val ON = "np_cover_scene"
    /** The preset's key in the Presets menu. */
    const val PRESET = "preset-cover"

    /** The scene on now (null: none, the app as you set it). Read by the screens, so they redraw when it changes. */
    var now by mutableStateOf<CoverSceneRules.Scene?>(null)
        private set

    fun on(): Boolean = Prefs.on(ON)

    /** Sub-colours (beside Scenes from the cover; on unless turned off): the scene's backdrop runs from the cover's main
     *  colour through its sub-colours. Off: the main colour alone. The sub-colours are still read and kept (and the ones
     *  you gave a song in Scene colour correction too), so turning it back on brings them back. */
    const val SUBS = "np_cover_subs"
    fun subsOn(): Boolean = Prefs.on(SUBS, true)
    /** Changes with the switch: the backdrop is worked out again. */
    var subsVersion by mutableStateOf(0)
        private set
    fun setSubs(on: Boolean) { Prefs.set(SUBS, on); subsVersion++ }

    /** Glass cover (its own preset, which is what turns this on; any other preset turns it off): with the Now playing look, the
     *  cover of the song playing is drawn blurred behind the whole app, and everything sits over it see-through. */
    const val GLASS = "np_cover_glass"
    const val GLASS_PRESET = "preset-glass"
    /** Whether the blurred cover is behind everything now (read by the window, so it redraws when this changes). */
    var glassNow by mutableStateOf(false)
        private set
    fun glassOn(): Boolean = Prefs.on(GLASS)

    /** The cover colour [now] was picked for, and the scene before it (the next pick is another one). */
    private var forRgb: Int? = null
    private var forAlbum = ""
    private var last: CoverSceneRules.Scene? = null
    private fun songNow() = if (Remote.active) Remote.status.track else Music.current()
    // (energy scenes go by the song, so each song is "another album" to them)
    private fun albumNow(): String = songNow()?.let { it.album + "\n" + it.artist + if (energyOn()) "\n" + it.title else "" }.orEmpty()

    /** 8.0, the scene type: scenes picked by the cover's colour (as ever), or by how lively the song is (energy scenes).
     *  Either way they are drawn in the cover's colours. */
    fun energyOn(): Boolean = Prefs.text(org.omarchy.music.EnergySceneRules.PREF) == org.omarchy.music.EnergySceneRules.ENERGY
    fun setType(k: String) { Prefs.setText(org.omarchy.music.EnergySceneRules.PREF, k); forRgb = null; forAlbum = ""; SceneBook.bump(); Music.applyLook(); MyPresets.applied++ }
    /** How lively the song playing is, 1 to 10: from the Mood scan's reading of its sound, else its mood, else the middle. */
    fun stepNow(): Int = runCatching { songNow()?.let { t -> org.omarchy.music.EnergySceneRules.step(org.omarchy.music.Moods.sound(t), listOfNotNull(org.omarchy.music.Moods.of(t))) } }.getOrNull()
        ?: org.omarchy.music.EnergySceneRules.UNKNOWN
    /** Another album has come along whose cover is so near the last one's colour that the look didn't change: it
     *  still gets a scene of its own (true: put the look on again). */
    fun anotherAlbum(): Boolean = on() && now != null && albumNow() != forAlbum

    /** Worked out again: called whenever the look is put on, which is also each time the cover's colour changes. */
    fun update() {
        val rgb = Music.coverRgb
        val album = albumNow()
        if (!on() || Music.look != Looks.NOW_PLAYING || rgb == null) { now = null; forRgb = null }
        // the same album still: the scene it was given stays (this is called for many things besides a new song)
        // (from the colour's rotation: its ready-made scenes still in it, and the ones you made: SceneBook)
        else if (rgb != forRgb || album != forAlbum || now == null) {
            val B = org.omarchy.music.SceneBookRules
            now = if (energyOn()) B.pickSlot(B.energySlot(stepNow()), SceneBook.mine(), SceneBook.out(), last) else B.pick(rgb, SceneBook.mine(), SceneBook.out(), last)
            last = now; forRgb = rgb; forAlbum = album }
        glassNow = glassOn() && Music.look == Looks.NOW_PLAYING
    }

    fun set(on: Boolean) { Prefs.set(ON, on); Music.applyLook() }

    /** A scene put on whatever the cover's colour (the checks picture every ready-made one for the website): it stays
     *  until the next album. Scenes from the cover must be on with the Now playing look, and a cover's colour known. */
    fun show(s: CoverSceneRules.Scene) {
        forRgb = Music.coverRgb; forAlbum = albumNow()
        now = s; last = s
        Music.applyLook()
    }

    /** A scene put on to look at (the Preview menu), whatever colour the cover is: it stays until the next album.
     *  false: nothing to put it on (Scenes from the cover is off, another look is on, or nothing with a cover plays). */
    fun tryOn(s: CoverSceneRules.Scene): Boolean {
        if (!on() || Music.look != Looks.NOW_PLAYING || Music.coverRgb == null) return false
        forRgb = Music.coverRgb; forAlbum = albumNow()
        now = s; last = s
        Music.applyLook()
        return true
    }
}

/** Glass cover's backdrop, behind every screen: the playing song's cover, blurred until it is only its colours and
 *  shapes, with the look's colour (the cover's own) washed over it so text reads on it: lighter at the top, deeper
 *  at the bottom. A small copy of the cover is used, drawn big: soft already, so it is still a blur on a phone too
 *  old to blur pictures, and cheap to draw. Nothing playing, or no cover: nothing (the look's own background). */
@Composable
fun CoverGlassBackdrop() {
    val t = Music.current() ?: return
    val art = (if (Remote.active) Remote.artModel(t) else artModel(t, 96)) ?: return
    AsyncImage(model = art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(46.dp))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.bg.copy(alpha = 0.38f), C.bg.copy(alpha = 0.56f), C.darker.copy(alpha = 0.78f)))))
}
