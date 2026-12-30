package org.omarchy.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.Music
import org.omarchy.music.Prefs

// The makers (Settings › Personalization): your own looks (colours, with neon glow), your own layouts (which way round, the
// bar's buttons, the mini player, Now playing) and your own visualizers (styles built from the built-in ones, and colour
// blends). All are kept with the app's settings, so backups and Sync carry them, and they show in the same menus as the
// built-in ones, marked (yours).

/** The looks you made, kept with the app's settings: one line each (key|name|accent|bg|card|text|grad|glow|stars, colours in hex). */
object MyLooks {
    const val PREF = "my_looks"
    private var from = "\u0000"
    private var cache: List<Looks.CustomLook> = emptyList()

    fun all(): List<Looks.CustomLook> {
        val text = Prefs.text(PREF)
        if (text != from) {
            cache = text.lines().mapNotNull { l -> runCatching { val p = l.split("|")
                Looks.CustomLook(p[0], p[1], p[2].toLong(16), p[3].toLong(16), p[4].toLong(16), p[5].toLong(16), p[6].toLong(16),
                    p[7].toBoolean(), p[8].toBoolean(), p.getOrNull(9).orEmpty().split(",").filter { it.isNotBlank() }.toSet()) }.getOrNull() }
            from = text
        }
        return cache
    }
    // ---- a look you made, as a code to give someone (or to move it by hand): a line of text, nothing else ----
    const val CODE = "RadonLook:"
    /** The code for one of your looks (null: not one of yours). Its colours, fade, glow, stars and effects; no key. */
    fun code(key: String): String? = all().firstOrNull { it.key == key }?.let { CODE + encode(it).substringAfter('|') }
    /** The look a code holds, added to yours under a key of its own, or null: that isn't a look's code. A look of the
     *  same name gets "(2)" after it, so the one you have stays. */
    fun add(code: String): Looks.CustomLook? {
        val body = code.trim().substringAfter(CODE, "").takeIf { it.isNotEmpty() } ?: return null
        val p = body.split("|")
        val got = runCatching { Looks.CustomLook("", p[0].take(40).ifBlank { "A look" }, p[1].toLong(16), p[2].toLong(16), p[3].toLong(16), p[4].toLong(16), p[5].toLong(16),
            p[6].toBoolean(), p[7].toBoolean(), p.getOrNull(8).orEmpty().split(",").filter { it.isNotBlank() }.toSet()) }.getOrNull() ?: return null
        val name = if (all().any { it.name == got.name }) got.name + " (2)" else got.name
        return save(Looks.CustomLook("", name, got.accent, got.bg, got.card, got.text, got.grad, got.glow, got.stars, got.fx))
    }

    /** Hands the Look menu where to find them. Called once at start, before the saved look is checked. */
    fun hook() { Looks.customSource = { all() } }

    private fun encode(c: Looks.CustomLook) = listOf(c.key, c.name.replace('|', '/'), c.accent.toString(16), c.bg.toString(16),
        c.card.toString(16), c.text.toString(16), c.grad.toString(16), c.glow, c.stars, c.fx.joinToString(",")).joinToString("|")

    fun save(c: Looks.CustomLook): Looks.CustomLook {
        val keyed = if (c.key.startsWith("mylook-")) c else Looks.CustomLook("mylook-" + System.currentTimeMillis().toString(36),
            c.name, c.accent, c.bg, c.card, c.text, c.grad, c.glow, c.stars, c.fx)
        Prefs.setText(PREF, (all().filter { it.key != keyed.key } + keyed).joinToString("\n") { encode(it) })
        return keyed
    }
    fun delete(key: String) {
        MadeSync.forget(key)
        Prefs.setText(PREF, all().filter { it.key != key }.joinToString("\n") { encode(it) })
        if (Music.look == key) Music.chooseLook("apple-dark")
    }
}

private fun Long.col() = Color(this)
private fun Color.long(): Long = toArgb().toLong() and 0xFFFFFFFFL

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
        drawCircle(Color.White, 7f * density, Offset(px, py), style = androidx.compose.ui.graphics.drawscope.Stroke(2f * density))
        drawCircle(Color.Black, 9f * density, Offset(px, py), style = androidx.compose.ui.graphics.drawscope.Stroke(1f * density))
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
private fun NameField(name: String, onChange: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().clip(R.pill).background(C.fg.copy(alpha = 0.07f)).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (name.isEmpty()) Text("Its name", style = T.body.copy(color = C.muted))
        BasicTextField(name, { onChange(it.take(40)) }, singleLine = true, textStyle = T.body.copy(fontSize = 16.sp),
            cursorBrush = SolidColor(C.accent), modifier = Modifier.fillMaxWidth().typing())
    }
}

@Composable
private fun Heading(text: String, sub: String = "") {
    Text(text, style = T.title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), modifier = Modifier.padding(top = 16.dp, bottom = 2.dp))
    if (sub.isNotEmpty()) Text(sub, style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun Toggle(name: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(name, style = T.body.copy(fontSize = 15.sp))
            if (sub.isNotEmpty()) Text(sub, style = T.sub)
        }
        Switch(on, set, colors = swColors())
    }
}

@Composable
private fun SliderLine(name: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, set: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = T.body.copy(fontSize = 15.sp), modifier = Modifier.width(110.dp))
        Slider(value, set, valueRange = range, modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f)))
        Text(label, style = T.time, modifier = Modifier.width(48.dp).padding(start = 8.dp))
    }
}

// ───────────────────────────── Your own look ─────────────────────────────

/** Make (or change) a look: four colours, an optional second background colour to fade into, neon glow and stars. It's
 *  tried on the whole app as you go, and Save keeps it (or Cancel puts back the look you had). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookMaker(ui: Ui, editing: String?) {
    val start = MyLooks.all().firstOrNull { it.key == editing }
    val before = remember { Music.look }
    var name by remember { mutableStateOf(start?.name ?: "") }
    var accent by remember { mutableStateOf(start?.accent?.col() ?: C.accent) }
    var bg by remember { mutableStateOf(start?.bg?.col() ?: C.bg) }
    var card by remember { mutableStateOf(start?.card?.col() ?: C.light) }
    var text by remember { mutableStateOf(start?.text?.col() ?: C.fg) }
    var grad by remember { mutableStateOf(start?.grad?.takeIf { it != 0L }?.col()) }
    var glow by remember { mutableStateOf(start?.glow ?: false) }
    var stars by remember { mutableStateOf(start?.stars ?: false) }
    var fx by remember { mutableStateOf(start?.fx ?: emptySet()) }
    var fxShown by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf("accent") }
    // The look that was on when this opened, for Copy my look (the app shows the draft while you work on it)
    val mine = remember { Looks.LookColors(C.bg, C.light, C.fg, C.muted, C.accent, C.gradient, C.stars, C.glow, C.fx) }
    fun draft() = Looks.CustomLook(editing ?: "mylook-draft", name.ifBlank { "My look" }, accent.long(), bg.long(), card.long(), text.long(),
        grad?.long() ?: 0L, glow, stars, fx)
    // Tried out live: the draft is kept (under its own key) while you work on it, so the whole app shows it
    fun tryIt() { val d = MyLooks.save(draft()); if (Music.look != d.key) Music.chooseLook(d.key) else Music.applyLook() }
    val scenes = remember { CoverScene.on() }   // (trying a look out turns them off: back on if you close without saving)
    val close = {
        if (editing == null) MyLooks.delete("mylook-draft")
        if (scenes) CoverScene.set(true) else Music.chooseLook(before.takeIf { Looks.known(it) } ?: "apple-dark")
        ui.sheet = null
    }
    FullScreen(if (editing == null) "Make your own look" else "Change your look", close, actions = {
        Pill("Save") {
            val d = draft()
            val kept = MyLooks.save(if (editing == null) Looks.CustomLook("new", d.name, d.accent, d.bg, d.card, d.text, d.grad, d.glow, d.stars, d.fx) else d)
            if (editing == null) MyLooks.delete("mylook-draft")
            Music.chooseLook(kept.key)
            Replaced.done(Favs.LOOKS, kept.key)
            Music.toast("Saved “${kept.name}”: it's in the Look menu")
            ui.sheet = null
        }
    }) {
        Column(Modifier.fillMaxSize()) {
        // What it looks like, always in sight: your layout's screens in these colours (with the fade, stars and effects)
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            LayoutPreview(UiLayouts.current, if (onPhone) 210.dp else 300.dp, look = true)
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text("Pick each colour and the whole app shows it as you go. It works with every theme and layout. Glow makes it a " +
                "neon look: the accent glows on what's playing and what's on.", style = T.sub)
            Spacer(Modifier.height(10.dp))
            // Start from any look there is (the ready-made ones and yours), or from the one you have on, then change what you like
            fun use(c: Looks.LookColors) {
                accent = c.accent; bg = c.bg; card = c.card; text = c.fg
                grad = c.grad?.firstOrNull { it != c.bg }
                glow = c.glow; stars = c.stars; fx = c.fx; fxShown = null
                tryIt()
            }
            Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
            ChoicePill(Favs.sorted(Favs.LOOKS, Looks.FALLBACK.filter { it.first != "mylook-draft" && it.first != editing }.map { it.first to "Start from: " + it.second }), "",
                group = { MenuGroups.look(it) }, describe = { Looks.describe(it) }, preview = { LookPages(it) }, favKind = Favs.LOOKS, making = true) { k -> use(Looks.colors(k)) }
            Replaced.Start { k -> name = Looks.FALLBACK.firstOrNull { it.first == k }?.second ?: name; use(Looks.colors(k)) }
            Pill("Copy my look", quiet = true) { use(mine) }
            Pill("Randomize") {
                val r = kotlin.random.Random
                val dark = r.nextFloat() < 0.75f
                val bgHue = r.nextFloat() * 360f
                bg = if (dark) Color.hsv(bgHue, 0.3f + r.nextFloat() * 0.5f, 0.06f + r.nextFloat() * 0.12f)
                    else Color.hsv(bgHue, 0.04f + r.nextFloat() * 0.2f, 0.9f + r.nextFloat() * 0.08f)
                card = androidx.compose.ui.graphics.lerp(bg, if (dark) Color.White else Color.Black, 0.05f + r.nextFloat() * 0.08f)
                text = if (dark) Color.hsv(bgHue, 0.06f, 0.95f) else Color.hsv(bgHue, 0.15f, 0.12f)
                accent = Color.hsv(r.nextFloat() * 360f, 0.6f + r.nextFloat() * 0.4f, if (dark) 0.85f + r.nextFloat() * 0.15f else 0.5f + r.nextFloat() * 0.25f)
                grad = if (r.nextBoolean()) (if (dark) Color.hsv(r.nextFloat() * 360f, 0.4f + r.nextFloat() * 0.5f, 0.1f + r.nextFloat() * 0.25f)
                    else Color.hsv(r.nextFloat() * 360f, 0.1f + r.nextFloat() * 0.25f, 0.88f + r.nextFloat() * 0.1f)) else null
                glow = dark && r.nextFloat() < 0.4f
                stars = dark && r.nextFloat() < 0.35f
                fx = LookFx.ALL.shuffled(r).take(r.nextInt(0, 4)).map { it.key }.toSet()
                fxShown = null
                tryIt()
            } }
            NameField(name) { name = it }
            Heading("Colours", "Tap one to change it")
            Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Only the colours, at random (still readable): something to build on
                Pill("Randomize colours", quiet = true) {
                    val r = kotlin.random.Random
                    val dark = if (r.nextFloat() < 0.5f) contrast(Color.White, bg) > 4.5f else r.nextFloat() < 0.7f
                    val bgHue = r.nextFloat() * 360f
                    bg = if (dark) Color.hsv(bgHue, 0.3f + r.nextFloat() * 0.5f, 0.06f + r.nextFloat() * 0.12f)
                        else Color.hsv(bgHue, 0.04f + r.nextFloat() * 0.2f, 0.9f + r.nextFloat() * 0.08f)
                    card = androidx.compose.ui.graphics.lerp(bg, if (dark) Color.White else Color.Black, 0.05f + r.nextFloat() * 0.08f)
                    text = if (dark) Color.hsv(bgHue, 0.06f, 0.95f) else Color.hsv(bgHue, 0.15f, 0.12f)
                    accent = Color.hsv(r.nextFloat() * 360f, 0.6f + r.nextFloat() * 0.4f, if (dark) 0.85f + r.nextFloat() * 0.15f else 0.5f + r.nextFloat() * 0.25f)
                    if (grad != null) grad = if (dark) Color.hsv(r.nextFloat() * 360f, 0.4f + r.nextFloat() * 0.5f, 0.1f + r.nextFloat() * 0.25f)
                        else Color.hsv(r.nextFloat() * 360f, 0.1f + r.nextFloat() * 0.25f, 0.88f + r.nextFloat() * 0.1f)
                    tryIt()
                }
            }
            // Saved colours: accent, background, cards, text (and the fade, if there is one)
            SavedColoursBar(SavedColours.LOOK, { listOfNotNull(accent, bg, card, text, grad) }) { cs ->
                accent = cs[0]; bg = cs.getOrElse(1) { bg }; card = cs.getOrElse(2) { card }; text = cs.getOrElse(3) { text }
                grad = cs.getOrNull(4)
                tryIt()
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("accent" to ("Accent" to accent), "bg" to ("Background" to bg), "card" to ("Cards" to card), "text" to ("Text" to text),
                    "grad" to ("Fade to" to (grad ?: bg))).forEach { (k, v) ->
                    // (8.0: the paintbrush above each. A blend on the background or the fade is the background's fade; elsewhere its main colour)
                    ColourSlot(v.first, v.second, picking == k,
                        onBlend = if (k == "bg" || k == "grad") ({ cs: List<Color> -> bg = cs.first(); grad = cs.last(); tryIt() }) else null,
                        onColour = { c -> when (k) { "bg" -> bg = c; "card" -> card = c; "text" -> text = c; "grad" -> grad = c; else -> accent = c }; picking = k; tryIt() }) {
                        picking = k; if (k == "grad" && grad == null) { grad = bg; tryIt() } }
                }
            }
            Spacer(Modifier.height(10.dp))
            val now = when (picking) { "bg" -> bg; "card" -> card; "text" -> text; "grad" -> grad ?: bg; else -> accent }
            ColorPicker(now) { c ->
                when (picking) { "bg" -> bg = c; "card" -> card = c; "text" -> text = c; "grad" -> grad = c; else -> accent = c }
                tryIt()
            }
            if (grad != null) Box(Modifier.padding(top = 6.dp)) { Pill("No fade, one background colour", quiet = true) { grad = null; if (picking == "grad") picking = "bg"; tryIt() } }
            // Text must stay readable on the background: a warning when it isn't
            val contrast = contrast(text, bg)
            if (contrast < 4.5f) Text("The text is hard to read on this background (%.1f:1; 4.5:1 or more reads well)".format(contrast),
                style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 8.dp))
            Heading("Extras")
            Toggle("Neon glow", "What's playing and what's on glows in the accent, as the neon looks do", glow) { glow = it; tryIt() }
            Toggle("Stars", "A few stars over the background", stars) { stars = it; tryIt() }
            Heading("Effects", "Drawn over the background, behind everything else, so they go with every theme and layout. " +
                "Pick as many as you like: each one shows in the whole app as you tap it")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LookFx.ALL.forEach { e ->
                    Chip(e.name, LookFx.has(fx, e.key)) {
                        fx = LookFx.flip(fx, e.key)
                        fxShown = e.key; tryIt()
                    }
                }
            }
            (fxShown?.let { k -> LookFx.ALL.firstOrNull { it.key == k } })?.let { e ->
                Text("${e.name}: ${e.desc}", style = T.sub, modifier = Modifier.padding(top = 6.dp))
            }
            // Each effect that's on: its own colour, if you like
            FxColors(fx) { fx = it; tryIt() }
            if (fx.isNotEmpty()) Box(Modifier.padding(top = 6.dp)) { Pill("No effects", quiet = true) { fx = emptySet(); tryIt() } }
            if (editing != null) Box(Modifier.padding(top = 16.dp)) {
                Pill("Delete this look", quiet = true) { ui.confirm = "Delete “${start?.name}”?" to { MyLooks.delete(editing); ui.sheet = null } }
            }
        }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { tryIt() }
}

/** How well two colours read against each other (1 … 21; 4.5 and up reads well). */
private fun contrast(a: Color, b: Color): Float {
    fun lum(c: Color): Float {
        fun ch(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }
    val l1 = lum(a); val l2 = lum(b)
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

// ───────────────────────────── Your own layout ─────────────────────────────

/** Make (or change) a layout from slots: the way round (☰ only, bottom bar, side rail, top tabs), which buttons that bar holds
 *  and in what order, the ☰ menu's side, the mini player, Now playing's arrangement and where its tools sit, and titles.
 *  Shown on the app as you go; ☰ is always kept, so nothing can be lost. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayoutMaker(ui: Ui, editing: String?) {
    val from = UiLayouts.all().firstOrNull { it.key == editing } ?: UiLayouts.current
    val before = remember { org.omarchy.music.Prefs.text(UiLayouts.PREF, UiLayouts.CLASSIC) }
    var l by remember { mutableStateOf(from.copy(name = if (editing != null && editing.startsWith("mine-")) from.name else "",
        key = if (editing != null && editing.startsWith("mine-")) editing else "draft")) }
    val slots = remember { mutableStateListOf<String>().also { it.addAll(from.slots.ifEmpty { listOf("player", "search", "music", "playlists", "menu") }) } }
    fun current() = l.copy(slots = slots.toList())
    // Tried out live: the draft is the layout in use while you work on it
    fun tryIt() { val saved = UiLayouts.save(current().copy(key = if (l.key == "draft") "mine-draft" else l.key, name = l.name.ifBlank { "My layout" })); l = l.copy(key = saved.key) }
    val close = {
        UiLayouts.delete("mine-draft")
        UiLayouts.choose(before.takeIf { k -> UiLayouts.all().any { it.key == k } } ?: UiLayouts.CLASSIC)
        ui.sheet = null
    }
    FullScreen(if (editing?.startsWith("mine-") == true) "Change your layout" else "Make your own layout", close, actions = {
        Pill("Save") {
            val keep = current().copy(key = if (l.key == "mine-draft" || l.key == "draft") "new" else l.key, name = l.name.ifBlank { "My layout" })
            UiLayouts.delete("mine-draft")
            val saved = UiLayouts.save(keep)
            Replaced.done(Favs.LAYOUTS, saved.key)
            Music.toast("Saved “${saved.name}”: it's in the Layout menu")
            ui.sheet = null
        }
    }) {
        Column(Modifier.fillMaxSize()) {
        // What it looks like, always in sight: the main screen and Now playing, changing with every choice
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            LayoutPreview(current(), if (onPhone) 210.dp else 300.dp, look = true)
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text("Started from ${from.name}. Each choice shows on the app straight away. The ☰ menu is always there (on the bar " +
                "if there is one), so every tab and feature stays a tap or two away.", style = T.sub)
            Spacer(Modifier.height(10.dp))
            // Start from any layout there is (the ready-made ones and yours), or from the one you had on, then change what you like
            fun use(p: UiLayout) {
                l = p.copy(name = l.name, key = l.key)
                slots.clear(); slots.addAll(p.slots.ifEmpty { listOf("player", "search", "music", "playlists", "menu") })
                tryIt()
            }
            Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
            ChoicePill(Favs.sorted(Favs.LAYOUTS, UiLayouts.MENU.filter { it.first != "mine-draft" && it.first != l.key }.map { it.first to "Start from: " + it.second }), "",
                group = { MenuGroups.layout(it) }, preview = { k -> UiLayouts.all().firstOrNull { it.key == k }?.let { LayoutPages(it) } }, later = onPhone, favKind = Favs.LAYOUTS, making = true) { k ->
                UiLayouts.all().firstOrNull { it.key == k }?.let { use(it) }
            }
            Replaced.Start { k -> UiLayouts.all().firstOrNull { it.key == k }?.let { p -> use(p); l = l.copy(name = p.name) } }
            // (a layout has no colours of its own: this is the layout you had on when you came here)
            Pill("Copy my layout", quiet = true) { UiLayouts.all().firstOrNull { it.key == before }?.let { use(it) } }
            Pill("Randomize") {
                val r = kotlin.random.Random
                val pick = UiLayouts.SLOTS.map { it.key }.filter { it != "menu" }.shuffled(r).take(r.nextInt(3, 7))
                slots.clear(); slots.addAll(pick + "menu")
                l = l.copy(nav = NavKind.values().random(r), menuRight = r.nextBoolean(), labels = r.nextBoolean(),
                    mini = MiniKind.values().random(r), np = NpKind.values().random(r), toolsTop = r.nextBoolean(),
                    titleCenter = r.nextBoolean(), extras = LayoutExtras.ALL.associate { it.key to it.options.random(r).first })
                tryIt()
            } }
            NameField(l.name) { l = l.copy(name = it) }
            Heading("Getting around", "How you move between screens")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NavKind.values().forEach { k -> Chip(k.label, l.nav == k) { l = l.copy(nav = k); tryIt() } }
            }
            if (l.nav != NavKind.DRAWER) {
                Heading("The bar's buttons", "Hold one and drag it to move it; tap one below to add it or take it off. ☰ is always kept")
                // (6.0, the owner's wish: dragged into place, in place of ‹ › arrows. Hold, then slide: a plain swipe
                // still scrolls the row. The mouse on the PC the same: press, hold a moment, drag.)
                var dragKey by remember { mutableStateOf<String?>(null) }
                var dragOff by remember { mutableStateOf(0f) }
                val widths = remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
                val gapPx = with(androidx.compose.ui.platform.LocalDensity.current) { 6.dp.toPx() }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    slots.toList().forEach { k ->
                        val s = UiLayouts.SLOTS.firstOrNull { it.key == k } ?: return@forEach
                        androidx.compose.runtime.key(k) {
                        val dragging = dragKey == k
                        Row(Modifier.onGloballyPositioned { widths[k] = it.size.width.toFloat() }
                            .zIndex(if (dragging) 1f else 0f)
                            .graphicsLayer { translationX = if (dragging) dragOff else 0f; val z = if (dragging) 1.08f else 1f; scaleX = z; scaleY = z }
                            .clip(R.pill).background(C.accent.copy(alpha = if (dragging) 0.34f else 0.14f))
                            .pointerInput(k) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragKey = k; dragOff = 0f },
                                    onDragEnd = { dragKey = null; dragOff = 0f; tryIt() },
                                    onDragCancel = { dragKey = null; dragOff = 0f; tryIt() },
                                    onDrag = { change, d -> change.consume(); dragOff += d.x
                                        val at = slots.indexOf(k)
                                        if (at >= 0) {
                                            val (to, off) = org.omarchy.music.DragOrderRules.step(at, dragOff, slots.map { widths[it] ?: 0f }, gapPx)
                                            if (to != at) { slots.removeAt(at); slots.add(to, k) }
                                            dragOff = off
                                        } })
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(s.ico, C.accent, 18.dp)
                            Text(s.label, style = T.tab.copy(color = C.fg), modifier = Modifier.padding(start = 6.dp))
                        }
                    } }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    UiLayouts.SLOTS.forEach { s ->
                        val on = s.key in slots
                        Chip(s.label, on) {
                            if (s.key == "menu") Music.toast("☰ stays on the bar, so the whole menu is always a tap away")
                            else if (on) slots.remove(s.key)
                            else if (slots.size >= 8 && l.nav == NavKind.BOTTOM) Music.toast("A bottom bar holds up to 8 buttons")
                            else slots.add((slots.indexOf("menu").takeIf { it >= 0 } ?: slots.size), s.key)
                            tryIt()
                        }
                    }
                }
                Toggle("Names under the icons", "Off: icons only", l.labels) { l = l.copy(labels = it); tryIt() }
            } else Toggle("☰ on the right", "The menu's button sits on the right and the menu slides in from the right", l.menuRight) {
                l = l.copy(menuRight = it); tryIt()
            }
            Heading("Mini player", "On the lists, what's playing")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniKind.values().forEach { k -> Chip(k.label, l.mini == k) { l = l.copy(mini = k); tryIt() } }
            }
            Heading("Now playing", l.np.desc)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NpKind.values().forEach { k -> Chip(k.label, l.np == k) { l = l.copy(np = k); tryIt() } }
            }
            Toggle("Tools at the top", "Now playing's lyrics, output and queue buttons above the cover instead of under the controls",
                l.toolsTop) { l = l.copy(toolsTop = it); tryIt() }
            Toggle("Centred titles", "Each screen's name in the middle of its header", l.titleCenter) { l = l.copy(titleCenter = it); tryIt() }
            // More: every finer choice, grouped (the bar, the pages, Now playing's cover and seek bar)
            LayoutExtras.ALL.groupBy { it.group }.forEach { (group, list) ->
                Heading("More: $group")
                list.forEach { e ->
                    if (e.key in setOf("railSide") && l.nav != NavKind.RAIL) return@forEach
                    if (e.key in setOf("barStyle") && l.nav != NavKind.BOTTOM) return@forEach
                    if (e.key in setOf("barFill", "active", "labelsOn", "iconSize") && l.nav !in setOf(NavKind.BOTTOM, NavKind.RAIL)) return@forEach
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(e.name, style = T.body)
                            Text(e.desc, style = T.sub)
                        }
                        ChoicePill(e.options, l.x(e.key)) { v -> l = l.copy(extras = l.extras + (e.key to v)); tryIt() }
                    }
                }
            }
            if (editing?.startsWith("mine-") == true) Box(Modifier.padding(top = 16.dp)) {
                Pill("Delete this layout", quiet = true) { ui.confirm = "Delete “${from.name}”?" to { UiLayouts.delete(editing); ui.sheet = null } }
            }
        }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) { tryIt() }
}

// ───────────────────────────── Your own theme ─────────────────────────────

/** Themes you made (6.0): kept one a line ([org.omarchy.music.ThemeSpecRules]), so backups, Sync (MadeSync) and share
 *  codes carry them; drawn as an [AppStyle] like the ready-made ones (Themes.mine). */
object MyThemes {
    const val PREF = "ui_themes_mine"
    const val DRAFT = "mytheme-draft"
    private var cacheText: String? = null
    private var cache: Map<String, AppStyle> = emptyMap()

    fun specs(): List<org.omarchy.music.ThemeSpec> = org.omarchy.music.Prefs.text(PREF).lines().mapNotNull { org.omarchy.music.ThemeSpecRules.decode(it) }
    fun spec(key: String): org.omarchy.music.ThemeSpec? = specs().firstOrNull { it.key == key }

    /** Every theme of yours, ready to draw with (worked out again only when the kept lines change). */
    fun styles(): Map<String, AppStyle> {
        val text = org.omarchy.music.Prefs.text(PREF)
        if (text != cacheText) { cache = specs().associate { it.key to style(it) }; cacheText = text }
        return cache
    }

    // The fonts the app brings (BundledFonts), each made once from its files; one that can't be read is the plain sans
    private val brought = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.text.font.FontFamily>()
    private fun deviceFont(f: String) = when (f) {
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif; "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive; else -> androidx.compose.ui.text.font.FontFamily.SansSerif }
    private fun family(f: String): androidx.compose.ui.text.font.FontFamily =
        org.omarchy.music.BundledFonts.of(f)?.let { b ->
            brought.getOrPut(f) { runCatching { broughtFont(org.omarchy.music.BundledFonts.files(b)) }.getOrNull() ?: deviceFont(f) }
        } ?: androidx.compose.ui.text.font.FontFamily.SansSerif
    private fun fontKey(f: androidx.compose.ui.text.font.FontFamily) = when (f) {
        androidx.compose.ui.text.font.FontFamily.Serif -> "serif"; androidx.compose.ui.text.font.FontFamily.Monospace -> "mono"
        androidx.compose.ui.text.font.FontFamily.Cursive -> "cursive"
        else -> brought.entries.firstOrNull { it.value === f }?.key ?: "sans" }
    private val CARD_KEYS = mapOf("none" to CardStyle.NONE, "soft" to CardStyle.SOFT, "glass" to CardStyle.GLASS, "outline" to CardStyle.OUTLINE, "raised" to CardStyle.RAISED)

    /** What a theme of yours is like, in a few words (its line in the Theme menu). */
    fun describe(s: org.omarchy.music.ThemeSpec): String {
        val R = org.omarchy.music.ThemeSpecRules
        val type = R.FONTS.first { it.first == s.font }.second.lowercase() + " type" +
            (if (s.titleFont != s.font) ", " + R.FONTS.first { it.first == s.titleFont }.second.lowercase() + " titles" else "") +
            (if (s.titleItalic) " in italics" else "")
        val corners = when { s.card <= 2f -> "square corners"; s.card >= 24f -> "big round corners"; else -> "soft corners" }
        val cards = if (s.cards == "none") "no cards" else R.CARDS.first { it.first == s.cards }.second.lowercase() + " cards"
        val room = when { s.space >= 1.3f -> ", lots of room"; s.space <= 0.8f -> ", packed close"; else -> "" }
        return "Yours: $type, $corners, $cards$room"
    }

    fun style(s: org.omarchy.music.ThemeSpec): AppStyle = AppStyle(s.name.ifBlank { "My theme" }, describe(s),
        small = s.small.dp, card = s.card.dp, big = s.big.dp, pill = if (s.pill < 0f) null else s.pill.dp,
        font = family(s.font), titleFont = family(s.titleFont), weightShift = s.weight, textScale = s.text, titleScale = s.title,
        space = s.space, art = s.art, icon = s.icon, cards = CARD_KEYS[s.cards] ?: CardStyle.NONE, border = s.border, line = s.line,
        lineWidth = s.lineWidth.dp, dashed = s.dashed, quiet = s.quiet, titleItalic = s.titleItalic, tracking = s.tracking, titleTracking = s.titleTracking)

    /** Any theme as one of yours to start from: yours as it is, a ready-made one with all its choices. */
    fun specOf(key: String, newKey: String, name: String): org.omarchy.music.ThemeSpec {
        spec(key)?.let { return it.copy(key = newKey, name = name) }
        val a = Themes.of(key) ?: Themes.ALL.getValue(Themes.STANDARD)
        return org.omarchy.music.ThemeSpecRules.tidy(org.omarchy.music.ThemeSpec(newKey, name,
            small = a.small.value, card = a.card.value, big = a.big.value, pill = a.pill?.value ?: -1f,
            font = fontKey(a.font), titleFont = fontKey(a.titleFont), titleItalic = a.titleItalic, weight = a.weightShift,
            text = a.textScale, title = a.titleScale, tracking = a.tracking, titleTracking = a.titleTracking,
            space = a.space, art = a.art, icon = a.icon, cards = CARD_KEYS.entries.first { it.value == a.cards }.key,
            border = a.border, line = a.line, lineWidth = a.lineWidth.value, dashed = a.dashed, quiet = a.quiet))
    }

    /** Keeps one of yours (a new one gets its own key). */
    fun save(s: org.omarchy.music.ThemeSpec): org.omarchy.music.ThemeSpec {
        val keyed = if (s.key.startsWith(Themes.MINE_PREFIX) && s.key != "${Themes.MINE_PREFIX}new") s
            else s.copy(key = Themes.MINE_PREFIX + System.currentTimeMillis().toString(36))
        val rest = specs().filter { it.key != keyed.key }
        org.omarchy.music.Prefs.setText(PREF, (rest + keyed).joinToString("\n") { org.omarchy.music.ThemeSpecRules.encode(it) })
        return keyed
    }
    fun delete(key: String) {
        MadeSync.forget(key)
        org.omarchy.music.Prefs.setText(PREF, specs().filter { it.key != key }.joinToString("\n") { org.omarchy.music.ThemeSpecRules.encode(it) })
        if (org.omarchy.music.Prefs.text(Themes.PREF) == key) org.omarchy.music.Prefs.setText(Themes.PREF, Themes.STANDARD)
    }
}

/** Make (or change) a theme: every choice a theme has, its corners, type, spacing, cards and lines, tried on the whole
 *  app as you go (and in the preview at the top). Save keeps it in the Theme menu; going back puts back the theme you had. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeMaker(ui: Ui, editing: String?) {
    val R = org.omarchy.music.ThemeSpecRules
    val mine = editing?.let { MyThemes.spec(it) }
    val before = remember { org.omarchy.music.Prefs.text(Themes.PREF, Themes.STANDARD) }
    val fromKey = editing ?: before
    val fromName = Themes.of(fromKey)?.name ?: "Standard"
    var s by remember { mutableStateOf(MyThemes.specOf(fromKey, MyThemes.DRAFT, mine?.name ?: "")) }
    // Tried out live, a moment after each change: the draft is the theme in use while you work on it
    androidx.compose.runtime.LaunchedEffect(s) {
        kotlinx.coroutines.delay(120)
        MyThemes.save(s.copy(key = MyThemes.DRAFT, name = s.name.ifBlank { "My theme" }))
        org.omarchy.music.Prefs.setText(Themes.PREF, MyThemes.DRAFT)
    }
    val close = {
        MyThemes.delete(MyThemes.DRAFT)
        org.omarchy.music.Prefs.setText(Themes.PREF, before.takeIf { Themes.known(it) && it != MyThemes.DRAFT } ?: Themes.STANDARD)
        ui.sheet = null
    }
    FullScreen(if (mine != null) "Change your theme" else "Make your own theme", close, actions = {
        Pill("Save") {
            val saved = MyThemes.save(s.copy(key = editing ?: "${Themes.MINE_PREFIX}new", name = s.name.ifBlank { "My theme" }))
            MyThemes.delete(MyThemes.DRAFT)
            org.omarchy.music.Prefs.setText(Themes.PREF, saved.key)
            Replaced.done(Favs.THEMES, saved.key)
            Music.toast("Saved “${saved.name}”: it's in the Theme menu, under Yours")
            ui.sheet = null
        }
    }) {
        Column(Modifier.fillMaxSize()) {
        // What it looks like, always in sight (the whole app is in it too)
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) { ThemePages(MyThemes.DRAFT) }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            Text("Started from $fromName. A theme is how the app is drawn, whatever its colours: corners, type, spacing, cards and lines. " +
                "Each choice shows on the whole app straight away; going back without saving puts your theme back.", style = T.sub)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ChoicePill(Favs.sorted(Favs.THEMES, Themes.menu().filter { it.first != MyThemes.DRAFT && it.first != editing }.map { it.first to "Start from: " + it.second }), "",
                    group = { MenuGroups.theme(it) }, preview = { ThemePages(it) }, later = onPhone, favKind = Favs.THEMES, making = true) { k ->
                    s = MyThemes.specOf(k, s.key, s.name)
                }
                Replaced.Start { k -> s = MyThemes.specOf(k, s.key, Themes.menu().firstOrNull { it.first == k }?.second ?: s.name) }
                Pill("Copy my theme", quiet = true) { s = MyThemes.specOf(before.takeIf { it != MyThemes.DRAFT } ?: Themes.STANDARD, s.key, s.name) }
                Pill("Randomize") { s = R.random(s.key, s.name, kotlin.random.Random) }
                Pill("Standard", quiet = true) { s = MyThemes.specOf(Themes.STANDARD, s.key, s.name) }
            }
            NameField(s.name) { s = s.copy(name = it) }
            fun pct(v: Float) = "${(v * 100f).toInt()}%"
            fun dp(v: Float) = "${v.toInt()} dp"
            fun two(v: Float) = (kotlin.math.round(v * 100f) / 100f).toString()
            fun rng(k: String) = R.RANGES.getValue(k).let { it.first..it.second }

            Heading("Corners", "How round things are: 0 is square")
            SliderLine("Small things", s.small, rng("small"), dp(s.small)) { s = s.copy(small = it) }
            SliderLine("Cards", s.card, rng("card"), dp(s.card)) { s = s.copy(card = it) }
            SliderLine("Sheets", s.big, 0f..50f, dp(s.big)) { s = s.copy(big = it) }
            Toggle("Fully round buttons", "Chips and buttons with round ends; off: their own corner", s.pill < 0f) { s = s.copy(pill = if (it) -1f else 8f) }
            if (s.pill >= 0f) SliderLine("Buttons", s.pill, 0f..30f, dp(s.pill)) { s = s.copy(pill = it) }

            Heading("Type", "The letters: their font, weight, size and spacing")
            Text("Font", style = T.body.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                R.FONTS.forEach { (k, n) -> Chip(n, s.font == k) { s = s.copy(font = k) } }
            }
            Text("Titles' font", style = T.body.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                R.FONTS.forEach { (k, n) -> Chip(n, s.titleFont == k) { s = s.copy(titleFont = k) } }
            }
            Toggle("Titles in italics", "Screen names, song titles and headings slanted", s.titleItalic) { s = s.copy(titleItalic = it) }
            SliderLine("Weight", s.weight.toFloat(), -300f..300f, when { s.weight > 0 -> "+${s.weight}"; s.weight < 0 -> "${s.weight}"; else -> "As is" }) {
                s = s.copy(weight = (kotlin.math.round(it / 100f) * 100f).toInt()) }
            SliderLine("Text size", s.text, rng("text"), pct(s.text)) { s = s.copy(text = it) }
            SliderLine("Title size", s.title, rng("title"), pct(s.title)) { s = s.copy(title = it) }
            SliderLine("Letter spacing", s.tracking, rng("tracking"), if (s.tracking == 0f) "None" else two(s.tracking)) { s = s.copy(tracking = if (kotlin.math.abs(it) < 0.004f) 0f else it) }
            SliderLine("Titles' spacing", s.titleTracking, rng("titleTracking"), if (s.titleTracking == 0f) "None" else two(s.titleTracking)) {
                s = s.copy(titleTracking = if (kotlin.math.abs(it) < 0.004f) 0f else it) }
            SliderLine("Small text strength", s.quiet, rng("quiet"), if (kotlin.math.abs(s.quiet - 1f) < 0.03f) "As is" else pct(s.quiet)) {
                s = s.copy(quiet = if (kotlin.math.abs(it - 1f) < 0.03f) 1f else it) }
            Text("The small text under the names: artists, plays, times and notes. Higher is bolder and brighter, lower is fainter. Song titles stay as they are.", style = T.sub)

            Heading("Spacing and sizes", "Room around things, and how big covers and buttons are")
            SliderLine("Room", s.space, rng("space"), pct(s.space)) { s = s.copy(space = it) }
            SliderLine("Covers", s.art, rng("art"), pct(s.art)) { s = s.copy(art = it) }
            SliderLine("Icon buttons", s.icon, rng("icon"), pct(s.icon)) { s = s.copy(icon = it) }

            Heading("Cards and lines", "What each row and tile sits on, and the lines between them")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                R.CARDS.forEach { (k, n) -> Chip(n, s.cards == k) { s = s.copy(cards = k) } }
            }
            SliderLine("Frames", s.border, rng("border"), if (s.border < 0.05f) "None" else pct(s.border)) { s = s.copy(border = if (it < 0.05f) 0f else it) }
            SliderLine("Lines", s.line, rng("line"), if (s.line < 0.05f) "None" else pct(s.line)) { s = s.copy(line = if (it < 0.05f) 0f else it) }
            SliderLine("Line thickness", s.lineWidth, rng("lineWidth"), two(s.lineWidth) + " dp") { s = s.copy(lineWidth = it) }
            Toggle("Dotted lines", "The lines between rows dashed", s.dashed) { s = s.copy(dashed = it) }

            if (mine != null) Box(Modifier.padding(top = 16.dp)) {
                Pill("Delete this theme", quiet = true) { ui.confirm = "Delete “${mine.name}”?" to { MyThemes.delete(mine.key); close() } }
            }
        }
        }
    }
}

// ───────────────────────────── Your own visualizer ─────────────────────────────

/** Make a visualizer style (from a built-in one, drawn your way) or a colour blend, with a live preview of the music. */
@OptIn(ExperimentalLayoutApi::class)
/** Test it with a song: what's playing (play and pause), and Play a song… to find one live, in your music or on a
 *  service, and play it right here, so the preview above moves with it while you shape the visualizer. */
@Composable
private fun TestSong() {
    var open by remember { mutableStateOf(false) }
    var where by remember { mutableStateOf(if (Music.searchIn in org.omarchy.music.SEARCH_IN && Music.searchIn != "genius") Music.searchIn else "local") }
    var q by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<org.omarchy.music.Track>>(emptyList()) }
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
            if (key == "local") org.omarchy.music.localMatches(Music.mySongs(), text).songs
            else {
                val src = Music.sources[key] ?: error("${org.omarchy.music.SOURCES[key] ?: key} isn't connected yet")
                if (!src.signedIn && key in setOf("tidal", "spotify", "apple", "deezer")) error("connect ${org.omarchy.music.SOURCES[key]} in Settings first")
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
                ChoicePill(org.omarchy.music.SEARCH_IN.toList().filter { it.first != "genius" }, where, prefix = "In ") { where = it }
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

// ───────────────────────────── In Settings › Personalization ─────────────────────────────

/** The makers' lines: make your own look, layout or visualizer, and change or delete the ones you made. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MakerLines(ui: Ui) {
    InfoRow("Make your own", "Looks, themes, layouts and visualizers of your own, kept with your settings (backups and Sync carry them).\n\n" +
        "What you make is in its own menu (Look, Layout, the visualizer menus, Wrapped's Style, the Lyrics card's Style): hold it or tap its \u22EF " +
        "(right-click on the PC) to edit, favourite or delete it.\n\n" +
        "Colours: above every colour in these makers is a small paintbrush. Choose preset opens the colour library (Colours, Blends and Custom); " +
        "Save preset keeps that colour under Custom, where every colour list has it. New colour makes one from scratch. A blend stays a blend " +
        "where there is room for several colours (a visualizer, a background's fade, Wrapped's slides); where there is room for one, its main colour is used.\n\n" +
        "Ready-made ones can be edited too: Edit in a ready-made choice's ⋯ opens it in its maker. Saved, your edit takes its place in the lists " +
        "(and in the presets that use it); delete yours and the ready-made one is back.\n\n" +
        "Copy to… (a preset's, lyrics card's, Wrapped style's or scene's ⋯) copies it to another kind: a preset, a scene for a colour or an energy, " +
        "a lyrics card, a Wrapped style or a sound clip's style.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("New look") { ui.makerEdit = null; ui.sheet = "lookmaker" }
        Pill("New layout") { ui.makerEdit = null; ui.sheet = "layoutmaker" }
        Pill("New theme") { ui.makerEdit = null; ui.sheet = "thememaker" }
        Pill("New visualizer") { ui.makerEdit = null; ui.sheet = "vismaker" }
        Pill("New Wrapped") { ui.makerEdit = null; ui.sheet = "wrapmaker" }
        Pill("New lyrics card") { ui.makerEdit = null; ui.sheet = "cardmaker" }
        Pill("New colour") { ui.makerEdit = null; ui.sheet = "colourmaker" }
    }
    // Share: anything from these menus as a code (ShareCodes), and a code pasted here
    var pasted by remember { mutableStateOf("") }
    InfoRow("Share", "Anything in these menus can go to someone (or to your other device) as a code, one line of text. To get a code: open a menu " +
        "(Look, Theme, Layout, Effects, a visualizer menu, Wrapped style, Lyrics card style, Presets), hold a choice or tap its \u22EF (right-click on " +
        "the PC) and tap Copy code. For several at once: Select several, tick them, Copy codes. A preset goes whole, with the look, layout, " +
        "visualizers and the rest it uses. To use a code someone sent: paste it under Share and tap Add. A code holds only those choices, nothing about you.")
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("Copy everything on now", quiet = true) { ShareCodes.copySetup() }
        Pill("Copy my effects", quiet = true) { ShareCodes.copyEffects() }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field(pasted, "Paste a code (RadonShare:…)") { pasted = it } }
        Pill("Add") {
            val did = ShareCodes.add(pasted)
            if (did == null) Music.toast("That isn't a share code: one starts with RadonShare: (copy all of it)") else { pasted = ""; Music.toast(did) }
        }
    }
}

// ───────────────────────────── Personalization presets ─────────────────────────────

/** Your Personalization presets: everything picked on the Personalization tab at once (look, theme, layout, the looks'
 *  own effects or the effects you picked and their colours, the Now playing look while nothing plays and Now playing's
 *  visualizer), saved under a name and put back with one tap. Kept with the app's settings, one a line
 *  (key|name|look|theme|layout|own|effects|np fallback|np visualizer), so backups and Sync carry them. */
object MyPresets {
    const val PREF = "my_presets"
    class Preset(val key: String, val name: String, val look: String, val theme: String, val layout: String,
                 val own: Boolean, val fx: String, val npFallback: String, val npVis: String,
                 val dual: Boolean = false, val npBottom: String = "", val wrapped: String = "", val card: String = "",
                 val visColor: String = "",
                 /** (8.2) one of yours made from a scene: that scene's row key ("d:Embers", "c:s3"), which it follows. */
                 val from: String = "",
                 /** Vibrancy, the visualizers' strength and their own colours, the clip style (null: saved before a preset held them). */
                 val more: org.omarchy.music.PresetMoreRules.More? = null) {
        val mine get() = key.startsWith("mypreset-")
    }

    /** 90 ready-made presets, each a whole matching setup: a look and theme, a layout, effects, Now playing's visualizer
     *  (Dual: one in the middle, one along the bottom) and its colour, Wrapped's style and the lyrics card's style. */
    private fun b(n: Int, name: String, look: String, theme: String, layout: String, fx: String, vis: String, bottom: String,
                  wrapped: String, card: Int, color: String) =
        Preset("preset-$n", name, look, theme, layout, false, fx.replace(",", ";"), "apple-dark", vis, bottom.isNotEmpty(), bottom,
            wrapped, "card-$card", color)
    // (8.0: twenty-five of the first ninety were given the newer effects that fit them: the ocean, the trees, wind, the places and nights out)
    val BUILT: List<Preset> = listOf(
        // Follows the cover: the Now playing look, and with it a scene from each song's cover (CoverScene), on the Glass
        // theme (see-through cards over the cover's colours). The layout named here is never put on: yours stays.
        Preset(CoverScene.PRESET, "Follows the cover", Looks.NOW_PLAYING, "glass", UiLayouts.CLASSIC, false, "", "apple-dark", "ring", true, "wave",
            "look", LyricsCards.NOW, "cover"),
        // Glass cover: the Now playing look with the cover itself blurred behind the whole app, on the Frosted pills theme
        // (see-through pills and cards). Your visualizers and layout stay as they are; effects and a visualizer round the cover are cleared (8.2.2).
        Preset(CoverScene.GLASS_PRESET, "Glass cover", Looks.NOW_PLAYING, "frosted", UiLayouts.CLASSIC, false, "", "apple-dark", "ring", true, "wave",
            "look", LyricsCards.NOW, "cover"),
        b(1, "Midnight drive", "neon-retrowave", "glass", "classic", "grid,sun,twinkle", "sunburst", "skyline", "pink", 1, "synthwave"),
        b(2, "Northern lights", "nord", "rounded", "tabbar", "aurora,twinkle,constellation", "ring", "aurora", "green", 2, "aurora"),
        b(3, "Golden hour", "sunset", "elegant", "classic", "sunbeams,embers,meadow", "sunburst", "hills", "gold", 3, "sunset"),
        b(4, "Cherry blossom", "sakura", "playful", "tabbar", "blossomtree,petals,bokeh", "flower", "grass", "pink", 4, "candy"),
        b(5, "Deep ocean", "deepsea", "glass", "rail", "ocean,bubbles,moon", "ripples", "tides", "blue", 5, "ocean"),
        b(6, "Misty woods", "forest", "minimal", "zen", "pines,fog,wind", "iris", "grass", "green", 6, "forest"),
        b(7, "Desert mirage", "terracotta", "flat", "magazine", "mesas,dunes,eveningsun", "radar", "hills", "orange", 7, "sunset"),
        b(8, "Old TV", "mono", "retro", "classic", "crt,scanlines,grain", "lissajous", "", "mono", 8, "silver"),
        b(9, "Code rain", "matrix", "sharp", "compactrail", "digital,scanlines", "matrix", "", "green", 9, "acid"),
        b(10, "Cotton candy", "bubblegum", "playful", "tabbar", "bubbles,sparkle", "heart", "bounce", "pink", 10, "pastel"),
        b(11, "Thunderstorm", "slate", "outline", "rail", "rain,lightning,clouds,raindrops", "pulse", "rain", "blue", 11, "ice"),
        b(12, "First snow", "arctic", "roomy", "toptabs", "snowpeaks,snow", "iris", "needles", "white", 12, "ice"),
        b(13, "Galaxy quest", "neon-ultraviolet", "glass", "stage", "spiral,nebula,twinkle", "galaxy", "echoes", "purple", 13, "galaxy"),
        b(14, "Lava lamp", "ember", "bold", "classic", "lava,embers", "vortex", "flames", "orange", 14, "magma"),
        b(15, "Notebook", "paper", "lighttype", "magazine", "graph,grain", "steps", "", "paper", 15, "silver"),
        b(16, "Comic book", "lemonade", "bold", "headline", "halftone,burst", "sunburst", "blocks", "classic", 16, "neonpop"),
        b(17, "Vaporwave", "vaporwave", "glass", "dock", "grid,prism", "kaleido", "terrain", "cyan", 17, "synthwave"),
        b(18, "Firefly meadow", "olive", "rounded", "zen", "meadow,fireflies", "particles", "grass", "lime", 18, "forest"),
        b(19, "Love letter", "rose", "elegant", "classic", "hearts,bokeh", "heart", "ribbon", "pink", 19, "candy"),
        b(20, "Concert night", "neon-rave", "bold", "stage", "spotlight,lasershow,crowd,confetti", "off", "", "neon", 20, "neonpop"),
        b(21, "Circuit", "neon-hologram", "sharp", "studio", "circuit,glitch", "atom", "dots", "cyan", 21, "ice"),
        b(22, "Autumn walk", "coffee", "cards", "classic", "autumntree,leaves,wind", "sunflower", "hills", "orange", 22, "goldleaf"),
        b(23, "Moonlight", "midnight", "minimal", "zen", "moonpath,clouds,twinkle", "ring", "wave", "white", 23, "twilight"),
        b(24, "Hyperspace", "contrast", "flat", "cover", "warp,comets", "tunnel", "needles", "white", 24, "silver"),
        b(25, "Cabin fire", "crimson", "cards", "thumb", "plaid,campfire,embers", "vinyl", "flames", "red", 25, "fire"),
        b(26, "Polka pop", "peach", "playful", "tabbar", "polka,confetti", "polygons", "capsules", "pink", 26, "pastel"),
        b(27, "Neon frame", "neon-acid", "outline", "compactrail", "frame,hexagons", "honeycomb", "dotbars", "lime", 27, "acid"),
        b(28, "Contours", "mint", "minimal", "magazine", "topo", "ripples", "curtain", "green", 28, "mint"),
        b(29, "Meteor night", "neon-nebula", "glass", "stage", "meteors,constellation,twinkle", "starfield", "echoes", "purple", 29, "galaxy"),
        b(30, "Dream orbs", "lavender", "rounded", "dock", "orbs,drift,sparkle", "orbits", "bubbles", "purple", 30, "twilight"),
        // 4.0.14: thirty more, each built on one of the thirty new looks with its own effect, a new theme and layout, two of
        // the new visualizers in the look's own colour blend, and the Wrapped style and lyrics card made to match
        b(31, "Cathedral", "stainedglass", "cutglass", "songfirst", "sunbeams", "rosewindow", "glasstiles", "wrap-stainedglass", 31, "stainedglass"),
        b(32, "Old penny", "patina", "calm", "railpill", "patina", "target", "pipes", "wrap-patina", 32, "patina"),
        b(33, "Drawing office", "blueprint", "ledger", "sounddesk", "draft", "compass", "draftbars", "wrap-blueprint", 33, "blueprint"),
        b(36, "Design school", "bauhaus", "brutal", "twobuttons", "shapes", "target", "shards", "wrap-bauhaus", 36, "bauhaus"),
        b(38, "Reef dive", "coralreef", "bubble", "explorer", "coral,caustics", "anemone", "coralbars", "wrap-coralreef", 38, "coralreef"),
        b(39, "Honey jar", "amber", "storybook", "playlistbar", "drops", "whirlpool", "", "wrap-amber", 39, "amber"),
        b(40, "Calligraphy", "inkwash", "hairline", "rightpill", "blots", "enso", "inkstrokes", "wrap-inkwash", 40, "inkwash"),
        b(41, "Blue jeans", "denim", "dotted", "pinnedbar", "weave", "stringart", "stitches", "wrap-denim", 41, "denim"),
        b(42, "Opening night", "velvet", "poster", "centrestage", "drapes", "beacon", "lanternrow", "wrap-velvet", 42, "velvet"),
        b(43, "Ice cave", "glacier", "whisper", "playerontop", "icicles,cave", "crystal", "shards", "wrap-glacier", 43, "glacier"),
        b(44, "Volcano glass", "obsidian", "slab", "sidebyside", "facets,volcano,beat-lava", "off", "", "wrap-obsidian", 44, "obsidian"),
        b(45, "Fruit stand", "tropical", "sticker", "albumsfirst", "slices", "pinwheel", "toadstools", "wrap-tropical", 45, "tropical"),
        b(46, "Fairground", "carnival", "bigbuttons", "djbooth", "bunting,ferris", "pinwheel", "pennants", "wrap-carnival", 46, "carnival"),
        b(47, "Paper folds", "origami", "notched", "searchfirst", "cranes", "kite", "shards", "wrap-origami", 47, "origami"),
        b(48, "Museum", "marble", "novel", "librarytabs", "veins", "compass", "pipes", "wrap-marble", 48, "marble"),
        b(50, "Royal garden", "peacock", "capsule", "moodtabs", "shimmer", "peacockfan", "lanternrow", "wrap-peacock", 50, "peacock"),
        b(51, "Harbour light", "lighthouse", "ruled", "topdeck", "lighthouse,harbour", "beacon", "stitches", "wrap-lighthouse", 51, "lighthouse"),
        b(52, "Tea ceremony", "teahouse", "gallery", "rightbar", "vapour,pagoda", "enso", "inkstrokes", "wrap-teahouse", 52, "teahouse"),
        b(53, "Colouring book", "crayon", "sticker", "baronly", "scribbles", "kite", "abacus", "wrap-crayon", 53, "crayon"),
        b(54, "Lantern night", "lanternfest", "frosted", "singalong", "lanterns,stringlights", "lotus", "lanternrow", "wrap-lanternfest", 54, "lanternfest"),
        b(55, "Player two", "cartridge", "console", "statsrail", "pixels", "target", "glasstiles", "wrap-cartridge", 55, "cartridge"),
        b(56, "Fairy ring", "glowshroom", "monoround", "collector", "spores", "anemone", "toadstools", "wrap-glowshroom", 56, "glowshroom"),
        b(57, "Moonstone", "opal", "listfirst", "everything", "shimmer", "crystal", "pianokeys", "wrap-opal", 57, "opal"),
        b(58, "Shipyard", "foundry", "dense", "widescreen", "rivets", "stringart", "pipes", "wrap-foundry", 58, "foundry"),
        b(59, "Wine cellar", "plumwine", "zine", "statsdesk", "eddy", "whirlpool", "pipes", "wrap-plumwine", 59, "plumwine"),
        b(60, "Windy day", "kitesky", "ticket", "filecabinet", "kites,wind", "kite", "pennants", "wrap-kitesky", 60, "kitesky"),
        // 4.5.4: thirty more, one for each Music scene: its look, effects that move to the music, a visualizer round the
        // cover (Around the cover) with another along the bottom, and its own colours
        b(61, "Smoky jazz", "scene-jazz", "elegant", "nightstand", "beat-spots,beat-orbs,grain", "ar-glow", "curtain", "look", 3, "amber"),
        b(62, "Delta blues", "scene-blues", "novel", "sidebyside", "beat-wave,beat-stars", "ar-wave", "tides", "look", 5, "ocean"),
        b(63, "Mosh pit", "scene-punk", "brutal", "bigtype", "beat-tremor,beat-flash", "ar-spikes", "blocks", "pink", 7, "neonpop"),
        b(64, "Thunder riff", "scene-metal", "sharp", "stage", "beat-bolt,beat-glow", "ar-lightning", "flames", "red", 9, "fire"),
        b(65, "Island time", "scene-reggae", "rounded", "zen", "beat-orbs,beat-bubbles,beach,sunset", "ar-ripples", "", "look", 11, "forest"),
        b(66, "Block party", "scene-hiphop", "bold", "djbooth", "beat-speakers,beat-confetti", "ar-bars", "towers", "gold", 13, "goldleaf"),
        b(67, "Study session", "scene-lofi", "calm", "songfirst", "beat-stars,rain", "ar-halo", "rain", "look", 15, "twilight"),
        b(68, "Mirror ball", "scene-disco", "playful", "centrestage", "beat-disco,beat-flash,dancefloor,mirrorball", "ar-sparkle", "dotbars", "purple", 17, "neonpop"),
        b(69, "Get down", "scene-funk", "poster", "headline", "beat-confetti", "ar-dots", "bounce", "orange", 19, "sunset"),
        b(70, "Idol stage", "scene-kpop", "bubble", "playerontop", "beat-confetti,beat-spots,stage", "ar-petals", "pianokeys", "look", 21, "pastel"),
        b(71, "Back porch", "scene-country", "ruled", "bottomclassic", "fireflies,stringlights", "ar-beads", "grass", "look", 23, "amber"),
        b(72, "Garage tape", "scene-grunge", "dotted", "compactrail", "beat-glow,grain,scanlines", "ar-shadow", "stitches", "look", 25, "moss"),
        b(73, "Velvet crypt", "scene-goth", "whisper", "nightstand", "beat-heart,fog", "ar-heart", "pipes", "look", 27, "velvet"),
        b(74, "Warehouse", "scene-techno", "minimal", "sounddesk", "beat-flash,beat-lasers", "ar-neon", "needles", "cyan", 29, "ice"),
        b(75, "Main room", "scene-house", "capsule", "dock", "beat-lasers,beat-spots,crowd", "ar-rays", "", "gold", 31, "synthwave"),
        b(76, "Euphoria", "scene-trance", "glass", "cover", "beat-aurora,beat-stars", "ar-corona", "aurora", "blue", 33, "aurora"),
        b(77, "Jungle pressure", "scene-dnb", "slab", "railpill", "beat-grid,beat-sparks", "ar-march", "terrain", "green", 35, "acid"),
        b(78, "The drop", "scene-dubstep", "cutglass", "stage", "beat-rings,beat-bolt", "ar-burst", "blocks", "purple", 37, "galaxy"),
        b(79, "Drift", "scene-ambient", "airy", "zen", "beat-blobs,beat-fireflies", "ar-echo", "hills", "look", 39, "jade"),
        b(80, "Front row", "scene-classical", "gallery", "magazine", "beat-fireflies,sheen", "ar-fine", "pianokeys", "look", 41, "goldleaf"),
        b(81, "Grand finale", "scene-opera", "elegant", "stage", "beat-frame,beat-fireworks,crowd", "ar-ribbon", "curtain", "gold", 43, "velvet"),
        b(82, "Late night soul", "scene-soul", "roomy", "nightstand", "beat-fog,beat-orbs", "ar-glow", "lanternrow", "look", 45, "sunset"),
        b(83, "Sunday choir", "scene-gospel", "storybook", "singalong", "beat-burst,rays", "ar-corona", "pennants", "look", 47, "amber"),
        b(84, "Ipanema", "scene-bossa", "lighttype", "sidebyside", "beat-bloom,petals,sunsetsea,wind", "ar-petals", "wave", "look", 49, "tropical"),
        b(85, "Tablao", "scene-flamenco", "sharp", "headline", "beat-fireworks,beat-glow", "ar-flames", "flames", "red", 51, "magma"),
        b(86, "Lagos nights", "scene-afrobeat", "bold", "playlistbar", "beat-fountain,beat-confetti", "ar-blocks", "bounce", "gold", 53, "sunset"),
        b(87, "Salsa caliente", "scene-salsa", "playful", "djbooth", "beat-comets,beat-flash", "ar-twinwave", "ribbon", "orange", 55, "fire"),
        b(88, "Orbit", "scene-spacerock", "console", "explorer", "beat-radar,warp", "ar-orbits", "dots", "blue", 57, "galaxy"),
        b(89, "High score", "scene-chiptune", "console", "statsrail", "pixels", "ar-march", "capsules", "green", 58, "neonpop"),
        b(90, "Tokyo night drive", "scene-citypop", "frosted", "rightpill", "beat-sparks,skyline", "ar-spectrum", "skyline", "pink", 59, "synthwave"),
    ) + PRESETS8   // 8.0: a hundred more (Content8.kt)

    /** Goes up each time a preset is put on, so the tab's lines show the new choices. */
    var applied by mutableStateOf(0)
    /** The preset being edited: picked, then changed on the tab, then saved over with Save changes. */
    var editing by mutableStateOf<String?>(null)

    private fun clean(s: String) = s.replace('|', '/').replace('\n', ' ')
    private fun encode(p: Preset) = listOf(p.key, clean(p.name), p.look, p.theme, p.layout, if (p.own) "1" else "0",
        clean(p.fx), p.npFallback, p.npVis, if (p.dual) "1" else "0", p.npBottom, p.wrapped, p.card, p.visColor).joinToString("|") +
        (if (p.from.isEmpty() && p.more == null) "" else "|" + clean(p.from)) + (p.more?.let { "|" + org.omarchy.music.PresetMoreRules.write(it).joinToString("|") } ?: "")

    /** A preset as the line it is kept in (a share code carries it). */
    fun line(p: Preset): String = encode(p)
    /** The same for a share code: without your sizes, which are for your screens and not for theirs. */
    fun shareLine(p: Preset): String = org.omarchy.music.PresetMoreRules.withoutSizes(encode(p))
    /** Yours, kept with the app's settings. */
    const val DONE_82 = "presets82_done"
    fun mine(): List<Preset> {
        // (8.2, once on each device) the presets you made from scenes before one remembered its scene: one on the Now
        // playing look with a scene's name follows that scene from now on
        if (!Prefs.on(DONE_82)) runCatching {
            Prefs.set(DONE_82, true)
            val list = stored()
            if (list.any { it.look == Looks.NOW_PLAYING && !it.own && it.from.isEmpty() }) {
                val yours = SceneBook.mine()
                val next = list.map { p -> if (p.look != Looks.NOW_PLAYING || p.own || p.from.isNotEmpty()) p else {
                    val key = yours.firstOrNull { it.name == p.name }?.key
                        ?: org.omarchy.music.CoverSceneRules.ALL.firstOrNull { it.name == p.name }?.let { org.omarchy.music.SceneBookRules.defaultKey(it.name) }
                    if (key == null) p else Preset(p.key, p.name, p.look, p.theme, p.layout, p.own, p.fx, p.npFallback, p.npVis, p.dual, p.npBottom, p.wrapped, p.card, p.visColor, key, p.more) } }
                Prefs.setText(PREF, next.joinToString("\n") { encode(it) })
            }
        }
        return stored()
    }
    private fun stored(): List<Preset> = Prefs.text(PREF).lines().mapNotNull { l -> runCatching { val f = l.split("|")
        Preset(f[0], f[1], f[2], f[3], f[4], f[5] == "1", f[6], f[7], f[8], f.getOrNull(9) == "1", f.getOrElse(10) { "" },
            f.getOrElse(11) { "" }, f.getOrElse(12) { "" }, f.getOrElse(13) { "" }, f.getOrElse(14) { "" }, org.omarchy.music.PresetMoreRules.read(f.drop(org.omarchy.music.PresetMoreRules.AT))) }.getOrNull() }
    /** The ready-made ones, then yours. */
    fun all(): List<Preset> = BUILT.map { edited(it) } + mine().map { followed(it) }
    /** A scene's effects and visualizers as a preset keeps them: (effects, visualizer, Dual, bottom). */
    private fun sceneParts(s: org.omarchy.music.CoverSceneRules.Scene): List<Any> {
        val fx = ((if (s.stars) listOf("stars") else emptyList()) + s.fx).joinToString(";")
        // (a scene of your own with None in a place: the preset has only the other visualizer, or none; one round the cover's edge stays that)
        val t = org.omarchy.music.PresetVisRules.join(s.middle ?: s.around, s.below, "")
        return listOf(fx, t.now, t.dual, if (t.dual) t.bottom else "")
    }
    /** (8.2) One of yours made from a scene follows that scene: its effects and visualizers are the scene's as it is
     *  now, until the preset itself is saved over. The scene gone: the preset stays as it last was. */
    private fun followed(p: Preset): Preset {
        if (p.from.isEmpty()) return p
        val s = runCatching { org.omarchy.music.SceneBookRules.sceneOf(p.from, SceneBook.mine())?.first }.getOrNull() ?: return p
        val (fx, vis, dual, bottom) = sceneParts(s)
        return Preset(p.key, p.name, p.look, p.theme, p.layout, p.own, fx as String, p.npFallback, vis as String, dual as Boolean, bottom as String, p.wrapped, p.card, p.visColor, p.from,
            p.more?.copy(one = null, part = null, bottom = null))   // (its visualizers and their colour are the scene's)
    }
    /** A ready-made preset as it came (null: not one of them). */
    fun raw(key: String): Preset? = BUILT.firstOrNull { it.key == key }
    /** A ready-made preset with your edit of it (PresetEdits): its effects and Now playing's two visualizers; the rest as
     *  it came. The two that follow the cover take their effects and visualizers from each song, so they have none to edit. */
    private fun edited(p: Preset): Preset {
        val e = PresetEdits.of(p.key) ?: return p
        if (p.key == CoverScene.PRESET || p.key == CoverScene.GLASS_PRESET) return p
        val t = org.omarchy.music.PresetEditRules.vis(org.omarchy.music.PresetVisRules.Trio(p.npVis, p.dual, p.npBottom), e, Vis::isBottomStyle)
        return Preset(p.key, p.name, p.look, p.theme, p.layout, p.own, org.omarchy.music.PresetEditRules.fx(p.fx, e) { LookFx.keyOf(it) }, p.npFallback,
            t.now, t.dual, t.bottom, p.wrapped, p.card, e.color ?: p.visColor)
    }
    /** A preset's name in the menu: yours marked (yours). */
    fun label(p: Preset) = if (p.mine) "${p.name} (yours)" else p.name
    /** The preset that matches everything picked now, if one does (the Presets menu shows it as the one in use). */
    fun current(presets: List<Preset> = all()): Preset? {
        val here = now("")
        return presets.firstOrNull { p -> sameToSee(p, here) && p.layout == here.layout && (p.wrapped.isEmpty() || p.wrapped == here.wrapped) &&
            (p.card.isEmpty() || p.card == here.card) && p.more?.matches(here.more) != false }
    }
    /** The look, theme, effects, visualizers and colours of a preset are the ones on now. */
    private fun sameToSee(p: Preset, here: Preset) = p.look == here.look && p.theme == here.theme && p.own == here.own && (p.own || p.fx == here.fx) &&
        p.npVis == here.npVis && p.dual == here.dual && (!p.dual || p.npBottom == here.npBottom) && (p.visColor.isEmpty() || p.visColor == here.visColor)
    /** (9.2.2) The preset a card in Your look shows: the one in use, or the one it still is but for what no card has (the
     *  sizes, the layout, Wrapped's and the cards' own styles). Of several, the one put on last. */
    fun onCard(presets: List<Preset> = all()): Preset? = current(presets) ?: now("").let { here ->
        presets.filter { sameToSee(it, here) && it.more?.onCard()?.matches(here.more) != false }.let { l -> l.firstOrNull { it.key == lastApplied } ?: l.firstOrNull { it.mine } ?: l.firstOrNull() } }
    /** What a shared card or clip that shows the app's look says under the website ([org.omarchy.music.ShareLabelRules]):
     *  the scene from the cover that is on, else the preset in use; null with neither. */
    fun shareLabel(): String? = runCatching {
        val scene = CoverScene.now?.takeIf { !Simplistic.look }   // (the Simple look shows no scene)
        val p = if (scene == null) onCard() else null
        val yours = scene?.let { sc -> SceneBook.mine().firstOrNull { it.scene == sc } }
        org.omarchy.music.ShareLabelRules.label(scene?.name, yours != null && org.omarchy.music.ShareLabelRules.sceneIsYours(yours.from), p?.name, p?.mine == true)
    }.getOrNull()
    fun of(key: String) = all().firstOrNull { it.key == key }
    /** (8.2) Whether one of yours is a copy of a scene (it follows it): the menu lists those under "Scenes copied to presets". */
    private var sceneCopies: Pair<String, Set<String>>? = null
    fun followsScene(key: String): Boolean {
        val text = Prefs.text(PREF)
        val set = sceneCopies?.takeIf { it.first == text }?.second ?: stored().filter { it.from.isNotEmpty() }.map { it.key }.toSet().also { sceneCopies = text to it }
        return key in set
    }

    /** The rest of what a preset holds, as it is now ([org.omarchy.music.PresetMoreRules]). */
    private fun moreNow(): org.omarchy.music.PresetMoreRules.More {
        val one = Around.style().ifEmpty { Vis.nowStyle() }
        return org.omarchy.music.PresetMoreRules.More(percent(Vibrancy.amount), percent(Vis.nowStrength()), Prefs.text(org.omarchy.music.ClipRules.STYLE),
            Vis.colorSet(one), if (Vis.dual(one)) Vis.colorSet("$one#bottom") else null, if (Vis.nowDual()) Vis.colorSet(Vis.nowBottom()) else null,
            phone = if (onPhone) sizesNow() else null, pc = if (onPhone) null else sizesNow())
    }
    private fun percent(v: Float) = Math.round(v * 100)
    /** The four sizes of this device (Settings › Personalization › Size), as they are now. */
    private fun sizesNow(): org.omarchy.music.PresetMoreRules.Sizes {
        val N = org.omarchy.music.NowSizeRules; val A = org.omarchy.music.UiSizeRules
        return org.omarchy.music.PresetMoreRules.Sizes(A.percent(Prefs.text(A.PREF)), N.percent(Prefs.text(N.PREF)), N.visPercent(Prefs.num(N.VIS_PREF, 100f)), N.coverPercent(Prefs.num(N.COVER_PREF, 100f)))
    }
    /** Puts sizes on, on this device. The phone draws its screen again only when Size of everything is another one. */
    private fun putSizes(s: org.omarchy.music.PresetMoreRules.Sizes) {
        val was = sizesNow(); if (was == s) return
        val N = org.omarchy.music.NowSizeRules
        if (s.now != was.now) Prefs.setText(N.PREF, s.now.toString())
        if (s.vis != was.vis) Prefs.setNum(N.VIS_PREF, s.vis.toFloat())
        if (s.cover != was.cover) Prefs.setNum(N.COVER_PREF, s.cover.toFloat())
        if (s.all != was.all) { Prefs.setText(org.omarchy.music.UiSizeRules.PREF, s.all.toString()); uiSizeChanged() }
    }
    /** What you had before the shuffle is kept by device: the note goes across with Personalization transfer. */
    private val B_SIZE get() = if (onPhone) "size-phone" else "size-pc"
    /** What's picked on the tab now, as a preset (not saved). */
    fun now(name: String, key: String = "") = Preset(key, name, Music.look,
        Prefs.text(Themes.PREF, Themes.STANDARD).takeIf { Themes.known(it) } ?: Themes.STANDARD,
        // (the visualizer around the cover is the middle one when it is on: a preset saved with it kept the one under it instead)
        // (the effects picked, with their colours; with Look's own effects on none are part of it, as the owner asked, 29 Dec 2026)
        UiLayouts.current.key, LookFx.ownOn(), if (LookFx.ownOn()) "" else Prefs.text(LookFx.PICK), Music.npFallback, Around.style().ifEmpty { Vis.nowStyle() },
        Vis.nowDual(), Vis.nowBottom(), Music.wrappedStyle, LyricsCards.picked(), Prefs.text(Vis.COLOR), more = moreNow())

    /** A scene from Scenes from the cover kept as a preset of yours, to use outside the scenes: its effects and two
     *  visualizers, on the Now playing look in the cover's colours (as the scene is drawn); the theme, layout, Wrapped and
     *  lyrics card styles are the ones on now. false: one of yours has that name already. */
    /** One made elsewhere (8.0, Copy to…: from a lyrics card or a Wrapped style), kept with yours. */
    fun add(p: Preset) { Prefs.setText(PREF, (mine() + p).joinToString("\n") { encode(it) }); applied++ }
    fun addScene(name: String, s: org.omarchy.music.CoverSceneRules.Scene, from: String = ""): Boolean {
        val list = mine()
        if (list.any { it.name == name }) return false
        val n = now(name, "mypreset-" + System.currentTimeMillis().toString(36))
        val (fx, vis, dual, bottom) = sceneParts(s)
        val p = Preset(n.key, n.name, Looks.NOW_PLAYING, n.theme, n.layout, false, fx as String, n.npFallback, vis as String, dual as Boolean, bottom as String, n.wrapped, n.card, s.visColor.ifEmpty { "cover" }, from, n.more?.copy(one = null, part = null, bottom = null))
        Prefs.setText(PREF, (list + p).joinToString("\n") { encode(it) })
        Copied.mark(p.key, Copied.SCENE)   // (8.2: listed under "Scenes copied to presets")
        applied++
        return true
    }

    /** The tab's choices saved under name (over the one with key, when it's given). */
    fun save(name: String, key: String? = null): Preset {
        val list = mine()
        val n = now(name.trim().ifEmpty { "My preset" }, key ?: ("mypreset-" + System.currentTimeMillis().toString(36)))
        // (saved over: the sizes it has for your other device stay in it)
        val p = Preset(n.key, n.name, n.look, n.theme, n.layout, n.own, n.fx, n.npFallback, n.npVis, n.dual, n.npBottom, n.wrapped, n.card, n.visColor,
            more = n.more?.over(list.firstOrNull { it.key == n.key }?.more))
        val at = list.indexOfFirst { it.key == p.key }
        val next = if (at >= 0) list.toMutableList().also { it[at] = p } else list + p
        Prefs.setText(PREF, next.joinToString("\n") { encode(it) })
        return p
    }

    fun delete(key: String) {
        MadeSync.forget(key)
        Prefs.setText(PREF, mine().filter { it.key != key }.joinToString("\n") { encode(it) })
        if (editing == key) editing = null
    }

    /** Puts every choice of the preset on (the ones it names that are gone now, a deleted look say, are left as they are). */
    /** skip: the kinds of choice left as they are (Personalization Preset Shuffle's "Leave out of the shuffle":
     *  [org.omarchy.music.PresetShuffleRules.PARTS]). Picking a preset yourself leaves nothing out. */
    /** The last preset put on (picked, or by Preset Shuffle or the time of day): Save edits to… offers it first. */
    var lastApplied: String = ""

    fun apply(key: String, skip: Set<String> = emptySet()) {
        val p0 = of(key) ?: return
        // (8.0: a ready-made look, theme, layout, visualizer, colour, Wrapped style or card you edited: yours is put on in its place)
        val p = Preset(p0.key, p0.name, Replaced.of(Favs.LOOKS, p0.look), Replaced.of(Favs.THEMES, p0.theme), Replaced.of(Favs.LAYOUTS, p0.layout), p0.own, p0.fx,
            p0.npFallback, Replaced.of(Favs.VIS, p0.npVis), p0.dual, Replaced.of(Favs.VIS, p0.npBottom), Replaced.of(Favs.WRAPPED, p0.wrapped), Replaced.of(Favs.CARDS, p0.card),
            Replaced.of(Favs.VIS_COLOURS, p0.visColor), more = p0.more)
        lastApplied = key
        CoverScene.unpin()   // (8.2: a scene kept on from a playlist gives way to the preset)
        // Follows the cover: its scenes on (any other preset: off). It changes colours, effects and visualizers with each
        // song, on the Glass theme, and leaves your layout alone.
        val cover = p.key == CoverScene.PRESET || p.key == CoverScene.GLASS_PRESET
        Prefs.set(CoverScene.ON, p.key == CoverScene.PRESET)
        Prefs.set(CoverScene.GLASS, p.key == CoverScene.GLASS_PRESET)   // Glass cover: the cover blurred behind everything
        val skip = if (cover) skip + "layout" else skip
        if ("theme" !in skip && Themes.known(p.theme)) Prefs.setText(Themes.PREF, p.theme)
        if ("effects" !in skip && !cover) { Prefs.set(LookFx.OWN, p.own); if (!p.own) Prefs.setText(LookFx.PICK, p.fx) }   // (saved with the look's own: your picks stay as they are)
        // (8.2.2) Glass cover: the effects and the visualizer round the cover left on by the preset before it are cleared
        // (it wore that preset's kites and outline). Your own visualizers and layout still stay; if the one before
        // had only a visualizer round the cover, the ring comes back so there is one.
        if (p.key == CoverScene.GLASS_PRESET) {
            if ("effects" !in skip) { Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "") }
            if ("visualizer" !in skip && !Prefs.on(org.omarchy.music.PresetVisRules.KEEP_MIDDLE)) {
                Around.set("")
                if (Prefs.text(Vis.NOW, "slim") == "off") Prefs.setText(Vis.NOW, p.npVis)
            }
        }
        if ("visualizer" !in skip && !cover) {
            // Presets leave my middle / bottom visualizer (PresetVisRules): yours kept where its switch is on
            val VR = org.omarchy.music.PresetVisRules
            val keepM = Prefs.on(VR.KEEP_MIDDLE); val keepB = Prefs.on(VR.KEEP_BOTTOM)
            val around = Around.isAround(p.npVis)
            val pv = if (around) "" else p.npVis
            if (!keepM) Around.set(if (around) p.npVis else "")
            if (!keepM && !keepB) {
                if (pv.isNotBlank()) Prefs.setText(Vis.NOW, pv)
                // (8.1) one round the cover and none along the bottom: the style left from before is not drawn under it
                else if (around && (!p.dual || p.npBottom.isBlank())) Prefs.setText(Vis.NOW, "off")
                Prefs.set(Vis.NOW_DUAL, p.dual)
                if (p.npBottom.isNotBlank()) Prefs.setText(Vis.NOW_BOTTOM, p.npBottom)
            } else {
                val yours = Vis.stored()
                val t = VR.mix(yours, org.omarchy.music.PresetVisRules.Trio(pv.ifBlank { yours.now }, p.dual, p.npBottom.ifBlank { yours.bottom }), keepM, keepB, Vis::isBottomStyle)
                Prefs.setText(Vis.NOW, t.now); Prefs.set(Vis.NOW_DUAL, t.dual); Prefs.setText(Vis.NOW_BOTTOM, t.bottom)
            }
        }
        // Vibrancy, the visualizers' strength and own colours, the clip style. A ready-made one has none: yours stay (while the
        // shuffle runs, the ones you had when it was turned on, not the last preset's)
        val kept = if (p.more == null && shuffleOn()) before() else emptyMap()
        val keepOne = Prefs.on(org.omarchy.music.PresetVisRules.KEEP_MIDDLE); val keepTwo = Prefs.on(org.omarchy.music.PresetVisRules.KEEP_BOTTOM)
        if ("look" !in skip) (p.more?.vibrancy ?: kept["vib"]?.toIntOrNull())?.let { Prefs.setNum(org.omarchy.music.VibrancyRules.PREF, it / 100f) }
        if ("visualizer" !in skip && !cover && !(keepOne && keepTwo)) (p.more?.strength ?: kept["strength"]?.toIntOrNull())?.let { Prefs.setNum(Vis.NOW_STRENGTH, it / 100f) }
        if ("viscolor" !in skip && !cover) p.more?.let { m ->
            fun put(style: String, c: String?, kept: Boolean) { if (c != null && style.isNotBlank() && !kept) Vis.setColorFor(style, Replaced.of(Favs.VIS_COLOURS, c)) }
            val low = Vis.isBottomStyle(p.npVis)
            put(p.npVis, m.one, if (low) keepTwo else keepOne); put(p.npVis + "#bottom", m.part, keepTwo); put(p.npBottom, m.bottom, keepTwo)
        }
        if ("card" !in skip) p.more?.clip?.let { Prefs.setText(org.omarchy.music.ClipRules.STYLE, it) }
        if ("wrapped" !in skip && p.wrapped.isNotBlank() && WS.STYLES.any { it.first == p.wrapped }) Music.chooseWrappedStyle(p.wrapped)
        if ("card" !in skip && p.card.isNotBlank()) LyricsCards.pick(p.card)
        // (one of yours saved with the visualizer's own colour puts that back; a ready-made one with none leaves yours)
        if ("viscolor" !in skip && (p.visColor.isNotBlank() || p.mine) && !cover) Prefs.setText(Vis.COLOR, p.visColor)
        if ("nowplaying" !in skip) Music.chooseNpFallback(p.npFallback)
        if ("look" !in skip && Looks.known(p.look)) Music.chooseLook(p.look) else Music.applyLook()
        if ("layout" !in skip && UiLayouts.all().any { it.key == p.layout }) UiLayouts.choose(p.layout)
        applied++
        // The sizes, this device's (one without them leaves yours; while the shuffle runs, the ones you had when it was turned
        // on). Last: a new Size of everything has the phone draw its screen again
        if ("size" !in skip) (p.more?.sizes(onPhone) ?: if (shuffleOn()) org.omarchy.music.PresetMoreRules.Sizes.read(before()[B_SIZE]) else null)?.let { putSizes(it) }
    }

    /** The kinds of choice Personalization Preset Shuffle leaves as you set them. */
    private const val SHUFFLE_SKIP = "preset_shuffle_skip"
    fun shuffleSkip(): Set<String> = org.omarchy.music.PresetShuffleRules.read(Prefs.text(SHUFFLE_SKIP))
    fun toggleShuffleSkip(part: String) {
        Prefs.setText(SHUFFLE_SKIP, org.omarchy.music.PresetShuffleRules.write(org.omarchy.music.PresetShuffleRules.toggled(shuffleSkip(), part)))
    }

    /** Personalization Preset Shuffle: on, a different favourite preset (★) is put on every 5, 10, 15 or 30 minutes; only
     *  favourites. When it last switched is kept, so closing the app doesn't start the wait over. */
    const val SHUFFLE = "preset_shuffle"
    private const val SHUFFLE_AT = "preset_shuffle_at"
    private const val SHUFFLE_LAST = "preset_shuffle_last"
    private const val SHUFFLE_MIN = "preset_shuffle_minutes"
    val SHUFFLE_TIMES = listOf(5, 10, 15, 30)
    fun shuffleOn() = Prefs.on(SHUFFLE)
    fun shuffleMinutes() = Prefs.text(SHUFFLE_MIN, "15").toIntOrNull()?.takeIf { it in SHUFFLE_TIMES } ?: 15
    fun setShuffleMinutes(m: Int) { Prefs.setText(SHUFFLE_MIN, m.toString()) }
    // (Preset Shuffle and Presets by time of day both put presets on: one at a time, or they undid each other)
    fun setShuffle(on: Boolean) {
        if (on && todOn()) { Prefs.set(TOD, false); applied++; Music.toast("By time of day turned off: Personalization shuffle takes over") }
        val was = shuffleOn()
        if (on && !was) keepYours()   // (8.2.1) what you had set, to come back when the shuffle is turned off
        Prefs.set(SHUFFLE, on)
        if (on) shuffleNext() else if (was) backToYours()
    }

    // ---- (8.2.1) the shuffle borrows the app: what you had set is kept, and comes back when it is turned off ----
    /** What you had when the shuffle was turned on ("": nothing kept): each choice the shuffle changes, as "name=value" lines. */
    const val BEFORE = "preset_shuffle_before"
    private const val B_SCENES = "scenes"
    private fun before(): Map<String, String> = Prefs.text(BEFORE).lines().mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }.toMap()
    private fun keepYours() {
        val m = linkedMapOf("look" to Music.look, "theme" to Prefs.text(Themes.PREF, Themes.STANDARD), "layout" to UiLayouts.current.key,
            "own" to (if (LookFx.ownOn()) "1" else "0"), "fx" to clean(Prefs.text(LookFx.PICK)), "fallback" to Music.npFallback,
            "around" to Prefs.text(Around.PREF), "vis" to Prefs.text(Vis.NOW, "slim"), "dual" to (if (Prefs.on(Vis.NOW_DUAL)) "1" else "0"), "bottom" to Prefs.text(Vis.NOW_BOTTOM, "slim"),
            "wrapped" to Music.wrappedStyle, "card" to LyricsCards.picked(), "viscolor" to Prefs.text(Vis.COLOR),
            "vib" to percent(Vibrancy.amount).toString(), "strength" to percent(Vis.nowStrength()).toString(), "clip" to Prefs.text(org.omarchy.music.ClipRules.STYLE), "viscolors" to Prefs.text(Vis.COLOR_FOR), B_SIZE to sizesNow().write(),
            B_SCENES to (if (CoverScene.on()) "1" else "0"), "glass" to (if (CoverScene.glassOn()) "1" else "0"), "pin" to CoverScene.pinKey())
        Prefs.setText(BEFORE, m.entries.joinToString("\n") { it.key + "=" + it.value })
    }
    /** Whether Scenes from the cover is on as you set it: while the shuffle runs it is kept on but does nothing, so the
     *  switch shows what you set, not what the shuffle made of it. */
    fun scenesWanted(): Boolean = if (shuffleOn()) before()[B_SCENES]?.let { it == "1" } ?: CoverScene.on() else CoverScene.on()
    /** The switch turned while the shuffle runs: noted for when the shuffle is turned off; nothing changes now. false: the shuffle is off. */
    fun wantScenes(on: Boolean): Boolean {
        if (!shuffleOn()) return false
        val m = before().ifEmpty { keepYours(); before() }
        Prefs.setText(BEFORE, (m + (B_SCENES to if (on) "1" else "0")).entries.joinToString("\n") { it.key + "=" + it.value }); applied++
        return true
    }
    private fun backToYours() {
        val m = before(); if (m.isEmpty()) return
        Prefs.setText(BEFORE, "")
        CoverScene.unpin(); Prefs.set(CoverScene.ON, false); Prefs.set(CoverScene.GLASS, false)
        m["theme"]?.takeIf { Themes.known(it) }?.let { Prefs.setText(Themes.PREF, it) }
        m["own"]?.let { Prefs.set(LookFx.OWN, it == "1") }; m["fx"]?.let { Prefs.setText(LookFx.PICK, it) }
        m["around"]?.let { Around.set(it) }; m["vis"]?.let { Prefs.setText(Vis.NOW, it) }
        m["dual"]?.let { Prefs.set(Vis.NOW_DUAL, it == "1") }; m["bottom"]?.let { Prefs.setText(Vis.NOW_BOTTOM, it) }
        m["viscolor"]?.let { Prefs.setText(Vis.COLOR, it) }
        m["vib"]?.toIntOrNull()?.let { Prefs.setNum(org.omarchy.music.VibrancyRules.PREF, it / 100f) }; m["strength"]?.toIntOrNull()?.let { Prefs.setNum(Vis.NOW_STRENGTH, it / 100f) }
        m["clip"]?.let { Prefs.setText(org.omarchy.music.ClipRules.STYLE, it) }; m["viscolors"]?.let { Prefs.setText(Vis.COLOR_FOR, it) }
        m["wrapped"]?.takeIf { w -> WS.STYLES.any { it.first == w } }?.let { Music.chooseWrappedStyle(it) }
        m["card"]?.takeIf { it.isNotBlank() }?.let { LyricsCards.pick(it) }
        m["fallback"]?.let { Music.chooseNpFallback(it) }
        m["look"]?.takeIf { Looks.known(it) }?.let { Music.chooseLook(it) }
        m["layout"]?.takeIf { l -> UiLayouts.all().any { it.key == l } && l != UiLayouts.current.key }?.let { UiLayouts.choose(it) }
        Prefs.set(CoverScene.GLASS, m["glass"] == "1")
        val pin = m["pin"].orEmpty()
        if (m[B_SCENES] == "1") CoverScene.set(true) else if (pin.isEmpty() || !CoverScene.pin(pin)) Music.applyLook()
        applied++
        org.omarchy.music.PresetMoreRules.Sizes.read(m[B_SIZE])?.let { putSizes(it) }
    }
    /** The ones it goes through (8.2: presets, scenes, energy scenes or all of them; your favourites, or the playlists
     *  you chose): [LookLists.pool]. */
    fun shufflePool(): List<String> = todList()?.items?.filter { LookLists.exists(it) } ?: LookLists.pool()
    /** Whether something is being gone through: the shuffle is on, or this part of the day has a playlist. */
    private fun shuffling() = shuffleOn() || todList() != null
    /** Puts on the next one: any of them but the one it put on last. */
    fun shuffleNext() {
        val last = Prefs.text(SHUFFLE_LAST).let { if (it.startsWith("p:") || it.startsWith("s:")) it else "p:$it" }
        val item = org.omarchy.music.LookListRules.next(shufflePool(), last) ?: return
        Prefs.setText(SHUFFLE_LAST, item)
        Prefs.setText(SHUFFLE_AT, System.currentTimeMillis().toString())
        LookLists.putOn(item, shuffleSkip())   // what you left out of the shuffle stays as you set it (a preset's parts)
    }
    /** Called every so often while the app is open: the next one when its minutes have gone by (not while you edit one). */
    fun shuffleTick() {
        if (!shuffling() || editing != null) return
        val at = Prefs.text(SHUFFLE_AT).toLongOrNull() ?: 0L
        if (org.omarchy.music.LookListRules.due(LookLists.every(), at, System.currentTimeMillis())) shuffleNext()
    }
    /** Called with the song playing whenever it changes: "Every song change" puts the next one on with each new song
     *  (not for the song already playing when the app opens). */
    private val NO_SONG = Any()
    private var songSeen: Any? = NO_SONG
    fun shuffleSong(id: Any?) {
        val first = songSeen === NO_SONG; val same = songSeen == id
        songSeen = id
        if (first || same || id == null || !shuffling() || editing != null) return
        if (LookLists.every() == org.omarchy.music.LookListRules.SONG) shuffleNext()
    }

    // ---- Presets by time of day (TimeOfDayRules) ----
    const val TOD = "preset_by_time"
    private const val TOD_LAST = "preset_by_time_last"
    fun todOn() = Prefs.on(TOD)
    fun todPreset(part: String): String = Prefs.text("preset_time_$part")
    fun setTodPreset(part: String, key: String) { Prefs.setText("preset_time_$part", key); Prefs.setText(TOD_LAST, ""); todTick() }
    fun setTod(on: Boolean) {
        if (on && shuffleOn()) { Prefs.set(SHUFFLE, false); backToYours(); applied++; Music.toast("Personalization shuffle turned off: By time of day takes over") }
        Prefs.set(TOD, on); Prefs.setText(TOD_LAST, ""); todTick()
    }
    /** Called every so often while the app is open: this part of the day's preset put on when the part begins. */
    fun todTick() {
        if (editing != null) return
        val now = java.time.LocalDateTime.now(); val part = org.omarchy.music.TimeOfDayRules.part(now.hour)
        val key = todPreset(part)
        if (!org.omarchy.music.TimeOfDayRules.due(todOn(), key, part, now.dayOfYear, Prefs.text(TOD_LAST))) return
        Prefs.setText(TOD_LAST, "$part@${now.dayOfYear}")
        val T = org.omarchy.music.TimeOfDayRules
        when (T.kind(key)) {
            T.SCENE_KIND -> CoverScene.pin(T.keyOf(key))   // a scene or an energy scene: on as its preview shows it
            T.LIST_KIND -> shuffleNext()                    // a playlist: one of it now, the next as often as Change every says
            else -> if (of(key) != null) apply(key)
        }
    }
    /** (8.2) The playlist this part of the day goes through (null: none, or it is off). */
    fun todList(): org.omarchy.music.LookListRules.Playlist? {
        if (!todOn()) return null
        val id = org.omarchy.music.TimeOfDayRules.listNow(true, todPreset(org.omarchy.music.TimeOfDayRules.part(java.time.LocalDateTime.now().hour))) ?: return null
        return LookLists.all().firstOrNull { it.id == id }
    }

    /** Everything a preset holds, in words: what saving one now would keep, and so what putting it on changes. */
    fun holds(p: Preset): String {
        val lay = UiLayouts.all().firstOrNull { it.key == p.layout }?.name ?: p.layout
        val names = LookFx.keys(p.fx.split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()).map { k -> LookFx.MENU.firstOrNull { it.first == k }?.second ?: k }
        val fx = if (p.own) "the look's own effects" else if (names.isEmpty()) "no effects"
            else "${names.size} effect${if (names.size != 1) "s" else ""}, each with its colour (${names.joinToString(", ")})"
        val look = Looks.ALL.firstOrNull { it.first == p.look }?.second ?: p.look
        fun vis(k: String) = when {
            k.isBlank() -> "none"
            Around.isAround(k) -> "around the cover (${Around.name(k)})"
            else -> (Vis.MIDDLE_STYLES + Vis.BOTTOM_STYLES).firstOrNull { it.first == k }?.second ?: k
        }
        return listOfNotNull("$look look", "${Themes.of(p.theme)?.name ?: p.theme} theme", "$lay layout", fx,
            "Now playing's visualizer: ${vis(p.npVis)}", if (p.dual) "a second one at the bottom: ${vis(p.npBottom)}" else null,
            "the visualizers' colours" + (p.more?.strength?.let { " and strength ($it%)" } ?: ""), p.more?.vibrancy?.let { "Vibrancy at $it%" },
            if (p.more?.clip != null) "your Wrapped, lyrics card and song clip styles" else "your Wrapped and lyrics card styles",
            p.more?.sizes(onPhone)?.let { "this $DEVICE's sizes (everything ${it.all}%, Now playing ${it.now}%, its visualizer ${it.vis}%, the album cover ${it.cover}%)" }).joinToString(" · ")
    }

    /** One preset's short summary for its menu. */
    fun describe(key: String): String {
        val p = of(key) ?: return ""
        val lay = UiLayouts.all().firstOrNull { it.key == p.layout }?.name ?: p.layout
        val n = LookFx.keys(p.fx.split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()).size
        val fx = if (p.own) "the look's own effects" else if (n == 0) "no effects" else "$n effects"
        val look = Looks.ALL.firstOrNull { it.first == p.look }?.second ?: p.look
        return "$look look, ${Themes.of(p.theme)?.name ?: p.theme} theme, $lay layout, $fx"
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


// ───────────────────────────── Favourites, and right-click (or hold) on a choice ─────────────────────────────

/** Your favourite looks, layouts, visualizers and saved colours: they go to the top of their lists, marked ★. Kept with the
 *  settings (backups and Sync carry them). */
object Favs {
    const val LOOKS = "fav_looks"; const val LAYOUTS = "fav_layouts"; const val VIS = "fav_vis"
    const val LOOK_COLOURS = "fav_look_colours"; const val BLEND_COLOURS = "fav_blend_colours"
    const val THEMES = "fav_themes"; const val EFFECTS = "fav_effects"; const val WRAPPED = "fav_wrapped"
    const val VIS_COLOURS = "fav_vis_colours"; const val PRESETS = "fav_presets"; const val CARDS = "fav_cards"
    private fun stored(kind: String): Set<String> = Prefs.text(kind).split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    private val CF = org.omarchy.music.CardFavRules
    /** A kind's favourites. (8.3) The lyrics card styles': their own, and your favourite presets, scenes and energy
     *  scenes too, as the cards the Style menu lists them as. */
    fun of(kind: String): Set<String> = if (kind == CARDS) CF.all(stored(kind), stored(PRESETS), runCatching { SceneBook.favs() }.getOrDefault(emptySet())) else stored(kind)
    fun isFav(kind: String, key: String) = key in of(kind)
    /** Taken off: a card that is a favourite preset or scene is taken off there too (the same favourite). true: one was. */
    private fun takeOff(kind: String, keys: Collection<String>): Boolean {
        if (kind != CARDS) { Prefs.setText(kind, (stored(kind) - keys.toSet()).joinToString(";")); return false }
        val presets = stored(PRESETS); val scenes = runCatching { SceneBook.favs() }.getOrDefault(emptySet())
        val (own, p, s) = CF.without(keys, stored(CARDS), presets, scenes)
        Prefs.setText(CARDS, own.joinToString(";"))
        if (p != presets) Prefs.setText(PRESETS, p.joinToString(";"))
        if (s != scenes) SceneBook.setFavs(s)
        return p != presets || s != scenes
    }
    fun toggle(kind: String, key: String) {
        val now = of(kind)
        val there = if (key in now) takeOff(kind, listOf(key)) else { Prefs.setText(kind, (stored(kind) + key).joinToString(";")); false }
        Music.toast(if (key in now) "Taken off your favourites" + (if (there) " (in Personalization too)" else "") else "A favourite: it's at the top of the list now")
    }
    /** Several made favourites (or taken off) at once: Select several in a menu. */
    fun setMany(kind: String, keys: List<String>, on: Boolean) {
        // (the time-of-day menus have scenes beside the presets: those are favourites of the scenes')
        val TD = org.omarchy.music.TimeOfDayRules
        if (kind == PRESETS) keys.filter { TD.kind(it) == TD.SCENE_KIND }.takeIf { it.isNotEmpty() }?.let { sc ->
            SceneBook.favMany(sc.map { TD.keyOf(it) }, on); setMany(kind, keys - sc.toSet(), on); return }
        if (keys.isEmpty()) return
        val now = of(kind)
        if (on) Prefs.setText(kind, (stored(kind) + keys).joinToString(";")) else takeOff(kind, keys)
        val next = of(kind)
        val n = if (on) (next - now).size else (now - next).size
        Music.toast(if (on) "$n made favourite${if (n != 1) "s" else ""}: at the top of the list now" else "$n taken off your favourites")
    }
    /** The favourites first (★ before their names), the rest after, each in their own order. */
    fun sorted(kind: String, options: List<Pair<String, String>>): List<Pair<String, String>> {
        val f = of(kind)
        if (f.isEmpty()) return options
        return options.filter { it.first in f }.map { it.first to "★ ${it.second}" } + options.filter { it.first !in f }
    }
    /** Whether a menu's row is one of a kind's choices, to favourite and hide ("Pick one", "Off", "None", "Same as…" are not, nor a playlist). */
    fun choice(key: String): Boolean = key.isNotBlank() && key != "off" && key != org.omarchy.music.CoverSceneRules.NONE && key != org.omarchy.music.WidgetVisRules.TAB &&
        org.omarchy.music.TimeOfDayRules.kind(key) != org.omarchy.music.TimeOfDayRules.LIST_KIND
    /** The ⋯ of a row in any menu of a kind's choices. making: inside a maker or an editor, where Edit, Delete and Copy to… would
     *  leave what is being made, so they are left out. */
    fun rowMenu(kind: String, key: String, label: String, making: Boolean = false): List<Pair<String, () -> Unit>> {
        if (!choice(key)) return emptyList()
        val TD = org.omarchy.music.TimeOfDayRules
        if (kind == PRESETS && TD.kind(key) == TD.SCENE_KIND) return SceneBook.menu(TD.keyOf(key))
        val all = menu(kind, key, label)
        return if (making) all.filter { it.first == "★ Favourite" || it.first == "☆ Take off favourites" || it.first == "Copy code" || it.first == "Hide" } else all
    }
    /** What right-click (or holding a finger on it) offers for a look, layout or visualizer: Favourite for all of them,
     *  Delete for the ones you made. */
    fun menu(kind: String, key: String, label: String): List<Pair<String, () -> Unit>> {
        val name = label.removePrefix("★ ").removePrefix("Start from: ").removeSuffix(" (yours)")
        val fav = (if (isFav(kind, key)) "☆ Take off favourites" else "★ Favourite") to { toggle(kind, key) }
        // Hide: out of its menu, kept under Hidden at the menu's end (a Personalization menu's choices only)
        val hide: List<Pair<String, () -> Unit>> = if (kind !in Hidden.KINDS) emptyList() else listOf("Hide" to {
            Music.toast(if (Hidden.hide(kind, listOf(key), emptySet()) > 0) "Hidden: it's under Hidden from the list, at the end" else "Already hidden") })
        // A ready-made preset: Edit changes its effects and visualizers (the look and the rest stay)
        val editBuilt: List<Pair<String, () -> Unit>> = if (kind == PRESETS && MyPresets.raw(key) != null) listOf("Edit" to { Ui.current?.presetEdit = listOf(key); Unit }) else emptyList()
        val mine = when (kind) {
            LOOKS -> key.startsWith("mylook-") && key != "mylook-draft"
            LAYOUTS -> key.startsWith("mine-") && key != "mine-draft"
            THEMES -> key.startsWith(Themes.MINE_PREFIX) && key != MyThemes.DRAFT
            VIS -> key.startsWith("myvis-")
            WRAPPED -> key.startsWith("mywrap-")
            VIS_COLOURS -> key.startsWith("mycol-") || key.startsWith(MyColours.PREFIX)
            PRESETS -> key.startsWith("mypreset-")
            CARDS -> key.startsWith("mycard-")
            else -> false
        }
        val share: List<Pair<String, () -> Unit>> = if (kind !in Hidden.KINDS) emptyList() else listOf("Copy code" to { ShareCodes.copy(kind, listOf(key)) })
        // 8.0: any kind copied to any other (a preset, a lyrics card or a Wrapped style to a scene, a card, a Wrapped style, a clip's style…)
        val copyTo: List<Pair<String, () -> Unit>> = when (kind) {
            PRESETS -> listOf("Copy to…" to { Convert.asking = Convert.ofPreset(key); Unit })
            CARDS -> listOf("Copy to…" to { Convert.asking = Convert.ofCard(key); Unit })
            WRAPPED -> listOf("Copy to…" to { Convert.asking = Convert.ofWrap(key); Unit })
            else -> emptyList()
        }
        // 8.0: Edit on any ready-made one: its maker, started from it; saved, yours takes its place (Replaced)
        // (8.2) a preset or a scene as a lyrics card (the Style menu's own sections): nothing of it to edit, share or delete
        if (kind == CARDS && LyricsCards.borrowed(key)) return listOf(fav) + copyTo + hide
        // (8.2) Shuffle and custom playlists: a preset into one of your playlists
        val list: List<Pair<String, () -> Unit>> = if (kind == PRESETS) listOf("Add to a playlist…" to { LookLists.ask(listOf(org.omarchy.music.LookListRules.preset(key))) }) else emptyList()
        val editCopy: List<Pair<String, () -> Unit>> = if (Replaced.canEdit(kind, key)) listOf("Edit" to { Replaced.edit(kind, key) }) else emptyList()
        if (!mine) return editBuilt + editCopy + listOf(fav) + list + copyTo + share + hide
        // Edit: straight to its maker, with every setting it has (and its name) to change
        val edit = "Edit" to {
            if (kind == PRESETS) { MyPresets.apply(key); MyPresets.editing = key; Music.toast("Change anything on the tab, then Save changes") }
            else Ui.current?.let { ui -> ui.makerEdit = key; if (kind == CARDS) ui.lyricsCard = null
                ui.sheet = when (kind) { LOOKS -> "lookmaker"; LAYOUTS -> "layoutmaker"; THEMES -> "thememaker"; WRAPPED -> "wrapmaker"; CARDS -> "cardmaker"; else -> if (key.startsWith(MyColours.PREFIX)) "colourmaker" else "vismaker" } }
            Unit
        }
        return listOf(edit, fav) + list + copyTo + share + hide + listOf("Delete" to {
            val gone = {
                when (kind) { LOOKS -> MyLooks.delete(key); LAYOUTS -> UiLayouts.delete(key); THEMES -> MyThemes.delete(key); VIS -> MyVis.deleteStyle(key); WRAPPED -> MyWraps.delete(key)
                    VIS_COLOURS -> if (key.startsWith(MyColours.PREFIX)) MyColours.delete(key) else MyVis.deleteColor(key); PRESETS -> MyPresets.delete(key); CARDS -> LyricsCards.delete(key) }
                if (isFav(kind, key)) Prefs.setText(kind, (of(kind) - key).joinToString(";"))
                Copied.forget(key)
                Music.toast("Deleted “$name”")
            }
            // In a menu (ChoicePill) it's asked right there, so the menu stays open; elsewhere a box asks
            if (direct) gone() else Ui.current?.let { ui -> ui.confirm = "Delete “$name”?" to gone }
            Unit
        })
    }
    /** Set while a menu runs a Delete it already asked about itself. */
    var direct = false
}

// ───────────────────────────── Your own looks, layouts and visualizers, kept on every device ─────────────────────────────

/** What you made (looks, layouts, visualizer styles and colour blends) comes together across devices: a sync or a
 *  restore adds the other side's to yours, one by one (each by its key), instead of one device's list replacing the
 *  other's. One you delete is remembered as gone, so a sync doesn't bring it back. */
object MadeSync {
    val KEYS: List<String> get() = listOf(MyLooks.PREF, MyVis.STYLES, MyVis.COLORS, UiLayouts.MINE, MyThemes.PREF, MyWraps.PREF, MyPresets.PREF, LyricsCards.PREF,
        SavedColours.LOOK, SavedColours.BLEND, MyColours.PREF)
    /** The keys of the ones you deleted, one a line (synced and backed up with the rest). */
    const val GONE = "made_gone"

    private fun keyOf(line: String) = line.substringBefore('|').trim()
    private fun draft(key: String) = key.endsWith("-draft") || key.endsWith("-preview")
    private fun gone(): Set<String> = Prefs.text(GONE).lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** A deletion, remembered so the other device's copy goes too. */
    fun forget(key: String) {
        if (draft(key) || key.isBlank()) return
        Replaced.forget(key)   // (8.0: your edit of a ready-made one deleted: the ready-made one is back)
        Prefs.setText(GONE, (gone() + key).joinToString("\n"))
    }

    /** Both sides' lines: theirs for the ones both have (the newer, as the sync decided), and the ones only one side has,
     *  less the deleted ones and the drafts. */
    fun merge(mine: String, theirs: String, goneToo: Set<String> = emptySet()): String {
        val out = LinkedHashMap<String, String>()
        val dead = gone() + goneToo
        for (l in mine.lines() + theirs.lines()) {
            val k = keyOf(l)
            if (k.isEmpty() || draft(k) || k in dead) continue
            out[k] = l   // theirs come second: theirs win where both have it
        }
        return out.values.joinToString("\n")
    }

    /** What's yours now, before a restore. */
    fun snapshot(): Map<String, String> = (KEYS + GONE).associateWith { Prefs.text(it) }

    /** After a restore: yours kept beside the backup's (the backup's own win where both have one). */
    fun afterRestore(before: Map<String, String>) {
        val goneNow = (before[GONE].orEmpty().lines() + Prefs.text(GONE).lines()).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        Prefs.setText(GONE, goneNow.joinToString("\n"))
        for (k in KEYS) Prefs.setText(k, merge(before[k].orEmpty(), Prefs.text(k)))
    }

    /** A sync's value for one of these keys, put together with what's here (null: not one of them). */
    fun incoming(key: String, here: String, theirs: String): String? = when (key) {
        GONE -> (here.lines() + theirs.lines()).map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
        in KEYS -> merge(here, theirs)
        else -> null
    }
}

// ───────────────────────────── Your own Wrapped ─────────────────────────────

/** Make (or change) a Wrapped style: its colours (background, text, muted text, accent and a colour for each slide), how
 *  the slides glow, its type, corners, covers, bars, tiles and spacing, and stars and effects behind every slide. A slide
 *  in it shows at the top as you go; Save puts it in Wrapped's Style menu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrapMaker(ui: Ui, editing: String?) {
    val start = editing?.let { MyWraps.style(it) }
    var name by remember { mutableStateOf(start?.name ?: "") }
    var bg by remember { mutableStateOf(start?.bg?.col() ?: Color(0xFF0E0B14)) }
    var fg by remember { mutableStateOf(start?.fg?.col() ?: Color(0xFFF5F2F2)) }
    var muted by remember { mutableStateOf(start?.muted?.col() ?: Color(0xFFA09AAE)) }
    var accent by remember { mutableStateOf(start?.accent?.col() ?: C.accent) }
    val slides = remember { mutableStateListOf<Color>().also { l -> l.addAll(start?.slides?.map { it.col() }
        ?: listOf(0xFF7C4DFF, 0xFFFF4FD8, 0xFF1FFF6E, 0xFFFFC21A, 0xFFFF1F3D, 0xFF2F7BFF, 0xFF14E4FF, 0xFFFF7A1A).map { Color(it) }) } }
    var gradients by remember { mutableStateOf(start?.gradients ?: true) }
    var glow by remember { mutableStateOf(start?.glow ?: 0.5f) }
    var neonText by remember { mutableStateOf(start?.neonText ?: false) }
    var heavy by remember { mutableStateOf(start?.heavy ?: true) }
    var textScale by remember { mutableStateOf(start?.textScale ?: 1f) }
    var corners by remember { mutableStateOf((start?.corners ?: 6).toFloat()) }
    var roundCovers by remember { mutableStateOf(start?.roundCovers ?: false) }
    var coverSize by remember { mutableStateOf(start?.coverSize ?: 1f) }
    var bar by remember { mutableStateOf(start?.bar ?: 5f) }
    var tiles by remember { mutableStateOf(start?.tiles ?: true) }
    var spacing by remember { mutableStateOf(start?.spacing ?: 1f) }
    var stars by remember { mutableStateOf(start?.stars ?: false) }
    var fx by remember { mutableStateOf(start?.fx ?: emptySet()) }
    var picking by remember { mutableStateOf("bg") }   // "bg", "fg", "muted", "accent" or "s0".."s7"
    fun draft(key: String = editing ?: "mywrap-draft") = MyWrap(key, name.ifBlank { "My Wrapped" }, bg.long(), fg.long(), muted.long(), accent.long(),
        slides.map { it.long() }, gradients, glow, neonText, heavy, textScale, corners.toInt(), roundCovers, fx, stars, bar, tiles, coverSize, spacing)
    // The preview draws the one being made
    // Made here, in the composition, so this recomposes (and the pictures follow) whenever any setting changes; made
    // inside the SideEffect it only caught the changes that happened to redraw this whole screen
    val now = draft()
    androidx.compose.runtime.SideEffect { MyWraps.draft = now }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { MyWraps.draft = null } }
    val slideShown = picking.removePrefix("s").toIntOrNull() ?: 0
    FullScreen(if (start != null) "Change your Wrapped" else "Make your own Wrapped", { ui.sheet = null }, actions = {
        Pill("Save") {
            val kept = MyWraps.save(draft(if (start != null) start.key else "new"))
            Music.chooseWrappedStyle(kept.key)
            Replaced.done(Favs.WRAPPED, kept.key)
            Music.toast("Saved “${kept.name}”: it's in Wrapped's Style menu")
            ui.sheet = null
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            // Every slide of your Wrapped in this style, to swipe through (the sample slide until yours has loaded)
            WrapSlidesPreview(Modifier.fillMaxWidth().height(if (onPhone) 430.dp else 540.dp).padding(vertical = 8.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    WrapStylePreview(slideShown, Modifier.width(if (onPhone) 230.dp else 300.dp).height(if (onPhone) 380.dp else 480.dp))
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
                Text("Your own style for Wrapped's slides. The pictures show your Wrapped's slides in it as you go: swipe them left and right.", style = T.sub)
                Spacer(Modifier.height(10.dp))
                val useWrap: (String) -> Unit = { k ->
                        MyWraps.style(k)?.let { m ->
                            bg = m.bg.col(); fg = m.fg.col(); muted = m.muted.col(); accent = m.accent.col()
                            for (i in slides.indices) slides[i] = (m.slides.getOrNull(i) ?: m.slides.lastOrNull() ?: m.accent).col()
                            gradients = m.gradients; glow = m.glow; neonText = m.neonText; heavy = m.heavy; textScale = m.textScale
                            corners = m.corners.toFloat(); roundCovers = m.roundCovers; coverSize = m.coverSize; bar = m.bar; tiles = m.tiles
                            spacing = m.spacing; stars = m.stars; fx = m.fx
                        }
                }
                Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Start from any of the ready-made styles (or yours), then change what you like
                    ChoicePill(Favs.sorted(Favs.WRAPPED, WS.STYLES.filter { it.first != editing && it.first != "mywrap-draft" && MyWraps.style(it.first) != null }
                        .map { it.first to "Start from: " + it.second }), "", group = { MenuGroups.wrapped(it) }, preview = { k -> WrapPages(k) }, favKind = Favs.WRAPPED, making = true) { k -> useWrap(k) }
                    Replaced.Start { k -> useWrap(k); name = MyWraps.style(k)?.name ?: name }
                    // Your look's colours (its background, text, soft text and accent, the slides in shades of its accent),
                    // its glow, stars and effects: a start to add your own effects and changes on top of
                    Pill("Copy my look", quiet = true) {
                        bg = C.bg; fg = C.fg; muted = C.muted; accent = C.accent
                        val a = C.accent
                        val mx = maxOf(a.red, a.green, a.blue); val mn = minOf(a.red, a.green, a.blue); val d = mx - mn
                        val h = when { d == 0f -> 0f; mx == a.red -> 60f * (((a.green - a.blue) / d) % 6f); mx == a.green -> 60f * ((a.blue - a.red) / d + 2f)
                            else -> 60f * ((a.red - a.green) / d + 4f) }
                        val sat = if (mx == 0f) 0f else d / mx
                        for (i in slides.indices) slides[i] = Color.hsv(((h + i * 24f) % 360f + 360f) % 360f, sat.coerceIn(0.35f, 1f), mx.coerceIn(0.5f, 1f))
                        C.gradient?.firstOrNull()?.let { if (it != C.bg) slides[0] = it }
                        neonText = C.glow
                        stars = C.stars
                        fx = C.fx
                        Music.toast("Your look's colours, stars and effects: add yours on top")
                    }
                    Pill("Randomize") {
                        val r = kotlin.random.Random
                        val dark = r.nextFloat() < 0.75f
                        val hue = r.nextFloat() * 360f
                        bg = if (dark) Color.hsv(hue, 0.3f + r.nextFloat() * 0.5f, 0.05f + r.nextFloat() * 0.1f) else Color.hsv(hue, 0.05f + r.nextFloat() * 0.2f, 0.92f + r.nextFloat() * 0.06f)
                        fg = if (dark) Color.hsv(hue, 0.05f, 0.96f) else Color.hsv(hue, 0.2f, 0.1f)
                        muted = androidx.compose.ui.graphics.lerp(fg, bg, 0.4f)
                        accent = randomColor(r)
                        for (i in slides.indices) slides[i] = randomColor(r)
                        gradients = r.nextFloat() < 0.8f; glow = 0.2f + r.nextFloat() * 0.6f; neonText = dark && r.nextFloat() < 0.35f
                        heavy = r.nextFloat() < 0.7f; textScale = 0.85f + r.nextFloat() * 0.35f; corners = (r.nextInt(0, 7) * 4).toFloat()
                        roundCovers = r.nextFloat() < 0.3f; coverSize = 0.85f + r.nextFloat() * 0.3f; bar = (3 + r.nextInt(0, 7)).toFloat()
                        tiles = r.nextFloat() < 0.75f; spacing = 0.85f + r.nextFloat() * 0.3f
                        stars = dark && r.nextFloat() < 0.4f
                        fx = LookFx.ALL.shuffled(r).take(r.nextInt(0, 3)).map { it.key }.toSet()
                    }
                    Pill("Randomize colours", quiet = true) {
                        val r = kotlin.random.Random
                        accent = randomColor(r); for (i in slides.indices) slides[i] = randomColor(r)
                        val dark = bg.luminanceOf() < 0.5f
                        bg = if (dark) randomColor(r, dark = true) else Color.hsv(r.nextFloat() * 360f, 0.08f, 0.95f)
                    }
                }
                NameField(name) { name = it }
                Heading("Colours", "Tap one to change it")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("bg" to ("Background" to bg), "fg" to ("Text" to fg), "muted" to ("Soft text" to muted), "accent" to ("Accent" to accent)).forEach { (k, v) ->
                        ColourSlot(v.first, v.second, picking == k,
                            onColour = { c -> when (k) { "bg" -> bg = c; "fg" -> fg = c; "muted" -> muted = c; else -> accent = c }; picking = k }) { picking = k }
                    }
                }
                SavedColoursBar(SavedColours.LOOK, { listOf(accent, bg, muted, fg) }) { cs ->
                    accent = cs[0]; bg = cs.getOrElse(1) { bg }; muted = cs.getOrElse(2) { muted }; fg = cs.getOrElse(3) { fg }
                }
                Heading("Each slide's colour", "Wrapped's slides take these in turn (top songs, artists, albums, moods…): the glow and the top corner")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    slides.forEachIndexed { i, c ->
                        // (a blend picked here goes over the slides, one colour after the other)
                        ColourSlot("", c, picking == "s$i", 36.dp, onBlend = { cs -> for (j in slides.indices) slides[j] = cs[j % cs.size] }, onColour = { slides[i] = it; picking = "s$i" }) { picking = "s$i" }
                    }
                }
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("All in the accent", quiet = true) { for (i in slides.indices) slides[i] = accent }
                    Pill("Rainbow", quiet = true) { for (i in slides.indices) slides[i] = Color.hsv(i * 45f, 0.75f, 1f) }
                }
                Spacer(Modifier.height(10.dp))
                val now = when (picking) { "bg" -> bg; "fg" -> fg; "muted" -> muted; "accent" -> accent; else -> slides[slideShown] }
                ColorPicker(now) { c ->
                    when (picking) { "bg" -> bg = c; "fg" -> fg = c; "muted" -> muted = c; "accent" -> accent = c; else -> slides[slideShown] = c }
                }
                Heading("Glow")
                Toggle("Coloured glow", "Each slide glows in its colour from the corners", gradients) { gradients = it }
                if (gradients) SliderLine("Strength", glow, 0.05f..1f, "%.0f%%".format(glow * 100)) { glow = it }
                Toggle("Neon text", "The big numbers and ranks glow in the accent", neonText) { neonText = it }
                Heading("Type")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Bold", heavy) { heavy = true }
                    Chip("Light", !heavy) { heavy = false }
                }
                SliderLine("Text size", textScale, 0.8f..1.4f, "%.0f%%".format(textScale * 100)) { textScale = it }
                SliderLine("Spacing", spacing, 0.7f..1.5f, "%.0f%%".format(spacing * 100)) { spacing = it }
                Heading("Shapes")
                SliderLine("Corners", corners, 0f..28f, "%.0f".format(corners)) { corners = it }
                Toggle("Round covers", "Every cover in a circle", roundCovers) { roundCovers = it }
                SliderLine("Cover size", coverSize, 0.7f..1.3f, "%.0f%%".format(coverSize * 100)) { coverSize = it }
                SliderLine("Bar thickness", bar, 2f..12f, "%.0f".format(bar)) { bar = it }
                Toggle("Tiles", "The numbers on soft tiles (off: just the numbers)", tiles) { tiles = it }
                Heading("Behind the slides", "Stars and any of the effects, drawn behind every slide")
                Toggle("Stars", "A few stars over the background", stars) { stars = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LookFx.ALL.forEach { e -> Chip(e.name, LookFx.has(fx, e.key)) { fx = LookFx.flip(fx, e.key) } }
                }
                FxColors(fx, "Style's", accent) { fx = it }
                if (start != null) Box(Modifier.padding(top = 16.dp)) {
                    Pill("Delete it", quiet = true) { ui.confirm = "Delete “${start.name}”?" to { MyWraps.delete(start.key); ui.sheet = null } }
                }
            }
        }
    }
}

private fun Color.luminanceOf(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

// ───────────────────────────── Your own lyrics card ─────────────────────────────

/** Make (or change) a lyrics card style: its background fade, the card behind the words, every colour (words, song name,
 *  soft text, the Radon Player mark), stars and any effects each in its own colour, the type and the cover. The card shows
 *  at the top as you go; Save puts it in the Lyrics card's Style menu and picks it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardMaker(ui: Ui, editing: String?) {
    val start = editing?.let { k -> LyricsCards.mine().firstOrNull { it.key == k } }
    val first = start ?: LyricsCards.PRESETS[0]
    var name by remember { mutableStateOf(start?.name ?: "") }
    var top by remember { mutableStateOf(first.top.col()) }
    var bottom by remember { mutableStateOf(first.bottom.col()) }
    var panel by remember { mutableStateOf(first.panel.col()) }
    var panelAlpha by remember { mutableStateOf(first.panelAlpha) }
    var words by remember { mutableStateOf(first.words.col()) }
    var title by remember { mutableStateOf(first.title.col()) }
    var soft by remember { mutableStateOf(first.soft.col()) }
    var brand by remember { mutableStateOf(first.brand.col()) }
    var fx by remember { mutableStateOf(first.fx) }
    var stars by remember { mutableStateOf(first.stars) }
    var corners by remember { mutableStateOf(first.corners) }
    var heavy by remember { mutableStateOf(first.heavy) }
    var round by remember { mutableStateOf(first.roundCover) }
    var textScale by remember { mutableStateOf(first.textScale) }
    var picking by remember { mutableStateOf("top") }
    fun use(c: MyCard) {
        top = c.top.col(); bottom = c.bottom.col(); panel = c.panel.col(); panelAlpha = c.panelAlpha; words = c.words.col()
        title = c.title.col(); soft = c.soft.col(); brand = c.brand.col(); fx = c.fx; stars = c.stars; corners = c.corners
        heavy = c.heavy; round = c.roundCover; textScale = c.textScale
    }
    fun draft(key: String = editing ?: "mycard-draft") = MyCard(key, name.ifBlank { "My lyrics card" }, top.long(), bottom.long(), panel.long(),
        panelAlpha, words.long(), title.long(), soft.long(), brand.long(), fx, stars, corners, heavy, round, textScale)
    val now = draft()
    androidx.compose.runtime.SideEffect { LyricsCards.draft = now }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { LyricsCards.draft = null } }
    val song = Music.current() ?: org.omarchy.music.Track("sample", title = "Song title", artist = "Artist")
    val sample = listOf("Your words go here", "on the card you share", "in the colours you pick")
    val card = remember(now, song.id) { lyricsCard(sample, song, now, false) }
    FullScreen(if (start != null) "Change your lyrics card" else "Make your own lyrics card", { ui.sheet = null }, actions = {
        Pill("Save") {
            val kept = LyricsCards.save(draft(if (start != null) start.key else "new"))
            LyricsCards.pick(kept.key)
            Replaced.done(Favs.CARDS, kept.key)
            Music.toast("Saved “${kept.name}”: it's in the Lyrics card's Style menu")
            ui.sheet = null
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(card, "The card", Modifier.size(if (onPhone) 169.dp else 211.dp, if (onPhone) 300.dp else 375.dp))
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
                Text("Your own style for lyrics cards (Lyrics › Card). The card above shows it as you go.", style = T.sub)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    // Start from any of the ready-made ones (or yours), then change what you like
                    ChoicePill(Favs.sorted(Favs.CARDS, LyricsCards.all().map { it.key to "Start from: " + it.name }), "", group = { MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, describe = { LyricsCards.describe(it) }, preview = { k -> PresetCard(k) }, favKind = Favs.CARDS, making = true) { k ->
                        LyricsCards.all().firstOrNull { it.key == k }?.let { use(it) }
                    }
                    Replaced.Start { k -> LyricsCards.all().firstOrNull { it.key == k }?.let { use(it); name = it.name } }
                    Pill("Copy my look", quiet = true) {
                        top = C.gradient?.firstOrNull() ?: C.bg; bottom = C.gradient?.lastOrNull() ?: C.bg
                        panel = C.light; panelAlpha = if (C.isLight) 0.94f else 0.6f
                        words = C.fg; title = C.accent; soft = C.muted; brand = C.accent; stars = C.stars; fx = C.fx
                    }
                    Pill("Randomize") {
                        val r = kotlin.random.Random
                        val dark = r.nextFloat() < 0.75f
                        val hue = r.nextFloat() * 360f
                        top = if (dark) Color.hsv(hue, 0.4f + r.nextFloat() * 0.5f, 0.08f + r.nextFloat() * 0.2f) else Color.hsv(hue, 0.1f + r.nextFloat() * 0.3f, 0.9f + r.nextFloat() * 0.1f)
                        bottom = if (dark) Color.hsv((hue + r.nextFloat() * 60f) % 360f, 0.4f + r.nextFloat() * 0.5f, 0.03f + r.nextFloat() * 0.1f)
                            else Color.hsv((hue + r.nextFloat() * 60f) % 360f, 0.15f + r.nextFloat() * 0.3f, 0.8f + r.nextFloat() * 0.15f)
                        panel = if (dark) Color.Black else Color.White; panelAlpha = 0.2f + r.nextFloat() * 0.5f
                        words = if (dark) Color.hsv(hue, 0.08f, 0.97f) else Color.hsv(hue, 0.3f, 0.15f)
                        title = randomColor(r); soft = androidx.compose.ui.graphics.lerp(words, top, 0.4f); brand = title
                        fx = LookFx.ALL.shuffled(r).take(r.nextInt(1, 4)).map { it.key }.toSet()
                        stars = dark && r.nextFloat() < 0.4f; corners = (r.nextInt(0, 9) * 8).toFloat()
                        heavy = r.nextFloat() < 0.4f; round = r.nextFloat() < 0.35f; textScale = 0.9f + r.nextFloat() * 0.25f
                    }
                    Pill("Randomize colours", quiet = true) {
                        val r = kotlin.random.Random
                        val dark = top.luminanceOf() < 0.5f
                        top = if (dark) randomColor(r, dark = true) else Color.hsv(r.nextFloat() * 360f, 0.15f, 0.95f)
                        bottom = if (dark) randomColor(r, dark = true) else Color.hsv(r.nextFloat() * 360f, 0.2f, 0.85f)
                        title = randomColor(r); brand = title
                        var next = fx; LookFx.ALL.filter { LookFx.has(fx, it.key) }.forEach { e -> next = LookFx.withColor(next, e.key, randomColor(r)) }; fx = next
                    }
                }
                NameField(name) { name = it }
                Heading("Colours", "Tap one to change it")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("top" to ("Top" to top), "bottom" to ("Bottom" to bottom), "panel" to ("Card" to panel), "words" to ("Words" to words),
                        "title" to ("Song name" to title), "soft" to ("Soft text" to soft), "brand" to ("Radon Player" to brand)).forEach { (k, v) ->
                        // (a blend on Top or Bottom is the card's background, top to bottom; elsewhere its main colour)
                        ColourSlot(v.first, v.second, picking == k,
                            onBlend = if (k == "top" || k == "bottom") ({ cs: List<Color> -> top = cs.first(); bottom = cs.last() }) else null,
                            onColour = { c -> when (k) { "top" -> top = c; "bottom" -> bottom = c; "panel" -> panel = c; "words" -> words = c; "title" -> title = c
                                "soft" -> soft = c; else -> brand = c }; picking = k }) { picking = k }
                    }
                }
                SavedColoursBar(SavedColours.LOOK, { listOf(title, top, soft, words) }) { cs ->
                    title = cs[0]; brand = cs[0]; top = cs.getOrElse(1) { top }; soft = cs.getOrElse(2) { soft }; words = cs.getOrElse(3) { words }
                    cs.getOrNull(4)?.let { bottom = it }
                }
                Spacer(Modifier.height(10.dp))
                val shown = when (picking) { "top" -> top; "bottom" -> bottom; "panel" -> panel; "words" -> words; "title" -> title; "soft" -> soft; else -> brand }
                ColorPicker(shown) { c ->
                    when (picking) { "top" -> top = c; "bottom" -> bottom = c; "panel" -> panel = c; "words" -> words = c; "title" -> title = c
                        "soft" -> soft = c; else -> brand = c }
                }
                Heading("The card behind the words")
                SliderLine("See-through", 1f - panelAlpha, 0f..1f, "%.0f%%".format((1f - panelAlpha) * 100)) { panelAlpha = 1f - it }
                SliderLine("Corners", corners, 0f..120f, "%.0f".format(corners)) { corners = it }
                Heading("Type and cover")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Regular", !heavy) { heavy = false }
                    Chip("Bold", heavy) { heavy = true }
                }
                SliderLine("Text size", textScale, 0.7f..1.4f, "%.0f%%".format(textScale * 100)) { textScale = it }
                Toggle("Round cover", "The song's cover in a circle", round) { round = it }
                Heading("Behind the card", "Stars and any of the effects, each in its own colour")
                Toggle("Stars", "A few stars over the background", stars) { stars = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LookFx.ALL.forEach { e -> Chip(e.name, LookFx.has(fx, e.key)) { fx = LookFx.flip(fx, e.key) } }
                }
                FxColors(fx, "Card's", title) { fx = it }
                if (start != null) Box(Modifier.padding(top = 16.dp)) {
                    Pill("Delete it", quiet = true) { ui.confirm = "Delete “${start.name}”?" to { LyricsCards.delete(start.key); ui.sheet = null } }
                }
            }
        }
    }
}
