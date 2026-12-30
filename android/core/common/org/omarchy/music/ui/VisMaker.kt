package org.omarchy.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Prefs

// Make your own visualizer (style and colour), and how one is previewed.

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisMaker(ui: Ui, editing: String?) {
    val startStyle = editing?.let { MyVis.style(it) }
    val startColor = editing?.let { MyVis.color(it) }
    var what by remember { mutableStateOf(if (startColor != null) "color" else "style") }
    var name by remember { mutableStateOf(startStyle?.name ?: startColor?.name ?: "") }
    // A style
    var base by remember { mutableStateOf(startStyle?.base ?: Vis.style().takeIf { !it.startsWith("myvis-") } ?: "bars") }
    // Around the cover: made from the thirty that go round the cover, never over it, and kept in Around the cover's menu
    // (only there); off, from the Visualizer's own styles, and kept in its menus. Opened from Around the cover: on.
    var around by remember { mutableStateOf(startStyle?.base?.startsWith("ar-") ?: Around.makeNext.also { Around.makeNext = false }) }
    if (around && !base.startsWith("ar-")) base = AROUND_STYLES.first().first
    if (!around && base.startsWith("ar-")) base = "bars"
    var mirror by remember { mutableStateOf(startStyle?.mirror ?: false) }
    var flip by remember { mutableStateOf(startStyle?.flip ?: false) }
    var reflect by remember { mutableStateOf(startStyle?.reflect ?: false) }
    var echo by remember { mutableStateOf(startStyle?.echo ?: false) }
    var spin by remember { mutableStateOf(startStyle?.spin ?: 0f) }
    var amp by remember { mutableStateOf(startStyle?.amp ?: 1f) }
    var ownColor by remember { mutableStateOf(startStyle?.color ?: "") }
    var full by remember { mutableStateOf(startStyle?.full ?: false) }
    var dual by remember { mutableStateOf(startStyle?.dual ?: false) }
    var base2 by remember { mutableStateOf(startStyle?.base2 ?: "bars") }
    // Dual: the bottom one's own shape and colour
    var mirror2 by remember { mutableStateOf(startStyle?.mirror2 ?: false) }
    var flip2 by remember { mutableStateOf(startStyle?.flip2 ?: false) }
    var reflect2 by remember { mutableStateOf(startStyle?.reflect2 ?: false) }
    var echo2 by remember { mutableStateOf(startStyle?.echo2 ?: false) }
    var spin2 by remember { mutableStateOf(startStyle?.spin2 ?: 0f) }
    var amp2 by remember { mutableStateOf(startStyle?.amp2 ?: 1f) }
    var color2 by remember { mutableStateOf(startStyle?.color2 ?: "") }
    // A colour blend
    val stops = remember { mutableStateListOf<Color>().also { l -> l.addAll(startColor?.stops?.map { it.col() } ?: listOf(Color(0xFF7C4DFF), Color(0xFF19F0FF))) } }
    var spread by remember { mutableStateOf(startColor?.mode ?: MyVis.SPREAD_ALONG) }
    var glow by remember { mutableStateOf(startColor?.glow ?: false) }
    var picking by remember { mutableStateOf(0) }

    val draftStyle = MyVisStyle("myvis-preview", name, base, mirror, flip, reflect, spin, amp, echo, ownColor, full, dual, base2,
        mirror2, flip2, reflect2, spin2, amp2, echo2, color2)
    val draftColor = MyVisColor("mycol-preview", name, stops.map { it.long() }, spread, glow)
    FullScreen(if (editing != null) "Change your visualizer" else "Make your own visualizer", { ui.sheet = null }, actions = {
        Pill("Save") {
            val n = name.ifBlank { if (what == "style") "My style" else "My colours" }
            if (what == "style") {
                val kept = MyVis.saveStyle(draftStyle.copy(key = editing?.takeIf { it.startsWith("myvis-") } ?: "new", name = n,
                    dual = draftStyle.dual && !around, full = draftStyle.full && !around))
                Replaced.done(Favs.VIS, kept.key)
                if (around) {
                    CoverScene.letGoFor("ring"); Around.set(kept.key)
                    Music.toast("Saved “${kept.name}”: it's in Around the cover, and on now")
                } else {
                    Music.chooseVisPreset(kept.key)
                    Music.toast("Saved “${kept.name}”: it's with the Visualizer's styles, and Now playing's")
                }
            } else {
                val kept = MyVis.saveColor(draftColor.copy(key = editing?.takeIf { it.startsWith("mycol-") } ?: "new", name = n))
                CoverScene.letGo(); Prefs.setText(Vis.COLOR, kept.key)
                Replaced.done(Favs.VIS_COLOURS, kept.key)
                Music.toast("Saved “${kept.name}”: it's in the Visualizer's colours")
            }
            ui.sheet = null
        }
    }) {
        val s = rememberVis(true) ?: remember { VisState() }
        Column(Modifier.fillMaxSize()) {
            // The preview, moving with what's playing
            val accent = C.accent; val fg = C.fg
            // Around the cover: round a cover in the layout's shape, as on Now playing
            val shapeKey = UiLayouts.current.x("artShape")
            val coverFill = Brush.linearGradient(listOf(accent, C.light, accent.copy(alpha = 0.5f)))
            Canvas(Modifier.fillMaxWidth().height(if (onPhone) 380.dp else 480.dp).padding(horizontal = 16.dp).clip(R.big).background(Color(0xFF0B0B10))) {
                if (s.frame < 0) return@Canvas
                if (around) {
                    val pal = if (what == "style") VisPalette(ownColor.ifEmpty { Vis.color() }, accent, s.phase * 0.05f) else previewPalette(draftColor, accent)
                    drawAroundMaking(base, amp, spin, s, pal, shapeKey, coverFill)
                } else if (what == "style") {
                    val key = ownColor.ifEmpty { Vis.color() }
                    if (full) drawCoverSpot()   // where the cover sits on Now playing: the visualizer goes over it
                    clipRect { drawVisPreviewStyle(draftStyle, s, VisPalette(key, accent, s.phase * 0.05f), fg) }
                } else {
                    // The style you're making (from the style tab), in the colours you're making: both tried together
                    val pal = previewPalette(draftColor, accent)
                    clipRect { drawVisPreviewStyle(draftStyle, s, pal, fg) }
                }
            }
            Spacer(Modifier.height(12.dp))   // a little room under the preview
            TestSong()   // play any song here (your music or a service) to see the visualizer move with it
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
                if (editing == null) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("A style", what == "style") { what = "style" }
                    Chip("A colour blend", what == "color") { what = "color" }
                }
                Spacer(Modifier.height(10.dp))
                // Start from any there is (the ready-made ones and yours), or from what you have on, then change what you like
                fun useStyle(k: String) {
                    val m = MyVis.style(k)
                    if (m == null) { base = k; if (dual && k !in Vis.BUILT_CENTRED) dual = false; return }
                    base = m.base; mirror = m.mirror; flip = m.flip; reflect = m.reflect; echo = m.echo; spin = m.spin; amp = m.amp
                    ownColor = m.color; full = m.full && !around; dual = m.dual && !around; base2 = m.base2
                    mirror2 = m.mirror2; flip2 = m.flip2; reflect2 = m.reflect2; echo2 = m.echo2; spin2 = m.spin2; amp2 = m.amp2; color2 = m.color2
                }
                fun useColour(k: String) {
                    val m = MyVis.color(k)
                    val got = m?.stops?.map { it.col() } ?: VisPalette(k, C.accent, 0f).let { pal -> List(5) { pal.at(it / 4f, 0.3f + 0.6f * it / 4f) } }
                    stops.clear(); stops.addAll(got.take(5)); picking = 0
                    if (m != null) { spread = m.mode; glow = m.glow }
                }
                Replaced.Start { k ->
                    if (VIS_COLORS.any { it.first == k }) { what = "color"; useColour(k); name = VIS_COLORS.firstOrNull { it.first == k }?.second ?: name }
                    else { if (k.startsWith("ar-")) around = true; useStyle(k); name = (AROUND_STYLES + VIS_BASES).firstOrNull { it.first == k }?.second ?: name }
                }
                Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                if (what == "style") {
                    val yours = MyVis.styles().filter { it.base.startsWith("ar-") == around && it.key != editing }.map { it.key to it.name + " (yours)" }
                    ChoicePill(Favs.sorted(Favs.VIS, ((if (around) AROUND_STYLES else VIS_BASES) + yours).map { it.first to "Start from: " + it.second }), "",
                        group = if (around) null else { k: String -> MenuGroups.vis(k) },
                        preview = { k -> if (around) AroundPreview(k) else VisPages(k) }, favKind = Favs.VIS, making = true) { useStyle(it) }
                    // (a visualizer has no colours of the look's to copy: this is the visualizer you have on now)
                    Pill("Copy my visualizer", quiet = true) { useStyle(if (around) Around.style().ifEmpty { AROUND_STYLES.first().first } else Vis.style()) }
                } else {
                    val acc = C.accent
                    ChoicePill(Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS.filter { it.first != "auto" && it.first != "cover" && it.first != editing }.map { it.first to "Start from: " + it.second }), "",
                        group = { MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> visSwatch(k, acc) }, favKind = Favs.VIS_COLOURS, making = true) { useColour(it) }
                    // Your look's colours as a blend: its fade (if it has one), its accent and its text colour
                    Pill("Copy my look", quiet = true) {
                        val got = listOfNotNull(C.gradient?.firstOrNull { it != C.bg }, C.accent, C.fg).distinct()
                        stops.clear(); stops.addAll(if (got.size >= 2) got else listOf(C.accent, androidx.compose.ui.graphics.lerp(C.accent, Color.White, 0.6f)))
                        picking = 0; glow = C.glow
                    }
                }
                Pill("Randomize") {
                    val r = kotlin.random.Random
                    if (what == "style" && around) {
                        base = AROUND_STYLES.random(r).first
                        spin = if (r.nextBoolean()) 0f else 0.1f + r.nextFloat() * 0.9f
                        amp = 0.7f + r.nextFloat() * 0.9f
                        ownColor = (listOf("") + VIS_COLORS.map { it.first }).random(r)
                    } else if (what == "style") {
                        dual = r.nextFloat() < 0.3f
                        base = if (dual) VIS_BASES.filter { it.first in Vis.BUILT_CENTRED }.random(r).first else VIS_BASES.random(r).first
                        base2 = VIS_BASES.filter { it.first !in Vis.BUILT_CENTRED }.random(r).first
                        mirror = r.nextBoolean(); flip = r.nextFloat() < 0.3f; reflect = r.nextBoolean(); echo = r.nextBoolean()
                        spin = if (r.nextBoolean()) 0f else 0.1f + r.nextFloat() * 0.9f
                        amp = 0.7f + r.nextFloat() * 0.9f
                        ownColor = (listOf("") + VIS_COLORS.map { it.first }).random(r)
                        full = r.nextFloat() < 0.3f
                        mirror2 = r.nextBoolean(); flip2 = r.nextFloat() < 0.2f; reflect2 = r.nextBoolean(); echo2 = r.nextBoolean()
                        spin2 = 0f; amp2 = 0.7f + r.nextFloat() * 0.9f
                        color2 = (listOf("") + VIS_COLORS.map { it.first }).random(r)
                    } else {
                        stops.clear()
                        repeat(r.nextInt(2, 6)) { stops.add(Color.hsv(r.nextFloat() * 360f, 0.55f + r.nextFloat() * 0.45f, 0.75f + r.nextFloat() * 0.25f)) }
                        picking = 0
                        spread = listOf(MyVis.SPREAD_ALONG, MyVis.SPREAD_LOUD, MyVis.SPREAD_STRIPES).random(r)
                        glow = r.nextBoolean()
                    }
                } }
                NameField(name) { name = it }
                if (what == "style") {
                    Toggle("Around the cover", "On: it goes round the album cover on Now playing, from its edge outward, never over it, " +
                        "in the cover's shape from the layout; it's made from the ones made for that, and it's in Around the cover's " +
                        "menu. Off: made from the Visualizer's styles, and in its menus", around) { on ->
                        around = on
                        if (on) { base = AROUND_STYLES.first().first; dual = false; full = false } else base = "bars"
                    }
                    if (around) {
                        Heading("Start from", "The ones made to go round the cover")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AROUND_STYLES.forEach { (k, label) -> Chip(label, base == k) { base = k } }
                        }
                        Heading("Shape it")
                        SliderLine("Spin", spin, 0f..1f, if (spin < 0.05f) "off" else "%.0f%%".format(spin * 100)) { spin = it }
                        SliderLine("Strength", amp, 0.5f..2f, "%.1f×".format(amp)) { amp = it }
                        Heading("Its colour", "Its own, or whatever the Visualizer's colour is (Colours changes it later too)")
                        val acc = C.accent
                        ChoicePill(listOf("" to "The Visualizer's colour") + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), ownColor, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, acc) }, favKind = Favs.VIS_COLOURS, making = true) { ownColor = it }
                    } else {
                    Toggle("Dual", "Two at once: one in the middle (over the cover on Now playing) and one along the bottom", dual) { on ->
                        dual = on
                        if (on && base !in Vis.BUILT_CENTRED) base = "ring"   // the middle one is one of the middle styles
                    }
                    Heading("Start from", if (dual) "Off while Dual is on: pick the two below" else "The built-in style it's drawn from")
                    // Greyed out (and not tappable) while Dual is on
                    FlowRow(Modifier.graphicsLayer(alpha = if (dual) 0.35f else 1f), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        VIS_BASES.forEach { (k, label) -> Chip(label, !dual && base == k) { if (!dual) base = k } }
                    }
                    if (dual) {
                        Heading("In the middle", "The styles drawn around the middle of the screen")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VIS_BASES.filter { it.first in Vis.BUILT_CENTRED }.forEach { (k, label) -> Chip(label, base == k) { base = k } }
                        }
                        Heading("Along the bottom", "The styles that stand on the bottom of the screen")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VIS_BASES.filter { it.first !in Vis.BUILT_CENTRED }.forEach { (k, label) -> Chip(label, base2 == k) { base2 = k } }
                        }
                    }
                    Heading(if (dual) "Shape it: the middle one" else "Shape it")
                    Toggle("Mirror", "Its left half mirrored onto the right", mirror) { mirror = it }
                    Toggle("Upside down", "Drawn from the top down", flip) { flip = it }
                    Toggle("Reflection", "A faint reflection of it, upside down", reflect) { reflect = it }
                    Toggle("Glow", "A soft halo around everything it draws", echo) { echo = it }
                    Toggle("Full screen on Now playing", if (full) "Now playing shows it over the whole screen, cover and all, just as " +
                        "the Visualizer tab does (the square in the preview is the cover)" else "Now playing shows it " +
                        (if (dual) "over the cover and along the bottom" else if (base in VIS_CENTRED_BASES) "around the cover" else "faintly along the bottom") + "; on, it fills the whole " +
                        "screen over the cover, as in the Visualizer tab", full) { full = it }
                    SliderLine("Spin", spin, 0f..1f, if (spin < 0.05f) "off" else "%.0f%%".format(spin * 100)) { spin = it }
                    SliderLine("Strength", amp, 0.5f..2f, "%.1f×".format(amp)) { amp = it }
                    Heading(if (dual) "Its colour: the middle one" else "Its colour", "Its own, or whatever the Visualizer's colour is")
                    val acc = C.accent
                    ChoicePill(listOf("" to "The Visualizer's colour") + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), ownColor, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, acc) }, favKind = Favs.VIS_COLOURS, making = true) { ownColor = it }
                    if (dual) {
                        // The bottom one, shaped and coloured on its own
                        Heading("Shape it: the bottom one")
                        Toggle("Mirror", "Its left half mirrored onto the right", mirror2) { mirror2 = it }
                        Toggle("Upside down", "Drawn from the top down", flip2) { flip2 = it }
                        Toggle("Reflection", "A faint reflection of it, upside down", reflect2) { reflect2 = it }
                        Toggle("Glow", "A soft halo around everything it draws", echo2) { echo2 = it }
                        SliderLine("Spin", spin2, 0f..1f, if (spin2 < 0.05f) "off" else "%.0f%%".format(spin2 * 100)) { spin2 = it }
                        SliderLine("Strength", amp2, 0.5f..2f, "%.1f×".format(amp2)) { amp2 = it }
                        Heading("Its colour: the bottom one", "Its own, or the same as the middle one")
                        ChoicePill(listOf("" to "Same as the middle one") + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), color2, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, acc) }, favKind = Favs.VIS_COLOURS, making = true) { color2 = it }
                    }
                    }   // (not Around the cover)
                } else {
                    Heading("Its colours", "2 to 5, from the bass to the treble (or quiet to loud). Tap one to change it")
                    Row(Modifier.padding(bottom = 4.dp)) {
                        Pill("Randomize colours", quiet = true) {   // the same number of colours, each at random
                            val r = kotlin.random.Random
                            for (i in stops.indices) stops[i] = randomColor(r)
                        }
                    }
                    SavedColoursBar(SavedColours.BLEND, { stops.toList() }) { cs ->
                        stops.clear(); stops.addAll(cs.take(5)); if (stops.size < 2) stops.add(stops.firstOrNull() ?: Color.White)
                        picking = 0
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stops.forEachIndexed { i, c ->
                            // (8.0: the paintbrush above each. A blend picked here is the whole blend: its colours take these places)
                            ColourSlot("", c, picking == i, onBlend = { cs -> stops.clear(); stops.addAll(cs.take(5)); picking = 0 }, onColour = { stops[i] = it; picking = i }) { picking = i }
                        }
                        if (stops.size < 5) IconButton(Ico.PLUS, C.accent, 20.dp, desc = "Add a colour") { stops.add(stops.last()); picking = stops.lastIndex }
                        if (stops.size > 2) IconButton(Ico.TRASH, C.muted, 18.dp, desc = "Take this colour off") {
                            stops.removeAt(picking.coerceIn(0, stops.lastIndex)); picking = picking.coerceIn(0, stops.lastIndex) }
                    }
                    Spacer(Modifier.height(10.dp))
                    ColorPicker(stops[picking.coerceIn(0, stops.lastIndex)]) { stops[picking.coerceIn(0, stops.lastIndex)] = it }
                    Heading("How they spread")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("Bass to treble", spread == MyVis.SPREAD_ALONG) { spread = MyVis.SPREAD_ALONG }
                        Chip("Quiet to loud", spread == MyVis.SPREAD_LOUD) { spread = MyVis.SPREAD_LOUD }
                        Chip("Stripes", spread == MyVis.SPREAD_STRIPES) { spread = MyVis.SPREAD_STRIPES }
                    }
                    Toggle("Neon glow", "The loud parts burn white-hot, as the neon colours do", glow) { glow = it }
                }
                if (editing != null) Box(Modifier.padding(top = 16.dp)) {
                    Pill("Delete it", quiet = true) {
                        ui.confirm = "Delete “$name”?" to { if (startStyle != null) MyVis.deleteStyle(editing) else MyVis.deleteColor(editing); ui.sheet = null }
                    }
                }
            }
        }
    }
}

/** The preview's palette for a blend that isn't saved yet. */
private fun previewPalette(c: MyVisColor, accent: Color): VisPalette {
    PreviewVis.color = c
    return VisPalette(c.key, accent, 0f)
}

/** The maker's unsaved style or blend, for its preview. */
object PreviewVis {
    var color: MyVisColor? = null
    var style: MyVisStyle? = null
}

/** The bases drawn around a middle (over the cover on Now playing). */
private val VIS_CENTRED_BASES = setOf("circle", "ring", "particles", "pulse", "starfield", "sunburst", "galaxy", "flower", "vinyl",
    "lissajous", "kaleido", "tunnel")

/** The cover's place on Now playing, under a full screen visualizer, in its preview. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCoverSpot() {
    val side = minOf(size.width * 0.62f, size.height * 0.55f)
    val tl = Offset((size.width - side) / 2, (size.height - side) / 2)
    val r = androidx.compose.ui.geometry.CornerRadius(side * 0.06f)
    drawRoundRect(Color.Black.copy(alpha = 0.55f), tl, androidx.compose.ui.geometry.Size(side, side), r)
    drawRoundRect(Color.White.copy(alpha = 0.35f), tl, androidx.compose.ui.geometry.Size(side, side), r,
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVisPreviewStyle(d: MyVisStyle, s: VisState, pal: VisPalette, fg: Color) {
    PreviewVis.style = d
    drawVis(d.key, s, pal, fg, backdrop = false)
}
