package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import org.omarchy.music.Music

// What Settings is built from: its rows with their ⓘ, its favourites and its search.

/** Your favourite settings (Settings › Favorite settings): the names of the lines you starred, kept with the settings. */
object SettingFavs {
    const val PREF = "fav_settings"
    var version by mutableStateOf(0)
        private set
    // ("Queues" is "Multiple queues" since 6.2.3: one starred under its old name stays starred)
    fun of(): Set<String> = org.omarchy.music.SettingFavRules.read(org.omarchy.music.Prefs.text(PREF)).mapTo(LinkedHashSet(), org.omarchy.music.SettingFavRules::nowCalled)
    /** The drop-downs you made in Favorite settings ([org.omarchy.music.FavFoldRules]). */
    fun folds(): List<org.omarchy.music.FavFoldRules.Fold> = org.omarchy.music.FavFoldRules.parse(org.omarchy.music.Prefs.text(org.omarchy.music.FavFoldRules.PREF))
        .map { f -> f.copy(items = f.items.map(org.omarchy.music.SettingFavRules::nowCalled).distinct()) }
    fun saveFolds(f: List<org.omarchy.music.FavFoldRules.Fold>) { org.omarchy.music.Prefs.setText(org.omarchy.music.FavFoldRules.PREF, org.omarchy.music.FavFoldRules.write(f)); version++ }
    fun toggle(name: String) {
        val now = of(); val on = name !in now
        org.omarchy.music.Prefs.setText(PREF, org.omarchy.music.SettingFavRules.write(org.omarchy.music.SettingFavRules.toggled(now, name)))
        // (unstarred: out of the drop-down of yours it was in, too)
        if (!on) org.omarchy.music.FavFoldRules.let { F -> val f = folds(); val g = F.without(f, name); if (g != f) org.omarchy.music.Prefs.setText(F.PREF, F.write(g)) }
        version++
        Music.toast(if (on) "“$name” is in Favorite settings, at the top of Settings (and stays here too)" else "“$name” taken out of Favorite settings")
    }
}

/** Inside Favorite settings: every section is gone through, and only the starred lines are drawn. */
internal val LocalFavOnly = androidx.compose.runtime.staticCompositionLocalOf { false }
/** Inside Favorite settings: of the starred lines, only these are drawn (null: all of them). */
internal val LocalFavFilter = androidx.compose.runtime.staticCompositionLocalOf<Set<String>?> { null }

/** Inside Settings' search: what is typed (null: not searching). Every section is gone through as for Favorite
 *  settings, and only the lines it finds are drawn ([org.omarchy.music.SettingSearchRules]). */
internal val LocalSettingSearch = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }
/** The section a line is in ("General › Size"), for the search to look in and to show under what it finds. */
internal val LocalSettingWhere = androidx.compose.runtime.compositionLocalOf { "" }

/** Whether a piece of Settings that isn't a plain Line stays out here: in Favorite settings unless starred, in the
 *  search unless found. */
@Composable
internal fun leftOutHere(name: String): Boolean {
    if (!LocalFavOnly.current) return false
    val q = LocalSettingSearch.current
    return if (q != null) !org.omarchy.music.SettingSearchRules.matches(q, name, LocalSettingWhere.current) else name !in SettingFavs.of()
}

/** The search box at the top of Settings: type, and the settings found show at once. */
@Composable
internal fun SettingsSearchField(text: String, set: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).clip(R.pill)
        .background(C.field), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 16.dp))
        Box(Modifier.weight(1f).padding(start = 10.dp, top = 12.dp, bottom = 12.dp)) {
            if (text.isEmpty()) Text("Search Settings", style = T.body.copy(color = C.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(text, set, singleLine = true, textStyle = T.body, cursorBrush = SolidColor(C.accent),
                modifier = Modifier.fillMaxWidth().typing())
        }
        if (text.isNotEmpty()) Box(Modifier.clip(R.pill).clickable { set("") }.padding(12.dp)) { Icon(Ico.CLOSE, C.muted, 16.dp) }
    }
}

@Composable
internal fun SyncSwitch(key: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Sync ", style = T.sub)
        Switch(Music.syncSources[key] == true, { Music.setSyncSource(key, it) }, colors = swColors())
    }
}

@Composable
internal fun swColors() = SwitchDefaults.colors(checkedThumbColor = C.darker, checkedTrackColor = C.accent,
    uncheckedThumbColor = C.muted, uncheckedTrackColor = C.dark, uncheckedBorderColor = C.line)

/** A row of Settings: its name and what it is (or what it's doing) on the left, its switch or buttons on the right. */
@Composable
internal fun Line(name: String, state: String, ok: Boolean, note: String = "", infoKey: String = name, more: String = "",
                 alert: Boolean = false, seen: String = "", actions: @Composable () -> Unit) {
    // The ☆ beside its name puts it in Favorite settings (the first section); there, only the starred ones are drawn
    SettingFavs.version
    val fav = name in SettingFavs.of()
    val favOnly = LocalFavOnly.current
    // (searching: only what is found, starred or not, with its section under its name)
    val query = LocalSettingSearch.current
    val where = LocalSettingWhere.current
    if (favOnly && query != null) {
        val about = remember(infoKey) { org.omarchy.music.SettingInfo.of(infoKey, onPhone) }
        if (!org.omarchy.music.SettingSearchRules.matches(query, name, where, about)) return
    } else if (favOnly && (!fav || LocalFavFilter.current?.let { name !in it } == true)) return
    // The ⓘ beside the ☆ holds everything there is to read (6.2.2): what the setting does, in full (SettingInfo), and
    // what it is doing right now (note, state, more). The row itself is its name and its controls, nothing under it.
    // alert: a red "!" in place of the ⓘ, for what must be read. seen: red until this text has been opened once
    // (an import's result), and red again when the text is a new one.
    var asked by remember(name) { mutableStateOf(false) }
    val seenKey = "info_seen_$name"
    val unseen = seen.isNotEmpty() && org.omarchy.music.Prefs.text(seenKey) != seen.hashCode().toString()
    // (8.4.13, the owner's) Its name and its buttons side by side; when the buttons need more than about half the width
    // (Other device's songs: Comparing…, Review…, Songs here twice…) they go on a line of their own under the name, which
    // before was squeezed to one letter a line
    NameThenActions((if (favOnly) Modifier.layoutId("favline") else Modifier).fillMaxWidth().padding(vertical = 3.dp), {
        Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f, fill = false)) {
                Text(name, style = T.body.copy(fontSize = 16.sp))
                if (query != null && where.isNotEmpty()) Text(where, style = T.sub.copy(color = C.muted, fontSize = 12.sp))
            }
            Text(if (fav) "★" else "☆", style = T.body.copy(fontSize = 16.sp, color = if (fav) C.accent else C.muted.copy(alpha = 0.6f)),
                modifier = Modifier.padding(start = 4.dp).clip(R.pill).clickable { SettingFavs.toggle(name) }.padding(horizontal = 8.dp, vertical = 2.dp))
            InfoDot(alert || unseen, name) {
                asked = true
                if (unseen) org.omarchy.music.Prefs.setText(seenKey, seen.hashCode().toString())
            }
        }
    }) {
        // (switches without the 48 dp of room Material gives each: rows sit close together now their text is behind ⓘ)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 36.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
    if (asked) {
        val about = org.omarchy.music.SettingInfo.of(infoKey, onPhone)
        val now = listOf(note, state).filter { it.isNotEmpty() }.joinToString("\n\n")
        InfoDialog(name, about, now, ok, more) { asked = false }
    }
}

/** A setting's row: [name] on the left, [actions] on the right, both centred on one line; when the actions would take
 *  more than [ACTIONS_SHARE] of the width, they go under the name instead, at the right, so the name always has room. */
@Composable
private fun NameThenActions(modifier: Modifier, name: @Composable () -> Unit, actions: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = { Box { name() }; Box { actions() } }, modifier = modifier) { ms, c ->
        val w = if (c.hasBoundedWidth) c.maxWidth else c.minWidth.coerceAtLeast(1)
        // how wide the actions would be, given all the room (some can't say: then measured as they are)
        val want = try { ms[1].maxIntrinsicWidth(c.maxHeight) } catch (_: Exception) { -1 }
        val stack = want > w * ACTIONS_SHARE
        val loose = androidx.compose.ui.unit.Constraints(maxWidth = w)
        val a = ms[1].measure(if (stack || want < 0) loose else androidx.compose.ui.unit.Constraints(maxWidth = minOf(want, w)))
        val stacked = stack || a.width > w * ACTIONS_SHARE
        val n = ms[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = if (stacked) w else (w - a.width).coerceAtLeast(0)))
        if (stacked) layout(w, n.height + a.height) { n.place(0, 0); a.place(w - a.width, n.height) }
        else {
            val h = maxOf(n.height, a.height)
            layout(w, h) { n.place(0, (h - n.height) / 2); a.place(w - a.width, (h - a.height) / 2) }
        }
    }
}
private const val ACTIONS_SHARE = 0.55f

/** The ⓘ of a setting (or the red "!" of one that must be read): a small circle to tap. */
@Composable
internal fun InfoDot(alert: Boolean, name: String, onClick: () -> Unit) {
    val col = if (alert) C.red else C.muted
    Box(Modifier.padding(start = 6.dp).clip(R.pill).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp)
        .semantics { contentDescription = (if (alert) "Important: about " else "About ") + name }) {
        Box(Modifier.size(if (alert) 20.dp else 18.dp).border(if (alert) 1.6.dp else 1.2.dp, col.copy(alpha = if (alert) 1f else 0.8f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center) {
            Text(if (alert) "!" else "i", style = T.sub.copy(fontSize = if (alert) 13.sp else 12.sp, color = col, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        }
    }
}

/** What an ⓘ opens: what the setting does, then what it is doing right now; it scrolls when it is long. */
@Composable
internal fun InfoDialog(name: String, about: String, now: String, ok: Boolean = false, more: String = "", close: () -> Unit) {
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(name, style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (about.isNotEmpty()) Text(about, style = T.body)
                if (now.isNotEmpty()) {
                    if (about.isNotEmpty()) Text("Right now", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(top = 14.dp))
                    Text(now, style = if (about.isEmpty()) T.body else T.sub.copy(color = if (ok) C.accent else C.fg), modifier = Modifier.padding(top = 2.dp))
                }
                // (what else there is to say about now, under it in the plain colour: the folders chosen)
                if (more.isNotEmpty()) {
                    if (now.isEmpty() && about.isNotEmpty()) Text("Right now", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(top = 14.dp))
                    Text(more, style = if (about.isEmpty()) T.body else T.sub.copy(color = C.fg), modifier = Modifier.padding(top = if (now.isEmpty()) 2.dp else 10.dp))
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Close", color = C.accent) } })
}

/** A line that is only something to read (no setting, so no ☆): its name and an ⓘ that opens the text. In Settings no
 *  text sits on the page itself. alert and seen: as a setting's. */
@Composable
internal fun InfoRow(name: String, text: String, alert: Boolean = false, seen: String = "") {
    if (LocalFavOnly.current || text.isEmpty()) return
    var asked by remember(name) { mutableStateOf(false) }
    val seenKey = "info_seen_$name"
    val unseen = seen.isNotEmpty() && org.omarchy.music.Prefs.text(seenKey) != seen.hashCode().toString()
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = T.body.copy(fontSize = 16.sp, color = if (alert || unseen) C.red else C.fg), modifier = Modifier.weight(1f, fill = false))
        InfoDot(alert || unseen, name) {
            asked = true
            if (unseen) org.omarchy.music.Prefs.setText(seenKey, seen.hashCode().toString())
        }
    }
    if (asked) InfoDialog(name, text, "") { asked = false }
}

/** How the last import of this kind went, in words (empty: none yet), and what tells one result from the next. */
internal fun importSaid(kind: String): String {
    val (ok, at, text) = org.omarchy.music.ImportNotes.last(kind) ?: return ""
    val ago = org.omarchy.music.Sync.ago(at.toLong())
    return (if (ok) "\u2713 Last import worked ($ago): " else "\u2717 Last import failed ($ago): ") + text
}
internal fun importSeen(kind: String): String = org.omarchy.music.ImportNotes.last(kind)?.let { "${it.first}|${it.second}|${it.third}" }.orEmpty()
