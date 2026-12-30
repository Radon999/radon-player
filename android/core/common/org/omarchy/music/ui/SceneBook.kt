package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.omarchy.music.CoverSceneRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.SceneBookRules

/** Scenes from the cover, made your own ([SceneBookRules]): the scenes you made, the ready-made ones you took out of
 *  the rotation and your favourites, kept as settings; the Preview menu of every scene and the screen a scene is made
 *  or edited in (Settings › Personalization, under Scenes from the cover). */
object SceneBook {
    private val R = SceneBookRules
    const val MINE = "cover_scenes_mine"
    const val OUT = "cover_scenes_out"
    const val FAV = "cover_scenes_fav"

    /** Bumped at every change, so the menu and the settings line are drawn again. */
    var version by mutableStateOf(0)
        private set
    /** The scene being made or edited (null: none): its screen is open. */
    var editing by mutableStateOf<SceneBookRules.Mine?>(null)
    /** Custom: the colour picked, while it is asked which scene to start from (null: not asked). */
    var choosing by mutableStateOf<Int?>(null)
    /** A sheet of ready-made scenes side by side, by name (the PC's "show scenes A, B": the checks picture it, so new
     *  scenes can be looked at before a release); null: not shown. */
    var gallery by mutableStateOf<List<String>?>(null)

    /** The scenes as they are kept (one that follows a preset: as it was when last saved). */
    private fun raw(): List<SceneBookRules.Mine> {
        // (8.1, once on each device) the changes made to the ready-made presets, made to your copies of them too
        if (!Prefs.on(R.DONE_81)) runCatching {
            val before = Prefs.text(MINE); val after = R.write(R.upTo81(R.parse(before)))
            Prefs.set(R.DONE_81, true)
            if (after != before && before.isNotBlank()) Prefs.setText(MINE, after)
        }
        // (8.2, once on each device) the copies of presets made before a copy remembered its preset: they follow it from now on
        if (!Prefs.on(R.DONE_82)) runCatching {
            val before = Prefs.text(MINE)
            Prefs.set(R.DONE_82, true)
            if (before.isNotBlank()) {
                val names = LinkedHashMap<String, String>()
                for (p in MyPresets.BUILT) if (p.key != CoverScene.PRESET && p.key != CoverScene.GLASS_PRESET) names.putIfAbsent(p.name, p.key)
                val after = R.write(R.linkedByName(R.parse(before), names))
                if (after != before) Prefs.setText(MINE, after)
            }
        }
        return R.parse(Prefs.text(MINE))
    }
    /** What [mine] was last worked out from, and what it came to (it is asked for many times a second). */
    private var cache: Pair<List<String>, List<SceneBookRules.Mine>>? = null
    private var following = false
    /** Your scenes. One copied from a preset follows it (8.2): its effects, stars and visualizers are the preset's as
     *  it is now (your edits of the preset too), until the scene itself is edited. A preset that is gone: the scene
     *  stays as it last was. */
    fun mine(): List<SceneBookRules.Mine> {
        val list = raw()
        if (following || list.none { it.from.isNotEmpty() }) return list
        val stamp = listOf(Prefs.text(MINE), Prefs.text(MyPresets.PREF), Prefs.text(org.omarchy.music.PresetEditRules.PREF))
        cache?.let { if (it.first == stamp) return it.second }
        following = true
        val out = try { list.map { m -> if (m.from.isEmpty()) m else runCatching { Convert.ofPreset(m.from) }.getOrNull()?.let { r ->
            R.following(m, Convert.plain(r.fx), r.middle.orEmpty(), r.below.orEmpty(), r.stars) } ?: m } } finally { following = false }
        cache = stamp to out
        return out
    }
    fun out(): Set<String> = R.lines(Prefs.text(OUT))
    fun favs(): Set<String> = R.lines(Prefs.text(FAV))

    fun rows(): List<SceneBookRules.Row> { version; return R.rows(mine(), out(), favs(), CoverScene.energyOn(), Copied.all().keys) }
    /** Every colour scene (or every energy scene), whichever type is in use: for the menus that offer both. */
    fun rowsOf(energy: Boolean): List<SceneBookRules.Row> { version; return R.rows(mine(), out(), favs(), energy, Copied.all().keys).filter { !it.key.startsWith("fav:") } }
    fun bump() { version++ }

    fun save(m: SceneBookRules.Mine) {
        // (8.2) a copy of a preset edited here no longer follows it, but it is still a copy: it stays under Copied from other sources
        raw().firstOrNull { it.id == m.id }?.let { if (it.from.isNotEmpty() && m.from.isEmpty()) Copied.mark(m.key, Convert.PRESET) }
        Prefs.setText(MINE, R.write(R.saved(raw(), m))); version++
    }
    fun delete(id: String) {
        Copied.forget("c:$id")
        val (list, favs) = R.deleted(raw(), favs(), id)
        Prefs.setText(MINE, R.write(list)); Prefs.setText(FAV, R.writeLines(favs)); Prefs.setText(OUT, R.writeLines(R.outWithout(out(), id))); version++
    }
    /** (8.3) The favourites as they are now: a card's Style menu took some off ([Favs]). */
    fun setFavs(favs: Set<String>) { Prefs.setText(FAV, R.writeLines(favs)); version++ }
    /** Several scenes made favourites (or taken off) at once: Preview's Select several. */
    fun favMany(keys: List<String>, on: Boolean) {
        val now = LinkedHashSet(R.lines(Prefs.text(FAV))); val had = now.size
        keys.map { R.real(it) }.forEach { if (on) now.add(it) else now.remove(it) }
        Prefs.setText(FAV, R.writeLines(now)); version++
        val n = kotlin.math.abs(now.size - had)
        Music.toast(if (on) "$n made favourite${if (n != 1) "s" else ""}: under Favourites too now" else "$n taken off your favourites")
    }
    /** Several scenes (ready-made, or your own) taken out of the rotation (or put back) at once: Preview's Select several. */
    fun outMany(keys: List<String>, takeOut: Boolean) {
        val (now, n) = R.outMany(out(), keys, mine(), takeOut)
        if (n > 0) { Prefs.setText(OUT, R.writeLines(now)); version++ }
        val left = keys.map { R.real(it) }.distinct().size - n
        val rest = if (left > 0) " ($left left as ${if (left == 1) "it was" else "they were"}: ${if (takeOut) "out already" else "in already"}, or a ready-made one your edited copy stands for)" else ""
        Music.toast((if (takeOut) "$n taken out of the rotation: ${if (n == 1) "it stays" else "they stay"} in this list, to put back" else "$n put back in the rotation") + rest)
    }
    private fun toggle(pref: String, key: String) {
        val now = LinkedHashSet(R.lines(Prefs.text(pref)))
        if (!now.remove(key)) now.add(key)
        Prefs.setText(pref, R.writeLines(now)); version++
    }

    /** What a row's ⋯ (a right-click on the PC) does: [SceneBookRules.actions], each with what it does. */
    fun menu(key: String): List<Pair<String, () -> Unit>> {
        val k = R.real(key)
        val mine = mine()
        return R.actions(key, mine, out(), favs()).map { what -> what to {
            when (what) {
                "Take out of the rotation" -> { toggle(OUT, k.removePrefix("d:")); Music.toast("Out of the rotation: it stays in this list, to put back") }
                "Put back in the rotation" -> toggle(OUT, k.removePrefix("d:"))
                "★ Favourite", "Unfavourite" -> toggle(FAV, k)
                "Delete" -> mine.firstOrNull { it.key == k }?.let { m ->
                    delete(m.id)
                    if (m.edited) Music.toast("Deleted: “${m.base}” as it came is back in the rotation") }
                "Edit" -> editing = if (k.startsWith("d:")) R.editOf(k.removePrefix("d:"), mine) else mine.firstOrNull { it.key == k }
            }
            Unit
        } } + (if (mine.any { it.key == k && !it.edited }) listOf("Move to another colour…" to { moving = true; copying = key }) else emptyList()) +   // (8.2: one of yours put under the wrong colour)
            ("Add to a playlist…" to { LookLists.ask(listOf(org.omarchy.music.LookListRules.scene(key))) }) +   // (8.2: Shuffle and custom playlists)
            ("Copy to a colour or an energy…" to { moving = false; copying = key }) + ("Copy to another kind…" to { Convert.asking = Convert.ofScene(key); Unit })   // (8.0: a preset, a lyrics card, a Wrapped style, a clip's style)
    }

    private val fxNames by lazy { LookFx.MENU.toMap() }
    private val visNames by lazy { VIS_BASES.toMap() }
    /** A scene in words: its effects and its two visualizers. */
    fun describe(key: String): String {
        val (s, _) = R.sceneOf(key, mine()) ?: return ""
        val fx = (if (s.stars) listOf("Stars") else emptyList()) + s.fx.map { fxNames[LookFx.keyOf(it)] ?: LookFx.keyOf(it) }
        return "Effects: " + fx.joinToString(", ").ifEmpty { "none" } + ". Round the cover: " + (s.around?.let { Around.name(it) + " (round its edge)" } ?: if (s.vis == org.omarchy.music.CoverSceneRules.NONE) "none" else visNames[s.vis] ?: s.vis) +
            ". Along the bottom: " + (if (s.bottom == org.omarchy.music.CoverSceneRules.NONE) "none" else visNames[s.bottom] ?: s.bottom) + "."
    }

    /** The colours, for a menu: its place in the list as the key. */
    val colourOptions: List<Pair<String, String>> get() = R.COLOURS.mapIndexed { i, c -> i.toString() to c.first }
    /** The ten steps of energy, for a menu (8.0): the slot's number as the key. */
    val energyOptions: List<Pair<String, String>> get() = R.slots(true).map { it.toString() to R.slotName(it) }
    /** Where a scene can go: the colours, or the steps of energy. */
    fun slotOptions(energy: Boolean) = if (energy) energyOptions else colourOptions
    /** A slot's colour to show it by: the colour itself, or the step's (cool for calm, hot for lively). */
    fun slotRgb(slot: Int): Int = if (R.isEnergy(slot)) org.omarchy.music.EnergySceneRules.swatch(slot - R.ENERGY_BASE + 1) else R.COLOURS.getOrNull(slot)?.second ?: 0x808080
    fun colourSwatch(key: String): Pair<Color, Brush>? = key.toIntOrNull()?.takeIf { R.validSlot(it) }?.let { Color(0xFF101014) to SolidColor(Color(0xFF000000L or slotRgb(it).toLong())) }
    /** A scene (by its row) copied to another slot as a new scene of yours: to a colour, or to a step of energy. */
    fun copyTo(key: String, slot: Int) {
        val m = R.copyTo(key, slot, mine()) ?: return
        save(m.copy(name = m.name.ifBlank { "My scene" }))
        Music.toast("“${m.name}” is now also a scene of yours under ${R.slotName(slot)}" + if (R.isEnergy(slot) != CoverScene.energyOn()) " (change the scene type to see it)" else "")
    }
    /** (8.2) A scene of yours moved to another colour (or step of energy): the same scene, still a favourite or out of
     *  the rotation as it was, and still following its preset. */
    fun moveTo(key: String, slot: Int) {
        val m = raw().firstOrNull { it.key == R.real(key) } ?: return
        if (m.slot == slot) return
        save(m.copy(slot = slot, bg = if (R.isEnergy(slot)) m.bg else emptyList()))
        Music.toast("“${m.name}” moved to ${R.slotName(slot)}" + if (R.isEnergy(slot) != CoverScene.energyOn()) " (change the scene type to see it)" else "")
    }
    /** ⋯ › Copy to…: asked where (8.0). [moving]: asked where to move it instead (8.2). */
    var copying by mutableStateOf<String?>(null)
    var moving by mutableStateOf(false)
}

/** A scene as it would look, moving: a dark backdrop in the colour it is for, its effects, a square where the cover is
 *  with its middle visualizer round it, and its bottom visualizer, all in that colour. */
@Composable
internal fun ScenePreview(s: CoverSceneRules.Scene, slot: Int, w: Dp = PW, h: Dp = PH) {
    val rgb = SceneBook.slotRgb(slot)
    val (hue, sat, light) = CoverSceneRules.hsl(rgb)
    fun col(l: Float, s2: Float = sat) = Color(0xFF000000L or CoverSceneRules.rgb(hue, s2, l).toLong())
    val own = s.bg.map { Color(0xFF000000L or it.toLong()) }   // (an energy scene's own background)
    val top = own.firstOrNull() ?: col(0.22f, sat.coerceAtMost(0.7f)); val bottom = own.lastOrNull() ?: col(0.08f, sat.coerceAtMost(0.7f))
    val bright = col(light.coerceIn(0.58f, 0.8f))   // what it is drawn in: the colour, light enough to show on the dark
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.size(w, h).clip(shape).background(Brush.verticalGradient(if (own.size > 2) own else listOf(top, bottom))).border(1.dp, C.line, shape)) {
        if (s.stars) Stars()
        if (s.fx.isNotEmpty()) LookEffects(s.fx.toSet(), accent = bright, fg = Color.White, bg = bottom)
        s.middle?.let { NowVisSample(it, bright, Modifier.fillMaxSize(), colorKey = s.visColor.ifEmpty { "!auto" }) }
        // (8.2) one round the cover's own edge, as a preset copied here has it
        val ar = s.around
        val sample = if (ar != null) rememberSampleVis() else null
        if (ar != null && sample != null) androidx.compose.foundation.Canvas(Modifier.align(Alignment.Center).requiredSize(w * 0.34f * (1f + 2f * Around.REACH))) {
            if (sample.frame < 0) return@Canvas
            drawAround(ar, sample, VisPalette.of(ar, s.visColor.ifEmpty { "!auto" }, bright, sample.phase), (w * 0.34f).toPx(), 8.dp.toPx(), 0.9f)
        }
        Box(Modifier.align(Alignment.Center).size(w * 0.34f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF000000L or rgb.toLong())))
        s.below?.let { NowVisSample(it, bright, Modifier.fillMaxSize(), colorKey = s.visColor.ifEmpty { "!auto" }, bottomOnly = true) }
    }
}

/** The Preview menu's picture for a row. */
@Composable
internal fun ScenePreviewOf(key: String) {
    SceneBook.version
    val (s, slot) = SceneBookRules.sceneOf(key, SceneBook.mine()) ?: return
    ScenePreview(s, slot)
}

/** A scene made or edited: its name, the colour of cover it is for, its effects and its two visualizers, with how it
 *  looks underneath. An edited ready-made scene is a copy: the ready-made one stays in the list, out of the rotation
 *  while the copy lives. */
/** The editor itself: a scene's name, colour, effects and two visualizers, how it looks underneath, and Save / Cancel.
 *  Shown right in the Preview menu under the scene being edited (the owner's wish, 5.3.15: no leaving the menu), and
 *  in a box of its own for a new scene (Custom). Saved: kept, and put on at once to see. */
/** (a scene from scratch: no visualizer picked yet) */
private val NONE_YET = listOf("" to "Pick one")
/** (no visualizer there at all: a scene that is better without one, the owner's wish, 5.3.38) */
private val NO_VIS = listOf(org.omarchy.music.CoverSceneRules.NONE to "None")

// (each menu's picture is this scene with that choice in it, in the cover's colour: not the app's look, the owner's wish, 5.3.16)
@Composable
internal fun SceneEditBody(start: SceneBookRules.Mine, close: () -> Unit) {
    var m by remember(start.id) { mutableStateOf(start) }
    val centred = remember { VIS_BASES.filter { it.first in Vis.BUILT_CENTRED } + AROUND_STYLES.map { it.first to it.second + " (round the cover's edge)" } }
    val bottoms = remember { VIS_BASES.filter { it.first !in Vis.BUILT_CENTRED } }
    val fxOptions = remember { LookFx.MENU }
    Text(if (start.edited) "This is your copy of the ready-made scene. While you keep it, it comes up in place of the ready-made one, which stays in " +
            "Default scenes as it came; delete your copy and the ready-made one is back in the rotation."
        else if (start.from.isNotEmpty()) "This scene is a copy of the preset “" + (MyPresets.of(start.from)?.name ?: start.name) + "” and follows it: change the preset and this changes too. " +
            "Save it here and it becomes a scene of its own, as you leave it, and no longer follows the preset."
        else if (start.energy) "An energy scene of yours comes up, with the ready-made ones still in the rotation, when a song of its energy plays (1 the calmest, 10 the liveliest)."
        else "A scene of yours comes up, with the ready-made ones still in the rotation, when a cover of its colour comes along.", style = T.sub)
    Field(m.name, "The scene's name") { m = m.copy(name = it) }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (start.energy) "For songs of" else "For covers that are", style = T.body, modifier = Modifier.weight(1f))
        if (start.edited) Text(SceneBookRules.slotName(m.slot), style = T.body.copy(color = C.accent))
        else ChoicePill(SceneBook.slotOptions(start.energy), m.slot.toString(), swatch = { SceneBook.colourSwatch(it) }) { k -> k.toIntOrNull()?.let { m = m.copy(slot = it) } }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Effects", style = T.body, modifier = Modifier.weight(1f))
        ChoicePill(Favs.sorted(Favs.EFFECTS, fxOptions), "", group = { MenuGroups.effect(it) }, describe = { LookFx.describe(it) }, preview = { k -> ScenePreview((if (k == "stars") m.copy(stars = true) else if (LookFx.has(m.fx.toSet(), k)) m else m.copy(fx = m.fx + k)).scene, m.slot) },
            chosen = m.fx.map { LookFx.keyOf(it) }.toSet() + (if (m.stars) setOf("stars") else emptySet()), favKind = Favs.EFFECTS, making = true) { k ->
            // (8.0: an effect may carry a colour of its own, "key@colour": told apart by its key)
            m = if (k == "stars") m.copy(stars = !m.stars) else if (LookFx.has(m.fx.toSet(), k)) m.copy(fx = m.fx.filter { LookFx.keyOf(it) != k }) else m.copy(fx = m.fx + k)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Round the cover", style = T.body, modifier = Modifier.weight(1f))
        ChoicePill((if (m.vis.isBlank()) NONE_YET else emptyList()) + NO_VIS + Favs.sorted(Favs.VIS, centred), m.vis, group = { if (it.startsWith(org.omarchy.music.CoverSceneRules.AROUND)) "Round the cover's edge" else MenuGroups.vis(it) }, preview = { k -> ScenePreview(m.copy(vis = k).scene, m.slot) }, favKind = Favs.VIS, making = true) { if (it.isNotBlank()) m = m.copy(vis = it) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Along the bottom", style = T.body, modifier = Modifier.weight(1f))
        ChoicePill((if (m.bottom.isBlank()) NONE_YET else emptyList()) + NO_VIS + Favs.sorted(Favs.VIS, bottoms), m.bottom, group = { MenuGroups.vis(it) }, preview = { k -> ScenePreview(m.copy(bottom = k).scene, m.slot) }, favKind = Favs.VIS, making = true) { if (it.isNotBlank()) m = m.copy(bottom = it) }
    }
    // 8.0, colours: the visualizers' (from the cover, or any colour or blend), each effect's, and, an energy scene's alone, the background's
    val acc = C.accent
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Visualizers' colour", style = T.body, modifier = Modifier.weight(1f))
        ChoicePill(listOf("" to "From the cover") + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS.filter { it.first != "auto" && it.first != "cover" }), m.visColor,
            group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) },
            swatch = { k -> if (k.isEmpty()) null else visSwatch(k, acc) }, favKind = Favs.VIS_COLOURS, making = true) { m = m.copy(visColor = it) }
    }
    FxColors(m.fx.toSet(), "Cover's") { m = m.copy(fx = it.toList()) }
    if (start.energy) SceneBackground(m.bg) { m = m.copy(bg = it) }
    else Text("The background of a colour scene is always the cover's own colours. In an energy scene (Change scene type) it can be changed too.", style = T.sub, modifier = Modifier.padding(top = 6.dp))
    Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) { ScenePreview(m.scene, m.slot) }
    Text(SceneBookRules.rotationText(m.slot, SceneBookRules.saved(SceneBook.mine(), m), SceneBook.out()) + " with this one.", style = T.sub, modifier = Modifier.padding(top = 6.dp))
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        Pill("Save") {
            val why = SceneBookRules.problem(m)
            if (why.isNotEmpty()) Music.toast(why)
            else {
                val done = m.copy(name = m.name.trim(), from = "")   // (edited here: its own from now on, no longer its preset's)
                SceneBook.save(done)
                runCatching { CoverScene.tryOn(done.scene) }   // (seen at once, when Scenes from the cover is on and a song is playing)
                Music.toast("Saved: “${done.name}” is in the rotation for " + if (done.energy) SceneBookRules.slotName(done.slot).lowercase() else "${SceneBookRules.slotName(done.slot).lowercase()} covers"); close()
            }
        }
        Pill("Cancel", quiet = true) { close() }
    }
}

/** An energy scene's background: the cover's colours (none here), or up to three of its own, top to bottom. */
@Composable
private fun SceneBackground(bg: List<Int>, set: (List<Int>) -> Unit) {
    var picking by remember { mutableStateOf(0) }
    fun col(v: Int) = Color(0xFF000000L or v.toLong())
    fun rgb(c: Color) = c.toArgb() and 0xFFFFFF
    Text("Background: the cover's colours, or up to three of its own, top to bottom", style = T.sub, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
        bg.forEachIndexed { i, v ->
            ColourSlot("", col(v), picking == i, 34.dp, onBlend = { cs -> set(cs.take(3).map { rgb(it) }); picking = 0 },
                onColour = { c -> set(bg.toMutableList().also { it[i] = rgb(c) }); picking = i }) { picking = i }
        }
        if (bg.size < 3) Pill(if (bg.isEmpty()) "Its own background" else "Add a colour", quiet = true) { set(bg + (bg.lastOrNull() ?: 0x14141E)); picking = bg.size }
        if (bg.isNotEmpty()) Pill("The cover's", quiet = true) { set(emptyList()); picking = 0 }
    }
    if (bg.isNotEmpty()) {
        val i = picking.coerceIn(0, bg.lastIndex)
        ColorPicker(col(bg[i])) { c -> set(bg.toMutableList().also { it[i] = rgb(c) }) }
    }
}

/** Edit, in the Preview menu: the editor for that row's scene, right under it (a ready-made one: your copy of it). */
@Composable
internal fun SceneEditInline(key: String, done: () -> Unit) {
    val start = remember(key) {
        val mine = SceneBook.mine(); val k = SceneBookRules.real(key)
        if (k.startsWith("d:")) SceneBookRules.editOf(k.removePrefix("d:"), mine) else mine.firstOrNull { it.key == k }
    }
    if (start == null) { androidx.compose.runtime.LaunchedEffect(key) { done() }; return }
    Column(Modifier.padding(top = 4.dp)) {
        Text(if (start.edited) "Editing “${start.base}” (your copy of it)" else "Editing “${start.name}”", style = T.body.copy(color = C.accent))
        SceneEditBody(start, done)
    }
}

@Composable
internal fun SceneEditDialog(start: SceneBookRules.Mine) {
    val isNew = remember(start.id) { SceneBook.mine().none { it.id == start.id } }
    val close = { SceneBook.editing = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (start.edited) "Edit “${start.base}”" else if (isNew) "A scene of your own" else "Edit “${start.name}”", style = T.title, maxLines = 2) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { SceneEditBody(start, close) } },
        confirmButton = {}, dismissButton = {})
}


/** Custom, once a colour is picked: every scene there is for that colour (the ready-made five, then your own), to
 *  pick the one the new scene starts as a copy of. */
@Composable
internal fun SceneBaseDialog(slot: Int) {
    val R = SceneBookRules
    val mine = SceneBook.mine()
    val close = { SceneBook.choosing = null }
    val colour = R.slotName(slot)
    val what = if (R.isEnergy(slot)) "$colour songs" else "$colour covers"
    // The one tapped to look at: its picture opens under it; a second tap on it starts from it (as in Preview).
    var seen by remember(slot) { androidx.compose.runtime.mutableStateOf("") }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { androidx.compose.material3.Text("A scene for $what", style = T.title) },
        text = {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                androidx.compose.material3.Text("Start from scratch, or from a scene: tap one to see it, tap it again to start from it. Yours begins as a copy, to name and change; the one you pick stays as it is.", style = T.sub,
                    modifier = androidx.compose.ui.Modifier.padding(bottom = 6.dp))
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxWidth()
                    .clickable { SceneBook.editing = R.scratch(slot, mine); close() }.padding(vertical = 8.dp)) {
                    androidx.compose.material3.Text("Start from scratch", style = T.body.copy(color = C.accent))
                    androidx.compose.material3.Text(if (R.isEnergy(slot)) "Only the cover's colours behind: no effects, and the two visualizers for you to pick." else "Only the $colour background: no effects, and the two visualizers for you to pick.", style = T.sub)
                }
                R.bases(slot, mine).forEach { (key, name) -> androidx.compose.runtime.key(key) {
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxWidth()
                        .clickable { if (seen == key) { SceneBook.editing = R.from(key, slot, mine); close() } else seen = key }.padding(vertical = 8.dp)) {
                        androidx.compose.material3.Text(name, style = T.body.copy(color = C.fg))
                        SceneBook.describe(key).takeIf { it.isNotBlank() }?.let { androidx.compose.material3.Text(it, style = T.sub, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        if (seen == key) {
                            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(top = 6.dp)) { ScenePreviewOf(key) }
                            androidx.compose.material3.Text("Tap again to start from this one", style = T.sub.copy(color = C.accent), modifier = androidx.compose.ui.Modifier.padding(top = 4.dp))
                        }
                    }
                } }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(close) { androidx.compose.material3.Text("Cancel", color = C.muted) } })
}


/** Ready-made scenes side by side, each as its Preview picture with its name and the colour of cover it is for
 *  ([SceneBook.gallery]). A click anywhere closes it. */
@Composable
fun SceneGallery(names: List<String>) {
    val found = names.mapNotNull { n -> SceneBookRules.defaultNamed(n.trim()) }
    androidx.compose.ui.window.Dialog(onDismissRequest = { SceneBook.gallery = null },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF101014)).clickable { SceneBook.gallery = null }.padding(10.dp)) {
            found.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    row.forEach { (s, slot) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ScenePreview(s, slot, w = 206.dp, h = 206.dp)
                            Text(s.name + " · " + SceneBookRules.slotName(slot), style = T.sub.copy(color = Color.White), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}


/** ⋯ › Copy to a colour or an energy (8.0): a scene made a new scene of yours somewhere else: a colour scene under
 *  another colour, or as an energy scene under one of the ten steps, and an energy scene the other way round. */
@Composable
internal fun SceneCopyDialog(key: String) {
    val close = { SceneBook.copying = null }
    val found = SceneBookRules.sceneOf(key, SceneBook.mine())
    val name = found?.first?.name.orEmpty()
    val move = SceneBook.moving
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (move) "Move “$name” to…" else "Copy “$name” to…", style = T.title, maxLines = 2) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(if (move) "The scene itself moves there (now under ${SceneBookRules.slotName(found?.second ?: 0)}): it comes up for covers of that colour, or for songs that lively, from now on." else "It becomes a new scene of yours there, to rename or change; this one stays as it is. A colour scene comes up for covers of that colour; an energy scene for songs that lively (1 the calmest, 10 the liveliest).", style = T.sub)
            for (energy in listOf(false, true)) {
                Text(if (energy) "Energy scenes" else "Colour scenes", style = T.body.copy(color = C.accent), modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                SceneBookRules.slots(energy).forEach { slot ->
                    Row(Modifier.fillMaxWidth().clickable { if (move) SceneBook.moveTo(key, slot) else SceneBook.copyTo(key, slot); close() }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(16.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF000000L or SceneBook.slotRgb(slot).toLong())))
                        Text(SceneBookRules.slotName(slot), style = T.body, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        } },
        confirmButton = {}, dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}
