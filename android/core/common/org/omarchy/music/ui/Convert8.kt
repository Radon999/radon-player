package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.omarchy.music.ClipRules
import org.omarchy.music.CoverSceneRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.PresetVisRules
import org.omarchy.music.SceneBookRules

/** 8.0: any kind of thing in Personalization copied to any other kind. A preset, a scene (a colour's or an energy's), a
 *  lyrics card, a Wrapped style and a sound clip's style all have a background, a few colours, effects and (some) two
 *  visualizers: [Recipe] is those, read from the one being copied, and each kind is made from it. The copy is yours
 *  (under Yours, or in the scene list), to change as you like; the one copied stays as it was.
 *  Into a scene the colours are left behind on purpose: a scene is always drawn in the cover's own colours. */
class Recipe(val kind: String, val name: String, val top: Color, val bottom: Color, val accent: Color, val fg: Color, val muted: Color,
             val fx: Set<String>, val stars: Boolean, val middle: String?, val below: String?, val visColor: String,
             val scene: CoverSceneRules.Scene? = null,
             /** (8.2) a preset's key, or a scene's row key: what a copy of it follows. */
             val source: String = "")

object Convert {
    const val PRESET = "preset"; const val SCENE = "scene"; const val CARD = "card"; const val WRAP = "wrap"
    /** The one being copied (the dialog is up while this is set). */
    var asking by mutableStateOf<Recipe?>(null)

    private fun Color.long() = toArgb().toLong() and 0xFFFFFFFFL
    internal fun plain(fx: Collection<String>) = fx.map { LookFx.keyOf(it.trim()) }.filter { it.isNotEmpty() && it != "stars" }

    fun ofPreset(key: String): Recipe? = MyPresets.of(key)?.let { ofPreset(it) }
    fun ofPreset(p: MyPresets.Preset): Recipe {
        val c = Looks.colors(p.look)
        val picked = p.fx.split(';').map { it.trim() }.filter { it.isNotEmpty() }
        val fx = if (p.own) c.fx else picked.filter { LookFx.keyOf(it) != "stars" }.toSet()
        // its visualizers: one round the cover and one along the bottom, whichever it has
        val centred = Vis.BUILT_CENTRED
        // (8.2: one round the cover's own edge is kept too: a scene had no place for it, and the copy lost it)
        val middle = p.npVis.takeIf { it in centred || it.startsWith(CoverSceneRules.AROUND) }
        val below = (if (p.dual) p.npBottom else p.npVis).takeIf { b -> b !in centred && !b.startsWith(CoverSceneRules.AROUND) && VIS_BASES.any { it.first == b } }   // (a ready-made one that stands along the bottom: a scene has no place for one you made)
        return Recipe(PRESET, p.name, c.grad?.firstOrNull() ?: c.bg, c.grad?.lastOrNull() ?: c.bg, c.accent, c.fg, c.muted, fx,
            if (p.own) c.stars else picked.any { LookFx.keyOf(it) == "stars" }, middle, below, p.visColor, source = p.key)
    }
    fun ofCard(key: String): Recipe? = LyricsCards.of(key)?.let { c ->
        Recipe(CARD, c.name, Color(c.top), Color(c.bottom), Color(c.title), Color(c.words), Color(c.soft), c.fx, c.stars, null, null, "") }
    fun ofWrap(key: String): Recipe? = MyWraps.style(key)?.let { w ->
        val bg = Color(w.bg)
        Recipe(WRAP, w.name, bg, lerp(bg, Color(w.accent), if (w.gradients) 0.18f else 0f), Color(w.accent), Color(w.fg), Color(w.muted), w.fx, w.stars, null, null, "") }
    fun ofScene(key: String): Recipe? = SceneBookRules.sceneOf(key, SceneBook.mine())?.let { (s, slot) ->
        val hue = Color(0xFF000000L or SceneBook.slotRgb(slot).toLong())
        Recipe(SCENE, s.name.ifBlank { "My scene" }, lerp(Color.Black, hue, 0.22f), lerp(Color.Black, hue, 0.08f), lerp(hue, Color.White, 0.25f), Color(0xFFF4F4F6),
            lerp(Color(0xFF9A9AA4), hue, 0.25f), s.fx.toSet(), s.stars, s.middle ?: s.around, s.below, s.visColor, s, source = SceneBookRules.real(key)) }

    private fun light(r: Recipe) = r.top.luminance() > 0.5f

    /** A lyrics card of yours in its colours, with its effects behind the words. */
    fun toCard(r: Recipe): MyCard = LyricsCards.save(cardOf(r, "new")).also { Copied.mark(it.key, r.kind) }
    /** (8.2) The card a preset or a scene makes, not kept: the Style menu's "Personalization presets", "Scenes" and
     *  "Energy scenes" are these, made afresh from the preset or scene as it is now. */
    fun cardOf(r: Recipe, key: String) = MyCard(key, r.name, r.top.long(), r.bottom.long(), if (light(r)) 0xFFFFFFFF else 0xFF000000,
        if (light(r)) 0.58f else 0.30f, r.fg.long(), r.accent.long(), r.muted.long(), r.accent.long(), r.fx, r.stars)
    /** The same card, put on for sound clips (a clip's card is a lyrics card). */
    fun toClip(r: Recipe): MyCard = toCard(r).also { Prefs.setText(ClipRules.STYLE, it.key) }
    /** A Wrapped style of yours: its colours, a colour for each slide stepping round from its accent, its effects behind every slide. */
    fun toWrap(r: Recipe): MyWrap {
        val hsl = FloatArray(3).also { colorToHsl(r.accent.toArgb() and 0xFFFFFF, it) }
        val slides = List(8) { i -> (0xFF000000L or (hslToColor((hsl[0] + i * 28f) % 360f, hsl[1].coerceAtLeast(0.45f), hsl[2].coerceIn(0.4f, 0.7f)).toLong() and 0xFFFFFFL)) }
        return MyWraps.save(MyWrap("new", r.name, r.top.long(), r.fg.long(), r.muted.long(), r.accent.long(), slides, gradients = !light(r), fx = r.fx, stars = r.stars)).also { Copied.mark(it.key, r.kind) }
    }
    /** A scene of yours for that colour or energy: its effects (in the cover's colours, as every scene's) and its visualizers. */
    fun toScene(r: Recipe, slot: Int): SceneBookRules.Mine {
        val mine = SceneBook.mine()
        var name = r.name; var n = 2
        while (mine.any { it.slot == slot && it.name == name }) name = r.name + " " + n++
        val m = SceneBookRules.Mine(SceneBookRules.newId(mine), slot, name, plain(r.fx), r.middle ?: CoverSceneRules.NONE, r.below ?: CoverSceneRules.NONE, r.stars,
            from = if (r.kind == PRESET) r.source else "")   // (8.2: a preset's copy follows its preset)
        SceneBook.save(m)
        Copied.mark(m.key, r.kind)   // (8.2: under "Copied from other sources" in the scenes' list, and it stays there when edited)
        return m
    }
    /** A preset of yours. From a scene: Follows the cover with the scene's effects and visualizers. From a card or a
     *  Wrapped style: a look of yours in its colours with its effects, on the theme and layout you have on. */
    fun toPreset(r: Recipe): Boolean {
        r.scene?.let { return MyPresets.addScene(r.name, it, r.source) }   // (8.2: it follows its scene)
        if (MyPresets.mine().any { it.name == r.name }) return false
        val look = MyLooks.save(Looks.CustomLook("", r.name, r.accent.long(), r.top.long(), lerp(r.top, if (light(r)) Color.Black else Color.White, 0.07f).long(), r.fg.long(),
            if (r.bottom != r.top) r.bottom.long() else 0L, false, r.stars, r.fx))
        val n = MyPresets.now(r.name, "mypreset-" + System.currentTimeMillis().toString(36))
        val t = PresetVisRules.join(r.middle, r.below, n.npBottom)
        Copied.mark(look.key, r.kind); Copied.mark(n.key, r.kind)
        MyPresets.add(MyPresets.Preset(n.key, n.name, look.key, n.theme, n.layout, true, "", n.npFallback, if (r.middle == null && r.below == null) n.npVis else t.now,
            if (r.middle == null && r.below == null) n.dual else t.dual, if (r.middle == null && r.below == null) n.npBottom else t.bottom, n.wrapped, n.card, r.visColor.ifEmpty { n.visColor },
            more = n.more?.copy(one = null, part = null, bottom = null)))
        return true
    }
}

/** What is being copied, as a picture: its background, stars and effects in its colours, a cover with its visualizer
 *  round it and its bottom visualizer (as every other menu shows what it is about to change). */
@Composable
internal fun RecipePreview(r: Recipe) {
    val shape = RoundedCornerShape(12.dp)
    val w = PW * 0.8f; val h = PH * 0.6f
    Box(Modifier.size(w, h).clip(shape).background(Brush.verticalGradient(listOf(r.top, r.bottom))).border(1.dp, C.line, shape)) {
        if (r.stars) Stars()
        val fx = r.fx.filter { it.isNotBlank() }.toSet()
        if (fx.isNotEmpty()) LookEffects(fx, accent = r.accent, fg = r.fg, bg = r.bottom)
        val key = r.visColor.ifEmpty { "auto" }.let { "!$it" }
        r.middle?.let { NowVisSample(it, r.accent, Modifier.fillMaxSize(), colorKey = key) }
        Box(Modifier.align(Alignment.Center).size(h * 0.36f).clip(RoundedCornerShape(8.dp)).background(lerp(r.accent, r.bottom, 0.35f)))
        r.below?.let { NowVisSample(it, r.accent, Modifier.fillMaxSize(), colorKey = key, bottomOnly = true) }
    }
}

/** Copy to…: the kinds the one picked can be copied to, each a tap (a scene asks which colour or which energy first). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConvertDialog(r: Recipe) {
    val close = { Convert.asking = null }
    var colour by remember { mutableStateOf("0") }
    var energy by remember { mutableStateOf(SceneBookRules.energySlot(5).toString()) }
    fun done(what: String) { Music.toast("“${r.name}” copied: $what"); close() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Copy “${r.name}” to…", style = T.title, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RecipePreview(r) }
                Text("The copy is yours to change; this one stays as it is. What a kind has no place for is left out " +
                    "(a lyrics card has no visualizers; a scene takes the cover's colours, not these).", style = T.sub)
                if (r.kind != Convert.PRESET) Pill("A Personalization preset") {
                    if (Convert.toPreset(r)) done("it's in Personalization presets, with yours") else Music.toast("“${r.name}” is already one of your presets") }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("A scene, for covers that are", style = T.body, modifier = Modifier.weight(1f))
                    ChoicePill(SceneBook.slotOptions(false), colour, swatch = { SceneBook.colourSwatch(it) }) { colour = it }
                    Pill("Copy") { colour.toIntOrNull()?.let { Convert.toScene(r, it); done("it's in the rotation for ${SceneBookRules.slotName(it).lowercase()} covers") } }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("An energy scene, for songs of", style = T.body, modifier = Modifier.weight(1f))
                    ChoicePill(SceneBook.slotOptions(true), energy, swatch = { SceneBook.colourSwatch(it) }) { energy = it }
                    Pill("Copy") { energy.toIntOrNull()?.let { Convert.toScene(r, it); done("it's in the rotation for ${SceneBookRules.slotName(it).lowercase()}") } }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (r.kind != Convert.CARD) Pill("A lyrics card") { Convert.toCard(r); done("it's in the Lyrics card's Style menu, with yours") }
                    if (r.kind != Convert.WRAP) Pill("A Wrapped style") { Convert.toWrap(r); done("it's in Wrapped's Style menu, with yours") }
                    Pill("A sound clip's style") { Convert.toClip(r); done("sound clips are made in it now (it's a lyrics card of yours too)") }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(close) { Text("Close", color = C.muted) } })
}
