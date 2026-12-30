@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package org.omarchy.music.ui

import kotlinx.coroutines.flow.first
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music
import kotlin.math.max
import kotlin.math.min

// The drop-down every choice in the app is made with: groups, favourites, a preview beside it.

/** A pill showing the choice, and a menu of the others (with a colour sample beside each when swatch gives one). */
@Composable
fun ChoicePill(options: List<Pair<String, String>>, current: String, prefix: String = "",
               swatch: ((String) -> Pair<Color, Brush>?)? = null,
               describe: ((String) -> String)? = null,
               preview: (@Composable (String) -> Unit)? = null,
               thumb: (@Composable (String) -> Unit)? = null,
               chosen: Set<String>? = null,   // several at once (ticked; the menu stays open): these are on
               later: Boolean = false,        // the phone: put on when the menu closes (a layout rebuilds the screen, menu and all)
               twice: Boolean = false,        // a tap shows its picture (and stays open), a second tap on it puts it on
               menu: ((String, String) -> List<Pair<String, () -> Unit>>)? = null,   // right-click (or hold) on one: these
               group: ((String) -> String)? = null,   // a long menu in sections that fold: the section each choice is in (MenuGroups)
               kind: String? = null,          // a Personalization menu (its favourites' kind): Select several, Hide, the hidden ones, Reset default preset edits
               subgroup: ((String) -> String)? = null,   // inside each section, a second fold: the one each choice is under (a scene's colour)
               editor: (@Composable (String, () -> Unit) -> Unit)? = null,   // Edit in a row's little menu: this, right under the row (the menu stays open)
               title: String? = null,         // what the pill says, whatever is picked ("Preview"): a menu to look through, not a choice shown
               several: List<Pair<String, (List<String>) -> Unit>>? = null,   // a menu with no kind (the scenes'): Select several, and these for the ones ticked
               favKind: String? = null,       // a menu of a kind's choices that isn't its Personalization menu (a maker's, a widget's): Select several to favourite or unfavourite, no more (5.3.18)
               starGroup: Boolean = true,     // ★ ones gathered under ★ Favourites (false: each stays in its own section, the scenes' has a Favourites section of its own)
               always: List<String> = emptyList(),   // (8.2) sections that are always there, empty or not ("Yours", "Copied from other sources")
               favSection: String? = null,    // (8.2) a menu with a favourites section of its own (the scenes'): its name; "☆ Not favourites" comes after it
               notFavSkip: Set<String> = emptySet(),   // (8.2) the sections whose choices are not listed under "☆ Not favourites" (the scenes' Off)
               making: Boolean = false,       // a menu inside a maker or an editor: its ⋯ has nothing that would leave what is being made (Edit, Delete, Copy to…)
               pick: (String) -> Unit) {
    // 8.0: every menu of a kind's choices can hide them, not only the kind's own Personalization menu (a maker's, a widget's, a scene's)
    @Suppress("NAME_SHADOWING") val kind = kind ?: favKind?.takeIf { it in Hidden.KINDS }
    // (The owner's, 30 Dec 2026: "there should always be the 3-dot button to favorite, etc.") Every menu of a kind's choices has ⋯
    // on each of them without having to ask for it: Favourite, Copy code, Hide, and Edit and the rest outside a maker
    val rowKind = kind ?: favKind
    @Suppress("NAME_SHADOWING") val menu: ((String, String) -> List<Pair<String, () -> Unit>>)? = menu ?: rowKind?.let { rk -> { k: String, l: String -> Favs.rowMenu(rk, k, l, making) } }
    fun dots(k: String) = menu != null && (rowKind == null || Favs.choice(k))   // (not on "Pick one", "Off", "As it comes")
    Box {
        var open by remember { mutableStateOf(false) }
        // Right-click (the PC) or a long press (the phone) on one: its little menu (Favourite, Delete…); that press doesn't pick it
        var ctx by remember { mutableStateOf<String?>(null) }
        var skip by remember { mutableStateOf<String?>(null) }
        // Delete asked about right in the menu (Yes / Cancel), so the menu stays open after it
        var editKey by remember { mutableStateOf<String?>(null) }   // the row being edited right in the menu (editor)
        var sure by remember { mutableStateOf<String?>(null) }
        // (8.2) a ready-made preset's Edit opens over the menu, which stays as it is underneath: Cancel, and you are where you were
        fun staysForEdit(k: String) = kind == Favs.PRESETS && MyPresets.raw(k) != null
        // (8.2) every menu that can tick several: "Select" in a row's own little menu starts it with that row ticked
        val canSelect = kind != null || favKind != null || several != null
        // The one the pointer is over (the PC), else the one in use: its picture and description at the top of the menu
        var over by remember { mutableStateOf<String?>(null) }
        // Where each item is in the menu (its distance from the menu's left and right edges): its picture goes beside the menu
        var menuRow by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
        val spots = remember { androidx.compose.runtime.mutableStateMapOf<String, Pair<Int, Int>>() }
        val name = if (chosen != null) options.filter { it.first in chosen }.let { on ->
                when (on.size) { 0 -> "None"; 1, 2 -> on.joinToString(", ") { it.second }; else -> "${on.size} on" } }
            else options.firstOrNull { it.first == current }?.second ?: options.firstOrNull()?.second.orEmpty()
        // The phone: the one last tapped in the menu, its picture shown under it
        var tapped by remember { mutableStateOf<String?>(null) }
        // A Personalization menu: several picked at once (to hide them or, presets, to edit them), and the hidden ones left out
        // of it (never the one in use), listed at its end to bring back
        var selecting by remember(open) { mutableStateOf(false) }
        val pickedMany = remember(open) { androidx.compose.runtime.mutableStateListOf<String>() }
        // The phone, Select several: the one just ticked shows its picture under it, so you can see what you are ticking
        // (6.0, the owner's wish). Only to look at: nothing is put on, and closing the menu puts nothing on.
        var peek by remember(open) { mutableStateOf<String?>(null) }
        var showHidden by remember(open) { mutableStateOf(false) }
        val inUse = (chosen ?: emptySet()) + current
        val hiddenNow = if (kind != null) { Hidden.version; Hidden.of(kind) } else emptySet()
        val allOptions = options
        @Suppress("NAME_SHADOWING") val options = org.omarchy.music.PresetEditRules.shown(allOptions, hiddenNow, inUse)
        // A long menu: a search box at its top (6.0), live as you type: the choices with every word typed in their name,
        // description or section, as a plain list (the sections come back when the box is emptied)
        var query by remember(open) { mutableStateOf("") }
        val searchable = options.size >= org.omarchy.music.MenuSearchRules.FROM
        val searching = searchable && query.isNotBlank()
        val list = if (!searching) options else org.omarchy.music.MenuSearchRules.found(query, options, { it.second },
            { o -> listOfNotNull(describe?.invoke(o.first), group?.invoke(o.first), subgroup?.invoke(o.first)).joinToString(" ") })
        val search: @Composable () -> Unit = { if (searchable) Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp).widthIn(min = 220.dp, max = 420.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) { Field(query, "Search this menu") { query = it } }
            if (query.isNotEmpty()) Pill("✕", quiet = true) { query = "" }
        } }
        val stays = (onPhone && preview != null) || twice
        // On the phone every menu with pictures is looked at first: a tap shows a choice's picture, a tap on it again puts it on
        // (the owner's rule, 5.3.14: you can look at the others and keep the one you have). On the PC pointing at one shows it.
        val two = twice || (onPhone && preview != null)
        Pill((title ?: "$prefix$name") + " \u25BE", quiet = true) { open = true; over = null; tapped = if (stays && chosen == null) current else null }
        val dismiss = {
            open = false
            if (later && stays && !two) tapped?.let { if (it != current) pick(it) }
            Unit
        }
        // A Personalization menu's first row: Select several, then what to do with the ones ticked. (The phone: it stays
        // at the top while the list scrolls under it, 5.3.18, so Favourite is in reach from the 170th scene too.)
        val bar: @Composable () -> Unit = { if (kind != null || favKind != null || several != null) Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!selecting) Pill("Select several", quiet = true) { selecting = true; pickedMany.clear(); ctx = null }
            else {
                Text(if (pickedMany.isEmpty()) "Tap the ones you mean" else "${pickedMany.size} picked", style = T.sub)
                // Favourite (or not) all the ones ticked at once (5.3.17: it was one at a time)
                @Composable fun many(what: String, act: (List<String>) -> Unit) { Pill(what, quiet = true) {
                    if (pickedMany.isEmpty()) Music.toast("Tap some first") else { act(pickedMany.toList()); pickedMany.clear(); selecting = false } } }
                (kind ?: favKind)?.let { fk ->
                    // (never the rows that aren't choices of the kind: "Same as the middle one", "None")
                    many("★ Favourite") { Favs.setMany(fk, it.filter { k -> Favs.choice(k) }, true) }
                    many("☆ Unfavourite") { Favs.setMany(fk, it.filter { k -> Favs.choice(k) }, false) }
                }
                several?.forEach { (what, act) -> many(what, act) }
                if (kind != null) Pill("Hide") {
                    val n = Hidden.hide(kind, pickedMany.toList(), inUse)
                    Music.toast(if (n == 0) (if (pickedMany.isEmpty()) "Tap some first" else "The one in use can't be hidden while it is in use")
                        else "$n hidden: they're under Hidden from the list, at the end" + if (n < pickedMany.size) " (not the one in use)" else "")
                    pickedMany.clear(); if (n > 0) selecting = false
                }
                if (kind != null) Pill("Copy codes", quiet = true) { ShareCodes.copy(kind, pickedMany.toList()) }
                if (kind == Favs.PRESETS) Pill("Edit") {
                    val ready = pickedMany.filter { MyPresets.raw(it) != null }
                    if (ready.isEmpty()) Music.toast("Tick ready-made presets to edit their effects and visualizers (one of yours has Edit of its own)")
                    else Ui.current?.presetEdit = ready   // (8.2: the menu stays open under the editor, so Cancel brings you back to where you were)
                }
                Pill("Done", quiet = true) { selecting = false; pickedMany.clear() }
            }
        } }
        val body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
            // On the PC each one's picture pokes out beside it as the pointer goes over it. On the phone (no pointer) a tap
            // puts that one on and shows its picture right under it, and the menu stays open to try others: Back or a tap
            // outside closes it.
            // Too many to fit the screen's height (the PC): more columns, growing to the left, a line between them
            val item: @Composable (String, String) -> Unit = { k, label ->
                val text: @Composable () -> Unit = {
                    Column {
                        val on = if (chosen != null) k in chosen else k == (tapped ?: current)
                        Text((if (selecting) (if (k in pickedMany) "☑  " else "☐  ") else "") + (if (chosen != null) (if (on) "✓ " else "    ") else "") + label,
                            style = T.body.copy(color = if (on) C.accent else C.fg,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal))
                        // On a phone there's no pointer to hover with: each one's description under its name
                        if (onPhone) describe?.invoke(k)?.takeIf { it.isNotEmpty() }?.let {
                            Text(it, style = T.sub.copy(fontSize = 11.sp), maxLines = 2) }
                    }
                }
                val sw = swatch?.invoke(k)
                val hover = Modifier.pointerInput(k) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Enter ||
                                e.type == androidx.compose.ui.input.pointer.PointerEventType.Move) over = k
                            if ((menu != null || canSelect) && k.isNotBlank() && e.type == androidx.compose.ui.input.pointer.PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                skip = k; ctx = k; e.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                val lead: (@Composable () -> Unit)? = when {
                    thumb != null -> ({ thumb(k) })
                    sw != null -> ({ VisColorDot(sw.first, sw.second) })
                    else -> null
                }
                Column(Modifier.onGloballyPositioned { c -> menuRow?.let { r -> if (r.isAttached && c.isAttached)
                        spots[k] = r.localPositionOf(c, androidx.compose.ui.geometry.Offset.Zero).x.toInt() to
                            (r.size.width - r.localPositionOf(c, androidx.compose.ui.geometry.Offset.Zero).x.toInt() - c.size.width) } }) {
                    val tap = {
                        // Select several: a tap ticks it, nothing is put on
                        if (selecting) { if (k in pickedMany) { pickedMany.remove(k); if (peek == k) peek = null } else if (onPhone && preview != null && peek != k) peek = k else { pickedMany.add(k); peek = k }; skip = null }
                        else if (skip == k) skip = null   // that was a right-click or a long press
                        // Several at once (Effects) on the phone: the first tap only shows its picture, a tap on it again
                        // puts it on or off
                        else if (stays && chosen != null && tapped != k) tapped = k
                        // Two taps (a preset): the first only shows its picture, a tap on it again puts it on
                        else if (two && chosen == null && tapped != k) tapped = k
                        else if (two && chosen == null) { open = false; if (k != current) pick(k) }
                        else { if (chosen == null && !stays) open = false; tapped = k; if (!(later && stays)) pick(k) }
                        Unit
                    }
                    if (onPhone && (menu != null || kind != null || favKind != null || several != null)) {
                        // The phone: a tap picks it, holding a finger on it opens its Edit / Favourite / Delete right under it
                        Row(Modifier.fillMaxWidth().combinedClickable(onClick = tap, onLongClick = {
                            // Holding one starts Select several with it ticked (5.3.18), as holding a song does; ⋯ is its own menu
                            if (kind != null || favKind != null || several != null) { if (!selecting) { selecting = true; pickedMany.clear() }; if (k !in pickedMany) pickedMany.add(k); peek = k; ctx = null }
                            else ctx = if (ctx == k) null else k })
                            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = if (!dots(k)) 12.dp else 0.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            lead?.invoke()
                            Box(Modifier.weight(1f)) { text() }
                            // ⋯ opens the same choices with a plain tap, for when a hold isn't caught
                            if (dots(k)) Text("\u22EF", style = T.title.copy(color = if (ctx == k) C.accent else C.muted),
                                modifier = Modifier.clip(R.pill).clickable { ctx = if (ctx == k) null else k }.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                        if (ctx == k && menu != null && dots(k)) Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                            .horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (sure == k) {
                                Text("Delete it?", style = T.body.copy(color = C.red), modifier = Modifier.align(Alignment.CenterVertically))
                                Pill("Yes, delete") { sure = null; ctx = null
                                    menu(k, label).firstOrNull { it.first == "Delete" }?.second?.let { Favs.direct = true; try { it() } finally { Favs.direct = false } } }
                                Pill("Cancel", quiet = true) { sure = null }
                            } else {
                                if (canSelect && !selecting) Pill("Select", quiet = true) { ctx = null; selecting = true; pickedMany.clear(); pickedMany.add(k); peek = k }
                                menu(k, label).forEach { (what, act) ->
                                    Pill(what, quiet = what != "Edit") { if (what == "Delete") sure = k else if (what == "Edit" && editor != null) { ctx = null; editKey = k }
                                        else { ctx = null; if (what == "Edit" && !staysForEdit(k)) open = false; act() } }
                                }
                                Pill("Cancel", quiet = true) { ctx = null }
                            }
                        }
                    } else DropdownMenuItem(text = text, onClick = tap, leadingIcon = lead, modifier = hover,
                        // the PC: the same ⋯ (a right-click opens the same)
                        trailingIcon = if (!dots(k)) null else ({ Text("\u22EF", style = T.title.copy(color = if (ctx == k) C.accent else C.muted),
                            modifier = Modifier.clip(R.pill).clickable { ctx = if (ctx == k) null else k }.padding(horizontal = 10.dp, vertical = 4.dp)) }))
                    if ((menu != null || canSelect) && ctx == k && !onPhone) DropdownMenu(true, { ctx = null; skip = null; sure = null }, containerColor = C.light) {
                        Text(label.removePrefix("★ "), style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                        if (canSelect && !selecting && sure != k) DropdownMenuItem(text = { Text("Select", style = T.body) },
                            onClick = { ctx = null; skip = null; selecting = true; pickedMany.clear(); pickedMany.add(k) })
                        if (sure == k) {
                            Text("Delete it?", style = T.body.copy(color = C.red), modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
                            DropdownMenuItem(text = { Text("Yes, delete", style = T.body.copy(color = C.red)) }, onClick = {
                                sure = null; ctx = null; skip = null
                                menu?.invoke(k, label).orEmpty().firstOrNull { it.first == "Delete" }?.second?.let { Favs.direct = true; try { it() } finally { Favs.direct = false } } })
                            DropdownMenuItem(text = { Text("Cancel", style = T.body) }, onClick = { sure = null })
                        } else menu?.invoke(k, label).orEmpty().forEach { (what, act) ->
                            DropdownMenuItem(text = { Text(what, style = T.body.copy(color = if (what == "Delete") C.red else C.fg)) },
                                onClick = { if (what == "Delete") sure = k else if (what == "Edit" && editor != null) { ctx = null; skip = null; editKey = k }
                                    else { ctx = null; skip = null; if (what == "Edit" && !staysForEdit(k)) open = false; act() } })
                        }
                    }
                    if (editor != null && editKey == k) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp).widthIn(max = 340.dp)) {
                        editor(k) { editKey = null }
                    }
                    if (onPhone && selecting && preview != null && peek == k) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp).widthIn(max = 320.dp)) {
                        preview.invoke(k)
                    }
                    if (onPhone && stays && !selecting && tapped == k) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp).widthIn(max = 320.dp)) {
                        preview?.invoke(k)
                        if (two && k != current) Text("Tap it again to put it on", style = T.sub.copy(color = C.accent),
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    if (!onPhone && over == k && (preview != null || describe != null)) {
                        val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.roundToPx() }
                        androidx.compose.ui.window.Popup(popupPositionProvider = remember(gap, spots[k]) { BesideMenu(gap, spots[k]?.first ?: 0, spots[k]?.second ?: 0) }) {
                            Column(Modifier.shadow(12.dp, R.big).clip(R.big).background(C.light).border(1.dp, C.line, R.big)
                                .padding(10.dp).widthIn(max = 380.dp)) {
                                preview?.invoke(k)
                                Text(label, style = T.title.copy(fontSize = 14.sp),
                                    modifier = Modifier.padding(top = if (preview != null) 8.dp else 0.dp))
                                describe?.invoke(k)?.takeIf { it.isNotEmpty() }?.let { Text(it, style = T.sub) }
                                if (two && k != current) Text(if (tapped == k) "Click it again to put it on" else "Click it twice to put it on",
                                    style = T.sub.copy(color = C.accent), modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
            if (!onPhone) { search(); bar() }
            if (searching && list.isEmpty()) Text("Nothing in this menu matches “${query.trim()}”", style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            val perCol = if (onPhone) options.size else ((screenHeightDp() - 72) / 48).coerceAtLeast(6)
            // A long menu in sections that fold open and shut, so it is a short list of sections first: your favourites,
            // then each kind. The section the one in use is in starts open; the rest are a tap away. (A short menu, or
            // one where all are of one kind, stays a plain list.)
            val notName = "☆ Not favourites"
            val favName = favSection ?: "★ Favourites"
            val sections = if (group == null) null else remember(options) {
                val own = LinkedHashMap<String, MutableList<Pair<String, String>>>().also { m ->
                    options.forEach { o -> m.getOrPut(if (starGroup && o.second.startsWith("★ ")) "★ Favourites" else group(o.first)) { ArrayList() }.add(o) }
                    always.forEach { m.getOrPut(it) { ArrayList() } } }
                // (8.2) "☆ Not favourites": every choice that isn't a favourite, right after the favourites
                val not: MutableList<Pair<String, String>> = if (!((starGroup && (kind != null || favKind != null)) || favSection != null)) ArrayList()
                    else options.filterTo(ArrayList()) { o -> o.first.isNotBlank() && o.first != "off" && !o.second.startsWith("★ ") && !o.first.startsWith("fav:") && group(o.first) !in notFavSkip }
                if (not.isEmpty()) own else LinkedHashMap<String, MutableList<Pair<String, String>>>().also { m ->
                    val before = if (favName in own) null else if (favSection == null) own.keys.firstOrNull() else own.keys.firstOrNull { it in notFavSkip }
                    own.forEach { (name, items) ->
                        if (name == before) m[notName] = not
                        m[name] = items
                        if (name == favName) m[notName] = not
                    }
                    if (notName !in m) m[notName] = not
                } }
            if (!searching && sections != null && (sections.size > 1 || subgroup != null) && options.size > 12) {   // (folds inside it: folded even when all are of one kind)
                var openSection by remember(open) { mutableStateOf(sections.entries.firstOrNull { e -> e.key != notName && e.value.any { it.first == current || chosen?.contains(it.first) == true } }?.key
                    ?: sections.keys.first()) }
                // (with folds inside the folds: the one the choice in use is under starts open)
                var openSub by remember(open) { mutableStateOf(if (subgroup == null) "" else sections.entries.firstNotNullOfOrNull { e ->
                    if (e.key == notName) null else e.value.firstOrNull { it.first == current }?.let { e.key + "/" + subgroup?.invoke(it.first).orEmpty() } }.orEmpty()) }
                // (8.4.40) a third fold (★ Favourites › ★ Scenes › a colour): the one open
                var openThird by remember(open) { mutableStateOf("") }
                // Several at once (effects): the ones that are on, gathered in a section of their own at the top, so they
                // can be seen (and taken off) without opening every section to look for them
                val selected = if (chosen == null) emptyList() else options.filter { it.first in chosen }
                val selName = "✓ Selected"
                if (selected.isNotEmpty()) androidx.compose.runtime.key("section:$selName") {
                    DropdownMenuItem(text = { Text((if (openSection == selName) "▾  " else "▸  ") + selName + "   " + selected.size,
                        style = T.body.copy(color = C.accent, fontWeight = FontWeight.SemiBold)) }, onClick = { openSection = if (openSection == selName) "" else selName })
                    if (openSection == selName) selected.forEach { (k, label) -> androidx.compose.runtime.key("sel:$k") { item(k, label) } }
                }
                sections.forEach { (name, items) -> androidx.compose.runtime.key("section:$name") {
                    DropdownMenuItem(text = { Text((if (openSection == name) "▾  " else "▸  ") + name + "   " + items.size,
                        style = T.body.copy(color = C.accent, fontWeight = FontWeight.SemiBold)) }, onClick = { openSection = if (openSection == name) "" else name })
                    // (8.1) Favourites fold again by the section each came from ("★ Light", "★ Dark"…), so a long list of them is short too
                    val subOf: ((String) -> String)? = if (starGroup && group != null && name == "★ Favourites") { k: String -> "★ " + group.invoke(k) }
                        // (Not favourites fold again by where each is: "Light", "Scenes: Red"; the scenes' own menu by colour)
                        else if (name == notName && group != null) { k: String -> if (favSection != null) subgroup?.invoke(k).orEmpty().ifEmpty { group.invoke(k) }
                            else group.invoke(k) + (subgroup?.invoke(k)?.takeIf { it.isNotEmpty() }?.let { ": $it" } ?: "") }
                        else subgroup
                    if (openSection == name && items.isEmpty()) Text(if (name == MenuGroups.COPIED) "Nothing copied here yet: right-click (or ⋯) a preset, a scene, a lyrics card or a Wrapped style, then Copy to…"
                        else "Nothing here yet", style = T.sub, modifier = Modifier.padding(horizontal = 26.dp, vertical = 6.dp).widthIn(max = 300.dp))
                    if (openSection == name && subOf == null) items.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
                    // Folds inside the fold (Scenes: a colour at a time): each opens to its own few
                    else if (openSection == name) {
                        val subs = LinkedHashMap<String, MutableList<Pair<String, String>>>().also { m -> items.forEach { o -> m.getOrPut(subOf?.invoke(o.first).orEmpty()) { ArrayList() }.add(o) } }
                        subs.forEach { (sub, its) -> androidx.compose.runtime.key("sub:$name:$sub") {
                            val id = "$name/$sub"
                            // (a section with nothing to fold again, Basics: its choices straight under it)
                            if (sub.isEmpty()) its.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
                            else DropdownMenuItem(text = { Text("      " + (if (openSub == id) "▾  " else "▸  ") + sub + "   " + its.size, style = T.body.copy(color = C.fg, fontWeight = FontWeight.SemiBold)) },
                                onClick = { openSub = if (openSub == id) "" else id })
                            // (8.4.40, the owner's: "When selecting in the scenes drop down it just displays all scenes… make it
                            // have separate dropdowns in the dropdown for colors") a long fold whose choices have a colour of
                            // their own (★ Favourites › ★ Scenes): folded again, a colour at a time
                            val third = if (sub.isEmpty() || openSub != id || subgroup == null || subOf === subgroup || its.size <= 12) null
                                else its.groupBy { subgroup.invoke(it.first) }.takeIf { m -> m.size > 1 }
                            if (sub.isNotEmpty() && openSub == id && third == null) its.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
                            else if (third != null) third.forEach { (colour, cs) -> androidx.compose.runtime.key("sub3:$id:$colour") {
                                val id3 = "$id/$colour"
                                if (colour.isEmpty()) cs.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
                                else {
                                    DropdownMenuItem(text = { Text("            " + (if (openThird == id3) "▾  " else "▸  ") + colour + "   " + cs.size, style = T.body.copy(color = C.fg, fontWeight = FontWeight.SemiBold)) },
                                        onClick = { openThird = if (openThird == id3) "" else id3 })
                                    if (openThird == id3) cs.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
                                }
                            } }
                        } }
                    }
                } }
            }
            // Each one keyed by what it is, so after a favourite moves to the top its taps and holds still go to it
            else if (list.size <= perCol) list.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
            else {
                val cols = (list.size + perCol - 1) / perCol
                val chunks = list.chunked((list.size + cols - 1) / cols)
                Row(Modifier.onGloballyPositioned { menuRow = it }) {
                    chunks.reversed().forEachIndexed { i, chunk ->
                        if (i > 0) Box(Modifier.padding(vertical = 6.dp).width(1.dp).height((chunks.first().size * 48).dp).background(C.line))
                        Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)) {
                            chunk.forEach { (k, label) -> androidx.compose.runtime.key(k) { item(k, label) } }
                        }
                    }
                }
            }
            // A Personalization menu's end: the ones hidden from it (a tap brings one back), and the ready-made presets put
            // back as they came
            if (kind != null) {
                run {
                    DropdownMenuItem(text = { Text((if (showHidden) "▾  " else "▸  ") + "Hidden from the list   ${hiddenNow.size}", style = T.body.copy(color = C.muted, fontWeight = FontWeight.SemiBold)) },
                        onClick = { showHidden = !showHidden })
                    if (showHidden && hiddenNow.isEmpty()) Text("Nothing is hidden. Right-click one (or tap its ⋯) and choose Hide, or Select several and Hide.", style = T.sub,
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 6.dp).widthIn(max = 300.dp))
                    else if (showHidden) {
                        allOptions.filter { it.first in hiddenNow }.forEach { (k, label) -> androidx.compose.runtime.key("hidden:$k") {
                            DropdownMenuItem(text = { Text("$label   · show again", style = T.body.copy(color = C.muted)) }, onClick = { Hidden.show(kind, k) }) } }
                        DropdownMenuItem(text = { Text("Show all of them again", style = T.body.copy(color = C.accent)) }, onClick = { Hidden.showAll(kind); showHidden = false })
                    }
                }
                PresetEdits.version
                val edits = PresetEdits.count()
                DropdownMenuItem(text = { Text("Reset default preset edits" + (if (edits > 0) "   $edits" else ""), style = T.body.copy(color = if (edits > 0) C.accent else C.muted)) },
                    onClick = {
                        if (edits == 0) Music.toast("No ready-made preset has been edited: they are all as they came")
                        else Ui.current?.let { ui -> open = false; ui.confirm = "Put ${if (edits == 1) "the edited preset" else "all $edits edited presets"} back as ${if (edits == 1) "it" else "they"} came? (Hidden ones stay hidden, and your own presets aren't touched)" to {
                            PresetEdits.reset(); Music.toast("The ready-made presets are back as they came") } }
                    })
            }
        }
        // The phone: the menu in a box of its own that always ends above the phone's buttons (Back, Home), so the last
        // ones can be tapped; it scrolls inside that. The PC: a dropdown under the pill.
        if (onPhone) {
            if (open) androidx.compose.ui.window.Dialog(onDismissRequest = dismiss) {
                Column(Modifier.fillMaxWidth().heightIn(max = (screenHeightDp() * 0.82f).dp).clip(R.big).background(C.light).padding(vertical = 8.dp)) {
                    search()
                    bar()
                    Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(androidx.compose.foundation.rememberScrollState()), content = body)
                }
            }
        } else DropdownMenu(open, dismiss, containerColor = C.light, content = body)
    }
}

/** A chip with a little menu on right-click (the PC) or a long press (the phone). */
@Composable
fun MenuChip(label: String, on: Boolean, menu: () -> List<Pair<String, () -> Unit>>, pick: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.pointerInput(label) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Press && e.buttons.isSecondaryPressed) {
                    open = true; e.changes.forEach { it.consume() }
                }
            }
        }
    }) {
        if (onPhone) Text(label, style = T.tab.copy(color = if (on) C.accent else C.muted),   // the phone: hold it for its menu
            modifier = Modifier.clip(R.pill).background(if (on) C.accent.copy(alpha = 0.16f) else C.fg.copy(alpha = 0.05f))
                .border(1.dp, if (on) C.accent.copy(alpha = 0.5f) else Color.Transparent, R.pill)
                .combinedClickable(onClick = pick, onLongClick = { open = true }).padding(horizontal = 12.dp, vertical = 6.dp))
        else Chip(label, on) { pick() }
        DropdownMenu(open, { open = false }, containerColor = C.light) {
            Text(label.removePrefix("★ "), style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            menu().forEach { (what, act) ->
                DropdownMenuItem(text = { Text(what, style = T.body.copy(color = if (what == "Delete") C.red else C.fg)) },
                    onClick = { open = false; act() })
            }
        }
    }
}

/** Where a menu item's picture goes: to the left of the menu, level with the item (kept on screen); to the right when
 *  there's no room on the left. */
private class BesideMenu(val gap: Int, val fromLeft: Int = 0, val fromRight: Int = 0) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                                   layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                                   popupContentSize: androidx.compose.ui.unit.IntSize): androidx.compose.ui.unit.IntOffset {
        val w = popupContentSize.width; val h = popupContentSize.height
        val menuLeft = anchorBounds.left - fromLeft; val menuRight = anchorBounds.right + fromRight
        fun level() = (anchorBounds.top + anchorBounds.height / 2 - h / 2).coerceIn(0, (windowSize.height - h).coerceAtLeast(0))
        // Beside the menu (left first, then right), never over it: over it, it would sit under the pointer
        if (menuLeft - gap - w >= 0) return androidx.compose.ui.unit.IntOffset(menuLeft - gap - w, level())
        if (menuRight + gap + w <= windowSize.width) return androidx.compose.ui.unit.IntOffset(menuRight + gap, level())
        // A small window: no room beside it. Under the item pointed at (or above it), clear of that item's row
        val x = ((anchorBounds.left + anchorBounds.right) / 2 - w / 2).coerceIn(0, (windowSize.width - w).coerceAtLeast(0))
        val below = anchorBounds.bottom + gap
        val above = anchorBounds.top - gap - h
        val y = when {
            below + h <= windowSize.height -> below
            above >= 0 -> above
            windowSize.height - anchorBounds.bottom >= anchorBounds.top -> below
            else -> above.coerceAtLeast(0)
        }
        return androidx.compose.ui.unit.IntOffset(x, y)
    }
}
