package org.omarchy.music.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Prefs

// Looks you made, and Make your own look.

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
                val c = randomColours(r, dark)
                bg = c.bg; card = c.card; text = c.text; accent = c.accent
                grad = if (r.nextBoolean()) c.grad else null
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
                    val c = randomColours(r, dark)
                    bg = c.bg; card = c.card; text = c.text; accent = c.accent
                    if (grad != null) grad = c.grad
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
