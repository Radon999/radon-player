package org.omarchy.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.SEARCH_IN
import org.omarchy.music.SOURCES
import org.omarchy.music.Track
import org.omarchy.music.localMatches

// What the makers are built from: the colour picker, saved colours, their rows and sliders.

// ───────────────────────────── A colour picker ─────────────────────────────

/** A colour: a strip of every hue, a box for how strong and how light, its hex code to type, and some to start from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPicker(value: Color, onChange: (Color) -> Unit) {
    val hsl = remember(value) { FloatArray(3).also { colorToHsl(value.toArgb() and 0xFFFFFF, it) } }
    var hue by remember { mutableStateOf(hsl[0]) }
    // The hue strip
    Canvas(Modifier.fillMaxWidth().height(26.dp).clip(R.small)
        .pointerInput(Unit) { detectTapGestures { o -> hue = (o.x / size.width * 360f).coerceIn(0f, 359f); onChange(Color(hslToColor(hue, hsl[1].coerceAtLeast(0.2f), hsl[2]))) } }
        .pointerInput(Unit) { detectDragGestures { ch, _ -> hue = (ch.position.x / size.width * 360f).coerceIn(0f, 359f)
            onChange(Color(hslToColor(hue, hsl[1].coerceAtLeast(0.2f), hsl[2]))) } }) {
        drawRect(Brush.horizontalGradient(List(13) { Color(hslToColor(it * 30f % 360f, 1f, 0.5f)) }))
        val x = hue / 360f * size.width
        drawRect(Color.White, Offset(x - 2f, 0f), Size(4f, size.height))
    }
    Spacer(Modifier.height(8.dp))
    // Saturation across, lightness down
    Canvas(Modifier.fillMaxWidth().height(120.dp).clip(R.small)
        .pointerInput(hue) { detectTapGestures { o -> onChange(Color(hslToColor(hue, (o.x / size.width).coerceIn(0f, 1f), 1f - (o.y / size.height).coerceIn(0f, 1f)))) } }
        .pointerInput(hue) { detectDragGestures { ch, _ -> onChange(Color(hslToColor(hue, (ch.position.x / size.width).coerceIn(0f, 1f),
            1f - (ch.position.y / size.height).coerceIn(0f, 1f)))) } }) {
        val cols = 24; val rows = 12
        val cw = size.width / cols; val rh = size.height / rows
        for (i in 0 until cols) for (j in 0 until rows)
            drawRect(Color(hslToColor(hue, (i + 0.5f) / cols, 1f - (j + 0.5f) / rows)), Offset(i * cw, j * rh), Size(cw + 1f, rh + 1f))
        val px = hsl[1] * size.width; val py = (1f - hsl[2]) * size.height
        drawCircle(Color.White, 7f * density, Offset(px, py), style = Stroke(2f * density))
        drawCircle(Color.Black, 9f * density, Offset(px, py), style = Stroke(1f * density))
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(R.small).background(value).border(1.dp, C.line, R.small))
        var hex by remember(value) { mutableStateOf("#%06X".format(value.toArgb() and 0xFFFFFF)) }
        BasicTextField(hex, { t ->
            hex = t
            t.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { onChange(Color(0xFF000000L or it)) }
        }, singleLine = true, textStyle = T.body.copy(fontSize = 16.sp), cursorBrush = SolidColor(C.accent),
            modifier = Modifier.padding(start = 12.dp).width(110.dp).clip(R.small).background(C.fg.copy(alpha = 0.07f)).padding(10.dp).typing())
    }
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0xFFFFFFFF, 0xFF000000, 0xFF121212, 0xFF1E1E2A, 0xFFF5F2EA, 0xFFFF2FA8, 0xFF14E4FF, 0xFF1FFF6E, 0xFFFFC21A, 0xFFFF7A1A,
            0xFFFF1F3D, 0xFFA24DFF, 0xFF2F7BFF, 0xFFB6FF1A).forEach { c ->
            Box(Modifier.size(28.dp).clip(R.pill).background(Color(c)).border(1.dp, C.line, R.pill).clickable { onChange(Color(c)) })
        }
    }
}

internal class LookColours(val bg: Color, val card: Color, val text: Color, val accent: Color, val grad: Color)

/** A look's colours at random, that can be read together: dark or light. */
internal fun randomColours(r: kotlin.random.Random, dark: Boolean): LookColours {
    val hue = r.nextFloat() * 360f
    val bg = if (dark) Color.hsv(hue, 0.3f + r.nextFloat() * 0.5f, 0.06f + r.nextFloat() * 0.12f)
        else Color.hsv(hue, 0.04f + r.nextFloat() * 0.2f, 0.9f + r.nextFloat() * 0.08f)
    return LookColours(bg,
        card = androidx.compose.ui.graphics.lerp(bg, if (dark) Color.White else Color.Black, 0.05f + r.nextFloat() * 0.08f),
        text = if (dark) Color.hsv(hue, 0.06f, 0.95f) else Color.hsv(hue, 0.15f, 0.12f),
        accent = Color.hsv(r.nextFloat() * 360f, 0.6f + r.nextFloat() * 0.4f, if (dark) 0.85f + r.nextFloat() * 0.15f else 0.5f + r.nextFloat() * 0.25f),
        grad = if (dark) Color.hsv(r.nextFloat() * 360f, 0.4f + r.nextFloat() * 0.5f, 0.1f + r.nextFloat() * 0.25f)
            else Color.hsv(r.nextFloat() * 360f, 0.1f + r.nextFloat() * 0.25f, 0.88f + r.nextFloat() * 0.1f))
}

/** A random colour that looks good as a start: vivid, or (dark) for a background. */
fun randomColor(r: kotlin.random.Random = kotlin.random.Random, dark: Boolean = false): Color =
    if (dark) Color.hsv(r.nextFloat() * 360f, 0.3f + r.nextFloat() * 0.5f, 0.06f + r.nextFloat() * 0.14f)
    else Color.hsv(r.nextFloat() * 360f, 0.55f + r.nextFloat() * 0.45f, 0.7f + r.nextFloat() * 0.3f)

/** Each effect that's on, with its colour: tap one to change it. Default (what every effect is on until you change it) is
 *  the colour it comes in, white or black for many; Look's colour follows the look's, the cover's with a look in the
 *  cover's colours, changing with it; or any colour from the picker. Randomize colours: a random one on each.
 *  whose: whose colour they follow here ("Look's", a scene's "Cover's", a card's own); look: that colour now. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FxColors(fx: Set<String>, whose: String = "Look's", look: Color = LookFx.lookColour(), onChange: (Set<String>) -> Unit) {
    val on = LookFx.ALL.filter { LookFx.has(fx, it.key) }
    if (on.isEmpty()) return
    val cols = LookFx.colors(fx)
    var editing by remember { mutableStateOf<String?>(null) }
    val accent = C.accent; val fg = C.fg
    fun shown(k: String) = if (LookFx.follows(fx, k)) look else cols[k] ?: LookFx.defaultColor(k, accent, fg)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("Effects' colours: tap one to change its colour", style = T.sub)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            on.forEach { e ->
                Row(Modifier.clip(R.pill).background(if (editing == e.key) C.accent.copy(alpha = 0.16f) else C.fg.copy(alpha = 0.05f))
                    .clickable { editing = if (editing == e.key) null else e.key }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(16.dp).clip(R.pill).background(shown(e.key)).border(1.dp, C.line, R.pill))
                    Text(e.name + when { LookFx.follows(fx, e.key) -> " ($whose colour)"; cols.containsKey(e.key) -> ""; else -> " (Default)" },
                        style = T.tab.copy(color = if (editing == e.key) C.accent else C.fg), modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        // the one tapped: Default, the look's colour, or any other
        editing?.takeIf { k -> on.any { it.key == k } }?.let { k ->
            val follows = LookFx.follows(fx, k)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Default", !follows && !cols.containsKey(k)) { onChange(LookFx.withColor(fx, k, null)) }
                Chip("$whose colour", follows) { onChange(LookFx.withLook(fx, k)) }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColourBrush(shown(k)) { c -> onChange(LookFx.withColor(fx, k, c)) }
                Text("A colour from the library, or save this one", style = T.sub, modifier = Modifier.padding(start = 4.dp))
            }
            ColorPicker(shown(k)) { c -> onChange(LookFx.withColor(fx, k, c)) }
        }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (on.any { !LookFx.follows(fx, it.key) }) Pill("All in the ${whose.lowercase()} colour", quiet = true) {
                var next = fx; on.forEach { e -> next = LookFx.withLook(next, e.key) }; onChange(next)
            }
            if (LookFx.tintWords(fx).isNotEmpty()) Pill("All back to Default", quiet = true) {
                var next = fx; on.forEach { e -> next = LookFx.withColor(next, e.key, null) }; editing = null; onChange(next)
            }
            Pill("Randomize colours", quiet = true) {
                val r = kotlin.random.Random
                var next = fx
                on.forEach { e -> next = LookFx.withColor(next, e.key, randomColor(r)) }
                onChange(next)
            }
        }
    }
}

/** Colours you saved, and ready-made sets, to pull into a maker: LOOK (accent, background, cards, text, then a fade) or
 *  BLEND (a visualizer's colour blend, 2 to 5). Yours can be deleted; the ready-made ones can't. Any can be a favourite. */
object SavedColours {
    const val LOOK = "saved_look_colours"; const val BLEND = "saved_blend_colours"
    class Set4(val key: String, val name: String, val colors: List<Long>, val mine: Boolean)
    private fun c(vararg v: Long) = v.toList()
    private val LOOK_PRESETS = listOf(
        "Midnight neon" to c(0xFFFF2FA8, 0xFF0B0B1A, 0xFF17172E, 0xFFF2F0FF),
        "Ocean" to c(0xFF2FD5FF, 0xFF06202E, 0xFF0D3346, 0xFFE6F8FF),
        "Forest" to c(0xFF7CDB57, 0xFF0E1A10, 0xFF19291B, 0xFFEAF5E6),
        "Sunset" to c(0xFFFF7A3D, 0xFF24101A, 0xFF371A27, 0xFFFFEFE6),
        "Lavender" to c(0xFF9B6BFF, 0xFFF4F0FF, 0xFFE8E0FF, 0xFF221A38),
        "Mint cream" to c(0xFF14B88A, 0xFFF1FBF6, 0xFFE0F4EA, 0xFF10261D),
        "Gold and black" to c(0xFFFFC21A, 0xFF0D0D0D, 0xFF1C1C1C, 0xFFFFF6DE),
        "Cherry" to c(0xFFFF1F3D, 0xFF180508, 0xFF2A0C12, 0xFFFFE8EB),
        "Arctic" to c(0xFF2F7BFF, 0xFFF3F7FC, 0xFFE3ECF7, 0xFF0F1B2D),
        "Synthwave" to c(0xFFFF4FD8, 0xFF1A0B2E, 0xFF2A1446, 0xFF7CF7FF),
        "Coffee" to c(0xFFD9A066, 0xFF1E1510, 0xFF2E221A, 0xFFF6EBDD),
        "Matrix" to c(0xFF1FFF6E, 0xFF020A04, 0xFF0A180D, 0xFFCCFFDA),
        "Peach" to c(0xFFFF8A65, 0xFFFFF5EF, 0xFFFFE6DA, 0xFF3A1F14),
        "Slate" to c(0xFF8FA8C8, 0xFF1B2028, 0xFF262D38, 0xFFE8EDF3),
        "Bubblegum" to c(0xFFFF6FB5, 0xFFFFF0F7, 0xFFFFDDEC, 0xFF3A1027),
    )
    private val BLEND_PRESETS = listOf(
        "Fire" to c(0xFFFFE14D, 0xFFFF8A1F, 0xFFFF3B1F, 0xFF9E0B2B),
        "Ice" to c(0xFFFFFFFF, 0xFFA6EBFF, 0xFF3FA9FF, 0xFF1E3DFF),
        "Vaporwave" to c(0xFF7CF7FF, 0xFFB98CFF, 0xFFFF6FD8, 0xFFFF9F6B),
        "Jungle" to c(0xFFE6FF5C, 0xFF7CDB57, 0xFF1FB86A, 0xFF0B6B4A),
        "Sunset" to c(0xFFFFD36B, 0xFFFF8A65, 0xFFE8467C, 0xFF6B2FA8),
        "Ocean" to c(0xFF9FFFF0, 0xFF2FD5FF, 0xFF1F7BFF, 0xFF13307A),
        "Candy" to c(0xFFFF9EC7, 0xFFFFD1E8, 0xFFB5F2FF, 0xFF8AE3FF),
        "Toxic" to c(0xFFB6FF1A, 0xFF1FFF6E, 0xFF14E4FF, 0xFFA24DFF),
        "Royal" to c(0xFFFFC21A, 0xFFFFE9A3, 0xFF8C5BFF, 0xFF3A1A8C),
        "Ember" to c(0xFFFFB25C, 0xFFFF5D3D, 0xFFB81F3D, 0xFF3D0B1A),
        "Aurora" to c(0xFF3CFFB4, 0xFF2FD5FF, 0xFF7C4DFF, 0xFFFF4FD8),
        "Neon" to c(0xFFFF2FA8, 0xFF14E4FF, 0xFF1FFF6E, 0xFFFFC21A),
        "Rose gold" to c(0xFFFFE0D1, 0xFFF4B6A0, 0xFFD98C8C, 0xFF9E5A6B),
        "Deep space" to c(0xFFFFFFFF, 0xFF8CA2FF, 0xFF4B3DCC, 0xFF150F4D),
        "Citrus" to c(0xFFFFF35C, 0xFFFFC21A, 0xFFFF8A1F, 0xFF7CDB57),
    )
    fun presets(kind: String) = (if (kind == LOOK) LOOK_PRESETS else BLEND_PRESETS).mapIndexed { i, (n, cs) -> Set4("preset-$kind-$i", n, cs, false) }
    fun mine(kind: String): List<Set4> = Prefs.text(kind).lines().mapNotNull { l -> runCatching { val p = l.split("|")
        Set4(p[0], p[1], p[2].split(",").filter { it.isNotBlank() }.map { it.toLong(16) }, true).takeIf { it.colors.size >= 2 } }.getOrNull() }
    private fun favKind(kind: String) = if (kind == LOOK) Favs.LOOK_COLOURS else Favs.BLEND_COLOURS
    /** Favourites first, then yours (newest first), then the ready-made ones. */
    fun all(kind: String): List<Set4> {
        val f = Favs.of(favKind(kind))
        val every = mine(kind).reversed() + presets(kind)
        return every.filter { it.key in f } + every.filter { it.key !in f }
    }
    fun save(kind: String, colors: List<Color>): Set4 {
        val n = mine(kind).size + 1
        val s = Set4("cols-" + System.currentTimeMillis().toString(36), "My colours $n", colors.map { it.long() }, true)
        Prefs.setText(kind, (mine(kind) + s).joinToString("\n") { encode(it) })
        return s
    }
    fun delete(kind: String, key: String) {
        MadeSync.forget(key)
        Prefs.setText(kind, mine(kind).filter { it.key != key }.joinToString("\n") { encode(it) })
        val fk = favKind(kind); if (Favs.isFav(fk, key)) Prefs.setText(fk, (Favs.of(fk) - key).joinToString(";"))
    }
    /** A new name for one of yours. */
    fun rename(kind: String, key: String, name: String) {
        val n = name.trim().take(40).ifEmpty { return }
        Prefs.setText(kind, mine(kind).joinToString("\n") { encode(if (it.key == key) Set4(it.key, n, it.colors, true) else it) })
    }
    fun favKindOf(kind: String) = favKind(kind)
    private fun encode(s: Set4) = listOf(s.key, s.name.replace('|', '/'), s.colors.joinToString(",") { it.toString(16) }).joinToString("|")
}

/** Save these colours, and the Saved colours menu: yours and the ready-made sets, each shown as its colours. Tap one to
 *  use it; ★ to make it a favourite (to the top); 🗑 deletes one of yours. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun Modifier.holdOrTap(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    combinedClickable(onClick = onClick, onLongClick = onLongClick)

@Composable
fun SavedColoursBar(kind: String, current: () -> List<Color>, use: (List<Color>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var seen by remember { mutableStateOf(0) }   // redraws the list after a change
    Row(Modifier.padding(top = 4.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Pill("Saved colours \u25BE", quiet = true) { open = true }
            val body: @Composable ColumnScope.() -> Unit = {
                @Suppress("UNUSED_EXPRESSION") seen
                val fk = SavedColours.favKindOf(kind)
                SavedColours.all(kind).forEach { s ->
                    val fav = Favs.isFav(fk, s.key)
                    // Tap to use it; hold one of yours (or right-click it on the PC, or its ✎) to rename it
                    val rename = { open = false; Ui.current?.askName = Triple("Rename these colours", s.name) { n: String ->
                        SavedColours.rename(kind, s.key, n); Music.toast("Renamed “${n.trim()}”") }; Unit }
                    Box(Modifier.fillMaxWidth().holdOrTap(onClick = { open = false; use(s.colors.map { Color(it) }) },
                        onLongClick = { if (s.mine) rename() }).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(Modifier.clip(R.small).border(1.dp, C.line, R.small)) {
                                s.colors.forEach { c -> Box(Modifier.size(width = 18.dp, height = 22.dp).background(Color(c))) }
                            }
                            Text((if (fav) "★ " else "") + s.name + if (s.mine) " (yours)" else "", style = T.body, modifier = Modifier.padding(start = 10.dp).weight(1f))
                            Text(if (fav) "★" else "☆", style = T.title.copy(color = if (fav) C.accent else C.muted),
                                modifier = Modifier.clip(R.pill).clickable { Favs.toggle(fk, s.key); seen++ }.padding(horizontal = 8.dp, vertical = 4.dp))
                            if (s.mine) Text("\u270E", style = T.title.copy(color = C.muted),
                                modifier = Modifier.clip(R.pill).clickable { rename() }.padding(horizontal = 8.dp, vertical = 4.dp))
                            if (s.mine) Box(Modifier.clip(R.pill).clickable { SavedColours.delete(kind, s.key); Music.toast("Deleted “${s.name}”"); seen++ }
                                .padding(6.dp)) { Icon(Ico.TRASH, C.muted, 16.dp) }
                        }
                    }
                }
            }
            // The phone: in a box that ends above the phone's buttons (it scrolls inside); the PC: a dropdown
            if (onPhone) { if (open) androidx.compose.ui.window.Dialog(onDismissRequest = { open = false }) {
                Column(Modifier.fillMaxWidth().heightIn(max = (screenHeightDp() * 0.82f).dp).clip(R.big).background(C.light)
                    .verticalScroll(rememberScrollState()).padding(vertical = 8.dp), content = body) } }
            else DropdownMenu(open, { open = false }, containerColor = C.light, content = body)
        }
        Pill("Save these colours", quiet = true) {
            val s = SavedColours.save(kind, current())
            // Name them straight away (the name it got stays if you just close the box)
            Ui.current?.askName = Triple("Name these colours", s.name) { n: String ->
                SavedColours.rename(kind, s.key, n); Music.toast("Saved as “${n.trim().ifEmpty { s.name }}”: it's in Saved colours") }
        }
    }
}

/** A name to give what you made. */
@Composable
internal fun NameField(name: String, onChange: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().clip(R.pill).background(C.fg.copy(alpha = 0.07f)).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (name.isEmpty()) Text("Its name", style = T.body.copy(color = C.muted))
        BasicTextField(name, { onChange(it.take(40)) }, singleLine = true, textStyle = T.body.copy(fontSize = 16.sp),
            cursorBrush = SolidColor(C.accent), modifier = Modifier.fillMaxWidth().typing())
    }
}

@Composable
internal fun Heading(text: String, sub: String = "") {
    Text(text, style = T.title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), modifier = Modifier.padding(top = 16.dp, bottom = 2.dp))
    if (sub.isNotEmpty()) Text(sub, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
internal fun Toggle(name: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(name, style = T.body.copy(fontSize = 15.sp))
            if (sub.isNotEmpty()) Text(sub, style = T.sub)
        }
        Switch(on, set, colors = swColors())
    }
}

@Composable
internal fun SliderLine(name: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, set: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = T.body.copy(fontSize = 15.sp), modifier = Modifier.width(110.dp))
        Slider(value, set, valueRange = range, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f)))
        Text(label, style = T.time, modifier = Modifier.width(48.dp).padding(start = 8.dp))
    }
}

// ───────────────────────────── Your own visualizer ─────────────────────────────

/** Make a visualizer style (from a built-in one, drawn your way) or a colour blend, with a live preview of the music. */
@OptIn(ExperimentalLayoutApi::class)
/** Test it with a song: what's playing (play and pause), and Play a song… to find one live, in your music or on a
 *  service, and play it right here, so the preview above moves with it while you shape the visualizer. */
@Composable
internal fun TestSong() {
    var open by remember { mutableStateOf(false) }
    var where by remember { mutableStateOf(if (Music.searchIn in SEARCH_IN && Music.searchIn != "genius") Music.searchIn else "local") }
    var q by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<Track>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf("") }
    var seq by remember { mutableStateOf(0) }
    // Live: a moment after you stop typing, in the place picked
    LaunchedEffect(q, where) {
        said = ""
        if (q.isBlank()) { hits = emptyList(); busy = false; return@LaunchedEffect }
        kotlinx.coroutines.delay(350)
        val mine = ++seq
        busy = true
        val text = q.trim(); val key = where
        Music.bg({
            if (key == "local") localMatches(Music.mySongs(), text).songs
            else {
                val src = Music.sources[key] ?: error("${SOURCES[key] ?: key} isn't connected yet")
                if (!src.signedIn && key in setOf("tidal", "spotify", "apple", "deezer")) error("connect ${SOURCES[key]} in Settings first")
                src.find(text).songs
            }
        }) { res, err ->
            if (mine != seq) return@bg
            busy = false
            hits = res.orEmpty().take(8)
            said = when { err != null -> "Couldn't search: ${err.message?.take(100)}"; hits.isEmpty() -> "Nothing found"; else -> "" }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        val now = Music.current()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (now != null) IconButton(if (Music.paused) Ico.PLAY else Ico.PAUSE, C.accent, desc = if (Music.paused) "Play" else "Pause") { Music.togglePause() }
            Text(if (now != null) "${now.title} \u00B7 ${now.artist}" else "Play a song to see it move", style = T.sub, maxLines = 1,
                modifier = Modifier.weight(1f))
            Pill(if (open) "Done" else "Play a song\u2026", quiet = open) { open = !open }
        }
        if (open) {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(SEARCH_IN.toList().filter { it.first != "genius" }, where, prefix = "In ") { where = it }
                Box(Modifier.weight(1f)) { Field(q, "A song, an artist\u2026") { q = it } }
            }
            if (busy) Text("Searching\u2026", style = T.sub, modifier = Modifier.padding(top = 4.dp))
            else if (said.isNotEmpty()) Text(said, style = T.sub, modifier = Modifier.padding(top = 4.dp))
            hits.forEachIndexed { i, t ->
                Row(Modifier.fillMaxWidth().clip(R.card).clickable { Music.playFrom(hits, i, radio = false) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(artModel(t), 36.dp)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(t.title, style = T.body, maxLines = 1)
                        Text(t.artist, style = T.sub, maxLines = 1)
                    }
                    if (now?.id == t.id) Text("Playing", style = T.sub.copy(color = C.accent))
                }
            }
        }
    }
}
