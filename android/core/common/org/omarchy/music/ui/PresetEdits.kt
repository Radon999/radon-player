package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.PresetEditRules
import org.omarchy.music.PresetEditRules.Edit

/** The choices hidden from Personalization's menus ([PresetEditRules]): a menu's kind is its favourites' kind. */
object Hidden {
    /** Goes up when something is hidden or shown again, so the menus draw again. */
    var version by mutableStateOf(0)
        private set
    /** The menus that can hide choices. */
    val KINDS: Set<String> get() = setOf(Favs.LOOKS, Favs.THEMES, Favs.LAYOUTS, Favs.EFFECTS, Favs.VIS, Favs.VIS_COLOURS, Favs.WRAPPED, Favs.PRESETS, Favs.CARDS)
    fun of(kind: String): Set<String> = PresetEditRules.hidden(Prefs.text(PresetEditRules.HIDDEN + kind))
    /** How many of keys were hidden (the ones in use are not). */
    fun hide(kind: String, keys: Collection<String>, inUse: Set<String>): Int {
        val before = of(kind); val now = PresetEditRules.hide(before, keys, inUse)
        Prefs.setText(PresetEditRules.HIDDEN + kind, PresetEditRules.hiddenText(now)); version++
        return now.size - before.size
    }
    fun show(kind: String, key: String) { Prefs.setText(PresetEditRules.HIDDEN + kind, PresetEditRules.hiddenText(of(kind) - key)); version++ }
    fun showAll(kind: String) { Prefs.setText(PresetEditRules.HIDDEN + kind, ""); version++ }
}

/** 8.0: any ready-made choice edited (a look, theme, layout, visualizer, colour, Wrapped style or lyrics card). Edit opens
 *  its maker with everything the ready-made one has; saved, your edit is a copy of yours that takes its place: the
 *  ready-made one leaves its menus (it is under Hidden at the list's end), yours has its name, and a preset that names the
 *  ready-made one puts yours on. Delete yours and the ready-made one is back. Kept as "kind|ready-made key|your key" a line. */
object Replaced {
    const val PREF = "default_edits"
    /** The ready-made one a maker was opened to edit (null: a new one, or one of yours). */
    var from: String? = null
    private fun lines() = Prefs.text(PREF).lines().mapNotNull { l -> l.split("|").takeIf { it.size == 3 } }
    private fun write(l: List<List<String>>) = Prefs.setText(PREF, l.joinToString("\n") { it.joinToString("|") })
    /** Yours in its place, or the key itself. */
    fun of(kind: String, key: String): String = if (key.isEmpty()) key else lines().lastOrNull { it[0] == kind && it[1] == key }?.get(2) ?: key
    /** The kinds whose ready-made choices open in a maker. */
    val KINDS: Set<String> get() = setOf(Favs.LOOKS, Favs.LAYOUTS, Favs.THEMES, Favs.VIS, Favs.VIS_COLOURS, Favs.WRAPPED, Favs.CARDS)
    /** Whether Edit makes sense for this ready-made choice (not "Look's colour", "Off" and the like, which are no one thing). */
    fun canEdit(kind: String, key: String): Boolean = kind in KINDS && key.isNotEmpty() && !key.startsWith("my") && !key.startsWith("mine-") && when (kind) {
        Favs.LOOKS -> key != Looks.NOW_PLAYING && key != Looks.SIMPLISTIC
        Favs.VIS -> key != "off" && key != "slim"
        Favs.VIS_COLOURS -> key != "auto" && key != "cover"
        Favs.WRAPPED -> MyWraps.style(key) != null
        Favs.CARDS -> key != LyricsCards.SIMPLE && LyricsCards.of(key) != null
        else -> true
    }
    /** Edit on a ready-made one: its maker, started from it. */
    fun edit(kind: String, key: String) {
        val ui = Ui.current ?: return
        from = key; ui.makerEdit = null
        if (kind == Favs.CARDS) ui.lyricsCard = null
        ui.sheet = when (kind) { Favs.LOOKS -> "lookmaker"; Favs.LAYOUTS -> "layoutmaker"; Favs.THEMES -> "thememaker"; Favs.WRAPPED -> "wrapmaker"; Favs.CARDS -> "cardmaker"
            Favs.VIS_COLOURS -> if (ColourLibrary.isPlain(key)) "colourmaker" else "vismaker"; else -> "vismaker" }
    }
    /** In a maker, once: what it starts from. Forgotten when the maker closes without a save. */
    @Composable
    fun Start(use: (String) -> Unit) {
        val k = remember { from }
        androidx.compose.runtime.LaunchedEffect(Unit) { if (k != null) use(k) }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { from = null } }
    }
    /** A maker's Save: the one just kept takes the ready-made one's place. */
    fun done(kind: String, mine: String) {
        val built = from ?: return
        from = null
        write(lines().filter { !(it[0] == kind && it[1] == built) } + listOf(listOf(kind, built, mine)))
        if (kind in Hidden.KINDS) Hidden.hide(kind, listOf(built), emptySet())
        Music.toast("Your edit takes its place in the lists. Delete yours to have the ready-made one back")
    }
    /** One of yours deleted: the ready-made one it stood in for is back. */
    fun forget(mine: String) {
        val gone = lines().filter { it[2] == mine }
        if (gone.isEmpty()) return
        write(lines().filter { it[2] != mine })
        gone.forEach { if (it[0] in Hidden.KINDS) Hidden.show(it[0], it[1]) }
    }
}

/** The ready-made presets' edits ([PresetEditRules]): their effects and visualizers as you changed them. */
object PresetEdits {
    var version by mutableStateOf(0)
        private set
    private var readFrom: String? = null
    private var read: Map<String, Edit> = emptyMap()
    fun all(): Map<String, Edit> {
        val text = Prefs.text(PresetEditRules.PREF)
        if (text != readFrom) { read = PresetEditRules.decode(text); readFrom = text }
        return read
    }
    fun of(key: String): Edit? = all()[key]
    fun count(): Int = all().size
    fun set(edits: List<Edit>) {
        val m = all().toMutableMap()
        edits.forEach { if (it.empty) m.remove(it.key) else m[it.key] = it }
        Prefs.setText(PresetEditRules.PREF, PresetEditRules.write(m)); version++; MyPresets.applied++
    }
    /** Back as they came: these, or all of them. */
    fun reset(keys: Collection<String>? = null) {
        val m = if (keys == null) emptyMap() else all() - keys.toSet()
        Prefs.setText(PresetEditRules.PREF, PresetEditRules.write(m)); version++; MyPresets.applied++
    }
}

/** Edit a ready-made preset, or several at once (picked in the Presets menu): effects off or added, and Now playing's
 *  middle and bottom visualizers kept, changed or taken away. The look, theme, layout and the rest stay as they came. */
@Composable
fun PresetEditDialog(ui: Ui, keys: List<String>) {
    val presets = remember(keys) { keys.mapNotNull { MyPresets.raw(it) } }
    if (presets.isEmpty()) { ui.presetEdit = null; return }
    val one = presets.singleOrNull()
    val was = one?.let { PresetEdits.of(it.key) }
    // every effect the picked presets came with, each once
    val came = remember(keys) { presets.flatMap { p -> p.fx.split(';').map { LookFx.keyOf(it.trim()) }.filter { it.isNotEmpty() } }.distinct() }
    var off by remember(keys) { mutableStateOf(was?.fxOff ?: emptySet()) }
    var add by remember(keys) { mutableStateOf(was?.fxAdd ?: emptySet()) }
    var middle by remember(keys) { mutableStateOf(was?.middle ?: "") }
    var bottom by remember(keys) { mutableStateOf(was?.bottom ?: "") }
    // 8.0, colours: the visualizers' (any colour or blend), and each effect's own (one preset at a time)
    var color by remember(keys) { mutableStateOf(was?.color ?: "") }
    var tints by remember(keys) { mutableStateOf(was?.tints ?: emptyMap()) }
    val acc = C.accent
    val names = LookFx.MENU.toMap()
    val asIs = if (one != null) "As it came" else "Leave each as it is"
    AlertDialog(onDismissRequest = { ui.presetEdit = null }, containerColor = C.light,
        title = { Text(if (one != null) "Edit “${one.name}”" else "Edit ${presets.size} presets", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text((if (one == null) presets.take(4).joinToString(", ") { it.name } + (if (presets.size > 4) " and ${presets.size - 4} more. " else ". ") else "") +
                    "The look, theme, layout and the rest stay as they came; its effects, Now playing's two visualizers and their colours are yours to change. " +
                    (if (one != null) "The picture at the bottom shows it as you change it." else "Put a preset on again to see it."), style = T.sub)
                Text("EFFECTS IT CAME WITH: TAP ONE TO TAKE IT OFF", style = T.section)
                if (came.isEmpty()) Text("None", style = T.sub)
                else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    came.forEach { k -> Chip(if (k in off) "✕ ${names[k] ?: k}" else (names[k] ?: k), k !in off) { off = if (k in off) off - k else off + k } }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add effects", style = T.body, modifier = Modifier.weight(1f))
                    ChoicePill(Favs.sorted(Favs.EFFECTS, LookFx.MENU.filter { it.first !in came }), "", chosen = add, group = { MenuGroups.effect(it) },
                        describe = { LookFx.describe(it) }, preview = { FxPages(it) }, favKind = Favs.EFFECTS, making = true) { k -> add = if (k in add) add - k else add + k }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Middle visualizer", style = T.body, modifier = Modifier.weight(1f))
                    ChoicePill(listOf("" to asIs, "off" to "None") + Favs.sorted(Favs.VIS, Vis.MIDDLE_STYLES), middle, group = { if (it.isEmpty() || it == "off") "Basics" else MenuGroups.vis(it) },
                        preview = { k -> if (k.isNotEmpty() && k != "off") VisPages(k) }, favKind = Favs.VIS, making = true) { middle = it }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bottom visualizer", style = T.body, modifier = Modifier.weight(1f))
                    ChoicePill(listOf("" to asIs, "off" to "None") + Favs.sorted(Favs.VIS, Vis.BOTTOM_STYLES), bottom, group = { if (it.isEmpty() || it == "off") "Basics" else MenuGroups.vis(it) },
                        preview = { k -> if (k.isNotEmpty() && k != "off") NowVisPreview(k) }, favKind = Favs.VIS, making = true) { bottom = it }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Visualizers' colour", style = T.body, modifier = Modifier.weight(1f))
                    ChoicePill(listOf("" to asIs) + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), color, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) },
                        subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, acc) }, favKind = Favs.VIS_COLOURS, making = true) { color = it }
                }
                // each effect it will have (the ones it came with less the ones taken off, and the ones added), with its colour
                if (one != null) {
                    val has = (came.filter { it !in off } + add.filter { it !in came }).map { k -> tints[k]?.let { "$k@$it" } ?: k }.toSet()
                    FxColors(has) { now -> tints = LookFx.tintWords(now) }
                    // (what it will look like, live, as every other menu shows what it changes: Now playing with these effects,
                    // visualizers and colours)
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                        LookPreview(one.look, wide = false, fx = if (one.own && off.isEmpty() && add.isEmpty() && tints.isEmpty()) null else has,
                            visStyle = middle.ifEmpty { one.npVis.ifEmpty { Vis.nowStyle() } },
                            bottom = bottom.ifEmpty { if (one.dual) one.npBottom else "" }.takeIf { it.isNotEmpty() && it != "off" },
                            visColor = color.ifEmpty { one.visColor.ifEmpty { Vis.color() } }, pw = 220.dp, ph = 260.dp,
                            layout = UiLayouts.all().firstOrNull { it.key == one.layout } ?: UiLayouts.current)
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton({ PresetEdits.reset(presets.map { it.key }); ui.presetEdit = null
                    Music.toast(if (one != null) "“${one.name}” is back as it came" else "${presets.size} presets are back as they came") }) { Text("Back to default", color = C.muted) }
                TextButton({
                    PresetEdits.set(presets.map { p ->
                        val has = p.fx.split(';').map { LookFx.keyOf(it.trim()) }.toSet()
                        // Several at once: added to what each was already changed to (before, each one's earlier changes were wiped)
                        val old = if (one == null) PresetEdits.of(p.key) else null
                        Edit(p.key, (old?.fxOff.orEmpty() + off).filter { it in has }.toSet(), (old?.fxAdd.orEmpty() + add).filter { it !in has }.toSet(),
                            middle.ifEmpty { old?.middle }, bottom.ifEmpty { old?.bottom }, color.ifEmpty { old?.color }, if (one != null) tints else old?.tints.orEmpty()) })
                    ui.presetEdit = null
                    Music.toast(if (one != null) "Saved: put “${one.name}” on to see it" else "Saved for ${presets.size} presets")
                }) { Text("Save", color = C.accent) }
            }
        },
        dismissButton = { TextButton({ ui.presetEdit = null }) { Text("Cancel", color = C.muted) } })
}
