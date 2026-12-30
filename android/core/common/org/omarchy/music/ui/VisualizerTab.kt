@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package org.omarchy.music.ui

import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.Remote

/** The visualizer's styles: each is drawn its own way. Its colour is picked apart from it (VIS_COLORS), for any style.
 *  Bars is the one it had from the start (and the default). */
private val BUILT_VIS_STYLES: List<Pair<String, String>> = listOf("bars" to "Bars", "mirror" to "Mirror", "wave" to "Wave", "circle" to "Circle",
    "led" to "LED", "glow" to "Glow", "neon" to "Neon", "ring" to "Ring", "particles" to "Particles", "scope" to "Scope",
    "terrain" to "Terrain", "dots" to "Dot matrix", "pulse" to "Pulse", "blocks" to "Blocks",
    "starfield" to "Starfield", "sunburst" to "Sunburst", "galaxy" to "Galaxy", "flower" to "Flower", "fireworks" to "Fireworks",
    "towers" to "Towers", "vinyl" to "Vinyl", "lissajous" to "XY scope", "rain" to "Rain", "kaleido" to "Kaleidoscope",
    "aurora" to "Aurora", "ecg" to "Heartbeat", "bubbles" to "Bubbles", "matrix" to "Code rain", "tunnel" to "Tunnel",
    // 15 more along the bottom
    "skyline" to "City lights", "capsules" to "Capsules", "hills" to "Hills", "steps" to "Steps", "needles" to "Needles",
    "ribbon" to "Ribbon", "dotbars" to "Dot bars", "flames" to "Flames", "tides" to "Tides", "chunky" to "8-bit",
    "bounce" to "Bouncing balls", "grass" to "Meadow", "outlines" to "Outlines", "curtain" to "Curtain", "echoes" to "Echoes",
    // 15 more around the middle (out of the cover's centre on Now playing)
    "orbits" to "Orbits", "spiral" to "Spiral", "polygons" to "Polygons", "radar" to "Radar", "lightrays" to "Light rays",
    "atom" to "Atom", "mandala" to "Mandala", "ripples" to "Ripples", "nova" to "Supernova", "honeycomb" to "Honeycomb",
    "heart" to "Heart", "sunflower" to "Sunflower", "vortex" to "Vortex", "iris" to "Iris", "clockwork" to "Clockwork") +
    MORE_VIS_BOTTOM + MORE_VIS_CENTRED +   // 4.0.14: thirty more (Visualizer2.kt)
    VIS3_BOTTOM + VIS3_CENTRED   // 8.0: twenty-five more (Visualizer3.kt)
/** The built-in styles that the style maker can start from. */
val VIS_BASES: List<Pair<String, String>> get() = BUILT_VIS_STYLES
/** Every style: the built-in ones, then the ones you made (Make your own visualizer). */
val VIS_STYLES: List<Pair<String, String>> get() = VisLists.now().all

/** (9.2.2) The lists of styles, made once and again only when the ones you made change. They were put together anew each time one was
 *  asked for, and the bottom ones asked for the middle ones once a style: a hundred lists of a hundred, in some places every frame. */
private class VisLists(val of: Any) {
    val all = BUILT_VIS_STYLES + numbered(MyVis.styles().filter { !it.base.startsWith("ar-") }.map { it.key to it.name }).map { (k, n) -> k to "$n (yours)" }
    val now = listOf("slim" to "Slim bars", "off" to "Off") + all
    val centred: Set<String> = Vis.BUILT_CENTRED + MyVis.styles().filter { it.base in Vis.BUILT_CENTRED || it.dual }.map { it.key }
    val overCover: Set<String> = centred.filterNot { Vis.full(it) }.toSet()
    val middle = now.filter { it.first in overCover && !Vis.dual(it.first) }
    val bottom = now.filter { it.first != "off" && it.first !in centred && !Vis.full(it.first) }
    val keys = all.mapTo(HashSet()) { it.first }
    val nowKeys = now.mapTo(HashSet()) { it.first }
    val bottomKeys = bottom.mapTo(HashSet()) { it.first }
    companion object {
        @Volatile private var kept: VisLists? = null
        fun now(): VisLists { val s = MyVis.styles(); return kept?.takeIf { it.of === s } ?: VisLists(s).also { kept = it } }
    }
}

/** Two of yours with the same name get a number after it ("My style", "My style 2"), so the menus tell them apart. */
internal fun numbered(items: List<Pair<String, String>>): List<Pair<String, String>> {
    val seen = HashMap<String, Int>()
    return items.map { (k, n) -> val c = (seen[n] ?: 0) + 1; seen[n] = c; k to (if (c == 1) n else "$n $c") }
}

/** Now playing's own visualizer, behind the cover: the slim bars it always had, none, or any of the styles. */
val NP_VIS_STYLES: List<Pair<String, String>> get() = VisLists.now().now

/** The visualizer's settings. The style stays in Music.visPreset (saved with the app's state); the rest are Prefs. */
object Vis {
    const val COLOR = "vis_color"     // the colour, a VIS_COLORS key
    const val NOW = "np_vis"          // Now playing's visualizer, an NP_VIS_STYLES key
    const val NOW_STRENGTH = "np_vis_strength"   // how strongly Now playing's visualizer shows, 0.1 … 1 (a number)

    /** The styles drawn around the middle of the space (the others stand on its bottom). */
    val BUILT_CENTRED = setOf("circle", "ring", "particles", "pulse", "starfield", "sunburst", "galaxy", "flower", "vinyl",
        "lissajous", "kaleido", "tunnel", "orbits", "spiral", "polygons", "radar", "lightrays", "atom", "mandala", "ripples", "nova",
        "honeycomb", "heart", "sunflower", "vortex", "iris", "clockwork") + MORE_VIS_CENTRED.map { it.first } + VIS3_CENTRED.map { it.first }
    /** ... and the styles you made from one of them. */
    val CENTRED: Set<String> get() = VisLists.now().centred
    /** Yours with Dual on: one style in the middle (over the cover on Now playing) and one along the bottom. */
    fun dual(key: String): Boolean = key.startsWith("myvis-") && MyVis.style(key)?.dual == true
    /** On Now playing these are drawn over the big cover (around and through it), not hidden behind it; the styles that
     *  stand on the bottom (bars, wave, glow, terrain…) stay behind, along the bottom of the screen. */
    val OVER_COVER: Set<String> get() = VisLists.now().overCover
    /** A style you made with Full screen on: on Now playing it fills the whole screen behind everything (at its normal
     *  size, the way the Visualizer tab draws it), instead of over the cover or along the bottom. */
    fun full(key: String): Boolean = key.startsWith("myvis-") && MyVis.style(key)?.full == true

    /** The style; an old colour preset ("red"…) is Bars in that colour. */
    fun style(): String = Music.visPreset.let { p -> if (p in VisLists.now().keys) p else "bars" }

    /** The Visualizer tab's "Same as Now playing": it draws Now playing's visualizer (its Dual bottom style too, and
     *  the slim bars), changing as soon as that's changed. Picking a style of its own turns it off. */
    const val SAME_AS_NOW = "vis_same_as_now"
    fun sameAsNow(): Boolean = Prefs.on(SAME_AS_NOW) && onNowNoCover().middle != "off"
    fun setSameAsNow(on: Boolean) = Prefs.set(SAME_AS_NOW, on)
    fun color(): String = if (CoverScene.now != null) CoverScene.now?.visColor.orEmpty().ifEmpty { "cover" } else Prefs.text(COLOR).ifEmpty { Music.visPreset.takeIf { Looks.NEON.containsKey(it) } ?: "auto" }

    /** Settings › Personalization › Colours: a colour you set for one visualizer ("style=colour;…", a Dual one's bottom
     *  part as "myvis-3#bottom"), over the colour it was made with (which stays its default) and the Visualizer's.
     *  Each device's own, as the Visualizer's colour is. */
    const val COLOR_FOR = "vis_color_for"
    /** The colour you set for [style] here ("" none), as it's kept. */
    fun colorSet(style: String): String = org.omarchy.music.VisColourRules.get(Prefs.text(COLOR_FOR), style)
    /** The colour [style] is drawn in, if you set one (null: none, or Scenes from the cover gives the cover's). */
    fun colorFor(style: String): String? = if (CoverScene.now != null) null else colorSet(style).takeIf { it.isNotEmpty() }
    fun setColorFor(style: String, color: String) = Prefs.setText(COLOR_FOR, org.omarchy.music.VisColourRules.set(Prefs.text(COLOR_FOR), style, color))
    /** Now playing's visualizers as you set them (the style, Dual, Dual's bottom style). */
    fun stored() = org.omarchy.music.PresetVisRules.Trio(Prefs.text(NOW, "slim").let { k -> if (k in VisLists.now().nowKeys) k else "slim" },
        Prefs.on(NOW_DUAL), Prefs.text(NOW_BOTTOM, "slim"))
    fun isBottomStyle(k: String): Boolean = k in VisLists.now().bottomKeys
    /** Follows the cover's scene on: its two visualizers, with yours kept where "Presets leave my … visualizer" is on. */
    private fun scene(): org.omarchy.music.PresetVisRules.Trio? = CoverScene.now?.let { sc ->
        // (a scene of your own may have None round the cover or along the bottom: then only the other is drawn, or neither)
        val R = org.omarchy.music.PresetVisRules; val t = R.join(sc.middle, sc.below, Prefs.text(NOW_BOTTOM, "slim"))
        val m = Prefs.on(R.KEEP_MIDDLE); val b = Prefs.on(R.KEEP_BOTTOM)
        if (!m && !b) t else R.mix(stored(), t, m, b, ::isBottomStyle) }
    fun nowStyle(): String = scene()?.now ?: stored().now
    /** Dual on Now playing (its visualizer button): one style in the middle (nowStyle) and one along the bottom. */
    const val NOW_DUAL = "np_vis_dual"
    const val NOW_BOTTOM = "np_vis_bottom"
    fun nowDual(): Boolean = scene()?.dual ?: Prefs.on(NOW_DUAL)
    /** The styles for the middle (around the cover) and for the bottom, as Dual offers them. */
    val MIDDLE_STYLES: List<Pair<String, String>> get() = VisLists.now().middle
    val BOTTOM_STYLES: List<Pair<String, String>> get() = VisLists.now().bottom
    /** Dual's bottom style ("slim" until one's picked). */
    fun nowBottom(): String = (scene()?.bottom ?: Prefs.text(NOW_BOTTOM, "slim")).let { k -> if (isBottomStyle(k)) k else "slim" }
    /** The bottom style drawn with the middle one now (Dual on, and a middle style picked), else null. */
    fun nowSecond(): String? = if (nowDual() && nowStyle() in OVER_COVER && !dual(nowStyle())) nowBottom() else null
    /** What Now playing shows of all that: the one round or over the cover, or the only one ("off": none), and the one along the
     *  bottom with it. One round the cover (Around) hides the middle style picked before it, which is still kept: a preview
     *  that read [nowStyle] alone drew that one (9.2.2, the owner's: "it's showing the vinyl visualizer even though I don't
     *  have that selected at all"). Everything that shows "yours" asks here. */
    data class Shown(val middle: String, val bottom: String? = null)
    fun onNow(): Shown {
        val a = Around.style(); val now = nowStyle()
        return if (a.isEmpty()) Shown(now, nowSecond())
            else Shown(a, nowSecond() ?: now.takeIf { it != "off" && (dual(it) || isBottomStyle(it)) })
    }
    /** ... where there is no cover to go round (the Visualizer tab, its widget): then only the one along the bottom. */
    fun onNowNoCover(): Shown = onNow().let { o -> if (Around.isAround(o.middle)) Shown(o.bottom ?: "off") else o }
    /** The part of [style] to draw there: a Dual one's middle is hidden too by one round the cover. */
    fun partNoCover(style: String): Int = if (Around.on() && dual(style)) MyVis.PART_BOTTOM else MyVis.PART_ALL
    /** Dual on or off: on, the style in use goes to the middle (a middle one if it isn't). */
    fun setNowDual(on: Boolean) {
        Prefs.set(NOW_DUAL, on)
        if (on && nowStyle() !in OVER_COVER) {
            if (nowStyle() in BOTTOM_STYLES.map { it.first }) Prefs.setText(NOW_BOTTOM, nowStyle())
            Prefs.setText(NOW, MIDDLE_STYLES.firstOrNull { it.first == "ring" }?.first ?: MIDDLE_STYLES.firstOrNull()?.first ?: "slim")
        }
    }
    /** Now playing visualizer's strength (its opacity): 0.5 is how faint it always was. */
    fun nowStrength(): Float = Prefs.num(NOW_STRENGTH, 0.5f).coerceIn(0.1f, 1f)

    /** Before 3.0 the colours were styles: a saved one becomes Bars with that colour. */
    fun migrate() {
        val p = Music.visPreset
        if (!Looks.NEON.containsKey(p)) return
        if (Prefs.text(COLOR).isEmpty()) Prefs.setText(COLOR, p)
        Music.chooseVisPreset("bars")
    }
}

/** A visualizer colour's little sample for the menu. */
fun visSwatch(key: String, accent: Color): Pair<Color, Brush> = Color(0xFF101014) to
    if (key == "auto") SolidColor(accent)
    // Quiet to loud as well as bass to treble, so the blends that go by loudness show their range too.
    else VisPalette(key, accent, 0f).let { p -> Brush.horizontalGradient(List(5) { p.at(it / 4f, 0.3f + 0.6f * it / 4f) }) }

/** A colour's little sample: a dot of it on a dark circle (the colour menus; Now playing's visualizer pane too). */
@Composable
fun VisColorDot(bg: Color, dot: Brush) {
    Box(Modifier.size(20.dp).clip(R.pill).background(bg).border(1.dp, C.line, R.pill), contentAlignment = Alignment.Center) {
        Box(Modifier.size(10.dp).clip(R.pill).background(dot))
    }
}

/** The Visualizer tab: what's playing, drawn with its sound (Android's Visualizer on the player's own audio session, so
 *  only this app's sound, never the mic; on the PC the song decoded again in step). A style and, apart from it, a colour. */
@Composable
fun VisualizerTab() {
    var allowed by remember(Music.resumed) { mutableStateOf(hasPermission(Perm.MIC)) }
    val ask = rememberPermission { allowed = it }
    if (!allowed && !org.omarchy.music.Remote.active) {   // the PC's remote: the PC's sound, no permission needed
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(SPECTRUM_ASK, style = T.sub, textAlign = TextAlign.Center)
            Box(Modifier.padding(top = 14.dp)) { Pill("Allow it") { ask.launch(Perm.MIC) } }
        }
        return
    }
    LaunchedEffect(Unit) { Vis.migrate() }
    var failed by remember { mutableStateOf<String?>(null) }
    val s = rememberVis(true) { failed = it } ?: remember { VisState() }
    val style = Vis.style()
    val colorKey = Vis.color()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            // The styles in a row that scrolls: ‹ and › step through it (on the PC a mouse can't swipe it; Shift + wheel scrolls it too)
            val styleScroll = rememberScrollState()
            val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
            fun step(by: Float) { scrollScope.launch { styleScroll.animateScrollBy(by) } }
            if (styleScroll.canScrollBackward) Chip("‹", false) { step(-420f) }
            Row(Modifier.weight(1f).horizontalScroll(styleScroll)
                .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Right-click (or hold) one: ★ Favourite (to the front), or Delete one you made
                // Now playing's visualizer, whichever it is (and its Dual bottom style), here full screen
                val same = Prefs.on(Vis.SAME_AS_NOW)
                Chip("Same as Now playing", same) { Vis.setSameAsNow(!same) }
                Favs.sorted(Favs.VIS, VIS_STYLES).forEach { (k, label) -> androidx.compose.runtime.key(k) { MenuChip(label, !same && style == k, { Favs.menu(Favs.VIS, k, label) }) { Vis.setSameAsNow(false); Music.chooseVisPreset(k) } } }
                // Your own style or colour blend (and the one picked, if it's yours, to change it)
                Chip(if (style.startsWith("myvis-")) "✎ Change yours" else "+ Make your own", false) {
                    Ui.current?.let { it.makerEdit = style.takeIf { s -> s.startsWith("myvis-") }; it.sheet = "vismaker" }
                }
            }
            if (styleScroll.canScrollForward) Chip("›", false) { step(420f) }
            Spacer(Modifier.width(4.dp))
            val accent = C.accent
            ChoicePill(Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), colorKey, group = { MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { visSwatch(it, accent) },
                preview = { VisColourPages(Vis.style(), it) },
                kind = Favs.VIS_COLOURS, menu = { k, l -> Favs.menu(Favs.VIS_COLOURS, k, l) }) { CoverScene.letGo(); Prefs.setText(Vis.COLOR, it) }
        }
        val accent = C.accent
        val fg = C.fg
        // To the screen's edges and its foot, as Now playing's is (5.3.16: it stood 16dp in, over the song's name)
        Box(Modifier.weight(1f).fillMaxWidth()) {
        Canvas(Modifier.fillMaxSize().padding(top = 8.dp).graphicsLayer()) {
            if (s.frame < 0) return@Canvas   // read, so it's drawn again each frame
            if (Vis.sameAsNow()) {
                // As Now playing draws it: its style over the whole area, Dual's bottom style along the bottom under it
                val (main, second) = Vis.onNowNoCover()
                fun androidx.compose.ui.graphics.drawscope.DrawScope.one(st: String, part: Int) {
                    if (st == "slim") { drawSlim(s.levels, VisPalette.of("bars", colorKey, accent, s.phase).main, 2.6f); return }
                    // One that stands along the bottom is drawn as Now playing draws it: right down to the edge (5.3.17:
                    // drawn the tab's way, it stood on a floor a fifth of the way up, with its reflection under it)
                    val low = part == MyVis.PART_BOTTOM || !(st in Vis.CENTRED || Vis.full(st))
                    MyVis.drawingPart(part) { drawVis(st, s, VisPalette.of(st, colorKey, accent, s.phase), fg, backdrop = low) }
                }
                clipRect {
                    if (second == null) one(main, Vis.partNoCover(main))
                    else {
                        // The middle one as high as it goes: in a square under the row of styles, not centred on the whole tab
                        val side = 16.dp.toPx(); val w = (size.width - 2 * side).coerceAtLeast(1f)
                        translate(left = side) { withSize(w, minOf(w, size.height)) { one(main, MyVis.PART_MIDDLE) } }
                    }
                    second?.let { b ->
                        val h = size.height * 0.34f   // (about Now playing's share of the height)
                        translate(top = size.height - h) { withSize(size.width, h) { one(b, MyVis.PART_BOTTOM) } }
                    }
                }
                return@Canvas
            }
            val pal = VisPalette.of(style, colorKey, accent, s.phase)
            // (the tab's own style too: one that stands along the bottom goes right down to the edge, no floor under it)
            clipRect { drawVis(style, s, pal, fg, backdrop = !(style in Vis.CENTRED || Vis.full(style))) }
        }
        // (the song's name is in the mini player above; only what went wrong, or nothing playing, is said here)
        (failed ?: if (Music.current() == null) "Nothing playing" else null)?.let {
            Text(it, style = T.sub, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 10.dp), textAlign = TextAlign.Center) }
        }
    }
}
