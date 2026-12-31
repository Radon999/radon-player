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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import org.omarchy.music.Track

// Make your own Wrapped style and lyrics card.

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
    SideEffect { MyWraps.draft = now }
    DisposableEffect(Unit) { onDispose { MyWraps.draft = null } }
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
    SideEffect { LyricsCards.draft = now }
    DisposableEffect(Unit) { onDispose { LyricsCards.draft = null } }
    val song = Music.current() ?: Track("sample", title = "Song title", artist = "Artist")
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
