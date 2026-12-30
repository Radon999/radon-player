package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.Music
import org.omarchy.music.Prefs

// Make your own layout and theme, and the themes you made.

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
