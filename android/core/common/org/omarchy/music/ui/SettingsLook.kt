package org.omarchy.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import org.omarchy.music.Music
import kotlin.math.roundToInt

// Settings › Personalization: looks, scenes, effects, colours, sizes and presets.

/** Settings › Personalization (also the Now playing look pane): Look, Theme, the Now playing look's fallback, and Now
 *  playing's background and visualizer. */
@Composable
fun PersonalizationLines(ui: Ui) {
    // A preset put on: every line below starts again from the new choices
    androidx.compose.runtime.key(MyPresets.applied) { PersonalizationBody(ui) }
}

/** 8.3: above Personalization's drop-downs, while a preset, a scene or an energy scene is the one on screen (picked,
 *  from the shuffle, or come with the album's cover): a button straight to its editor. Nothing with none on. */
@Composable
private fun CustomizeCurrentLine(ui: Ui) {
    val R = org.omarchy.music.SceneBookRules
    val scene = CoverScene.now
    var label = ""; var open: (() -> Unit)? = null
    if (scene != null && Music.look == Looks.NOW_PLAYING) {
        val mine = SceneBook.mine()
        val m = mine.firstOrNull { it.scene == scene } ?: R.editOf(scene.name, mine)
        if (m != null) { label = org.omarchy.music.CustomizeRules.label(scene.name, scene = true, energy = R.isEnergy(m.slot)); open = { SceneBook.editing = m } }
    } else if (scene == null && !CoverScene.on() && !CoverScene.glassOn()) {
        val p = MyPresets.current()
        if (p != null) {
            label = org.omarchy.music.CustomizeRules.label(p.name, scene = false, energy = false)
            open = if (p.mine) ({ MyPresets.editing = p.key; Music.toast("Change anything on the tab, then Save changes") })
                else if (MyPresets.raw(p.key) != null) ({ ui.presetEdit = listOf(p.key) }) else null
        }
    }
    val go = open ?: return
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, bottom = 6.dp)) { Pill(label) { go() } }
}

@Composable
private fun PersonalizationBody(ui: Ui) {
            CustomizeCurrentLine(ui)
            SubGroup("Simplistic mode", ui) { SimplisticLines() }
            SubGroup("Presets, look, theme, layout and effects", ui) {
            TransferLine(ui)
            // Every theme and look of the app's screens in one place (the Visualizer's own looks stay on the Visualizer).
            PresetLines(ui)
            Line("Look", "",
                false, note = (if (Simplistic.on) "Simplistic mode is on, so the look picked here is kept and shows once that is turned off.\n\n" else "") + Looks.describe(Music.look) + if (CoverScene.on()) "\n\nScenes from the cover is on (Scenes, below). Picking another look turns it off." else "") {
                // Right-click (or hold) one: ★ Favourite (to the top), or Delete one you made
                ChoicePill(Favs.sorted(Favs.LOOKS, Looks.ALL), Music.look, group = { MenuGroups.look(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, swatch = { k -> SeenLooks.swatch(k).let { it.first to SolidColor(it.second) } },
                    describe = { lookDesc(it) }, preview = { LookPages(it) }, kind = Favs.LOOKS, menu = { k, l -> Favs.menu(Favs.LOOKS, k, l) }) { pickLook(ui, it) }
            }
            // (the Simple look's window: what you answered as you picked it, to change here)
            if (Simplistic.look && !Simplistic.on) SeeThroughLines(mode = false)
            // The app's style, apart from its colours: kept with the other settings (so backups and Sync carry it too).
            val theme = org.omarchy.music.Prefs.text(Themes.PREF, Themes.STANDARD).takeIf { Themes.known(it) } ?: Themes.STANDARD
            Line("Theme", "",
                false, note = Themes.of(theme)?.desc.orEmpty()) {
                ChoicePill(Favs.sorted(Favs.THEMES, Themes.menu()), theme, group = { MenuGroups.theme(it) }, always = listOf(MenuGroups.YOURS), twice = true, describe = { Themes.of(it)?.desc.orEmpty() }, preview = { ThemePages(it) },
                    kind = Favs.THEMES, menu = { k, l -> Favs.menu(Favs.THEMES, k, l) }) {
                    org.omarchy.music.Prefs.setText(Themes.PREF, it) }
            }
            // Where things are on the screen, apart from colours and drawing: any layout goes with any look and theme
            val lay = UiLayouts.current
            Line("Layout", "", false, note = lay.explain()) {
                fun of(k: String) = UiLayouts.all().firstOrNull { it.key == k }
                ChoicePill(Favs.sorted(Favs.LAYOUTS, UiLayouts.MENU), lay.key, group = { MenuGroups.layout(it) }, always = listOf(MenuGroups.YOURS), twice = true, describe = { of(it)?.explain().orEmpty() },
                    preview = { k -> of(k)?.let { LayoutPages(it) } }, thumb = { k -> of(k)?.let { LayoutThumb(it) } },
                    later = true, kind = Favs.LAYOUTS, menu = { k, l -> Favs.menu(Favs.LAYOUTS, k, l) }) { UiLayouts.choose(it) }
            }
            // (29 Dec 2026, the owner's: effects go with any look, so they are here and not with the scenes)
            EffectsLines()
            // (30 Dec 2026, the owner's: these are saved with a preset, so they are here; how cards and clips are made stays below)
            ShareStyleLines()
            }
            // (30 Dec 2026, the owner's: from General, and part of a preset)
            SubGroup("Size", ui) { SizeLines() }
            // (8.2) Presets by time of day and the shuffle, moved here, with your playlists of presets and scenes
            SubGroup("Shuffle and custom playlists", ui) { ShufflePlaylistLines(ui) }
            SubGroup("Scenes", ui) { ScenesLines() }
            ColoursLines(ui)
            SubGroup("Now playing's visualizer", ui) { NowPlayingLookLines() }
            SubGroup("Lyrics cards and clips settings", ui) { CardLines() }
            SubGroup("Widgets", ui) { WidgetLines() }
            SubGroup("Menus", ui) { SongMenuLine(); MenuEntriesLines() }
            SubGroup("Creation tools and sharing", ui) { MakerLines(ui) }
}

/** Settings › Personalization › Menus: the song options menu made shorter. */
@Composable
private fun SongMenuLine() {
    // Song options menu: the options you never use left out of it
    run {
        val left = org.omarchy.music.SongMenu.hidden()
        Line("Song options menu", "",
            left.isNotEmpty(), note = org.omarchy.music.MenuOptionsRules.note(left, org.omarchy.music.MenuOptionsRules.order(org.omarchy.music.Prefs.text(org.omarchy.music.MenuOptionsRules.ORDER)))) {
            Pill("Choose…") { Ui.current?.menuEdit = true }
        }
    }
}

/** Personalization transfer: all of Personalization copied from the phone or the PC to the other, with nothing else
 *  synced (PersonalSend). You pick which one is the main one: the other's is replaced by its, and can be undone there. */
@Composable
private fun TransferLine(ui: Ui) {
    val send = org.omarchy.music.PersonalSend
    Line("Personalization transfer", "", true, note = send.busy ?: "") {
        if (send.busy != null && !onPhone) Pill("Cancel", quiet = true) { send.cancel() }
        else Pill("Transfer…") {
            fun go(main: String) { ui.confirm = org.omarchy.music.PersonalSendRules.confirm(main) to { send.start(main) } }
            ui.choices = "Which one is the main one (the one to copy from)?" to listOf("The phone" to { go("phone") }, "The PC" to { go("pc") })
        }
    }
    if (send.canUndo) Row(Modifier.padding(start = 8.dp, bottom = 6.dp)) { Pill("Undo the last transfer", quiet = true) {
        ui.confirm = "Put this $DEVICE's Personalization back as it was before the last transfer? What you changed in it since then goes." to { send.undo() } } }
}

/** Settings › Personalization › Scenes. */
@Composable
private fun ScenesLines() {
    // Scenes from the cover: with the Now playing look, each song's cover picks the effects and the two visualizers too
    // (8.2.1) while Personalization shuffle runs, this stays as you set it and does nothing: it is back when the shuffle is off
    MyPresets.applied
    val shuffling = MyPresets.shuffleOn()
    val scenes = if (shuffling) MyPresets.scenesWanted() else CoverScene.on()
    val sc = CoverScene.now
    Line("Scenes from the cover", "",
        scenes, note = if (shuffling) (if (scenes) "On, but waiting: Personalization shuffle is on and decides what is shown. This comes back when the shuffle is turned off." else "Personalization shuffle is on and decides what is shown.")
            else if (!scenes) "" else if (sc == null) "Play a song with a cover to see one" else "Now: ${sc.name}") {
        Switch(scenes, { if (!MyPresets.wantScenes(it)) CoverScene.set(it); MyPresets.applied++ }, colors = swColors())
    }
    // 8.0, the scene type: scenes by the cover's colour, or by how lively the song is (energy scenes)
    val energy = CoverScene.energyOn()
    Line("Change scene type", "", false, note = if (energy) "Energy scenes: picked by how lively the song is (now: energy ${CoverScene.stepNow()}), drawn in the cover's colours" else "Colour scenes: picked by the cover's colour") {
        ChoicePill(org.omarchy.music.EnergySceneRules.TYPES, if (energy) org.omarchy.music.EnergySceneRules.ENERGY else org.omarchy.music.EnergySceneRules.COLOUR) { CoverScene.setType(it) }
    }
    // Sub-colours: the scene's backdrop through the cover's sub-colours, or its main colour alone
    val subs = CoverScene.subsOn()
    Line("Sub-colours in scenes", "",
        subs, note = if (!subs) "Main colour only" else "") {
        Switch(subs, { CoverScene.setSubs(it) }, colors = swColors())
    }
    // Preview: every scene to look at, and what may come up (⋯ on one: out of the rotation, edit, favourite). Custom: one of your own
    if (!leftOutHere("Scenes from the cover")) {
        val rows = SceneBook.rows()
        val section = remember(rows) { rows.associate { it.key to it.section } }
        val colour = remember(rows) { rows.associate { it.key to it.colour } }
        val nowKey = sc?.let { s -> rows.firstOrNull { r -> !r.key.startsWith("fav:") && org.omarchy.music.SceneBookRules.sceneOf(r.key, SceneBook.mine())?.first == s }?.key }.orEmpty()
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ChoicePill(rows.map { it.key to it.label }, nowKey, title = "Preview", group = { section[it] ?: org.omarchy.music.SceneBookRules.DEFAULT }, subgroup = { colour[it].orEmpty() },
                describe = { SceneBook.describe(it) }, preview = { ScenePreviewOf(it) }, menu = { k, _ -> SceneBook.menu(k) }, editor = { k, done -> SceneEditInline(k, done) }, starGroup = false,
                // (8.2) Not favourites after Favourites (the ones out of the rotation aren't in it), and Custom scenes and Copied from other sources always there
                favSection = org.omarchy.music.SceneBookRules.FAVS, notFavSkip = setOf(org.omarchy.music.SceneBookRules.FAVS, org.omarchy.music.SceneBookRules.OFF),
                always = listOf(org.omarchy.music.SceneBookRules.CUSTOM, org.omarchy.music.SceneBookRules.COPIED),
                several = listOf<Pair<String, (List<String>) -> Unit>>("★ Favourite" to { SceneBook.favMany(it, true) }, "☆ Unfavourite" to { SceneBook.favMany(it, false) },
                    "Take out of the rotation" to { SceneBook.outMany(it, true) }, "Put back in the rotation" to { SceneBook.outMany(it, false) },
                    "Add to a playlist…" to { keys: List<String> -> LookLists.ask(keys.map { org.omarchy.music.LookListRules.scene(it) }.distinct()) })) { k ->
                // (a tap shows its picture; with Scenes from the cover on and a song playing, it is put on the whole app too, until the next album)
                // (8.2.1: a ready-made one you edited: your edited one is what goes on; its row's picture still shows the original)
                org.omarchy.music.SceneBookRules.sceneUsed(k, SceneBook.mine())?.first?.let { CoverScene.tryOn(it) }
            }
            ChoicePill(SceneBook.slotOptions(energy), "", title = "Custom", swatch = { SceneBook.colourSwatch(it) }) { k ->
                k.toIntOrNull()?.let { SceneBook.choosing = it }   // (then: which of that colour's scenes to start from)
            }
        }
    }
}

/** Settings › Personalization › Presets, look, theme, layout and effects: the looks' own effects, or any of them with any look or theme. */
@Composable
private fun EffectsLines() {
    var own by remember { mutableStateOf(LookFx.ownOn()) }
    var picked by remember { mutableStateOf(LookFx.picked()) }
    Line("Look's own effects", "", own) {
        Switch(own, { CoverScene.letGo(); own = it; LookFx.setOwn(it) }, colors = swColors())
    }
    if (!own) Line("Effects", if (picked.isEmpty()) "None picked" else "${picked.size} picked", false) {
        ChoicePill(Favs.sorted(Favs.EFFECTS, LookFx.MENU), "", group = { MenuGroups.effect(it) }, describe = { LookFx.describe(it) }, preview = { FxPages(it, with = picked) }, chosen = LookFx.keys(picked),
            kind = Favs.EFFECTS, menu = { k, l -> Favs.menu(Favs.EFFECTS, k, l) }) {
            CoverScene.letGo(); LookFx.toggle(it); picked = LookFx.picked(); fxTick++
        }
    }
}

/** Bumped when the effects picked change, for Colours to list them again. */
private var fxTick by mutableStateOf(0)

/** Settings › Personalization › Colours: Vibrancy, and every colour you can change, in one place, without making anything again: each
 *  visualizer in use (Now playing's, its bottom one with Dual, the Visualizer tab's), every visualizer at once, and each
 *  effect you have on. A visualizer's colour here goes over the one it was made with, which stays its default (As it
 *  comes puts that back). */
@Composable
private fun ColoursLines(ui: Ui) = SubGroup("Colours", ui) {
    fxTick; MyPresets.applied
    InfoRow("How these colours work", listOf(
        if (CoverScene.now != null) "Scenes from the cover is on: the effects and visualizers take the cover's colour. Setting a colour here turns it off." else "",
        "Each visualizer in use has its own colour here, and Every visualizer sets them all at once. A visualizer's colour here goes over the one it was made with; As it comes puts that back.",
        if (LookFx.ownOn()) "Effects: each look's own effects keep the look's colours. Switch Look's own effects off (in Presets, look, theme, layout and effects) to pick effects of your own and colour each one here."
        else "Effects: the effects you have on each get their own colour here. Default is the colour an effect comes in (white for many, black for the vignette). Look's colour is the one the visualizers use; with the Simple look and Now playing it is the album cover's, and changes with each song. With none on, pick some under Effects (in Presets, look, theme, layout and effects) first.").filter { it.isNotEmpty() }.joinToString("\n\n"))
    // Vibrancy: the app's own colours stronger, from as they are to as strong as they go
    run {
        val pct = org.omarchy.music.VibrancyRules.percent(Vibrancy.amount)
        Line("Vibrancy", "", pct != 0) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(pct.toFloat(), { Vibrancy.set(Math.round(it / 5f) * 5f / 100f) }, valueRange = 0f..100f, steps = 19,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("$pct%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (pct != 0) Pill("0%", quiet = true) { Vibrancy.set(0f) }
        }
    }
    var all by remember { mutableStateOf(org.omarchy.music.Prefs.text(Vis.COLOR)) }
    val accent = C.accent
    Line("Every visualizer", "", false) {
        // Each colour shown first on the visualizer in use (tap once to see it, again to pick it), as the other menus
        val shown = Vis.onNow().middle.takeIf { it != "slim" && it != "off" } ?: Vis.style()
        ChoicePill(Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), all.ifEmpty { Vis.color() }, group = { MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { visSwatch(it, accent) },
            preview = { if (Around.isAround(shown)) AroundPreview(shown, it) else VisColourPages(shown, it) },
            kind = Favs.VIS_COLOURS, menu = { k, l -> Favs.menu(Favs.VIS_COLOURS, k, l) }) { CoverScene.letGo(); org.omarchy.music.Prefs.setText(Vis.COLOR, it); all = it }
    }
    // Each visualizer in use, once (one may be in two places)
    fun name(k: String) = NP_VIS_STYLES.firstOrNull { it.first == k }?.second ?: k
    val rows = LinkedHashMap<String, Pair<String, String>>()   // its key -> (where it is, the colour it was made with)
    val now = Vis.nowStyle()
    if (now != "slim" && now != "off" && !(Around.on() && now in Vis.CENTRED && !Vis.dual(now))) {
        val mine = MyVis.style(now)
        if (Vis.dual(now)) {
            rows[now] = "Now playing's middle visualizer: ${name(now)}" to mine?.color.orEmpty()
            rows["$now#bottom"] = "Now playing's bottom visualizer: ${name(now)}" to (mine?.color2?.ifEmpty { mine.color }).orEmpty()
        } else rows[now] = "Now playing's visualizer: ${name(now)}" to mine?.color.orEmpty()
    }
    if (Vis.nowDual() && !Vis.dual(now)) Vis.nowBottom().takeIf { it != "slim" && it != "off" && it !in rows }?.let { b ->
        rows[b] = "Now playing's bottom visualizer: ${name(b)}" to MyVis.style(b)?.color.orEmpty() }
    Vis.style().takeIf { it !in rows }?.let { v -> rows[v] = "The Visualizer tab: ${name(v)}" to MyVis.style(v)?.color.orEmpty() }
    Around.style().takeIf { it.isNotEmpty() }?.let { a -> rows[a] = "Around the cover: ${Around.name(a)}" to "" }
    for ((key, r) in rows) androidx.compose.runtime.key(key) { VisColourLine(r.first, key, r.second) }
    // The effects you have on, each its own colour
    val picked = LookFx.picked()
    if (LookFx.ownOn()) Unit
    else if (LookFx.keys(picked).any { it != "stars" }) FxColors(picked) { p ->
        CoverScene.letGo(); org.omarchy.music.Prefs.setText(LookFx.PICK, p.joinToString(";")); fxTick++; org.omarchy.music.Music.applyLook()
    }
}

/** One visualizer's colour in Colours: As it comes (the colour it was made with, else every visualizer's), or any colour. */
@Composable
private fun VisColourLine(title: String, key: String, made: String) {
    var set by remember(key) { mutableStateOf(Vis.colorSet(key)) }
    val accent = C.accent
    val comes = "As it comes (" + (VIS_COLORS.firstOrNull { it.first == made }?.second ?: "every visualizer's colour") + ")"
    Line(title, "", false, infoKey = "A visualizer's own colour") {
        // Each colour shown first on this visualizer (tap once to see it, again to pick it); As it comes in its own colour
        val style = key.substringBefore('#')
        ChoicePill(listOf("" to comes) + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), set, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, accent) },
            preview = { k -> val c = k.ifEmpty { made.ifEmpty { Vis.color() } }
                if (Around.isAround(style)) AroundPreview(style, c) else VisColourPages(style, c) }, kind = Favs.VIS_COLOURS) {
            CoverScene.letGo(); Vis.setColorFor(key, it); set = it }
    }
}

/** (9.1.12, the owner's: "it will ask you if you want it to be the see-through window or if you want it to be solid, for PC
 *  specifically") A look picked in the menu: the Simplistic one asks which window first, where it can be see-through
 *  (Windows and macOS). Cancel leaves the look you had. */
internal fun pickLook(ui: Ui, k: String) {
    if (k != Looks.SIMPLISTIC || !Simplistic.canSeeThrough) { Music.chooseLook(k); return }
    ui.choices = "Simple: which window?" to listOf(
        "See-through window (your desktop shows faintly behind the app)" to { Simplistic.choose(see = true) },
        "Solid window (only the blurred cover behind the app)" to { Simplistic.choose(see = false) })
}

/** A look's description for its menu (the Now playing look's own, and yours). */
private fun lookDesc(k: String): String = Looks.describe(k).ifEmpty {
    if (k == Looks.NOW_PLAYING) "Every screen takes the colours of the cover of the song that's playing" else "" }

/** Settings › Look for Now playing: its background, and the visualizer behind it. */
/** Settings › Personalization › Size: how big things are on this device (each keeps its own; a preset of yours holds them
 *  for the phone and for the PC apart). */
@Composable
private fun SizeLines() {
    MyPresets.applied
    // Size of everything: text and all the rest bigger or smaller together
    val sizeKept = org.omarchy.music.UiSizeRules.percent(org.omarchy.music.Prefs.text(org.omarchy.music.UiSizeRules.PREF)).toString()
    Line("Size of everything", "", sizeKept != "100") {
        ChoicePill(org.omarchy.music.UiSizeRules.OPTIONS, sizeKept) { org.omarchy.music.Prefs.setText(org.omarchy.music.UiSizeRules.PREF, it); uiSizeChanged() }
    }
    // Size of Now playing: that screen alone (its cover, words and buttons) smaller or bigger; this $DEVICE's own
    val npKept = org.omarchy.music.NowSizeRules.percent(org.omarchy.music.Prefs.text(org.omarchy.music.NowSizeRules.PREF)).toString()
    // Off once the album cover's or the visualizer's slider (below) is moved: they size those parts themselves
    val npOn = org.omarchy.music.NowSizeRules.overallOn((npVisSize() * 100).roundToInt(), (npCoverSize() * 100).roundToInt())
    Line("Size of Now playing", if (npOn) ""
        else "Off: the album cover's or the visualizer's size is set below instead (kept at $npKept%)", npOn && npKept != "100") {
        if (npOn) ChoicePill(org.omarchy.music.NowSizeRules.OPTIONS, npKept) { org.omarchy.music.Prefs.setText(org.omarchy.music.NowSizeRules.PREF, it) }
        else Text("Off", style = T.sub.copy(color = C.muted))
    }
    NowPartSizes()
}

/** Settings › Personalization › Size, under Size of Now playing: two sliders, Now playing's visualizer size and the album cover's size,
 *  each on its own (on top of Size of Now playing); this device's own, like the other sizes. */
@Composable
private fun NowPartSizes() {
    val R = org.omarchy.music.NowSizeRules
    val P = org.omarchy.music.Prefs
    val vis = R.visPercent(P.num(R.VIS_PREF, 100f))
    val cover = R.coverPercent(P.num(R.COVER_PREF, 100f))
    @Composable
    fun slider(value: Int, min: Int, max: Int, pref: String) = Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Slider(value.toFloat(), { P.setNum(pref, (Math.round(it / R.STEP) * R.STEP).toFloat()) }, valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min) / R.STEP - 1,
            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
            modifier = Modifier.weight(1f))
        Text("$value%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
        if (value != 100) Pill("100%", quiet = true) { P.setNum(pref, 100f) }
    }
    Line("Now playing visualizer size", "", vis != 100) {}
    slider(vis, R.VIS_MIN, R.VIS_MAX, R.VIS_PREF)
    Line("Album cover size", "", cover != 100) {}
    slider(cover, R.COVER_MIN, R.COVER_MAX, R.COVER_PREF)
}

/** Settings › Personalization › Widgets: the Visualizer widget's visualizer and colour, and every widget in the app's
 *  look (the phone's home screen widgets and the PC's desktop ones alike). See [WidgetLook]. */
@Composable
private fun WidgetLines() {
    var vis by remember { mutableStateOf(org.omarchy.music.Prefs.text(WidgetLook.VIS)) }
    var colour by remember { mutableStateOf(org.omarchy.music.Prefs.text(WidgetLook.VIS_COLOR)) }
    var look by remember { mutableStateOf(WidgetLook.copyLook()) }
    // (what it does is behind its ⓘ; the row says which look is being copied)
    Line("Widgets in the app's look", "", look, note = if (look) WidgetLook.copying() else "") {
        Switch(look, { look = it; org.omarchy.music.Prefs.set(WidgetLook.LOOK, it) }, colors = swColors())
    }
    if (onPhone) return   // (the Visualizer widget is the PC's: the phone has none)
    Line("Visualizer widget", "", false) {
        val group: (String) -> String = { k -> if (k == org.omarchy.music.WidgetVisRules.TAB) "Basics" else MenuGroups.vis(k) }
        ChoicePill(WidgetLook.VIS_CHOICES.take(2) + Favs.sorted(Favs.VIS, WidgetLook.VIS_CHOICES.drop(2)), vis, group = group, preview = { k -> if (k.isNotEmpty() && k != org.omarchy.music.WidgetVisRules.TAB) VisPages(k) }, favKind = Favs.VIS) {
            vis = it; org.omarchy.music.Prefs.setText(WidgetLook.VIS, it)
        }
    }
    Line("Visualizer widget's colour", "", false) {
        val accent = C.accent
        ChoicePill(WidgetLook.COLOR_CHOICES.take(1) + Favs.sorted(Favs.VIS_COLOURS, WidgetLook.COLOR_CHOICES.drop(1)), colour, group = { k -> if (k.isEmpty()) "Basics" else MenuGroups.visColour(k) }, subgroup = { MenuGroups.visColourFold(it) },
            swatch = { k -> if (k.isEmpty()) null else visSwatch(k, accent) },
            preview = { k -> if (k.isNotEmpty()) VisColourPages(vis.takeIf { it.isNotEmpty() && it != org.omarchy.music.WidgetVisRules.TAB } ?: WidgetLook.pick().main, k) }, favKind = Favs.VIS_COLOURS) {
            colour = it; org.omarchy.music.Prefs.setText(WidgetLook.VIS_COLOR, it)
        }
    }
}

/** One of Now playing's visualizers picked: Scenes from the cover, which brings its own, is turned off first (then the
 *  whole page is drawn anew, as the other rows here showed the scene's). [style]: the one picked (null: Dual's switch). */
private fun pickNowVis(style: String?, put: () -> Unit) {
    val let = if (style != null) CoverScene.letGoFor(style) else CoverScene.letGoFor("ring") || CoverScene.letGoFor("slim")
    put(); if (let) MyPresets.applied++
}

@Composable
private fun NowPlayingLookLines() {
    // Dual: a style in the middle and one along the bottom at once. With it on,
    // its two pickers take the place of Now playing visualizer's one
    var dual by remember { mutableStateOf(Vis.nowDual()) }
    var around by remember { mutableStateOf(Around.style()) }
    // Around the cover: thirty visualizers made to go round the cover, never over it; on, no middle one is drawn
    // (With Dual on, In the middle offers these too, so the switch is only here without it)
    if (!dual) Line("Around the cover", "", around.isNotEmpty()) {
        Switch(around.isNotEmpty(), { on -> val k = if (on) AROUND_STYLES.first().first else ""; pickNowVis("ring") { Around.set(k); around = k } }, colors = swColors())
    }
    if (!dual && around.isNotEmpty()) Line("Round the cover", "", false) {
        AroundPicker(around) { pickNowVis("ring") { around = it } }
    }
    if (!dual) Line("Now playing visualizer", "", false) {
        var now by remember { mutableStateOf(Vis.nowStyle()) }
        ChoicePill(Favs.sorted(Favs.VIS, NP_VIS_STYLES), now, group = { MenuGroups.vis(it) }, preview = { VisPages(it) },
            kind = Favs.VIS) { pickNowVis(it) { org.omarchy.music.Prefs.setText(Vis.NOW, it); now = it } }
    }
    Line("Dual visualizer", if (around.isNotEmpty()) "With Around the cover on, only the bottom one is drawn" else "", dual) {
        Switch(dual, { pickNowVis(null) { dual = it; Vis.setNowDual(it) } }, colors = swColors())
    }
    // Dual's middle: one over the cover, or one that goes round it and never over it (Around the cover's, yours too)
    if (dual) Line("In the middle", "", false) {
        var mid by remember { mutableStateOf(around.ifEmpty { Vis.nowStyle() }) }
        ChoicePill(Favs.sorted(Favs.VIS, Vis.MIDDLE_STYLES + AROUND_ALL), mid, group = { if (Around.isAround(it)) "Around the cover" else MenuGroups.vis(it) },
            preview = { k -> if (Around.isAround(k)) AroundPreview(k) else VisPages(k) },
            favKind = Favs.VIS) { k ->
            pickNowVis("ring") {
                if (Around.isAround(k)) { Around.set(k); around = k }
                else { org.omarchy.music.Prefs.setText(Vis.NOW, k); Around.set(""); around = "" }
                mid = k
            }
        }
    }
    if (dual) Line("Along the bottom", "", false) {
        var bottom by remember { mutableStateOf(Vis.nowBottom()) }
        ChoicePill(Favs.sorted(Favs.VIS, Vis.BOTTOM_STYLES), bottom, group = { MenuGroups.vis(it) }, preview = { NowVisPreview(it) }, favKind = Favs.VIS) { pickNowVis("slim") { org.omarchy.music.Prefs.setText(Vis.NOW_BOTTOM, it); bottom = it } }
    }
    // How strongly it shows (was on Now playing's visualizer button, which opens the Visualizer tab now): 10% … 100%
    run {
        val pct = Math.round(Vis.nowStrength() * 100)
        Line("Visualizer strength", "", pct != 50) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(pct.toFloat(), { org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, Math.round(it / 5f) * 5f / 100f) }, valueRange = 10f..100f, steps = 17,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("$pct%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (pct != 50) Pill("50%", quiet = true) { org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, 0.5f) }
        }
    }
    // (30 Dec 2026, the owner's: with the visualizers they are about)
    PresetVisKeepLines()
}

/** Settings › Personalization › Simplistic mode (9.1): its switch, and on the PC the see-through window. */
@Composable
private fun SimplisticLines() {
    Line("Turn on Simplistic mode", "", Simplistic.on, note = if (Simplistic.on) "On: your look, effects, scenes and visualizers are kept and come back when you turn it off" else "") {
        Switch(Simplistic.on, { Simplistic.set(it) }, colors = swColors())
    }
    SeeThroughLines(mode = true)
}

/** The PC's see-through window (Windows and macOS), for the mode or for the Simple look: its switch, and how much. */
@Composable
private fun SeeThroughLines(mode: Boolean) {
    if (!Simplistic.canSeeThrough) return
    val see = Simplistic.sees(mode)
    Line("See-through window", "", see) { Switch(see, { Simplistic.setSees(mode, it) }, colors = swColors()) }
    if (see) {
        val R = org.omarchy.music.SimplisticRules
        var at by remember { mutableStateOf(Simplistic.seeAmount) }
        Line("How see-through", "", false) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(at, { at = Math.round(it / 5f) * 5f; Simplistic.setSeeAmount(at) }, valueRange = R.SEE_LEAST..R.SEE_MOST, steps = 14,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("${at.toInt()}%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (at != R.SEE_FIRST) Pill("${R.SEE_FIRST.toInt()}%", quiet = true) { at = R.SEE_FIRST; Simplistic.setSeeAmount(at) }
        }
    }
}

/** Settings › Personalization › Presets, look, theme, layout and effects: the styles of what you share, which a preset keeps. */
@Composable
private fun ShareStyleLines() {
    // Wrapped's look and the lyrics card's style, here too (they stay in Wrapped and the Lyrics card), so a preset keeps them
    Line("Wrapped style", "", false) {
        ChoicePill(Favs.sorted(Favs.WRAPPED, WS.STYLES), Music.wrappedStyle, group = { MenuGroups.wrapped(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, kind = Favs.WRAPPED, menu = { k, l -> Favs.menu(Favs.WRAPPED, k, l) },
            preview = { k -> WrapPages(k) }) { Music.chooseWrappedStyle(it) }
    }
    Line("Lyrics card style", "", false) {
        var card by remember { mutableStateOf(LyricsCards.picked()) }
        ChoicePill(Favs.sorted(Favs.CARDS, LyricsCards.menu()), card, group = { MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, describe = { LyricsCards.describe(it) },
            preview = { k -> PresetCard(k) },
            kind = Favs.CARDS, menu = { k, l -> Favs.menu(Favs.CARDS, k, l) }) { LyricsCards.pick(it); card = it }
    }
    // Song clips (a song's Options › Share a clip with sound; the Lyrics card's With the song's sound)
    val CR = org.omarchy.music.ClipRules; val P = org.omarchy.music.Prefs
    Line("Song clip style", "", false) {
        var clip by remember { mutableStateOf(P.text(CR.STYLE)) }
        ChoicePill(listOf("" to "Same as the lyrics card") + Favs.sorted(Favs.CARDS, LyricsCards.menu()), clip, group = { if (it.isEmpty()) "Basics" else MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS),
            describe = { if (it.isEmpty()) "Whatever style the lyrics card has" else LyricsCards.describe(it) }, twice = true, preview = { k -> PresetCard(k.ifEmpty { LyricsCards.picked() }) }, favKind = Favs.CARDS) { P.setText(CR.STYLE, it); clip = it }
    }
}

/** Settings › Personalization › Lyrics cards and clips settings: how long a clip is, and what cards carry. */
@Composable
private fun CardLines() {
    val CR = org.omarchy.music.ClipRules; val P = org.omarchy.music.Prefs
    Line("Song clip length", "", false) {
        var len by remember { mutableStateOf(SongClips.length()) }
        ChoicePill(CR.LENGTHS.map { it.toString() to CR.lengthName(it) }, len.toString()) { len = it.toInt(); P.setNum(CR.LENGTH, len.toFloat()) }
    }
    var cardSound by remember { mutableStateOf(P.on(CR.CARD_SOUND)) }
    Line("Lyrics cards with sound", "", cardSound) {
        Switch(cardSound, { cardSound = it; P.set(CR.CARD_SOUND, it) }, colors = swColors())
    }
    var cardPlays by remember { mutableStateOf(P.on(CR.CARD_PLAYS, true)) }
    Line("Plays on cards", "", cardPlays) {
        Switch(cardPlays, { cardPlays = it; P.set(CR.CARD_PLAYS, it) }, colors = swColors())
    }
}

/** General › This phone › Smoothest screen: only on a phone whose screen can show more than 60 pictures a second. */
@Composable
internal fun SmoothScreenLine() {
    val hz = org.omarchy.music.ScreenRate.maxHz()
    val smooth = org.omarchy.music.Prefs.on(org.omarchy.music.ScreenRate.PREF)
    if (onPhone && hz > 60) Line("Smoothest screen ($hz Hz)", "", smooth, infoKey = "Smoothest screen") {
        Switch(smooth, { org.omarchy.music.Prefs.set(org.omarchy.music.ScreenRate.PREF, it); org.omarchy.music.ScreenRate.apply(); Music.resumed++ }, colors = swColors())
    }
}

/** Settings › Personalization › Now playing's visualizer: what presets leave as you set it. */
@Composable
private fun PresetVisKeepLines() {
    // Presets and your visualizers: a preset (picked, shuffled, by the time of day, or a scene from the cover) leaves
    // Now playing's middle one, its bottom one, or both as you set them
    val VR = org.omarchy.music.PresetVisRules
    var keepM by remember { mutableStateOf(org.omarchy.music.Prefs.on(VR.KEEP_MIDDLE)) }
    var keepB by remember { mutableStateOf(org.omarchy.music.Prefs.on(VR.KEEP_BOTTOM)) }
    Line("Presets leave my middle visualizer", "", keepM,
        note = if (keepM && keepB) "Presets change no visualizer: just the look, theme, effects and the rest" else "") {
        Switch(keepM, { keepM = it; org.omarchy.music.Prefs.set(VR.KEEP_MIDDLE, it); MyPresets.applied++ }, colors = swColors())
    }
    Line("Presets leave my bottom visualizer", "", keepB) {
        Switch(keepB, { keepB = it; org.omarchy.music.Prefs.set(VR.KEEP_BOTTOM, it); MyPresets.applied++ }, colors = swColors())
    }
}

/** Settings › Personalization: the presets menu and Save. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetLines(ui: Ui) {
    val presets = MyPresets.all()
    val editing = MyPresets.editing?.let { MyPresets.of(it) }
    Line("Personalization presets", "", false,
        note = if (presets.isEmpty()) "None yet: set the tab up the way you like it, then Save" else "") {
        if (presets.isNotEmpty()) {
            // The one that matches what's picked now, if one does
            val current = MyPresets.current(presets)?.key.orEmpty()
            val opts = Favs.sorted(Favs.PRESETS, presets.map { it.key to MyPresets.label(it) })
            ChoicePill(if (current.isEmpty()) listOf("" to "Pick one") + opts else opts, current, group = { MenuGroups.preset(it) },
                always = listOf(MenuGroups.SCENE_PRESETS, MenuGroups.COPIED, MenuGroups.YOURS),
                several = listOf<Pair<String, (List<String>) -> Unit>>("Add to a playlist…" to { keys: List<String> -> LookLists.ask(keys.filter { it.isNotEmpty() }.map { org.omarchy.music.LookListRules.preset(it) }) }),
                describe = { MyPresets.describe(it) }, twice = true, preview = { k -> if (k.isNotEmpty()) PresetPreview(k) },
                kind = Favs.PRESETS, menu = { k, l -> if (k.isEmpty()) emptyList() else Favs.menu(Favs.PRESETS, k, l) }) { if (it.isNotEmpty()) MyPresets.apply(it) }
        }
    }
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (editing != null) {
            Pill("Save changes to “${editing.name}”") {
                ui.askName = Triple("Name this preset", editing.name) { n: String ->
                    MyPresets.save(n, editing.key); MyPresets.editing = null; Music.toast("Saved “${n.trim()}”") }
            }
            Pill("Save as new") {
                ui.askName = Triple("Name this preset", editing.name + " 2") { n: String ->
                    MyPresets.save(n); MyPresets.editing = null; Music.toast("Saved “${n.trim()}”") }
            }
            Pill("Cancel", quiet = true) { MyPresets.editing = null }
        } else {
            Pill("Save as a preset") {
                ui.askName = Triple("Name this preset", "My preset ${MyPresets.mine().size + 1}") { n: String ->
                    MyPresets.save(n); Music.toast("Saved “${n.trim()}”: it's in Personalization presets") }
            }
            // Save edits to one of yours: what's on now saved over it, its name kept, without opening it with Edit first
            // (which put it back on as it was). The one put on last comes first.
            val mineNow = MyPresets.mine()
            if (mineNow.isNotEmpty()) Box {
                var open by remember { mutableStateOf(false) }
                Pill("Save edits to…", quiet = true) { open = true }
                androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                    val last = MyPresets.lastApplied
                    mineNow.sortedBy { if (it.key == last) 0 else 1 }.forEach { p ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(p.name + if (p.key == last) " (put on last)" else "", style = T.body) },
                            onClick = {
                                open = false
                                ui.confirm = "Save what's on now over “${p.name}”? Its look, theme, layout, effects, visualizers, all their colours, Vibrancy, and Wrapped, lyrics card and clip styles become what you have on now; its name stays." to {
                                    MyPresets.save(p.name, p.key); MyPresets.applied++; Music.toast("Saved your edits to “${p.name}”") }
                            })
                    }
                }
            }
        }
    }
    InfoRow("What a preset holds", (if (editing != null) "Editing “${editing.name}”: change anything on this tab, then Save changes.\n\n" else "") +
        "Saved now, a preset holds: " + runCatching { MyPresets.holds(MyPresets.now("")) }.getOrDefault(""))
}
