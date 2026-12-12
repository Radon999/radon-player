package org.omarchy.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Prefs

/** 8.0, the colour library: every colour and every blend there is for the visualizers, for anything that takes a colour.
 *  Above each colour slot in a maker or an editor is a paintbrush: Choose preset (Colours, Blends, Custom) or Save preset
 *  (the slot's colour, kept under Custom). A slot is one colour or a blend: a blend stays a blend where the thing can
 *  hold several colours (a visualizer, a background's fade, Wrapped's slides, a scene); where it holds one (text, an
 *  effect's tint) it takes the blend's main colour. */

/** The colours you made: "mytint-<id>|name|hex" a line. In every colour menu under Custom; synced and backed up with the rest you made. */
object MyColours {
    const val PREF = "my_colours"
    const val PREFIX = "mytint-"
    class Mine(val key: String, val name: String, val argb: Long)
    private var readFrom: String? = null
    private var read: List<Mine> = emptyList()
    /** Goes up when one is saved or deleted, so the menus draw again. */
    var version by mutableStateOf(0)
        private set
    fun all(): List<Mine> {
        val t = Prefs.text(PREF)
        if (t != readFrom) {
            read = t.lines().mapNotNull { l -> runCatching { val p = l.split("|"); Mine(p[0], p[1], p[2].toLong(16)).takeIf { it.key.startsWith(PREFIX) } }.getOrNull() }
            readFrom = t
        }
        return read
    }
    fun plain(key: String): Color? = if (!key.startsWith(PREFIX)) null else all().firstOrNull { it.key == key }?.let { Color(it.argb) }
    private fun write(l: List<Mine>) { Prefs.setText(PREF, l.joinToString("\n") { listOf(it.key, it.name.replace('|', '/'), it.argb.toString(16)).joinToString("|") }); version++ }
    /** Saved (key: the one being changed, or null for a new one). */
    fun save(name: String, c: Color, key: String? = null): Mine {
        val argb = (c.toArgb().toLong() and 0xFFFFFFFFL) or 0xFF000000L
        val n = name.trim().take(40).ifEmpty { "My colour ${all().size + 1}" }
        val m = Mine(key ?: (PREFIX + System.currentTimeMillis().toString(36)), n, argb)
        write(if (all().any { it.key == m.key }) all().map { if (it.key == m.key) m else it } else all() + m)
        return m
    }
    fun delete(key: String) {
        MadeSync.forget(key)
        write(all().filter { it.key != key })
        if (Prefs.text(Vis.COLOR) == key) Prefs.setText(Vis.COLOR, "auto")
    }
}

/** What the library holds, as colours: one for a plain colour, several for a blend. */
object ColourLibrary {
    class Entry(val key: String, val name: String, val colors: List<Color>, val fold: String = "")
    fun colours(): List<Entry> = Looks.NEON.map { (k, v) -> Entry(k, v.first, listOf(v.second), "Bright") } +
        PLAIN8.map { Entry(it.first, it.second, listOf(Color(it.third)), "Soft and deep") }
    /** A blend as four colours across it (quiet to loud as well as bass to treble, as the menus' samples). */
    private fun sample(key: String, accent: Color): List<Color> = VisPalette(key, accent, 0f).let { p -> List(4) { p.at(it / 3f, 0.3f + 0.6f * it / 3f) } }
    fun blends(accent: Color): List<Entry> = BUILT_VIS_COLOR_KEYS.filter { (k, _) -> MenuGroups.visColour(k) == "Blends" }
        .map { (k, n) -> Entry(k, n, sample(k, accent), MenuGroups.visColourFold(k)) }
    fun custom(accent: Color): List<Entry> = MyColours.all().map { Entry(it.key, it.name, listOf(Color(it.argb)), "Your colours") } +
        MyVis.colors().map { Entry(it.key, it.name, sample(it.key, accent), "Your blends") }
    fun isPlain(key: String) = key in Looks.NEON || key.startsWith("c-") || key.startsWith(MyColours.PREFIX)
    /** A blend's main colour: the one in its middle. */
    fun main(colors: List<Color>): Color = colors[colors.size / 2]
}

/** A small paintbrush, drawn (no icon font). */
@Composable
private fun BrushIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.minDimension / 24f
        // the handle, from the top right down to the ferrule, then the bristles' tip at the bottom left
        drawLine(color, Offset(20f * u, 4f * u), Offset(11f * u, 13f * u), 2.6f * u, StrokeCap.Round)
        drawLine(color, Offset(10f * u, 14f * u), Offset(6.5f * u, 17.5f * u), 5f * u, StrokeCap.Round)
        drawCircle(color, 1.6f * u, Offset(4.5f * u, 20f * u))
    }
}

/** The paintbrush above a colour slot: Choose preset (the library) or Save preset (this slot's colour, kept under Custom).
 *  onBlend: what a blend does here (null: the slot holds one colour, so it takes the blend's main one). */
@Composable
fun ColourBrush(color: Color, onBlend: ((List<Color>) -> Unit)? = null, onColour: (Color) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var choose by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.clip(R.pill).clickable { menu = true }.padding(4.dp)) { BrushIcon(C.muted, 16.dp) }
        DropdownMenu(menu, { menu = false }, containerColor = C.light) {
            DropdownMenuItem(text = { Text("Choose preset", style = T.body) }, onClick = { menu = false; choose = true })
            DropdownMenuItem(text = { Text("Save preset", style = T.body) }, onClick = {
                menu = false
                Ui.current?.askName = Triple("Name this colour", "") { n: String ->
                    val m = MyColours.save(n, color); Music.toast("Saved “${m.name}”: it's under Custom in every colour list") }
            })
        }
    }
    if (choose) ColourChooser({ choose = false }) { cs ->
        choose = false
        if (cs.size == 1) onColour(cs[0])
        else if (onBlend != null) onBlend(cs)
        else { onColour(ColourLibrary.main(cs)); Music.toast("This holds one colour: it took the blend's main colour") }
    }
}

/** A colour slot as the makers draw them: the paintbrush, the colour's circle, its name. */
@Composable
fun ColourSlot(label: String, color: Color, picked: Boolean, size: Dp = 40.dp, onBlend: ((List<Color>) -> Unit)? = null, onColour: (Color) -> Unit, onTap: () -> Unit) {
    Column(Modifier.clip(R.card).background(if (picked) C.accent.copy(alpha = 0.16f) else Color.Transparent).clickable { onTap() }.padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        ColourBrush(color, onBlend, onColour)
        Box(Modifier.size(size).clip(R.pill).background(color).border(if (picked && label.isEmpty()) 3.dp else 1.dp, if (picked && label.isEmpty()) C.accent else C.line, R.pill))
        if (label.isNotEmpty()) Text(label, style = T.time.copy(color = if (picked) C.accent else C.muted), modifier = Modifier.padding(top = 4.dp))
    }
}

/** The library, to pick from: Colours, Blends and Custom, each a drop-down (Blends and Custom fold once more inside). */
@Composable
fun ColourChooser(close: () -> Unit, pick: (List<Color>) -> Unit) {
    val accent = C.accent
    var open by remember { mutableStateOf("Colours") }
    var openFold by remember { mutableStateOf("") }
    @Suppress("UNUSED_EXPRESSION") MyColours.version
    val sections = remember(accent, MyColours.version) { listOf("Colours" to ColourLibrary.colours(), "Blends" to ColourLibrary.blends(accent), "Custom" to ColourLibrary.custom(accent)) }
    androidx.compose.ui.window.Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().heightIn(max = (screenHeightDp() * 0.82f).dp).clip(R.big).background(C.light).verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
            Text("Choose a colour", style = T.title, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Text("For anything that takes a colour. A blend stays a blend where there is room for several colours; elsewhere its main colour is used.",
                style = T.sub, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp))
            sections.forEach { (name, entries) ->
                Text((if (open == name) "▾  " else "▸  ") + name + "   " + entries.size, style = T.body.copy(color = C.accent, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.fillMaxWidth().clickable { open = if (open == name) "" else name; openFold = "" }.padding(horizontal = 16.dp, vertical = 10.dp))
                if (open == name) {
                    if (entries.isEmpty()) Text(if (name == "Custom") "None yet: Save preset on a colour's paintbrush, or New colour under Make your own" else "None", style = T.sub,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp))
                    val folds = entries.groupBy { it.fold }
                    folds.forEach { (fold, its) ->
                        val shown = folds.size == 1 || openFold == fold
                        if (folds.size > 1) Text("      " + (if (shown) "▾  " else "▸  ") + fold + "   " + its.size, style = T.body.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.fillMaxWidth().clickable { openFold = if (openFold == fold) "" else fold }.padding(horizontal = 16.dp, vertical = 8.dp))
                        if (shown) its.forEach { e ->
                            Row(Modifier.fillMaxWidth().clickable { pick(e.colors) }.padding(horizontal = 28.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (e.colors.size == 1) Box(Modifier.size(26.dp).clip(R.pill).background(e.colors[0]).border(1.dp, C.line, R.pill))
                                else Box(Modifier.size(width = 54.dp, height = 22.dp).clip(R.small).background(Brush.horizontalGradient(e.colors)).border(1.dp, C.line, R.small))
                                Text(e.name, style = T.body, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { Pill("Close", quiet = true) { close() } }
        }
    }
}

/** New colour (Make your own), or one of yours changed: a name and the picker. Saved under Custom in every colour list,
 *  the visualizers' Colour menus included. For a blend of several colours: New visualizer › A colour blend. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColourMaker(ui: Ui, editing: String?) {
    val start = remember(editing) { MyColours.all().firstOrNull { it.key == editing } }
    var name by remember { mutableStateOf(start?.name ?: "") }
    var colour by remember { mutableStateOf(start?.let { Color(it.argb) } ?: C.accent) }
    val acc = C.accent
    // (Edit on a ready-made colour: it starts as that one, and saved it takes its place)
    Replaced.Start { k -> name = VIS_COLORS.firstOrNull { it.first == k }?.second ?: name; colour = VisPalette(k, acc, 0f).at(0.5f, 0.6f) }
    FullScreen(if (start != null) "Change your colour" else "Make your own colour", { ui.sheet = null }, actions = {
        Pill("Save") {
            val m = MyColours.save(name, colour, start?.key)
            Replaced.done(Favs.VIS_COLOURS, m.key)
            Music.toast("Saved “${m.name}”: it's under Custom in every colour list")
            ui.sheet = null
        }
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text("A colour of your own, for the visualizers and for any colour slot's paintbrush (Choose preset › Custom). " +
                "For a blend of several colours, make one under New visualizer › A colour blend: it is listed under Custom too.", style = T.sub)
            Spacer(Modifier.height(10.dp))
            Field(name, "Its name") { name = it }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(width = 120.dp, height = 44.dp).clip(R.card).background(colour).border(1.dp, C.line, R.card))
                ColourBrush(colour) { colour = it }
                Text("Start from one in the library", style = T.sub)
            }
            Spacer(Modifier.height(10.dp))
            ColorPicker(colour) { colour = it }
            Spacer(Modifier.height(12.dp))
            // (the colour at work, as the other makers show theirs: a visualizer in it over the look you have on, and a line of text)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                Box(Modifier.size(PW, PH * 0.6f).clip(shape)
                    .background(C.gradient?.takeIf { it.size > 1 }?.let { Brush.linearGradient(it) } ?: Brush.linearGradient(listOf(C.bg, C.bg))).border(1.dp, C.line, shape)) {
                    NowVisSample("bars", colour, Modifier.fillMaxSize(), colorKey = "!auto", bottomOnly = true)
                    Text(name.ifBlank { "Your colour" }, color = colour, style = T.title, maxLines = 1, modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Random", quiet = true) { colour = randomColor() }
                if (start != null) Pill("Delete it", quiet = true) { ui.confirm = "Delete “${start.name}”?" to { MyColours.delete(start.key); ui.sheet = null } }
            }
        }
    }
}
